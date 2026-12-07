-- ============================================================================
-- Food Delivery Application - Complete MySQL 8.0 Database Schema
-- Phase 1: Foundation (All 14 Normalized Tables with Foreign Keys & Indexes)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS food_delivery_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE food_delivery_db;

-- ----------------------------------------------------------------------------
-- 1. users: Stores customers, restaurant owners, delivery partners, and admins
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    user_id       INT AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(150) NOT NULL UNIQUE,
    phone         VARCHAR(20)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          ENUM('CUSTOMER', 'RESTAURANT_OWNER', 'DELIVERY_PARTNER', 'ADMIN') NOT NULL DEFAULT 'CUSTOMER',
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- ----------------------------------------------------------------------------
-- 2. addresses: Legacy-compatible delivery addresses belonging to users
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS addresses (
    address_id     INT AUTO_INCREMENT PRIMARY KEY,
    user_id        INT            NOT NULL,
    label          VARCHAR(50)    NOT NULL DEFAULT 'Home',
    street_address VARCHAR(255)   NOT NULL,
    landmark       VARCHAR(150),
    city           VARCHAR(100)   NOT NULL,
    state          VARCHAR(100)   NOT NULL,
    postal_code    VARCHAR(20)    NOT NULL,
    lat            DECIMAL(10, 7) NULL,
    lng            DECIMAL(10, 7) NULL,
    is_default     BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_addresses_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE
);

-- ----------------------------------------------------------------------------
-- 2b. user_addresses: Canonical geocoded address book (Home/Work/Other)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_addresses (
    address_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id    INT                        NOT NULL,
    label      ENUM('Home','Work','Other') NOT NULL DEFAULT 'Home',
    line1      VARCHAR(255)               NOT NULL,
    landmark   VARCHAR(150),
    city       VARCHAR(100)               NOT NULL DEFAULT 'Bengaluru',
    state      VARCHAR(100)               NOT NULL DEFAULT 'Karnataka',
    pincode    VARCHAR(20)                NOT NULL,
    lat        DECIMAL(10, 7)             NULL,
    lng        DECIMAL(10, 7)             NULL,
    is_default BOOLEAN                    NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP                  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_addresses_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE
);

-- ----------------------------------------------------------------------------
-- 3. restaurants: Restaurant profiles, coordinates, delivery radius & status
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS restaurants (
    restaurant_id      INT AUTO_INCREMENT PRIMARY KEY,
    owner_id           INT           NULL,
    name               VARCHAR(150)  NOT NULL,
    description        TEXT,
    cuisine_type       VARCHAR(100)  NOT NULL,
    phone              VARCHAR(20)   NOT NULL,
    email              VARCHAR(150),
    address            VARCHAR(255)  NOT NULL,
    city               VARCHAR(100)  NOT NULL,
    latitude           DECIMAL(10,7) NULL,
    longitude          DECIMAL(10,7) NULL,
    delivery_radius_km DECIMAL(5, 2) NOT NULL DEFAULT 8.50,
    image_url          VARCHAR(255),
    rating             DECIMAL(3, 2) NOT NULL DEFAULT 0.00,
    delivery_time_mins INT           NOT NULL DEFAULT 30,
    min_order_amount   DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    is_open            BOOLEAN       NOT NULL DEFAULT TRUE,
    is_approved        BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_restaurants_owner
        FOREIGN KEY (owner_id) REFERENCES users(user_id)
        ON DELETE SET NULL
);

-- ----------------------------------------------------------------------------
-- 4. menu_categories: Categories per restaurant (e.g., Starters, Mains)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS menu_categories (
    category_id   INT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id INT          NOT NULL,
    name          VARCHAR(100) NOT NULL,
    display_order INT          NOT NULL DEFAULT 0,
    CONSTRAINT fk_categories_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id)
        ON DELETE CASCADE
);

-- ----------------------------------------------------------------------------
-- 5. menu_items: Individual dishes offered by a restaurant
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS menu_items (
    item_id       INT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id INT           NOT NULL,
    category_id   INT           NULL,
    name          VARCHAR(150)  NOT NULL,
    description   TEXT,
    price         DECIMAL(10,2) NOT NULL,
    is_veg        BOOLEAN       NOT NULL DEFAULT TRUE,
    is_available  BOOLEAN       NOT NULL DEFAULT TRUE,
    image_url     VARCHAR(255),
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_menu_items_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_menu_items_category
        FOREIGN KEY (category_id) REFERENCES menu_categories(category_id)
        ON DELETE SET NULL
);

-- ----------------------------------------------------------------------------
-- 6. carts: One active shopping cart per user
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS carts (
    cart_id       INT AUTO_INCREMENT PRIMARY KEY,
    user_id       INT       NOT NULL UNIQUE,
    restaurant_id INT       NULL,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_carts_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_carts_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id)
        ON DELETE SET NULL
);

-- ----------------------------------------------------------------------------
-- 7. cart_items: Food items currently inside a user's cart
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cart_items (
    cart_item_id INT AUTO_INCREMENT PRIMARY KEY,
    cart_id      INT NOT NULL,
    item_id      INT NOT NULL,
    quantity     INT NOT NULL DEFAULT 1,
    CONSTRAINT uq_cart_item UNIQUE (cart_id, item_id),
    CONSTRAINT chk_cart_qty CHECK (quantity > 0),
    CONSTRAINT fk_cart_items_cart
        FOREIGN KEY (cart_id) REFERENCES carts(cart_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_cart_items_menu_item
        FOREIGN KEY (item_id) REFERENCES menu_items(item_id)
        ON DELETE CASCADE
);

-- ----------------------------------------------------------------------------
-- 8. orders: Placed customer orders
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
    order_id             INT AUTO_INCREMENT PRIMARY KEY,
    user_id              INT           NOT NULL,
    restaurant_id        INT           NOT NULL,
    address_id           INT           NOT NULL,
    total_amount         DECIMAL(10,2) NOT NULL,
    delivery_fee         DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    tax_amount           DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    grand_total          DECIMAL(10,2) NOT NULL,
    order_status         ENUM('PLACED', 'CONFIRMED', 'PREPARING', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED')
                         NOT NULL DEFAULT 'PLACED',
    payment_status       ENUM('PENDING', 'PAID', 'FAILED', 'REFUNDED')
                         NOT NULL DEFAULT 'PENDING',
    special_instructions VARCHAR(255),
    created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_orders_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE RESTRICT,
    CONSTRAINT fk_orders_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id)
        ON DELETE RESTRICT,
    CONSTRAINT fk_orders_address
        FOREIGN KEY (address_id) REFERENCES addresses(address_id)
        ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 9. order_items: Line items frozen at order placement time
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_items (
    order_item_id INT AUTO_INCREMENT PRIMARY KEY,
    order_id      INT           NOT NULL,
    item_id       INT           NOT NULL,
    item_name     VARCHAR(150)  NOT NULL,
    unit_price    DECIMAL(10,2) NOT NULL,
    quantity      INT           NOT NULL,
    subtotal      DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_order_items_menu_item
        FOREIGN KEY (item_id) REFERENCES menu_items(item_id)
        ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 10. payments: Payment initiation, verification & status per order
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payments (
    payment_id      INT AUTO_INCREMENT PRIMARY KEY,
    order_id        INT           NOT NULL UNIQUE,
    user_id         INT           NOT NULL,
    payment_method  ENUM('COD', 'UPI', 'CARD', 'NETBANKING') NOT NULL,
    transaction_ref VARCHAR(100),
    amount          DECIMAL(10,2) NOT NULL,
    status          ENUM('INITIATED', 'SUCCESS', 'FAILED', 'REFUNDED') NOT NULL DEFAULT 'INITIATED',
    paid_at         TIMESTAMP     NULL,
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_payments_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_payments_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 11. delivery_partners: Registered delivery riders linked to users
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS delivery_partners (
    partner_id          INT AUTO_INCREMENT PRIMARY KEY,
    user_id             INT           NOT NULL UNIQUE,
    vehicle_type        VARCHAR(50)   NOT NULL,
    vehicle_number      VARCHAR(50)   NOT NULL,
    license_number      VARCHAR(50)   NOT NULL,
    current_city        VARCHAR(100)  NOT NULL,
    availability_status ENUM('AVAILABLE', 'BUSY', 'OFFLINE') NOT NULL DEFAULT 'OFFLINE',
    rating              DECIMAL(3, 2) NOT NULL DEFAULT 5.00,
    created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_delivery_partners_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE
);

-- ----------------------------------------------------------------------------
-- 12. delivery_assignments: Connects an order to an assigned delivery partner
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS delivery_assignments (
    assignment_id   INT AUTO_INCREMENT PRIMARY KEY,
    order_id        INT       NOT NULL UNIQUE,
    partner_id      INT       NOT NULL,
    assigned_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    picked_up_at    TIMESTAMP NULL,
    delivered_at    TIMESTAMP NULL,
    delivery_status ENUM('ASSIGNED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED', 'CANCELLED')
                    NOT NULL DEFAULT 'ASSIGNED',
    CONSTRAINT fk_assignments_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_assignments_partner
        FOREIGN KEY (partner_id) REFERENCES delivery_partners(partner_id)
        ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 13. reviews: Customer ratings & feedback for completed orders
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS reviews (
    review_id     INT AUTO_INCREMENT PRIMARY KEY,
    user_id       INT       NOT NULL,
    restaurant_id INT       NOT NULL,
    order_id      INT       NOT NULL UNIQUE,
    rating        TINYINT   NOT NULL,
    comment       TEXT,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_review_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT fk_reviews_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE RESTRICT,
    CONSTRAINT fk_reviews_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_reviews_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE
);

-- ----------------------------------------------------------------------------
-- 14. order_status_history: Audit trail for live order tracking
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_status_history (
    history_id         INT AUTO_INCREMENT PRIMARY KEY,
    order_id           INT          NOT NULL,
    status             VARCHAR(50)  NOT NULL,
    remarks            VARCHAR(255),
    changed_by_user_id INT          NULL,
    changed_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_history_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_history_user
        FOREIGN KEY (changed_by_user_id) REFERENCES users(user_id)
        ON DELETE SET NULL
);

-- Helpful indexes for frequent search & lookup queries
CREATE INDEX idx_restaurants_city_name ON restaurants(city, name);
CREATE INDEX idx_menu_items_restaurant ON menu_items(restaurant_id, is_available);
CREATE INDEX idx_orders_user ON orders(user_id, created_at);
CREATE INDEX idx_orders_status ON orders(order_status);
CREATE INDEX idx_history_order ON order_status_history(order_id, changed_at);
