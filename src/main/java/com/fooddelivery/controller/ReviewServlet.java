package com.fooddelivery.controller;

import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.ReviewDAO;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.dao.impl.ReviewDAOImpl;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Review;
import com.fooddelivery.model.User;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet("/reviews")
public class ReviewServlet extends HttpServlet {

    private final ReviewDAO reviewDAO = new ReviewDAOImpl();
    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");

        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
        int rating = Math.max(1, Math.min(5, ValidationUtil.parseInt(req.getParameter("rating"), 5)));
        int foodRating = Math.max(1, Math.min(5, ValidationUtil.parseInt(req.getParameter("foodRating"), rating)));
        int riderRating = Math.max(1, Math.min(5, ValidationUtil.parseInt(req.getParameter("riderRating"), rating)));
        String photoUrl = ValidationUtil.trimOrNull(req.getParameter("photoUrl"));
        String comment = ValidationUtil.trimOrNull(req.getParameter("comment"));

        try {
            Order order = orderDAO.getOrderById(orderId);
            if (order == null || order.getUserId() != user.getUserId() || !"DELIVERED".equals(order.getOrderStatus())) {
                session.setAttribute("flashError", "You can only review delivered orders.");
                resp.sendRedirect(req.getContextPath() + "/orders");
                return;
            }
            if (reviewDAO.hasUserReviewedOrder(orderId)) {
                session.setAttribute("flashError", "You have already reviewed this order.");
                resp.sendRedirect(req.getContextPath() + "/orders");
                return;
            }

            Review rv = new Review();
            rv.setUserId(user.getUserId());
            rv.setRestaurantId(order.getRestaurantId());
            rv.setOrderId(orderId);
            rv.setRating(rating);
            rv.setFoodRating(foodRating);
            rv.setRiderRating(riderRating);
            rv.setPhotoUrl(photoUrl);
            rv.setComment(comment);
            reviewDAO.addReview(rv);
            restaurantDAO.recalculateRating(order.getRestaurantId());
            session.setAttribute("flashSuccess", "Thank you for your " + rating + "-star review!");
        } catch (SQLException e) {
            session.setAttribute("flashError", "Could not save review: " + e.getMessage());
        }

        resp.sendRedirect(req.getContextPath() + "/orders");
    }
}
