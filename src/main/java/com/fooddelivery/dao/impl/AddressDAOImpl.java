package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.model.Address;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Dual-writes geocoded delivery addresses into legacy `addresses` and canonical `user_addresses`
 * so existing orders FKs remain valid while exposing lat/lng/pincode/line1 to Phase 1+ modules.
 */
public class AddressDAOImpl implements AddressDAO {

    @Override
    public int addAddress(Address address) throws SQLException {
        String clearLegacy = "UPDATE addresses SET is_default = FALSE WHERE user_id = ?";
        String clearCanon = "UPDATE user_addresses SET is_default = FALSE WHERE user_id = ?";
        String insertLegacy = "INSERT INTO addresses (user_id, label, street_address, landmark, city, state, postal_code, lat, lng, is_default) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String insertCanon = "INSERT INTO user_addresses (address_id, user_id, label, line1, landmark, city, state, pincode, lat, lng, is_default) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (address.isDefaultAddress()) {
                    try (PreparedStatement psClear = conn.prepareStatement(clearLegacy);
                         PreparedStatement psClearCanon = conn.prepareStatement(clearCanon)) {
                        psClear.setInt(1, address.getUserId());
                        psClear.executeUpdate();
                        psClearCanon.setInt(1, address.getUserId());
                        psClearCanon.executeUpdate();
                    }
                }

                int generatedId = -1;
                try (PreparedStatement ps = conn.prepareStatement(insertLegacy, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, address.getUserId());
                    ps.setString(2, address.getLabel() != null ? address.getLabel() : "Home");
                    ps.setString(3, address.getStreetAddress());
                    ps.setString(4, address.getLandmark());
                    ps.setString(5, address.getCity());
                    ps.setString(6, address.getState());
                    ps.setString(7, address.getPostalCode());
                    setNullableDouble(ps, 8, address.getLat());
                    setNullableDouble(ps, 9, address.getLng());
                    ps.setBoolean(10, address.isDefaultAddress());
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (rs.next()) {
                            generatedId = rs.getInt(1);
                        }
                    }
                }

                if (generatedId > 0) {
                    try (PreparedStatement psCanon = conn.prepareStatement(insertCanon)) {
                        psCanon.setInt(1, generatedId);
                        psCanon.setInt(2, address.getUserId());
                        psCanon.setString(3, normalizeLabelEnum(address.getLabel()));
                        psCanon.setString(4, address.getStreetAddress());
                        psCanon.setString(5, address.getLandmark());
                        psCanon.setString(6, address.getCity());
                        psCanon.setString(7, address.getState());
                        psCanon.setString(8, address.getPostalCode());
                        setNullableDouble(psCanon, 9, address.getLat());
                        setNullableDouble(psCanon, 10, address.getLng());
                        psCanon.setBoolean(11, address.isDefaultAddress());
                        psCanon.executeUpdate();
                    }
                }

                conn.commit();
                return generatedId;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    @Override
    public List<Address> getAddressesByUserId(int userId) throws SQLException {
        String sql = "SELECT * FROM addresses WHERE user_id = ? AND COALESCE(is_archived, FALSE) = FALSE ORDER BY is_default DESC, created_at DESC";
        List<Address> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapRow(rs));
                    }
                }
            } catch (SQLException ex) {
                try (PreparedStatement psFallback = conn.prepareStatement(
                        "SELECT * FROM addresses WHERE user_id = ? ORDER BY is_default DESC, created_at DESC")) {
                    psFallback.setInt(1, userId);
                    try (ResultSet rs = psFallback.executeQuery()) {
                        while (rs.next()) {
                            list.add(mapRow(rs));
                        }
                    }
                }
            }
        }
        return list;
    }

    @Override
    public Address getAddressById(int addressId) throws SQLException {
        String sql = "SELECT * FROM addresses WHERE address_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, addressId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    @Override
    public boolean setDefaultAddress(int userId, int addressId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps1 = conn.prepareStatement("UPDATE addresses SET is_default = FALSE WHERE user_id = ?");
                     PreparedStatement ps1c = conn.prepareStatement("UPDATE user_addresses SET is_default = FALSE WHERE user_id = ?")) {
                    ps1.setInt(1, userId);
                    ps1.executeUpdate();
                    ps1c.setInt(1, userId);
                    ps1c.executeUpdate();
                }
                int updated;
                try (PreparedStatement ps2 = conn.prepareStatement("UPDATE addresses SET is_default = TRUE WHERE address_id = ? AND user_id = ?");
                     PreparedStatement ps2c = conn.prepareStatement("UPDATE user_addresses SET is_default = TRUE WHERE address_id = ? AND user_id = ?")) {
                    ps2.setInt(1, addressId);
                    ps2.setInt(2, userId);
                    updated = ps2.executeUpdate();
                    ps2c.setInt(1, addressId);
                    ps2c.setInt(2, userId);
                    ps2c.executeUpdate();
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
    public boolean deleteAddress(int addressId, int userId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                boolean hasOrders = false;
                try (PreparedStatement psCheck = conn.prepareStatement("SELECT COUNT(*) FROM orders WHERE address_id = ?")) {
                    psCheck.setInt(1, addressId);
                    try (ResultSet rs = psCheck.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            hasOrders = true;
                        }
                    }
                }

                if (hasOrders) {
                    boolean archived = archiveAddress(conn, addressId, userId);
                    conn.commit();
                    return archived;
                }

                try (PreparedStatement ps2 = conn.prepareStatement("DELETE FROM user_addresses WHERE address_id = ? AND user_id = ?")) {
                    ps2.setInt(1, addressId);
                    ps2.setInt(2, userId);
                    ps2.executeUpdate();
                } catch (SQLException ignored) {}

                try (PreparedStatement ps1 = conn.prepareStatement("DELETE FROM addresses WHERE address_id = ? AND user_id = ?")) {
                    ps1.setInt(1, addressId);
                    ps1.setInt(2, userId);
                    int deleted = ps1.executeUpdate();
                    conn.commit();
                    return deleted > 0;
                } catch (SQLException fkEx) {
                    boolean archived = archiveAddress(conn, addressId, userId);
                    conn.commit();
                    return archived;
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private boolean archiveAddress(Connection conn, int addressId, int userId) throws SQLException {
        ensureArchiveColumn(conn, "addresses");
        ensureArchiveColumn(conn, "user_addresses");
        try (PreparedStatement psUa = conn.prepareStatement(
                "UPDATE user_addresses SET is_archived = TRUE, is_default = FALSE WHERE address_id = ? AND user_id = ?")) {
            psUa.setInt(1, addressId);
            psUa.setInt(2, userId);
            psUa.executeUpdate();
        } catch (SQLException ignored) {}

        try (PreparedStatement psA = conn.prepareStatement(
                "UPDATE addresses SET is_archived = TRUE, is_default = FALSE WHERE address_id = ? AND user_id = ?")) {
            psA.setInt(1, addressId);
            psA.setInt(2, userId);
            return psA.executeUpdate() > 0;
        }
    }

    private void ensureArchiveColumn(Connection conn, String table) {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("ALTER TABLE " + table + " ADD COLUMN is_archived BOOLEAN NOT NULL DEFAULT FALSE");
        } catch (SQLException ignored) {}
    }

    private static void setNullableDouble(PreparedStatement ps, int idx, Double val) throws SQLException {
        if (val != null) {
            ps.setDouble(idx, val);
        } else {
            ps.setNull(idx, Types.DECIMAL);
        }
    }

    private static String normalizeLabelEnum(String label) {
        if ("Work".equalsIgnoreCase(label)) return "Work";
        if ("Other".equalsIgnoreCase(label)) return "Other";
        return "Home";
    }

    private Address mapRow(ResultSet rs) throws SQLException {
        Address a = new Address();
        a.setAddressId(rs.getInt("address_id"));
        a.setUserId(rs.getInt("user_id"));
        a.setLabel(rs.getString("label"));
        a.setStreetAddress(rs.getString("street_address"));
        a.setLandmark(rs.getString("landmark"));
        a.setCity(rs.getString("city"));
        a.setState(rs.getString("state"));
        a.setPostalCode(rs.getString("postal_code"));
        if (rs.getObject("lat") != null) a.setLat(rs.getDouble("lat"));
        if (rs.getObject("lng") != null) a.setLng(rs.getDouble("lng"));
        a.setDefaultAddress(rs.getBoolean("is_default"));
        a.setCreatedAt(rs.getTimestamp("created_at"));
        return a;
    }
}
