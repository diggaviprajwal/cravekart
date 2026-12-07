package com.fooddelivery.dao.impl;

import com.fooddelivery.model.Coupon;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class CouponDAOImpl {

    public List<Coupon> getAllCoupons() throws SQLException {
        String sql = "SELECT * FROM coupons ORDER BY is_active DESC, coupon_id DESC";
        List<Coupon> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    public List<Coupon> getActiveCoupons() throws SQLException {
        String sql = "SELECT * FROM coupons WHERE is_active = TRUE AND (expires_at IS NULL OR expires_at > NOW()) ORDER BY coupon_id ASC";
        List<Coupon> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    public Coupon findActiveByCode(String code) throws SQLException {
        if (code == null || code.trim().isEmpty()) return null;
        String sql = "SELECT * FROM coupons WHERE UPPER(code) = UPPER(?) AND is_active = TRUE AND (expires_at IS NULL OR expires_at > NOW())";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        }
        return null;
    }

    public int createCoupon(Coupon c) throws SQLException {
        String sql = "INSERT INTO coupons (code, discount_type, discount_value, min_order_amount, max_discount, description, is_active, expires_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE discount_type=VALUES(discount_type), discount_value=VALUES(discount_value), min_order_amount=VALUES(min_order_amount), max_discount=VALUES(max_discount), description=VALUES(description), is_active=TRUE";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getCode().trim().toUpperCase());
            ps.setString(2, c.getDiscountType());
            ps.setBigDecimal(3, c.getDiscountValue());
            ps.setBigDecimal(4, c.getMinOrderAmount());
            ps.setBigDecimal(5, c.getMaxDiscount());
            ps.setString(6, c.getDescription());
            ps.setBoolean(7, c.isActive());
            if (c.getExpiresAt() != null) ps.setTimestamp(8, c.getExpiresAt());
            else ps.setNull(8, Types.TIMESTAMP);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        return 1;
    }

    public boolean toggleCoupon(int couponId, boolean active) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE coupons SET is_active = ? WHERE coupon_id = ?")) {
            ps.setBoolean(1, active);
            ps.setInt(2, couponId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deleteCoupon(int couponId) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM coupons WHERE coupon_id = ?")) {
            ps.setInt(1, couponId);
            return ps.executeUpdate() > 0;
        }
    }

    private Coupon mapRow(ResultSet rs) throws SQLException {
        Coupon c = new Coupon();
        c.setCouponId(rs.getInt("coupon_id"));
        c.setCode(rs.getString("code"));
        c.setDiscountType(rs.getString("discount_type"));
        c.setDiscountValue(rs.getBigDecimal("discount_value"));
        c.setMinOrderAmount(rs.getBigDecimal("min_order_amount"));
        c.setMaxDiscount(rs.getBigDecimal("max_discount"));
        c.setDescription(rs.getString("description"));
        c.setActive(rs.getBoolean("is_active"));
        c.setExpiresAt(rs.getTimestamp("expires_at"));
        return c;
    }
}
