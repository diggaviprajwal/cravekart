package com.fooddelivery.dao;

import com.fooddelivery.model.OrderItem;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface OrderItemDAO {
    void insertOrderItemsBatch(Connection conn, List<OrderItem> items) throws SQLException;
    List<OrderItem> getItemsByOrderId(int orderId) throws SQLException;
}
