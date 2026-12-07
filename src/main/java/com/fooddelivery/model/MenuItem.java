package com.fooddelivery.model;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class MenuItem {
    private int itemId;
    private int restaurantId;
    private Integer categoryId;
    private String categoryName;
    private String restaurantName;
    private String name;
    private String description;
    private BigDecimal price;
    private boolean veg;
    private boolean egg;
    private boolean vegan;
    private boolean jain;
    private boolean available;
    private boolean bestseller;
    private String cuisineTag;
    private String spiceLevel = "MEDIUM";
    private int calories;
    private String imageUrl;
    private Timestamp createdAt;

    public MenuItem() {
    }

    public int getItemId() { return itemId; }
    public void setItemId(int itemId) { this.itemId = itemId; }

    public int getRestaurantId() { return restaurantId; }
    public void setRestaurantId(int restaurantId) { this.restaurantId = restaurantId; }

    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getRestaurantName() { return restaurantName; }
    public void setRestaurantName(String restaurantName) { this.restaurantName = restaurantName; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public boolean isVeg() { return veg; }
    public void setVeg(boolean veg) { this.veg = veg; }

    public boolean isEgg() { return egg; }
    public void setEgg(boolean egg) { this.egg = egg; }

    public boolean isVegan() { return vegan; }
    public void setVegan(boolean vegan) { this.vegan = vegan; }

    public boolean isJain() { return jain; }
    public void setJain(boolean jain) { this.jain = jain; }

    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    public boolean isBestseller() { return bestseller; }
    public void setBestseller(boolean bestseller) { this.bestseller = bestseller; }

    public String getCuisineTag() { return cuisineTag; }
    public void setCuisineTag(String cuisineTag) { this.cuisineTag = cuisineTag; }

    public String getSpiceLevel() { return spiceLevel; }
    public void setSpiceLevel(String spiceLevel) { this.spiceLevel = spiceLevel; }

    public int getCalories() { return calories; }
    public void setCalories(int calories) { this.calories = calories; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
