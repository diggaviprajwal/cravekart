package com.fooddelivery.controller;

import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.OrderItemDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.OrderItemDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.PartnerDispatchService;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.ValidationUtil;
import com.fooddelivery.websocket.OrderDispatchSocket;
import com.fooddelivery.websocket.OrderTrackingSocket;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Live Restaurant Kitchen Console (Phase 3):
 * Kanban order board (New / Preparing / Ready), sound alerts via WebSocket,
 * accept/reject/prep-time controls, menu availability toggles, and daily sales analytics.
 */
@WebServlet("/restaurant-dashboard")
public class RestaurantDashboardServlet extends HttpServlet {

    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final OrderItemDAO orderItemDAO = new OrderItemDAOImpl();
    private final MenuDAO menuDAO = new MenuDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");
        int requestedRestId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);

        try {
            List<Restaurant> allRestaurants = restaurantDAO.getAllRestaurants();
            List<Restaurant> owned = new ArrayList<>();
            for (Restaurant r : allRestaurants) {
                if ("ADMIN".equals(user.getRole()) || (r.getOwnerId() != null && r.getOwnerId() == user.getUserId())) {
                    owned.add(r);
                }
            }
            if (owned.isEmpty() && "ADMIN".equals(user.getRole()) && !allRestaurants.isEmpty()) {
                owned.add(allRestaurants.get(0));
            }

            Restaurant activeRest = owned.isEmpty() ? null : owned.get(0);
            if (requestedRestId > 0) {
                for (Restaurant r : owned) {
                    if (r.getRestaurantId() == requestedRestId) {
                        activeRest = r;
                        break;
                    }
                }
            }

            List<Order> newOrders = new ArrayList<>();
            List<Order> preparingOrders = new ArrayList<>();
            List<Order> readyOrders = new ArrayList<>();
            List<MenuItem> menuItems = new ArrayList<>();
            Map<String, BigDecimal> salesByDay = new LinkedHashMap<>();
            BigDecimal todayRevenue = BigDecimal.ZERO;
            int totalRestOrders = 0;

            if (activeRest != null) {
                int rid = activeRest.getRestaurantId();
                menuItems = menuDAO.getMenuItemsByRestaurant(rid, false);
                List<Order> allOrders = orderDAO.getAllOrders();
                for (Order o : allOrders) {
                    if (o.getRestaurantId() != rid) continue;
                    totalRestOrders++;
                    if (!"CANCELLED".equals(o.getOrderStatus()) && !"FAILED".equals(o.getOrderStatus())) {
                        todayRevenue = todayRevenue.add(o.getGrandTotal());
                    }
                    o.setItems(orderItemDAO.getItemsByOrderId(o.getOrderId()));
                    String st = o.getOrderStatus();
                    if ("PLACED".equals(st) || "CONFIRMED".equals(st)) newOrders.add(o);
                    else if ("PREPARING".equals(st)) preparingOrders.add(o);
                    else if ("READY".equals(st) || "PICKED_UP".equals(st)) readyOrders.add(o);
                }
                salesByDay = loadSalesChart(rid);
            }

            req.setAttribute("ownedRestaurants", owned);
            req.setAttribute("activeRestaurant", activeRest);
            req.setAttribute("newOrders", newOrders);
            req.setAttribute("preparingOrders", preparingOrders);
            req.setAttribute("readyOrders", readyOrders);
            req.setAttribute("menuItems", menuItems);
            req.setAttribute("salesByDay", salesByDay);
            req.setAttribute("todayRevenue", todayRevenue);
            req.setAttribute("totalRestOrders", totalRestOrders);
            req.getRequestDispatcher("/WEB-INF/views/restaurant/owner-dashboard.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to load kitchen dashboard: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/restaurant/owner-dashboard.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");
        int restId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);

        try {
            if ("acceptOrder".equals(action)) {
                int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
                int prepMins = ValidationUtil.parseInt(req.getParameter("prepMins"), 18);
                if (orderId > 0) {
                    orderDAO.updateOrderStatus(orderId, "PREPARING",
                            "Kitchen accepted order · Preparing (Est. " + prepMins + " mins)", user.getUserId());
                    Order updated = orderDAO.getOrderById(orderId);
                    if (updated != null) {
                        OrderTrackingSocket.broadcastStatus(orderId, "PREPARING", updated.getPaymentStatus(),
                                "Kitchen started cooking! Ready in ~" + prepMins + " mins.");
                        OrderDispatchSocket.broadcastEvent("KITCHEN_ACCEPTED", orderId,
                                "Kitchen accepted Order #" + orderId + " (prep ~" + prepMins + "m)");
                        PartnerDispatchService.autoDispatchOrder(orderId);
                    }
                    session.setAttribute("flashSuccess", "Order #" + orderId + " accepted and moved to Preparing.");
                }
            } else if ("markReady".equals(action)) {
                int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
                if (orderId > 0) {
                    orderDAO.updateOrderStatus(orderId, "READY", "Food packed and ready for rider pickup", user.getUserId());
                    Order updated = orderDAO.getOrderById(orderId);
                    if (updated != null) {
                        OrderTrackingSocket.broadcastStatus(orderId, "READY", updated.getPaymentStatus(),
                                "Your meal is packed & ready for pickup!");
                        OrderDispatchSocket.broadcastEvent("ORDER_READY", orderId, "Order #" + orderId + " is READY for pickup!");
                    }
                    session.setAttribute("flashSuccess", "Order #" + orderId + " marked READY for pickup.");
                }
            } else if ("rejectOrder".equals(action)) {
                int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
                if (orderId > 0) {
                    try (Connection conn = DBConnection.getConnection()) {
                        conn.setAutoCommit(false);
                        try {
                            try (PreparedStatement ps = conn.prepareStatement(
                                    "UPDATE orders SET order_status = 'CANCELLED', payment_status = IF(payment_status='PAID','REFUNDED',payment_status) WHERE order_id = ?")) {
                                ps.setInt(1, orderId);
                                ps.executeUpdate();
                            }
                            try (PreparedStatement psPay = conn.prepareStatement(
                                    "UPDATE payments SET status = 'REFUNDED' WHERE order_id = ? AND status = 'SUCCESS'")) {
                                psPay.setInt(1, orderId);
                                psPay.executeUpdate();
                            }
                            orderDAO.insertStatusHistory(conn, orderId, "CANCELLED", "Declined by kitchen — automatic refund initiated", user.getUserId());
                            conn.commit();
                        } catch (SQLException ex) {
                            conn.rollback();
                            throw ex;
                        } finally {
                            conn.setAutoCommit(true);
                        }
                    }
                    OrderTrackingSocket.broadcastStatus(orderId, "CANCELLED", "REFUNDED", "Kitchen declined order — refund issued.");
                    session.setAttribute("flashSuccess", "Order #" + orderId + " rejected & refunded.");
                }
            } else if ("toggleItem".equals(action)) {
                int itemId = ValidationUtil.parseInt(req.getParameter("itemId"), -1);
                boolean available = "true".equals(req.getParameter("available"));
                if (itemId > 0) {
                    menuDAO.toggleAvailability(itemId, available);
                    session.setAttribute("flashSuccess", "Menu item marked " + (available ? "In Stock" : "Sold Out") + ".");
                }
            } else if ("toggleKitchenOpen".equals(action) && restId > 0) {
                boolean open = "true".equals(req.getParameter("open"));
                Restaurant r = restaurantDAO.getRestaurantById(restId);
                boolean isAdmin = "ADMIN".equals(user.getRole());
                boolean owns = r != null && (isAdmin || (r.getOwnerId() != null && r.getOwnerId() == user.getUserId()));
                if (!owns) {
                    session.setAttribute("flashError", "You can only update your own kitchen.");
                } else if (!isAdmin && !r.isApproved()) {
                    session.setAttribute("flashError", "Your kitchen is still awaiting Admin approval before going live.");
                } else {
                    restaurantDAO.updateRestaurantStatus(restId, open, isAdmin ? true : r.isApproved());
                    session.setAttribute("flashSuccess", "Kitchen switched " + (open ? "OPEN" : "CLOSED") + ".");
                }
            }
        } catch (SQLException e) {
            session.setAttribute("flashError", "Kitchen action failed: " + e.getMessage());
        }

        String q = restId > 0 ? ("?restaurantId=" + restId) : "";
        resp.sendRedirect(req.getContextPath() + "/restaurant-dashboard" + q);
    }

    private Map<String, BigDecimal> loadSalesChart(int restaurantId) {
        Map<String, BigDecimal> chart = new LinkedHashMap<>();
        String sql = "SELECT DATE_FORMAT(created_at, '%b %d') AS day_lbl, COALESCE(SUM(grand_total), 0) AS rev "
                + "FROM orders WHERE restaurant_id = ? AND order_status NOT IN ('CANCELLED','FAILED') "
                + "GROUP BY DATE(created_at), day_lbl ORDER BY DATE(created_at) DESC LIMIT 7";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, restaurantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    chart.put(rs.getString("day_lbl"), rs.getBigDecimal("rev"));
                }
            }
        } catch (SQLException ignored) {
        }
        return chart;
    }
}
