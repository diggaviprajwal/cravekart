package com.fooddelivery.model;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class DeliveryAssignment {
    private int assignmentId;
    private int orderId;
    private int partnerId;
    private String partnerName;
    private String partnerPhone;
    private BigDecimal partnerRating;
    private String vehicleType;
    private String vehicleNumber;
    private String restaurantName;
    private String restaurantAddress;
    private Double restLat;
    private Double restLng;
    private String customerName;
    private String deliveryAddress;
    private Double custLat;
    private Double custLng;
    private BigDecimal grandTotal;
    private String deliveryOtp;
    private Timestamp assignedAt;
    private Timestamp pickedUpAt;
    private Timestamp deliveredAt;
    private String deliveryStatus;

    public DeliveryAssignment() {
    }

    public int getAssignmentId() { return assignmentId; }
    public void setAssignmentId(int assignmentId) { this.assignmentId = assignmentId; }

    public int getOrderId() { return orderId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }

    public int getPartnerId() { return partnerId; }
    public void setPartnerId(int partnerId) { this.partnerId = partnerId; }

    public String getPartnerName() { return partnerName; }
    public void setPartnerName(String partnerName) { this.partnerName = partnerName; }

    public String getPartnerPhone() { return partnerPhone; }
    public void setPartnerPhone(String partnerPhone) { this.partnerPhone = partnerPhone; }

    public BigDecimal getPartnerRating() { return partnerRating; }
    public void setPartnerRating(BigDecimal partnerRating) { this.partnerRating = partnerRating; }

    public String getVehicleType() { return vehicleType; }
    public void setVehicleType(String vehicleType) { this.vehicleType = vehicleType; }

    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }

    public String getRestaurantName() { return restaurantName; }
    public void setRestaurantName(String restaurantName) { this.restaurantName = restaurantName; }

    public String getRestaurantAddress() { return restaurantAddress; }
    public void setRestaurantAddress(String restaurantAddress) { this.restaurantAddress = restaurantAddress; }

    public Double getRestLat() { return restLat; }
    public void setRestLat(Double restLat) { this.restLat = restLat; }

    public Double getRestLng() { return restLng; }
    public void setRestLng(Double restLng) { this.restLng = restLng; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress; }

    public Double getCustLat() { return custLat; }
    public void setCustLat(Double custLat) { this.custLat = custLat; }

    public Double getCustLng() { return custLng; }
    public void setCustLng(Double custLng) { this.custLng = custLng; }

    public BigDecimal getGrandTotal() { return grandTotal; }
    public void setGrandTotal(BigDecimal grandTotal) { this.grandTotal = grandTotal; }

    public String getDeliveryOtp() { return deliveryOtp; }
    public void setDeliveryOtp(String deliveryOtp) { this.deliveryOtp = deliveryOtp; }

    public Timestamp getAssignedAt() { return assignedAt; }
    public void setAssignedAt(Timestamp assignedAt) { this.assignedAt = assignedAt; }

    public Timestamp getPickedUpAt() { return pickedUpAt; }
    public void setPickedUpAt(Timestamp pickedUpAt) { this.pickedUpAt = pickedUpAt; }

    public Timestamp getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Timestamp deliveredAt) { this.deliveredAt = deliveredAt; }

    public String getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(String deliveryStatus) { this.deliveryStatus = deliveryStatus; }
}
