package com.fooddelivery.filter;

import com.fooddelivery.util.AppConfig;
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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Per-session synchronizer CSRF token filter protecting state-changing POST/PUT/DELETE requests.
 */
@WebFilter("/*")
public class CsrfFilter implements Filter {

    public static final String SESSION_ATTR = "csrfToken";
    private static final SecureRandom RNG = new SecureRandom();

    public static String getOrCreateToken(HttpSession session) {
        Object existing = session.getAttribute(SESSION_ATTR);
        if (existing instanceof String && !((String) existing).isEmpty()) {
            return (String) existing;
        }
        byte[] bytes = new byte[24];
        RNG.nextBytes(bytes);
        String tok = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(SESSION_ATTR, tok);
        return tok;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String path = req.getServletPath();
        if (path != null && (path.startsWith("/css/") || path.startsWith("/js/")
                || path.startsWith("/images/") || path.startsWith("/ws/")
                || "/healthz".equals(path) || "/ping".equals(path)
                || "/manifest.json".equals(path) || "/sw.js".equals(path) || "/favicon.ico".equals(path)
                || "/api/razorpay/webhook".equals(path))) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = req.getSession(true);
        String expected = getOrCreateToken(session);
        req.setAttribute(SESSION_ATTR, expected);

        String method = req.getMethod();
        if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method) || "DELETE".equalsIgnoreCase(method)) {
            boolean isPublicAuthEntry = "/login".equals(path) || "/register".equals(path);
            String provided = req.getHeader("X-CSRF-Token");
            if (provided == null || provided.isEmpty()) {
                provided = req.getParameter("_csrf");
            }
            if (!isPublicAuthEntry) {
                if (provided == null || !MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        provided.getBytes(StandardCharsets.UTF_8))) {
                    resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    String accept = req.getHeader("Accept");
                    boolean jsonRoute = path != null && (path.startsWith("/auth/") || path.startsWith("/api/")
                            || "json".equalsIgnoreCase(req.getParameter("format")));
                    if (jsonRoute || (accept != null && accept.contains("application/json"))
                            || "XMLHttpRequest".equals(req.getHeader("X-Requested-With"))) {
                        resp.setContentType("application/json;charset=UTF-8");
                        resp.getWriter().write("{\"ok\":false,\"errorCode\":\"CSRF_EXPIRED\",\"error\":\"Session security token refreshed. Reload or click again to retry.\",\"freshCsrf\":"
                                + com.fooddelivery.util.JsonUtil.quote(expected) + "}");
                    } else {
                        resp.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF validation failed. Please reload and retry.");
                    }
                    return;
                }
            }
        }

        resp.setHeader("X-Frame-Options", "SAMEORIGIN");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        if (AppConfig.getBoolean("security.cookieSecure", false) || req.isSecure()) {
            resp.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
        chain.doFilter(request, response);
    }
}
