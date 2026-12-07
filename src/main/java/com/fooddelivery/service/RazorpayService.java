package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles Razorpay Checkout order creation, HMAC-SHA256 payment signature verification,
 * and webhook signature verification. Falls back cleanly to local HMAC signing only in app.mode=dev.
 */
public final class RazorpayService {

    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"(order_[^\"]+)\"");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private RazorpayService() {
    }

    public static String getPublicKeyId() {
        return AppConfig.get("payment.razorpay.keyId", "");
    }

    public static boolean isLiveTestKeyConfigured() {
        return AppConfig.isRazorpayConfigured();
    }

    private static String getEffectiveSecret() {
        String s = AppConfig.get("payment.razorpay.keySecret", "");
        if (!s.isEmpty()) {
            return s;
        }
        return AppConfig.isDevMode() ? AppConfig.getTrackingTokenSecret() : "";
    }

    public static String createGatewayOrderToken(int orderId, BigDecimal amount) {
        if (isLiveTestKeyConfigured()) {
            try {
                long paise = Math.max(100L, amount.movePointRight(2).longValue());
                String body = "{\"amount\":" + paise + ",\"currency\":\"INR\",\"receipt\":\"ck_order_" + orderId + "\"}";
                String creds = getPublicKeyId() + ":" + AppConfig.get("payment.razorpay.keySecret", "");
                String auth = Base64.getEncoder().encodeToString(creds.getBytes(StandardCharsets.UTF_8));
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.razorpay.com/v1/orders"))
                        .header("Authorization", "Basic " + auth)
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(10))
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    Matcher m = ID_PATTERN.matcher(resp.body());
                    if (m.find()) {
                        return m.group(1);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return "order_ck_" + orderId + "_" + amount.movePointRight(2).longValue();
    }

    public static String computeHmacSha256(String data, String secret) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalStateException("Payment secret is not configured.");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }

    public static String generateDemoSignature(String gatewayOrderId, String gatewayPaymentId) {
        String secret = getEffectiveSecret();
        if (secret.isEmpty()) return "";
        return computeHmacSha256(gatewayOrderId + "|" + gatewayPaymentId, secret);
    }

    public static boolean verifySignature(String gatewayOrderId, String gatewayPaymentId, String signature) {
        if (gatewayOrderId == null || gatewayPaymentId == null || signature == null) {
            return false;
        }
        String secret = getEffectiveSecret();
        if (secret.isEmpty()) {
            return false;
        }
        String expected = computeHmacSha256(gatewayOrderId + "|" + gatewayPaymentId, secret);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public static boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        String webhookSecret = AppConfig.get("payment.razorpay.webhookSecret", "");
        if (webhookSecret.isEmpty()) {
            webhookSecret = AppConfig.get("payment.razorpay.keySecret", "");
        }
        if (webhookSecret.isEmpty() || rawBody == null || signatureHeader == null) {
            return false;
        }
        String expected = computeHmacSha256(rawBody, webhookSecret);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }
}
