package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.RestaurantQuery;
import com.fooddelivery.model.User;
import com.fooddelivery.service.MapService;
import com.fooddelivery.util.DBConnection;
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
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/restaurants", "/home"})
public class RestaurantServlet extends HttpServlet {

    private static final long SHOWCASE_TTL_MS = 120_000L;
    private static final java.util.concurrent.ConcurrentHashMap<String, CacheEntry<?>> SHOWCASE_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static final class CacheEntry<T> {
        final T data;
        final long expiresAt;

        CacheEntry(T data, long expiresAt) {
            this.data = data;
            this.expiresAt = expiresAt;
        }
    }

    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final CartDAO cartDAO = new CartDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String keyword = ValidationUtil.trimOrNull(req.getParameter("q"));
        String cuisine = ValidationUtil.trimOrNull(req.getParameter("cuisine"));
        String[] cuisinesArr = req.getParameterValues("cuisines");
        String city = ValidationUtil.trimOrNull(req.getParameter("city"));
        String sort = ValidationUtil.trimOrNull(req.getParameter("sort"));
        String diet = ValidationUtil.trimOrNull(req.getParameter("diet"));
        boolean vegOnlyParam = "true".equals(req.getParameter("veg")) || "1".equals(req.getParameter("veg"));
        if (diet == null) {
            diet = vegOnlyParam ? "veg" : "all";
        } else {
            diet = diet.toLowerCase();
        }
        boolean openOnly = "true".equals(req.getParameter("openOnly")) || "1".equals(req.getParameter("openOnly"));
        boolean fastOnly = "true".equals(req.getParameter("fast")) || "1".equals(req.getParameter("fast"));
        boolean topRated = "true".equals(req.getParameter("topRated")) || "1".equals(req.getParameter("topRated"));
        boolean under200 = "true".equals(req.getParameter("under200")) || "1".equals(req.getParameter("under200"));
        boolean offersOnly = "true".equals(req.getParameter("offers")) || "1".equals(req.getParameter("offers"));
        boolean freeDeliveryOnly = "true".equals(req.getParameter("freeDelivery")) || "1".equals(req.getParameter("freeDelivery"));
        boolean newOnly = "true".equals(req.getParameter("newOnly")) || "1".equals(req.getParameter("newOnly"));
        boolean savedOnly = "true".equals(req.getParameter("saved")) || "1".equals(req.getParameter("saved"));
        String costBucket = ValidationUtil.trimOrNull(req.getParameter("cost"));
        double minRatingVal = parseDoubleParam(req.getParameter("rating"), topRated ? 4.6 : 0.0);
        int maxDeliveryMins = ValidationUtil.parseInt(req.getParameter("maxDelivery"), fastOnly ? 25 : 0);
        double maxDistanceKm = parseDoubleParam(req.getParameter("distance"), 0.0);
        int page = ValidationUtil.parseInt(req.getParameter("page"), 1);
        int pageSize = ValidationUtil.parseInt(req.getParameter("pageSize"), 12);

        try {
            HttpSession session = req.getSession(true);
            Integer loggedUserId = null;
            if (session.getAttribute("loggedUser") != null) {
                User user = (User) session.getAttribute("loggedUser");
                loggedUserId = user.getUserId();
                session.setAttribute("cartCount", cartDAO.getCartItemCount(user.getUserId()));
                List<Address> savedAddresses = addressDAO.getAddressesByUserId(user.getUserId());
                req.setAttribute("savedAddresses", savedAddresses);

                if (session.getAttribute("activeArea") == null && !savedAddresses.isEmpty()) {
                    Address def = savedAddresses.get(0);
                    String areaName = !ValidationUtil.isBlank(def.getLandmark()) ? def.getLandmark() : def.getStreetAddress();
                    if (areaName.length() > 28) areaName = areaName.substring(0, 28) + "...";
                    double[] coords = LocationUtil.resolveCityFallbackCoords(areaName, def.getCity());
                    session.setAttribute("activeCity", def.getCity());
                    session.setAttribute("activeArea", areaName);
                    session.setAttribute("userLat", def.getLat() != null ? def.getLat() : coords[0]);
                    session.setAttribute("userLng", def.getLng() != null ? def.getLng() : coords[1]);
                }
            }

            if (city != null && !"All".equalsIgnoreCase(city)
                    && (session.getAttribute("activeCity") == null || !city.equalsIgnoreCase(String.valueOf(session.getAttribute("activeCity"))))) {
                double[] hubCoords = LocationUtil.resolveCityFallbackCoords(city, city);
                session.setAttribute("activeCity", city);
                session.setAttribute("activeArea", city + " Hub");
                session.setAttribute("userLat", hubCoords[0]);
                session.setAttribute("userLng", hubCoords[1]);
            }

            double userLat = (session.getAttribute("userLat") instanceof Double)
                    ? (Double) session.getAttribute("userLat") : LocationUtil.DEFAULT_LAT;
            double userLng = (session.getAttribute("userLng") instanceof Double)
                    ? (Double) session.getAttribute("userLng") : LocationUtil.DEFAULT_LNG;

            RestaurantQuery rq = new RestaurantQuery();
            rq.setKeyword(keyword);
            if (cuisinesArr != null) {
                for (String cItem : cuisinesArr) rq.addCuisine(cItem);
            }
            if (cuisine != null && rq.getCuisines().isEmpty()) {
                rq.addCuisine(cuisine);
            }
            rq.setCity(city);
            rq.setDiet(diet);
            if (minRatingVal > 0) rq.setMinRating(BigDecimal.valueOf(minRatingVal));
            if (maxDeliveryMins > 0) rq.setMaxDeliveryMins(maxDeliveryMins);
            rq.setCostBucket(costBucket);
            rq.setUnder199Min(under200);
            rq.setOffersOnly(offersOnly);
            rq.setFreeDeliveryOnly(freeDeliveryOnly);
            rq.setOpenOnly(openOnly);
            rq.setNewOnly(newOnly);
            rq.setSavedOnly(savedOnly);
            rq.setUserId(loggedUserId);
            rq.setUserLat(userLat);
            rq.setUserLng(userLng);
            rq.setMaxDistanceKm(maxDistanceKm);
            rq.setSort(sort);
            rq.setPage(page);
            rq.setPageSize(pageSize);

            RestaurantQuery.QueryResult result = restaurantDAO.queryRestaurants(rq);
            List<Restaurant> restaurants = result.getRestaurants();

            // Also load top chains strip independently of page size when default view
            List<Restaurant> chainShowcase = rq.hasActiveFilters()
                    ? restaurants.subList(0, Math.min(12, restaurants.size()))
                    : (restaurants.size() >= 10
                            ? restaurants.subList(0, Math.min(12, restaurants.size()))
                            : restaurantDAO.getApprovedRestaurants());

            Map<Integer, Double> distanceMap = new HashMap<>();
            Map<Integer, Integer> etaMap = new HashMap<>();
            Map<Integer, Boolean> serviceableMap = new HashMap<>();
            Map<Integer, double[]> coordsMap = new HashMap<>();

            List<Restaurant> union = new ArrayList<>(restaurants);
            for (Restaurant cRest : chainShowcase) {
                if (union.stream().noneMatch(x -> x.getRestaurantId() == cRest.getRestaurantId())) {
                    union.add(cRest);
                }
            }
            for (Restaurant r : union) {
                double[] coords = MapService.resolveRestaurantLatLng(r);
                double km = MapService.calculateDistanceKm(userLat, userLng, coords[0], coords[1]);
                int prep = Math.max(12, r.getDeliveryTimeMins() - 6);
                int eta = MapService.estimateListEtaMins(prep, km);
                boolean serv = km <= MapService.getDeliveryRadiusKm(r);
                distanceMap.put(r.getRestaurantId(), km);
                etaMap.put(r.getRestaurantId(), eta);
                serviceableMap.put(r.getRestaurantId(), serv);
                coordsMap.put(r.getRestaurantId(), coords);
            }

            req.setAttribute("trendingDishes", rq.hasActiveFilters() ? java.util.Collections.emptyList() : loadTrendingDishes(diet));
            req.setAttribute("under200Dishes", rq.hasActiveFilters() ? java.util.Collections.emptyList() : loadTopRatedUnder200Dishes(diet));
            req.setAttribute("orderAgainOrders", (!rq.hasActiveFilters() && loggedUserId != null) ? loadRecentDeliveredOrders(loggedUserId) : java.util.Collections.emptyList());
            req.setAttribute("restaurants", restaurants);
            req.setAttribute("chainShowcase", chainShowcase);
            req.setAttribute("totalCount", result.getTotalCount());
            req.setAttribute("pureVegCount", result.getPureVegCount());
            req.setAttribute("nonVegCount", result.getNonVegCount());
            req.setAttribute("currentPage", rq.getPage());
            req.setAttribute("pageSize", rq.getPageSize());
            req.setAttribute("totalPages", Math.max(1, (int) Math.ceil((double) result.getTotalCount() / rq.getPageSize())));
            req.setAttribute("restaurantQuery", rq);

            req.setAttribute("distanceMap", distanceMap);
            req.setAttribute("etaMap", etaMap);
            req.setAttribute("serviceableMap", serviceableMap);
            req.setAttribute("coordsMap", coordsMap);
            req.setAttribute("userLat", userLat);
            req.setAttribute("userLng", userLng);
            req.setAttribute("keyword", keyword != null ? keyword : "");
            req.setAttribute("selectedCuisine", !rq.getCuisines().isEmpty() ? rq.getCuisines().get(0) : "All");
            req.setAttribute("selectedCuisines", rq.getCuisines());
            req.setAttribute("selectedCity", city != null ? city : "All");
            req.setAttribute("selectedSort", rq.getSort());
            req.setAttribute("selectedDiet", rq.getDiet());
            req.setAttribute("selectedCost", costBucket != null ? costBucket : "");
            req.setAttribute("selectedRating", minRatingVal);
            req.setAttribute("openOnly", openOnly);
            req.setAttribute("fastOnly", fastOnly || (maxDeliveryMins > 0 && maxDeliveryMins <= 25));
            req.setAttribute("topRated", topRated || minRatingVal >= 4.5);
            req.setAttribute("under200", under200 || "under200".equalsIgnoreCase(costBucket));
            req.setAttribute("vegOnly", "veg".equals(rq.getDiet()));
            req.setAttribute("offersOnly", offersOnly);
            req.setAttribute("freeDeliveryOnly", freeDeliveryOnly);
            req.setAttribute("newOnly", newOnly);
            req.setAttribute("savedOnly", savedOnly);
            req.setAttribute("maxDistanceKm", maxDistanceKm);
            req.setAttribute("allCuisinesList", loadAllCuisines());

            req.getRequestDispatcher("/WEB-INF/views/restaurant/home.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to load restaurants: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/restaurant/home.jsp").forward(req, resp);
        }
    }

    private double parseDoubleParam(String v, double def) {
        if (ValidationUtil.isBlank(v)) return def;
        try { return Double.parseDouble(v.trim()); } catch (NumberFormatException e) { return def; }
    }

    @SuppressWarnings("unchecked")
    private List<String> loadAllCuisines() {
        long now = System.currentTimeMillis();
        CacheEntry<?> cached = SHOWCASE_CACHE.get("cuisines");
        if (cached != null && now < cached.expiresAt) {
            return (List<String>) cached.data;
        }
        List<String> list = new ArrayList<>();
        String sql = "SELECT cuisine_name FROM restaurant_cuisines GROUP BY cuisine_name ORDER BY COUNT(*) DESC, cuisine_name ASC LIMIT 24";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(rs.getString(1));
        } catch (SQLException ignored) {}
        if (!list.isEmpty()) {
            SHOWCASE_CACHE.put("cuisines", new CacheEntry<>(java.util.Collections.unmodifiableList(list), now + SHOWCASE_TTL_MS));
        }
        return list;
    }

    @SuppressWarnings("unchecked")
    private List<MenuItem> loadTopRatedUnder200Dishes(String diet) {
        String key = "under200:" + (diet != null ? diet : "all");
        long now = System.currentTimeMillis();
        CacheEntry<?> cached = SHOWCASE_CACHE.get(key);
        if (cached != null && now < cached.expiresAt) {
            return (List<MenuItem>) cached.data;
        }
        String vegClause = "veg".equals(diet) ? " AND r.is_pure_veg = TRUE AND m.is_veg = TRUE" : ("nonveg".equals(diet) ? " AND r.is_pure_veg = FALSE AND m.is_veg = FALSE" : "");
        String sql = "SELECT m.item_id, m.restaurant_id, m.name, m.description, m.price, m.is_veg, m.image_url, r.name AS restaurant_name "
                + "FROM menu_items m JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                + "WHERE m.is_available = TRUE AND r.is_approved = TRUE AND m.price <= 200.00 AND r.rating >= 4.40"
                + vegClause
                + " ORDER BY r.rating DESC, m.price ASC LIMIT 8";
        List<MenuItem> list = queryMenuShowcase(sql);
        if (!list.isEmpty()) {
            SHOWCASE_CACHE.put(key, new CacheEntry<>(java.util.Collections.unmodifiableList(list), now + SHOWCASE_TTL_MS));
        }
        return list;
    }

    private List<Map<String, Object>> loadRecentDeliveredOrders(int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT o.order_id, o.restaurant_id, o.grand_total, r.name AS restaurant_name, r.image_url "
                + "FROM orders o JOIN restaurants r ON o.restaurant_id = r.restaurant_id "
                + "WHERE o.user_id = ? AND o.order_status <> 'CANCELLED' ORDER BY o.created_at DESC LIMIT 6";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new HashMap<>();
                    m.put("orderId", rs.getInt("order_id"));
                    m.put("restaurantId", rs.getInt("restaurant_id"));
                    m.put("restaurantName", rs.getString("restaurant_name"));
                    m.put("grandTotal", rs.getBigDecimal("grand_total"));
                    m.put("imageUrl", rs.getString("image_url"));
                    list.add(m);
                }
            }
        } catch (SQLException ignored) {}
        return list;
    }

    @SuppressWarnings("unchecked")
    private List<MenuItem> loadTrendingDishes(String diet) {
        String key = "trending:" + (diet != null ? diet : "all");
        long now = System.currentTimeMillis();
        CacheEntry<?> cached = SHOWCASE_CACHE.get(key);
        if (cached != null && now < cached.expiresAt) {
            return (List<MenuItem>) cached.data;
        }
        String vegClause = "veg".equals(diet) ? " AND r.is_pure_veg = TRUE AND m.is_veg = TRUE" : ("nonveg".equals(diet) ? " AND r.is_pure_veg = FALSE AND m.is_veg = FALSE" : "");
        String sql = "SELECT m.item_id, m.restaurant_id, m.name, m.description, m.price, m.is_veg, m.image_url, r.name AS restaurant_name "
                + "FROM menu_items m JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                + "WHERE m.is_available = TRUE AND r.is_open = TRUE AND r.is_approved = TRUE"
                + vegClause
                + " ORDER BY m.is_bestseller DESC, r.rating DESC, m.item_id ASC LIMIT 10";
        List<MenuItem> dishes = queryMenuShowcase(sql);
        if (!dishes.isEmpty()) {
            SHOWCASE_CACHE.put(key, new CacheEntry<>(java.util.Collections.unmodifiableList(dishes), now + SHOWCASE_TTL_MS));
        }
        return dishes;
    }

    private List<MenuItem> queryMenuShowcase(String sql) {
        List<MenuItem> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                MenuItem item = new MenuItem();
                item.setItemId(rs.getInt("item_id"));
                item.setRestaurantId(rs.getInt("restaurant_id"));
                item.setName(rs.getString("name"));
                item.setDescription(rs.getString("description"));
                item.setPrice(rs.getBigDecimal("price"));
                item.setVeg(rs.getBoolean("is_veg"));
                item.setImageUrl(rs.getString("image_url"));
                item.setCategoryName(rs.getString("restaurant_name"));
                list.add(item);
            }
        } catch (SQLException ignored) {}
        return list;
    }
}
