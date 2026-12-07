-- ============================================================================
-- CraveWave (Swiggy BTM Layout, Bengaluru) - 24 Real BTM Restaurants & 72 Dishes
-- Password for all demo accounts is: demo123
-- ============================================================================

USE defaultdb;

-- 1. Demo Users
INSERT INTO users (user_id, full_name, email, phone, password_hash, role, is_active) VALUES
(1, 'Aarav Sharma',    'customer@cravewave.com', '+91 9876543210', '743053a1a7038bd187024bfeeeeb91a70a1fb1f9d026e9021728269432a992c7', 'CUSTOMER',         TRUE),
(2, 'Priya Menon',     'owner@cravewave.com',    '+91 9876500001', '743053a1a7038bd187024bfeeeeb91a70a1fb1f9d026e9021728269432a992c7', 'RESTAURANT_OWNER', TRUE),
(3, 'Vikram Rathore',  'rider@cravewave.com',    '+91 9876511112', '743053a1a7038bd187024bfeeeeb91a70a1fb1f9d026e9021728269432a992c7', 'DELIVERY_PARTNER', TRUE),
(4, 'Rohan Verma',     'rider2@cravewave.com',   '+91 9876522223', '743053a1a7038bd187024bfeeeeb91a70a1fb1f9d026e9021728269432a992c7', 'DELIVERY_PARTNER', TRUE),
(5, 'CraveWave Admin', 'admin@cravewave.com',    '+91 9999900000', '743053a1a7038bd187024bfeeeeb91a70a1fb1f9d026e9021728269432a992c7', 'ADMIN',            TRUE)
AS new_u
ON DUPLICATE KEY UPDATE full_name = new_u.full_name;

-- 2. BTM Layout Delivery Addresses
INSERT INTO addresses (address_id, user_id, label, street_address, landmark, city, state, postal_code, is_default) VALUES
(1, 1, 'Home', 'Flat 304, Sai Residency, 16th Main Rd, BTM 2nd Stage', 'Near Udupi Garden Signal', 'Bengaluru', 'Karnataka', '560076', TRUE),
(2, 1, 'Work', '4th Floor, Novel Tech Park, Kudlu Gate, Hosur Rd', 'Near BTM Water Tank', 'Bengaluru', 'Karnataka', '560068', FALSE)
AS new_a
ON DUPLICATE KEY UPDATE street_address = new_a.street_address, landmark = new_a.landmark, postal_code = new_a.postal_code;

-- 3. Delivery Partners
INSERT INTO delivery_partners (partner_id, user_id, vehicle_type, vehicle_number, license_number, current_city, availability_status, rating) VALUES
(1, 3, 'Electric Scooter', 'KA-01-EV-4820', 'DL-KA-2023-8891', 'Bengaluru', 'AVAILABLE', 4.92),
(2, 4, 'Motorcycle',       'KA-05-MJ-9102', 'DL-KA-2022-4410', 'Bengaluru', 'AVAILABLE', 4.85)
AS new_dp
ON DUPLICATE KEY UPDATE availability_status = new_dp.availability_status;

-- 4. 24 Real BTM Layout, Bangalore Restaurants
INSERT INTO restaurants (restaurant_id, owner_id, name, description, cuisine_type, phone, email, address, city, image_url, rating, delivery_time_mins, min_order_amount, is_open, is_approved) VALUES
(1,  2, 'McDonald''s',                                   'Iconic crispy McChicken, McAloo Tikki burgers, golden fries & McCafe cold coffee.',          'Burgers, Beverages, Cafe, Desserts',          '+91 8041234001', 'mcd@cravewave.com',       '100ft Ring Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80', 4.20, 17, 149.00, TRUE, TRUE),
(2,  2, 'Andhra Gunpowder',                              'Fiery Andhra dum biryani, Guntur chilli chicken, gongura meals & pappu specials.',            'Andhra, Biryani, South Indian',               '+91 8041234002', 'andhra@cravewave.com',    '16th Main Rd, BTM Layout',        'Bengaluru', 'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80', 4.30, 22, 199.00, TRUE, TRUE),
(3,  2, 'Faasos - Wraps, Rolls & Shawarma',              'Signature flaky paratha wraps, smoky chicken shawarma rolls & loaded rice bowls.',           'Wraps, Rolls, Shawarma, Rice Bowls',          '+91 8041234003', 'faasos@cravewave.com',    '29th Main Rd, BTM 1st Stage',     'Bengaluru', 'https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=800&q=80', 3.90, 21, 149.00, TRUE, TRUE),
(4,  2, 'Bakingo',                                       'Freshly baked Belgian truffle cakes, jar desserts, brownies & celebration pastries.',         'Bakery, Desserts, Beverages, Snacks',         '+91 8041234004', 'bakingo@cravewave.com',   '7th Cross, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80', 4.60, 18, 199.00, TRUE, TRUE),
(5,  2, 'Theobroma',                                     'Artisanal overload brownies, dense chocolate pastries, croissants & freshly brewed coffee.',  'Bakery, Desserts, Beverages',                 '+91 8041234005', 'theobroma@cravewave.com', 'Outer Ring Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1565958011703-44f9829ba187?auto=format&fit=crop&w=800&q=80', 4.50, 13, 179.00, TRUE, TRUE),
(6,  2, 'The Belgian Waffle Co.',                        'Warm crispy Belgian waffles slathered in Nutella, triple chocolate & Biscoff spread.',         'Waffle, Desserts, Ice Cream',                 '+91 8041234006', 'waffle@cravewave.com',    '16th Main Rd, BTM 2nd Stage',     'Bengaluru', 'https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80', 4.40, 17, 149.00, TRUE, TRUE),
(7,  2, 'Domino''s Pizza',                               'Hot hand-tossed cheese burst pizzas, stuffed garlic bread & molten choco lava cakes.',        'Pizzas, Italian, Pastas, Desserts',           '+91 8041234007', 'dominos@cravewave.com',   'Udupi Garden Rd, BTM Layout',     'Bengaluru', 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80', 4.40, 18, 199.00, TRUE, TRUE),
(8,  2, 'La Pino''z Pizza',                              'Giant 7-cheese slices, peri-peri veg pizzas, creamy pastas & cheesy garlic bread.',           'Pizzas, Pastas, Italian, Beverages',          '+91 8041234008', 'lapinoz@cravewave.com',   'Water Tank Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80', 4.10, 22, 179.00, TRUE, TRUE),
(9,  2, 'Pizza Hut',                                     'Pan-crust tandoori paneer pizzas, supreme meat lovers & classic cheesy pasta bowls.',         'Pizzas, Italian',                             '+91 8041234009', 'pizzahut@cravewave.com',  '100ft Ring Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80', 4.30, 23, 199.00, TRUE, TRUE),
(10, 2, 'KFC',                                           'Hot & crispy fried chicken buckets, smoky Zinger burgers, popcorn chicken & rice bowls.',     'Burgers, Fast Food, Rolls & Wraps',           '+91 8041234010', 'kfc@cravewave.com',       '29th Main, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1562967914-608f82629710?auto=format&fit=crop&w=800&q=80', 4.10, 18, 179.00, TRUE, TRUE),
(11, 2, 'A2B - Adyar Ananda Bhavan',                     'Pure ghee masala dosa, mini tiffin combos, South Indian meals & traditional Mysore Pak.',     'South Indian, Sweets, Chinese',               '+91 8041234011', 'a2b@cravewave.com',       '16th Main Rd, BTM Layout',        'Bengaluru', 'https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=800&q=80', 4.40, 26, 99.00,  TRUE, TRUE),
(12, 2, 'Subway',                                        'Freshly toasted 6-inch & footlong subs, protein salads, wraps & oatmeal cookies.',            'Sandwich, Salads, Wrap, Healthy Food',        '+91 8041234012', 'subway@cravewave.com',    'Outer Ring Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80', 4.10, 17, 149.00, TRUE, TRUE),
(13, 2, 'Beijing Bites',                                 'Wok-tossed Hakka noodles, chilli chicken dry, Thai green curry & Schezwan fried rice.',       'Chinese, Thai, Asian',                        '+91 8041234013', 'beijing@cravewave.com',   'Water Tank Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80', 4.20, 22, 179.00, TRUE, TRUE),
(14, 2, 'Burger King',                                   'Flame-grilled Crispy Whoppers, peri-peri fries, BK veggie burgers & thick chocolate shakes.',  'Burgers, American',                           '+91 8041234014', 'bk@cravewave.com',        '100ft Ring Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80', 4.10, 19, 149.00, TRUE, TRUE),
(15, 2, 'Wow! Momo',                                     'Steamed Darjeeling momos, crispy pan-fried Schezwan momos, Moburgs & Himalayan thukpa.',      'Momos, Chinese, Fast Food, Asian',            '+91 8041234015', 'wowmomo@cravewave.com',   '16th Main Rd, BTM Layout',        'Bengaluru', 'https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80', 3.90, 26, 129.00, TRUE, TRUE),
(16, 2, 'ZAZA Mughal Biryani',                           'Royal Awadhi & Hyderabadi dum biryani cooked with saffron, caramelized onions & kebabs.',     'Biryani, North Indian, Awadhi',               '+91 8041234016', 'zaza@cravewave.com',      '1st Stage, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80', 4.50, 15, 199.00, TRUE, TRUE),
(17, 2, 'Frozen Bottle - Milkshakes & Desserts',         'Signature thick Oreo kit-kat shakes, Belgium dark chocolate jars & ice cream sundaes.',       'Beverages, Ice Cream, Desserts',              '+91 8041234017', 'frozen@cravewave.com',    '2nd Stage, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80', 4.20, 26, 149.00, TRUE, TRUE),
(18, 2, 'WeFit - Protein Bowls, Salads & Sandwiches',    'High-protein grilled chicken bowls, keto avocado salads & wholesome multi-grain sandwiches.', 'Healthy Food, Salads, Keto, Snacks',          '+91 8041234018', 'wefit@cravewave.com',     '2nd Stage, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80', 4.80, 22, 169.00, TRUE, TRUE),
(19, 2, 'Mani''s Dum Biryani',                           'Authentic Bengaluru-style Donne & Hyderabadi dum biryanis, pepper chicken & kebabs.',         'Andhra, Biryani, North Indian',               '+91 8041234019', 'manis@cravewave.com',     '29th Main, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80', 4.40, 18, 199.00, TRUE, TRUE),
(20, 2, 'Polar Bear',                                    'BTM''s beloved Death By Chocolate (DBC) sundae, Mangalore Gudbud & Belgian scoops.',           'Ice Cream, Desserts',                         '+91 8041234020', 'polar@cravewave.com',     '16th Main Rd, BTM Layout',        'Bengaluru', 'https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80', 4.30, 13, 129.00, TRUE, TRUE),
(21, 2, 'Sharief Bhai Biryani',                          'Dakhni mutton & chicken dum biryani, Bheja fry, charcoal seekh kebabs & pathar ka gosht.',   'Biryani, Shawarma, Kebabs, Mughlai',          '+91 8041234021', 'sharief@cravewave.com',   'Outer Ring Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1599487488170-d11ec9c172f0?auto=format&fit=crop&w=800&q=80', 4.10, 22, 219.00, TRUE, TRUE),
(22, 2, 'NH1 Bowls - Highway To North',                  'Slow-simmered Dal Makhani bowls, Amritsari chole rice, butter chicken & kulcha combos.',      'North Indian, Punjabi, Home Food',            '+91 8041234022', 'nh1@cravewave.com',       '1st Stage, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80', 4.70, 15, 169.00, TRUE, TRUE),
(23, 2, 'Wendy''s Burgers',                              'Square-patty Melt burgers, loaded cheesy fries, spicy chicken wraps & frosty desserts.',      'Burgers, Fast Food, Wrap',                    '+91 8041234023', 'wendys@cravewave.com',    '100ft Ring Rd, BTM Layout',       'Bengaluru', 'https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80', 4.40, 18, 149.00, TRUE, TRUE),
(24, 2, 'MOJO Pizza - 2X Toppings',                      'Double-loaded wood-fired crust pizzas with generous cheese, garlic bread & lava cakes.',      'Pizzas, Italian, Fast Food, Desserts',        '+91 8041234024', 'mojo@cravewave.com',      '2nd Stage, BTM Layout',           'Bengaluru', 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80', 4.60, 23, 199.00, TRUE, TRUE)
AS new_r
ON DUPLICATE KEY UPDATE
    name = new_r.name,
    description = new_r.description,
    cuisine_type = new_r.cuisine_type,
    address = new_r.address,
    image_url = new_r.image_url,
    rating = new_r.rating,
    delivery_time_mins = new_r.delivery_time_mins,
    min_order_amount = new_r.min_order_amount;

-- 5. Menu Categories (1 per restaurant for clean grouping)
INSERT INTO menu_categories (category_id, restaurant_id, name, display_order) VALUES
(1,  1,  'Burgers & Meals', 1),    (2,  2,  'Andhra Specials', 1),
(3,  3,  'Signature Wraps', 1),    (4,  4,  'Cakes & Jars', 1),
(5,  5,  'Brownies & Pastries', 1),(6,  6,  'Belgian Waffles', 1),
(7,  7,  'Cheese Burst Pizzas', 1),(8,  8,  'Monster Pizzas', 1),
(9,  9,  'Pan Pizzas', 1),         (10, 10, 'Crispy Chicken & Burgers', 1),
(11, 11, 'South Indian Tiffins', 1),(12, 12, 'Freshly Toasted Subs', 1),
(13, 13, 'Wok & Noodles', 1),      (14, 14, 'Whoppers & Sides', 1),
(15, 15, 'Steamed & Fried Momos', 1),(16, 16, 'Royal Handi Biryanis', 1),
(17, 17, 'Thick Shakes & Sundaes', 1),(18, 18, 'High-Protein Bowls', 1),
(19, 19, 'Dum Biryanis', 1),       (20, 20, 'Classic Sundaes', 1),
(21, 21, 'Dakhni Biryani & Kebabs', 1),(22, 22, 'North Indian Bowls', 1),
(23, 23, 'Burgers & Fries', 1),    (24, 24, '2X Topping Pizzas', 1)
AS new_c
ON DUPLICATE KEY UPDATE restaurant_id = new_c.restaurant_id, name = new_c.name;

-- 6. 72 Authentic Menu Items across all 24 BTM Restaurants
INSERT INTO menu_items (item_id, restaurant_id, category_id, name, description, price, is_veg, is_available, image_url) VALUES
-- 1. McDonald's
(1,  1,  1, 'McChicken Burger + Medium Fries Combo', 'Tender crispy chicken patty with creamy mayo, shredded lettuce & golden fries.', 249.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80'),
(2,  1,  1, 'McAloo Tikki Double Cheese Burger',     'Crispy spiced potato patty topped with tomato-herb mayo & melted cheese slice.',  119.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80'),
(3,  1,  1, 'Peri-Peri Shake Shake Fries (Large)',    'World-famous golden fries tossed with zesty peri-peri spice mix.',                139.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80'),
-- 2. Andhra Gunpowder
(4,  2,  2, 'Gunpowder Boneless Chicken Biryani',    'Spicy Andhra style boneless chicken biryani served with gongura & raita.',        339.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80'),
(5,  2,  2, 'Guntur Chilli Chicken (Boneless)',      'Fiery green chilli & curry leaf tossed boneless chicken starter.',                 289.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80'),
(6,  2,  2, 'Andhra Veg Meal Box (Ghee Pappu)',      'Steamed rice, mudda pappu, avakaya pickle, rasam, curd & papad.',                 229.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1546833999-b9f581a1996d?auto=format&fit=crop&w=800&q=80'),
-- 3. Faasos
(7,  3,  3, 'Smoky Chicken Shawarma Wrap',           'Char-grilled chicken strips, garlic toum & pickled veggies in flaky paratha.',     219.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=800&q=80'),
(8,  3,  3, 'Masala Paneer Tikka Roll',              'Tandoori paneer tikka with mint mayo & onions wrapped in whole wheat laccha.',     189.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=800&q=80'),
(9,  3,  3, 'Rajma Masala & Jeera Rice Bowl',        'Slow-cooked Punjabi rajma served over aromatic jeera basmati rice.',               199.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80'),
-- 4. Bakingo
(10, 4,  4, 'Dutch Truffle Chocolate Cake (500g)',   'Rich velvety dark chocolate ganache layered over moist sponge cake.',              549.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80'),
(11, 4,  4, 'Red Velvet Cream Cheese Jar',           'Layers of crimson velvet sponge & whipped mascarpone frosting in a glass jar.',    199.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1565958011703-44f9829ba187?auto=format&fit=crop&w=800&q=80'),
(12, 4,  4, 'Choco Chip Walnut Brownie (2 pcs)',     'Fudgy baked chocolate brownies studded with roasted walnuts.',                    169.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1551024601-bec78aea704b?auto=format&fit=crop&w=800&q=80'),
-- 5. Theobroma
(13, 5,  5, 'Theobroma Overload Brownie',            'Signature dense dark chocolate brownie topped with molten chocolate fudge.',       135.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80'),
(14, 5,  5, 'Dense Loaf Belgian Chocolate Pastry',   'Silky Belgian dark chocolate mousse cake slice.',                                 185.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1565958011703-44f9829ba187?auto=format&fit=crop&w=800&q=80'),
(15, 5,  5, 'Iced Vietnamese Cold Coffee',           'Bold espresso shaken over ice with sweetened condensed milk.',                    179.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80'),
-- 6. The Belgian Waffle Co.
(16, 6,  6, 'Triple Chocolate Waffle',               'Dark chocolate waffle batter layered with milk, white & dark Belgian chocolate.',  179.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80'),
(17, 6,  6, 'Naked Nutella Crispy Waffle',           'Classic golden waffle generously spread with warm creamy Nutella hazelnut.',       189.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80'),
(18, 6,  6, 'Lotus Biscoff Mini Pancake Box (8 pcs)','Warm fluffy mini pancakes drizzled with caramelized Biscoff spread.',             199.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1551024601-bec78aea704b?auto=format&fit=crop&w=800&q=80'),
-- 7. Domino's Pizza
(19, 7,  7, 'Peppy Paneer Cheese Burst Pizza (Med)', 'Chunky paneer, crisp capsicum & red paprika over molten liquid cheese crust.',    459.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80'),
(20, 7,  7, 'Chicken Dominator Pizza (Medium)',      'Loaded with double pepper barbecue chicken, peri-peri chicken & tikka rashers.',   529.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80'),
(21, 7,  7, 'Stuffed Garlic Bread + Choco Lava Cake','Oven-baked cheesy garlic bread paired with warm molten choco lava cake.',         249.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80'),
-- 8. La Pino'z Pizza
(22, 8,  8, 'Cheezy-7 Giant Slice Pizza',            'Seven exotic cheeses blended over signature tomato sauce & oregano crust.',        319.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80'),
(23, 8,  8, 'Burn To Hell Chicken Pizza',            'Fiery jalapenos, smoked chicken, red paprika & garlic ranch drizzle.',           369.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80'),
(24, 8,  8, 'Creamy Alfredo Veg Penne Pasta',        'Rich parmesan cream penne tossed with broccoli, sweet corn & olives.',           239.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80'),
-- 9. Pizza Hut
(25, 9,  9, 'Tandoori Paneer Pan Pizza (Medium)',    'Thick crispy pan crust topped with spiced paneer, onion & mint mayo swirl.',       399.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80'),
(26, 9,  9, 'Triple Chicken Feast Pan Pizza',        'Schezwan chicken meatballs, herbed chicken & chicken sausage.',                  479.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80'),
(27, 9,  9, 'Classic Breadstix + Cheesy Dip',        'Freshly baked seasoned breadsticks served with warm cheese marinara.',           159.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80'),
-- 10. KFC
(28, 10, 10,'5-Piece Hot & Crispy Chicken Bucket',   'Signature crunch golden fried chicken served with spicy garlic dip.',              499.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1562967914-608f82629710?auto=format&fit=crop&w=800&q=80'),
(29, 10, 10,'Classic Chicken Zinger Burger',         'Extra-crunchy Zinger fillet, crisp lettuce & signature dressing.',               209.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80'),
(30, 10, 10,'Peri-Peri Chicken Popcorn Rice Bowl',   'Aromatic spiced rice topped with crispy chicken popcorn & gravy.',               229.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80'),
-- 11. A2B
(31, 11, 11,'A2B Special Ghee Roast Masala Dosa',    'Crisp golden dosa roasted in pure cow ghee with potato masala & 3 chutneys.',     135.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=800&q=80'),
(32, 11, 11,'Mini Tiffin Combo (Idli, Vada, Pongal)','2 idlis, medu vada, mini masala dosa, khara bath, kesari bath & coffee.',         165.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1589301760014-d929f3979dbc?auto=format&fit=crop&w=800&q=80'),
(33, 11, 11,'Madras Filter Coffee (Flask 250ml)',    'Authentic South Indian brass-filter decoction coffee.',                          79.00,  TRUE,  TRUE, 'https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80'),
-- 12. Subway
(34, 12, 12,'Paneer Tikka 6-Inch Toasted Sub',       'Multigrain bread loaded with spiced paneer, crunchy veggies & mint mayo.',        239.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80'),
(35, 12, 12,'Roasted Chicken Teriyaki Sub (6-Inch)', 'Tender teriyaki glazed chicken strips, fresh lettuce, tomatoes & sweet onion.',    269.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80'),
(36, 12, 12,'High-Protein Chicken Salad Bowl',       'Fresh greens, olives, jalapenos, sweet corn & grilled chicken breast.',           289.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80'),
-- 13. Beijing Bites
(37, 13, 13,'Burnt Garlic Chicken Hakka Noodles',    'Wok-tossed noodles with tender chicken strips, scallions & crisp veggies.',        269.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80'),
(38, 13, 13,'Crispy Honey Chilli Lotus Stem & Paneer','Crunchy glazed veggies & paneer tossed in sweet-spicy sesame sauce.',            249.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1567188040759-fb8a883dc6d8?auto=format&fit=crop&w=800&q=80'),
(39, 13, 13,'Veg Schezwan Fried Rice Bowl',          'High-flame wok fried rice with spicy Schezwan chilli oil & Manchurian balls.',    239.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80'),
-- 14. Burger King
(40, 14, 14,'Flame-Grilled Chicken Whopper',         'Signature large Whopper patty with smoky sauce, tomatoes, pickles & lettuce.',    229.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80'),
(41, 14, 14,'Crispy Veg Double Patty Burger',        'Double crunchy veg patties layered with melted cheese & creamy tandoori mayo.',   149.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80'),
(42, 14, 14,'King Peri-Peri Fries + Thick Shake',    'Crispy fries paired with thick Belgian chocolate shake.',                         199.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80'),
-- 15. Wow! Momo
(43, 15, 15,'Darjeeling Steamed Chicken Momos (8pc)','Juicy minced chicken & herb momos served with fiery red garlic sauce.',          189.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80'),
(44, 15, 15,'Pan-Fried Schezwan Veg Momos (8 pcs)',  'Crispy pan-seared momos tossed in tangy Schezwan garlic gravy.',                 199.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80'),
(45, 15, 15,'Tandoori Masala Cheese Moburg',         'Crispy fried momos stuffed inside a toasted burger bun with mint mayo.',         159.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80'),
-- 16. ZAZA Mughal Biryani
(46, 16, 16,'ZAZA Shahi Chicken Dum Biryani',        'Saffron-kissed long-grain basmati slow-cooked with succulent spiced chicken.',     329.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80'),
(47, 16, 16,'Awadhi Subz Paneer Handi Biryani',      'Royal vegetable & paneer dum biryani sealed with whole spices & mint.',         279.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80'),
(48, 16, 16,'Mughlai Seekh Kebab & Shahi Tukda',     'Char-grilled minced kebabs paired with saffron rabri bread pudding.',            249.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1599487488170-d11ec9c172f0?auto=format&fit=crop&w=800&q=80'),
-- 17. Frozen Bottle
(49, 17, 17,'Oreo Kit-Kat Thick Milkshake (350ml)',  'Rich Belgian chocolate ice cream blended with Oreo cookies & Kit-Kat crunch.',    189.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80'),
(50, 17, 17,'Nutella Brownie Ice Cream Jar',         'Warm brownie chunks layered with vanilla gelato & molten Nutella.',             219.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80'),
(51, 17, 17,'Belgian Dark Chocolate Cold Brew Shake','Velvety chocolate shake infused with bold espresso cold brew.',                 179.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80'),
-- 18. WeFit
(52, 18, 18,'Herb Grilled Chicken Protein Bowl',     '45g protein grilled chicken breast, quinoa, roasted broccoli & chipotle dip.',    319.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80'),
(53, 18, 18,'Keto Avocado & Paneer Super Salad',     'Hass avocado, grilled paneer, baby spinach, cherry tomatoes & olive dressing.',   299.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'),
(54, 18, 18,'Multigrain Pesto Chicken Sandwich',     'Sourdough multigrain toast stuffed with basil pesto chicken & cheddar.',          249.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80'),
-- 19. Mani's Dum Biryani
(55, 19, 19,'Mani''s Classic Chicken Dum Biryani',   'Bengaluru favorite aromatic dum biryani served with egg, brinjal gravy & raita.',315.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80'),
(56, 19, 19,'Mutton Donne Biryani (BTM Special)',    'Fragrant seeraga samba rice cooked with tender mutton & fresh coriander paste.',  389.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80'),
(57, 19, 19,'Pepper Chicken Roast & Veg Biryani',    'Crushed black pepper roasted chicken paired with fragrant vegetable biryani.',    289.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80'),
-- 20. Polar Bear
(58, 20, 20,'Death By Chocolate (DBC) Sundae',       'Signature warm fudge cake, vanilla ice cream, hot chocolate sauce & cashews.',    245.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80'),
(59, 20, 20,'Mangalore Classic Gudbud Sundae',       'Three scoops layered with fresh fruits, jelly, nuts & strawberry coulis.',        215.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1565958011703-44f9829ba187?auto=format&fit=crop&w=800&q=80'),
(60, 20, 20,'Belgian Chocolate Waffle Cone',         'Double scoop Belgian dark chocolate ice cream in a crisp waffle cone.',         149.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80'),
-- 21. Sharief Bhai Biryani
(61, 21, 21,'Dakhni Mutton Dum Biryani',             'Slow-cooked Gosht dum biryani with fragrant spices, boiled egg & mirchi ka salan.',399.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80'),
(62, 21, 21,'Charcoal Chicken Seekh Kebab (6 pcs)',  'Smoky skewered chicken seekh kebabs brushed with butter & chaat masala.',         279.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1599487488170-d11ec9c172f0?auto=format&fit=crop&w=800&q=80'),
(63, 21, 21,'Mutton Haleem & Rumali Roti',           'Slow-pounded wheat, lentils & tender mutton topped with fried onions & ghee.',    299.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1555939594-58d7cb561ad1?auto=format&fit=crop&w=800&q=80'),
-- 22. NH1 Bowls
(64, 22, 22,'Dal Makhani & 2 Butter Naan Meal',      '24-hour slow-simmered creamy black lentils served with 2 soft butter naans.',     249.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80'),
(65, 22, 22,'Old Delhi Butter Chicken Rice Bowl',    'Velvety makhani chicken gravy paired with fragrant jeera basmati rice.',          279.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80'),
(66, 22, 22,'Amritsari Chole & Bhature Combo',       'Spiced Punjabi chickpeas served with 2 fluffy golden bhaturas & pickle.',        219.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80'),
-- 23. Wendy's Burgers
(67, 23, 23,'Wendy''s Classic Chicken Melt Burger',  'Juicy chicken fillet drenched in warm cheddar melt sauce & crispy onions.',       229.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80'),
(68, 23, 23,'Nacho Cheese Crispy Veg Burger',        'Crunchy veg patty topped with nacho chips, jalapenos & warm cheese sauce.',       169.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80'),
(69, 23, 23,'Loaded Cheesy Fries & Frosty',          'Skin-on fries topped with cheddar cheese sauce & signature chocolate Frosty.',     189.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80'),
-- 24. MOJO Pizza
(70, 24, 24,'2X Cheese & Paneer Tikka Pizza (10")',  'Double toppings of marinated paneer, red paprika, onions & extra mozzarella.',    379.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80'),
(71, 24, 24,'Double Pepperoni & Chicken Pizza (10")','Loaded 2X smoked chicken pepperoni, peri-peri chicken & herb crust.',             449.00, FALSE, TRUE, 'https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80'),
(72, 24, 24,'Garlic Bread Exotica & Choco Lava',     'Stuffed paneer garlic bread served with molten Belgian chocolate lava cake.',     229.00, TRUE,  TRUE, 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80')
AS new_mi
ON DUPLICATE KEY UPDATE
    restaurant_id = new_mi.restaurant_id,
    category_id = new_mi.category_id,
    name = new_mi.name,
    description = new_mi.description,
    price = new_mi.price,
    is_veg = new_mi.is_veg,
    image_url = new_mi.image_url;

-- 7. Sample Delivered Order & Review
INSERT INTO orders (order_id, user_id, restaurant_id, address_id, total_amount, delivery_fee, tax_amount, grand_total, order_status, payment_status, special_instructions)
VALUES (1, 1, 2, 1, 628.00, 0.00, 31.40, 659.40, 'DELIVERED', 'PAID', 'Extra Andhra spice and raita please')
AS new_o
ON DUPLICATE KEY UPDATE restaurant_id = new_o.restaurant_id, total_amount = new_o.total_amount, grand_total = new_o.grand_total;

INSERT INTO order_items (order_item_id, order_id, item_id, item_name, unit_price, quantity, subtotal) VALUES
(1, 1, 4, 'Gunpowder Boneless Chicken Biryani', 339.00, 1, 339.00),
(2, 1, 5, 'Guntur Chilli Chicken (Boneless)',   289.00, 1, 289.00)
AS new_oi
ON DUPLICATE KEY UPDATE item_id = new_oi.item_id, item_name = new_oi.item_name, unit_price = new_oi.unit_price, subtotal = new_oi.subtotal;

INSERT INTO payments (payment_id, order_id, user_id, payment_method, transaction_ref, amount, status, paid_at)
VALUES (1, 1, 1, 'UPI', 'CW-UPI-BTM001', 659.40, 'SUCCESS', NOW())
AS new_p
ON DUPLICATE KEY UPDATE amount = new_p.amount, status = new_p.status;

INSERT INTO order_status_history (history_id, order_id, status, remarks, changed_by_user_id) VALUES
(1, 1, 'PLACED',           'Order placed from BTM 2nd Stage', 1),
(2, 1, 'CONFIRMED',        'Payment verified server-side', 1),
(3, 1, 'PREPARING',        'Andhra Gunpowder BTM kitchen packed your biryani', 5),
(4, 1, 'OUT_FOR_DELIVERY', 'Vikram picked up your order near 16th Main BTM', 3),
(5, 1, 'DELIVERED',        'Delivered at Sai Residency, BTM 2nd Stage', 3)
AS new_h
ON DUPLICATE KEY UPDATE remarks = new_h.remarks;

INSERT INTO reviews (review_id, user_id, restaurant_id, order_id, rating, comment)
VALUES (1, 1, 2, 1, 5, 'Piping hot Gunpowder chicken biryani delivered to BTM 2nd Stage in 20 mins!')
AS new_rv
ON DUPLICATE KEY UPDATE restaurant_id = new_rv.restaurant_id, comment = new_rv.comment;
