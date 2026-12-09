package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.OtpService;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.util.PasswordUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/profile")
public class UserProfileServlet extends HttpServlet {

    private final UserDAO userDAO = new UserDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();
    private final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User loggedUser = session != null ? (User) session.getAttribute("loggedUser") : null;
        if (loggedUser == null) {
            resp.sendRedirect(req.getContextPath() + "/login?next=/profile");
            return;
        }

        List<Address> addresses = Collections.emptyList();
        List<Map<String, Object>> loginHistory = new ArrayList<>();
        List<Restaurant> ownedRestaurants = new ArrayList<>();
        DeliveryPartner myPartner = null;
        int deliveredCount = 0;

        try {
            User fresh = userDAO.findById(loggedUser.getUserId());
            if (fresh != null) {
                loggedUser = fresh;
                session.setAttribute("loggedUser", loggedUser);
            }

            addresses = addressDAO.getAddressesByUserId(loggedUser.getUserId());

            try (Connection c = DBConnection.getConnection();
                 PreparedStatement ps = c.prepareStatement(
                         "SELECT auth_method, ip_address, success, created_at FROM user_login_history WHERE user_id = ? ORDER BY created_at DESC LIMIT 8")) {
                ps.setInt(1, loggedUser.getUserId());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("method", rs.getString("auth_method"));
                        m.put("ip", rs.getString("ip_address"));
                        m.put("success", rs.getBoolean("success"));
                        m.put("at", rs.getTimestamp("created_at"));
                        loginHistory.add(m);
                    }
                }
            } catch (SQLException ignored) {}

            String role = loggedUser.getRole() != null ? loggedUser.getRole() : "CUSTOMER";
            if ("DELIVERY_PARTNER".equals(role) || "ADMIN".equals(role)) {
                try {
                    myPartner = deliveryDAO.getPartnerByUserId(loggedUser.getUserId());
                    if (myPartner != null) {
                        try (Connection c = DBConnection.getConnection();
                             PreparedStatement ps = c.prepareStatement(
                                     "SELECT COUNT(*) FROM delivery_assignments WHERE partner_id = ? AND delivery_status = 'DELIVERED'")) {
                            ps.setInt(1, myPartner.getPartnerId());
                            try (ResultSet rs = ps.executeQuery()) {
                                if (rs.next()) deliveredCount = rs.getInt(1);
                            }
                        } catch (SQLException ignored) {}
                    }
                } catch (SQLException ignored) {}
            }

            if ("RESTAURANT_OWNER".equals(role) || "ADMIN".equals(role)) {
                try {
                    for (Restaurant r : restaurantDAO.getAllRestaurants()) {
                        if (r.getOwnerId() != null && r.getOwnerId() == loggedUser.getUserId()) {
                            ownedRestaurants.add(r);
                        }
                    }
                } catch (SQLException ignored) {}
            }
        } catch (SQLException e) {
            req.setAttribute("error", "Could not load full profile details: " + e.getMessage());
        }

        req.setAttribute("addresses", addresses);
        req.setAttribute("loginHistory", loginHistory);
        req.setAttribute("myPartner", myPartner);
        req.setAttribute("partnerDeliveredCount", deliveredCount);
        req.setAttribute("ownedRestaurants", ownedRestaurants);
        req.getRequestDispatcher("/WEB-INF/views/user/profile.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User loggedUser = session != null ? (User) session.getAttribute("loggedUser") : null;
        if (loggedUser == null) {
            resp.sendRedirect(req.getContextPath() + "/login?next=/profile");
            return;
        }

        String action = req.getParameter("action");

        try {
            if ("updateProfile".equals(action)) {
                String fullName = ValidationUtil.trimOrNull(req.getParameter("fullName"));
                String emailRaw = ValidationUtil.trimOrNull(req.getParameter("email"));
                String phoneRaw = ValidationUtil.trimOrNull(req.getParameter("phone"));

                String normalizedEmail = emailRaw != null ? emailRaw.toLowerCase() : null;
                String normalizedPhone = !ValidationUtil.isBlank(phoneRaw) ? OtpService.normalizePhone(phoneRaw) : null;
                if (normalizedPhone == null && ValidationUtil.isValidPhone(phoneRaw)) {
                    normalizedPhone = phoneRaw;
                }

                if (ValidationUtil.isBlank(fullName) || !ValidationUtil.isValidEmail(normalizedEmail)) {
                    session.setAttribute("flashError", "Please enter a valid full name and email address.");
                } else if (!ValidationUtil.isBlank(phoneRaw) && normalizedPhone == null) {
                    session.setAttribute("flashError", "Please enter a valid 10-digit or +91 phone number.");
                } else {
                    User existingByEmail = userDAO.findByEmail(normalizedEmail);
                    if (existingByEmail != null && existingByEmail.getUserId() != loggedUser.getUserId()) {
                        session.setAttribute("flashError", "That email is already linked to another CraveKart account.");
                        resp.sendRedirect(req.getContextPath() + "/profile");
                        return;
                    }
                    if (normalizedPhone != null) {
                        User existingByPhone = userDAO.findByPhone(normalizedPhone);
                        if (existingByPhone != null && existingByPhone.getUserId() != loggedUser.getUserId()) {
                            session.setAttribute("flashError", "That phone number is already registered on another account.");
                            resp.sendRedirect(req.getContextPath() + "/profile");
                            return;
                        }
                    }

                    loggedUser.setFullName(fullName);
                    loggedUser.setEmail(normalizedEmail);
                    loggedUser.setPhone(normalizedPhone);
                    userDAO.updateProfile(loggedUser);
                    User refreshed = userDAO.findById(loggedUser.getUserId());
                    session.setAttribute("loggedUser", refreshed != null ? refreshed : loggedUser);
                    session.setAttribute("flashSuccess", "Account details updated successfully (name, email & phone saved).");
                }
            } else if ("changePassword".equals(action)) {
                String currentPwd = req.getParameter("currentPassword");
                String newPwd = req.getParameter("newPassword");
                String confirmPwd = req.getParameter("confirmPassword");
                User fresh = userDAO.findById(loggedUser.getUserId());
                if (newPwd == null || newPwd.length() < 6) {
                    session.setAttribute("flashError", "New password must be at least 6 characters.");
                } else if (!newPwd.equals(confirmPwd)) {
                    session.setAttribute("flashError", "New password and confirmation do not match.");
                } else if (fresh != null && !ValidationUtil.isBlank(fresh.getPasswordHash())
                        && !"GOOGLE".equalsIgnoreCase(fresh.getAuthProvider())
                        && (ValidationUtil.isBlank(currentPwd) || !PasswordUtil.verifyPassword(currentPwd, fresh.getPasswordHash()))) {
                    session.setAttribute("flashError", "Current password is incorrect.");
                } else {
                    String nextHash = PasswordUtil.hashPassword(newPwd);
                    userDAO.updatePasswordHash(loggedUser.getUserId(), nextHash);
                    loggedUser.setPasswordHash(nextHash);
                    session.setAttribute("loggedUser", loggedUser);
                    session.setAttribute("flashSuccess", "Password updated securely.");
                }
            } else if ("updateRiderProfile".equals(action)) {
                String role = loggedUser.getRole();
                if (!"DELIVERY_PARTNER".equals(role) && !"ADMIN".equals(role)) {
                    session.setAttribute("flashError", "Rider permissions required.");
                } else {
                    String vehicleType = ValidationUtil.trimOrNull(req.getParameter("vehicleType"));
                    String vehicleNumber = ValidationUtil.trimOrNull(req.getParameter("vehicleNumber"));
                    String licenseNumber = ValidationUtil.trimOrNull(req.getParameter("licenseNumber"));
                    String currentCity = ValidationUtil.trimOrNull(req.getParameter("currentCity"));
                    String zoneName = ValidationUtil.trimOrNull(req.getParameter("zoneName"));
                    String payoutUpi = ValidationUtil.trimOrNull(req.getParameter("payoutUpi"));
                    String avail = ValidationUtil.trimOrNull(req.getParameter("availabilityStatus"));

                    if (ValidationUtil.isBlank(vehicleType) || ValidationUtil.isBlank(vehicleNumber)) {
                        session.setAttribute("flashError", "Vehicle type and registration number are required.");
                    } else {
                        DeliveryPartner dp = new DeliveryPartner();
                        dp.setUserId(loggedUser.getUserId());
                        dp.setVehicleType(vehicleType);
                        dp.setVehicleNumber(vehicleNumber.toUpperCase());
                        dp.setLicenseNumber(!ValidationUtil.isBlank(licenseNumber) ? licenseNumber.toUpperCase() : "DL-PENDING");
                        dp.setCurrentCity(!ValidationUtil.isBlank(currentCity) ? currentCity : "Bengaluru");
                        dp.setZoneName(!ValidationUtil.isBlank(zoneName) ? zoneName : dp.getCurrentCity());
                        dp.setPayoutUpi(payoutUpi);
                        dp.setAvailabilityStatus(("AVAILABLE".equals(avail) || "BUSY".equals(avail) || "OFFLINE".equals(avail)) ? avail : "OFFLINE");
                        deliveryDAO.updatePartnerProfile(dp);
                        session.setAttribute("flashSuccess", "Delivery rider & vehicle profile updated.");
                    }
                }
            } else if ("updateOwnerRestaurant".equals(action)) {
                int restaurantId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);
                Restaurant r = restaurantId > 0 ? restaurantDAO.getRestaurantById(restaurantId) : null;
                boolean isAdmin = "ADMIN".equals(loggedUser.getRole());
                boolean owns = r != null && (isAdmin || (r.getOwnerId() != null && r.getOwnerId() == loggedUser.getUserId()));
                if (!owns) {
                    session.setAttribute("flashError", "You can only edit your own registered restaurant / hotel.");
                } else {
                    String restName = ValidationUtil.trimOrNull(req.getParameter("restName"));
                    String cuisineType = ValidationUtil.trimOrNull(req.getParameter("cuisineType"));
                    String restPhone = ValidationUtil.trimOrNull(req.getParameter("restPhone"));
                    String restEmail = ValidationUtil.trimOrNull(req.getParameter("restEmail"));
                    String address = ValidationUtil.trimOrNull(req.getParameter("restAddress"));
                    String area = ValidationUtil.trimOrNull(req.getParameter("restArea"));
                    String city = ValidationUtil.trimOrNull(req.getParameter("restCity"));
                    String offerText = ValidationUtil.trimOrNull(req.getParameter("offerText"));
                    String desc = ValidationUtil.trimOrNull(req.getParameter("restDescription"));
                    String fssaiNo = ValidationUtil.trimOrNull(req.getParameter("fssaiNo"));
                    String openingTime = ValidationUtil.trimOrNull(req.getParameter("openingTime"));
                    String closingTime = ValidationUtil.trimOrNull(req.getParameter("closingTime"));

                    if (ValidationUtil.isBlank(restName) || ValidationUtil.isBlank(cuisineType) || ValidationUtil.isBlank(city)) {
                        session.setAttribute("flashError", "Restaurant name, cuisines, and city are required.");
                    } else {
                        r.setName(restName);
                        r.setCuisineType(cuisineType);
                        if (!ValidationUtil.isBlank(restPhone)) r.setPhone(restPhone);
                        if (!ValidationUtil.isBlank(restEmail) && ValidationUtil.isValidEmail(restEmail)) r.setEmail(restEmail.toLowerCase());
                        if (!ValidationUtil.isBlank(address)) r.setAddress(address);
                        r.setArea(!ValidationUtil.isBlank(area) ? area : city);
                        r.setCity(city);
                        r.setOfferText(offerText);
                        if (!ValidationUtil.isBlank(desc)) r.setDescription(desc);
                        r.setDeliveryTimeMins(Math.max(10, ValidationUtil.parseInt(req.getParameter("deliveryTimeMins"), r.getDeliveryTimeMins())));
                        r.setMinOrderAmount(ValidationUtil.parseBigDecimal(req.getParameter("minOrderAmount"), r.getMinOrderAmount()));
                        r.setCostForTwo(ValidationUtil.parseBigDecimal(req.getParameter("costForTwo"), r.getCostForTwo()));
                        Double rad = parseNullableDouble(req.getParameter("deliveryRadiusKm"));
                        if (rad != null && rad >= 1.0 && rad <= 30.0) r.setDeliveryRadiusKm(rad);
                        r.setPureVeg("on".equals(req.getParameter("isPureVeg")) || "true".equals(req.getParameter("isPureVeg")));
                        if (r.isApproved() || isAdmin) {
                            r.setOpen("on".equals(req.getParameter("isOpen")) || "true".equals(req.getParameter("isOpen")));
                        }

                        restaurantDAO.updateRestaurant(r);
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement ps = conn.prepareStatement(
                                     "UPDATE restaurants SET fssai_no = ?, opening_time = ?, closing_time = ? WHERE restaurant_id = ?")) {
                            ps.setString(1, fssaiNo);
                            ps.setString(2, !ValidationUtil.isBlank(openingTime) ? openingTime : r.getOpeningTime());
                            ps.setString(3, !ValidationUtil.isBlank(closingTime) ? closingTime : r.getClosingTime());
                            ps.setInt(4, r.getRestaurantId());
                            ps.executeUpdate();
                        } catch (SQLException ignored) {}
                        session.setAttribute("flashSuccess", "Hotel / Kitchen profile updated for " + restName + ".");
                    }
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
                    double[] fallback = LocationUtil.resolveCityFallbackCoords(areaName, city);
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
                        double[] coords = LocationUtil.resolveCityFallbackCoords(areaName, addr.getCity());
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
