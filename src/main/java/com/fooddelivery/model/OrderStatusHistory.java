package com.fooddelivery.model;

import java.sql.Timestamp;

public class OrderStatusHistory {
    private int historyId;
    private int orderId;
    private String status;
    private String remarks;
    private Integer changedByUserId;
    private Timestamp changedAt;

    public OrderStatusHistory() {
    }

    public int getHistoryId() { return historyId; }
    public void setHistoryId(int historyId) { this.historyId = historyId; }

    public int getOrderId() { return orderId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public Integer getChangedByUserId() { return changedByUserId; }
    public void setChangedByUserId(Integer changedByUserId) { this.changedByUserId = changedByUserId; }

    public Timestamp getChangedAt() { return changedAt; }
    public void setChangedAt(Timestamp changedAt) { this.changedAt = changedAt; }
}
