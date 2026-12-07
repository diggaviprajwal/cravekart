package com.fooddelivery.dao.impl;

import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.model.MenuCategory;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class MenuDAOImpl implements MenuDAO {

    @Override
    public List<MenuCategory> getCategoriesByRestaurant(int restaurantId) throws SQLException {
        String sql = "SELECT * FROM menu_categories WHERE restaurant_id = ? ORDER BY display_order ASC, name ASC";
        List<MenuCategory> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, restaurantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MenuCategory c = new MenuCategory();
                    c.setCategoryId(rs.getInt("category_id"));
                    c.setRestaurantId(rs.getInt("restaurant_id"));
                    c.setName(rs.getString("name"));
                    c.setDisplayOrder(rs.getInt("display_order"));
                    list.add(c);
                }
            }
        }
        return list;
    }

    @Override
    public int addCategory(MenuCategory category) throws SQLException {
        String sql = "INSERT INTO menu_categories (restaurant_id, name, display_order) VALUES (?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, category.getRestaurantId());
            ps.setString(2, category.getName());
            ps.setInt(3, category.getDisplayOrder());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        return -1;
    }

    @Override
    public List<MenuItem> getMenuItemsByRestaurant(int restaurantId, boolean availableOnly) throws SQLException {
        return queryMenuItems(restaurantId, "all", null, null, false, "default", availableOnly);
    }

    @Override
    public List<MenuItem> queryMenuItems(int restaurantId, String diet, String keyword, String spice, boolean bestsellerOnly, String sort, boolean availableOnly) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT m.*, COALESCE(m.cuisine_tag, c.name, 'Chef Specials') AS category_name "
                        + "FROM menu_items m "
                        + "LEFT JOIN menu_categories c ON m.category_id = c.category_id "
                        + "WHERE m.restaurant_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(restaurantId);

        if (availableOnly) {
            sql.append(" AND m.is_available = TRUE");
        }
        if ("veg".equalsIgnoreCase(diet)) {
            sql.append(" AND m.is_veg = TRUE");
        } else if ("nonveg".equalsIgnoreCase(diet)) {
            sql.append(" AND m.is_veg = FALSE");
        } else if ("egg".equalsIgnoreCase(diet)) {
            sql.append(" AND m.is_egg = TRUE");
        } else if ("vegan".equalsIgnoreCase(diet)) {
            sql.append(" AND m.is_vegan = TRUE");
        } else if ("jain".equalsIgnoreCase(diet)) {
            sql.append(" AND m.is_jain = TRUE");
        }

        if (keyword != null && !keyword.trim().isEmpty()) {
            String like = "%" + keyword.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(m.name) LIKE ? OR LOWER(COALESCE(m.description,'')) LIKE ? OR LOWER(COALESCE(m.cuisine_tag,'')) LIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (spice != null && !spice.trim().isEmpty() && !"all".equalsIgnoreCase(spice.trim())) {
            sql.append(" AND UPPER(COALESCE(m.spice_level,'MEDIUM')) = ?");
            params.add(spice.trim().toUpperCase());
        }
        if (bestsellerOnly) {
            sql.append(" AND m.is_bestseller = TRUE");
        }

        String orderBy;
        if ("price_asc".equalsIgnoreCase(sort)) {
            orderBy = "m.price ASC, m.name ASC";
        } else if ("price_desc".equalsIgnoreCase(sort)) {
            orderBy = "m.price DESC, m.name ASC";
        } else if ("popular".equalsIgnoreCase(sort)) {
            orderBy = "m.is_bestseller DESC, m.item_id ASC";
        } else {
            orderBy = "m.is_bestseller DESC, COALESCE(c.display_order, 999) ASC, m.name ASC";
        }
        sql.append(" ORDER BY ").append(orderBy);

        List<MenuItem> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapItem(rs));
            }
        }
        return list;
    }

    @Override
    public MenuItem getMenuItemById(int itemId) throws SQLException {
        String sql = "SELECT m.*, COALESCE(m.cuisine_tag, c.name, 'Chef Specials') AS category_name "
                + "FROM menu_items m LEFT JOIN menu_categories c ON m.category_id = c.category_id WHERE m.item_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapItem(rs);
            }
        }
        return null;
    }

    @Override
    public int addMenuItem(MenuItem item) throws SQLException {
        String sql = "INSERT INTO menu_items (restaurant_id, category_id, name, description, price, is_veg, is_egg, is_vegan, is_jain, cuisine_tag, is_bestseller, spice_level, calories, is_available, image_url) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, item.getRestaurantId());
            if (item.getCategoryId() != null) ps.setInt(2, item.getCategoryId());
            else ps.setNull(2, Types.INTEGER);
            ps.setString(3, item.getName());
            ps.setString(4, item.getDescription());
            ps.setBigDecimal(5, item.getPrice());
            ps.setBoolean(6, item.isVeg());
            ps.setBoolean(7, item.isEgg());
            ps.setBoolean(8, item.isVegan());
            ps.setBoolean(9, item.isJain());
            ps.setString(10, item.getCuisineTag());
            ps.setBoolean(11, item.isBestseller());
            ps.setString(12, item.getSpiceLevel() != null ? item.getSpiceLevel() : "MEDIUM");
            ps.setInt(13, item.getCalories() > 0 ? item.getCalories() : 380);
            ps.setBoolean(14, item.isAvailable());
            ps.setString(15, item.getImageUrl());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        return -1;
    }

    @Override
    public boolean updateMenuItem(MenuItem item) throws SQLException {
        String sql = "UPDATE menu_items SET category_id = ?, name = ?, description = ?, price = ?, is_veg = ?, is_available = ?, image_url = ? "
                + "WHERE item_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (item.getCategoryId() != null) ps.setInt(1, item.getCategoryId());
            else ps.setNull(1, Types.INTEGER);
            ps.setString(2, item.getName());
            ps.setString(3, item.getDescription());
            ps.setBigDecimal(4, item.getPrice());
            ps.setBoolean(5, item.isVeg());
            ps.setBoolean(6, item.isAvailable());
            ps.setString(7, item.getImageUrl());
            ps.setInt(8, item.getItemId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean toggleAvailability(int itemId, boolean available) throws SQLException {
        String sql = "UPDATE menu_items SET is_available = ? WHERE item_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, available);
            ps.setInt(2, itemId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteMenuItem(int itemId) throws SQLException {
        String sql = "DELETE FROM menu_items WHERE item_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            return ps.executeUpdate() > 0;
        }
    }

    private MenuItem mapItem(ResultSet rs) throws SQLException {
        MenuItem item = new MenuItem();
        item.setItemId(rs.getInt("item_id"));
        item.setRestaurantId(rs.getInt("restaurant_id"));
        int catId = rs.getInt("category_id");
        item.setCategoryId(rs.wasNull() ? null : catId);
        item.setCategoryName(rs.getString("category_name"));
        item.setName(rs.getString("name"));
        item.setDescription(rs.getString("description"));
        item.setPrice(rs.getBigDecimal("price"));
        item.setVeg(rs.getBoolean("is_veg"));
        item.setAvailable(rs.getBoolean("is_available"));
        item.setImageUrl(rs.getString("image_url"));
        item.setCreatedAt(rs.getTimestamp("created_at"));
        if (hasCol(rs, "is_egg")) item.setEgg(rs.getBoolean("is_egg"));
        if (hasCol(rs, "is_vegan")) item.setVegan(rs.getBoolean("is_vegan"));
        if (hasCol(rs, "is_jain")) item.setJain(rs.getBoolean("is_jain"));
        if (hasCol(rs, "is_bestseller")) item.setBestseller(rs.getBoolean("is_bestseller"));
        if (hasCol(rs, "cuisine_tag")) item.setCuisineTag(rs.getString("cuisine_tag"));
        if (hasCol(rs, "spice_level") && rs.getString("spice_level") != null) item.setSpiceLevel(rs.getString("spice_level"));
        if (hasCol(rs, "calories")) item.setCalories(rs.getInt("calories"));
        return item;
    }

    private boolean hasCol(ResultSet rs, String name) {
        try {
            rs.findColumn(name);
            return true;
        } catch (SQLException e) {
            return false;
        }
    }
}
