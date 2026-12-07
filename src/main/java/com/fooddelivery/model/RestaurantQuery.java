package com.fooddelivery.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable-friendly query object built from URL query parameters for truthful server-side SQL filtering.
 */
public class RestaurantQuery {
    private String keyword;
    private List<String> cuisines = new ArrayList<>();
    private String city;
    private String diet = "all"; // all | veg | nonveg | egg | vegan | jain
    private BigDecimal minRating;
    private Integer maxDeliveryMins;
    private String costBucket; // under200 | 200to400 | 400plus
    private boolean under199Min;
    private boolean offersOnly;
    private boolean freeDeliveryOnly;
    private boolean openOnly;
    private boolean newOnly;
    private boolean savedOnly;
    private Integer userId;
    private Double userLat;
    private Double userLng;
    private double maxDistanceKm;
    private String sort = "relevance"; // relevance | fast | rating | cost_asc | cost_desc | distance
    private int page = 1;
    private int pageSize = 24;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public List<String> getCuisines() { return cuisines; }
    public void setCuisines(List<String> cuisines) {
        this.cuisines = cuisines != null ? cuisines : new ArrayList<>();
    }
    public void addCuisine(String cuisine) {
        if (cuisine != null && !cuisine.trim().isEmpty() && !"All".equalsIgnoreCase(cuisine.trim())) {
            this.cuisines.add(cuisine.trim());
        }
    }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getDiet() { return diet; }
    public void setDiet(String diet) {
        if (diet == null || diet.trim().isEmpty()) {
            this.diet = "all";
        } else {
            this.diet = diet.trim().toLowerCase();
        }
    }

    public BigDecimal getMinRating() { return minRating; }
    public void setMinRating(BigDecimal minRating) { this.minRating = minRating; }

    public Integer getMaxDeliveryMins() { return maxDeliveryMins; }
    public void setMaxDeliveryMins(Integer maxDeliveryMins) { this.maxDeliveryMins = maxDeliveryMins; }

    public String getCostBucket() { return costBucket; }
    public void setCostBucket(String costBucket) { this.costBucket = costBucket; }

    public boolean isUnder199Min() { return under199Min; }
    public void setUnder199Min(boolean under199Min) { this.under199Min = under199Min; }

    public boolean isOffersOnly() { return offersOnly; }
    public void setOffersOnly(boolean offersOnly) { this.offersOnly = offersOnly; }

    public boolean isFreeDeliveryOnly() { return freeDeliveryOnly; }
    public void setFreeDeliveryOnly(boolean freeDeliveryOnly) { this.freeDeliveryOnly = freeDeliveryOnly; }

    public boolean isOpenOnly() { return openOnly; }
    public void setOpenOnly(boolean openOnly) { this.openOnly = openOnly; }

    public boolean isNewOnly() { return newOnly; }
    public void setNewOnly(boolean newOnly) { this.newOnly = newOnly; }

    public boolean isSavedOnly() { return savedOnly; }
    public void setSavedOnly(boolean savedOnly) { this.savedOnly = savedOnly; }

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }

    public Double getUserLat() { return userLat; }
    public void setUserLat(Double userLat) { this.userLat = userLat; }

    public Double getUserLng() { return userLng; }
    public void setUserLng(Double userLng) { this.userLng = userLng; }

    public double getMaxDistanceKm() { return maxDistanceKm; }
    public void setMaxDistanceKm(double maxDistanceKm) { this.maxDistanceKm = Math.max(0.0, maxDistanceKm); }

    public String getSort() { return sort; }
    public void setSort(String sort) { this.sort = (sort != null && !sort.isBlank()) ? sort.trim().toLowerCase() : "relevance"; }

    public int getPage() { return Math.max(1, page); }
    public void setPage(int page) { this.page = Math.max(1, page); }

    public int getPageSize() { return Math.min(60, Math.max(6, pageSize)); }
    public void setPageSize(int pageSize) { this.pageSize = Math.min(60, Math.max(6, pageSize)); }

    public boolean hasActiveFilters() {
        return (keyword != null && !keyword.isBlank())
                || !cuisines.isEmpty()
                || (city != null && !city.isBlank() && !"All".equalsIgnoreCase(city))
                || !"all".equalsIgnoreCase(diet)
                || minRating != null
                || (maxDeliveryMins != null && maxDeliveryMins > 0)
                || (costBucket != null && !costBucket.isBlank())
                || under199Min
                || offersOnly
                || freeDeliveryOnly
                || openOnly
                || newOnly
                || savedOnly
                || maxDistanceKm > 0;
    }

    public static class QueryResult {
        private final List<Restaurant> restaurants;
        private final int totalCount;
        private final int pureVegCount;
        private final int nonVegCount;

        public QueryResult(List<Restaurant> restaurants, int totalCount, int pureVegCount, int nonVegCount) {
            this.restaurants = restaurants != null ? restaurants : Collections.emptyList();
            this.totalCount = totalCount;
            this.pureVegCount = pureVegCount;
            this.nonVegCount = nonVegCount;
        }

        public List<Restaurant> getRestaurants() { return restaurants; }
        public int getTotalCount() { return totalCount; }
        public int getPureVegCount() { return pureVegCount; }
        public int getNonVegCount() { return nonVegCount; }
    }
}
