package com.fooddelivery.dao;

import com.fooddelivery.model.DeliveryAssignment;
import com.fooddelivery.model.DeliveryPartner;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public interface DeliveryDAO {
    int registerPartner(DeliveryPartner partner) throws SQLException;
    DeliveryPartner getPartnerByUserId(int userId) throws SQLException;
    List<DeliveryPartner> getAvailablePartners() throws SQLException;
    List<DeliveryPartner> getAllPartners() throws SQLException;
    boolean updateAvailability(int partnerId, String status) throws SQLException;
    boolean updatePartnerProfile(DeliveryPartner partner) throws SQLException;
    boolean updatePartnerLocation(int partnerId, double lat, double lng) throws SQLException;
    boolean assignOrderToPartner(int orderId, int partnerId, int adminUserId) throws SQLException;
    List<DeliveryAssignment> getAssignmentsByPartnerId(int partnerId) throws SQLException;
    DeliveryAssignment getAssignmentByOrderId(int orderId) throws SQLException;
    Map<Integer, DeliveryAssignment> getAllAssignmentsByOrderIdMap() throws SQLException;
    boolean updateDeliveryStatus(int assignmentId, String newDeliveryStatus, int partnerUserId) throws SQLException;
}
