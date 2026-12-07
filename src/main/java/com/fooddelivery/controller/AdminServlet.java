package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.CouponDAOImpl;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.Coupon;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.MapService;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.util.ValidationUtil;
import com.fooddelivery.websocket.OrderDispatchSocket;
import com.fooddelivery.websocket.OrderTrackingSocket;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@WebServlet("/admin")
public class AdminServlet extends HttpServlet {

    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();
    private final UserDAO userDAO = new UserDAOImpl();
    private final CouponDAOImpl couponDAO = new CouponDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String export = req.getParameter("export");
        String format = req.getParameter("format");

        try {
            List<Order> orders = orderDAO.getAllOrders();

            if ("csv".equalsIgnoreCase(export)) {
                resp.setContentType("text/csv;charset=UTF-8");
                resp.setHeader("Content-Disposition", "attachment; filename=\"cravekart_orders_report.csv\"");
                PrintWriter out = resp.getWriter();
                out.println("OrderID,Customer,Restaurant,OrderStatus,PaymentStatus,ItemSubtotal,DeliveryFee,Tax,GrandTotal,CreatedAt");
                for (Order o : orders) {
                    out.printf("%d,%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                            o.getOrderId(),
                            csvEscape(o.getCustomerName()),
                            csvEscape(o.getRestaurantName()),
                            csvEscape(o.getOrderStatus()),
                            csvEscape(o.getPaymentStatus()),
                            o.getTotalAmount(),
                            o.getDeliveryFee(),
                            o.getTaxAmount(),
                            o.getGrandTotal(),
                            csvEscape(String.valueOf(o.getCreatedAt())));
                }
                out.flush();
                return;
            }

            List<Restaurant> restaurants = restaurantDAO.getAllRestaurants();
            List<DeliveryPartner> partners = deliveryDAO.getAllPartners();

            if ("heatmap".equalsIgnoreCase(format)) {
                resp.setContentType("application/json;charset=UTF-8");
                StringBuilder ordersArr = new StringBuilder("[");
                boolean firstO = true;
                for (Order o : orders) {
                    if ("CANCELLED".equals(o.getOrderStatus())) continue;
                    Address a = addressDAO.getAddressById(o.getAddressId());
                    Restaurant rest = restaurantDAO.getRestaurantById(o.getRestaurantId());
                    double[] rc = MapService.resolveRestaurantLatLng(rest);
                    double lat = (a != null && a.getLat() != null) ? a.getLat() : rc[0];
                    double lng = (a != null && a.getLng() != null) ? a.getLng() : rc[1];
                    if (!firstO) ordersArr.append(",");
                    firstO = false;
                    ordersArr.append("{")
                            .append("\"orderId\":").append(o.getOrderId()).append(",")
                            .append("\"restaurant\":").append(JsonUtil.quote(o.getRestaurantName())).append(",")
                            .append("\"status\":").append(JsonUtil.quote(o.getOrderStatus())).append(",")
                            .append("\"total\":").append(o.getGrandTotal()).append(",")
                            .append("\"lat\":").append(lat).append(",")
                            .append("\"lng\":").append(lng)
                            .append("}");
                }
                ordersArr.append("]");

                StringBuilder pArr = new StringBuilder("[");
                boolean firstP = true;
                for (DeliveryPartner dp : partners) {
                    double[] pc = (dp.getCurrentLat() != null && dp.getCurrentLng() != null)
                            ? new double[]{dp.getCurrentLat(), dp.getCurrentLng()}
                            : LocationUtil.resolveCityFallbackCoords(dp.getCurrentCity(), dp.getCurrentCity());
                    if (!firstP) pArr.append(",");
                    firstP = false;
                    pArr.append("{")
                            .append("\"partnerId\":").append(dp.getPartnerId()).append(",")
                            .append("\"name\":").append(JsonUtil.quote(dp.getFullName())).append(",")
                            .append("\"status\":").append(JsonUtil.quote(dp.getAvailabilityStatus())).append(",")
                            .append("\"city\":").append(JsonUtil.quote(dp.getCurrentCity())).append(",")
                            .append("\"lat\":").append(pc[0]).append(",")
                            .append("\"lng\":").append(pc[1])
                            .append("}");
                }
                pArr.append("]");
                resp.getWriter().write("{\"ok\":true,\"orders\":" + ordersArr + ",\"partners\":" + pArr + "}");
                return;
            }

            java.util.Map<Integer, com.fooddelivery.model.DeliveryAssignment> assignMap = deliveryDAO.getAllAssignmentsByOrderIdMap();
            for (Order o : orders) {
                o.setAssignment(assignMap.get(o.getOrderId()));
            }
            List<User> users = userDAO.getAllUsers();
            List<Coupon> coupons = couponDAO.getAllCoupons();

            BigDecimal totalRevenue = BigDecimal.ZERO;
            int activeOrders = 0;
            int cancelledCount = 0;
            int recentHourCount = 0;
            long hourAgo = System.currentTimeMillis() - 3600L * 1000L;
            for (Order o : orders) {
                if (!"CANCELLED".equals(o.getOrderStatus()) && !"FAILED".equals(o.getOrderStatus())) {
                    totalRevenue = totalRevenue.add(o.getGrandTotal());
                } else {
                    cancelledCount++;
                }
                if (!"DELIVERED".equals(o.getOrderStatus()) && !"CANCELLED".equals(o.getOrderStatus()) && !"FAILED".equals(o.getOrderStatus())) {
                    activeOrders++;
                }
                if (o.getCreatedAt() != null && o.getCreatedAt().getTime() >= hourAgo) {
                    recentHourCount++;
                }
            }

            double cancelRate = orders.isEmpty() ? 0.0 : Math.round((cancelledCount * 1000.0) / orders.size()) / 10.0;
            int avgDeliveryMins = queryAvgDeliveryMinutes();

            req.setAttribute("orders", orders);
            req.setAttribute("restaurants", restaurants);
            req.setAttribute("partners", partners);
            req.setAttribute("users", users);
            req.setAttribute("coupons", coupons);
            req.setAttribute("totalRevenue", totalRevenue);
            req.setAttribute("activeOrders", activeOrders);
            req.setAttribute("cancelRate", cancelRate);
            req.setAttribute("avgDeliveryMins", avgDeliveryMins);
            req.setAttribute("ordersLastHour", recentHourCount);
            req.getRequestDispatcher("/WEB-INF/views/admin/dashboard.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to load admin console: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/admin/dashboard.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User admin = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");

        try {
            if ("updateOrderStatus".equals(action)) {
                int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
                String newStatus = req.getParameter("orderStatus");
                String remarks = ValidationUtil.trimOrNull(req.getParameter("remarks"));
                if (ValidationUtil.isBlank(remarks)) {
                    remarks = "Status updated to " + newStatus + " by Admin";
                }
                if (orderId > 0 && !ValidationUtil.isBlank(newStatus)) {
                    orderDAO.updateOrderStatus(orderId, newStatus, remarks, admin.getUserId());
                    Order updated = orderDAO.getOrderById(orderId);
                    if (updated != null) {
                        OrderTrackingSocket.broadcastStatus(orderId, updated.getOrderStatus(), updated.getPaymentStatus(), remarks);
                    }
                    session.setAttribute("flashSuccess", "Order #" + orderId + " moved to " + newStatus);
                }
            } else if ("assignPartner".equals(action)) {
                int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
                int partnerId = ValidationUtil.parseInt(req.getParameter("partnerId"), -1);
                if (orderId > 0 && partnerId > 0) {
                    deliveryDAO.assignOrderToPartner(orderId, partnerId, admin.getUserId());
                    Order updated = orderDAO.getOrderById(orderId);
                    if (updated != null) {
                        OrderTrackingSocket.broadcastStatus(orderId, updated.getOrderStatus(), updated.getPaymentStatus(),
                                "Delivery partner assigned and kitchen is preparing your food!");
                        OrderDispatchSocket.broadcastEvent("PARTNER_ASSIGNED", orderId,
                                "Order #" + orderId + " assigned to delivery partner!");
                    }
                    session.setAttribute("flashSuccess", "Delivery partner assigned to Order #" + orderId);
                }
            } else if ("addRestaurant".equals(action)) {
                Restaurant r = new Restaurant();
                r.setOwnerId(admin.getUserId());
                r.setName(ValidationUtil.trimOrNull(req.getParameter("name")));
                r.setDescription(ValidationUtil.trimOrNull(req.getParameter("description")));
                r.setCuisineType(ValidationUtil.trimOrNull(req.getParameter("cuisineType")));
                r.setPhone(ValidationUtil.trimOrNull(req.getParameter("phone")));
                r.setEmail(ValidationUtil.trimOrNull(req.getParameter("email")));
                r.setAddress(ValidationUtil.trimOrNull(req.getParameter("address")));
                r.setCity(ValidationUtil.trimOrNull(req.getParameter("city")));
                double[] cityDefault = LocationUtil.resolveCityFallbackCoords(r.getAddress(), r.getCity());
                double lat = parseDoubleOrDefault(req.getParameter("latitude"), cityDefault[0]);
                double lng = parseDoubleOrDefault(req.getParameter("longitude"), cityDefault[1]);
                double rad = parseDoubleOrDefault(req.getParameter("deliveryRadiusKm"), 8.5);
                r.setLatitude(lat);
                r.setLongitude(lng);
                r.setDeliveryRadiusKm(rad);
                r.setImageUrl(ValidationUtil.trimOrNull(req.getParameter("imageUrl")));
                r.setRating(new BigDecimal("4.50"));
                r.setDeliveryTimeMins(ValidationUtil.parseInt(req.getParameter("deliveryTimeMins"), 25));
                r.setMinOrderAmount(ValidationUtil.parseBigDecimal(req.getParameter("minOrderAmount"), new BigDecimal("149.00")));
                r.setOpen(true);
                r.setApproved(true);
                restaurantDAO.addRestaurant(r);
                session.setAttribute("flashSuccess", "Restaurant '" + r.getName() + "' added with delivery pin (" + lat + ", " + lng + ").");
            } else if ("updateRestaurantGeo".equals(action)) {
                int restaurantId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);
                double lat = parseDoubleOrDefault(req.getParameter("latitude"), 12.9166);
                double lng = parseDoubleOrDefault(req.getParameter("longitude"), 77.6101);
                double rad = parseDoubleOrDefault(req.getParameter("deliveryRadiusKm"), 8.5);
                if (restaurantId > 0) {
                    restaurantDAO.updateRestaurantGeo(restaurantId, lat, lng, rad);
                    session.setAttribute("flashSuccess", "Updated pin & " + rad + " km delivery radius for kitchen #" + restaurantId);
                }
            } else if ("toggleRestaurant".equals(action)) {
                int restaurantId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);
                boolean open = "true".equals(req.getParameter("open"));
                boolean approved = "true".equals(req.getParameter("approved"));
                if (restaurantId > 0) {
                    restaurantDAO.updateRestaurantStatus(restaurantId, open, approved);
                    recordAudit(admin.getUserId(), approved ? "APPROVE_RESTAURANT" : "SUSPEND_RESTAURANT",
                            "RESTAURANT", String.valueOf(restaurantId), "open=" + open + ",approved=" + approved, req.getRemoteAddr());
                    Restaurant updatedR = restaurantDAO.getRestaurantById(restaurantId);
                    if (updatedR != null) {
                        if (updatedR.getOwnerId() != null) {
                            try (Connection c = DBConnection.getConnection();
                                 PreparedStatement psN = c.prepareStatement(
                                         "INSERT INTO notifications (user_id, title, message, link_url) VALUES (?, ?, ?, ?)")) {
                                psN.setInt(1, updatedR.getOwnerId());
                                psN.setString(2, approved ? "Kitchen Approved! 🎉" : "Kitchen Status Updated");
                                psN.setString(3, approved
                                        ? (updatedR.getName() + " is now APPROVED & listed in All Restaurants! Open your Kitchen Dashboard to add dishes and accept orders.")
                                        : (updatedR.getName() + " was paused/suspended by Admin."));
                                psN.setString(4, "/restaurant-dashboard?restaurantId=" + restaurantId);
                                psN.executeUpdate();
                            } catch (SQLException ignored) {}
                        }
                        if (updatedR.getEmail() != null && !updatedR.getEmail().isBlank()) {
                            final Restaurant targetR = updatedR;
                            Thread mailThread = new Thread(() -> com.fooddelivery.service.EmailProvider.getConfigured().sendEmail(
                                    targetR.getEmail(),
                                    "CraveKart Kitchen Status: " + (approved ? "APPROVED" : "SUSPENDED"),
                                    com.fooddelivery.service.EmailProvider.buildBrandedHtml(
                                            "Kitchen Verification Update", "OPERATIONS",
                                            "<p>Your kitchen <strong>" + ValidationUtil.escapeHtml(targetR.getName())
                                            + "</strong> status is now: <strong>" + (approved ? "APPROVED & LIVE" : "SUSPENDED") + "</strong>.</p>", null, null),
                                    "Kitchen " + targetR.getName() + " is now " + (approved ? "APPROVED" : "SUSPENDED")),
                                    "cravekart-approve-mail");
                            mailThread.setDaemon(true);
                            mailThread.start();
                        }
                    }
                    session.setAttribute("flashSuccess", approved
                            ? ("Kitchen '" + (updatedR != null ? updatedR.getName() : "#" + restaurantId) + "' approved & now live in All Restaurants!")
                            : "Restaurant suspended / closed.");
                }
            } else if ("approvePartner".equals(action)) {
                int partnerId = ValidationUtil.parseInt(req.getParameter("partnerId"), -1);
                String decision = "REJECTED".equalsIgnoreCase(req.getParameter("decision")) ? "REJECTED" : "APPROVED";
                if (partnerId > 0) {
                    try (Connection c = DBConnection.getConnection()) {
                        try (PreparedStatement ps = c.prepareStatement(
                                "UPDATE delivery_partners SET approval_status = ?, availability_status = CASE WHEN ? = 'APPROVED' THEN 'AVAILABLE' ELSE 'OFFLINE' END WHERE partner_id = ?")) {
                            ps.setString(1, decision);
                            ps.setString(2, decision);
                            ps.setInt(3, partnerId);
                            ps.executeUpdate();
                        }
                        try (PreparedStatement psU = c.prepareStatement("SELECT user_id FROM delivery_partners WHERE partner_id = ?")) {
                            psU.setInt(1, partnerId);
                            try (ResultSet rsU = psU.executeQuery()) {
                                if (rsU.next()) {
                                    int uid = rsU.getInt(1);
                                    try (PreparedStatement psN = c.prepareStatement(
                                            "INSERT INTO notifications (user_id, title, message, link_url) VALUES (?, ?, ?, ?)")) {
                                        psN.setInt(1, uid);
                                        psN.setString(2, "APPROVED".equals(decision) ? "Rider KYC Approved! 🎉" : "Rider KYC Update");
                                        psN.setString(3, "APPROVED".equals(decision)
                                                ? "Your delivery partner KYC is approved! Open Delivery Hub to receive orders."
                                                : "Your delivery partner application status is now: " + decision);
                                        psN.setString(4, "/delivery");
                                        psN.executeUpdate();
                                    }
                                }
                            }
                        } catch (SQLException ignored) {}
                    }
                    recordAudit(admin.getUserId(), "PARTNER_" + decision, "DELIVERY_PARTNER",
                            String.valueOf(partnerId), "decision=" + decision, req.getRemoteAddr());
                    session.setAttribute("flashSuccess", "Delivery partner #" + partnerId + " marked " + decision + ".");
                }
            } else if ("toggleUser".equals(action)) {
                int userId = ValidationUtil.parseInt(req.getParameter("userId"), -1);
                boolean active = "true".equals(req.getParameter("active"));
                if (userId > 0 && userId != admin.getUserId()) {
                    userDAO.updateUserStatus(userId, active);
                    session.setAttribute("flashSuccess", "User status updated.");
                }
            } else if ("createCoupon".equals(action)) {
                String code = ValidationUtil.trimOrNull(req.getParameter("code"));
                if (!ValidationUtil.isBlank(code)) {
                    Coupon c = new Coupon();
                    c.setCode(code.toUpperCase());
                    c.setDiscountType(ValidationUtil.trimOrNull(req.getParameter("discountType")));
                    c.setDiscountValue(ValidationUtil.parseBigDecimal(req.getParameter("discountValue"), new BigDecimal("50.00")));
                    c.setMinOrderAmount(ValidationUtil.parseBigDecimal(req.getParameter("minOrderAmount"), new BigDecimal("199.00")));
                    c.setMaxDiscount(ValidationUtil.parseBigDecimal(req.getParameter("maxDiscount"), new BigDecimal("120.00")));
                    c.setDescription(ValidationUtil.trimOrNull(req.getParameter("description")));
                    c.setActive(true);
                    couponDAO.createCoupon(c);
                    session.setAttribute("flashSuccess", "Promo coupon " + c.getCode() + " published!");
                }
            } else if ("toggleCoupon".equals(action)) {
                int cid = ValidationUtil.parseInt(req.getParameter("couponId"), -1);
                boolean active = "true".equals(req.getParameter("active"));
                if (cid > 0) {
                    couponDAO.toggleCoupon(cid, active);
                    session.setAttribute("flashSuccess", "Coupon visibility updated.");
                }
            } else if ("deleteCoupon".equals(action)) {
                int cid = ValidationUtil.parseInt(req.getParameter("couponId"), -1);
                if (cid > 0) {
                    couponDAO.deleteCoupon(cid);
                    session.setAttribute("flashSuccess", "Coupon deleted.");
                }
            }
        } catch (SQLException e) {
            session.setAttribute("flashError", "Admin action failed: " + e.getMessage());
        }

        resp.sendRedirect(req.getContextPath() + "/admin");
    }

    private int queryAvgDeliveryMinutes() {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COALESCE(ROUND(AVG(TIMESTAMPDIFF(MINUTE, assigned_at, delivered_at))), 22) FROM delivery_assignments WHERE delivery_status = 'DELIVERED' AND delivered_at IS NOT NULL");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return Math.max(12, rs.getInt(1));
        } catch (SQLException ignored) {
        }
        return 22;
    }

    private String csvEscape(String val) {
        if (val == null) return "\"\"";
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }

    private void recordAudit(int actorId, String action, String targetType, String targetId, String details, String ip) {
        String sql = "INSERT INTO audit_logs (actor_user_id, action, target_type, target_id, details, ip_address) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, actorId);
            ps.setString(2, action);
            ps.setString(3, targetType);
            ps.setString(4, targetId);
            ps.setString(5, details);
            ps.setString(6, ip);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    private double parseDoubleOrDefault(String val, double def) {
        if (ValidationUtil.isBlank(val)) return def;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
