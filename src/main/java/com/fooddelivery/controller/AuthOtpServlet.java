package com.fooddelivery.controller;

import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.service.OtpService;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.PasswordUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Smart Phone (+91 SMS) and Email (Gmail SMTP) OTP sign-in and auto-signup endpoint.
 */
@WebServlet(urlPatterns = {"/auth/otp", "/auth/send-otp", "/auth/verify-otp"})
public class AuthOtpServlet extends HttpServlet {

    private final UserDAO userDAO = new UserDAOImpl();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        String action = ValidationUtil.trimOrNull(req.getParameter("action"));
        if (action == null) {
            String sp = req.getServletPath();
            if ("/auth/send-otp".equals(sp)) action = "sendOtp";
            else if ("/auth/verify-otp".equals(sp)) action = "verifyOtp";
        }
        String identifier = ValidationUtil.trimOrNull(req.getParameter("identifier"));
        String channel = ValidationUtil.trimOrNull(req.getParameter("channel"));
        String next = ValidationUtil.trimOrNull(req.getParameter("next"));

        if ("verifyFirebaseOtp".equals(action)) {
            String fbToken = ValidationUtil.trimOrNull(req.getParameter("firebaseIdToken"));
            com.fooddelivery.service.FirebasePhoneVerifier.VerifiedPhone vp =
                    com.fooddelivery.service.FirebasePhoneVerifier.verifyIdToken(fbToken);
            if (vp == null || vp.getPhone() == null) {
                resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                resp.getWriter().write("{\"ok\":false,\"error\":\"Firebase phone verification failed or expired.\"}");
                return;
            }
            identifier = vp.getPhone();
            channel = "PHONE";
            try {
                User user = userDAO.findByPhone(identifier);
                if (user == null) {
                    String fn = ValidationUtil.trimOrNull(req.getParameter("fullName"));
                    User u = new User();
                    u.setFullName(!ValidationUtil.isBlank(fn) ? fn : "CraveKart Diner");
                    u.setPhone(identifier);
                    u.setEmail(identifier.replace("+", "u") + "@phone.cravekart.local");
                    u.setPhoneVerified(true);
                    u.setPasswordHash(PasswordUtil.hashPassword(java.util.UUID.randomUUID().toString()));
                    u.setRole("CUSTOMER");
                    u.setActive(true);
                    u.setAuthProvider("FIREBASE_OTP");
                    u.setUserId(userDAO.createUser(u));
                    user = u;
                } else {
                    userDAO.markPhoneVerified(user.getUserId());
                }
                AuthService.establishSession(req, user, "FIREBASE_PHONE_OTP");
                resp.getWriter().write("{\"ok\":true,\"redirectUrl\":"
                        + JsonUtil.quote(AuthService.resolveRoleRedirect(req, user, next)) + "}");
            } catch (SQLException e) {
                System.err.println("[CraveKart OTP] SQL error during Firebase verification: " + e.getMessage());
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                resp.getWriter().write("{\"ok\":false,\"error\":\"Database error completing Firebase sign-in.\"}");
            }
            return;
        }

        if (ValidationUtil.isBlank(identifier)) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Enter your mobile number or email address.\"}");
            return;
        }

        if (channel == null) {
            channel = identifier.contains("@") ? "EMAIL" : "PHONE";
        }

        try {
            if ("lookup".equals(action)) {
                User existing = findByIdentifier(identifier, channel);
                String norm = "EMAIL".equalsIgnoreCase(channel)
                        ? identifier.trim().toLowerCase()
                        : OtpService.normalizePhone(identifier);
                if (norm == null) {
                    resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    resp.getWriter().write("{\"ok\":false,\"error\":\"Enter a valid 10-digit mobile number or email.\"}");
                    return;
                }
                resp.getWriter().write("{"
                        + "\"ok\":true,"
                        + "\"exists\":" + (existing != null) + ","
                        + "\"channel\":" + JsonUtil.quote(channel.toUpperCase()) + ","
                        + "\"normalized\":" + JsonUtil.quote(norm)
                        + "}");
                return;
            }

            if ("send".equals(action) || "sendOtp".equals(action)) {
                OtpService.OtpResult res = OtpService.sendOtp(identifier, channel, "AUTH", req.getRemoteAddr());
                if (!res.isOk()) {
                    boolean unconfigured = "SMS_PROVIDER_NOT_CONFIGURED".equals(res.getErrorCode())
                            || "EMAIL_PROVIDER_NOT_CONFIGURED".equals(res.getErrorCode());
                    resp.setStatus(unconfigured ? HttpServletResponse.SC_SERVICE_UNAVAILABLE
                            : (res.getCooldownSeconds() > 0 ? 429 : HttpServletResponse.SC_BAD_REQUEST));
                }
                User existing = findByIdentifier(identifier, channel);
                resp.getWriter().write("{"
                        + "\"ok\":" + res.isOk() + ","
                        + "\"exists\":" + (existing != null) + ","
                        + "\"channel\":" + JsonUtil.quote(channel.toUpperCase()) + ","
                        + "\"cooldownSeconds\":" + res.getCooldownSeconds() + ","
                        + "\"provider\":" + JsonUtil.quote(res.getProvider()) + ","
                        + "\"errorCode\":" + JsonUtil.quote(res.getErrorCode()) + ","
                        + "\"devOtp\":" + JsonUtil.quote(res.getDevOtp()) + ","
                        + "\"message\":" + JsonUtil.quote(res.getMessage()) + ","
                        + "\"error\":" + (res.isOk() ? "null" : JsonUtil.quote(res.getMessage()))
                        + "}");
                return;
            }

            if ("verify".equals(action) || "verifyOtp".equals(action)) {
                String otp = ValidationUtil.trimOrNull(req.getParameter("otp"));
                String fullName = ValidationUtil.trimOrNull(req.getParameter("fullName"));
                OtpService.OtpResult vr = OtpService.verifyOtp(identifier, channel, otp);
                if (!vr.isOk()) {
                    AuthService.recordLoginHistory(null, identifier, "OTP_" + channel.toUpperCase(),
                            req.getRemoteAddr(), req.getHeader("User-Agent"), false);
                    resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    resp.getWriter().write("{"
                            + "\"ok\":false,"
                            + "\"remainingAttempts\":" + vr.getRemainingAttempts() + ","
                            + "\"error\":" + JsonUtil.quote(vr.getMessage())
                            + "}");
                    return;
                }

                User user = findByIdentifier(identifier, channel);
                if (user == null) {
                    if (ValidationUtil.isBlank(fullName)) {
                        fullName = "EMAIL".equalsIgnoreCase(channel)
                                ? identifier.split("@")[0]
                                : "CraveKart Diner";
                    }
                    User u = new User();
                    u.setFullName(fullName);
                    if ("EMAIL".equalsIgnoreCase(channel)) {
                        u.setEmail(identifier.trim().toLowerCase());
                        u.setPhone(null);
                        u.setEmailVerified(true);
                    } else {
                        String phoneNorm = OtpService.normalizePhone(identifier);
                        u.setPhone(phoneNorm);
                        u.setEmail(phoneNorm.replace("+", "u") + "@phone.cravekart.local");
                        u.setPhoneVerified(true);
                    }
                    u.setPasswordHash(PasswordUtil.hashPassword(java.util.UUID.randomUUID().toString()));
                    u.setRole("CUSTOMER");
                    u.setActive(true);
                    u.setAuthProvider("OTP");
                    int newId = userDAO.createUser(u);
                    u.setUserId(newId);
                    user = u;
                } else {
                    if (!user.isActive()) {
                        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        resp.getWriter().write("{\"ok\":false,\"error\":\"Account deactivated. Contact support.\"}");
                        return;
                    }
                    if ("EMAIL".equalsIgnoreCase(channel)) {
                        userDAO.markEmailVerified(user.getUserId());
                        user.setEmailVerified(true);
                    } else {
                        userDAO.markPhoneVerified(user.getUserId());
                        user.setPhoneVerified(true);
                    }
                }

                AuthService.establishSession(req, user, "OTP_" + channel.toUpperCase());
                String redirectUrl = AuthService.resolveRoleRedirect(req, user, next);
                resp.getWriter().write("{"
                        + "\"ok\":true,"
                        + "\"redirectUrl\":" + JsonUtil.quote(redirectUrl) + ","
                        + "\"message\":\"Verified & signed in cleanly!\""
                        + "}");
                return;
            }

            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Unsupported OTP action.\"}");
        } catch (SQLException e) {
            System.err.println("[CraveKart OTP] Database error: " + e.getMessage());
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Database error while processing OTP. Check Tomcat log.\"}");
        }
    }

    private User findByIdentifier(String identifier, String channel) throws SQLException {
        if ("EMAIL".equalsIgnoreCase(channel) || identifier.contains("@")) {
            return userDAO.findByEmail(identifier.trim().toLowerCase());
        }
        return userDAO.findByPhone(identifier);
    }
}
