package com.fooddelivery.filter;

import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Protects authenticated routes, checks session revocation (Logout All Devices),
 * and enforces strict role-based access control.
 */
@WebFilter(urlPatterns = {
        "/profile", "/cart", "/checkout", "/orders", "/payment", "/track", "/invoice", "/reviews", "/delivery", "/partner/app", "/admin", "/restaurant-dashboard"
})
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        HttpSession session = req.getSession(false);
        User loggedUser = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (loggedUser != null && AuthService.isSessionInvalidated(loggedUser, session)) {
            session.invalidate();
            loggedUser = null;
        }

        String path = req.getServletPath();
        String accept = req.getHeader("Accept");
        boolean expectsJson = (accept != null && accept.contains("application/json"))
                || "XMLHttpRequest".equals(req.getHeader("X-Requested-With"))
                || "json".equalsIgnoreCase(req.getParameter("format"));

        if ("/track".equals(path) && req.getParameter("token") != null && !req.getParameter("token").trim().isEmpty()) {
            chain.doFilter(request, response);
            return;
        }

        if (loggedUser == null) {
            if (expectsJson) {
                resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                resp.setContentType("application/json;charset=UTF-8");
                resp.getWriter().write("{\"ok\":false,\"error\":\"Please sign in to continue.\",\"loginUrl\":\"" + req.getContextPath() + "/login\"}");
                return;
            }
            resp.sendRedirect(req.getContextPath() + "/login?next=" + path);
            return;
        }

        if ("/admin".equals(path) && !"ADMIN".equals(loggedUser.getRole())) {
            req.getSession().setAttribute("flashError", "Admin access required. Sign in with an Admin account to open Admin Console.");
            resp.sendRedirect(req.getContextPath() + "/restaurants");
            return;
        }

        if (("/delivery".equals(path) || "/partner/app".equals(path))
                && !"DELIVERY_PARTNER".equals(loggedUser.getRole())
                && !"ADMIN".equals(loggedUser.getRole())) {
            req.getSession().setAttribute("flashError", "Delivery Partner access required.");
            resp.sendRedirect(req.getContextPath() + "/restaurants");
            return;
        }

        if ("/restaurant-dashboard".equals(path)
                && !"RESTAURANT_OWNER".equals(loggedUser.getRole())
                && !"ADMIN".equals(loggedUser.getRole())) {
            req.getSession().setAttribute("flashError", "Restaurant Partner access required.");
            resp.sendRedirect(req.getContextPath() + "/restaurants");
            return;
        }

        chain.doFilter(request, response);
    }
}
