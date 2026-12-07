package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.ReviewDAO;
import com.fooddelivery.model.Review;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ReviewDAOImpl implements ReviewDAO {

    @Override
    public int addReview(Review review) throws SQLException {
        String sql = "INSERT INTO reviews (user_id, restaurant_id, order_id, rating, food_rating, rider_rating, photo_url, comment) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, review.getUserId());
            ps.setInt(2, review.getRestaurantId());
            ps.setInt(3, review.getOrderId());
            ps.setInt(4, review.getRating());
            if (review.getFoodRating() != null) ps.setInt(5, review.getFoodRating());
            else ps.setNull(5, Types.TINYINT);
            if (review.getRiderRating() != null) ps.setInt(6, review.getRiderRating());
            else ps.setNull(6, Types.TINYINT);
            ps.setString(7, review.getPhotoUrl());
            ps.setString(8, review.getComment());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return -1;
    }

    @Override
    public List<Review> getReviewsByRestaurantId(int restaurantId) throws SQLException {
        String sql = "SELECT rv.*, u.full_name AS reviewer_name "
                + "FROM reviews rv JOIN users u ON rv.user_id = u.user_id "
                + "WHERE rv.restaurant_id = ? ORDER BY rv.created_at DESC";
        List<Review> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, restaurantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Review r = new Review();
                    r.setReviewId(rs.getInt("review_id"));
                    r.setUserId(rs.getInt("user_id"));
                    r.setReviewerName(rs.getString("reviewer_name"));
                    r.setRestaurantId(rs.getInt("restaurant_id"));
                    r.setOrderId(rs.getInt("order_id"));
                    r.setRating(rs.getInt("rating"));
                    try { if (rs.getObject("food_rating") != null) r.setFoodRating(rs.getInt("food_rating")); } catch (SQLException ignored) {}
                    try { if (rs.getObject("rider_rating") != null) r.setRiderRating(rs.getInt("rider_rating")); } catch (SQLException ignored) {}
                    try { r.setPhotoUrl(rs.getString("photo_url")); } catch (SQLException ignored) {}
                    r.setComment(rs.getString("comment"));
                    r.setCreatedAt(rs.getTimestamp("created_at"));
                    list.add(r);
                }
            }
        }
        return list;
    }

    @Override
    public boolean hasUserReviewedOrder(int orderId) throws SQLException {
        String sql = "SELECT 1 FROM reviews WHERE order_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}
