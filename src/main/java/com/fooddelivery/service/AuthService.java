package com.fooddelivery.service;

import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.model.User;
import com.fooddelivery.util.DBConnection;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared authentication session lifecycle, login history audit, guest cart merge,
 * lockout protection, and password reset token manager.
 */
public final class AuthService {

    private static final SecureRandom RNG = new SecureRandom();
    private static final ConcurrentHashMap<Integer, Long> FORCE_LOGOUT_BEFORE = new ConcurrentHashMap<>();

    private AuthService() {
    }

    public static HttpSession establishSession(HttpServletRequest req, User user, String authMethod) {
        HttpSession oldSession = req.getSession(false);
        Map<Integer, Integer> guestCart = null;
        if (oldSession != null) {
            Object gc = oldSession.getAttribute("guestCart");
            if (gc instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<Integer, Integer> typed = (Map<Integer, Integer>) gc;
                guestCart = new java.util.HashMap<>(typed);
            }
        }

        HttpSession session = req.getSession(true);
        try {
            req.changeSessionId();
        } catch (IllegalStateException ignored) {
        }

        CartDAO cartDAO = new CartDAOImpl();
        if (guestCart != null && !guestCart.isEmpty()) {
            for (Map.Entry<Integer, Integer> entry : guestCart.entrySet()) {
                try {
                    cartDAO.addOrIncrementItem(user.getUserId(), entry.getKey(), entry.getValue(), false);
                } catch (Exception ignored) {
                }
            }
            session.removeAttribute("guestCart");
        }

        int cartCount = 0;
        try {
            cartCount = cartDAO.getCartItemCount(user.getUserId());
        } catch (Exception ignored) {
        }

        session.setAttribute("loggedUser", user);
        session.setAttribute("cartCount", cartCount);
        session.setAttribute("loginEpochMs", System.currentTimeMillis());
        recordLoginHistory(user.getUserId(), user.getEmail() != null ? user.getEmail() : user.getPhone(),
                authMethod, req.getRemoteAddr(), req.getHeader("User-Agent"), true);
        return session;
    }

    public static boolean isSessionInvalidated(User user, HttpSession session) {
        if (user == null || session == null) return false;
        Long cutoff = FORCE_LOGOUT_BEFORE.get(user.getUserId());
        if (cutoff == null) return false;
        Object epochObj = session.getAttribute("loginEpochMs");
        long loginEpoch = (epochObj instanceof Long) ? (Long) epochObj : 0L;
        return loginEpoch < cutoff;
    }

    public static void invalidateAllSessionsForUser(int userId) {
        FORCE_LOGOUT_BEFORE.put(userId, System.currentTimeMillis());
    }

    public static void recordLoginHistory(Integer userId, String identifier, String authMethod,
                                          String ip, String ua, boolean success) {
        String sql = "INSERT INTO user_login_history (user_id, identifier, auth_method, ip_address, user_agent, success) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) ps.setInt(1, userId);
            else ps.setNull(1, java.sql.Types.INTEGER);
            ps.setString(2, maskIdentifier(identifier));
            ps.setString(3, authMethod);
            ps.setString(4, ip);
            ps.setString(5, ua != null && ua.length() > 240 ? ua.substring(0, 240) : ua);
            ps.setBoolean(6, success);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    private static String maskIdentifier(String id) {
        if (id == null) return "";
        if (id.contains("@")) {
            int at = id.indexOf('@');
            return (at > 2 ? id.substring(0, 2) + "***" : "***") + id.substring(at);
        }
        if (id.length() > 4) {
            return "******" + id.substring(id.length() - 4);
        }
        return "***";
    }

    public static boolean isPasswordLockedOut(String identifier) {
        String masked = maskIdentifier(identifier);
        String sql = "SELECT COUNT(*) AS fails FROM user_login_history "
                + "WHERE identifier = ? AND auth_method = 'PASSWORD' AND success = FALSE "
                + "AND created_at >= DATE_SUB(NOW(), INTERVAL 15 MINUTE)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, masked);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("fails") >= 5;
                }
            }
        } catch (SQLException ignored) {
        }
        return false;
    }

    public static String createResetToken(int userId) throws SQLException {
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        String hash = sha256Hex(rawToken);
        try (Connection conn = DBConnection.getConnection()) {
            try (PreparedStatement inv = conn.prepareStatement("UPDATE password_reset_tokens SET used = TRUE WHERE user_id = ? AND used = FALSE")) {
                inv.setInt(1, userId);
                inv.executeUpdate();
            }
            try (PreparedStatement ins = conn.prepareStatement("INSERT INTO password_reset_tokens (user_id, token_hash, expires_at) VALUES (?, ?, DATE_ADD(NOW(), INTERVAL 30 MINUTE))")) {
                ins.setInt(1, userId);
                ins.setString(2, hash);
                ins.executeUpdate();
            }
        }
        return rawToken;
    }

    public static Integer verifyAndConsumeResetToken(String rawToken, boolean consume) throws SQLException {
        if (rawToken == null || rawToken.isBlank()) return null;
        String hash = sha256Hex(rawToken.trim());
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT token_id, user_id, (expires_at IS NOT NULL AND expires_at >= NOW()) AS valid_exp, used FROM password_reset_tokens WHERE token_hash = ? LIMIT 1")) {
            ps.setString(1, hash);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                boolean used = rs.getBoolean("used");
                boolean validExp = rs.getBoolean("valid_exp");
                if (used || !validExp) {
                    return null;
                }
                int tokenId = rs.getInt("token_id");
                int userId = rs.getInt("user_id");
                if (consume) {
                    try (PreparedStatement upd = conn.prepareStatement("UPDATE password_reset_tokens SET used = TRUE WHERE token_id = ?")) {
                        upd.setInt(1, tokenId);
                        upd.executeUpdate();
                    }
                }
                return userId;
            }
        }
    }

    public static String resolveRoleRedirect(HttpServletRequest req, User user, String next) {
        String ctx = req.getContextPath();
        boolean nextAllowed = next != null && next.startsWith("/") && !next.startsWith("//");
        if (nextAllowed && "/admin".equals(next) && !"ADMIN".equals(user.getRole())) nextAllowed = false;
        if (nextAllowed && "/delivery".equals(next) && !"DELIVERY_PARTNER".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) nextAllowed = false;
        if (nextAllowed && "/restaurant-dashboard".equals(next) && !"RESTAURANT_OWNER".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) nextAllowed = false;

        if (nextAllowed) return ctx + next;
        if ("ADMIN".equals(user.getRole())) return ctx + "/admin";
        if ("RESTAURANT_OWNER".equals(user.getRole())) return ctx + "/restaurant-dashboard";
        if ("DELIVERY_PARTNER".equals(user.getRole())) return ctx + "/delivery";
        return ctx + "/restaurants";
    }

    private static String sha256Hex(String val) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(val.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
