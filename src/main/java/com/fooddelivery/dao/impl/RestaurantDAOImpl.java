package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.RestaurantQuery;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class RestaurantDAOImpl implements RestaurantDAO {

    private static final String HAVERSINE_SQL = "(6371.0 * ACOS(LEAST(1.0, GREATEST(-1.0, "
            + "COS(RADIANS(?)) * COS(RADIANS(r.latitude)) * COS(RADIANS(r.longitude) - RADIANS(?)) "
            + "+ SIN(RADIANS(?)) * SIN(RADIANS(r.latitude))))))";

    @Override
    public int addRestaurant(Restaurant r) throws SQLException {
        String sql = "INSERT INTO restaurants (owner_id, name, description, cuisine_type, phone, email, address, area, city, latitude, longitude, delivery_radius_km, image_url, rating, delivery_time_mins, min_order_amount, cost_for_two, is_pure_veg, offer_text, fssai_no, status, is_open, is_approved) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (r.getOwnerId() != null) ps.setInt(1, r.getOwnerId());
            else ps.setNull(1, Types.INTEGER);
            ps.setString(2, r.getName());
            ps.setString(3, r.getDescription());
            ps.setString(4, r.getCuisineType());
            ps.setString(5, r.getPhone());
            ps.setString(6, r.getEmail());
            ps.setString(7, r.getAddress());
            ps.setString(8, r.getArea());
            ps.setString(9, r.getCity());
            if (r.getLatitude() != null) ps.setDouble(10, r.getLatitude());
            else ps.setNull(10, Types.DECIMAL);
            if (r.getLongitude() != null) ps.setDouble(11, r.getLongitude());
            else ps.setNull(11, Types.DECIMAL);
            ps.setDouble(12, r.getDeliveryRadiusKm() > 0 ? r.getDeliveryRadiusKm() : 8.50);
            ps.setString(13, r.getImageUrl());
            ps.setBigDecimal(14, r.getRating());
            ps.setInt(15, r.getDeliveryTimeMins());
            ps.setBigDecimal(16, r.getMinOrderAmount());
            ps.setBigDecimal(17, r.getCostForTwo());
            ps.setBoolean(18, r.isPureVeg());
            ps.setString(19, r.getOfferText());
            ps.setString(20, r.getFssaiNo());
            ps.setString(21, r.getStatus() != null ? r.getStatus() : (r.isApproved() ? "APPROVED" : "PENDING"));
            ps.setBoolean(22, r.isOpen());
            ps.setBoolean(23, r.isApproved());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    syncRestaurantCuisines(conn, id, r.getCuisineType());
                    return id;
                }
            }
        }
        return -1;
    }

    @Override
    public Restaurant getRestaurantById(int id) throws SQLException {
        String sql = "SELECT * FROM restaurants WHERE restaurant_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    @Override
    public List<Restaurant> getAllRestaurants() throws SQLException {
        String sql = "SELECT * FROM restaurants ORDER BY created_at DESC";
        List<Restaurant> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    @Override
    public List<Restaurant> getApprovedRestaurants() throws SQLException {
        String sql = "SELECT * FROM restaurants WHERE is_approved = TRUE AND COALESCE(status, 'APPROVED') = 'APPROVED' "
                + "ORDER BY is_open DESC, rating DESC, name ASC";
        List<Restaurant> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    @Override
    public List<Restaurant> searchRestaurants(String keyword, String cuisine, String city, boolean openOnly) throws SQLException {
        RestaurantQuery q = new RestaurantQuery();
        q.setKeyword(keyword);
        q.addCuisine(cuisine);
        q.setCity(city);
        q.setOpenOnly(openOnly);
        q.setPageSize(60);
        return queryRestaurants(q).getRestaurants();
    }

    @Override
    public RestaurantQuery.QueryResult queryRestaurants(RestaurantQuery query) throws SQLException {
        if (query == null) query = new RestaurantQuery();

        StringBuilder baseWhere = new StringBuilder(" WHERE r.is_approved = TRUE AND COALESCE(r.status, 'APPROVED') = 'APPROVED'");
        List<Object> baseParams = new ArrayList<>();

        if (query.getKeyword() != null && !query.getKeyword().trim().isEmpty()) {
            String like = "%" + query.getKeyword().trim().toLowerCase() + "%";
            baseWhere.append(" AND (LOWER(r.name) LIKE ? OR LOWER(r.cuisine_type) LIKE ? OR LOWER(COALESCE(r.area,'')) LIKE ? "
                    + "OR LOWER(r.city) LIKE ? OR LOWER(COALESCE(r.description,'')) LIKE ? "
                    + "OR EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE AND LOWER(m.name) LIKE ?))");
            for (int i = 0; i < 6; i++) baseParams.add(like);
        }

        if (!query.getCuisines().isEmpty()) {
            baseWhere.append(" AND (");
            for (int i = 0; i < query.getCuisines().size(); i++) {
                if (i > 0) baseWhere.append(" OR ");
                String likeC = "%" + query.getCuisines().get(i).toLowerCase() + "%";
                baseWhere.append("(EXISTS (SELECT 1 FROM restaurant_cuisines rc WHERE rc.restaurant_id = r.restaurant_id AND LOWER(rc.cuisine_name) LIKE ?) "
                        + "OR LOWER(r.cuisine_type) LIKE ?)");
                baseParams.add(likeC);
                baseParams.add(likeC);
            }
            baseWhere.append(")");
        }

        if (query.getCity() != null && !query.getCity().trim().isEmpty() && !"All".equalsIgnoreCase(query.getCity().trim())) {
            baseWhere.append(" AND LOWER(r.city) = ?");
            baseParams.add(query.getCity().trim().toLowerCase());
        }
        if (query.getMinRating() != null) {
            baseWhere.append(" AND r.rating >= ?");
            baseParams.add(query.getMinRating());
        }
        if (query.getMaxDeliveryMins() != null && query.getMaxDeliveryMins() > 0) {
            baseWhere.append(" AND r.delivery_time_mins <= ?");
            baseParams.add(query.getMaxDeliveryMins());
        }
        if ("under200".equalsIgnoreCase(query.getCostBucket()) || query.isUnder199Min()) {
            baseWhere.append(" AND (r.min_order_amount <= 199.00 OR r.cost_for_two <= 250.00)");
        } else if ("200to400".equalsIgnoreCase(query.getCostBucket())) {
            baseWhere.append(" AND r.cost_for_two >= 200.00 AND r.cost_for_two <= 420.00");
        } else if ("400plus".equalsIgnoreCase(query.getCostBucket())) {
            baseWhere.append(" AND r.cost_for_two > 420.00");
        }
        if (query.isOffersOnly()) {
            baseWhere.append(" AND r.offer_text IS NOT NULL AND TRIM(r.offer_text) <> ''");
        }
        if (query.isFreeDeliveryOnly()) {
            baseWhere.append(" AND LOWER(COALESCE(r.offer_text,'')) LIKE '%free delivery%'");
        }
        if (query.isOpenOnly()) {
            baseWhere.append(" AND r.is_open = TRUE");
        }
        if (query.isNewOnly()) {
            baseWhere.append(" AND (r.restaurant_id >= 37 OR r.created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY))");
        }
        if (query.isSavedOnly()) {
            if (query.getUserId() != null) {
                baseWhere.append(" AND EXISTS (SELECT 1 FROM user_favorites uf WHERE uf.user_id = ? AND uf.restaurant_id = r.restaurant_id)");
                baseParams.add(query.getUserId());
            } else {
                baseWhere.append(" AND 1 = 0");
            }
        }
        if (query.getMaxDistanceKm() > 0 && query.getUserLat() != null && query.getUserLng() != null) {
            baseWhere.append(" AND r.latitude IS NOT NULL AND r.longitude IS NOT NULL AND ")
                     .append(HAVERSINE_SQL).append(" <= ?");
            baseParams.add(query.getUserLat());
            baseParams.add(query.getUserLng());
            baseParams.add(query.getUserLat());
            baseParams.add(query.getMaxDistanceKm());
        }

        // Diet clause kept separate so we can compute truthful pure-veg vs non-veg facet counts under all OTHER filters
        StringBuilder fullWhere = new StringBuilder(baseWhere);
        String vegPredicate = "r.is_pure_veg = TRUE AND EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE) "
                + "AND NOT EXISTS (SELECT 1 FROM menu_items m2 WHERE m2.restaurant_id = r.restaurant_id AND m2.is_available = TRUE AND m2.is_veg = FALSE)";
        String nonVegPredicate = "r.is_pure_veg = FALSE AND EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE AND m.is_veg = FALSE)";

        if ("veg".equals(query.getDiet())) {
            fullWhere.append(" AND (").append(vegPredicate).append(")");
        } else if ("nonveg".equals(query.getDiet())) {
            fullWhere.append(" AND (").append(nonVegPredicate).append(")");
        } else if ("egg".equals(query.getDiet())) {
            fullWhere.append(" AND EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE AND m.is_egg = TRUE)");
        } else if ("vegan".equals(query.getDiet())) {
            fullWhere.append(" AND EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE AND m.is_vegan = TRUE)");
        } else if ("jain".equals(query.getDiet())) {
            fullWhere.append(" AND EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE AND m.is_jain = TRUE)");
        }

        try (Connection conn = DBConnection.getConnection()) {
            // 1. Facet counts (truthful counts for Pure Veg and Non-Veg under current non-diet filters)
            int vegCount = 0;
            int nonVegCount = 0;
            String facetSql = "SELECT "
                    + "SUM(CASE WHEN (" + vegPredicate + ") THEN 1 ELSE 0 END) AS veg_cnt, "
                    + "SUM(CASE WHEN (" + nonVegPredicate + ") THEN 1 ELSE 0 END) AS nonveg_cnt "
                    + "FROM restaurants r" + baseWhere;
            try (PreparedStatement psF = conn.prepareStatement(facetSql)) {
                bindParams(psF, baseParams);
                try (ResultSet rs = psF.executeQuery()) {
                    if (rs.next()) {
                        vegCount = rs.getInt("veg_cnt");
                        nonVegCount = rs.getInt("nonveg_cnt");
                    }
                }
            }

            // 2. Total matching count
            int totalCount = 0;
            String countSql = "SELECT COUNT(*) FROM restaurants r" + fullWhere;
            try (PreparedStatement psC = conn.prepareStatement(countSql)) {
                bindParams(psC, baseParams);
                try (ResultSet rs = psC.executeQuery()) {
                    if (rs.next()) totalCount = rs.getInt(1);
                }
            }

            // 3. Sorted & paginated rows
            boolean hasUserCoords = query.getUserLat() != null && query.getUserLng() != null;
            String distSelect = hasUserCoords
                    ? ("COALESCE(" + HAVERSINE_SQL + ", 999.0) AS calc_dist_km")
                    : "0.0 AS calc_dist_km";

            String orderBy;
            switch (query.getSort()) {
                case "fast":
                case "delivery":
                    orderBy = "r.is_open DESC, r.delivery_time_mins ASC, r.rating DESC";
                    break;
                case "rating":
                    orderBy = "r.is_open DESC, r.rating DESC, r.rating_count DESC";
                    break;
                case "cost":
                case "cost_asc":
                    orderBy = "r.is_open DESC, r.cost_for_two ASC, r.min_order_amount ASC";
                    break;
                case "cost_desc":
                    orderBy = "r.is_open DESC, r.cost_for_two DESC, r.min_order_amount DESC";
                    break;
                case "distance":
                    orderBy = hasUserCoords ? "r.is_open DESC, calc_dist_km ASC, r.rating DESC" : "r.is_open DESC, r.rating DESC";
                    break;
                default:
                    orderBy = hasUserCoords
                            ? "r.is_open DESC, (CASE WHEN calc_dist_km <= r.delivery_radius_km THEN 0 ELSE 1 END) ASC, r.is_promoted DESC, calc_dist_km ASC, r.rating DESC"
                            : "r.is_open DESC, r.is_promoted DESC, r.rating DESC, r.name ASC";
                    break;
            }

            String dataSql = "SELECT r.*, " + distSelect + " FROM restaurants r" + fullWhere
                    + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?";

            List<Restaurant> list = new ArrayList<>();
            try (PreparedStatement psD = conn.prepareStatement(dataSql)) {
                List<Object> allParams = new ArrayList<>();
                if (hasUserCoords) {
                    allParams.add(query.getUserLat());
                    allParams.add(query.getUserLng());
                    allParams.add(query.getUserLat());
                }
                allParams.addAll(baseParams);
                allParams.add(query.getPageSize());
                allParams.add((query.getPage() - 1) * query.getPageSize());
                bindParams(psD, allParams);
                try (ResultSet rs = psD.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapRow(rs));
                    }
                }
            }
            return new RestaurantQuery.QueryResult(list, totalCount, vegCount, nonVegCount);
        }
    }

    private void bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    @Override
    public boolean updateRestaurant(Restaurant r) throws SQLException {
        String sql = "UPDATE restaurants SET name = ?, description = ?, cuisine_type = ?, phone = ?, email = ?, "
                + "address = ?, area = ?, city = ?, latitude = ?, longitude = ?, delivery_radius_km = ?, image_url = ?, delivery_time_mins = ?, min_order_amount = ?, cost_for_two = ?, is_pure_veg = ?, offer_text = ?, is_open = ?, is_approved = ? "
                + "WHERE restaurant_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, r.getName());
            ps.setString(2, r.getDescription());
            ps.setString(3, r.getCuisineType());
            ps.setString(4, r.getPhone());
            ps.setString(5, r.getEmail());
            ps.setString(6, r.getAddress());
            ps.setString(7, r.getArea());
            ps.setString(8, r.getCity());
            if (r.getLatitude() != null) ps.setDouble(9, r.getLatitude());
            else ps.setNull(9, Types.DECIMAL);
            if (r.getLongitude() != null) ps.setDouble(10, r.getLongitude());
            else ps.setNull(10, Types.DECIMAL);
            ps.setDouble(11, r.getDeliveryRadiusKm() > 0 ? r.getDeliveryRadiusKm() : 8.50);
            ps.setString(12, r.getImageUrl());
            ps.setInt(13, r.getDeliveryTimeMins());
            ps.setBigDecimal(14, r.getMinOrderAmount());
            ps.setBigDecimal(15, r.getCostForTwo());
            ps.setBoolean(16, r.isPureVeg());
            ps.setString(17, r.getOfferText());
            ps.setBoolean(18, r.isOpen());
            ps.setBoolean(19, r.isApproved());
            ps.setInt(20, r.getRestaurantId());
            boolean ok = ps.executeUpdate() > 0;
            if (ok) syncRestaurantCuisines(conn, r.getRestaurantId(), r.getCuisineType());
            return ok;
        }
    }

    @Override
    public boolean updateRestaurantGeo(int restaurantId, double latitude, double longitude, double deliveryRadiusKm) throws SQLException {
        String sql = "UPDATE restaurants SET latitude = ?, longitude = ?, delivery_radius_km = ? WHERE restaurant_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, latitude);
            ps.setDouble(2, longitude);
            ps.setDouble(3, deliveryRadiusKm > 0 ? deliveryRadiusKm : 8.50);
            ps.setInt(4, restaurantId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updateRestaurantStatus(int restaurantId, boolean open, boolean approved) throws SQLException {
        String sql = "UPDATE restaurants SET is_open = ?, is_approved = ?, status = ? WHERE restaurant_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, open);
            ps.setBoolean(2, approved);
            ps.setString(3, approved ? "APPROVED" : "SUSPENDED");
            ps.setInt(4, restaurantId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteRestaurant(int id) throws SQLException {
        String sql = "DELETE FROM restaurants WHERE restaurant_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public void recalculateRating(int restaurantId) throws SQLException {
        String sql = "UPDATE restaurants r SET rating = COALESCE((SELECT ROUND(AVG(rating), 2) FROM reviews WHERE restaurant_id = ?), 0.00), "
                + "rating_count = (SELECT COUNT(*) FROM reviews WHERE restaurant_id = ?) WHERE r.restaurant_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, restaurantId);
            ps.setInt(2, restaurantId);
            ps.setInt(3, restaurantId);
            ps.executeUpdate();
        }
    }

    private void syncRestaurantCuisines(Connection conn, int restaurantId, String cuisineType) throws SQLException {
        if (cuisineType == null) return;
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM restaurant_cuisines WHERE restaurant_id = ?")) {
            del.setInt(1, restaurantId);
            del.executeUpdate();
        }
        try (PreparedStatement ins = conn.prepareStatement("INSERT IGNORE INTO restaurant_cuisines (restaurant_id, cuisine_name) VALUES (?, ?)")) {
            for (String c : cuisineType.split(",")) {
                String t = c.trim();
                if (!t.isEmpty()) {
                    ins.setInt(1, restaurantId);
                    ins.setString(2, t);
                    ins.addBatch();
                }
            }
            ins.executeBatch();
        }
    }

    private Restaurant mapRow(ResultSet rs) throws SQLException {
        Restaurant r = new Restaurant();
        r.setRestaurantId(rs.getInt("restaurant_id"));
        int owner = rs.getInt("owner_id");
        r.setOwnerId(rs.wasNull() ? null : owner);
        r.setName(rs.getString("name"));
        r.setDescription(rs.getString("description"));
        r.setCuisineType(rs.getString("cuisine_type"));
        r.setPhone(rs.getString("phone"));
        r.setEmail(rs.getString("email"));
        r.setAddress(rs.getString("address"));
        r.setCity(rs.getString("city"));
        if (hasColumn(rs, "area")) r.setArea(rs.getString("area"));
        if (rs.getObject("latitude") != null) r.setLatitude(rs.getDouble("latitude"));
        if (rs.getObject("longitude") != null) r.setLongitude(rs.getDouble("longitude"));
        if (rs.getObject("delivery_radius_km") != null) r.setDeliveryRadiusKm(rs.getDouble("delivery_radius_km"));
        r.setImageUrl(rs.getString("image_url"));
        r.setRating(rs.getBigDecimal("rating"));
        if (hasColumn(rs, "rating_count")) r.setRatingCount(rs.getInt("rating_count"));
        r.setDeliveryTimeMins(rs.getInt("delivery_time_mins"));
        r.setMinOrderAmount(rs.getBigDecimal("min_order_amount"));
        if (hasColumn(rs, "cost_for_two") && rs.getBigDecimal("cost_for_two") != null) {
            r.setCostForTwo(rs.getBigDecimal("cost_for_two"));
        }
        if (hasColumn(rs, "is_pure_veg")) r.setPureVeg(rs.getBoolean("is_pure_veg"));
        if (hasColumn(rs, "is_promoted")) r.setPromoted(rs.getBoolean("is_promoted"));
        if (hasColumn(rs, "offer_text")) r.setOfferText(rs.getString("offer_text"));
        if (hasColumn(rs, "fssai_no")) r.setFssaiNo(rs.getString("fssai_no"));
        if (hasColumn(rs, "status")) r.setStatus(rs.getString("status"));
        r.setOpen(rs.getBoolean("is_open"));
        r.setApproved(rs.getBoolean("is_approved"));
        r.setCreatedAt(rs.getTimestamp("created_at"));
        return r;
    }

    private boolean hasColumn(ResultSet rs, String name) {
        try {
            rs.findColumn(name);
            return true;
        } catch (SQLException e) {
            return false;
        }
    }
}
