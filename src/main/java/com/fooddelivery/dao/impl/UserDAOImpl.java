package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.model.User;
import com.fooddelivery.service.OtpService;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class UserDAOImpl implements UserDAO {

    @Override
    public int createUser(User user) throws SQLException {
        String sql = "INSERT INTO users (full_name, email, phone, password_hash, role, is_active, email_verified, phone_verified, auth_provider, google_sub) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getFullName());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getPhone());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getRole() != null ? user.getRole() : "CUSTOMER");
            ps.setBoolean(6, user.isActive());
            ps.setBoolean(7, user.isEmailVerified());
            ps.setBoolean(8, user.isPhoneVerified());
            ps.setString(9, user.getAuthProvider() != null ? user.getAuthProvider() : "LOCAL");
            ps.setString(10, user.getGoogleSub());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    try (PreparedStatement psRef = conn.prepareStatement("UPDATE users SET referral_code = ? WHERE user_id = ?")) {
                        psRef.setString(1, String.format("CK%04d", id));
                        psRef.setInt(2, id);
                        psRef.executeUpdate();
                    } catch (SQLException ignored) {}
                    return id;
                }
            }
        }
        return -1;
    }

    @Override
    public User findById(int userId) throws SQLException {
        String sql = "SELECT * FROM users WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        }
        return null;
    }

    @Override
    public User findByEmail(String email) throws SQLException {
        if (email == null) return null;
        String sql = "SELECT * FROM users WHERE LOWER(email) = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        }
        return null;
    }

    @Override
    public User findByPhone(String phone) throws SQLException {
        if (phone == null) return null;
        String norm = OtpService.normalizePhone(phone);
        String digits = phone.replaceAll("[^0-9]", "");
        String last10 = digits.length() >= 10 ? digits.substring(digits.length() - 10) : digits;
        String sql = "SELECT * FROM users WHERE phone = ? OR REPLACE(REPLACE(REPLACE(phone,' ',''),'-',''),'+91','') = ? LIMIT 1";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, norm != null ? norm : phone.trim());
            ps.setString(2, last10);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        }
        return null;
    }

    @Override
    public User findByGoogleSub(String googleSub) throws SQLException {
        if (googleSub == null || googleSub.isBlank()) return null;
        String sql = "SELECT * FROM users WHERE google_sub = ? LIMIT 1";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, googleSub.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        }
        return null;
    }

    @Override
    public List<User> getAllUsers() throws SQLException {
        String sql = "SELECT * FROM users ORDER BY created_at DESC";
        List<User> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    @Override
    public boolean updateProfile(User user) throws SQLException {
        String sql = "UPDATE users SET full_name = ?, email = ?, phone = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user.getFullName());
            ps.setString(2, user.getEmail() != null ? user.getEmail().trim().toLowerCase() : null);
            ps.setString(3, user.getPhone());
            ps.setInt(4, user.getUserId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updatePasswordHash(int userId, String newHash) throws SQLException {
        String sql = "UPDATE users SET password_hash = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean markPhoneVerified(int userId) throws SQLException {
        String sql = "UPDATE users SET phone_verified = TRUE WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean markEmailVerified(int userId) throws SQLException {
        String sql = "UPDATE users SET email_verified = TRUE WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean linkGoogleAccount(int userId, String googleSub) throws SQLException {
        String sql = "UPDATE users SET google_sub = ?, email_verified = TRUE, auth_provider = CASE WHEN auth_provider='LOCAL' THEN 'LOCAL_GOOGLE' ELSE auth_provider END WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, googleSub);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updateUserStatus(int userId, boolean active) throws SQLException {
        String sql = "UPDATE users SET is_active = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setUserId(rs.getInt("user_id"));
        u.setFullName(rs.getString("full_name"));
        u.setEmail(rs.getString("email"));
        u.setPhone(rs.getString("phone"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(rs.getString("role"));
        u.setActive(rs.getBoolean("is_active"));
        u.setCreatedAt(rs.getTimestamp("created_at"));
        u.setUpdatedAt(rs.getTimestamp("updated_at"));
        try { u.setEmailVerified(rs.getBoolean("email_verified")); } catch (SQLException ignored) {}
        try { u.setPhoneVerified(rs.getBoolean("phone_verified")); } catch (SQLException ignored) {}
        try { u.setAuthProvider(rs.getString("auth_provider")); } catch (SQLException ignored) {}
        try { u.setGoogleSub(rs.getString("google_sub")); } catch (SQLException ignored) {}
        try { u.setReferralCode(rs.getString("referral_code")); } catch (SQLException ignored) {}
        try { u.setXpPoints(rs.getInt("xp_points")); } catch (SQLException ignored) {}
        try { u.setWalletBalance(rs.getBigDecimal("wallet_balance")); } catch (SQLException ignored) {}
        return u;
    }
}
