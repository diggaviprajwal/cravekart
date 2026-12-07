package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;

/**
 * Abstraction for transactional HTML + plain-text emails (OTP, verification, password reset, approvals, invoices).
 */
public interface EmailProvider {

    class EmailSendResult {
        private final boolean success;
        private final String providerName;
        private final String message;

        public EmailSendResult(boolean success, String providerName, String message) {
            this.success = success;
            this.providerName = providerName;
            this.message = message;
        }

        public boolean isSuccess() { return success; }
        public String getProviderName() { return providerName; }
        public String getMessage() { return message; }
    }

    EmailSendResult sendEmail(String toEmail, String subject, String htmlBody, String textBody);

    static EmailProvider getConfigured() {
        String p = AppConfig.get("email.provider", "AUTO").toUpperCase();
        if ("BREVO".equals(p)) {
            if (AppConfig.isBrevoConfigured()) {
                return new HttpApiEmailProvider(HttpApiEmailProvider.Mode.BREVO);
            }
            return (to, subject, html, text) -> new EmailSendResult(false, "EMAIL_PROVIDER_NOT_CONFIGURED",
                    "Brevo selected but CRAVEKART_EMAIL_BREVO_APIKEY is not set.");
        }
        if ("RESEND".equals(p)) {
            if (AppConfig.isResendConfigured()) {
                return new HttpApiEmailProvider(HttpApiEmailProvider.Mode.RESEND);
            }
            return (to, subject, html, text) -> new EmailSendResult(false, "EMAIL_PROVIDER_NOT_CONFIGURED",
                    "Resend selected but CRAVEKART_EMAIL_RESEND_APIKEY is not set.");
        }
        if ("AUTO".equals(p) || "SMTP".equals(p)) {
            if (AppConfig.isBrevoConfigured()) {
                return new HttpApiEmailProvider(HttpApiEmailProvider.Mode.BREVO);
            }
            if (AppConfig.isResendConfigured()) {
                return new HttpApiEmailProvider(HttpApiEmailProvider.Mode.RESEND);
            }
            if (AppConfig.isSmtpConfigured()) {
                return new SmtpEmailProvider();
            }
        }
        return (to, subject, html, text) -> {
            if (AppConfig.isProdMode()) {
                return new EmailSendResult(false, "EMAIL_PROVIDER_NOT_CONFIGURED",
                        "Email delivery is not configured. Set CRAVEKART_EMAIL_BREVO_APIKEY (or Resend/SMTP credentials).");
            }
            String masked = to != null && to.contains("@") ? ("***@" + to.substring(to.indexOf('@') + 1)) : "***";
            System.out.println("[CraveKart DEV EMAIL] To=" + masked + " | Subject=" + subject);
            return new EmailSendResult(true, "CONSOLE_DEV", "Dev-mode email printed to server console.");
        };
    }

    static String buildBrandedHtml(String heading, String badge, String bodyHtml, String ctaLabel, String ctaUrl) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='font-family:Arial,sans-serif;max-width:560px;margin:0 auto;padding:24px;background:#FFF8F1;color:#1A120E;border-radius:16px;border:1px solid #F3E5D8'>")
          .append("<div style='display:flex;align-items:center;gap:10px;margin-bottom:18px'>")
          .append("<span style='display:inline-block;padding:6px 12px;border-radius:999px;background:#FF5200;color:#FFF;font-weight:800;font-size:12px'>CRAVEKART</span>")
          .append("<span style='font-size:12px;color:#7C6A60;font-weight:700'>").append(badge).append("</span>")
          .append("</div>")
          .append("<h2 style='margin:0 0 12px;color:#1A120E'>").append(heading).append("</h2>")
          .append("<div style='background:#FFFFFF;padding:18px;border-radius:12px;border:1px solid rgba(0,0,0,0.08);line-height:1.6'>")
          .append(bodyHtml)
          .append("</div>");
        if (ctaLabel != null && ctaUrl != null && !ctaUrl.isEmpty()) {
            sb.append("<div style='margin-top:18px'><a href='").append(ctaUrl)
              .append("' style='display:inline-block;padding:12px 22px;background:#FF5200;color:#FFF;text-decoration:none;font-weight:800;border-radius:10px'>")
              .append(ctaLabel).append("</a></div>");
        }
        sb.append("<p style='font-size:12px;color:#7C6A60;margin-top:20px'>CraveKart · Food you can almost taste. If you did not request this email, ignore it safely.</p></div>");
        return sb.toString();
    }
}
