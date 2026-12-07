package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.PaymentDAO;
import com.fooddelivery.model.Payment;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;

public class PaymentDAOImpl implements PaymentDAO {

    @Override
    public int createPayment(Connection conn, Payment payment) throws SQLException {
        String sql = "INSERT INTO payments (order_id, user_id, payment_method, transaction_ref, amount, status, paid_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, payment.getOrderId());
            ps.setInt(2, payment.getUserId());
            ps.setString(3, payment.getPaymentMethod());
            ps.setString(4, payment.getTransactionRef());
            ps.setBigDecimal(5, payment.getAmount());
            ps.setString(6, payment.getStatus());
            ps.setTimestamp(7, payment.getPaidAt());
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
    public Payment getPaymentByOrderId(int orderId) throws SQLException {
        String sql = "SELECT * FROM payments WHERE order_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Payment p = new Payment();
                    p.setPaymentId(rs.getInt("payment_id"));
                    p.setOrderId(rs.getInt("order_id"));
                    p.setUserId(rs.getInt("user_id"));
                    p.setPaymentMethod(rs.getString("payment_method"));
                    p.setTransactionRef(rs.getString("transaction_ref"));
                    p.setAmount(rs.getBigDecimal("amount"));
                    p.setStatus(rs.getString("status"));
                    p.setPaidAt(rs.getTimestamp("paid_at"));
                    p.setCreatedAt(rs.getTimestamp("created_at"));
                    return p;
                }
            }
        }
        return null;
    }

    @Override
    public boolean updatePaymentStatus(Connection conn, int orderId, String paymentMethod, String transactionRef, String status) throws SQLException {
        String sql = "UPDATE payments SET payment_method = ?, transaction_ref = ?, status = ?, paid_at = ? WHERE order_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, paymentMethod);
            ps.setString(2, transactionRef);
            ps.setString(3, status);
            ps.setTimestamp(4, "SUCCESS".equals(status) ? new Timestamp(System.currentTimeMillis()) : null);
            ps.setInt(5, orderId);
            return ps.executeUpdate() > 0;
        }
    }
}
