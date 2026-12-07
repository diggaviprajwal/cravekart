package com.fooddelivery.dao;

import com.fooddelivery.model.Payment;
import java.sql.Connection;
import java.sql.SQLException;

public interface PaymentDAO {
    int createPayment(Connection conn, Payment payment) throws SQLException;
    Payment getPaymentByOrderId(int orderId) throws SQLException;
    boolean updatePaymentStatus(Connection conn, int orderId, String paymentMethod, String transactionRef, String status) throws SQLException;
}
