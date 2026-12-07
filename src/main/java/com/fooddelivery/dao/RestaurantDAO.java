package com.fooddelivery.dao;

import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.RestaurantQuery;
import java.sql.SQLException;
import java.util.List;

public interface RestaurantDAO {
    int addRestaurant(Restaurant restaurant) throws SQLException;
    Restaurant getRestaurantById(int id) throws SQLException;
    List<Restaurant> getAllRestaurants() throws SQLException;
    List<Restaurant> getApprovedRestaurants() throws SQLException;
    List<Restaurant> searchRestaurants(String keyword, String cuisine, String city, boolean openOnly) throws SQLException;
    RestaurantQuery.QueryResult queryRestaurants(RestaurantQuery query) throws SQLException;
    boolean updateRestaurant(Restaurant restaurant) throws SQLException;
    boolean updateRestaurantGeo(int restaurantId, double latitude, double longitude, double deliveryRadiusKm) throws SQLException;
    boolean updateRestaurantStatus(int restaurantId, boolean open, boolean approved) throws SQLException;
    boolean deleteRestaurant(int id) throws SQLException;
    void recalculateRating(int restaurantId) throws SQLException;
}
