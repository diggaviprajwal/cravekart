package com.fooddelivery.controller;

import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Smart instant search endpoint returning matching restaurants & dishes with Levenshtein typo tolerance.
 */
@WebServlet(urlPatterns = {"/api/search", "/search"})
public class SearchServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String q = ValidationUtil.trimOrNull(req.getParameter("q"));
        resp.setContentType("application/json;charset=UTF-8");

        if (q == null || q.length() < 2) {
            resp.getWriter().write("{\"restaurants\":[],\"dishes\":[],\"popular\":[\"Biryani\",\"Pizza\",\"Burger\",\"Dosa\",\"Waffle\",\"Paneer\"]}");
            return;
        }

        String qLower = q.toLowerCase();
        String like = "%" + qLower + "%";
        StringBuilder restJson = new StringBuilder("[");
        StringBuilder dishJson = new StringBuilder("[");

        try (Connection conn = DBConnection.getConnection()) {
            List<String> matchedRests = new ArrayList<>();
            String restSql = "SELECT restaurant_id, name, cuisine_type, COALESCE(area, city) AS loc_area, is_pure_veg, image_url, rating, delivery_time_mins "
                    + "FROM restaurants WHERE is_approved = TRUE AND COALESCE(status,'APPROVED') = 'APPROVED' "
                    + "AND (LOWER(name) LIKE ? OR LOWER(cuisine_type) LIKE ? OR LOWER(COALESCE(area,'')) LIKE ? "
                    + "OR EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = restaurants.restaurant_id AND m.is_available = TRUE AND LOWER(m.name) LIKE ?)) "
                    + "ORDER BY rating DESC LIMIT 6";
            try (PreparedStatement ps = conn.prepareStatement(restSql)) {
                ps.setString(1, like);
                ps.setString(2, like);
                ps.setString(3, like);
                ps.setString(4, like);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        matchedRests.add(restRowJson(rs));
                    }
                }
            }

            // Typo-tolerance fallback (Levenshtein <= 2 on word tokens)
            if (matchedRests.isEmpty() && qLower.length() >= 3) {
                String fallbackSql = "SELECT restaurant_id, name, cuisine_type, COALESCE(area, city) AS loc_area, is_pure_veg, image_url, rating, delivery_time_mins "
                        + "FROM restaurants WHERE is_approved = TRUE AND COALESCE(status,'APPROVED') = 'APPROVED' ORDER BY rating DESC LIMIT 60";
                try (PreparedStatement ps = conn.prepareStatement(fallbackSql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next() && matchedRests.size() < 5) {
                        String hay = (rs.getString("name") + " " + rs.getString("cuisine_type") + " " + rs.getString("loc_area")).toLowerCase();
                        if (fuzzyMatches(qLower, hay)) {
                            matchedRests.add(restRowJson(rs));
                        }
                    }
                }
            }

            for (int i = 0; i < matchedRests.size(); i++) {
                if (i > 0) restJson.append(",");
                restJson.append(matchedRests.get(i));
            }

            List<String> matchedDishes = new ArrayList<>();
            String dishSql = "SELECT m.item_id, m.restaurant_id, m.name AS item_name, m.price, m.is_veg, m.image_url, r.name AS restaurant_name "
                    + "FROM menu_items m JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                    + "WHERE m.is_available = TRUE AND r.is_approved = TRUE AND COALESCE(r.status,'APPROVED') = 'APPROVED' "
                    + "AND (LOWER(m.name) LIKE ? OR LOWER(COALESCE(m.cuisine_tag,'')) LIKE ?) "
                    + "ORDER BY m.is_bestseller DESC, r.rating DESC LIMIT 8";
            try (PreparedStatement ps = conn.prepareStatement(dishSql)) {
                ps.setString(1, like);
                ps.setString(2, like);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        matchedDishes.add(dishRowJson(rs));
                    }
                }
            }

            if (matchedDishes.isEmpty() && qLower.length() >= 3) {
                String fallbackDishSql = "SELECT m.item_id, m.restaurant_id, m.name AS item_name, m.price, m.is_veg, m.image_url, r.name AS restaurant_name "
                        + "FROM menu_items m JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                        + "WHERE m.is_available = TRUE AND r.is_approved = TRUE ORDER BY r.rating DESC LIMIT 160";
                try (PreparedStatement ps = conn.prepareStatement(fallbackDishSql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next() && matchedDishes.size() < 6) {
                        if (fuzzyMatches(qLower, rs.getString("item_name").toLowerCase())) {
                            matchedDishes.add(dishRowJson(rs));
                        }
                    }
                }
            }

            for (int i = 0; i < matchedDishes.size(); i++) {
                if (i > 0) dishJson.append(",");
                dishJson.append(matchedDishes.get(i));
            }

            restJson.append("]");
            dishJson.append("]");
            resp.getWriter().write("{\"restaurants\":" + restJson + ",\"dishes\":" + dishJson + "}");
        } catch (SQLException e) {
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"restaurants\":[],\"dishes\":[]}");
        }
    }

    private String restRowJson(ResultSet rs) throws SQLException {
        return "{"
                + "\"id\":" + rs.getInt("restaurant_id") + ","
                + "\"name\":" + JsonUtil.quote(rs.getString("name")) + ","
                + "\"cuisine\":" + JsonUtil.quote(rs.getString("cuisine_type")) + ","
                + "\"area\":" + JsonUtil.quote(rs.getString("loc_area")) + ","
                + "\"pureVeg\":" + rs.getBoolean("is_pure_veg") + ","
                + "\"image\":" + JsonUtil.quote(rs.getString("image_url")) + ","
                + "\"rating\":" + rs.getBigDecimal("rating") + ","
                + "\"eta\":" + rs.getInt("delivery_time_mins")
                + "}";
    }

    private String dishRowJson(ResultSet rs) throws SQLException {
        return "{"
                + "\"itemId\":" + rs.getInt("item_id") + ","
                + "\"restaurantId\":" + rs.getInt("restaurant_id") + ","
                + "\"name\":" + JsonUtil.quote(rs.getString("item_name")) + ","
                + "\"restaurantName\":" + JsonUtil.quote(rs.getString("restaurant_name")) + ","
                + "\"price\":" + rs.getBigDecimal("price") + ","
                + "\"veg\":" + rs.getBoolean("is_veg") + ","
                + "\"image\":" + JsonUtil.quote(rs.getString("image_url"))
                + "}";
    }

    private boolean fuzzyMatches(String query, String target) {
        if (target.contains(query)) return true;
        String[] tokens = target.split("[\\s,&\\-']+");
        int maxDist = query.length() >= 6 ? 2 : 1;
        for (String tok : tokens) {
            if (tok.length() >= 3 && levenshtein(query, tok.substring(0, Math.min(tok.length(), query.length() + 1))) <= maxDist) {
                return true;
            }
        }
        return false;
    }

    private int levenshtein(String a, String b) {
        int[] dp = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) dp[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int prev = dp[0];
            dp[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int tmp = dp[j];
                dp[j] = (a.charAt(i - 1) == b.charAt(j - 1))
                        ? prev
                        : 1 + Math.min(prev, Math.min(dp[j], dp[j - 1]));
                prev = tmp;
            }
        }
        return dp[b.length()];
    }
}
