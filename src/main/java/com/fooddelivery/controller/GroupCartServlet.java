package com.fooddelivery.controller;

import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shared Group Ordering controller (/group-cart?code=...) allowing multiple friends
 * to add dishes to a collaborative cart link before the host imports into Checkout.
 */
@WebServlet("/group-cart")
public class GroupCartServlet extends HttpServlet {

    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final MenuDAO menuDAO = new MenuDAOImpl();
    private final CartDAO cartDAO = new CartDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String code = ValidationUtil.trimOrNull(req.getParameter("code"));
        if (ValidationUtil.isBlank(code)) {
            resp.sendRedirect(req.getContextPath() + "/restaurants");
            return;
        }
        try (Connection conn = DBConnection.getConnection()) {
            int restId = -1;
            int hostUserId = -1;
            String status = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT restaurant_id, host_user_id, status FROM group_carts WHERE group_code = ?")) {
                ps.setString(1, code.toUpperCase());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        restId = rs.getInt("restaurant_id");
                        hostUserId = rs.getInt("host_user_id");
                        status = rs.getString("status");
                    }
                }
            }
            if (restId <= 0) {
                req.getSession().setAttribute("flashError", "Group cart code not found.");
                resp.sendRedirect(req.getContextPath() + "/restaurants");
                return;
            }

            Restaurant restaurant = restaurantDAO.getRestaurantById(restId);
            List<MenuItem> menu = menuDAO.getMenuItemsByRestaurant(restId, true);
            List<Map<String, Object>> groupItems = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT * FROM group_cart_items WHERE group_code = ? ORDER BY added_at ASC")) {
                ps.setString(1, code.toUpperCase());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("id", rs.getInt("id"));
                        m.put("participant", rs.getString("participant_name"));
                        m.put("itemId", rs.getInt("item_id"));
                        m.put("itemName", rs.getString("item_name"));
                        m.put("unitPrice", rs.getBigDecimal("unit_price"));
                        m.put("quantity", rs.getInt("quantity"));
                        groupItems.add(m);
                    }
                }
            }

            req.setAttribute("groupCode", code.toUpperCase());
            req.setAttribute("hostUserId", hostUserId);
            req.setAttribute("groupStatus", status);
            req.setAttribute("restaurant", restaurant);
            req.setAttribute("menuItems", menu);
            req.setAttribute("groupItems", groupItems);
            req.getRequestDispatcher("/WEB-INF/views/cart/group.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.getSession().setAttribute("flashError", "Group cart error: " + e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/restaurants");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(true);
        User user = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");

        try (Connection conn = DBConnection.getConnection()) {
            if ("create".equals(action)) {
                if (user == null) {
                    resp.sendRedirect(req.getContextPath() + "/login");
                    return;
                }
                int restId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);
                String code = "CK" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO group_carts (group_code, host_user_id, restaurant_id, status) VALUES (?, ?, ?, 'OPEN')")) {
                    ps.setString(1, code);
                    ps.setInt(2, user.getUserId());
                    ps.setInt(3, restId);
                    ps.executeUpdate();
                }
                session.setAttribute("flashSuccess", "Group Order room " + code + " created! Share this link with friends.");
                resp.sendRedirect(req.getContextPath() + "/group-cart?code=" + code);
                return;
            }

            String code = ValidationUtil.trimOrNull(req.getParameter("code"));
            if ("addItem".equals(action) && !ValidationUtil.isBlank(code)) {
                int itemId = ValidationUtil.parseInt(req.getParameter("itemId"), -1);
                String participant = ValidationUtil.trimOrNull(req.getParameter("participantName"));
                if (ValidationUtil.isBlank(participant)) {
                    participant = user != null ? user.getFullName().split(" ")[0] : "Guest Friend";
                }
                MenuItem mi = menuDAO.getMenuItemById(itemId);
                if (mi != null) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO group_cart_items (group_code, participant_name, item_id, item_name, unit_price, quantity) VALUES (?, ?, ?, ?, ?, 1)")) {
                        ps.setString(1, code.toUpperCase());
                        ps.setString(2, participant);
                        ps.setInt(3, mi.getItemId());
                        ps.setString(4, mi.getName());
                        ps.setBigDecimal(5, mi.getPrice());
                        ps.executeUpdate();
                    }
                    session.setAttribute("flashSuccess", participant + " added " + mi.getName() + "!");
                }
                resp.sendRedirect(req.getContextPath() + "/group-cart?code=" + code.toUpperCase());
                return;
            }

            if ("mergeToCart".equals(action) && !ValidationUtil.isBlank(code)) {
                if (user == null) {
                    session.setAttribute("flashError", "Host must sign in to merge group items to Checkout.");
                    resp.sendRedirect(req.getContextPath() + "/login");
                    return;
                }
                cartDAO.clearCart(user.getUserId());
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT item_id, SUM(quantity) AS qty FROM group_cart_items WHERE group_code = ? GROUP BY item_id")) {
                    ps.setString(1, code.toUpperCase());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            cartDAO.addOrIncrementItem(user.getUserId(), rs.getInt("item_id"), rs.getInt("qty"), true);
                        }
                    }
                }
                try (PreparedStatement psUpd = conn.prepareStatement("UPDATE group_carts SET status = 'MERGED' WHERE group_code = ?")) {
                    psUpd.setString(1, code.toUpperCase());
                    psUpd.executeUpdate();
                }
                session.setAttribute("cartCount", cartDAO.getCartItemCount(user.getUserId()));
                session.setAttribute("flashSuccess", "Group items merged into your cart! Complete checkout below.");
                resp.sendRedirect(req.getContextPath() + "/cart");
                return;
            }
        } catch (SQLException e) {
            session.setAttribute("flashError", "Group cart error: " + e.getMessage());
        }
        resp.sendRedirect(req.getContextPath() + "/restaurants");
    }
}
