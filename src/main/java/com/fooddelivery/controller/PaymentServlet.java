package com.fooddelivery.controller;

import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.PaymentDAO;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.PaymentDAOImpl;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Payment;
import com.fooddelivery.model.User;
import com.fooddelivery.service.PaymentVerificationService;
import com.fooddelivery.service.RazorpayService;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet("/payment")
public class PaymentServlet extends HttpServlet {

    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final PaymentDAO paymentDAO = new PaymentDAOImpl();
    private final PaymentVerificationService paymentService = new PaymentVerificationService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");
        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);

        try {
            Order order = orderDAO.getOrderById(orderId);
            if (order == null || order.getUserId() != user.getUserId()) {
                resp.sendRedirect(req.getContextPath() + "/orders");
                return;
            }
            Payment payment = paymentDAO.getPaymentByOrderId(orderId);
            String rzpOrderId = RazorpayService.createGatewayOrderToken(orderId, order.getGrandTotal());
            String demoPayId = "pay_ck_" + orderId + "_" + (System.currentTimeMillis() % 10000);
            String demoSig = RazorpayService.generateDemoSignature(rzpOrderId, demoPayId);

            req.setAttribute("order", order);
            req.setAttribute("payment", payment);
            req.setAttribute("isRazorpayLive", RazorpayService.isLiveTestKeyConfigured());
            req.setAttribute("razorpayKeyId", RazorpayService.getPublicKeyId());
            req.setAttribute("rzpOrderId", rzpOrderId);
            req.setAttribute("demoPayId", demoPayId);
            req.setAttribute("demoSignature", demoSig);
            req.getRequestDispatcher("/WEB-INF/views/payment/gateway.jsp").forward(req, resp);
        } catch (SQLException e) {
            session.setAttribute("flashError", "Unable to open payment gateway: " + e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/orders");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");
        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
        String paymentMethod = ValidationUtil.trimOrNull(req.getParameter("paymentMethod"));
        String upiId = ValidationUtil.trimOrNull(req.getParameter("upiId"));
        String outcome = req.getParameter("outcome");
        boolean attemptSuccess = !"fail".equalsIgnoreCase(outcome);

        String rzpOrderId = ValidationUtil.trimOrNull(req.getParameter("razorpay_order_id"));
        String rzpPayId = ValidationUtil.trimOrNull(req.getParameter("razorpay_payment_id"));
        String rzpSig = ValidationUtil.trimOrNull(req.getParameter("razorpay_signature"));

        try {
            String txRef = paymentService.verifyAndCaptureValidated(
                    orderId, user.getUserId(), paymentMethod, upiId, rzpOrderId, rzpPayId, rzpSig, attemptSuccess);
            if (txRef != null) {
                session.setAttribute("flashSuccess", "Payment confirmed (" + txRef + ")! Your order is confirmed.");
                resp.sendRedirect(req.getContextPath() + "/track?orderId=" + orderId + "&confirmed=1");
            } else {
                session.setAttribute("flashError", "Payment declined. You can retry with UPI or another payment method.");
                resp.sendRedirect(req.getContextPath() + "/payment?orderId=" + orderId);
            }
        } catch (IllegalArgumentException e) {
            session.setAttribute("flashError", e.getMessage());
            if (orderId > 0 && !"Order not found.".equals(e.getMessage())) {
                resp.sendRedirect(req.getContextPath() + "/payment?orderId=" + orderId);
            } else {
                resp.sendRedirect(req.getContextPath() + "/orders");
            }
        } catch (IllegalStateException e) {
            session.setAttribute("flashError", e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/orders");
        } catch (SQLException e) {
            session.setAttribute("flashError", "Payment verification error: " + e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/payment?orderId=" + orderId);
        }
    }
}
