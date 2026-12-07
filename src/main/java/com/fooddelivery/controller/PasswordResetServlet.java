package com.fooddelivery.controller;

import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.service.EmailProvider;
import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.PasswordUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

/**
 * Real single-use hashed password reset token sender (/forgot-password) and verifier (/reset-password).
 */
@WebServlet(urlPatterns = {"/forgot-password", "/reset-password"})
public class PasswordResetServlet extends HttpServlet {

    private final UserDAO userDAO = new UserDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/reset-password".equals(path)) {
            String tok = ValidationUtil.trimOrNull(req.getParameter("token"));
            try {
                Integer uid = AuthService.verifyAndConsumeResetToken(tok, false);
                if (uid == null) {
                    req.setAttribute("error", "This password reset link is invalid or expired (30 min limit). Request a new one.");
                } else {
                    req.setAttribute("validToken", tok);
                }
            } catch (SQLException e) {
                req.setAttribute("error", "Unable to validate reset link.");
            }
            req.getRequestDispatcher("/WEB-INF/views/user/reset-password.jsp").forward(req, resp);
            return;
        }
        req.getRequestDispatcher("/WEB-INF/views/user/forgot-password.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/forgot-password".equals(path)) {
            String email = ValidationUtil.trimOrNull(req.getParameter("email"));
            if (!ValidationUtil.isValidEmail(email)) {
                req.setAttribute("error", "Enter a valid registered email address.");
                req.getRequestDispatcher("/WEB-INF/views/user/forgot-password.jsp").forward(req, resp);
                return;
            }
            try {
                User user = userDAO.findByEmail(email.toLowerCase());
                if (user != null) {
                    String token = AuthService.createResetToken(user.getUserId());
                    String baseUrl = req.getScheme() + "://" + req.getServerName()
                            + ((req.getServerPort() == 80 || req.getServerPort() == 443) ? "" : ":" + req.getServerPort())
                            + req.getContextPath();
                    String link = baseUrl + "/reset-password?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);

                    String html = EmailProvider.buildBrandedHtml(
                            "Reset Your CraveKart Password",
                            "SECURITY",
                            "<p>Hi <strong>" + ValidationUtil.escapeHtml(user.getFullName()) + "</strong>,</p>"
                            + "<p>We received a request to reset your password. This link stays valid for <strong>30 minutes</strong> and can be used only once.</p>",
                            "Set New Password →",
                            link);
                    String text = "Reset your CraveKart password using this single-use link (valid 30 min): " + link;

                    EmailProvider.EmailSendResult res = EmailProvider.getConfigured()
                            .sendEmail(user.getEmail(), "Reset Your CraveKart Password", html, text);
                    if (!res.isSuccess() && AppConfig.isProdMode()) {
                        req.setAttribute("error", res.getMessage());
                        req.getRequestDispatcher("/WEB-INF/views/user/forgot-password.jsp").forward(req, resp);
                        return;
                    }
                }
                req.setAttribute("success", "If an account exists for " + ValidationUtil.escapeHtml(email)
                        + ", a single-use password reset link has been sent to your inbox.");
                req.getRequestDispatcher("/WEB-INF/views/user/forgot-password.jsp").forward(req, resp);
            } catch (SQLException e) {
                req.setAttribute("error", "Unable to initiate password reset.");
                req.getRequestDispatcher("/WEB-INF/views/user/forgot-password.jsp").forward(req, resp);
            }
            return;
        }

        // POST /reset-password
        String token = ValidationUtil.trimOrNull(req.getParameter("token"));
        String pw = req.getParameter("password");
        String confirm = req.getParameter("confirmPassword");
        if (ValidationUtil.isBlank(pw) || pw.length() < 6 || !pw.equals(confirm)) {
            req.setAttribute("validToken", token);
            req.setAttribute("error", "Passwords must match and be at least 6 characters.");
            req.getRequestDispatcher("/WEB-INF/views/user/reset-password.jsp").forward(req, resp);
            return;
        }

        try {
            Integer userId = AuthService.verifyAndConsumeResetToken(token, true);
            if (userId == null) {
                req.setAttribute("error", "Reset token has expired or already been used.");
                req.getRequestDispatcher("/WEB-INF/views/user/reset-password.jsp").forward(req, resp);
                return;
            }
            userDAO.updatePasswordHash(userId, PasswordUtil.hashPassword(pw));
            AuthService.invalidateAllSessionsForUser(userId);
            req.getSession(true).setAttribute("flashSuccess", "Password updated cleanly! Please sign in with your new password.");
            resp.sendRedirect(req.getContextPath() + "/login");
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to reset password.");
            req.getRequestDispatcher("/WEB-INF/views/user/reset-password.jsp").forward(req, resp);
        }
    }
}
