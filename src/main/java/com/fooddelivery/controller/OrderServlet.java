package com.fooddelivery.controller;

import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.OrderItemDAO;
import com.fooddelivery.dao.PaymentDAO;
import com.fooddelivery.dao.ReviewDAO;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.OrderItemDAOImpl;
import com.fooddelivery.dao.impl.PaymentDAOImpl;
import com.fooddelivery.dao.impl.ReviewDAOImpl;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.OrderItem;
import com.fooddelivery.model.User;
import com.fooddelivery.service.OrderCheckoutService;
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
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/orders")
public class OrderServlet extends HttpServlet {

    private final OrderCheckoutService checkoutService = new OrderCheckoutService();
    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final OrderItemDAO orderItemDAO = new OrderItemDAOImpl();
    private final PaymentDAO paymentDAO = new PaymentDAOImpl();
    private final ReviewDAO reviewDAO = new ReviewDAOImpl();
    private final CartDAO cartDAO = new CartDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");

        try {
            List<Order> orders = orderDAO.getOrdersByUserId(user.getUserId());
            Map<Integer, Boolean> reviewedMap = new HashMap<>();
            for (Order o : orders) {
                o.setItems(orderItemDAO.getItemsByOrderId(o.getOrderId()));
                o.setPayment(paymentDAO.getPaymentByOrderId(o.getOrderId()));
                reviewedMap.put(o.getOrderId(), reviewDAO.hasUserReviewedOrder(o.getOrderId()));
            }
            req.setAttribute("orders", orders);
            req.setAttribute("reviewedMap", reviewedMap);
            req.getRequestDispatcher("/WEB-INF/views/order/history.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to load orders: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/order/history.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");

        if ("cancel".equals(action)) {
            int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
            try {
                boolean cancelled = orderDAO.cancelOrder(orderId, user.getUserId());
                if (cancelled) {
                    OrderTrackingSocket.broadcastStatus(orderId, "CANCELLED", "REFUNDED", "Order cancelled by customer.");
                    OrderDispatchSocket.broadcastEvent("ORDER_CANCELLED", orderId, "Order #" + orderId + " cancelled by customer.");
                    session.setAttribute("flashSuccess", "Order #" + orderId + " has been cancelled.");
                } else {
                    session.setAttribute("flashError", "Only PLACED or CONFIRMED orders can be cancelled.");
                }
            } catch (SQLException e) {
                session.setAttribute("flashError", "Could not cancel order: " + e.getMessage());
            }
            resp.sendRedirect(req.getContextPath() + "/orders");
            return;
        }

        if ("reorder".equals(action)) {
            int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
            try {
                Order prev = orderDAO.getOrderById(orderId);
                if (prev == null || prev.getUserId() != user.getUserId()) {
                    session.setAttribute("flashError", "Order not found.");
                    resp.sendRedirect(req.getContextPath() + "/orders");
                    return;
                }
                List<OrderItem> prevItems = orderItemDAO.getItemsByOrderId(orderId);
                cartDAO.clearCart(user.getUserId());
                for (OrderItem oi : prevItems) {
                    cartDAO.addOrIncrementItem(user.getUserId(), oi.getItemId(), oi.getQuantity(), true);
                }
                session.setAttribute("cartCount", cartDAO.getCartItemCount(user.getUserId()));
                session.setAttribute("flashSuccess", "Items from Order #" + orderId + " added to your cart!");
                resp.sendRedirect(req.getContextPath() + "/cart");
                return;
            } catch (SQLException e) {
                session.setAttribute("flashError", "Reorder failed: " + e.getMessage());
                resp.sendRedirect(req.getContextPath() + "/orders");
                return;
            }
        }

        // Place new order
        int addressId = ValidationUtil.parseInt(req.getParameter("addressId"), -1);
        String paymentMethod = ValidationUtil.trimOrNull(req.getParameter("paymentMethod"));
        String specialInstructions = ValidationUtil.trimOrNull(req.getParameter("specialInstructions"));
        String appliedCoupon = (String) session.getAttribute("appliedCoupon");
        boolean craveOne = Boolean.TRUE.equals(session.getAttribute("craveOneActive"));
        java.math.BigDecimal tipAmount = ValidationUtil.parseBigDecimal(req.getParameter("tipAmount"), java.math.BigDecimal.ZERO);
        java.sql.Timestamp scheduledFor = parseScheduleSlot(req.getParameter("scheduleSlot"), req.getParameter("customScheduleTime"));

        try {
            int orderId = checkoutService.placeOrder(user.getUserId(), addressId, paymentMethod, specialInstructions, appliedCoupon, craveOne, tipAmount, scheduledFor);
            session.setAttribute("cartCount", 0);
            session.removeAttribute("appliedCoupon");
            if ("COD".equalsIgnoreCase(paymentMethod)) {
                session.setAttribute("flashSuccess", "Order #" + orderId + " confirmed! Track your meal live below.");
                resp.sendRedirect(req.getContextPath() + "/track?orderId=" + orderId);
            } else {
                resp.sendRedirect(req.getContextPath() + "/payment?orderId=" + orderId);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute("flashError", e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/checkout");
        } catch (SQLException e) {
            session.setAttribute("flashError", "Order placement failed: " + e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/checkout");
        }
    }

    private java.sql.Timestamp parseScheduleSlot(String slot, String customVal) {
        if (ValidationUtil.isBlank(slot) || "asap".equalsIgnoreCase(slot)) return null;
        long now = System.currentTimeMillis();
        if ("plus1h".equalsIgnoreCase(slot)) {
            return new java.sql.Timestamp(now + 60L * 60000L);
        }
        if ("plus3h".equalsIgnoreCase(slot)) {
            return new java.sql.Timestamp(now + 180L * 60000L);
        }
        if ("custom".equalsIgnoreCase(slot) && !ValidationUtil.isBlank(customVal)) {
            try {
                java.time.LocalDateTime ldt = java.time.LocalDateTime.parse(customVal.trim());
                return java.sql.Timestamp.valueOf(ldt);
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
