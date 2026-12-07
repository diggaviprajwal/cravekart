package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.User;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

@WebServlet("/profile")
public class UserProfileServlet extends HttpServlet {

    private final UserDAO userDAO = new UserDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User loggedUser = (User) req.getSession().getAttribute("loggedUser");
        try {
            List<Address> addresses = addressDAO.getAddressesByUserId(loggedUser.getUserId());
            req.setAttribute("addresses", addresses);
            List<java.util.Map<String, Object>> loginHistory = new java.util.ArrayList<>();
            try (java.sql.Connection c = com.fooddelivery.util.DBConnection.getConnection();
                 java.sql.PreparedStatement ps = c.prepareStatement(
                         "SELECT auth_method, ip_address, success, created_at FROM user_login_history WHERE user_id = ? ORDER BY created_at DESC LIMIT 8")) {
                ps.setInt(1, loggedUser.getUserId());
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        java.util.Map<String, Object> m = new java.util.HashMap<>();
                        m.put("method", rs.getString("auth_method"));
                        m.put("ip", rs.getString("ip_address"));
                        m.put("success", rs.getBoolean("success"));
                        m.put("at", rs.getTimestamp("created_at"));
                        loginHistory.add(m);
                    }
                }
            } catch (SQLException ignored) {}
            req.setAttribute("loginHistory", loginHistory);
            req.getRequestDispatcher("/WEB-INF/views/user/profile.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Could not load profile: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/user/profile.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User loggedUser = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");

        try {
            if ("updateProfile".equals(action)) {
                String fullName = ValidationUtil.trimOrNull(req.getParameter("fullName"));
                String phone = ValidationUtil.trimOrNull(req.getParameter("phone"));
                if (!ValidationUtil.isBlank(fullName) && ValidationUtil.isValidPhone(phone)) {
                    loggedUser.setFullName(fullName);
                    loggedUser.setPhone(phone);
                    userDAO.updateProfile(loggedUser);
                    session.setAttribute("loggedUser", loggedUser);
                    session.setAttribute("flashSuccess", "Profile updated successfully.");
                } else {
                    session.setAttribute("flashError", "Please provide a valid name and phone number.");
                }
            } else if ("addAddress".equals(action)) {
                String label = ValidationUtil.trimOrNull(req.getParameter("label"));
                String street = ValidationUtil.trimOrNull(req.getParameter("streetAddress"));
                String landmark = ValidationUtil.trimOrNull(req.getParameter("landmark"));
                String city = ValidationUtil.trimOrNull(req.getParameter("city"));
                String state = ValidationUtil.trimOrNull(req.getParameter("state"));
                String postal = ValidationUtil.trimOrNull(req.getParameter("postalCode"));
                boolean makeDefault = "on".equals(req.getParameter("isDefault")) || "true".equals(req.getParameter("isDefault"));

                if (ValidationUtil.isBlank(street) || ValidationUtil.isBlank(city)
                        || ValidationUtil.isBlank(state) || ValidationUtil.isBlank(postal)) {
                    session.setAttribute("flashError", "Please complete all required address fields.");
                } else {
                    String areaName = !ValidationUtil.isBlank(landmark) ? landmark : street;
                    if (areaName.length() > 28) areaName = areaName.substring(0, 28) + "...";
                    double[] fallback = com.fooddelivery.util.LocationUtil.resolveCityFallbackCoords(areaName, city);
                    Double reqLat = parseNullableDouble(req.getParameter("lat"));
                    Double reqLng = parseNullableDouble(req.getParameter("lng"));

                    Address a = new Address();
                    a.setUserId(loggedUser.getUserId());
                    a.setLabel(ValidationUtil.isBlank(label) ? "Home" : label);
                    a.setStreetAddress(street);
                    a.setLandmark(landmark);
                    a.setCity(city);
                    a.setState(state);
                    a.setPostalCode(postal);
                    a.setLat(reqLat != null ? reqLat : fallback[0]);
                    a.setLng(reqLng != null ? reqLng : fallback[1]);
                    a.setDefaultAddress(makeDefault);
                    addressDAO.addAddress(a);
                    if (makeDefault) {
                        session.setAttribute("activeCity", city);
                        session.setAttribute("activeArea", areaName);
                        session.setAttribute("userLat", a.getLat());
                        session.setAttribute("userLng", a.getLng());
                    }
                    session.setAttribute("flashSuccess", "Delivery address saved with map pin.");
                }
            } else if ("setDefault".equals(action)) {
                int addressId = ValidationUtil.parseInt(req.getParameter("addressId"), -1);
                if (addressId > 0) {
                    addressDAO.setDefaultAddress(loggedUser.getUserId(), addressId);
                    Address addr = addressDAO.getAddressById(addressId);
                    if (addr != null) {
                        String areaName = !ValidationUtil.isBlank(addr.getLandmark()) ? addr.getLandmark() : addr.getStreetAddress();
                        if (areaName.length() > 28) areaName = areaName.substring(0, 28) + "...";
                        double[] coords = com.fooddelivery.util.LocationUtil.resolveCityFallbackCoords(areaName, addr.getCity());
                        session.setAttribute("activeCity", addr.getCity());
                        session.setAttribute("activeArea", areaName);
                        session.setAttribute("userLat", addr.getLat() != null ? addr.getLat() : coords[0]);
                        session.setAttribute("userLng", addr.getLng() != null ? addr.getLng() : coords[1]);
                    }
                    session.setAttribute("flashSuccess", "Default delivery address updated.");
                }
            } else if ("deleteAddress".equals(action)) {
                int addressId = ValidationUtil.parseInt(req.getParameter("addressId"), -1);
                if (addressId > 0) {
                    addressDAO.deleteAddress(addressId, loggedUser.getUserId());
                    session.setAttribute("flashSuccess", "Address removed.");
                }
            } else if ("logoutAll".equals(action)) {
                com.fooddelivery.service.AuthService.invalidateAllSessionsForUser(loggedUser.getUserId());
                session.invalidate();
                req.getSession(true).setAttribute("flashSuccess", "Signed out from all active browsers & devices.");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }
        } catch (SQLException e) {
            session.setAttribute("flashError", "Operation failed: " + e.getMessage());
        }

        String redirectTo = req.getParameter("redirectTo");
        if ("checkout".equals(redirectTo)) {
            resp.sendRedirect(req.getContextPath() + "/checkout");
        } else {
            resp.sendRedirect(req.getContextPath() + "/profile");
        }
    }

    private Double parseNullableDouble(String val) {
        if (ValidationUtil.isBlank(val)) return null;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
