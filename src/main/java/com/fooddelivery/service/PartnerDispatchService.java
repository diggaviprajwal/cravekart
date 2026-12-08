package com.fooddelivery.service;

import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.websocket.OrderDispatchSocket;
import com.fooddelivery.websocket.OrderTrackingSocket;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Nearest-partner auto-dispatch engine with 30-second accept timer and automatic cascade.
 */
public final class PartnerDispatchService {

    private static final int OFFER_TIMEOUT_SECONDS = 30;
    private static final ScheduledExecutorService TIMER = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "CraveKart-DispatchTimer");
        t.setDaemon(true);
        return t;
    });

    private static final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();
    private static final OrderDAO orderDAO = new OrderDAOImpl();
    private static final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    private PartnerDispatchService() {
    }

    public static void autoDispatchOrder(int orderId) {
        try {
            Order order = orderDAO.getOrderById(orderId);
            if (order == null || "CANCELLED".equals(order.getOrderStatus()) || "DELIVERED".equals(order.getOrderStatus())) {
                return;
            }
            if (deliveryDAO.getAssignmentByOrderId(orderId) != null) {
                return; // already assigned
            }

            Restaurant rest = restaurantDAO.getRestaurantById(order.getRestaurantId());
            double[] restCoords = MapService.resolveRestaurantLatLng(rest);

            Set<Integer> excludedPartners = loadAttemptedPartnerIds(orderId);
            List<DeliveryPartner> available = deliveryDAO.getAvailablePartners();
            List<DeliveryPartner> candidates = new ArrayList<>();
            for (DeliveryPartner dp : available) {
                if (!excludedPartners.contains(dp.getPartnerId())) {
                    candidates.add(dp);
                }
            }
            if (candidates.isEmpty()) {
                return;
            }

            candidates.sort(Comparator.comparingDouble(dp -> {
                double[] pCoords = resolvePartnerCoords(dp);
                return MapService.calculateDistanceKm(restCoords[0], restCoords[1], pCoords[0], pCoords[1]);
            }));

            DeliveryPartner nearest = candidates.get(0);
            int offerId = createOffer(orderId, nearest.getPartnerId());
            if (offerId > 0) {
                double[] pCoords = resolvePartnerCoords(nearest);
                double dist = MapService.calculateDistanceKm(restCoords[0], restCoords[1], pCoords[0], pCoords[1]);
                OrderDispatchSocket.broadcastEvent("DISPATCH_OFFER", orderId,
                        "Order #" + orderId + " offered to nearest rider " + nearest.getFullName()
                                + " (" + dist + " km away) — 30s to accept!");
                OrderTrackingSocket.broadcastStatus(orderId, order.getOrderStatus(), order.getPaymentStatus(),
                        "Paging nearest rider " + nearest.getFullName() + " (" + dist + " km from kitchen)...");

                TIMER.schedule(() -> handleOfferTimeout(offerId, orderId), OFFER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
        } catch (SQLException e) {
            System.err.println("[Dispatch] Auto-dispatch error: " + e.getMessage());
        }
    }

    private static void handleOfferTimeout(int offerId, int orderId) {
        try (Connection conn = DBConnection.getConnection()) {
            String sql = "UPDATE partner_dispatch_offers SET status = 'EXPIRED' WHERE offer_id = ? AND status = 'PENDING'";
            int changed;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, offerId);
                changed = ps.executeUpdate();
            }
            if (changed > 0) {
                OrderDispatchSocket.broadcastEvent("DISPATCH_CASCADE", orderId,
                        "Offer #" + offerId + " timed out after 30s — cascading Order #" + orderId + " to next rider!");
                autoDispatchOrder(orderId);
            }
        } catch (SQLException ignored) {
        }
    }

    public static boolean acceptOffer(int offerId, int partnerId, int partnerUserId) throws SQLException {
        int orderId = -1;
        try (Connection conn = DBConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT order_id FROM partner_dispatch_offers WHERE offer_id = ? AND partner_id = ? AND status = 'PENDING' AND expires_at > NOW()")) {
                ps.setInt(1, offerId);
                ps.setInt(2, partnerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        orderId = rs.getInt("order_id");
                    }
                }
            }
            if (orderId <= 0) return false;

            try (PreparedStatement psUpd = conn.prepareStatement(
                    "UPDATE partner_dispatch_offers SET status = 'ACCEPTED' WHERE offer_id = ?")) {
                psUpd.setInt(1, offerId);
                psUpd.executeUpdate();
            }
        }

        boolean assigned = deliveryDAO.assignOrderToPartner(orderId, partnerId, partnerUserId);
        if (assigned) {
            Order updated = orderDAO.getOrderById(orderId);
            if (updated != null) {
                OrderTrackingSocket.broadcastStatus(orderId, updated.getOrderStatus(), updated.getPaymentStatus(),
                        "Rider accepted! En route to pick up from " + updated.getRestaurantName());
                OrderDispatchSocket.broadcastEvent("PARTNER_ASSIGNED", orderId,
                        "Order #" + orderId + " accepted by delivery partner!");
            }
        }
        return assigned;
    }

    public static void declineOffer(int offerId, int partnerId) throws SQLException {
        int orderId = -1;
        try (Connection conn = DBConnection.getConnection()) {
            try (PreparedStatement psSel = conn.prepareStatement(
                    "SELECT order_id FROM partner_dispatch_offers WHERE offer_id = ? AND partner_id = ?")) {
                psSel.setInt(1, offerId);
                psSel.setInt(2, partnerId);
                try (ResultSet rs = psSel.executeQuery()) {
                    if (rs.next()) orderId = rs.getInt("order_id");
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE partner_dispatch_offers SET status = 'DECLINED' WHERE offer_id = ? AND partner_id = ? AND status = 'PENDING'")) {
                ps.setInt(1, offerId);
                ps.setInt(2, partnerId);
                ps.executeUpdate();
            }
        }
        if (orderId > 0) {
            OrderDispatchSocket.broadcastEvent("DISPATCH_CASCADE", orderId,
                    "Rider declined Order #" + orderId + " — cascading to next available partner!");
            autoDispatchOrder(orderId);
        }
    }

    public static List<Map<String, Object>> getPendingOffersForPartner(int partnerId) throws SQLException {
        expireStaleOffers();
        String sql = "SELECT o_off.offer_id, o_off.order_id, o_off.expires_at, "
                + "TIMESTAMPDIFF(SECOND, NOW(), o_off.expires_at) AS seconds_left, "
                + "r.name AS restaurant_name, r.address AS restaurant_address, r.latitude AS rest_lat, r.longitude AS rest_lng, "
                + "o.grand_total, CONCAT(a.street_address, ', ', a.city) AS delivery_address, "
                + "COALESCE(o.delivery_lat, a.lat) AS cust_lat, COALESCE(o.delivery_lng, a.lng) AS cust_lng "
                + "FROM partner_dispatch_offers o_off "
                + "JOIN orders o ON o_off.order_id = o.order_id "
                + "JOIN restaurants r ON o.restaurant_id = r.restaurant_id "
                + "JOIN addresses a ON o.address_id = a.address_id "
                + "WHERE o_off.partner_id = ? AND o_off.status = 'PENDING' AND o_off.expires_at > NOW() "
                + "ORDER BY o_off.created_at DESC";
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, partnerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new HashMap<>();
                    m.put("offerId", rs.getInt("offer_id"));
                    m.put("orderId", rs.getInt("order_id"));
                    m.put("secondsLeft", Math.max(1, rs.getInt("seconds_left")));
                    m.put("restaurantName", rs.getString("restaurant_name"));
                    m.put("restaurantAddress", rs.getString("restaurant_address"));
                    m.put("deliveryAddress", rs.getString("delivery_address"));
                    m.put("grandTotal", rs.getBigDecimal("grand_total"));
                    if (rs.getObject("rest_lat") != null) m.put("restLat", rs.getDouble("rest_lat"));
                    if (rs.getObject("rest_lng") != null) m.put("restLng", rs.getDouble("rest_lng"));
                    if (rs.getObject("cust_lat") != null) m.put("custLat", rs.getDouble("cust_lat"));
                    if (rs.getObject("cust_lng") != null) m.put("custLng", rs.getDouble("cust_lng"));
                    list.add(m);
                }
            }
        }
        return list;
    }

    private static void expireStaleOffers() throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE partner_dispatch_offers SET status = 'EXPIRED' WHERE status = 'PENDING' AND expires_at <= NOW()")) {
            ps.executeUpdate();
        }
    }

    private static int createOffer(int orderId, int partnerId) throws SQLException {
        String sql = "INSERT INTO partner_dispatch_offers (order_id, partner_id, status, expires_at) VALUES (?, ?, 'PENDING', ?)";
        Timestamp expiresAt = new Timestamp(System.currentTimeMillis() + OFFER_TIMEOUT_SECONDS * 1000L);
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, orderId);
            ps.setInt(2, partnerId);
            ps.setTimestamp(3, expiresAt);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        return -1;
    }

    private static Set<Integer> loadAttemptedPartnerIds(int orderId) throws SQLException {
        Set<Integer> ids = new HashSet<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT partner_id FROM partner_dispatch_offers WHERE order_id = ?")) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getInt(1));
            }
        }
        return ids;
    }

    private static double[] resolvePartnerCoords(DeliveryPartner dp) {
        if (dp.getCurrentLat() != null && dp.getCurrentLng() != null) {
            return new double[]{dp.getCurrentLat(), dp.getCurrentLng()};
        }
        return LocationUtil.resolveCityFallbackCoords(dp.getCurrentCity(), dp.getCurrentCity());
    }

    public static void shutdown() {
        TIMER.shutdownNow();
    }
}
