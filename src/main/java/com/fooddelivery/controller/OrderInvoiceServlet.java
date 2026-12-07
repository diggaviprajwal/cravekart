package com.fooddelivery.controller;

import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.OrderItemDAO;
import com.fooddelivery.dao.PaymentDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.OrderItemDAOImpl;
import com.fooddelivery.dao.impl.PaymentDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.OrderItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.EmailProvider;
import com.fooddelivery.service.TrackingAuthService;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Printable & emailable GST Order Tax Invoice (/invoice?orderId=...).
 */
@WebServlet("/invoice")
public class OrderInvoiceServlet extends HttpServlet {

    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final OrderItemDAO itemDAO = new OrderItemDAOImpl();
    private final PaymentDAO paymentDAO = new PaymentDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User user = session != null ? (User) session.getAttribute("loggedUser") : null;
        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);

        try {
            Order order = orderDAO.getOrderById(orderId);
            if (order == null || !TrackingAuthService.canAccessOrder(user, orderId, null)) {
                resp.sendRedirect(req.getContextPath() + "/orders");
                return;
            }
            order.setItems(itemDAO.getItemsByOrderId(orderId));
            order.setPayment(paymentDAO.getPaymentByOrderId(orderId));
            Restaurant rest = restaurantDAO.getRestaurantById(order.getRestaurantId());
            req.setAttribute("order", order);
            req.setAttribute("restaurant", rest);
            req.getRequestDispatcher("/WEB-INF/views/order/invoice.jsp").forward(req, resp);
        } catch (SQLException e) {
            resp.sendRedirect(req.getContextPath() + "/orders");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User user = session != null ? (User) session.getAttribute("loggedUser") : null;
        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);

        try {
            Order order = orderDAO.getOrderById(orderId);
            if (order == null || user == null || !TrackingAuthService.canAccessOrder(user, orderId, null)) {
                resp.sendRedirect(req.getContextPath() + "/orders");
                return;
            }
            order.setItems(itemDAO.getItemsByOrderId(orderId));
            StringBuilder rows = new StringBuilder();
            for (OrderItem it : order.getItems()) {
                rows.append("<li>").append(it.getQuantity()).append("x ")
                    .append(ValidationUtil.escapeHtml(it.getItemName())).append(" — ₹").append(it.getSubtotal()).append("</li>");
            }
            String html = EmailProvider.buildBrandedHtml(
                    "Tax Invoice · Order #" + orderId,
                    "RECEIPT",
                    "<p>Kitchen: <strong>" + ValidationUtil.escapeHtml(order.getRestaurantName()) + "</strong></p>"
                    + "<ul>" + rows + "</ul>"
                    + "<p><strong>Grand Total Paid: ₹" + order.getGrandTotal() + "</strong></p>",
                    null, null);
            EmailProvider.EmailSendResult er = EmailProvider.getConfigured().sendEmail(
                    user.getEmail(), "Your CraveKart Invoice #" + orderId, html,
                    "CraveKart Invoice #" + orderId + " | Total: ₹" + order.getGrandTotal());
            session.setAttribute(er.isSuccess() ? "flashSuccess" : "flashError", er.getMessage());
            resp.sendRedirect(req.getContextPath() + "/invoice?orderId=" + orderId);
        } catch (SQLException e) {
            resp.sendRedirect(req.getContextPath() + "/orders");
        }
    }
}
