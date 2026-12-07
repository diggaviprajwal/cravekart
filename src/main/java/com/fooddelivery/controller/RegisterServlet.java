package com.fooddelivery.controller;

import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.service.OtpService;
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

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    private final UserDAO userDAO = new UserDAOImpl();
    private final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("devMode", AppConfig.isDevMode());
        req.getRequestDispatcher("/WEB-INF/views/user/register.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String fullName = ValidationUtil.trimOrNull(req.getParameter("fullName"));
        String email = ValidationUtil.trimOrNull(req.getParameter("email"));
        String rawPhone = ValidationUtil.trimOrNull(req.getParameter("phone"));
        String normPhone = OtpService.normalizePhone(rawPhone);
        String password = req.getParameter("password");
        String role = ValidationUtil.trimOrNull(req.getParameter("role"));

        if (!"DELIVERY_PARTNER".equals(role) && !"RESTAURANT_OWNER".equals(role)) {
            role = "CUSTOMER";
        }

        if (ValidationUtil.isBlank(fullName) || !ValidationUtil.isValidEmail(email)
                || (normPhone == null && !ValidationUtil.isValidPhone(rawPhone))
                || ValidationUtil.isBlank(password) || password.length() < 6) {
            req.setAttribute("error", "Please enter a valid name, email, 10-digit mobile number, and password (min 6 characters).");
            req.getRequestDispatcher("/WEB-INF/views/user/register.jsp").forward(req, resp);
            return;
        }

        try {
            if (userDAO.findByEmail(email.toLowerCase()) != null) {
                req.setAttribute("error", "An account with this email already exists.");
                req.getRequestDispatcher("/WEB-INF/views/user/register.jsp").forward(req, resp);
                return;
            }

            User user = new User();
            user.setFullName(fullName);
            user.setEmail(email.toLowerCase());
            user.setPhone(normPhone != null ? normPhone : rawPhone);
            user.setPasswordHash(PasswordUtil.hashPassword(password));
            user.setRole(role);
            user.setActive(true);
            user.setAuthProvider("LOCAL");

            int userId = userDAO.createUser(user);
            user.setUserId(userId);

            if ("DELIVERY_PARTNER".equals(role)) {
                DeliveryPartner dp = new DeliveryPartner();
                dp.setUserId(userId);
                dp.setVehicleType(ValidationUtil.isBlank(req.getParameter("vehicleType")) ? "Bike" : req.getParameter("vehicleType").trim());
                dp.setVehicleNumber(ValidationUtil.isBlank(req.getParameter("vehicleNumber")) ? "KA-01-CK-100" : req.getParameter("vehicleNumber").trim());
                dp.setLicenseNumber(ValidationUtil.isBlank(req.getParameter("licenseNumber")) ? "DL-CK-2026" : req.getParameter("licenseNumber").trim());
                dp.setCurrentCity(ValidationUtil.isBlank(req.getParameter("city")) ? "Bengaluru" : req.getParameter("city").trim());
                dp.setAvailabilityStatus("AVAILABLE");
                deliveryDAO.registerPartner(dp);
            } else if ("RESTAURANT_OWNER".equals(role)) {
                PartnerOnboardingServlet.createPendingRestaurant(req, user, restaurantDAO);
                AuthService.establishSession(req, user, "ONBOARD_RESTAURANT");
                req.getSession().setAttribute("approvalPendingMsg",
                        "Kitchen application submitted! Status: PENDING Admin Verification.");
                resp.sendRedirect(req.getContextPath() + "/approval-status");
                return;
            }

            AuthService.establishSession(req, user, "REGISTER");
            resp.sendRedirect(AuthService.resolveRoleRedirect(req, user, null));
        } catch (SQLException e) {
            req.setAttribute("error", "Database error during registration: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/user/register.jsp").forward(req, resp);
        }
    }
}
