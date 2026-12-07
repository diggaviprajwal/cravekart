package com.fooddelivery.model;

import java.sql.Timestamp;

/**
 * Delivery address model synced across legacy addresses and canonical user_addresses.
 */
public class Address {
    private int addressId;
    private int userId;
    private String label;
    private String streetAddress;
    private String landmark;
    private String city;
    private String state;
    private String postalCode;
    private Double lat;
    private Double lng;
    private boolean defaultAddress;
    private Timestamp createdAt;

    public Address() {
    }

    public int getAddressId() { return addressId; }
    public void setAddressId(int addressId) { this.addressId = addressId; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getStreetAddress() { return streetAddress; }
    public void setStreetAddress(String streetAddress) { this.streetAddress = streetAddress; }

    // Canonical alias used by user_addresses
    public String getLine1() { return streetAddress; }
    public void setLine1(String line1) { this.streetAddress = line1; }

    public String getLandmark() { return landmark; }
    public void setLandmark(String landmark) { this.landmark = landmark; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }

    // Canonical alias used by user_addresses
    public String getPincode() { return postalCode; }
    public void setPincode(String pincode) { this.postalCode = pincode; }

    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }

    public Double getLng() { return lng; }
    public void setLng(Double lng) { this.lng = lng; }

    public boolean isDefaultAddress() { return defaultAddress; }
    public void setDefaultAddress(boolean defaultAddress) { this.defaultAddress = defaultAddress; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public String getFormattedAddress() {
        StringBuilder sb = new StringBuilder(streetAddress != null ? streetAddress : "");
        if (landmark != null && !landmark.isEmpty()) {
            sb.append(", ").append(landmark);
        }
        sb.append(", ").append(city != null ? city : "");
        if (state != null && !state.isEmpty()) {
            sb.append(", ").append(state);
        }
        if (postalCode != null && !postalCode.isEmpty()) {
            sb.append(" - ").append(postalCode);
        }
        return sb.toString();
    }
}
