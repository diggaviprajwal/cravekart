package com.fooddelivery.controller;

import com.fooddelivery.model.User;
import com.fooddelivery.service.OtpService;
import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.JsonUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Admin-only OTP & auth provider diagnostic health endpoint (GET /api/health/otp).
 */
@WebServlet("/api/health/otp")
public class OtpHealthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (user == null || !"ADMIN".equals(user.getRole())) {
            resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Admin access required for OTP health diagnostics.\"}");
            return;
        }

        resp.getWriter().write("{"
                + "\"ok\":true,"
                + "\"appMode\":" + JsonUtil.quote(AppConfig.getAppMode()) + ","
                + "\"smsProvider\":" + JsonUtil.quote(AppConfig.get("sms.provider", "CONSOLE")) + ","
                + "\"smsConfigured\":" + AppConfig.isSmsConfigured() + ","
                + "\"emailConfigured\":" + AppConfig.isEmailConfigured() + ","
                + "\"brevoConfigured\":" + AppConfig.isBrevoConfigured() + ","
                + "\"resendConfigured\":" + AppConfig.isResendConfigured() + ","
                + "\"smtpConfigured\":" + AppConfig.isSmtpConfigured() + ","
                + "\"firebaseConfigured\":" + AppConfig.isFirebasePhoneConfigured() + ","
                + "\"googleOAuthConfigured\":" + AppConfig.isGoogleOAuthConfigured() + ","
                + "\"lastSendOk\":" + OtpService.isLastSendOk() + ","
                + "\"lastSendProvider\":" + JsonUtil.quote(OtpService.getLastSendProvider()) + ","
                + "\"lastSendSummary\":" + JsonUtil.quote(OtpService.getLastSendSummary()) + ","
                + "\"lastSendAtMs\":" + OtpService.getLastSendAtMs()
                + "}");
    }
}
