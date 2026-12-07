package com.fooddelivery.dao;

import com.fooddelivery.model.MenuCategory;
import com.fooddelivery.model.MenuItem;
import java.sql.SQLException;
import java.util.List;

public interface MenuDAO {
    List<MenuCategory> getCategoriesByRestaurant(int restaurantId) throws SQLException;
    int addCategory(MenuCategory category) throws SQLException;
    List<MenuItem> getMenuItemsByRestaurant(int restaurantId, boolean availableOnly) throws SQLException;
    List<MenuItem> queryMenuItems(int restaurantId, String diet, String keyword, String spice, boolean bestsellerOnly, String sort, boolean availableOnly) throws SQLException;
    MenuItem getMenuItemById(int itemId) throws SQLException;
    int addMenuItem(MenuItem item) throws SQLException;
    boolean updateMenuItem(MenuItem item) throws SQLException;
    boolean toggleAvailability(int itemId, boolean available) throws SQLException;
    boolean deleteMenuItem(int itemId) throws SQLException;
}
