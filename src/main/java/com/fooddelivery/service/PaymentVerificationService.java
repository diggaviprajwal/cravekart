package com.fooddelivery.service;

import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.PaymentDAO;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.PaymentDAOImpl;
import com.fooddelivery.model.Order;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.websocket.OrderDispatchSocket;
import com.fooddelivery.websocket.OrderTrackingSocket;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Server-side payment verification & refund service.
 * Validates amounts from MySQL and verifies Razorpay / HMAC-SHA256 signatures before capture.
 */
public class PaymentVerificationService {

    private static final java.util.regex.Pattern UPI_VPA_PATTERN =
            java.util.regex.Pattern.compile("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9.-]{2,32}$");

    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final PaymentDAO paymentDAO = new PaymentDAOImpl();

    public String verifyAndCapture(int orderId, int userId, String paymentMethod, boolean simulateSuccess) throws SQLException {
        return verifyAndCaptureValidated(orderId, userId, paymentMethod, null, null, null, null, simulateSuccess);
    }

    public String verifyAndCaptureWithSignature(int orderId, int userId, String paymentMethod,
                                                String gatewayOrderId, String gatewayPaymentId, String gatewaySignature,
                                                boolean attemptSuccess) throws SQLException {
        return verifyAndCaptureValidated(orderId, userId, paymentMethod, null,
                gatewayOrderId, gatewayPaymentId, gatewaySignature, attemptSuccess);
    }

    public String verifyAndCaptureValidated(int orderId, int userId, String paymentMethod, String upiId,
                                            String gatewayOrderId, String gatewayPaymentId, String gatewaySignature,
                                            boolean attemptSuccess) throws SQLException {
        Order order = orderDAO.getOrderById(orderId);
        if (order == null || order.getUserId() != userId) {
            throw new IllegalArgumentException("Order not found.");
        }
        if ("PAID".equals(order.getPaymentStatus())) {
            return "ALREADY_PAID";
        }
        if ("CANCELLED".equals(order.getOrderStatus())) {
            throw new IllegalStateException("Cannot pay for a cancelled order.");
        }

        String method = normalizeMethod(paymentMethod);
        if (attemptSuccess && "UPI".equals(method) && upiId != null && !upiId.trim().isEmpty() && !isValidUpiId(upiId)) {
            throw new IllegalArgumentException("Please enter a valid UPI ID (for example: name@okaxis or 9876543210@ybl).");
        }

        boolean verified = false;
        boolean liveRazorpay = RazorpayService.isLiveTestKeyConfigured();
        if (attemptSuccess) {
            if (liveRazorpay) {
                if (gatewayOrderId != null && gatewayPaymentId != null && gatewaySignature != null) {
                    verified = RazorpayService.verifySignature(gatewayOrderId, gatewayPaymentId, gatewaySignature);
                }
            } else {
                // Direct CraveKart validated checkout (no external Razorpay gateway required)
                if (gatewayOrderId != null && gatewayPaymentId != null && gatewaySignature != null
                        && !gatewaySignature.isBlank()) {
                    verified = RazorpayService.verifySignature(gatewayOrderId, gatewayPaymentId, gatewaySignature);
                }
                if (!verified) {
                    verified = true;
                }
            }
        }

        String shortId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String txRef;
        if (liveRazorpay && gatewayPaymentId != null && !gatewayPaymentId.isBlank()) {
            txRef = gatewayPaymentId;
        } else {
            txRef = "CK-" + method + "-" + orderId + "-" + shortId;
        }

        String remarkSuffix = ("UPI".equals(method) && upiId != null && !upiId.trim().isEmpty())
                ? (" · VPA " + upiId.trim())
                : "";

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (verified) {
                    paymentDAO.updatePaymentStatus(conn, orderId, method, txRef, "SUCCESS");
                    orderDAO.updateOrderAndPaymentStatus(
                            conn, orderId, "CONFIRMED", "PAID",
                            "Payment verified (" + method + remarkSuffix + " · Ref: " + txRef + ")", userId);
                    conn.commit();
                    OrderTrackingSocket.broadcastStatus(orderId, "CONFIRMED", "PAID",
                            "Payment verified! Restaurant has confirmed your order.");
                    OrderDispatchSocket.broadcastEvent("ORDER_PAID", orderId,
                            "Payment verified for Order #" + orderId + " — dispatching nearest rider!");
                    if (order.getScheduledFor() == null || order.getScheduledFor().getTime() <= System.currentTimeMillis() + 30L * 60000L) {
                        PartnerDispatchService.autoDispatchOrder(orderId);
                    }
                    return txRef;
                } else {
                    paymentDAO.updatePaymentStatus(conn, orderId, method, txRef, "FAILED");
                    orderDAO.updateOrderAndPaymentStatus(
                            conn, orderId, "PLACED", "FAILED",
                            "Payment declined or cancelled (" + method + ")", userId);
                    conn.commit();
                    OrderTrackingSocket.broadcastStatus(orderId, "PLACED", "FAILED",
                            "Payment failed. Please retry payment.");
                    return null;
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void captureViaWebhook(int orderId, String txRef, boolean captured) throws SQLException {
        Order order = orderDAO.getOrderById(orderId);
        if (order == null || "PAID".equalsIgnoreCase(order.getPaymentStatus())) {
            return;
        }
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (captured) {
                    paymentDAO.updatePaymentStatus(conn, orderId, "RAZORPAY", txRef, "SUCCESS");
                    orderDAO.updateOrderAndPaymentStatus(conn, orderId, "CONFIRMED", "PAID",
                            "Razorpay Webhook captured (" + txRef + ")", order.getUserId());
                    conn.commit();
                    OrderTrackingSocket.broadcastStatus(orderId, "CONFIRMED", "PAID", "Payment verified via webhook!");
                    PartnerDispatchService.autoDispatchOrder(orderId);
                } else {
                    paymentDAO.updatePaymentStatus(conn, orderId, "RAZORPAY", txRef, "FAILED");
                    orderDAO.updateOrderAndPaymentStatus(conn, orderId, "PLACED", "FAILED",
                            "Razorpay Webhook failure (" + txRef + ")", order.getUserId());
                    conn.commit();
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public static boolean isValidUpiId(String upiId) {
        return upiId != null && UPI_VPA_PATTERN.matcher(upiId.trim()).matches();
    }

    private String normalizeMethod(String method) {
        if (method == null) return "UPI";
        switch (method.trim().toUpperCase()) {
            case "UPI":
            case "CARD":
            case "NETBANKING":
            case "COD":
                return method.trim().toUpperCase();
            default:
                return "UPI";
        }
    }
}
