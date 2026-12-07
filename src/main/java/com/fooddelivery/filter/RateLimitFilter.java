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

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window per-IP rate limiter for dynamic application endpoints (HTTP 429 on abuse).
 */
@WebFilter("/*")
public class RateLimitFilter implements Filter {

    private static final ConcurrentHashMap<String, Deque<Long>> WINDOWS = new ConcurrentHashMap<>();
    private static final long WINDOW_MS = 60_000L;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String path = req.getServletPath();
        if (path != null && (path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/images/"))) {
            resp.setHeader("Cache-Control", "public, max-age=86400");
            chain.doFilter(request, response);
            return;
        }
        if ("/healthz".equals(path) || "/ping".equals(path)
                || "/manifest.json".equals(path) || "/sw.js".equals(path)) {
            chain.doFilter(request, response);
            return;
        }

        int maxPerMin = AppConfig.getInt("security.rateLimitPerMin", 120);
        String ip = req.getRemoteAddr();
        if (ip == null) {
            ip = "unknown";
        }
        long now = System.currentTimeMillis();
        if (WINDOWS.size() > 5000) {
            WINDOWS.clear();
        }
        Deque<Long> q = WINDOWS.computeIfAbsent(ip, k -> new ArrayDeque<>());

        boolean allowed;
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > WINDOW_MS) {
                q.pollFirst();
            }
            if (q.size() >= maxPerMin) {
                allowed = false;
            } else {
                q.addLast(now);
                allowed = true;
            }
        }

        if (!allowed) {
            resp.setStatus(429);
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write("{\"ok\":false,\"error\":\"Rate limit exceeded. Please slow down.\"}");
            return;
        }

        chain.doFilter(request, response);
    }
}
