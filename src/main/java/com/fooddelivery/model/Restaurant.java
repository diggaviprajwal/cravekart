package com.fooddelivery.model;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Restaurant entity with DB-persisted geolocation, delivery radius, pure-veg truthfulness,
 * offer metadata, and multi-cuisine tags.
 */
public class Restaurant {
    private int restaurantId;
    private Integer ownerId;
    private String name;
    private String description;
    private String cuisineType;
    private String phone;
    private String email;
    private String address;
    private String area;
    private String city;
    private Double latitude;
    private Double longitude;
    private double deliveryRadiusKm = 8.50;
    private String imageUrl;
    private BigDecimal rating;
    private int ratingCount = 120;
    private int deliveryTimeMins;
    private BigDecimal minOrderAmount;
    private BigDecimal costForTwo = new BigDecimal("350.00");
    private boolean open;
    private boolean approved;
    private boolean pureVeg;
    private boolean promoted;
    private String openingTime = "08:00";
    private String closingTime = "23:30";
    private String offerText;
    private String fssaiNo;
    private String status = "APPROVED";
    private Timestamp createdAt;
    private List<String> cuisines = new ArrayList<>();

    public Restaurant() {
    }

    public int getRestaurantId() { return restaurantId; }
    public void setRestaurantId(int restaurantId) { this.restaurantId = restaurantId; }

    public Integer getOwnerId() { return ownerId; }
    public void setOwnerId(Integer ownerId) { this.ownerId = ownerId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCuisineType() { return cuisineType; }
    public void setCuisineType(String cuisineType) { this.cuisineType = cuisineType; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public double getDeliveryRadiusKm() { return deliveryRadiusKm; }
    public void setDeliveryRadiusKm(double deliveryRadiusKm) {
        this.deliveryRadiusKm = deliveryRadiusKm > 0 ? deliveryRadiusKm : 8.50;
    }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public BigDecimal getRating() { return rating; }
    public void setRating(BigDecimal rating) { this.rating = rating; }

    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }

    public int getDeliveryTimeMins() { return deliveryTimeMins; }
    public void setDeliveryTimeMins(int deliveryTimeMins) { this.deliveryTimeMins = deliveryTimeMins; }

    public BigDecimal getMinOrderAmount() { return minOrderAmount; }
    public void setMinOrderAmount(BigDecimal minOrderAmount) { this.minOrderAmount = minOrderAmount; }

    public BigDecimal getCostForTwo() { return costForTwo; }
    public void setCostForTwo(BigDecimal costForTwo) {
        this.costForTwo = costForTwo != null ? costForTwo : new BigDecimal("350.00");
    }

    public boolean isOpen() { return open; }
    public void setOpen(boolean open) { this.open = open; }

    public boolean isApproved() { return approved; }
    public void setApproved(boolean approved) { this.approved = approved; }

    public boolean isPureVeg() { return pureVeg; }
    public void setPureVeg(boolean pureVeg) { this.pureVeg = pureVeg; }

    public boolean isPromoted() { return promoted; }
    public void setPromoted(boolean promoted) { this.promoted = promoted; }

    public String getOpeningTime() { return openingTime; }
    public void setOpeningTime(String openingTime) { this.openingTime = openingTime; }

    public String getClosingTime() { return closingTime; }
    public void setClosingTime(String closingTime) { this.closingTime = closingTime; }

    public String getOfferText() { return offerText; }
    public void setOfferText(String offerText) { this.offerText = offerText; }

    public String getFssaiNo() { return fssaiNo; }
    public void setFssaiNo(String fssaiNo) { this.fssaiNo = fssaiNo; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public List<String> getCuisines() { return cuisines; }
    public void setCuisines(List<String> cuisines) {
        this.cuisines = cuisines != null ? cuisines : new ArrayList<>();
    }
}
