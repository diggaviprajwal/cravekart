package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.OrderStatusHistory;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class OrderDAOImpl implements OrderDAO {

    private static final String BASE_SELECT =
            "SELECT o.*, u.full_name AS customer_name, r.name AS restaurant_name, "
            + "CONCAT(a.street_address, IF(a.landmark IS NOT NULL AND a.landmark <> '', CONCAT(', ', a.landmark), ''), ', ', a.city, ', ', a.state, ' - ', a.postal_code) AS delivery_address_text "
            + "FROM orders o "
            + "JOIN users u ON o.user_id = u.user_id "
            + "JOIN restaurants r ON o.restaurant_id = r.restaurant_id "
            + "JOIN addresses a ON o.address_id = a.address_id ";

    @Override
    public int createOrder(Connection conn, Order order) throws SQLException {
        String sql = "INSERT INTO orders (user_id, restaurant_id, address_id, total_amount, delivery_fee, platform_fee, tip_amount, discount_amount, tax_amount, grand_total, order_status, payment_status, special_instructions, delivery_otp, share_token, share_expires_at, delivery_lat, delivery_lng, order_mode, scheduled_for) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, order.getUserId());
            ps.setInt(2, order.getRestaurantId());
            ps.setInt(3, order.getAddressId());
            ps.setBigDecimal(4, order.getTotalAmount());
            ps.setBigDecimal(5, order.getDeliveryFee());
            ps.setBigDecimal(6, order.getPlatformFee());
            ps.setBigDecimal(7, order.getTipAmount());
            ps.setBigDecimal(8, order.getDiscountAmount());
            ps.setBigDecimal(9, order.getTaxAmount());
            ps.setBigDecimal(10, order.getGrandTotal());
            ps.setString(11, order.getOrderStatus());
            ps.setString(12, order.getPaymentStatus());
            ps.setString(13, order.getSpecialInstructions());
            ps.setString(14, order.getDeliveryOtp());
            ps.setString(15, order.getShareToken());
            if (order.getShareExpiresAt() != null) ps.setTimestamp(16, order.getShareExpiresAt());
            else ps.setNull(16, Types.TIMESTAMP);
            if (order.getDeliveryLat() != null) ps.setDouble(17, order.getDeliveryLat());
            else ps.setNull(17, Types.DECIMAL);
            if (order.getDeliveryLng() != null) ps.setDouble(18, order.getDeliveryLng());
            else ps.setNull(18, Types.DECIMAL);
            ps.setString(19, order.getOrderMode() != null ? order.getOrderMode() : "DELIVERY");
            if (order.getScheduledFor() != null) ps.setTimestamp(20, order.getScheduledFor());
            else ps.setNull(20, Types.TIMESTAMP);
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
    public void insertStatusHistory(Connection conn, int orderId, String status, String remarks, Integer changedByUserId) throws SQLException {
        String sql = "INSERT INTO order_status_history (order_id, status, remarks, changed_by_user_id) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            ps.setString(2, status);
            ps.setString(3, remarks);
            if (changedByUserId != null) {
                ps.setInt(4, changedByUserId);
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            ps.executeUpdate();
        }
    }

    @Override
    public Order getOrderById(int orderId) throws SQLException {
        String sql = BASE_SELECT + "WHERE o.order_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    @Override
    public List<Order> getOrdersByUserId(int userId) throws SQLException {
        String sql = BASE_SELECT + "WHERE o.user_id = ? ORDER BY o.created_at DESC";
        List<Order> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    @Override
    public List<Order> getAllOrders() throws SQLException {
        String sql = BASE_SELECT + "ORDER BY o.created_at DESC";
        List<Order> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    @Override
    public boolean updateOrderStatus(int orderId, String newStatus, String remarks, Integer changedByUserId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String sql = "UPDATE orders SET order_status = ? WHERE order_id = ?";
                int updated;
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, newStatus);
                    ps.setInt(2, orderId);
                    updated = ps.executeUpdate();
                }
                if (updated > 0) {
                    insertStatusHistory(conn, orderId, newStatus, remarks, changedByUserId);
                }
                conn.commit();
                return updated > 0;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    @Override
    public boolean updateOrderAndPaymentStatus(Connection conn, int orderId, String orderStatus, String paymentStatus, String remarks, Integer changedByUserId) throws SQLException {
        String sql = "UPDATE orders SET order_status = ?, payment_status = ? WHERE order_id = ?";
        int updated;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, orderStatus);
            ps.setString(2, paymentStatus);
            ps.setInt(3, orderId);
            updated = ps.executeUpdate();
        }
        if (updated > 0) {
            insertStatusHistory(conn, orderId, orderStatus, remarks, changedByUserId);
        }
        return updated > 0;
    }

    @Override
    public boolean cancelOrder(int orderId, int userId) throws SQLException {
        return cancelOrder(orderId, userId, null);
    }

    @Override
    public boolean cancelOrder(int orderId, int userId, String reason) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String currentStatus = null;
                String paymentStatus = null;
                String lockSql = "SELECT order_status, payment_status FROM orders "
                        + "WHERE order_id = ? AND user_id = ? FOR UPDATE";
                try (PreparedStatement psLock = conn.prepareStatement(lockSql)) {
                    psLock.setInt(1, orderId);
                    psLock.setInt(2, userId);
                    try (ResultSet rs = psLock.executeQuery()) {
                        if (rs.next()) {
                            currentStatus = rs.getString("order_status");
                            paymentStatus = rs.getString("payment_status");
                        }
                    }
                }

                if (currentStatus == null || (!"PLACED".equals(currentStatus)
                        && !"CONFIRMED".equals(currentStatus)
                        && !"PREPARING".equals(currentStatus))) {
                    conn.rollback();
                    return false;
                }

                boolean wasPaid = "PAID".equals(paymentStatus);
                String sql = "UPDATE orders SET order_status = 'CANCELLED', "
                        + "payment_status = IF(payment_status = 'PAID', 'REFUNDED', payment_status) "
                        + "WHERE order_id = ? AND user_id = ? AND order_status IN ('PLACED', 'CONFIRMED', 'PREPARING')";
                int updated;
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, orderId);
                    ps.setInt(2, userId);
                    updated = ps.executeUpdate();
                }

                if (updated > 0) {
                    if (wasPaid) {
                        try (PreparedStatement psPay = conn.prepareStatement(
                                "UPDATE payments SET status = 'REFUNDED' WHERE order_id = ? AND status = 'SUCCESS'")) {
                            psPay.setInt(1, orderId);
                            psPay.executeUpdate();
                        }
                    }

                    // Cancel any active rider assignment & free partner if idle
                    java.util.List<Integer> affectedPartners = new java.util.ArrayList<>();
                    try (PreparedStatement psFind = conn.prepareStatement(
                            "SELECT partner_id FROM delivery_assignments WHERE order_id = ? AND delivery_status NOT IN ('DELIVERED', 'CANCELLED')")) {
                        psFind.setInt(1, orderId);
                        try (ResultSet rs = psFind.executeQuery()) {
                            while (rs.next()) affectedPartners.add(rs.getInt("partner_id"));
                        }
                    }
                    if (!affectedPartners.isEmpty()) {
                        try (PreparedStatement psDa = conn.prepareStatement(
                                "UPDATE delivery_assignments SET delivery_status = 'CANCELLED' "
                                + "WHERE order_id = ? AND delivery_status NOT IN ('DELIVERED', 'CANCELLED')")) {
                            psDa.setInt(1, orderId);
                            psDa.executeUpdate();
                        }
                        for (Integer pid : affectedPartners) {
                            try (PreparedStatement psFree = conn.prepareStatement(
                                    "UPDATE delivery_partners dp SET availability_status = 'AVAILABLE' "
                                    + "WHERE dp.partner_id = ? AND NOT EXISTS ("
                                    + "SELECT 1 FROM delivery_assignments da WHERE da.partner_id = dp.partner_id "
                                    + "AND da.delivery_status NOT IN ('DELIVERED', 'CANCELLED'))")) {
                                psFree.setInt(1, pid);
                                psFree.executeUpdate();
                            }
                        }
                    }

                    String cleanReason = (reason != null && !reason.trim().isEmpty())
                            ? reason.trim()
                            : "Cancelled by customer";
                    if (cleanReason.length() > 180) {
                        cleanReason = cleanReason.substring(0, 180);
                    }
                    String remarks = "Order cancelled by customer (" + cleanReason + ")"
                            + (wasPaid ? " — Instant refund initiated" : "");
                    insertStatusHistory(conn, orderId, "CANCELLED", remarks, userId);
                }

                conn.commit();
                return updated > 0;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    @Override
    public List<OrderStatusHistory> getStatusHistory(int orderId) throws SQLException {
        String sql = "SELECT * FROM order_status_history WHERE order_id = ? ORDER BY changed_at ASC, history_id ASC";
        List<OrderStatusHistory> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    OrderStatusHistory h = new OrderStatusHistory();
                    h.setHistoryId(rs.getInt("history_id"));
                    h.setOrderId(rs.getInt("order_id"));
                    h.setStatus(rs.getString("status"));
                    h.setRemarks(rs.getString("remarks"));
                    int by = rs.getInt("changed_by_user_id");
                    h.setChangedByUserId(rs.wasNull() ? null : by);
                    h.setChangedAt(rs.getTimestamp("changed_at"));
                    list.add(h);
                }
            }
        }
        return list;
    }

    @Override
    public Order getOrderByShareToken(String token) throws SQLException {
        if (token == null || token.trim().isEmpty()) return null;
        String sql = BASE_SELECT + "WHERE o.share_token = ? AND (o.share_expires_at IS NULL OR o.share_expires_at > NOW())";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, token.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    @Override
    public String createOrRefreshShareToken(int orderId) throws SQLException {
        String token = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        java.sql.Timestamp exp = new java.sql.Timestamp(System.currentTimeMillis() + 12L * 3600L * 1000L);
        String sql = "UPDATE orders SET share_token = ?, share_expires_at = ? WHERE order_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, token);
            ps.setTimestamp(2, exp);
            ps.setInt(3, orderId);
            ps.executeUpdate();
        }
        return token;
    }

    @Override
    public boolean triggerSos(int orderId, Integer userId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE orders SET sos_triggered = TRUE WHERE order_id = ?")) {
                    ps.setInt(1, orderId);
                    ps.executeUpdate();
                }
                insertStatusHistory(conn, orderId, "SOS_ALERT", "Emergency SOS triggered — operations team notified immediately", userId);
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
    public boolean verifyDeliveryOtp(int orderId, String otp) throws SQLException {
        String sql = "SELECT delivery_otp FROM orders WHERE order_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String expected = rs.getString("delivery_otp");
                    if (expected == null || expected.trim().isEmpty()) return true;
                    return otp != null && expected.trim().equals(otp.trim());
                }
            }
        }
        return false;
    }

    private Order mapRow(ResultSet rs) throws SQLException {
        Order o = new Order();
        o.setOrderId(rs.getInt("order_id"));
        o.setUserId(rs.getInt("user_id"));
        o.setCustomerName(rs.getString("customer_name"));
        o.setRestaurantId(rs.getInt("restaurant_id"));
        o.setRestaurantName(rs.getString("restaurant_name"));
        o.setAddressId(rs.getInt("address_id"));
        o.setDeliveryAddressText(rs.getString("delivery_address_text"));
        o.setTotalAmount(rs.getBigDecimal("total_amount"));
        o.setDeliveryFee(rs.getBigDecimal("delivery_fee"));
        o.setTaxAmount(rs.getBigDecimal("tax_amount"));
        o.setGrandTotal(rs.getBigDecimal("grand_total"));
        o.setOrderStatus(rs.getString("order_status"));
        o.setPaymentStatus(rs.getString("payment_status"));
        o.setSpecialInstructions(rs.getString("special_instructions"));
        o.setCreatedAt(rs.getTimestamp("created_at"));
        o.setUpdatedAt(rs.getTimestamp("updated_at"));
        try { o.setPlatformFee(rs.getBigDecimal("platform_fee")); } catch (SQLException ignored) {}
        try { o.setTipAmount(rs.getBigDecimal("tip_amount")); } catch (SQLException ignored) {}
        try { o.setDiscountAmount(rs.getBigDecimal("discount_amount")); } catch (SQLException ignored) {}
        try { o.setDeliveryOtp(rs.getString("delivery_otp")); } catch (SQLException ignored) {}
        try { o.setShareToken(rs.getString("share_token")); } catch (SQLException ignored) {}
        try { o.setShareExpiresAt(rs.getTimestamp("share_expires_at")); } catch (SQLException ignored) {}
        try { o.setSosTriggered(rs.getBoolean("sos_triggered")); } catch (SQLException ignored) {}
        try { if (rs.getObject("delivery_lat") != null) o.setDeliveryLat(rs.getDouble("delivery_lat")); } catch (SQLException ignored) {}
        try { if (rs.getObject("delivery_lng") != null) o.setDeliveryLng(rs.getDouble("delivery_lng")); } catch (SQLException ignored) {}
        try { if (rs.getString("order_mode") != null) o.setOrderMode(rs.getString("order_mode")); } catch (SQLException ignored) {}
        try { o.setScheduledFor(rs.getTimestamp("scheduled_for")); } catch (SQLException ignored) {}
        return o;
    }
}
