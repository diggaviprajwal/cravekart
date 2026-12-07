package com.fooddelivery.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Toggles CraveOne VIP membership in HTTP Session (free delivery + extra 10% VIP discount).
 */
@WebServlet("/membership")
public class CraveOneServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(true);
        boolean current = Boolean.TRUE.equals(session.getAttribute("craveOneActive"));
        boolean next = !current;
        session.setAttribute("craveOneActive", next);

        if (next) {
            session.setAttribute("flashSuccess", "CraveOne VIP Pass activated! Enjoy ₹0 delivery & 10% off on every order.");
        } else {
            session.setAttribute("flashSuccess", "CraveOne VIP Pass paused.");
        }

        String redirect = req.getParameter("redirect");
        String ctx = req.getContextPath();
        if (redirect != null && redirect.startsWith("/") && !redirect.startsWith("//") && !redirect.contains("/WEB-INF/")) {
            if (!ctx.isEmpty() && !redirect.startsWith(ctx + "/") && !redirect.equals(ctx)) {
                redirect = ctx + redirect;
            }
            resp.sendRedirect(redirect);
            return;
        }

        String referer = req.getHeader("Referer");
        resp.sendRedirect((referer != null && !referer.isBlank()) ? referer : (ctx + "/restaurants"));
    }
}
