package com.fooddelivery.dao;

import com.fooddelivery.model.CartItem;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface CartDAO {
    Integer getCartRestaurantId(int userId) throws SQLException;
    List<CartItem> getCartItemsByUserId(int userId) throws SQLException;
    int getCartItemCount(int userId) throws SQLException;
    void addOrIncrementItem(int userId, int itemId, int quantity, boolean replaceIfDifferentRestaurant) throws SQLException;
    void updateItemQuantity(int userId, int itemId, int quantity) throws SQLException;
    void removeItem(int userId, int itemId) throws SQLException;
    void clearCart(int userId) throws SQLException;
    void clearCart(Connection conn, int userId) throws SQLException;
}
