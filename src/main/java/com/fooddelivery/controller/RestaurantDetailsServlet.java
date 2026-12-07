package com.fooddelivery.controller;

import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.ReviewDAO;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.dao.impl.ReviewDAOImpl;
import com.fooddelivery.model.CartItem;
import com.fooddelivery.model.MenuCategory;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.Review;
import com.fooddelivery.model.User;
import com.fooddelivery.service.MapService;
import com.fooddelivery.util.LocationUtil;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/restaurant")
public class RestaurantDetailsServlet extends HttpServlet {

    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final MenuDAO menuDAO = new MenuDAOImpl();
    private final ReviewDAO reviewDAO = new ReviewDAOImpl();
    private final CartDAO cartDAO = new CartDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int id = ValidationUtil.parseInt(req.getParameter("id"), -1);
        if (id <= 0) {
            resp.sendRedirect(req.getContextPath() + "/restaurants");
            return;
        }

        String menuDiet = ValidationUtil.trimOrNull(req.getParameter("diet"));
        if (menuDiet == null && ("1".equals(req.getParameter("veg")) || "true".equals(req.getParameter("veg")))) {
            menuDiet = "veg";
        }
        if (menuDiet == null) menuDiet = "all";
        String menuQ = ValidationUtil.trimOrNull(req.getParameter("q"));
        String spice = ValidationUtil.trimOrNull(req.getParameter("spice"));
        boolean bestsellerOnly = "true".equals(req.getParameter("bestseller")) || "1".equals(req.getParameter("bestseller"));
        String menuSort = ValidationUtil.trimOrNull(req.getParameter("sort"));
        if (menuSort == null) menuSort = "default";
        int highlightItemId = ValidationUtil.parseInt(req.getParameter("highlight"), -1);

        try {
            Restaurant restaurant = restaurantDAO.getRestaurantById(id);
            if (restaurant == null) {
                resp.sendRedirect(req.getContextPath() + "/restaurants");
                return;
            }

            List<MenuCategory> categories = menuDAO.getCategoriesByRestaurant(id);
            List<MenuItem> menuItems = menuDAO.queryMenuItems(id, menuDiet, menuQ, spice, bestsellerOnly, menuSort, false);
            List<Review> reviews = reviewDAO.getReviewsByRestaurantId(id);

            Map<Integer, Integer> cartQtyMap = new HashMap<>();
            BigDecimal cartSubtotal = BigDecimal.ZERO;
            int cartItemTotal = 0;

            HttpSession session = req.getSession(false);
            if (session != null && session.getAttribute("loggedUser") != null) {
                User user = (User) session.getAttribute("loggedUser");
                List<CartItem> cartItems = cartDAO.getCartItemsByUserId(user.getUserId());
                for (CartItem ci : cartItems) {
                    cartQtyMap.put(ci.getItemId(), ci.getQuantity());
                    cartSubtotal = cartSubtotal.add(ci.getSubtotal());
                    cartItemTotal += ci.getQuantity();
                }
                session.setAttribute("cartCount", cartItemTotal);
            }

            double userLat = (session != null && session.getAttribute("userLat") instanceof Double)
                    ? (Double) session.getAttribute("userLat")
                    : LocationUtil.DEFAULT_LAT;
            double userLng = (session != null && session.getAttribute("userLng") instanceof Double)
                    ? (Double) session.getAttribute("userLng")
                    : LocationUtil.DEFAULT_LNG;

            double[] restCoords = MapService.resolveRestaurantLatLng(restaurant);
            MapService.RouteEstimate route = MapService.getRouteEstimate(restCoords[0], restCoords[1], userLat, userLng);
            double directKm = MapService.calculateDistanceKm(restCoords[0], restCoords[1], userLat, userLng);
            double radiusKm = MapService.getDeliveryRadiusKm(restaurant);
            boolean serviceable = directKm <= radiusKm;
            int totalEta = MapService.calculateTotalEtaMins(restaurant.getDeliveryTimeMins(), route.getTravelMins());

            req.setAttribute("restaurant", restaurant);
            req.setAttribute("restLat", restCoords[0]);
            req.setAttribute("restLng", restCoords[1]);
            req.setAttribute("deliveryRadiusKm", radiusKm);
            req.setAttribute("distanceKm", route.getDistanceKm());
            req.setAttribute("directKm", directKm);
            req.setAttribute("travelMins", route.getTravelMins());
            req.setAttribute("etaMins", totalEta);
            req.setAttribute("serviceable", serviceable);
            req.setAttribute("routeProvider", route.getProvider());
            req.setAttribute("categories", categories);
            req.setAttribute("menuItems", menuItems);
            req.setAttribute("reviews", reviews);
            req.setAttribute("cartQtyMap", cartQtyMap);
            req.setAttribute("cartSubtotal", cartSubtotal);
            req.setAttribute("cartItemTotal", cartItemTotal);
            req.setAttribute("menuDiet", menuDiet);
            req.setAttribute("menuQ", menuQ != null ? menuQ : "");
            req.setAttribute("menuSpice", spice != null ? spice : "all");
            req.setAttribute("bestsellerOnly", bestsellerOnly);
            req.setAttribute("menuSort", menuSort);
            req.setAttribute("highlightItemId", highlightItemId);
            req.getRequestDispatcher("/WEB-INF/views/restaurant/details.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to load restaurant menu: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/restaurant/details.jsp").forward(req, resp);
        }
    }
}
