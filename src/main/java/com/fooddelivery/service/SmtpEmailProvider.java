package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import java.util.Properties;

/**
 * Real SMTP sender using Jakarta Mail (Gmail App Password on port 587 STARTTLS, or SendGrid/SES/Resend).
 */
public class SmtpEmailProvider implements EmailProvider {

    @Override
    public EmailSendResult sendEmail(String toEmail, String subject, String htmlBody, String textBody) {
        String host = AppConfig.get("email.smtp.host", "smtp.gmail.com");
        String port = AppConfig.get("email.smtp.port", "587");
        String username = AppConfig.getSmtpUsername();
        String password = AppConfig.getSmtpPassword();
        String from = AppConfig.get("email.from", username);
        boolean starttls = AppConfig.getBoolean("email.smtp.starttls", true);

        if (username.isEmpty() || password.isEmpty()) {
            return new EmailSendResult(false, "SMTP", "SMTP email credentials missing (set mail.smtp.user & mail.smtp.password).");
        }

        try {
            Properties props = new Properties();
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", String.valueOf(starttls));
            props.put("mail.smtp.host", host);
            props.put("mail.smtp.port", port);
            props.put("mail.smtp.connectiontimeout", "10000");
            props.put("mail.smtp.timeout", "10000");

            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password);
                }
            });

            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
            message.setSubject(subject, "UTF-8");

            MimeBodyPart textPart = new MimeBodyPart();
            textPart.setText(textBody != null ? textBody : subject, "UTF-8");
            MimeBodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(htmlBody != null ? htmlBody : textBody, "text/html; charset=UTF-8");

            MimeMultipart multipart = new MimeMultipart("alternative");
            multipart.addBodyPart(textPart);
            multipart.addBodyPart(htmlPart);
            message.setContent(multipart);

            Transport.send(message);
            return new EmailSendResult(true, "SMTP_GMAIL", "Email sent successfully via " + host);
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            if (msg.contains("Couldn't connect") || msg.contains("timeout") || msg.contains("timed out")) {
                msg += " — Note: Free cloud hosts (including Render Free tier) block outbound SMTP ports 465/587. Set CRAVEKART_EMAIL_BREVO_APIKEY or CRAVEKART_EMAIL_RESEND_APIKEY to send via HTTPS (port 443).";
            }
            return new EmailSendResult(false, "SMTP_GMAIL", "SMTP delivery failed: " + msg);
        }
    }
}
