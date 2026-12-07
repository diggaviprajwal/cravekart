package com.fooddelivery.controller;

import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.PasswordUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/login", "/partner/login"})
public class LoginServlet extends HttpServlet {

    private final UserDAO userDAO = new UserDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("devMode", AppConfig.isDevMode());
        req.setAttribute("googleOAuthReady", AppConfig.isGoogleOAuthConfigured());
        req.setAttribute("partnerPortal", "/partner/login".equals(req.getServletPath()));
        req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("devMode", AppConfig.isDevMode());
        req.setAttribute("googleOAuthReady", AppConfig.isGoogleOAuthConfigured());
        req.setAttribute("partnerPortal", "/partner/login".equals(req.getServletPath()));

        String action = ValidationUtil.trimOrNull(req.getParameter("action"));
        if ("verifyAdmin2fa".equals(action)) {
            Integer pendingUid = (Integer) req.getSession().getAttribute("pendingAdmin2faUserId");
            String pendingEmail = (String) req.getSession().getAttribute("pendingAdmin2faEmail");
            String next = (String) req.getSession().getAttribute("pendingAdmin2faNext");
            String code = ValidationUtil.trimOrNull(req.getParameter("otp"));
            if (pendingUid == null || pendingEmail == null) {
                req.setAttribute("error", "Admin 2FA session expired. Please sign in again.");
                req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
                return;
            }
            try {
                com.fooddelivery.service.OtpService.OtpResult vr =
                        com.fooddelivery.service.OtpService.verifyOtp(pendingEmail, "EMAIL", code);
                if (!vr.isOk()) {
                    req.setAttribute("admin2faPending", Boolean.TRUE);
                    req.setAttribute("admin2faEmail", pendingEmail);
                    req.setAttribute("error", vr.getMessage());
                    req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
                    return;
                }
                User adminUser = userDAO.findById(pendingUid);
                req.getSession().removeAttribute("pendingAdmin2faUserId");
                req.getSession().removeAttribute("pendingAdmin2faEmail");
                req.getSession().removeAttribute("pendingAdmin2faNext");
                AuthService.establishSession(req, adminUser, "ADMIN_PASSWORD_2FA");
                resp.sendRedirect(AuthService.resolveRoleRedirect(req, adminUser, next));
            } catch (SQLException e) {
                req.setAttribute("error", "Unable to verify Admin 2FA: " + e.getMessage());
                req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
            }
            return;
        }

        String emailOrPhone = ValidationUtil.trimOrNull(req.getParameter("email"));
        String password = req.getParameter("password");
        String next = ValidationUtil.trimOrNull(req.getParameter("next"));

        if (ValidationUtil.isBlank(emailOrPhone) || ValidationUtil.isBlank(password)) {
            req.setAttribute("error", "Email/phone and password are required.");
            req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
            return;
        }

        if (AuthService.isPasswordLockedOut(emailOrPhone)) {
            req.setAttribute("error", "Too many failed attempts. Try OTP login or wait 15 minutes.");
            req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
            return;
        }

        try {
            User user = emailOrPhone.contains("@")
                    ? userDAO.findByEmail(emailOrPhone.toLowerCase())
                    : userDAO.findByPhone(emailOrPhone);
            if (user == null || !PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
                AuthService.recordLoginHistory(user != null ? user.getUserId() : null, emailOrPhone,
                        "PASSWORD", req.getRemoteAddr(), req.getHeader("User-Agent"), false);
                req.setAttribute("error", "Invalid email/phone or password.");
                req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
                return;
            }
            if (!user.isActive()) {
                req.setAttribute("error", "Your account has been deactivated. Contact support.");
                req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
                return;
            }

            boolean isDemoAdmin = "admin@cravewave.com".equalsIgnoreCase(user.getEmail()) && AppConfig.isDemoQuickLoginEnabled();
            if ("ADMIN".equals(user.getRole()) && AppConfig.getBoolean("security.admin2fa", true) && !isDemoAdmin) {
                com.fooddelivery.service.OtpService.OtpResult res2fa =
                        com.fooddelivery.service.OtpService.sendOtp(user.getEmail(), "EMAIL", "ADMIN_2FA", req.getRemoteAddr());
                if (!res2fa.isOk()) {
                    req.setAttribute("error", res2fa.getMessage());
                    req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
                    return;
                }
                req.getSession(true).setAttribute("pendingAdmin2faUserId", user.getUserId());
                req.getSession().setAttribute("pendingAdmin2faEmail", user.getEmail());
                req.getSession().setAttribute("pendingAdmin2faNext", next);
                req.setAttribute("admin2faPending", Boolean.TRUE);
                req.setAttribute("admin2faEmail", user.getEmail());
                if (res2fa.getDevOtp() != null) {
                    req.setAttribute("dev2faOtp", res2fa.getDevOtp());
                }
                req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
                return;
            }

            AuthService.establishSession(req, user, "PASSWORD");
            resp.sendRedirect(AuthService.resolveRoleRedirect(req, user, next));
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to sign in: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/user/login.jsp").forward(req, resp);
        }
    }
}
