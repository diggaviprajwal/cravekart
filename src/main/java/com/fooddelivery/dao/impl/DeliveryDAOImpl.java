package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.model.DeliveryAssignment;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DeliveryDAOImpl implements DeliveryDAO {

    private static final String ASSIGNMENT_SELECT_SQL =
            "SELECT da.*, u.full_name AS partner_name, u.phone AS partner_phone, dp.rating AS partner_rating, dp.vehicle_type, dp.vehicle_number, "
            + "r.name AS restaurant_name, r.address AS restaurant_address, r.latitude AS rest_lat, r.longitude AS rest_lng, "
            + "cu.full_name AS customer_name, COALESCE(o.delivery_lat, a.lat) AS cust_lat, COALESCE(o.delivery_lng, a.lng) AS cust_lng, "
            + "CONCAT(a.street_address, ', ', a.city, ' - ', a.postal_code) AS delivery_address, o.grand_total, o.delivery_otp "
            + "FROM delivery_assignments da "
            + "JOIN delivery_partners dp ON da.partner_id = dp.partner_id "
            + "JOIN users u ON dp.user_id = u.user_id "
            + "JOIN orders o ON da.order_id = o.order_id "
            + "JOIN restaurants r ON o.restaurant_id = r.restaurant_id "
            + "JOIN users cu ON o.user_id = cu.user_id "
            + "JOIN addresses a ON o.address_id = a.address_id ";

    @Override
    public int registerPartner(DeliveryPartner partner) throws SQLException {
        String sql = "INSERT INTO delivery_partners (user_id, vehicle_type, vehicle_number, license_number, current_city, availability_status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, partner.getUserId());
            ps.setString(2, partner.getVehicleType());
            ps.setString(3, partner.getVehicleNumber());
            ps.setString(4, partner.getLicenseNumber());
            ps.setString(5, partner.getCurrentCity());
            ps.setString(6, partner.getAvailabilityStatus() != null ? partner.getAvailabilityStatus() : "AVAILABLE");
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return -1;
    }

    @Override
    public DeliveryPartner getPartnerByUserId(int userId) throws SQLException {
        String sql = "SELECT dp.*, u.full_name, u.phone, u.email "
                + "FROM delivery_partners dp JOIN users u ON dp.user_id = u.user_id WHERE dp.user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapPartner(rs);
                }
            }
        }
        return null;
    }

    @Override
    public List<DeliveryPartner> getAvailablePartners() throws SQLException {
        String sql = "SELECT dp.*, u.full_name, u.phone, u.email "
                + "FROM delivery_partners dp JOIN users u ON dp.user_id = u.user_id "
                + "WHERE dp.availability_status = 'AVAILABLE' AND COALESCE(dp.approval_status, 'APPROVED') = 'APPROVED' AND u.is_active = TRUE ORDER BY dp.rating DESC";
        List<DeliveryPartner> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapPartner(rs));
            }
        }
        return list;
    }

    @Override
    public List<DeliveryPartner> getAllPartners() throws SQLException {
        String sql = "SELECT dp.*, u.full_name, u.phone, u.email "
                + "FROM delivery_partners dp JOIN users u ON dp.user_id = u.user_id ORDER BY dp.created_at DESC";
        List<DeliveryPartner> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapPartner(rs));
            }
        }
        return list;
    }

    @Override
    public boolean updateAvailability(int partnerId, String status) throws SQLException {
        String sql = "UPDATE delivery_partners SET availability_status = ? WHERE partner_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, partnerId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updatePartnerProfile(DeliveryPartner partner) throws SQLException {
        String sql = "UPDATE delivery_partners SET vehicle_type = ?, vehicle_number = ?, license_number = ?, "
                + "current_city = ?, zone_name = ?, payout_upi = ?, availability_status = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, partner.getVehicleType());
            ps.setString(2, partner.getVehicleNumber());
            ps.setString(3, partner.getLicenseNumber());
            ps.setString(4, partner.getCurrentCity());
            ps.setString(5, partner.getZoneName());
            ps.setString(6, partner.getPayoutUpi());
            ps.setString(7, partner.getAvailabilityStatus() != null ? partner.getAvailabilityStatus() : "OFFLINE");
            ps.setInt(8, partner.getUserId());
            int rows = ps.executeUpdate();
            if (rows > 0) return true;
        }
        int pid = registerPartner(partner);
        if (pid > 0) {
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "UPDATE delivery_partners SET payout_upi = ?, zone_name = ? WHERE partner_id = ?")) {
                ps.setString(1, partner.getPayoutUpi());
                ps.setString(2, partner.getZoneName());
                ps.setInt(3, pid);
                ps.executeUpdate();
            } catch (SQLException ignored) {}
            return true;
        }
        return false;
    }

    @Override
    public boolean updatePartnerLocation(int partnerId, double lat, double lng) throws SQLException {
        String sql = "UPDATE delivery_partners SET current_lat = ?, current_lng = ?, last_seen_at = CURRENT_TIMESTAMP WHERE partner_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, lat);
            ps.setDouble(2, lng);
            ps.setInt(3, partnerId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean assignOrderToPartner(int orderId, int partnerId, int adminUserId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String upsertAssign = "INSERT INTO delivery_assignments (order_id, partner_id, delivery_status) "
                        + "VALUES (?, ?, 'ASSIGNED') "
                        + "ON DUPLICATE KEY UPDATE partner_id = VALUES(partner_id), delivery_status = 'ASSIGNED', assigned_at = CURRENT_TIMESTAMP";
                try (PreparedStatement ps = conn.prepareStatement(upsertAssign)) {
                    ps.setInt(1, orderId);
                    ps.setInt(2, partnerId);
                    ps.executeUpdate();
                }

                try (PreparedStatement psPartner = conn.prepareStatement(
                        "UPDATE delivery_partners SET availability_status = 'BUSY' WHERE partner_id = ?")) {
                    psPartner.setInt(1, partnerId);
                    psPartner.executeUpdate();
                }

                try (PreparedStatement psOrder = conn.prepareStatement(
                        "UPDATE orders SET order_status = 'PREPARING' WHERE order_id = ? AND order_status IN ('PLACED', 'CONFIRMED')")) {
                    psOrder.setInt(1, orderId);
                    psOrder.executeUpdate();
                }

                try (PreparedStatement psHist = conn.prepareStatement(
                        "INSERT INTO order_status_history (order_id, status, remarks, changed_by_user_id) VALUES (?, 'PREPARING', 'Delivery partner assigned and kitchen preparing order', ?)")) {
                    psHist.setInt(1, orderId);
                    psHist.setInt(2, adminUserId);
                    psHist.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    @Override
    public List<DeliveryAssignment> getAssignmentsByPartnerId(int partnerId) throws SQLException {
        String sql = "SELECT da.*, u.full_name AS partner_name, u.phone AS partner_phone, dp.rating AS partner_rating, dp.vehicle_type, dp.vehicle_number, "
                + "r.name AS restaurant_name, r.address AS restaurant_address, r.latitude AS rest_lat, r.longitude AS rest_lng, "
                + "cu.full_name AS customer_name, COALESCE(o.delivery_lat, a.lat) AS cust_lat, COALESCE(o.delivery_lng, a.lng) AS cust_lng, "
                + "CONCAT(a.street_address, ', ', a.city, ' - ', a.postal_code) AS delivery_address, o.grand_total, o.delivery_otp "
                + "FROM delivery_assignments da "
                + "JOIN delivery_partners dp ON da.partner_id = dp.partner_id "
                + "JOIN users u ON dp.user_id = u.user_id "
                + "JOIN orders o ON da.order_id = o.order_id "
                + "JOIN restaurants r ON o.restaurant_id = r.restaurant_id "
                + "JOIN users cu ON o.user_id = cu.user_id "
                + "JOIN addresses a ON o.address_id = a.address_id "
                + "WHERE da.partner_id = ? ORDER BY da.assigned_at DESC";
        List<DeliveryAssignment> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, partnerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAssignment(rs));
                }
            }
        }
        return list;
    }

    @Override
    public DeliveryAssignment getAssignmentByOrderId(int orderId) throws SQLException {
        String sql = ASSIGNMENT_SELECT_SQL + "WHERE da.order_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapAssignment(rs);
                }
            }
        }
        return null;
    }

    @Override
    public Map<Integer, DeliveryAssignment> getAllAssignmentsByOrderIdMap() throws SQLException {
        Map<Integer, DeliveryAssignment> map = new HashMap<>();
        String sql = ASSIGNMENT_SELECT_SQL + "ORDER BY da.assignment_id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                DeliveryAssignment da = mapAssignment(rs);
                map.put(da.getOrderId(), da);
            }
        }
        return map;
    }

    @Override
    public boolean updateDeliveryStatus(int assignmentId, String newDeliveryStatus, int partnerUserId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int orderId = -1;
                int partnerId = -1;
                try (PreparedStatement psLookup = conn.prepareStatement(
                        "SELECT order_id, partner_id FROM delivery_assignments WHERE assignment_id = ?")) {
                    psLookup.setInt(1, assignmentId);
                    try (ResultSet rs = psLookup.executeQuery()) {
                        if (rs.next()) {
                            orderId = rs.getInt("order_id");
                            partnerId = rs.getInt("partner_id");
                        }
                    }
                }
                if (orderId <= 0) {
                    conn.rollback();
                    return false;
                }

                String updateAssignSql = "UPDATE delivery_assignments SET delivery_status = ?, "
                        + "picked_up_at = IF(? IN ('PICKED_UP', 'IN_TRANSIT', 'NEARBY') AND picked_up_at IS NULL, CURRENT_TIMESTAMP, picked_up_at), "
                        + "delivered_at = IF(? = 'DELIVERED', CURRENT_TIMESTAMP, delivered_at) "
                        + "WHERE assignment_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateAssignSql)) {
                    ps.setString(1, newDeliveryStatus);
                    ps.setString(2, newDeliveryStatus);
                    ps.setString(3, newDeliveryStatus);
                    ps.setInt(4, assignmentId);
                    ps.executeUpdate();
                }

                String orderStatus;
                String remarks;
                switch (newDeliveryStatus) {
                    case "ARRIVED_RESTAURANT":
                        orderStatus = "READY";
                        remarks = "Delivery partner arrived at kitchen & awaiting pickup";
                        break;
                    case "PICKED_UP":
                        orderStatus = "PICKED_UP";
                        remarks = "Delivery partner has picked up your order from kitchen";
                        break;
                    case "IN_TRANSIT":
                        orderStatus = "OUT_FOR_DELIVERY";
                        remarks = "Delivery partner is en route to your doorstep";
                        break;
                    case "NEARBY":
                        orderStatus = "NEARBY";
                        remarks = "Rider is nearby (< 300m)! Keep your Delivery OTP ready";
                        break;
                    case "DELIVERED":
                        orderStatus = "DELIVERED";
                        remarks = "Order delivered successfully! Enjoy your meal";
                        break;
                    default:
                        orderStatus = "PREPARING";
                        remarks = "Delivery update: " + newDeliveryStatus;
                }

                String updateOrderSql = "UPDATE orders SET order_status = ?, "
                        + "payment_status = IF(? = 'DELIVERED' AND payment_status = 'PENDING', 'PAID', payment_status) "
                        + "WHERE order_id = ?";
                try (PreparedStatement psOrder = conn.prepareStatement(updateOrderSql)) {
                    psOrder.setString(1, orderStatus);
                    psOrder.setString(2, orderStatus);
                    psOrder.setInt(3, orderId);
                    psOrder.executeUpdate();
                }

                if ("DELIVERED".equals(newDeliveryStatus)) {
                    try (PreparedStatement psPay = conn.prepareStatement(
                            "UPDATE payments SET status = 'SUCCESS', paid_at = COALESCE(paid_at, CURRENT_TIMESTAMP) WHERE order_id = ? AND payment_method = 'COD'")) {
                        psPay.setInt(1, orderId);
                        psPay.executeUpdate();
                    }
                    try (PreparedStatement psPartner = conn.prepareStatement(
                            "UPDATE delivery_partners SET availability_status = 'AVAILABLE' WHERE partner_id = ?")) {
                        psPartner.setInt(1, partnerId);
                        psPartner.executeUpdate();
                    }
                }

                try (PreparedStatement psHist = conn.prepareStatement(
                        "INSERT INTO order_status_history (order_id, status, remarks, changed_by_user_id) VALUES (?, ?, ?, ?)")) {
                    psHist.setInt(1, orderId);
                    psHist.setString(2, orderStatus);
                    psHist.setString(3, remarks);
                    psHist.setInt(4, partnerUserId);
                    psHist.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private DeliveryPartner mapPartner(ResultSet rs) throws SQLException {
        DeliveryPartner dp = new DeliveryPartner();
        dp.setPartnerId(rs.getInt("partner_id"));
        dp.setUserId(rs.getInt("user_id"));
        dp.setFullName(rs.getString("full_name"));
        dp.setPhone(rs.getString("phone"));
        dp.setEmail(rs.getString("email"));
        dp.setVehicleType(rs.getString("vehicle_type"));
        dp.setVehicleNumber(rs.getString("vehicle_number"));
        dp.setLicenseNumber(rs.getString("license_number"));
        dp.setCurrentCity(rs.getString("current_city"));
        try { if (rs.getObject("current_lat") != null) dp.setCurrentLat(rs.getDouble("current_lat")); } catch (SQLException ignored) {}
        try { if (rs.getObject("current_lng") != null) dp.setCurrentLng(rs.getDouble("current_lng")); } catch (SQLException ignored) {}
        dp.setAvailabilityStatus(rs.getString("availability_status"));
        dp.setRating(rs.getBigDecimal("rating"));
        try {
            String ap = rs.getString("approval_status");
            if (ap != null) dp.setApprovalStatus(ap);
        } catch (SQLException ignored) {}
        try { dp.setPayoutUpi(rs.getString("payout_upi")); } catch (SQLException ignored) {}
        try { dp.setZoneName(rs.getString("zone_name")); } catch (SQLException ignored) {}
        dp.setCreatedAt(rs.getTimestamp("created_at"));
        return dp;
    }

    private DeliveryAssignment mapAssignment(ResultSet rs) throws SQLException {
        DeliveryAssignment da = new DeliveryAssignment();
        da.setAssignmentId(rs.getInt("assignment_id"));
        da.setOrderId(rs.getInt("order_id"));
        da.setPartnerId(rs.getInt("partner_id"));
        da.setPartnerName(rs.getString("partner_name"));
        da.setPartnerPhone(rs.getString("partner_phone"));
        try { da.setPartnerRating(rs.getBigDecimal("partner_rating")); } catch (SQLException ignored) {}
        da.setVehicleType(rs.getString("vehicle_type"));
        da.setVehicleNumber(rs.getString("vehicle_number"));
        da.setRestaurantName(rs.getString("restaurant_name"));
        da.setRestaurantAddress(rs.getString("restaurant_address"));
        try { if (rs.getObject("rest_lat") != null) da.setRestLat(rs.getDouble("rest_lat")); } catch (SQLException ignored) {}
        try { if (rs.getObject("rest_lng") != null) da.setRestLng(rs.getDouble("rest_lng")); } catch (SQLException ignored) {}
        da.setCustomerName(rs.getString("customer_name"));
        da.setDeliveryAddress(rs.getString("delivery_address"));
        try { if (rs.getObject("cust_lat") != null) da.setCustLat(rs.getDouble("cust_lat")); } catch (SQLException ignored) {}
        try { if (rs.getObject("cust_lng") != null) da.setCustLng(rs.getDouble("cust_lng")); } catch (SQLException ignored) {}
        da.setGrandTotal(rs.getBigDecimal("grand_total"));
        try { da.setDeliveryOtp(rs.getString("delivery_otp")); } catch (SQLException ignored) {}
        da.setAssignedAt(rs.getTimestamp("assigned_at"));
        da.setPickedUpAt(rs.getTimestamp("picked_up_at"));
        da.setDeliveredAt(rs.getTimestamp("delivered_at"));
        da.setDeliveryStatus(rs.getString("delivery_status"));
        return da;
    }
}
