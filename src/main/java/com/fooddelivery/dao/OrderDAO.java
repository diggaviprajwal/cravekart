package com.fooddelivery.dao;

import com.fooddelivery.model.Order;
import com.fooddelivery.model.OrderStatusHistory;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface OrderDAO {
    int createOrder(Connection conn, Order order) throws SQLException;
    void insertStatusHistory(Connection conn, int orderId, String status, String remarks, Integer changedByUserId) throws SQLException;
    Order getOrderById(int orderId) throws SQLException;
    Order getOrderByShareToken(String token) throws SQLException;
    List<Order> getOrdersByUserId(int userId) throws SQLException;
    List<Order> getAllOrders() throws SQLException;
    boolean updateOrderStatus(int orderId, String newStatus, String remarks, Integer changedByUserId) throws SQLException;
    boolean updateOrderAndPaymentStatus(Connection conn, int orderId, String orderStatus, String paymentStatus, String remarks, Integer changedByUserId) throws SQLException;
    boolean cancelOrder(int orderId, int userId) throws SQLException;
    boolean cancelOrder(int orderId, int userId, String reason) throws SQLException;
    String createOrRefreshShareToken(int orderId) throws SQLException;
    boolean triggerSos(int orderId, Integer userId) throws SQLException;
    boolean verifyDeliveryOtp(int orderId, String otp) throws SQLException;
    List<OrderStatusHistory> getStatusHistory(int orderId) throws SQLException;
}
