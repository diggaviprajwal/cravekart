package com.fooddelivery.controller;

import com.fooddelivery.service.PaymentVerificationService;
import com.fooddelivery.service.RazorpayService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Razorpay Webhook endpoint (/api/razorpay/webhook) verifying X-Razorpay-Signature HMAC-SHA256
 * with idempotent payment capture & status update.
 */
@WebServlet("/api/razorpay/webhook")
public class RazorpayWebhookServlet extends HttpServlet {

    private static final Pattern ORDER_RECEIPT_P = Pattern.compile("ck_order_([0-9]+)");
    private static final Pattern PAY_ID_P = Pattern.compile("\"(pay_[^\"]+)\"");

    private final PaymentVerificationService paymentService = new PaymentVerificationService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        String sig = req.getHeader("X-Razorpay-Signature");
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }
        String rawBody = sb.toString();

        if (!RazorpayService.verifyWebhookSignature(rawBody, sig)) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Invalid webhook signature\"}");
            return;
        }

        Matcher mo = ORDER_RECEIPT_P.matcher(rawBody);
        if (!mo.find()) {
            resp.getWriter().write("{\"ok\":true,\"ignored\":true}");
            return;
        }
        int orderId = Integer.parseInt(mo.group(1));
        Matcher mp = PAY_ID_P.matcher(rawBody);
        String txRef = mp.find() ? mp.group(1) : ("RZP-WH-" + orderId);

        try {
            if (rawBody.contains("payment.captured") || rawBody.contains("order.paid")) {
                paymentService.captureViaWebhook(orderId, txRef, true);
            } else if (rawBody.contains("payment.failed")) {
                paymentService.captureViaWebhook(orderId, txRef, false);
            }
            resp.getWriter().write("{\"ok\":true}");
        } catch (Exception e) {
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"ok\":false}");
        }
    }
}
