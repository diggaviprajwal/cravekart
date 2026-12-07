package com.fooddelivery.controller;

import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.MenuCategory;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;

@WebServlet("/menu")
public class MenuServlet extends HttpServlet {

    private final MenuDAO menuDAO = new MenuDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int restaurantId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);
        if (restaurantId > 0) {
            resp.sendRedirect(req.getContextPath() + "/restaurant?id=" + restaurantId);
        } else {
            resp.sendRedirect(req.getContextPath() + "/restaurants");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (user == null || (!"ADMIN".equals(user.getRole()) && !"RESTAURANT_OWNER".equals(user.getRole()))) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Only admins or restaurant owners can manage menu items.");
            return;
        }

        String action = req.getParameter("action");
        int restaurantId = ValidationUtil.parseInt(req.getParameter("restaurantId"), -1);
        String redirectTo = req.getParameter("redirectTo");
        boolean isOwnerOnly = !"ADMIN".equals(user.getRole());

        try {
            if (isOwnerOnly && restaurantId > 0) {
                Restaurant rest = restaurantDAO.getRestaurantById(restaurantId);
                if (rest == null || rest.getOwnerId() == null || rest.getOwnerId() != user.getUserId()) {
                    session.setAttribute("flashError", "You can only manage menu items for your own restaurant.");
                    resp.sendRedirect(req.getContextPath() + "/restaurant-dashboard");
                    return;
                }
            }

            if ("addCategory".equals(action) && restaurantId > 0) {
                MenuCategory cat = new MenuCategory();
                cat.setRestaurantId(restaurantId);
                cat.setName(ValidationUtil.trimOrNull(req.getParameter("categoryName")));
                cat.setDisplayOrder(ValidationUtil.parseInt(req.getParameter("displayOrder"), 1));
                menuDAO.addCategory(cat);
                session.setAttribute("flashSuccess", "Menu category added.");
            } else if ("addItem".equals(action) && restaurantId > 0) {
                MenuItem item = new MenuItem();
                item.setRestaurantId(restaurantId);
                int catId = ValidationUtil.parseInt(req.getParameter("categoryId"), -1);
                item.setCategoryId(catId > 0 ? catId : null);
                item.setName(ValidationUtil.trimOrNull(req.getParameter("name")));
                item.setDescription(ValidationUtil.trimOrNull(req.getParameter("description")));
                item.setPrice(ValidationUtil.parseBigDecimal(req.getParameter("price"), new BigDecimal("199.00")));
                item.setVeg("true".equals(req.getParameter("isVeg")) || "on".equals(req.getParameter("isVeg")));
                item.setAvailable(true);
                item.setImageUrl(ValidationUtil.trimOrNull(req.getParameter("imageUrl")));
                menuDAO.addMenuItem(item);
                session.setAttribute("flashSuccess", "Dish '" + item.getName() + "' added to your menu!");
            } else if ("toggle".equals(action)) {
                int itemId = ValidationUtil.parseInt(req.getParameter("itemId"), -1);
                boolean available = "true".equals(req.getParameter("available"));
                if (itemId > 0) {
                    menuDAO.toggleAvailability(itemId, available);
                    session.setAttribute("flashSuccess", "Dish availability updated.");
                }
            }
        } catch (SQLException e) {
            session.setAttribute("flashError", "Menu error: " + e.getMessage());
        }

        if (isOwnerOnly || "kitchen".equalsIgnoreCase(redirectTo)) {
            String q = restaurantId > 0 ? ("?restaurantId=" + restaurantId) : "";
            resp.sendRedirect(req.getContextPath() + "/restaurant-dashboard" + q);
        } else {
            resp.sendRedirect(req.getContextPath() + "/admin");
        }
    }
}
