package com.fooddelivery.controller;

import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.service.OtpService;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.PasswordUtil;
import com.fooddelivery.util.ValidationUtil;
import com.fooddelivery.websocket.OrderDispatchSocket;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Self-service "Partner with us" (Restaurant Owner) and "Ride with us" (Delivery Partner) onboarding.
 * Creates PENDING applications requiring Admin approval before going live.
 */
@WebServlet(urlPatterns = {"/partner-with-us", "/ride-with-us", "/approval-status"})
public class PartnerOnboardingServlet extends HttpServlet {

    private final UserDAO userDAO = new UserDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/approval-status".equals(path)) {
            User logged = (User) req.getSession().getAttribute("loggedUser");
            if (logged != null) {
                try {
                    if ("RESTAURANT_OWNER".equals(logged.getRole())) {
                        for (Restaurant r : restaurantDAO.getAllRestaurants()) {
                            if (r.getOwnerId() != null && r.getOwnerId() == logged.getUserId()) {
                                req.setAttribute("myRestaurant", r);
                                break;
                            }
                        }
                    } else if ("DELIVERY_PARTNER".equals(logged.getRole())) {
                        req.setAttribute("myPartner", deliveryDAO.getPartnerByUserId(logged.getUserId()));
                    }
                } catch (SQLException ignored) {}
            }
            req.getRequestDispatcher("/WEB-INF/views/user/approval-status.jsp").forward(req, resp);
            return;
        }
        req.setAttribute("onboardType", "/partner-with-us".equals(path) ? "RESTAURANT" : "RIDER");
        req.getRequestDispatcher("/WEB-INF/views/user/onboard.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        boolean isRest = "/partner-with-us".equals(path);
        String fullName = ValidationUtil.trimOrNull(req.getParameter("fullName"));
        String email = ValidationUtil.trimOrNull(req.getParameter("email"));
        String phone = OtpService.normalizePhone(req.getParameter("phone"));
        String password = req.getParameter("password");

        if (ValidationUtil.isBlank(fullName) || !ValidationUtil.isValidEmail(email) || phone == null
                || ValidationUtil.isBlank(password) || password.length() < 6) {
            req.setAttribute("onboardType", isRest ? "RESTAURANT" : "RIDER");
            req.setAttribute("error", "Valid name, email, +91 mobile number, and 6+ char password are required.");
            req.getRequestDispatcher("/WEB-INF/views/user/onboard.jsp").forward(req, resp);
            return;
        }

        try {
            if (userDAO.findByEmail(email.toLowerCase()) != null) {
                req.setAttribute("onboardType", isRest ? "RESTAURANT" : "RIDER");
                req.setAttribute("error", "An account with this email already exists. Sign in instead.");
                req.getRequestDispatcher("/WEB-INF/views/user/onboard.jsp").forward(req, resp);
                return;
            }

            User user = new User();
            user.setFullName(fullName);
            user.setEmail(email.toLowerCase());
            user.setPhone(phone);
            user.setPasswordHash(PasswordUtil.hashPassword(password));
            user.setRole(isRest ? "RESTAURANT_OWNER" : "DELIVERY_PARTNER");
            user.setActive(true);
            int uid = userDAO.createUser(user);
            user.setUserId(uid);

            if (isRest) {
                createPendingRestaurant(req, user, restaurantDAO);
            } else {
                String vehicleType = ValidationUtil.trimOrNull(req.getParameter("vehicleType"));
                String vehicleNumber = ValidationUtil.trimOrNull(req.getParameter("vehicleNumber"));
                String license = ValidationUtil.trimOrNull(req.getParameter("licenseNumber"));
                String payoutUpi = ValidationUtil.trimOrNull(req.getParameter("payoutUpi"));
                String city = ValidationUtil.trimOrNull(req.getParameter("city"));

                DeliveryPartner dp = new DeliveryPartner();
                dp.setUserId(uid);
                dp.setVehicleType(!ValidationUtil.isBlank(vehicleType) ? vehicleType : "Electric Scooter");
                dp.setVehicleNumber(!ValidationUtil.isBlank(vehicleNumber) ? vehicleNumber : "KA-01-EV-9000");
                dp.setLicenseNumber(!ValidationUtil.isBlank(license) ? license : "DL-PENDING");
                dp.setCurrentCity(!ValidationUtil.isBlank(city) ? city : "Bengaluru");
                dp.setAvailabilityStatus("OFFLINE");
                int pid = deliveryDAO.registerPartner(dp);
                try (Connection c = DBConnection.getConnection();
                     PreparedStatement ps = c.prepareStatement(
                             "UPDATE delivery_partners SET approval_status = 'PENDING', payout_upi = ?, zone_name = ? WHERE partner_id = ?")) {
                    ps.setString(1, payoutUpi);
                    ps.setString(2, dp.getCurrentCity());
                    ps.setInt(3, pid);
                    ps.executeUpdate();
                }
                OrderDispatchSocket.broadcastEvent("ONBOARD_RIDER", pid,
                        "New Rider Application PENDING: " + fullName + " (" + dp.getVehicleNumber() + ")");
            }

            AuthService.establishSession(req, user, "ONBOARD_" + (isRest ? "RESTAURANT" : "RIDER"));
            req.getSession().setAttribute("approvalPendingMsg",
                    "Application submitted! Status: PENDING Admin Verification.");
            resp.sendRedirect(req.getContextPath() + "/approval-status");
        } catch (SQLException e) {
            req.setAttribute("onboardType", isRest ? "RESTAURANT" : "RIDER");
            req.setAttribute("error", "Unable to submit application: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/user/onboard.jsp").forward(req, resp);
        }
    }

    /**
     * Creates a PENDING restaurant application for a newly registered RESTAURANT_OWNER.
     */
    public static int createPendingRestaurant(HttpServletRequest req, User owner, RestaurantDAO restaurantDAO)
            throws SQLException {
        String restName = ValidationUtil.trimOrNull(req.getParameter("restaurantName"));
        String cuisines = ValidationUtil.trimOrNull(req.getParameter("cuisineType"));
        String address = ValidationUtil.trimOrNull(req.getParameter("address"));
        String city = ValidationUtil.trimOrNull(req.getParameter("partnerCity"));
        if (ValidationUtil.isBlank(city)) {
            city = ValidationUtil.trimOrNull(req.getParameter("city"));
        }
        String resolvedCity = !ValidationUtil.isBlank(city) ? city : "Bengaluru";
        String fssai = ValidationUtil.trimOrNull(req.getParameter("fssaiNo"));
        double[] hubCoords = com.fooddelivery.util.LocationUtil.resolveCityFallbackCoords(address, resolvedCity);
        double lat = parseDoubleOr(req.getParameter("lat"), hubCoords[0]);
        double lng = parseDoubleOr(req.getParameter("lng"), hubCoords[1]);
        boolean pureVeg = "true".equals(req.getParameter("isPureVeg")) || "1".equals(req.getParameter("isPureVeg"));

        Restaurant rest = new Restaurant();
        rest.setOwnerId(owner.getUserId());
        rest.setName(!ValidationUtil.isBlank(restName) ? restName : (owner.getFullName() + "'s Kitchen"));
        rest.setDescription("Freshly onboarded kitchen awaiting FSSAI verification.");
        rest.setCuisineType(!ValidationUtil.isBlank(cuisines) ? cuisines : "North Indian, Biryani");
        rest.setPhone(owner.getPhone());
        rest.setEmail(owner.getEmail());
        rest.setAddress(!ValidationUtil.isBlank(address) ? address : "Main Road");
        rest.setArea(resolvedCity);
        rest.setCity(resolvedCity);
        rest.setLatitude(lat);
        rest.setLongitude(lng);
        rest.setDeliveryRadiusKm(8.5);
        rest.setImageUrl("https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80");
        rest.setRating(new BigDecimal("4.50"));
        rest.setDeliveryTimeMins(25);
        rest.setMinOrderAmount(new BigDecimal("149.00"));
        rest.setCostForTwo(new BigDecimal("350.00"));
        rest.setPureVeg(pureVeg);
        rest.setFssaiNo(fssai);
        rest.setStatus("PENDING");
        rest.setApproved(false);
        rest.setOpen(false);
        int rid = restaurantDAO.addRestaurant(rest);
        OrderDispatchSocket.broadcastEvent("ONBOARD_RESTAURANT", rid,
                "New Kitchen Application PENDING: " + rest.getName() + " (" + rest.getCity() + ")");
        return rid;
    }

    private static double parseDoubleOr(String v, double def) {
        if (ValidationUtil.isBlank(v)) return def;
        try { return Double.parseDouble(v.trim()); } catch (NumberFormatException e) { return def; }
    }
}
