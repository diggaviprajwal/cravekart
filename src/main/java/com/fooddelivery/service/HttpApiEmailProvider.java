package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.JsonUtil;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * HTTPS REST transactional email sender (port 443) for cloud hosts like Render Free tier
 * that block outbound SMTP ports 25/465/587. Supports Brevo (300/day free) and Resend.
 */
public class HttpApiEmailProvider implements EmailProvider {

    public enum Mode {
        BREVO, RESEND
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final Mode mode;

    public HttpApiEmailProvider(Mode mode) {
        this.mode = mode;
    }

    @Override
    public EmailSendResult sendEmail(String toEmail, String subject, String htmlBody, String textBody) {
        if (toEmail == null || toEmail.trim().isEmpty()) {
            return new EmailSendResult(false, mode.name(), "Recipient email address is required.");
        }
        String cleanTo = toEmail.trim();
        String safeSubject = subject != null ? subject : "CraveKart Notification";
        String safeText = textBody != null ? textBody : safeSubject;
        String safeHtml = htmlBody != null ? htmlBody : safeText;

        if (mode == Mode.BREVO) {
            return sendViaBrevo(cleanTo, safeSubject, safeHtml, safeText);
        }
        return sendViaResend(cleanTo, safeSubject, safeHtml, safeText);
    }

    private EmailSendResult sendViaBrevo(String toEmail, String subject, String htmlBody, String textBody) {
        String apiKey = AppConfig.get("email.brevo.apiKey", "");
        String fromEmail = AppConfig.get("email.brevo.from", AppConfig.get("email.from", AppConfig.getSmtpUsername()));
        if (apiKey.isEmpty() || fromEmail.isEmpty()) {
            return new EmailSendResult(false, "BREVO_HTTP",
                    "Brevo requires CRAVEKART_EMAIL_BREVO_APIKEY and verified sender CRAVEKART_EMAIL_BREVO_FROM (or CRAVEKART_EMAIL_FROM).");
        }

        String json = "{"
                + "\"sender\":{\"name\":\"CraveKart\",\"email\":" + JsonUtil.quote(fromEmail) + "},"
                + "\"to\":[{\"email\":" + JsonUtil.quote(toEmail) + "}],"
                + "\"subject\":" + JsonUtil.quote(subject) + ","
                + "\"htmlContent\":" + JsonUtil.quote(htmlBody) + ","
                + "\"textContent\":" + JsonUtil.quote(textBody)
                + "}";

        return postJson("https://api.brevo.com/v3/smtp/email", "api-key", apiKey, json, "BREVO_HTTP");
    }

    private EmailSendResult sendViaResend(String toEmail, String subject, String htmlBody, String textBody) {
        String apiKey = AppConfig.get("email.resend.apiKey", "");
        if (apiKey.isEmpty()) {
            return new EmailSendResult(false, "RESEND_HTTP", "Resend API key missing (CRAVEKART_EMAIL_RESEND_APIKEY).");
        }
        String rawFrom = AppConfig.get("email.from", "onboarding@resend.dev");
        String formattedFrom = rawFrom.contains("<") ? rawFrom : ("CraveKart <" + rawFrom + ">");

        String json = "{"
                + "\"from\":" + JsonUtil.quote(formattedFrom) + ","
                + "\"to\":[" + JsonUtil.quote(toEmail) + "],"
                + "\"subject\":" + JsonUtil.quote(subject) + ","
                + "\"html\":" + JsonUtil.quote(htmlBody) + ","
                + "\"text\":" + JsonUtil.quote(textBody)
                + "}";

        return postJson("https://api.resend.com/emails", "Authorization", "Bearer " + apiKey, json, "RESEND_HTTP");
    }

    private EmailSendResult postJson(String endpoint, String authHeader, String authValue, String jsonBody, String providerLabel) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(12))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header(authHeader, authValue)
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return new EmailSendResult(true, providerLabel, "Email sent successfully via " + providerLabel + " (HTTPS 443).");
            }
            String errBody = res.body() != null ? res.body().replaceAll("[\\r\\n]+", " ") : "";
            if (errBody.length() > 200) {
                errBody = errBody.substring(0, 200) + "...";
            }
            return new EmailSendResult(false, providerLabel,
                    providerLabel + " rejected request (HTTP " + res.statusCode() + "): " + errBody);
        } catch (Exception e) {
            return new EmailSendResult(false, providerLabel, providerLabel + " delivery failed: " + e.getMessage());
        }
    }
}
