package com.fooddelivery.service;

import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.DeliveryAssignment;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared authorization & GPS telemetry validation for live order tracking across HTTP, SSE, and WebSockets.
 * Prevents IDOR and filters inaccurate / impossible-jump rider GPS pings.
 */
public final class TrackingAuthService {

    private static final OrderDAO orderDAO = new OrderDAOImpl();
    private static final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private static final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();

    private static final Map<Integer, long[]> LAST_PING_META = new ConcurrentHashMap<>(); // orderId -> {timeMs}
    private static final Map<Integer, double[]> LAST_PING_COORDS = new ConcurrentHashMap<>();

    private TrackingAuthService() {
    }

    public static boolean canAccessOrder(User user, int orderId, String shareToken) throws SQLException {
        if (!ValidationUtil.isBlank(shareToken)) {
            Order shared = orderDAO.getOrderByShareToken(shareToken.trim());
            return shared != null && shared.getOrderId() == orderId;
        }
        if (user == null || orderId <= 0) {
            return false;
        }
        if ("ADMIN".equals(user.getRole())) {
            return true;
        }
        Order order = orderDAO.getOrderById(orderId);
        if (order == null) {
            return false;
        }
        if (order.getUserId() == user.getUserId()) {
            return true;
        }
        if ("RESTAURANT_OWNER".equals(user.getRole())) {
            Restaurant rest = restaurantDAO.getRestaurantById(order.getRestaurantId());
            return rest != null && rest.getOwnerId() != null && rest.getOwnerId().intValue() == user.getUserId();
        }
        if ("DELIVERY_PARTNER".equals(user.getRole())) {
            DeliveryPartner dp = deliveryDAO.getPartnerByUserId(user.getUserId());
            DeliveryAssignment da = deliveryDAO.getAssignmentByOrderId(orderId);
            return dp != null && da != null && da.getPartnerId() == dp.getPartnerId();
        }
        return false;
    }

    public static boolean canSendLocationUpdate(User user, int orderId) throws SQLException {
        if (user == null || orderId <= 0) return false;
        if ("ADMIN".equals(user.getRole())) return true;
        if (!"DELIVERY_PARTNER".equals(user.getRole())) return false;
        DeliveryPartner dp = deliveryDAO.getPartnerByUserId(user.getUserId());
        DeliveryAssignment da = deliveryDAO.getAssignmentByOrderId(orderId);
        return dp != null && da != null && da.getPartnerId() == dp.getPartnerId();
    }

    public static boolean isValidGpsPing(int orderId, double lat, double lng, double accuracyM) {
        if (Double.isNaN(lat) || Double.isNaN(lng) || Math.abs(lat) > 90.0 || Math.abs(lng) > 180.0
                || (Math.abs(lat) < 0.0001 && Math.abs(lng) < 0.0001)) {
            return false;
        }
        if (accuracyM > 500.0) {
            return false;
        }
        long now = System.currentTimeMillis();
        double[] prev = LAST_PING_COORDS.get(orderId);
        long[] prevMeta = LAST_PING_META.get(orderId);
        if (prev != null && prevMeta != null) {
            long elapsedSec = (now - prevMeta[0]) / 1000L;
            double dtHours = Math.max(1.0, elapsedSec) / 3600.0;
            double distKm = MapService.calculateDistanceKm(prev[0], prev[1], lat, lng);
            if (elapsedSec < 120 && dtHours < (60.0 / 3600.0) && (distKm / dtHours) > 150.0) {
                return false; // reject impossible velocity teleport (> 150 km/h)
            }
        }
        LAST_PING_COORDS.put(orderId, new double[]{lat, lng});
        LAST_PING_META.put(orderId, new long[]{now});
        return true;
    }

    public static void persistPartnerLocation(Integer orderId, Integer partnerId, double lat, double lng,
                                              double accuracyM, double speedMps, double headingDeg, int batteryPct) {
        try (Connection conn = DBConnection.getConnection()) {
            if (partnerId != null && partnerId > 0) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE delivery_partners SET current_lat = ?, current_lng = ?, last_seen_at = NOW() WHERE partner_id = ?")) {
                    ps.setDouble(1, lat);
                    ps.setDouble(2, lng);
                    ps.setInt(3, partnerId);
                    ps.executeUpdate();
                }
            }
            if (orderId != null && orderId > 0) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO delivery_locations (order_id, partner_id, lat, lng, accuracy_m, speed_mps, heading_deg, battery_pct) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setInt(1, orderId);
                    if (partnerId != null && partnerId > 0) ps.setInt(2, partnerId);
                    else ps.setNull(2, java.sql.Types.INTEGER);
                    ps.setDouble(3, lat);
                    ps.setDouble(4, lng);
                    ps.setDouble(5, accuracyM);
                    ps.setDouble(6, speedMps);
                    ps.setDouble(7, headingDeg);
                    ps.setInt(8, batteryPct);
                    ps.executeUpdate();
                }
            }
        } catch (SQLException ignored) {
        }
    }
}
