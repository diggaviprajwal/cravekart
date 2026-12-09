package com.fooddelivery.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Idempotent MySQL 8 schema upgrader executed at application startup.
 * Bulk-loads INFORMATION_SCHEMA in 3 queries instead of 100+ per-column/index round-trips
 * so cloud boots (Render + Aiven SSL) complete in under ~1.5 seconds.
 */
public final class SchemaMigrationListener {

    private SchemaMigrationListener() {
    }

    private static final class SchemaSnapshot {
        final Set<String> tables = new HashSet<>();
        final Map<String, Map<String, ColumnMeta>> columns = new HashMap<>();
        final Map<String, Set<String>> indexes = new HashMap<>();

        boolean hasTable(String table) {
            return tables.contains(table.toLowerCase(Locale.ROOT));
        }

        boolean hasColumn(String table, String col) {
            Map<String, ColumnMeta> cols = columns.get(table.toLowerCase(Locale.ROOT));
            return cols != null && cols.containsKey(col.toLowerCase(Locale.ROOT));
        }

        ColumnMeta getColumn(String table, String col) {
            Map<String, ColumnMeta> cols = columns.get(table.toLowerCase(Locale.ROOT));
            return cols != null ? cols.get(col.toLowerCase(Locale.ROOT)) : null;
        }

        boolean hasIndex(String table, String idx) {
            Set<String> idxs = indexes.get(table.toLowerCase(Locale.ROOT));
            return idxs != null && idxs.contains(idx.toLowerCase(Locale.ROOT));
        }
    }

    private static final class ColumnMeta {
        final boolean nullable;
        final String columnType;

        ColumnMeta(boolean nullable, String columnType) {
            this.nullable = nullable;
            this.columnType = columnType != null ? columnType.toLowerCase(Locale.ROOT) : "";
        }
    }

    public static void runAll() {
        try (Connection conn = DBConnection.getConnection()) {
            SchemaSnapshot snap = loadSnapshot(conn);

            // Geo & Delivery Radius
            ensureColumn(conn, snap, "addresses", "lat", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "addresses", "lng", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "addresses", "is_archived", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "restaurants", "latitude", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "restaurants", "longitude", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "restaurants", "delivery_radius_km", "DECIMAL(5,2) NOT NULL DEFAULT 8.50");

            // Phase 1 Truthful Restaurant & Menu Metadata
            ensureColumn(conn, snap, "restaurants", "is_pure_veg", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "restaurants", "rating_count", "INT NOT NULL DEFAULT 120");
            ensureColumn(conn, snap, "restaurants", "cost_for_two", "DECIMAL(10,2) NOT NULL DEFAULT 350.00");
            ensureColumn(conn, snap, "restaurants", "area", "VARCHAR(120) NULL");
            ensureColumn(conn, snap, "restaurants", "opening_time", "VARCHAR(10) NOT NULL DEFAULT '08:00'");
            ensureColumn(conn, snap, "restaurants", "closing_time", "VARCHAR(10) NOT NULL DEFAULT '23:30'");
            ensureColumn(conn, snap, "restaurants", "is_promoted", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "restaurants", "offer_text", "VARCHAR(80) NULL");
            ensureColumn(conn, snap, "restaurants", "fssai_no", "VARCHAR(32) NULL");
            ensureColumn(conn, snap, "restaurants", "status", "VARCHAR(20) NOT NULL DEFAULT 'APPROVED'");

            ensureColumn(conn, snap, "menu_items", "is_egg", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "menu_items", "is_vegan", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "menu_items", "is_jain", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "menu_items", "cuisine_tag", "VARCHAR(60) NULL");
            ensureColumn(conn, snap, "menu_items", "is_bestseller", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "menu_items", "spice_level", "VARCHAR(16) NOT NULL DEFAULT 'MEDIUM'");
            ensureColumn(conn, snap, "menu_items", "calories", "INT NOT NULL DEFAULT 380");

            // Orders & Live Tracking Coordinates
            ensureColumn(conn, snap, "orders", "delivery_otp", "VARCHAR(8) NULL");
            ensureColumn(conn, snap, "orders", "share_token", "VARCHAR(64) NULL");
            ensureColumn(conn, snap, "orders", "share_expires_at", "TIMESTAMP NULL");
            ensureColumn(conn, snap, "orders", "sos_triggered", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "orders", "discount_amount", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");
            ensureColumn(conn, snap, "orders", "platform_fee", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");
            ensureColumn(conn, snap, "orders", "tip_amount", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");
            ensureColumn(conn, snap, "orders", "delivery_lat", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "orders", "delivery_lng", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "orders", "order_mode", "VARCHAR(16) NOT NULL DEFAULT 'DELIVERY'");
            ensureColumn(conn, snap, "orders", "scheduled_for", "TIMESTAMP NULL");

            // Users Auth & Loyalty Columns
            ColumnMeta phoneMeta = snap.getColumn("users", "phone");
            if (phoneMeta != null && !phoneMeta.nullable) {
                try (Statement st = conn.createStatement()) {
                    st.executeUpdate("ALTER TABLE users MODIFY COLUMN phone VARCHAR(20) NULL");
                } catch (SQLException ignored) {}
            }
            ensureColumn(conn, snap, "users", "email_verified", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "users", "phone_verified", "BOOLEAN NOT NULL DEFAULT FALSE");
            ensureColumn(conn, snap, "users", "auth_provider", "VARCHAR(24) NOT NULL DEFAULT 'LOCAL'");
            ensureColumn(conn, snap, "users", "google_sub", "VARCHAR(128) NULL");
            ensureColumn(conn, snap, "users", "referral_code", "VARCHAR(24) NULL");
            ensureColumn(conn, snap, "users", "xp_points", "INT NOT NULL DEFAULT 120");
            ensureColumn(conn, snap, "users", "wallet_balance", "DECIMAL(10,2) NOT NULL DEFAULT 0.00");

            // Delivery Partners GPS & Onboarding
            ensureColumn(conn, snap, "delivery_partners", "current_lat", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "delivery_partners", "current_lng", "DECIMAL(10,7) NULL");
            ensureColumn(conn, snap, "delivery_partners", "last_seen_at", "TIMESTAMP NULL");
            ensureColumn(conn, snap, "delivery_partners", "approval_status", "VARCHAR(20) NOT NULL DEFAULT 'APPROVED'");
            ensureColumn(conn, snap, "delivery_partners", "payout_upi", "VARCHAR(80) NULL");
            ensureColumn(conn, snap, "delivery_partners", "zone_name", "VARCHAR(80) NULL");

            // Customizations & Multi-Rating Photo Reviews
            ensureColumn(conn, snap, "cart_items", "customizations", "VARCHAR(255) NULL");
            ensureColumn(conn, snap, "order_items", "customizations", "VARCHAR(255) NULL");
            ensureColumn(conn, snap, "reviews", "food_rating", "TINYINT NULL");
            ensureColumn(conn, snap, "reviews", "rider_rating", "TINYINT NULL");
            ensureColumn(conn, snap, "reviews", "photo_url", "MEDIUMTEXT NULL");

            ensureTable(conn, snap, "restaurant_cuisines", "CREATE TABLE IF NOT EXISTS restaurant_cuisines ("
                    + "restaurant_id INT NOT NULL,"
                    + "cuisine_name VARCHAR(64) NOT NULL,"
                    + "PRIMARY KEY (restaurant_id, cuisine_name),"
                    + "CONSTRAINT fk_rc_rest FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE"
                    + ")");

            ensureTable(conn, snap, "group_carts", "CREATE TABLE IF NOT EXISTS group_carts ("
                    + "group_code VARCHAR(16) PRIMARY KEY,"
                    + "host_user_id INT NOT NULL,"
                    + "restaurant_id INT NOT NULL,"
                    + "status ENUM('OPEN','MERGED') NOT NULL DEFAULT 'OPEN',"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "CONSTRAINT fk_gc_host FOREIGN KEY (host_user_id) REFERENCES users(user_id) ON DELETE CASCADE,"
                    + "CONSTRAINT fk_gc_rest FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE"
                    + ")");

            ensureTable(conn, snap, "group_cart_items", "CREATE TABLE IF NOT EXISTS group_cart_items ("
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

            ColumnMeta orderStatusMeta = snap.getColumn("orders", "order_status");
            if (orderStatusMeta != null && (!orderStatusMeta.columnType.contains("'nearby'") || !orderStatusMeta.columnType.contains("'failed'"))) {
                try (Statement st = conn.createStatement()) {
                    st.execute("ALTER TABLE orders MODIFY COLUMN order_status "
                            + "ENUM('PLACED','CONFIRMED','PREPARING','READY','PICKED_UP','OUT_FOR_DELIVERY','NEARBY','DELIVERED','CANCELLED','FAILED') "
                            + "NOT NULL DEFAULT 'PLACED'");
                }
            }

            ColumnMeta delivStatusMeta = snap.getColumn("delivery_assignments", "delivery_status");
            if (delivStatusMeta != null && (!delivStatusMeta.columnType.contains("'offered'") || !delivStatusMeta.columnType.contains("'declined'"))) {
                try (Statement st = conn.createStatement()) {
                    st.execute("ALTER TABLE delivery_assignments MODIFY COLUMN delivery_status "
                            + "ENUM('OFFERED','ASSIGNED','ARRIVED_RESTAURANT','PICKED_UP','IN_TRANSIT','NEARBY','DELIVERED','CANCELLED','DECLINED') "
                            + "NOT NULL DEFAULT 'ASSIGNED'");
                }
            }

            ensureTable(conn, snap, "user_addresses", "CREATE TABLE IF NOT EXISTS user_addresses ("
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
            ensureColumn(conn, snap, "user_addresses", "accuracy_m", "INT NULL");
            ensureColumn(conn, snap, "user_addresses", "is_archived", "BOOLEAN NOT NULL DEFAULT FALSE");

            ensureTable(conn, snap, "partner_dispatch_offers", "CREATE TABLE IF NOT EXISTS partner_dispatch_offers ("
                    + "offer_id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "order_id INT NOT NULL,"
                    + "partner_id INT NOT NULL,"
                    + "status ENUM('PENDING','ACCEPTED','DECLINED','EXPIRED') NOT NULL DEFAULT 'PENDING',"
                    + "expires_at TIMESTAMP NOT NULL,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "CONSTRAINT fk_offer_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,"
                    + "CONSTRAINT fk_offer_partner FOREIGN KEY (partner_id) REFERENCES delivery_partners(partner_id) ON DELETE CASCADE"
                    + ")");

            ensureTable(conn, snap, "user_favorites", "CREATE TABLE IF NOT EXISTS user_favorites ("
                    + "user_id INT NOT NULL,"
                    + "restaurant_id INT NOT NULL,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "PRIMARY KEY (user_id, restaurant_id),"
                    + "CONSTRAINT fk_fav_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,"
                    + "CONSTRAINT fk_fav_rest FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE"
                    + ")");

            ensureTable(conn, snap, "coupons", "CREATE TABLE IF NOT EXISTS coupons ("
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

            ensureTable(conn, snap, "otp_challenges", "CREATE TABLE IF NOT EXISTS otp_challenges ("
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

            ensureTable(conn, snap, "password_reset_tokens", "CREATE TABLE IF NOT EXISTS password_reset_tokens ("
                    + "token_id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "user_id INT NOT NULL,"
                    + "token_hash VARCHAR(128) NOT NULL UNIQUE,"
                    + "expires_at TIMESTAMP NOT NULL,"
                    + "used BOOLEAN NOT NULL DEFAULT FALSE,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                    + ")");

            ensureTable(conn, snap, "user_login_history", "CREATE TABLE IF NOT EXISTS user_login_history ("
                    + "login_id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "user_id INT NULL,"
                    + "identifier VARCHAR(120),"
                    + "auth_method VARCHAR(32) NOT NULL,"
                    + "ip_address VARCHAR(64),"
                    + "user_agent VARCHAR(255),"
                    + "success BOOLEAN NOT NULL DEFAULT TRUE,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                    + ")");

            ensureTable(conn, snap, "delivery_locations", "CREATE TABLE IF NOT EXISTS delivery_locations ("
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

            ensureTable(conn, snap, "notifications", "CREATE TABLE IF NOT EXISTS notifications ("
                    + "notif_id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "user_id INT NOT NULL,"
                    + "title VARCHAR(140) NOT NULL,"
                    + "message VARCHAR(400) NOT NULL,"
                    + "link_url VARCHAR(255),"
                    + "is_read BOOLEAN NOT NULL DEFAULT FALSE,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                    + ")");

            ensureTable(conn, snap, "support_tickets", "CREATE TABLE IF NOT EXISTS support_tickets ("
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

            ensureTable(conn, snap, "audit_logs", "CREATE TABLE IF NOT EXISTS audit_logs ("
                    + "log_id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                    + "actor_user_id INT NULL,"
                    + "action VARCHAR(64) NOT NULL,"
                    + "target_type VARCHAR(48),"
                    + "target_id VARCHAR(64),"
                    + "details VARCHAR(512),"
                    + "ip_address VARCHAR(64),"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                    + ")");

            backfillRestaurantCoords(conn);
            backfillRestaurantTruthMetadata(conn);
            backfillPartnerCoords(conn);
            syncExistingAddressesToUserAddresses(conn);
            seedDefaultCoupons(conn);
            ensureIndexes(conn, snap);
        } catch (Exception ex) {
            System.err.println("[CraveKart SchemaMigration] Warning: " + ex.getMessage());
        }
    }

    private static SchemaSnapshot loadSnapshot(Connection conn) throws SQLException {
        SchemaSnapshot snap = new SchemaSnapshot();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = DATABASE()");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                snap.tables.add(rs.getString(1).toLowerCase(Locale.ROOT));
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TABLE_NAME, COLUMN_NAME, IS_NULLABLE, COLUMN_TYPE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE()");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String t = rs.getString(1).toLowerCase(Locale.ROOT);
                String c = rs.getString(2).toLowerCase(Locale.ROOT);
                boolean nullable = "YES".equalsIgnoreCase(rs.getString(3));
                String cType = rs.getString(4);
                snap.columns.computeIfAbsent(t, k -> new HashMap<>()).put(c, new ColumnMeta(nullable, cType));
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TABLE_NAME, INDEX_NAME FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE()");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String t = rs.getString(1).toLowerCase(Locale.ROOT);
                String idx = rs.getString(2).toLowerCase(Locale.ROOT);
                snap.indexes.computeIfAbsent(t, k -> new HashSet<>()).add(idx);
            }
        }
        return snap;
    }

    private static void ensureTable(Connection conn, SchemaSnapshot snap, String table, String createSql) throws SQLException {
        if (!snap.hasTable(table)) {
            try (Statement st = conn.createStatement()) {
                st.execute(createSql);
            }
            snap.tables.add(table.toLowerCase(Locale.ROOT));
        }
    }

    private static void ensureColumn(Connection conn, SchemaSnapshot snap, String table, String column, String definition) throws SQLException {
        if (!snap.hasColumn(table, column)) {
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
            }
            snap.columns.computeIfAbsent(table.toLowerCase(Locale.ROOT), k -> new HashMap<>())
                    .put(column.toLowerCase(Locale.ROOT), new ColumnMeta(true, definition));
        }
    }

    private static void ensureIndexes(Connection conn, SchemaSnapshot snap) throws SQLException {
        ensureIndex(conn, snap, "orders", "idx_orders_rest_date", "restaurant_id, created_at");
        ensureIndex(conn, snap, "restaurants", "idx_rest_lat_lng", "latitude, longitude");
        ensureIndex(conn, snap, "restaurants", "idx_rest_filter", "is_approved, is_pure_veg, is_open, city, rating, delivery_time_mins");
        ensureIndex(conn, snap, "restaurants", "idx_rest_cost", "cost_for_two");
        ensureIndex(conn, snap, "restaurant_cuisines", "idx_rc_cuisine", "cuisine_name, restaurant_id");
        ensureIndex(conn, snap, "menu_items", "idx_mi_rest_diet", "restaurant_id, is_available, is_veg");
        ensureIndex(conn, snap, "menu_items", "idx_mi_name", "name");
        ensureIndex(conn, snap, "user_addresses", "idx_user_addr_default", "user_id, is_default");
        ensureIndex(conn, snap, "user_favorites", "idx_fav_user", "user_id");
        ensureIndex(conn, snap, "partner_dispatch_offers", "idx_offers_partner_status", "partner_id, status");
        ensureIndex(conn, snap, "otp_challenges", "idx_otp_ident_created", "identifier, created_at");
        ensureIndex(conn, snap, "delivery_locations", "idx_dl_order_time", "order_id, recorded_at");
        ensureIndex(conn, snap, "notifications", "idx_notif_user_read", "user_id, is_read");
    }

    private static void ensureIndex(Connection conn, SchemaSnapshot snap, String table, String indexName, String columns) throws SQLException {
        if (!snap.hasIndex(table, indexName)) {
            try (Statement st = conn.createStatement()) {
                st.execute("CREATE INDEX " + indexName + " ON " + table + " (" + columns + ")");
            } catch (SQLException ignored) {
            }
            snap.indexes.computeIfAbsent(table.toLowerCase(Locale.ROOT), k -> new HashSet<>())
                    .add(indexName.toLowerCase(Locale.ROOT));
        }
    }

    private static void backfillRestaurantTruthMetadata(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            // Skip full backfill if area, referral codes, and cuisines are already populated
            try (ResultSet rs = st.executeQuery(
                    "SELECT (SELECT COUNT(*) FROM restaurants WHERE area IS NULL OR area = '') AS missing_area,"
                            + "(SELECT COUNT(*) FROM users WHERE referral_code IS NULL OR referral_code = '') AS missing_ref,"
                            + "(SELECT COUNT(*) FROM restaurant_cuisines) AS rc_cnt,"
                            + "(SELECT COUNT(*) FROM restaurants) AS rest_cnt")) {
                if (rs.next() && rs.getInt("missing_area") == 0
                        && rs.getInt("missing_ref") == 0
                        && rs.getInt("rc_cnt") >= rs.getInt("rest_cnt")) {
                    return;
                }
            }

            st.executeUpdate("UPDATE restaurants r SET r.is_pure_veg = ("
                    + "EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = r.restaurant_id AND m.is_available = TRUE) "
                    + "AND NOT EXISTS (SELECT 1 FROM menu_items m2 WHERE m2.restaurant_id = r.restaurant_id AND m2.is_available = TRUE AND m2.is_veg = FALSE)"
                    + ") WHERE EXISTS (SELECT 1 FROM menu_items m3 WHERE m3.restaurant_id = r.restaurant_id)");
            st.executeUpdate("UPDATE restaurants SET status = IF(is_approved = TRUE, 'APPROVED', 'PENDING') WHERE status IS NULL OR status = ''");
            st.executeUpdate("UPDATE restaurants SET area = SUBSTRING_INDEX(address, ',', -1) WHERE area IS NULL OR area = ''");
            st.executeUpdate("UPDATE users SET referral_code = CONCAT('CK', LPAD(user_id, 4, '0')) WHERE referral_code IS NULL OR referral_code = ''");
        }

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

    private static void backfillRestaurantCoords(Connection conn) throws SQLException {
        String selectSql = "SELECT restaurant_id FROM restaurants WHERE latitude IS NULL OR longitude IS NULL OR (latitude = 0 AND longitude = 0)";
        String updateSql = "UPDATE restaurants SET latitude = ?, longitude = ?, delivery_radius_km = COALESCE(NULLIF(delivery_radius_km, 0), 8.50) WHERE restaurant_id = ?";
        try (PreparedStatement sel = conn.prepareStatement(selectSql);
             PreparedStatement upd = conn.prepareStatement(updateSql);
             ResultSet rs = sel.executeQuery()) {
            boolean any = false;
            while (rs.next()) {
                int id = rs.getInt("restaurant_id");
                double[] coords = LocationUtil.getRestaurantCoords(id);
                upd.setDouble(1, coords[0]);
                upd.setDouble(2, coords[1]);
                upd.setInt(3, id);
                upd.addBatch();
                any = true;
            }
            if (any) {
                upd.executeBatch();
            }
        }
    }

    private static void backfillPartnerCoords(Connection conn) throws SQLException {
        String sel = "SELECT partner_id, current_city FROM delivery_partners WHERE current_lat IS NULL OR current_lng IS NULL";
        String upd = "UPDATE delivery_partners SET current_lat = ?, current_lng = ? WHERE partner_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sel);
             PreparedStatement psU = conn.prepareStatement(upd);
             ResultSet rs = ps.executeQuery()) {
            boolean any = false;
            while (rs.next()) {
                int pid = rs.getInt("partner_id");
                String city = rs.getString("current_city");
                double[] hub = LocationUtil.resolveCityFallbackCoords(city, city);
                double jitterLat = ((pid % 5) - 2) * 0.0025;
                double jitterLng = ((pid % 3) - 1) * 0.0025;
                psU.setDouble(1, hub[0] + jitterLat);
                psU.setDouble(2, hub[1] + jitterLng);
                psU.setInt(3, pid);
                psU.addBatch();
                any = true;
            }
            if (any) {
                psU.executeBatch();
            }
        }
    }

    private static void syncExistingAddressesToUserAddresses(Connection conn) throws SQLException {
        String sql = "SELECT a.address_id, a.user_id, a.label, a.street_address, a.landmark, a.city, a.state, a.postal_code, a.lat, a.lng, a.is_default "
                + "FROM addresses a LEFT JOIN user_addresses ua ON ua.address_id = a.address_id "
                + "WHERE a.lat IS NULL OR a.lng IS NULL OR ua.address_id IS NULL";
        String updAddr = "UPDATE addresses SET lat = ?, lng = ? WHERE address_id = ? AND (lat IS NULL OR lng IS NULL)";
        String upsertUserAddr = "INSERT INTO user_addresses (address_id, user_id, label, line1, landmark, city, state, pincode, lat, lng, is_default) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE line1 = VALUES(line1), landmark = VALUES(landmark), city = VALUES(city), state = VALUES(state), "
                + "pincode = VALUES(pincode), lat = COALESCE(VALUES(lat), lat), lng = COALESCE(VALUES(lng), lng), is_default = VALUES(is_default)";
        try (PreparedStatement psSel = conn.prepareStatement(sql);
             PreparedStatement psUpdAddr = conn.prepareStatement(updAddr);
             PreparedStatement psUpsert = conn.prepareStatement(upsertUserAddr);
             ResultSet rs = psSel.executeQuery()) {
            boolean anyUpd = false;
            boolean anyUpsert = false;
            while (rs.next()) {
                int id = rs.getInt("address_id");
                String city = rs.getString("city");
                String landmark = rs.getString("landmark");
                String street = rs.getString("street_address");
                double[] resolved = LocationUtil.resolveCityFallbackCoords(landmark != null ? landmark : street, city);
                boolean hadCoords = rs.getObject("lat") != null && rs.getObject("lng") != null;
                double lat = rs.getObject("lat") != null ? rs.getDouble("lat") : resolved[0];
                double lng = rs.getObject("lng") != null ? rs.getDouble("lng") : resolved[1];

                if (!hadCoords) {
                    psUpdAddr.setDouble(1, lat);
                    psUpdAddr.setDouble(2, lng);
                    psUpdAddr.setInt(3, id);
                    psUpdAddr.addBatch();
                    anyUpd = true;
                }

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
                anyUpsert = true;
            }
            if (anyUpd) psUpdAddr.executeBatch();
            if (anyUpsert) psUpsert.executeBatch();
        }
    }

    private static void seedDefaultCoupons(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM coupons")) {
            if (rs.next() && rs.getInt(1) >= 3) {
                return;
            }
        }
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
