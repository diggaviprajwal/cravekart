package com.fooddelivery.util;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Idempotent MySQL 8 schema upgrader executed at application startup.
 * Ensures all tables, columns, and indexes for Phases 1-10 exist cleanly.
 */
public final class SchemaMigrationListener {

    private SchemaMigrationListener() {
    }

    public static void runAll() {
        try (Connection conn = DBConnection.getConnection()) {
            // Geo & Delivery Radius
            ensureColumn(conn, "addresses", "lat", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "addresses", "lng", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "restaurants", "latitude", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "restaurants", "longitude", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "restaurants", "delivery_radius_km", "DECIMAL(5,2) NOT NULL DEFAULT 8.50");

            // Phase 1 Truthful Restaurant & Menu Metadata
            ensureColumn(conn, "restaurants", "is_pure_veg", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "restaurants", "rating_count", "INT NOT NULL DEFAULT 120");
            ensureColumn(conn, "restaurants", "cost_for_two", "DECIMAL(10,2) NOT NULL DEFAULT 350.00");
            ensureColumn(conn, "restaurants", "area", "VARCHAR(120) NULL");
            ensureColumn(conn, "restaurants", "opening_time", "VARCHAR(10) NOT NULL DEFAULT '08:00'");
            ensureColumn(conn, "restaurants", "closing_time", "VARCHAR(10) NOT NULL DEFAULT '23:30'");
            ensureColumn(conn, "restaurants", "is_promoted", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "restaurants", "offer_text", "VARCHAR(80) NULL");
            ensureColumn(conn, "restaurants", "fssai_no", "VARCHAR(32) NULL");
            ensureColumn(conn, "restaurants", "status", "VARCHAR(20) NOT NULL DEFAULT 'APPROVED'");

            ensureColumn(conn, "menu_items", "is_egg", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "menu_items", "is_vegan", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "menu_items", "is_jain", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "menu_items", "cuisine_tag", "VARCHAR(60) NULL");
            ensureColumn(conn, "menu_items", "is_bestseller", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "menu_items", "spice_level", "VARCHAR(16) NOT NULL DEFAULT 'MEDIUM'");
            ensureColumn(conn, "menu_items", "calories", "INT NOT NULL DEFAULT 380");

            // Orders & Live Tracking Coordinates
            ensureColumn(conn, "orders", "delivery_otp", "VARCHAR(8) NULL");
            ensureColumn(conn, "orders", "share_token", "VARCHAR(64) NULL");
            ensureColumn(conn, "orders", "share_expires_at", "TIMESTAMP NULL");
            ensureColumn(conn, "orders", "sos_triggered", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "orders", "discount_amount", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");
            ensureColumn(conn, "orders", "platform_fee", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");
            ensureColumn(conn, "orders", "tip_amount", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");
            ensureColumn(conn, "orders", "delivery_lat", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "orders", "delivery_lng", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "orders", "order_mode", "VARCHAR(16) NOT NULL DEFAULT 'DELIVERY'");
            ensureColumn(conn, "orders", "scheduled_for", "TIMESTAMP NULL");

            // Users Auth & Loyalty Columns
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("ALTER TABLE users MODIFY COLUMN phone VARCHAR(20) NULL");
            } catch (SQLException ignored) {}
            ensureColumn(conn, "users", "email_verified", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "users", "phone_verified", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, "users", "auth_provider", "VARCHAR(24) NOT NULL DEFAULT 'LOCAL'");
            ensureColumn(conn, "users", "google_sub", "VARCHAR(128) NULL");
            ensureColumn(conn, "users", "referral_code", "VARCHAR(24) NULL");
            ensureColumn(conn, "users", "xp_points", "INT NOT NULL DEFAULT 120");
            ensureColumn(conn, "users", "wallet_balance", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");

            // Delivery Partners GPS & Onboarding
            ensureColumn(conn, "delivery_partners", "current_lat", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "delivery_partners", "current_lng", "DECIMAL(10,7) NULL");
            ensureColumn(conn, "delivery_partners", "last_seen_at", "TIMESTAMP NULL");
            ensureColumn(conn, "delivery_partners", "approval_status", "VARCHAR(20) NOT NULL DEFAULT 'APPROVED'");
            ensureColumn(conn, "delivery_partners", "payout_upi", "VARCHAR(80) NULL");
            ensureColumn(conn, "delivery_partners", "zone_name", "VARCHAR(80) NULL");

            // Customizations & Multi-Rating Photo Reviews
            ensureColumn(conn, "cart_items", "customizations", "VARCHAR(255) NULL");
            ensureColumn(conn, "order_items", "customizations", "VARCHAR(255) NULL");
            ensureColumn(conn, "reviews", "food_rating", "TINYINT NULL");
            ensureColumn(conn, "reviews", "rider_rating", "TINYINT NULL");
            ensureColumn(conn, "reviews", "photo_url", "MEDIUMTEXT NULL");

            try (Statement st = conn.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS restaurant_cuisines ("
                        + "restaurant_id INT NOT NULL,"
                        + "cuisine_name VARCHAR(64) NOT NULL,"
                        + "PRIMARY KEY (restaurant_id, cuisine_name),"
                        + "CONSTRAINT fk_rc_rest FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS group_carts ("
                        + "group_code VARCHAR(16) PRIMARY KEY,"
                        + "host_user_id INT NOT NULL,"
                        + "restaurant_id INT NOT NULL,"
                        + "status ENUM('OPEN','MERGED') NOT NULL DEFAULT 'OPEN',"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_gc_host FOREIGN KEY (host_user_id) REFERENCES users(user_id) ON DELETE CASCADE,"
                        + "CONSTRAINT fk_gc_rest FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS group_cart_items ("
                        + "id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "group_code VARCHAR(16) NOT NULL,"
                        + "participant_name VARCHAR(60) NOT NULL,"
                        + "item_id INT NOT NULL,"
                        + "item_name VARCHAR(150) NOT NULL,"
                        + "unit_price DECIMAL(10,2) NOT NULL,"
                        + "quantity INT NOT NULL DEFAULT 1,"
                        + "added_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_gci_group FOREIGN KEY (group_code) REFERENCES group_carts(group_code) ON DELETE CASCADE"
                        + ")");

                st.execute("ALTER TABLE orders MODIFY COLUMN order_status "
                        + "ENUM('PLACED','CONFIRMED','PREPARING','READY','PICKED_UP','OUT_FOR_DELIVERY','NEARBY','DELIVERED','CANCELLED','FAILED') "
                        + "NOT NULL DEFAULT 'PLACED'");

                st.execute("ALTER TABLE delivery_assignments MODIFY COLUMN delivery_status "
                        + "ENUM('OFFERED','ASSIGNED','ARRIVED_RESTAURANT','PICKED_UP','IN_TRANSIT','NEARBY','DELIVERED','CANCELLED','DECLINED') "
                        + "NOT NULL DEFAULT 'ASSIGNED'");

                st.execute("CREATE TABLE IF NOT EXISTS user_addresses ("
                        + "address_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "user_id INT NOT NULL,"
                        + "label ENUM('Home','Work','Other') NOT NULL DEFAULT 'Home',"
                        + "line1 VARCHAR(255) NOT NULL,"
                        + "landmark VARCHAR(150),"
                        + "city VARCHAR(100) NOT NULL DEFAULT 'Bengaluru',"
                        + "state VARCHAR(100) NOT NULL DEFAULT 'Karnataka',"
                        + "pincode VARCHAR(20) NOT NULL,"
                        + "lat DECIMAL(10,7) NULL,"
                        + "lng DECIMAL(10,7) NULL,"
                        + "accuracy_m INT NULL,"
                        + "is_default BOOLEAN NOT NULL DEFAULT FALSE,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_user_addresses_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                        + ")");
                ensureColumn(conn, "user_addresses", "accuracy_m", "INT NULL");

                st.execute("CREATE TABLE IF NOT EXISTS partner_dispatch_offers ("
                        + "offer_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "order_id INT NOT NULL,"
                        + "partner_id INT NOT NULL,"
                        + "status ENUM('PENDING','ACCEPTED','DECLINED','EXPIRED') NOT NULL DEFAULT 'PENDING',"
                        + "expires_at TIMESTAMP NOT NULL,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_offer_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,"
                        + "CONSTRAINT fk_offer_partner FOREIGN KEY (partner_id) REFERENCES delivery_partners(partner_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS user_favorites ("
                        + "user_id INT NOT NULL,"
                        + "restaurant_id INT NOT NULL,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "PRIMARY KEY (user_id, restaurant_id),"
                        + "CONSTRAINT fk_fav_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,"
                        + "CONSTRAINT fk_fav_rest FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS coupons ("
                        + "coupon_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "code VARCHAR(32) NOT NULL UNIQUE,"
                        + "discount_type ENUM('FLAT','PERCENT','FREE_DELIVERY') NOT NULL DEFAULT 'FLAT',"
                        + "discount_value DECIMAL(10,2) NOT NULL DEFAULT 0.00,"
                        + "min_order_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,"
                        + "max_discount DECIMAL(10,2) NOT NULL DEFAULT 150.00,"
                        + "description VARCHAR(255),"
                        + "is_active BOOLEAN NOT NULL DEFAULT TRUE,"
                        + "expires_at TIMESTAMP NULL,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS otp_challenges ("
                        + "challenge_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "identifier VARCHAR(120) NOT NULL,"
                        + "channel ENUM('PHONE','EMAIL') NOT NULL,"
                        + "purpose VARCHAR(32) NOT NULL DEFAULT 'AUTH',"
                        + "otp_hash VARCHAR(128) NOT NULL,"
                        + "salt VARCHAR(64) NOT NULL,"
                        + "attempts INT NOT NULL DEFAULT 0,"
                        + "max_attempts INT NOT NULL DEFAULT 5,"
                        + "locked_until TIMESTAMP NULL,"
                        + "expires_at TIMESTAMP NOT NULL,"
                        + "consumed BOOLEAN NOT NULL DEFAULT FALSE,"
                        + "ip_address VARCHAR(64),"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS password_reset_tokens ("
                        + "token_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "user_id INT NOT NULL,"
                        + "token_hash VARCHAR(128) NOT NULL UNIQUE,"
                        + "expires_at TIMESTAMP NOT NULL,"
                        + "used BOOLEAN NOT NULL DEFAULT FALSE,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS user_login_history ("
                        + "login_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "user_id INT NULL,"
                        + "identifier VARCHAR(120),"
                        + "auth_method VARCHAR(32) NOT NULL,"
                        + "ip_address VARCHAR(64),"
                        + "user_agent VARCHAR(255),"
                        + "success BOOLEAN NOT NULL DEFAULT TRUE,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS delivery_locations ("
                        + "loc_id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                        + "order_id INT NOT NULL,"
                        + "partner_id INT NULL,"
                        + "lat DECIMAL(10,7) NOT NULL,"
                        + "lng DECIMAL(10,7) NOT NULL,"
                        + "accuracy_m DECIMAL(8,2) NULL,"
                        + "speed_mps DECIMAL(8,2) NULL,"
                        + "heading_deg DECIMAL(6,2) NULL,"
                        + "battery_pct TINYINT NULL,"
                        + "recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_dl_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS notifications ("
                        + "notif_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "user_id INT NOT NULL,"
                        + "title VARCHAR(140) NOT NULL,"
                        + "message VARCHAR(400) NOT NULL,"
                        + "link_url VARCHAR(255),"
                        + "is_read BOOLEAN NOT NULL DEFAULT FALSE,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS support_tickets ("
                        + "ticket_id INT AUTO_INCREMENT PRIMARY KEY,"
                        + "user_id INT NOT NULL,"
                        + "order_id INT NULL,"
                        + "subject VARCHAR(160) NOT NULL,"
                        + "message TEXT NOT NULL,"
                        + "status VARCHAR(24) NOT NULL DEFAULT 'OPEN',"
                        + "admin_reply TEXT NULL,"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "CONSTRAINT fk_st_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                        + ")");

                st.execute("CREATE TABLE IF NOT EXISTS audit_logs ("
                        + "log_id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                        + "actor_user_id INT NULL,"
                        + "action VARCHAR(64) NOT NULL,"
                        + "target_type VARCHAR(48),"
                        + "target_id VARCHAR(64),"
                        + "details VARCHAR(512),"
                        + "ip_address VARCHAR(64),"
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                        + ")");
            }

            backfillRestaurantCoords(conn);
            backfillRestaurantTruthMetadata(conn);
            backfillPartnerCoords(conn);
            syncExistingAddressesToUserAddresses(conn);
            seedDefaultCoupons(conn);
            ensureIndexes(conn);
        } catch (Exception ex) {
            System.err.println("[CraveKart SchemaMigration] Warning: " + ex.getMessage());
        }
    }

    private static void backfillRestaurantTruthMetadata(Connection conn) throws SQLException {
        // Compute is_pure_veg truthfully from available menu items when any menu items exist
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("UPDATE restaurants r SET r.is_pure_veg = ("
                    + "EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE) "
                    + "AND NOT EXISTS (SELECT 1 FROM menu_items m2 WHERE m2.restaurant_id = r.restaurant_id AND m2.is_available = TRUE AND m2.is_veg = FALSE)"
                    + ") WHERE EXISTS (SELECT 1 FROM menu_items m3 WHERE m3.restaurant_id = r.restaurant_id)");
            st.executeUpdate("UPDATE restaurants SET status = IF(is_approved = TRUE, 'APPROVED', 'PENDING') WHERE status IS NULL OR status = ''");
            st.executeUpdate("UPDATE restaurants SET area = SUBSTRING_INDEX(address, ',', -1) WHERE area IS NULL OR area = ''");
            st.executeUpdate("UPDATE users SET referral_code = CONCAT('CK', LPAD(user_id, 4, '0')) WHERE referral_code IS NULL OR referral_code = ''");
        }

        // Sync comma-separated cuisine_type into normalized restaurant_cuisines join table
        String sel = "SELECT restaurant_id, cuisine_type FROM restaurants";
        String ins = "INSERT IGNORE INTO restaurant_cuisines (restaurant_id, cuisine_name) VALUES (?, ?)";
        try (PreparedStatement psSel = conn.prepareStatement(sel);
             PreparedStatement psIns = conn.prepareStatement(ins);
             ResultSet rs = psSel.executeQuery()) {
            while (rs.next()) {
                int rid = rs.getInt("restaurant_id");
                String cStr = rs.getString("cuisine_type");
                if (cStr == null || cStr.isBlank()) continue;
                for (String part : cStr.split(",")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) {
                        psIns.setInt(1, rid);
                        psIns.setString(2, trimmed);
                        psIns.addBatch();
                    }
                }
            }
            psIns.executeBatch();
        }
    }

    private static void ensureIndexes(Connection conn) throws SQLException {
        ensureIndex(conn, "orders", "idx_orders_rest_date", "restaurant_id, created_at");
        ensureIndex(conn, "restaurants", "idx_rest_lat_lng", "latitude, longitude");
        ensureIndex(conn, "restaurants", "idx_rest_filter", "is_approved, is_pure_veg, is_open, city, rating, delivery_time_mins");
        ensureIndex(conn, "restaurants", "idx_rest_cost", "cost_for_two");
        ensureIndex(conn, "restaurant_cuisines", "idx_rc_cuisine", "cuisine_name, restaurant_id");
        ensureIndex(conn, "menu_items", "idx_mi_rest_diet", "restaurant_id, is_available, is_veg");
        ensureIndex(conn, "menu_items", "idx_mi_name", "name");
        ensureIndex(conn, "user_addresses", "idx_user_addr_default", "user_id, is_default");
        ensureIndex(conn, "user_favorites", "idx_fav_user", "user_id");
        ensureIndex(conn, "partner_dispatch_offers", "idx_offers_partner_status", "partner_id, status");
        ensureIndex(conn, "otp_challenges", "idx_otp_ident_created", "identifier, created_at");
        ensureIndex(conn, "delivery_locations", "idx_dl_order_time", "order_id, recorded_at");
        ensureIndex(conn, "notifications", "idx_notif_user_read", "user_id, is_read");
    }

    private static void ensureIndex(Connection conn, String table, String indexName, String columns) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getIndexInfo(conn.getCatalog(), null, table, false, false)) {
            while (rs.next()) {
                if (indexName.equalsIgnoreCase(rs.getString("INDEX_NAME"))) {
                    return;
                }
            }
        }
        try (Statement st = conn.createStatement()) {
            st.execute("CREATE INDEX " + indexName + " ON " + table + " (" + columns + ")");
        } catch (SQLException ignored) {
        }
    }

    private static void ensureColumn(Connection conn, String table, String column, String definition) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, table, column)) {
            if (!rs.next()) {
                try (Statement st = conn.createStatement()) {
                    st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
                }
            }
        }
    }

    private static void backfillRestaurantCoords(Connection conn) throws SQLException {
        String selectSql = "SELECT restaurant_id, latitude, longitude FROM restaurants";
        String updateSql = "UPDATE restaurants SET latitude = ?, longitude = ?, delivery_radius_km = COALESCE(NULLIF(delivery_radius_km, 0), 8.50) WHERE restaurant_id = ?";
        try (PreparedStatement sel = conn.prepareStatement(selectSql);
             PreparedStatement upd = conn.prepareStatement(updateSql);
             ResultSet rs = sel.executeQuery()) {
            while (rs.next()) {
                Double lat = rs.getObject("latitude") != null ? rs.getDouble("latitude") : null;
                Double lng = rs.getObject("longitude") != null ? rs.getDouble("longitude") : null;
                if (lat == null || lng == null || (lat == 0.0 && lng == 0.0)) {
                    int id = rs.getInt("restaurant_id");
                    double[] coords = LocationUtil.getRestaurantCoords(id);
                    upd.setDouble(1, coords[0]);
                    upd.setDouble(2, coords[1]);
                    upd.setInt(3, id);
                    upd.addBatch();
                }
            }
            upd.executeBatch();
        }
    }

    private static void backfillPartnerCoords(Connection conn) throws SQLException {
        String sel = "SELECT partner_id, current_city, current_lat, current_lng FROM delivery_partners";
        String upd = "UPDATE delivery_partners SET current_lat = ?, current_lng = ? WHERE partner_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sel);
             PreparedStatement psU = conn.prepareStatement(upd);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                if (rs.getObject("current_lat") == null || rs.getObject("current_lng") == null) {
                    int pid = rs.getInt("partner_id");
                    String city = rs.getString("current_city");
                    double[] hub = LocationUtil.resolveCityFallbackCoords(city, city);
                    double jitterLat = ((pid % 5) - 2) * 0.0025;
                    double jitterLng = ((pid % 3) - 1) * 0.0025;
                    psU.setDouble(1, hub[0] + jitterLat);
                    psU.setDouble(2, hub[1] + jitterLng);
                    psU.setInt(3, pid);
                    psU.addBatch();
                }
            }
            psU.executeBatch();
        }
    }

    private static void syncExistingAddressesToUserAddresses(Connection conn) throws SQLException {
        String sql = "SELECT address_id, user_id, label, street_address, landmark, city, state, postal_code, lat, lng, is_default FROM addresses";
        String updAddr = "UPDATE addresses SET lat = ?, lng = ? WHERE address_id = ? AND (lat IS NULL OR lng IS NULL)";
        String upsertUserAddr = "INSERT INTO user_addresses (address_id, user_id, label, line1, landmark, city, state, pincode, lat, lng, is_default) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE line1 = VALUES(line1), landmark = VALUES(landmark), city = VALUES(city), state = VALUES(state), "
                + "pincode = VALUES(pincode), lat = COALESCE(VALUES(lat), lat), lng = COALESCE(VALUES(lng), lng), is_default = VALUES(is_default)";
        try (PreparedStatement psSel = conn.prepareStatement(sql);
             PreparedStatement psUpdAddr = conn.prepareStatement(updAddr);
             PreparedStatement psUpsert = conn.prepareStatement(upsertUserAddr);
             ResultSet rs = psSel.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("address_id");
                String city = rs.getString("city");
                String landmark = rs.getString("landmark");
                String street = rs.getString("street_address");
                double[] resolved = LocationUtil.resolveCityFallbackCoords(landmark != null ? landmark : street, city);
                double lat = rs.getObject("lat") != null ? rs.getDouble("lat") : resolved[0];
                double lng = rs.getObject("lng") != null ? rs.getDouble("lng") : resolved[1];

                psUpdAddr.setDouble(1, lat);
                psUpdAddr.setDouble(2, lng);
                psUpdAddr.setInt(3, id);
                psUpdAddr.addBatch();

                String rawLabel = rs.getString("label");
                String normLabel = "Other";
                if ("Home".equalsIgnoreCase(rawLabel)) normLabel = "Home";
                else if ("Work".equalsIgnoreCase(rawLabel)) normLabel = "Work";

                psUpsert.setInt(1, id);
                psUpsert.setInt(2, rs.getInt("user_id"));
                psUpsert.setString(3, normLabel);
                psUpsert.setString(4, street);
                psUpsert.setString(5, landmark);
                psUpsert.setString(6, city != null ? city : "Bengaluru");
                psUpsert.setString(7, rs.getString("state") != null ? rs.getString("state") : "Karnataka");
                psUpsert.setString(8, rs.getString("postal_code"));
                psUpsert.setDouble(9, lat);
                psUpsert.setDouble(10, lng);
                psUpsert.setBoolean(11, rs.getBoolean("is_default"));
                psUpsert.addBatch();
            }
            psUpdAddr.executeBatch();
            psUpsert.executeBatch();
        }
    }

    private static void seedDefaultCoupons(Connection conn) throws SQLException {
        String sql = "INSERT IGNORE INTO coupons (code, discount_type, discount_value, min_order_amount, max_discount, description, is_active) VALUES (?, ?, ?, ?, ?, ?, TRUE)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "CRAVE100");
            ps.setString(2, "FLAT");
            ps.setDouble(3, 100.00);
            ps.setDouble(4, 399.00);
            ps.setDouble(5, 100.00);
            ps.setString(6, "Flat ₹100 off on orders above ₹399");
            ps.addBatch();

            ps.setString(1, "WELCOME50");
            ps.setString(2, "PERCENT");
            ps.setDouble(3, 25.00);
            ps.setDouble(4, 199.00);
            ps.setDouble(5, 125.00);
            ps.setString(6, "25% off up to ₹125 on orders above ₹199");
            ps.addBatch();

            ps.setString(1, "FREEDEL");
            ps.setString(2, "FREE_DELIVERY");
            ps.setDouble(3, 0.00);
            ps.setDouble(4, 0.00);
            ps.setDouble(5, 80.00);
            ps.setString(6, "Zero delivery fee on your order");
            ps.addBatch();

            ps.executeBatch();
        }
    }
}
