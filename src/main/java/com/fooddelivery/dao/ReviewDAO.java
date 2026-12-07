package com.fooddelivery.dao;

import com.fooddelivery.model.Review;
import java.sql.SQLException;
import java.util.List;

public interface ReviewDAO {
    int addReview(Review review) throws SQLException;
    List<Review> getReviewsByRestaurantId(int restaurantId) throws SQLException;
    boolean hasUserReviewedOrder(int orderId) throws SQLException;
}
