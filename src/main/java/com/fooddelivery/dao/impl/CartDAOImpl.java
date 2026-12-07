package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.model.CartItem;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class CartDAOImpl implements CartDAO {

    @Override
    public Integer getCartRestaurantId(int userId) throws SQLException {
        String sql = "SELECT restaurant_id FROM carts WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int restId = rs.getInt("restaurant_id");
                    return rs.wasNull() ? null : restId;
                }
            }
        }
        return null;
    }

    @Override
    public List<CartItem> getCartItemsByUserId(int userId) throws SQLException {
        String sql = "SELECT ci.cart_item_id, ci.cart_id, ci.item_id, ci.quantity, "
                + "m.name AS item_name, m.price AS item_price, m.is_veg, m.image_url, "
                + "r.restaurant_id, r.name AS restaurant_name "
                + "FROM carts c "
                + "JOIN cart_items ci ON c.cart_id = ci.cart_id "
                + "JOIN menu_items m ON ci.item_id = m.item_id "
                + "JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                + "WHERE c.user_id = ? "
                + "ORDER BY ci.cart_item_id ASC";
        List<CartItem> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CartItem ci = new CartItem();
                    ci.setCartItemId(rs.getInt("cart_item_id"));
                    ci.setCartId(rs.getInt("cart_id"));
                    ci.setItemId(rs.getInt("item_id"));
                    ci.setQuantity(rs.getInt("quantity"));
                    ci.setItemName(rs.getString("item_name"));
                    ci.setItemPrice(rs.getBigDecimal("item_price"));
                    ci.setVeg(rs.getBoolean("is_veg"));
                    ci.setImageUrl(rs.getString("image_url"));
                    ci.setRestaurantId(rs.getInt("restaurant_id"));
                    ci.setRestaurantName(rs.getString("restaurant_name"));
                    list.add(ci);
                }
            }
        }
        return list;
    }

    @Override
    public int getCartItemCount(int userId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(ci.quantity), 0) AS total_qty "
                + "FROM carts c JOIN cart_items ci ON c.cart_id = ci.cart_id WHERE c.user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("total_qty");
                }
            }
        }
        return 0;
    }

    @Override
    public void addOrIncrementItem(int userId, int itemId, int quantity, boolean replaceIfDifferentRestaurant) throws SQLException {
        if (quantity <= 0) {
            quantity = 1;
        }
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int itemRestaurantId = lookupItemRestaurantId(conn, itemId);
                if (itemRestaurantId <= 0) {
                    throw new SQLException("Menu item not found or unavailable.");
                }

                int cartId = ensureCartRow(conn, userId);
                Integer currentCartRestaurantId = getCartRestaurantId(conn, cartId);

                if (currentCartRestaurantId != null && currentCartRestaurantId != itemRestaurantId) {
                    if (!replaceIfDifferentRestaurant) {
                        throw new IllegalStateException("DIFFERENT_RESTAURANT");
                    }
                    try (PreparedStatement psDel = conn.prepareStatement("DELETE FROM cart_items WHERE cart_id = ?")) {
                        psDel.setInt(1, cartId);
                        psDel.executeUpdate();
                    }
                }

                try (PreparedStatement psRest = conn.prepareStatement("UPDATE carts SET restaurant_id = ? WHERE cart_id = ?")) {
                    psRest.setInt(1, itemRestaurantId);
                    psRest.setInt(2, cartId);
                    psRest.executeUpdate();
                }

                String upsertSql = "INSERT INTO cart_items (cart_id, item_id, quantity) VALUES (?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE quantity = quantity + VALUES(quantity)";
                try (PreparedStatement psUpsert = conn.prepareStatement(upsertSql)) {
                    psUpsert.setInt(1, cartId);
                    psUpsert.setInt(2, itemId);
                    psUpsert.setInt(3, quantity);
                    psUpsert.executeUpdate();
                }

                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    @Override
    public void updateItemQuantity(int userId, int itemId, int quantity) throws SQLException {
        if (quantity <= 0) {
            removeItem(userId, itemId);
            return;
        }
        String sql = "UPDATE cart_items ci JOIN carts c ON ci.cart_id = c.cart_id "
                + "SET ci.quantity = ? WHERE c.user_id = ? AND ci.item_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantity);
            ps.setInt(2, userId);
            ps.setInt(3, itemId);
            ps.executeUpdate();
        }
    }

    @Override
    public void removeItem(int userId, int itemId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String delSql = "DELETE ci FROM cart_items ci JOIN carts c ON ci.cart_id = c.cart_id "
                        + "WHERE c.user_id = ? AND ci.item_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(delSql)) {
                    ps.setInt(1, userId);
                    ps.setInt(2, itemId);
                    ps.executeUpdate();
                }

                // Clear restaurant_id on cart if cart is now empty
                String countSql = "SELECT COUNT(*) FROM cart_items ci JOIN carts c ON ci.cart_id = c.cart_id WHERE c.user_id = ?";
                try (PreparedStatement psCount = conn.prepareStatement(countSql)) {
                    psCount.setInt(1, userId);
                    try (ResultSet rs = psCount.executeQuery()) {
                        if (rs.next() && rs.getInt(1) == 0) {
                            try (PreparedStatement psReset = conn.prepareStatement("UPDATE carts SET restaurant_id = NULL WHERE user_id = ?")) {
                                psReset.setInt(1, userId);
                                psReset.executeUpdate();
                            }
                        }
                    }
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    @Override
    public void clearCart(int userId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            clearCart(conn, userId);
        }
    }

    @Override
    public void clearCart(Connection conn, int userId) throws SQLException {
        String delSql = "DELETE ci FROM cart_items ci JOIN carts c ON ci.cart_id = c.cart_id WHERE c.user_id = ?";
        try (PreparedStatement psDel = conn.prepareStatement(delSql)) {
            psDel.setInt(1, userId);
            psDel.executeUpdate();
        }
        String resetSql = "UPDATE carts SET restaurant_id = NULL WHERE user_id = ?";
        try (PreparedStatement psReset = conn.prepareStatement(resetSql)) {
            psReset.setInt(1, userId);
            psReset.executeUpdate();
        }
    }

    private int lookupItemRestaurantId(Connection conn, int itemId) throws SQLException {
        String sql = "SELECT restaurant_id FROM menu_items WHERE item_id = ? AND is_available = TRUE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("restaurant_id");
                }
            }
        }
        return -1;
    }

    private int ensureCartRow(Connection conn, int userId) throws SQLException {
        String selectSql = "SELECT cart_id FROM carts WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("cart_id");
                }
            }
        }
        String insertSql = "INSERT INTO carts (user_id, restaurant_id) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId);
            ps.setNull(2, Types.INTEGER);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        throw new SQLException("Unable to create cart for user " + userId);
    }

    private Integer getCartRestaurantId(Connection conn, int cartId) throws SQLException {
        String sql = "SELECT restaurant_id FROM carts WHERE cart_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cartId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int restId = rs.getInt("restaurant_id");
                    return rs.wasNull() ? null : restId;
                }
            }
        }
        return null;
    }
}
