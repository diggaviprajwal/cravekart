package com.fooddelivery.controller;

import com.fooddelivery.model.User;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.JsonUtil;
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

/**
 * DB-backed Notification Centre API (/api/notifications) for unread order & approval alerts.
 */
@WebServlet("/api/notifications")
public class NotificationsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        HttpSession session = req.getSession(false);
        User user = session != null ? (User) session.getAttribute("loggedUser") : null;
        if (user == null) {
            resp.getWriter().write("{\"ok\":true,\"unread\":0,\"items\":[]}");
            return;
        }
        StringBuilder items = new StringBuilder("[");
        int unread = 0;
        String sql = "SELECT notif_id, title, message, link_url, is_read, created_at FROM notifications "
                + "WHERE user_id = ? ORDER BY created_at DESC LIMIT 12";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, user.getUserId());
            try (ResultSet rs = ps.executeQuery()) {
                boolean first = true;
                while (rs.next()) {
                    if (!first) items.append(",");
                    first = false;
                    boolean read = rs.getBoolean("is_read");
                    if (!read) unread++;
                    items.append("{")
                         .append("\"id\":").append(rs.getInt("notif_id")).append(",")
                         .append("\"title\":").append(JsonUtil.quote(rs.getString("title"))).append(",")
                         .append("\"message\":").append(JsonUtil.quote(rs.getString("message"))).append(",")
                         .append("\"linkUrl\":").append(JsonUtil.quote(rs.getString("link_url"))).append(",")
                         .append("\"read\":").append(read)
                         .append("}");
                }
            }
            items.append("]");
            resp.getWriter().write("{\"ok\":true,\"unread\":" + unread + ",\"items\":" + items + "}");
        } catch (SQLException e) {
            resp.getWriter().write("{\"ok\":false,\"unread\":0,\"items\":[]}");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        HttpSession session = req.getSession(false);
        User user = session != null ? (User) session.getAttribute("loggedUser") : null;
        if (user == null) {
            resp.getWriter().write("{\"ok\":true}");
            return;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE notifications SET is_read = TRUE WHERE user_id = ? AND is_read = FALSE")) {
            ps.setInt(1, user.getUserId());
            ps.executeUpdate();
            resp.getWriter().write("{\"ok\":true,\"unread\":0}");
        } catch (SQLException e) {
            resp.getWriter().write("{\"ok\":false}");
        }
    }
}
