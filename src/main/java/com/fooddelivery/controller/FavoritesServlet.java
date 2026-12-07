package com.fooddelivery.controller;

import com.fooddelivery.model.User;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Syncs customer favorite restaurants in MySQL `user_favorites` table (Phase 3).
 */
@WebServlet("/api/favorites")
public class FavoritesServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (user == null) {
            resp.getWriter().write("{\"ok\":true,\"authenticated\":false,\"favorites\":[]}");
            return;
        }
        try {
            List<Integer> ids = fetchFavoriteIds(user.getUserId());
            resp.getWriter().write("{\"ok\":true,\"authenticated\":true,\"favorites\":" + toJsonArray(ids) + "}");
        } catch (SQLException e) {
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"ok\":false,\"favorites\":[]}");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (user == null) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Sign in to sync saved kitchens.\"}");
            return;
        }

        int restaurantId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);
        if (restaurantId <= 0) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Invalid restaurant ID\"}");
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            boolean exists;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT 1 FROM user_favorites WHERE user_id = ? AND restaurant_id = ?")) {
                ps.setInt(1, user.getUserId());
                ps.setInt(2, restaurantId);
                try (ResultSet rs = ps.executeQuery()) {
                    exists = rs.next();
                }
            }
            boolean nowFav;
            if (exists) {
                try (PreparedStatement psDel = conn.prepareStatement(
                        "DELETE FROM user_favorites WHERE user_id = ? AND restaurant_id = ?")) {
                    psDel.setInt(1, user.getUserId());
                    psDel.setInt(2, restaurantId);
                    psDel.executeUpdate();
                }
                nowFav = false;
            } else {
                try (PreparedStatement psIns = conn.prepareStatement(
                        "INSERT IGNORE INTO user_favorites (user_id, restaurant_id) VALUES (?, ?)")) {
                    psIns.setInt(1, user.getUserId());
                    psIns.setInt(2, restaurantId);
                    psIns.executeUpdate();
                }
                nowFav = true;
            }
            List<Integer> ids = fetchFavoriteIds(user.getUserId());
            resp.getWriter().write("{\"ok\":true,\"favorited\":" + nowFav + ",\"favorites\":" + toJsonArray(ids) + "}");
        } catch (SQLException e) {
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"ok\":false}");
        }
    }

    private List<Integer> fetchFavoriteIds(int userId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT restaurant_id FROM user_favorites WHERE user_id = ? ORDER BY created_at DESC")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getInt(1));
            }
        }
        return ids;
    }

    private String toJsonArray(List<Integer> ids) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(ids.get(i));
        }
        return sb.append("]").toString();
    }
}
