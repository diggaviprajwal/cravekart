package com.fooddelivery.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Automatically runs schema migrations and synchronizes 43 multi-city restaurants
 * and 430 menu items with normalized restaurant_cuisines and truthful pure-veg flags.
 */
@WebListener
public class DatabaseSyncListener implements ServletContextListener {

    private static final Set<Integer> PURE_VEG_IDS = new HashSet<>(Arrays.asList(
            4, 5, 6, 11, 17, 20, 31, 34, 35, 37, 38, 39, 40, 41
    ));

    // {id, name, desc, cuisines, address, area, city, img, rating, deliveryMins, minOrder, costForTwo, offerText, promoted}
    private static final String[][] RESTAURANTS = {
        {"1",  "McDonald's", "Iconic crispy McChicken, McAloo Tikki burgers, golden fries & McCafe cold coffee.", "Burgers, Beverages, Cafe, Desserts", "100ft Ring Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80", "4.20", "17", "149.00", "350.00", "ITEMS AT ₹119", "1"},
        {"2",  "Andhra Gunpowder", "Fiery Andhra dum biryani, Guntur chilli chicken, gongura meals & pappu specials.", "Andhra, Biryani, South Indian", "16th Main Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80", "4.30", "22", "199.00", "480.00", "FLAT ₹100 OFF", "1"},
        {"3",  "Faasos - Wraps, Rolls & Shawarma", "Signature flaky paratha wraps, smoky chicken shawarma rolls & loaded rice bowls.", "Wraps, Rolls, Shawarma, Rice Bowls", "29th Main Rd, BTM 1st Stage", "BTM 1st Stage", "Bengaluru", "https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=800&q=80", "3.90", "21", "149.00", "320.00", "50% OFF UPTO ₹100", "0"},
        {"4",  "Bakingo", "Freshly baked Belgian truffle cakes, jar desserts, brownies & celebration pastries.", "Bakery, Desserts, Beverages, Snacks, Cakes", "7th Cross, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80", "4.60", "18", "199.00", "450.00", "FLAT ₹125 OFF", "1"},
        {"5",  "Theobroma", "Artisanal overload brownies, dense chocolate pastries, croissants & freshly brewed coffee.", "Bakery, Desserts, Beverages, Cakes", "Outer Ring Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=800&q=80", "4.50", "13", "179.00", "420.00", "", "0"},
        {"6",  "The Belgian Waffle Co.", "Warm crispy Belgian waffles slathered in Nutella, triple chocolate & Biscoff spread.", "Waffle, Desserts, Ice Cream", "16th Main Rd, BTM 2nd Stage", "BTM 2nd Stage", "Bengaluru", "https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80", "4.40", "17", "149.00", "300.00", "BUY 1 GET 1 WAFFLE", "1"},
        {"7",  "Domino's Pizza", "Hot hand-tossed cheese burst pizzas, stuffed garlic bread & molten choco lava cakes.", "Pizzas, Italian, Pastas, Desserts", "Udupi Garden Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80", "4.40", "18", "199.00", "500.00", "25% OFF WELCOME50", "1"},
        {"8",  "La Pino'z Pizza", "Giant 7-cheese slices, peri-peri veg pizzas, creamy pastas & cheesy garlic bread.", "Pizzas, Pastas, Italian, Beverages", "Water Tank Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80", "4.10", "22", "179.00", "440.00", "FLAT ₹100 OFF", "0"},
        {"9",  "Pizza Hut", "Pan-crust tandoori paneer pizzas, supreme meat lovers & classic cheesy pasta bowls.", "Pizzas, Italian, Pastas", "100ft Ring Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1595854341625-f33ee10dbf94?auto=format&fit=crop&w=800&q=80", "4.30", "23", "199.00", "520.00", "", "0"},
        {"10", "KFC", "Hot & crispy fried chicken buckets, smoky Zinger burgers, popcorn chicken & rice bowls.", "Burgers, Fast Food, Rolls, Wraps", "29th Main, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1562967914-608f82629710?auto=format&fit=crop&w=800&q=80", "4.10", "18", "179.00", "420.00", "ITEMS AT ₹135", "1"},
        {"11", "A2B - Adyar Ananda Bhavan", "Pure ghee masala dosa, mini tiffin combos, veg dum biryani & Mysore Pak.", "South Indian, Biryani, Sweets, Chinese", "16th Main Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=800&q=80", "4.40", "24", "99.00", "260.00", "FREE DELIVERY", "1"},
        {"12", "Subway", "Freshly toasted 6-inch & footlong subs, protein salads, wraps & oatmeal cookies.", "Sandwich, Salads, Wraps, Healthy", "Outer Ring Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80", "4.10", "17", "149.00", "340.00", "", "0"},
        {"13", "Beijing Bites", "Wok-tossed Hakka noodles, chilli chicken dry, Thai green curry & Schezwan fried rice.", "Chinese, Thai, Asian", "Water Tank Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80", "4.20", "22", "179.00", "450.00", "60% OFF UPTO ₹120", "0"},
        {"14", "Burger King", "Flame-grilled Crispy Whoppers, peri-peri fries, BK veggie burgers & thick chocolate shakes.", "Burgers, American, Fast Food", "100ft Ring Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1571091718767-18b5b1457add?auto=format&fit=crop&w=800&q=80", "4.10", "19", "149.00", "320.00", "ITEMS AT ₹129", "1"},
        {"15", "Wow! Momo", "Steamed Darjeeling momos, crispy pan-fried Schezwan momos, Moburgs & Himalayan thukpa.", "Momos, Chinese, Fast Food, Asian", "16th Main Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80", "3.90", "24", "129.00", "280.00", "", "0"},
        {"16", "ZAZA Mughal Biryani", "Royal Awadhi & Hyderabadi dum biryani cooked with saffron, caramelized onions & kebabs.", "Biryani, North Indian, Awadhi", "1st Stage, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1633945274405-b6c8069047b0?auto=format&fit=crop&w=800&q=80", "4.50", "15", "199.00", "490.00", "FLAT ₹125 OFF", "1"},
        {"17", "Frozen Bottle - Milkshakes & Desserts", "Signature thick Oreo Kit-Kat shakes, Belgium dark chocolate jars & ice cream sundaes.", "Beverages, Ice Cream, Desserts", "2nd Stage, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80", "4.20", "24", "149.00", "320.00", "", "0"},
        {"18", "WeFit - Protein Bowls, Salads & Sandwiches", "High-protein grilled chicken bowls, keto avocado salads & wholesome multi-grain sandwiches.", "Healthy, Salads, Keto, Snacks", "2nd Stage, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80", "4.80", "22", "169.00", "390.00", "20% OFF HEALTHY", "1"},
        {"19", "Mani's Dum Biryani", "Authentic Bengaluru-style Donne & Hyderabadi dum biryanis, pepper chicken & kebabs.", "Andhra, Biryani, North Indian", "29th Main, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80", "4.40", "18", "199.00", "460.00", "", "0"},
        {"20", "Polar Bear", "Beloved Death By Chocolate (DBC) sundae, Mangalore Gudbud & Belgian scoops.", "Ice Cream, Desserts, Waffle", "16th Main Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80", "4.30", "13", "129.00", "240.00", "FREE DELIVERY", "1"},
        {"21", "Sharief Bhai Biryani", "Dakhni mutton & chicken dum biryani, charcoal seekh kebabs & pathar ka gosht.", "Biryani, Shawarma, Kebabs, Mughlai", "Outer Ring Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1642821373181-696a54913e93?auto=format&fit=crop&w=800&q=80", "4.10", "22", "219.00", "550.00", "", "0"},
        {"22", "NH1 Bowls - Highway To North", "Slow-simmered Dal Makhani bowls, Amritsari chole rice, butter chicken & kulcha combos.", "North Indian, Punjabi, Home Food", "1st Stage, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80", "4.70", "15", "169.00", "350.00", "FLAT ₹100 OFF", "1"},
        {"23", "Wendy's Burgers", "Square-patty Melt burgers, loaded cheesy fries, spicy chicken wraps & frosty desserts.", "Burgers, Fast Food, Wraps", "100ft Ring Rd, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1586190848861-99aa4a171e90?auto=format&fit=crop&w=800&q=80", "4.40", "18", "149.00", "340.00", "", "0"},
        {"24", "MOJO Pizza - 2X Toppings", "Double-loaded wood-fired crust pizzas with generous cheese, garlic bread & lava cakes.", "Pizzas, Italian, Fast Food, Desserts", "2nd Stage, BTM Layout", "BTM Layout", "Bengaluru", "https://images.unsplash.com/photo-1604382354936-07c5d9983bd3?auto=format&fit=crop&w=800&q=80", "4.60", "23", "199.00", "480.00", "50% OFF UPTO ₹100", "1"},
        {"25", "Meghana Foods", "Legendary Koramangala boneless chicken biryani, fiery chilli chicken & Andhra meals.", "Biryani, Andhra, South Indian", "5th Block, Koramangala", "Koramangala", "Bengaluru", "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80", "4.75", "22", "199.00", "540.00", "", "1"},
        {"26", "Truffles - Ice & Spice", "All-American burgers, sizzling brownie desserts & pasta at Koramangala's iconic diner.", "Burgers, American, Cafe, Desserts", "80 Feet Rd, Koramangala", "Koramangala", "Bengaluru", "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=800&q=80", "4.82", "24", "179.00", "550.00", "CROWD FAVOURITE", "1"},
        {"27", "Third Wave Coffee", "Single-origin pour-overs, Sea Salt Mocha, avocado toast & flaky butter croissants.", "Cafe, Coffee, Bakery, Breakfast", "100 Feet Rd, Indiranagar", "Indiranagar", "Bengaluru", "https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=800&q=80", "4.65", "16", "149.00", "380.00", "FREE COOKIE WITH LATTE", "0"},
        {"28", "Leon's Burgers & Wings", "HSR's favorite Peri-Peri grilled chicken burgers, crispy buffalo wings & shakes.", "Burgers, Fast Food, Wings", "27th Main, HSR Layout", "HSR Layout", "Bengaluru", "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?auto=format&fit=crop&w=800&q=80", "4.55", "19", "149.00", "390.00", "", "0"},
        {"29", "Behrouz Biryani", "Royal Persian-inspired Lazeez Bhuna Murgh biryani slow-cooked in saffron & rosewater.", "Biryani, Mughlai, Kebabs", "ITPL Main Rd, Whitefield", "Whitefield", "Bengaluru", "https://images.unsplash.com/photo-1633945274405-b6c8069047b0?auto=format&fit=crop&w=800&q=80", "4.50", "25", "249.00", "650.00", "₹150 OFF ABOVE ₹499", "1"},
        {"30", "Barbeque Nation", "Live-grilled smoky tikkas, Cajun spiced potatoes, mutton seekh & brownie boxes.", "North Indian, Kebabs, BBQ, Desserts", "12th Main, Indiranagar", "Indiranagar", "Bengaluru", "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=800&q=80", "4.45", "28", "299.00", "750.00", "FLAT ₹150 OFF BOX", "0"},
        {"31", "Natural Ice Cream", "Handcrafted Tender Coconut, Sitaphal & Roasted Almond artisanal ice cream tubs.", "Ice Cream, Desserts", "Hill Road, Bandra West", "Bandra West", "Mumbai", "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80", "4.85", "18", "149.00", "320.00", "", "1"},
        {"32", "Chaayos - Chai+Snacks", "Desi kulhad masala chai, bun maska, loaded keema pav & crispy poha bowls.", "Cafe, Tea, Snacks, Breakfast", "Chakala, Andheri East", "Andheri East", "Mumbai", "https://images.unsplash.com/photo-1567620905732-2d1ec7ab7445?auto=format&fit=crop&w=800&q=80", "4.45", "17", "129.00", "260.00", "CHAI TIME 20% OFF", "0"},
        {"33", "Paradise Biryani", "World-famous Hyderabadi Nizami Mutton & Chicken Dum Biryani with mirchi ka salan.", "Biryani, Hyderabadi, Kebabs", "Gachibowli Circle", "Gachibowli", "Hyderabad", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80", "4.65", "24", "229.00", "620.00", "FLAT ₹100 OFF", "1"},
        {"34", "Keventers - Milkshakes & Desserts", "Classic glass-bottle Belgian chocolate shakes, mango lassi & waffle sundaes.", "Beverages, Milkshakes, Desserts", "Cyber Towers, Hitech City", "Hitech City", "Hyderabad", "https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80", "4.35", "16", "149.00", "340.00", "", "0"},
        {"35", "Bikanervala", "Authentic Delhi Chole Bhature, Raj Kachori chaat, veg dum biryani & pure ghee sweets.", "North Indian, Biryani, Chaat, Sweets, South Indian", "Connaught Place, Block N", "Connaught Place", "Delhi NCR", "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80", "4.50", "23", "159.00", "380.00", "ITEMS AT ₹165", "1"},
        {"36", "Punjab Grill", "Tandoori chicken tikka, velvety Dal Punjab Grill, butter naan & kesar phirni.", "North Indian, Punjabi, Mughlai, Kebabs", "Select Citywalk, Saket", "Saket", "Delhi NCR", "https://images.unsplash.com/photo-1540189549336-e6e99c3679fe?auto=format&fit=crop&w=800&q=80", "4.60", "28", "299.00", "850.00", "", "0"},
        {"37", "Sattvam Pure Veg", "Wholesome pure-veg Satvik thalis, Paneer Handi Dum Biryani & zero-onion-garlic Jain plates.", "North Indian, Biryani, South Indian, Healthy", "Sadashivanagar, Bengaluru", "Sadashivanagar", "Bengaluru", "https://images.unsplash.com/photo-1546833999-b9f581a1996d?auto=format&fit=crop&w=800&q=80", "4.72", "24", "179.00", "490.00", "PURE VEG · ₹100 OFF", "1"},
        {"38", "MTR 1924", "Heritage Lalbagh pure ghee rava idli, crisp masala dosa, bisibelebath & veg dum biryani.", "South Indian, Biryani, Sweets, Breakfast", "Lalbagh Rd, Mavalli", "Lalbagh", "Bengaluru", "https://images.unsplash.com/photo-1589301760014-d929f3979dbc?auto=format&fit=crop&w=800&q=80", "4.88", "21", "119.00", "240.00", "HERITAGE KITCHEN", "1"},
        {"39", "Cream Stone Ice Cream", "Hand-beaten cold marble ice cream creations, ferrero waffle cones & brownie bowls.", "Ice Cream, Desserts, Waffle", "4th Block, Jayanagar", "Jayanagar", "Bengaluru", "https://images.unsplash.com/photo-1563729784474-d77dbb933a9e?auto=format&fit=crop&w=800&q=80", "4.62", "18", "149.00", "320.00", "FREE DELIVERY", "0"},
        {"40", "Kailash Parbat", "Mumbai's beloved pure-veg sindhi chaat, Subz Hyderabadi Biryani & Amritsari kulchas.", "North Indian, Biryani, Chaat, Sweets", "Pasta Lane, Colaba", "Colaba", "Mumbai", "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80", "4.55", "22", "159.00", "400.00", "FLAT ₹100 OFF", "0"},
        {"41", "Haldiram's", "Pure-veg Raj Kachori, Shahi Veg Biryani, Chole Bhature combos & Kaju Katli boxes.", "North Indian, Biryani, Chaat, Sweets", "Outer Circle, Connaught Place", "Connaught Place", "Delhi NCR", "https://images.unsplash.com/photo-1540189549336-e6e99c3679fe?auto=format&fit=crop&w=800&q=80", "4.58", "20", "139.00", "320.00", "ITEMS AT ₹139", "1"},
        {"42", "Oven Story Pizza", "Standout cheese-burst pizzas with chipotle, el classico herb & peri-peri crusts.", "Pizzas, Italian, Fast Food, Pastas", "19th Main Rd, HSR Layout", "HSR Layout", "Bengaluru", "https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80", "4.48", "22", "189.00", "460.00", "50% OFF UPTO ₹100", "1"},
        {"43", "1441 Pizzeria", "Wood-fired artisanal Neapolitan sourdough pizzas baked fresh in oak-smoke ovens.", "Pizzas, Italian, Desserts", "12th Main Rd, Indiranagar", "Indiranagar", "Bengaluru", "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80", "4.68", "25", "219.00", "580.00", "", "0"}
    };

    private static final String[][] CATEGORIES = {
        {"1", "1", "Burgers & Meals"}, {"2", "2", "Andhra Specials"}, {"3", "3", "Signature Wraps"},
        {"4", "4", "Cakes & Jars"}, {"5", "5", "Brownies & Pastries"}, {"6", "6", "Belgian Waffles"},
        {"7", "7", "Cheese Burst Pizzas"}, {"8", "8", "Monster Pizzas"}, {"9", "9", "Pan Pizzas"},
        {"10", "10", "Crispy Chicken & Burgers"}, {"11", "11", "South Indian Tiffins"}, {"12", "12", "Freshly Toasted Subs"},
        {"13", "13", "Wok & Noodles"}, {"14", "14", "Whoppers & Sides"}, {"15", "15", "Steamed & Fried Momos"},
        {"16", "16", "Royal Handi Biryanis"}, {"17", "17", "Thick Shakes & Sundaes"}, {"18", "18", "High-Protein Bowls"},
        {"19", "19", "Dum Biryanis"}, {"20", "20", "Classic Sundaes"}, {"21", "21", "Dakhni Biryani & Kebabs"},
        {"22", "22", "North Indian Bowls"}, {"23", "23", "Burgers & Fries"}, {"24", "24", "2X Topping Pizzas"},
        {"25", "25", "Signature Biryanis"}, {"26", "26", "Classic Burgers & Desserts"}, {"27", "27", "Specialty Coffee"},
        {"28", "28", "Grilled Burgers & Wings"}, {"29", "29", "Royal Dum Biryanis"}, {"30", "30", "BBQ & Grill Boxes"},
        {"31", "31", "Artisanal Ice Creams"}, {"32", "32", "Chai & Snacks"}, {"33", "33", "Nizami Biryanis"},
        {"34", "34", "Classic Milkshakes"}, {"35", "35", "Delhi Chaat & Thalis"}, {"36", "36", "Punjabi Classics"},
        {"37", "37", "Satvik Thalis & Biryani"}, {"38", "38", "Heritage Tiffins"}, {"39", "39", "Cold Stone Creations"},
        {"40", "40", "Colaba Chaat & Biryani"}, {"41", "41", "Delhi Mithai & Meals"}, {"42", "42", "Standout Pizzas"},
        {"43", "43", "Wood-Fired Neapolitan"}
    };

    private static final String[][] CORE_MENU_ITEMS = {
        {"1", "1", "1", "McChicken Burger + Medium Fries Combo", "Tender crispy chicken patty with creamy mayo, shredded lettuce & golden fries.", "249.00", "0", "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80"},
        {"2", "1", "1", "McAloo Tikki Double Cheese Burger", "Crispy spiced potato patty topped with tomato-herb mayo & melted cheese slice.", "119.00", "1", "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80"},
        {"3", "1", "1", "Peri-Peri Shake Shake Fries (Large)", "World-famous golden fries tossed with zesty peri-peri spice mix.", "139.00", "1", "https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80"},
        {"4", "2", "2", "Gunpowder Boneless Chicken Biryani", "Spicy Andhra style boneless chicken biryani served with gongura & raita.", "339.00", "0", "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80"},
        {"5", "2", "2", "Guntur Chilli Chicken (Boneless)", "Fiery green chilli & curry leaf tossed boneless chicken starter.", "289.00", "0", "https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80"},
        {"6", "2", "2", "Andhra Veg Meal Box (Ghee Pappu)", "Steamed rice, mudda pappu, avakaya pickle, rasam, curd & papad.", "229.00", "1", "https://images.unsplash.com/photo-1546833999-b9f581a1996d?auto=format&fit=crop&w=800&q=80"},
        {"7", "3", "3", "Smoky Chicken Shawarma Wrap", "Char-grilled chicken strips, garlic toum & pickled veggies in flaky paratha.", "219.00", "0", "https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=800&q=80"},
        {"8", "3", "3", "Masala Paneer Tikka Roll", "Tandoori paneer tikka with mint mayo & onions wrapped in whole wheat laccha.", "189.00", "1", "https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=800&q=80"},
        {"9", "3", "3", "Rajma Masala & Jeera Rice Bowl", "Slow-cooked Punjabi rajma served over aromatic jeera basmati rice.", "199.00", "1", "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80"},
        {"10", "4", "4", "Dutch Truffle Chocolate Cake (500g)", "Rich velvety dark chocolate ganache layered over moist sponge cake.", "549.00", "1", "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80"},
        {"11", "4", "4", "Red Velvet Cream Cheese Jar", "Layers of crimson velvet sponge & whipped mascarpone frosting in a glass jar.", "199.00", "1", "https://images.unsplash.com/photo-1563729784474-d77dbb933a9e?auto=format&fit=crop&w=800&q=80"},
        {"12", "4", "4", "Choco Chip Walnut Brownie (2 pcs)", "Fudgy baked chocolate brownies studded with roasted walnuts.", "169.00", "1", "https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=800&q=80"},
        {"13", "5", "5", "Theobroma Overload Brownie", "Signature dense dark chocolate brownie topped with molten chocolate fudge.", "135.00", "1", "https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=800&q=80"},
        {"14", "5", "5", "Dense Loaf Belgian Chocolate Pastry", "Silky Belgian dark chocolate mousse cake slice.", "185.00", "1", "https://images.unsplash.com/photo-1565958011703-44f9829ba187?auto=format&fit=crop&w=800&q=80"},
        {"15", "5", "5", "Iced Vietnamese Cold Coffee", "Bold espresso shaken over ice with sweetened condensed milk.", "179.00", "1", "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80"},
        {"16", "6", "6", "Triple Chocolate Waffle", "Dark chocolate waffle batter layered with milk, white & dark Belgian chocolate.", "179.00", "1", "https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80"},
        {"17", "6", "6", "Naked Nutella Crispy Waffle", "Classic golden waffle generously spread with warm creamy Nutella hazelnut.", "189.00", "1", "https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80"},
        {"18", "6", "6", "Lotus Biscoff Mini Pancake Box (8 pcs)", "Warm fluffy mini pancakes drizzled with caramelized Biscoff spread.", "199.00", "1", "https://images.unsplash.com/photo-1551024601-bec78aea704b?auto=format&fit=crop&w=800&q=80"},
        {"19", "7", "7", "Peppy Paneer Cheese Burst Pizza (Med)", "Chunky paneer, crisp capsicum & red paprika over molten liquid cheese crust.", "459.00", "1", "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80"},
        {"20", "7", "7", "Chicken Dominator Pizza (Medium)", "Loaded with double pepper barbecue chicken, peri-peri chicken & tikka rashers.", "529.00", "0", "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80"},
        {"21", "7", "7", "Stuffed Garlic Bread + Choco Lava Cake", "Oven-baked cheesy garlic bread paired with warm molten choco lava cake.", "249.00", "1", "https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80"},
        {"22", "8", "8", "Cheezy-7 Giant Slice Pizza", "Seven exotic cheeses blended over signature tomato sauce & oregano crust.", "319.00", "1", "https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80"},
        {"23", "8", "8", "Burn To Hell Chicken Pizza", "Fiery jalapenos, smoked chicken, red paprika & garlic ranch drizzle.", "369.00", "0", "https://images.unsplash.com/photo-1595854341625-f33ee10dbf94?auto=format&fit=crop&w=800&q=80"},
        {"24", "8", "8", "Creamy Alfredo Veg Penne Pasta", "Rich parmesan cream penne tossed with broccoli, sweet corn & olives.", "239.00", "1", "https://images.unsplash.com/photo-1604382354936-07c5d9983bd3?auto=format&fit=crop&w=800&q=80"},
        {"25", "9", "9", "Tandoori Paneer Pan Pizza (Medium)", "Thick crispy pan crust topped with spiced paneer, onion & mint mayo swirl.", "399.00", "1", "https://images.unsplash.com/photo-1595854341625-f33ee10dbf94?auto=format&fit=crop&w=800&q=80"},
        {"26", "9", "9", "Triple Chicken Feast Pan Pizza", "Schezwan chicken meatballs, herbed chicken & chicken sausage.", "479.00", "0", "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80"},
        {"27", "9", "9", "Classic Breadstix + Cheesy Dip", "Freshly baked seasoned breadsticks served with warm cheese marinara.", "159.00", "1", "https://images.unsplash.com/photo-1604382354936-07c5d9983bd3?auto=format&fit=crop&w=800&q=80"},
        {"28", "10", "10", "5-Piece Hot & Crispy Chicken Bucket", "Signature crunch golden fried chicken served with spicy garlic dip.", "499.00", "0", "https://images.unsplash.com/photo-1562967914-608f82629710?auto=format&fit=crop&w=800&q=80"},
        {"29", "10", "10", "Classic Chicken Zinger Burger", "Extra-crunchy Zinger fillet, crisp lettuce & signature dressing.", "209.00", "0", "https://images.unsplash.com/photo-1586190848861-99aa4a171e90?auto=format&fit=crop&w=800&q=80"},
        {"30", "10", "10", "Peri-Peri Chicken Popcorn Rice Bowl", "Aromatic spiced rice topped with crispy chicken popcorn & gravy.", "229.00", "0", "https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80"},
        {"31", "11", "11", "A2B Special Ghee Roast Masala Dosa", "Crisp golden dosa roasted in pure cow ghee with potato masala & 3 chutneys.", "135.00", "1", "https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=800&q=80"},
        {"32", "11", "11", "Mini Tiffin Combo (Idli, Vada, Pongal)", "2 idlis, medu vada, mini masala dosa, khara bath, kesari bath & coffee.", "165.00", "1", "https://images.unsplash.com/photo-1589301760014-d929f3979dbc?auto=format&fit=crop&w=800&q=80"},
        {"33", "11", "11", "Madras Filter Coffee (Flask 250ml)", "Authentic South Indian brass-filter decoction coffee.", "79.00", "1", "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80"},
        {"34", "12", "12", "Paneer Tikka 6-Inch Toasted Sub", "Multigrain bread loaded with spiced paneer, crunchy veggies & mint mayo.", "239.00", "1", "https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80"},
        {"35", "12", "12", "Roasted Chicken Teriyaki Sub (6-Inch)", "Tender teriyaki glazed chicken strips, fresh lettuce, tomatoes & sweet onion.", "269.00", "0", "https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80"},
        {"36", "12", "12", "High-Protein Chicken Salad Bowl", "Fresh greens, olives, jalapenos, sweet corn & grilled chicken breast.", "289.00", "0", "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80"},
        {"37", "13", "13", "Burnt Garlic Chicken Hakka Noodles", "Wok-tossed noodles with tender chicken strips, scallions & crisp veggies.", "269.00", "0", "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80"},
        {"38", "13", "13", "Crispy Honey Chilli Paneer Dry", "Crunchy glazed veggies & paneer tossed in sweet-spicy sesame sauce.", "249.00", "1", "https://images.unsplash.com/photo-1567188040759-fb8a883dc6d8?auto=format&fit=crop&w=800&q=80"},
        {"39", "13", "13", "Veg Schezwan Fried Rice Bowl", "High-flame wok fried rice with spicy Schezwan chilli oil & Manchurian balls.", "239.00", "1", "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80"},
        {"40", "14", "14", "Flame-Grilled Chicken Whopper", "Signature large Whopper patty with smoky sauce, tomatoes, pickles & lettuce.", "229.00", "0", "https://images.unsplash.com/photo-1571091718767-18b5b1457add?auto=format&fit=crop&w=800&q=80"},
        {"41", "14", "14", "Crispy Veg Double Patty Burger", "Double crunchy veg patties layered with melted cheese & creamy tandoori mayo.", "149.00", "1", "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80"},
        {"42", "14", "14", "King Peri-Peri Fries + Thick Shake", "Crispy fries paired with thick Belgian chocolate shake.", "199.00", "1", "https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80"},
        {"43", "15", "15", "Darjeeling Steamed Chicken Momos (8pc)", "Juicy minced chicken & herb momos served with fiery red garlic sauce.", "189.00", "0", "https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80"},
        {"44", "15", "15", "Pan-Fried Schezwan Veg Momos (8 pcs)", "Crispy pan-seared momos tossed in tangy Schezwan garlic gravy.", "199.00", "1", "https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80"},
        {"45", "15", "15", "Tandoori Masala Cheese Moburg", "Crispy fried momos stuffed inside a toasted burger bun with mint mayo.", "159.00", "1", "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80"},
        {"46", "16", "16", "ZAZA Shahi Chicken Dum Biryani", "Saffron-kissed long-grain basmati slow-cooked with succulent spiced chicken.", "329.00", "0", "https://images.unsplash.com/photo-1633945274405-b6c8069047b0?auto=format&fit=crop&w=800&q=80"},
        {"47", "16", "16", "Awadhi Subz Paneer Handi Biryani", "Royal vegetable & paneer dum biryani sealed with whole spices & mint.", "279.00", "1", "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80"},
        {"48", "16", "16", "Mughlai Seekh Kebab & Shahi Tukda", "Char-grilled minced kebabs paired with saffron rabri bread pudding.", "249.00", "0", "https://images.unsplash.com/photo-1599487488170-d11ec9c172f0?auto=format&fit=crop&w=800&q=80"},
        {"49", "17", "17", "Oreo Kit-Kat Thick Milkshake (350ml)", "Rich Belgian chocolate ice cream blended with Oreo cookies & Kit-Kat crunch.", "189.00", "1", "https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80"},
        {"50", "17", "17", "Nutella Brownie Ice Cream Jar", "Warm brownie chunks layered with vanilla gelato & molten Nutella.", "219.00", "1", "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80"},
        {"51", "17", "17", "Belgian Dark Chocolate Cold Brew Shake", "Velvety chocolate shake infused with bold espresso cold brew.", "179.00", "1", "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80"},
        {"52", "18", "18", "Herb Grilled Chicken Protein Bowl", "45g protein grilled chicken breast, quinoa, roasted broccoli & chipotle dip.", "319.00", "0", "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80"},
        {"53", "18", "18", "Keto Avocado & Paneer Super Salad", "Hass avocado, grilled paneer, baby spinach, cherry tomatoes & olive dressing.", "299.00", "1", "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80"},
        {"54", "18", "18", "Multigrain Pesto Chicken Sandwich", "Sourdough multigrain toast stuffed with basil pesto chicken & cheddar.", "249.00", "0", "https://images.unsplash.com/photo-1509722747041-616f39b57569?auto=format&fit=crop&w=800&q=80"},
        {"55", "19", "19", "Mani's Classic Chicken Dum Biryani", "Aromatic dum biryani served with egg, brinjal gravy & raita.", "315.00", "0", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80"},
        {"56", "19", "19", "Mutton Donne Biryani (Special)", "Fragrant seeraga samba rice cooked with tender mutton & fresh coriander paste.", "389.00", "0", "https://images.unsplash.com/photo-1642821373181-696a54913e93?auto=format&fit=crop&w=800&q=80"},
        {"57", "19", "19", "Pepper Chicken Roast & Veg Biryani", "Crushed black pepper roasted chicken paired with fragrant vegetable biryani.", "289.00", "0", "https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80"},
        {"58", "20", "20", "Death By Chocolate (DBC) Sundae", "Signature warm fudge cake, vanilla ice cream, hot chocolate sauce & cashews.", "245.00", "1", "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80"},
        {"59", "20", "20", "Mangalore Classic Gudbud Sundae", "Three scoops layered with fresh fruits, jelly, nuts & strawberry coulis.", "215.00", "1", "https://images.unsplash.com/photo-1563729784474-d77dbb933a9e?auto=format&fit=crop&w=800&q=80"},
        {"60", "20", "20", "Belgian Chocolate Waffle Cone", "Double scoop Belgian dark chocolate ice cream in a crisp waffle cone.", "149.00", "1", "https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80"},
        {"61", "21", "21", "Dakhni Mutton Dum Biryani", "Slow-cooked Gosht dum biryani with fragrant spices, boiled egg & mirchi ka salan.", "399.00", "0", "https://images.unsplash.com/photo-1642821373181-696a54913e93?auto=format&fit=crop&w=800&q=80"},
        {"62", "21", "21", "Charcoal Chicken Seekh Kebab (6 pcs)", "Smoky skewered chicken seekh kebabs brushed with butter & chaat masala.", "279.00", "0", "https://images.unsplash.com/photo-1599487488170-d11ec9c172f0?auto=format&fit=crop&w=800&q=80"},
        {"63", "21", "21", "Mutton Haleem & Rumali Roti", "Slow-pounded wheat, lentils & tender mutton topped with fried onions & ghee.", "299.00", "0", "https://images.unsplash.com/photo-1555939594-58d7cb561ad1?auto=format&fit=crop&w=800&q=80"},
        {"64", "22", "22", "Dal Makhani & 2 Butter Naan Meal", "24-hour slow-simmered creamy black lentils served with 2 soft butter naans.", "249.00", "1", "https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80"},
        {"65", "22", "22", "Old Delhi Butter Chicken Rice Bowl", "Velvety makhani chicken gravy paired with fragrant jeera basmati rice.", "279.00", "0", "https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80"},
        {"66", "22", "22", "Amritsari Chole & Bhature Combo", "Spiced Punjabi chickpeas served with 2 fluffy golden bhaturas & pickle.", "219.00", "1", "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80"},
        {"67", "23", "23", "Wendy's Classic Chicken Melt Burger", "Juicy chicken fillet drenched in warm cheddar melt sauce & crispy onions.", "229.00", "0", "https://images.unsplash.com/photo-1586190848861-99aa4a171e90?auto=format&fit=crop&w=800&q=80"},
        {"68", "23", "23", "Nacho Cheese Crispy Veg Burger", "Crunchy veg patty topped with nacho chips, jalapenos & warm cheese sauce.", "169.00", "1", "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80"},
        {"69", "23", "23", "Loaded Cheesy Fries & Frosty", "Skin-on fries topped with cheddar cheese sauce & signature chocolate Frosty.", "189.00", "1", "https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80"},
        {"70", "24", "24", "2X Cheese & Paneer Tikka Pizza (10\")", "Double toppings of marinated paneer, red paprika, onions & extra mozzarella.", "379.00", "1", "https://images.unsplash.com/photo-1604382354936-07c5d9983bd3?auto=format&fit=crop&w=800&q=80"},
        {"71", "24", "24", "Double Pepperoni & Chicken Pizza (10\")", "Loaded 2X smoked chicken pepperoni, peri-peri chicken & herb crust.", "449.00", "0", "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80"},
        {"72", "24", "24", "Garlic Bread Exotica & Choco Lava", "Stuffed paneer garlic bread served with molten Belgian chocolate lava cake.", "229.00", "1", "https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80"},
        {"73", "25", "25", "Meghana Special Boneless Biryani", "Koramangala's legendary spicy Andhra boneless chicken biryani with raita.", "345.00", "0", "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80"},
        {"74", "25", "25", "Meghana Paneer Dum Biryani", "Soft paneer chunks slow-cooked in saffron-scented basmati rice.", "289.00", "1", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80"},
        {"75", "25", "25", "Andhra Chilli Chicken Boneless", "Fiery crisp chicken tossed with curry leaves and green chillies.", "295.00", "0", "https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80"},
        {"76", "26", "26", "All-American Cheese Burger", "Iconic double cheese burger with caramelised onions and house sauce.", "289.00", "0", "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=800&q=80"},
        {"77", "26", "26", "Ferrero Rocher Thick Shake", "Rich hazelnut chocolate milkshake topped with whipped cream.", "219.00", "1", "https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80"},
        {"78", "26", "26", "Sizzling Walnut Brownie", "Hot fudge brownie served with vanilla bean ice cream.", "229.00", "1", "https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=800&q=80"},
        {"79", "27", "27", "Sea Salt Caramel Latte", "Double shot Arabica espresso with salted caramel and velvety milk.", "215.00", "1", "https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=800&q=80"},
        {"80", "27", "27", "Avocado & Feta Sourdough Toast", "Toasted artisan sourdough topped with smashed avocado & cherry tomatoes.", "269.00", "1", "https://images.unsplash.com/photo-1540189549336-e6e99c3679fe?auto=format&fit=crop&w=800&q=80"},
        {"81", "27", "27", "French Butter Croissant", "Flaky golden laminated butter croissant baked fresh every morning.", "145.00", "1", "https://images.unsplash.com/photo-1567620905732-2d1ec7ab7445?auto=format&fit=crop&w=800&q=80"},
        {"82", "28", "28", "Peri-Peri Grilled Chicken Burger", "Flame-grilled chicken breast with peri-peri glaze in brioche bun.", "239.00", "0", "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?auto=format&fit=crop&w=800&q=80"},
        {"83", "28", "28", "Smoky BBQ Chicken Wings (6 pcs)", "Crispy chicken wings glazed in hickory smoked barbecue sauce.", "249.00", "0", "https://images.unsplash.com/photo-1626082927389-6cd097cdc6ec?auto=format&fit=crop&w=800&q=80"},
        {"84", "28", "28", "Crunchy Paneer Burger + Fries", "Golden fried spiced paneer patty with garlic mayo & crinkle fries.", "219.00", "1", "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80"},
        {"85", "29", "29", "Lazeez Bhuna Murgh Biryani", "Royal boneless chicken dum biryani layered with rosewater & cashews.", "369.00", "0", "https://images.unsplash.com/photo-1633945274405-b6c8069047b0?auto=format&fit=crop&w=800&q=80"},
        {"86", "29", "29", "Subz-e-Bahaar Veg Dum Biryani", "Garden vegetables & paneer slow-cooked in saffron-infused basmati.", "309.00", "1", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80"},
        {"87", "29", "29", "Royal Gulab Jamun (4 pcs)", "Warm saffron-cardamom infused khoya gulab jamuns.", "139.00", "1", "https://images.unsplash.com/photo-1563729784474-d77dbb933a9e?auto=format&fit=crop&w=800&q=80"},
        {"88", "30", "30", "Barbeque In A Box (Non-Veg)", "Tandoori chicken tikka, seekh kebab, butter chicken, biryani & brownies.", "699.00", "0", "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=800&q=80"},
        {"89", "30", "30", "Barbeque In A Box (Veg)", "Paneer tikka, Cajun spiced potatoes, dal makhani, biryani & gulab jamun.", "599.00", "1", "https://images.unsplash.com/photo-1567188040759-fb8a883dc6d8?auto=format&fit=crop&w=800&q=80"},
        {"90", "30", "30", "Crispy Corn & Cajun Potatoes", "Signature Barbeque Nation crispy corn and spicy creamy potatoes.", "249.00", "1", "https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80"},
        {"91", "31", "31", "Tender Coconut Family Tub (500ml)", "Made from real malai tender coconut bits, fresh milk & sugar.", "340.00", "1", "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80"},
        {"92", "31", "31", "Sitaphal Custard Apple Tub (500ml)", "Seasonal custard apple pulp churned into creamy ice cream.", "360.00", "1", "https://images.unsplash.com/photo-1563729784474-d77dbb933a9e?auto=format&fit=crop&w=800&q=80"},
        {"93", "31", "31", "Roasted Almond Double Scoop", "Crunchy California almonds roasted in butter with Belgian cream.", "165.00", "1", "https://images.unsplash.com/photo-1565958011703-44f9829ba187?auto=format&fit=crop&w=800&q=80"},
        {"94", "32", "32", "Desi Kulhad Masala Chai (Flask)", "Fresh ginger, cardamom & tulsi brewed Assam tea for 4 cups.", "199.00", "1", "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80"},
        {"95", "32", "32", "Mumbai Bun Maska + Chai Combo", "Soft sweet bun slathered with Amul butter & hot masala chai.", "149.00", "1", "https://images.unsplash.com/photo-1567620905732-2d1ec7ab7445?auto=format&fit=crop&w=800&q=80"},
        {"96", "32", "32", "Loaded Masala Cheese Maggi", "Hot street-style spiced noodles topped with melted cheddar.", "139.00", "1", "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80"},
        {"97", "33", "33", "Nizami Mutton Dum Biryani", "World-famous Hyderabadi mutton dum biryani with double ka meetha.", "419.00", "0", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80"},
        {"98", "33", "33", "Hyderabadi Chicken 65 Biryani", "Crispy spiced Chicken 65 pieces layered over fragrant dum rice.", "359.00", "0", "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80"},
        {"99", "33", "33", "Chicken Haleem Special", "Rich slow-cooked wheat & chicken delicacy topped with cashews.", "269.00", "0", "https://images.unsplash.com/photo-1555939594-58d7cb561ad1?auto=format&fit=crop&w=800&q=80"},
        {"100", "34", "34", "Belgian Chocolate Glass Shake", "Iconic Keventers thick dark chocolate milkshake in glass bottle.", "199.00", "1", "https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80"},
        {"101", "34", "34", "Kit-Kat Oreo Crumble Shake", "Blended vanilla ice cream with crunchy Kit-Kat and Oreo cookies.", "209.00", "1", "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80"},
        {"102", "34", "34", "Classic Cold Coffee Bottle", "Creamy frothy cold coffee blended with espresso & ice cream.", "179.00", "1", "https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=800&q=80"},
        {"103", "35", "35", "Delhi Special Chole Bhature", "2 giant fluffy bhaturas served with spicy Amritsari chole & pickle.", "195.00", "1", "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80"},
        {"104", "35", "35", "Royal Raj Kachori Chaat", "Crispy giant kachori filled with dahi, bhalla, sprouts & chutneys.", "165.00", "1", "https://images.unsplash.com/photo-1546833999-b9f581a1996d?auto=format&fit=crop&w=800&q=80"},
        {"105", "35", "35", "Deluxe North Indian Veg Thali", "Paneer butter masala, dal makhani, 2 naan, pulao, raita & gulab jamun.", "329.00", "1", "https://images.unsplash.com/photo-1540189549336-e6e99c3679fe?auto=format&fit=crop&w=800&q=80"},
        {"106", "36", "36", "Tandoori Murgh Butter Masala", "Char-grilled chicken simmered in rich tomato butter makhani gravy.", "449.00", "0", "https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80"},
        {"107", "36", "36", "Dal Punjab Grill & 2 Garlic Naan", "Slow-cooked black lentils finished with cream and garlic butter naan.", "369.00", "1", "https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80"},
        {"108", "36", "36", "Paneer Tikka Multani", "Stuffed cottage cheese marinated in spiced hung curd & grilled in tandoor.", "349.00", "1", "https://images.unsplash.com/photo-1567188040759-fb8a883dc6d8?auto=format&fit=crop&w=800&q=80"}
    };

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        Thread t = new Thread(() -> {
            try {
                runStartupSync();
            } finally {
                latch.countDown();
            }
        }, "cravekart-db-bootstrap");
        t.setDaemon(true);
        t.start();
        try {
            if (!latch.await(4, java.util.concurrent.TimeUnit.SECONDS)) {
                System.out.println("[CraveKart] DB startup sync continuing in background so HTTP port opens promptly.");
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private void runStartupSync() {
        SchemaMigrationListener.runAll();
        try (Connection conn = DBConnection.getConnection()) {
            if (needsUpgrade(conn)) {
                conn.setAutoCommit(false);
                try {
                    upsertRestaurants(conn);
                    upsertCategories(conn);
                    upsertMenuItems(conn);
                    seedExtendedMenuCatalog(conn);
                    syncCuisinesAndPureVegFlags(conn);
                    conn.commit();
                    System.out.println("[CraveKart] Synchronized 43 restaurants & 430+ menu items with truthful veg/cuisine flags.");
                } catch (SQLException e) {
                    conn.rollback();
                    System.err.println("[CraveKart] Startup sync warning: " + e.getMessage());
                } finally {
                    conn.setAutoCommit(true);
                }
                SchemaMigrationListener.runAll();
            }
            seedAdminFromEnv(conn);
        } catch (SQLException e) {
            System.err.println("[CraveKart] Startup DB check skipped: " + e.getMessage());
        }
    }

    private void seedAdminFromEnv(Connection conn) {
        String email = System.getenv("ADMIN_EMAIL");
        String password = System.getenv("ADMIN_PASSWORD");
        if (email == null || email.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            return;
        }
        String normEmail = email.trim().toLowerCase();
        try (PreparedStatement chk = conn.prepareStatement("SELECT user_id FROM users WHERE email = ?")) {
            chk.setString(1, normEmail);
            try (ResultSet rs = chk.executeQuery()) {
                if (!rs.next()) {
                    String hash = PasswordUtil.hashPassword(password);
                    try (PreparedStatement ins = conn.prepareStatement(
                            "INSERT INTO users (full_name, email, password_hash, role, is_active, email_verified, auth_provider) "
                            + "VALUES ('Platform Admin', ?, ?, 'ADMIN', TRUE, TRUE, 'ENV_SEED')")) {
                        ins.setString(1, normEmail);
                        ins.setString(2, hash);
                        ins.executeUpdate();
                        System.out.println("[CraveKart] Seeded ADMIN user from ADMIN_EMAIL environment variable.");
                    }
                }
            }
        } catch (SQLException ignored) {
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        com.fooddelivery.service.PartnerDispatchService.shutdown();
        DBConnection.shutdown();
    }

    private boolean needsUpgrade(Connection conn) throws SQLException {
        String sql = "SELECT "
                + "(SELECT COUNT(*) FROM restaurants) AS rest_cnt,"
                + "(SELECT COUNT(*) FROM menu_items) AS item_cnt,"
                + "(SELECT COUNT(*) FROM restaurant_cuisines) AS rc_cnt";
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt("rest_cnt") < 43 || rs.getInt("item_cnt") < 400 || rs.getInt("rc_cnt") < 40;
            }
        }
        return true;
    }

    private void upsertRestaurants(Connection conn) throws SQLException {
        String sql = "INSERT INTO restaurants (restaurant_id, owner_id, name, description, cuisine_type, phone, email, address, area, city, image_url, rating, rating_count, delivery_time_mins, min_order_amount, cost_for_two, is_pure_veg, is_promoted, offer_text, fssai_no, status, is_open, is_approved) "
                + "VALUES (?, 2, ?, ?, ?, '+91 8041234000', 'kitchen@cravewave.com', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'APPROVED', TRUE, TRUE) "
                + "AS new_r ON DUPLICATE KEY UPDATE "
                + "name = new_r.name, description = new_r.description, cuisine_type = new_r.cuisine_type, "
                + "address = new_r.address, area = new_r.area, city = new_r.city, image_url = new_r.image_url, "
                + "rating = new_r.rating, delivery_time_mins = new_r.delivery_time_mins, min_order_amount = new_r.min_order_amount, "
                + "cost_for_two = new_r.cost_for_two, is_pure_veg = new_r.is_pure_veg, is_promoted = new_r.is_promoted, "
                + "offer_text = new_r.offer_text, status = 'APPROVED'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String[] r : RESTAURANTS) {
                int rid = Integer.parseInt(r[0]);
                ps.setInt(1, rid);
                ps.setString(2, r[1]);
                ps.setString(3, r[2]);
                ps.setString(4, r[3]);
                ps.setString(5, r[4]);
                ps.setString(6, r[5]);
                ps.setString(7, r[6]);
                ps.setString(8, r[7]);
                ps.setBigDecimal(9, new BigDecimal(r[8]));
                ps.setInt(10, 140 + (rid * 37 % 420));
                ps.setInt(11, Integer.parseInt(r[9]));
                ps.setBigDecimal(12, new BigDecimal(r[10]));
                ps.setBigDecimal(13, new BigDecimal(r[11]));
                ps.setBoolean(14, PURE_VEG_IDS.contains(rid));
                ps.setBoolean(15, "1".equals(r[13]));
                ps.setString(16, r[12].isEmpty() ? null : r[12]);
                ps.setString(17, "11226334000" + String.format("%03d", rid));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void upsertCategories(Connection conn) throws SQLException {
        String sql = "INSERT INTO menu_categories (category_id, restaurant_id, name, display_order) VALUES (?, ?, ?, 1) "
                + "AS new_c ON DUPLICATE KEY UPDATE restaurant_id = new_c.restaurant_id, name = new_c.name";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String[] c : CATEGORIES) {
                ps.setInt(1, Integer.parseInt(c[0]));
                ps.setInt(2, Integer.parseInt(c[1]));
                ps.setString(3, c[2]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void upsertMenuItems(Connection conn) throws SQLException {
        String sql = "INSERT INTO menu_items (item_id, restaurant_id, category_id, name, description, price, is_veg, is_available, image_url, is_bestseller) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, TRUE, ?, ?) "
                + "AS new_mi ON DUPLICATE KEY UPDATE "
                + "restaurant_id = new_mi.restaurant_id, category_id = new_mi.category_id, name = new_mi.name, "
                + "description = new_mi.description, price = new_mi.price, is_veg = new_mi.is_veg, image_url = new_mi.image_url, is_bestseller = new_mi.is_bestseller";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String[] m : CORE_MENU_ITEMS) {
                int itemId = Integer.parseInt(m[0]);
                ps.setInt(1, itemId);
                ps.setInt(2, Integer.parseInt(m[1]));
                ps.setInt(3, Integer.parseInt(m[2]));
                ps.setString(4, m[3]);
                ps.setString(5, m[4]);
                ps.setBigDecimal(6, new BigDecimal(m[5]));
                ps.setBoolean(7, "1".equals(m[6]));
                ps.setString(8, m[7]);
                ps.setBoolean(9, itemId % 3 == 1);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedExtendedMenuCatalog(Connection conn) throws SQLException {
        String countSql = "SELECT restaurant_id, COUNT(*) FROM menu_items GROUP BY restaurant_id";
        String insertSql = "INSERT INTO menu_items (item_id, restaurant_id, category_id, name, description, price, is_veg, is_egg, is_vegan, is_jain, cuisine_tag, is_bestseller, spice_level, calories, is_available, image_url) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, TRUE, ?) "
                + "AS nm ON DUPLICATE KEY UPDATE name = nm.name, price = nm.price, is_veg = nm.is_veg, is_egg = nm.is_egg, is_vegan = nm.is_vegan, is_jain = nm.is_jain, cuisine_tag = nm.cuisine_tag";

        String[][] genericSidesVeg = {
            {"Masala Nimbu Shikanji Cooler", "Chilled fresh lime cooler spiced with roasted cumin & black salt.", "89.00", "Beverages", "MILD", "95", "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80", "1", "1"},
            {"Roasted Corn & Herb Salad Cup", "Fresh sweet corn tossed with herb olive dressing & crisp greens.", "139.00", "Healthy", "MILD", "210", "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80", "1", "1"},
            {"Crispy Peri-Peri Crunch Sides", "Golden crispy house sides seasoned with signature house spices.", "149.00", "Snacks", "MEDIUM", "320", "https://images.unsplash.com/photo-1630383249896-424e482df921?auto=format&fit=crop&w=800&q=80", "1", "0"}
        };

        java.util.Map<Integer, Integer> existingCounts = new java.util.HashMap<>();
        try (PreparedStatement psCnt = conn.prepareStatement(countSql);
             ResultSet rs = psCnt.executeQuery()) {
            while (rs.next()) {
                existingCounts.put(rs.getInt(1), rs.getInt(2));
            }
        }

        int nextId = 201;
        try (PreparedStatement psIns = conn.prepareStatement(insertSql)) {
            for (String[] r : RESTAURANTS) {
                int rid = Integer.parseInt(r[0]);
                boolean pureVeg = PURE_VEG_IDS.contains(rid);
                String cLow = r[3].toLowerCase();
                String primaryCuisine = r[3].split(",")[0].trim();
                String brandPrefix = r[1].split("[- ]")[0];

                java.util.List<String[]> pool = new java.util.ArrayList<>();
                if (cLow.contains("biryani")) {
                    pool.add(new String[]{"Subz Paneer Dum Biryani", "Aromatic saffron basmati cooked with spiced paneer & mint.", "279.00", "Biryani", "MEDIUM", "520", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    pool.add(new String[]{"Hyderabadi Soy & Jackfruit Biryani", "Fragrant slow-sealed basmati rice with tender masala chunks & salan.", "259.00", "Biryani", "HOT", "490", "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    if (!pureVeg) {
                        pool.add(new String[]{"Hyderabadi Chicken Fry Piece Biryani", "Roasted spiced chicken fillets layered over dum saffron rice.", "339.00", "Biryani", "HOT", "640", "https://images.unsplash.com/photo-1633945274405-b6c8069047b0?auto=format&fit=crop&w=800&q=80", "0", "0", "0"});
                        pool.add(new String[]{"Egg Masala Roast Dum Biryani", "Two spiced boiled eggs tucked inside aromatic dum rice & gravy.", "269.00", "Biryani", "MEDIUM", "560", "https://images.unsplash.com/photo-1589302168068-964664d93dc0?auto=format&fit=crop&w=800&q=80", "0", "1", "0"});
                    }
                }
                if (cLow.contains("pizza")) {
                    pool.add(new String[]{"Classic Margherita Hand-Tossed Pizza", "San Marzano herb tomato sauce and creamy mozzarella.", "249.00", "Pizzas", "MILD", "540", "https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    pool.add(new String[]{"Farmhouse Roast Veggie Pizza", "Bell peppers, mushrooms, olives & bubbling cheese burst.", "329.00", "Pizzas", "MEDIUM", "610", "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    if (!pureVeg) {
                        pool.add(new String[]{"Smoked Chicken Tikka Pizza", "Char-grilled chicken tikka, onion & mozzarella over crisp base.", "399.00", "Pizzas", "MEDIUM", "660", "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80", "0", "0", "0"});
                    }
                }
                if (cLow.contains("burger") || cLow.contains("wrap") || cLow.contains("sandwich")) {
                    pool.add(new String[]{"Crispy Paneer Herb Crunch Burger", "Spiced cottage cheese fillet, pickled gherkins & chipotle cream.", "179.00", "Burgers", "MEDIUM", "450", "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    pool.add(new String[]{"Loaded Cheesy Jalapeno Wrap", "Grilled tortilla wrap with spiced veg patty & liquid cheddar.", "169.00", "Wraps", "MEDIUM", "410", "https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    if (!pureVeg) {
                        pool.add(new String[]{"Double Flame-Grilled Chicken Burger", "Twin flame-seared chicken patties with house smoky sauce.", "259.00", "Burgers", "MEDIUM", "590", "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80", "0", "0", "0"});
                        pool.add(new String[]{"Sunny Egg & Cheese Melt Muffin", "Fluffy herb-seasoned folded egg with melted cheese slice.", "149.00", "Breakfast", "MILD", "330", "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=800&q=80", "0", "1", "0"});
                    }
                }
                if (cLow.contains("south indian") || cLow.contains("north indian") || cLow.contains("chaat") || cLow.contains("punjabi")) {
                    pool.add(new String[]{"Royal Paneer Butter Masala & Naan", "Velvety tomato makhani paneer served with 2 flaky butter naans.", "269.00", "North Indian", "MEDIUM", "580", "https://images.unsplash.com/photo-1567188040759-fb8a883dc6d8?auto=format&fit=crop&w=800&q=80", "1", "0", "1"});
                    pool.add(new String[]{"Crisp Podi Rava Masala Dosa", "Roasted semolina crepe spiced with gunpowder lentil podi.", "149.00", "South Indian", "MEDIUM", "360", "https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=800&q=80", "1", "0", "1"});
                    pool.add(new String[]{"Signature Homestyle Thali Bowl", "Daily comfort meal with dal, sabzi, rice, phulkas & sweet.", "229.00", primaryCuisine, "MILD", "550", "https://images.unsplash.com/photo-1546833999-b9f581a1996d?auto=format&fit=crop&w=800&q=80", "1", "0", "1"});
                    if (!pureVeg) {
                        pool.add(new String[]{"Tandoori Chicken Tikka & Mint Chutney", "Succulent bone-in tandoori roast marinated in Kashmiri spices.", "319.00", "Kebabs", "HOT", "490", "https://images.unsplash.com/photo-1599487488170-d11ec9c172f0?auto=format&fit=crop&w=800&q=80", "0", "0", "0"});
                    }
                }
                if (cLow.contains("bakery") || cLow.contains("dessert") || cLow.contains("waffle") || cLow.contains("ice cream") || cLow.contains("cafe") || cLow.contains("coffee")) {
                    pool.add(new String[]{"Belgian Dark Choco Truffle Pastry", "Rich 70% dark chocolate ganache slice over moist cocoa sponge.", "165.00", "Desserts", "MILD", "350", "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    pool.add(new String[]{"Hazelnut Praline Iced Latte", "Single-origin cold brew shaken with roasted hazelnut milk.", "189.00", "Beverages", "MILD", "220", "https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    pool.add(new String[]{"Salted Caramel Sundae Tub", "Whipped creamery ice cream swirled with warm salted caramel.", "209.00", "Ice Cream", "MILD", "390", "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                }
                if (cLow.contains("chinese") || cLow.contains("momo") || cLow.contains("asian")) {
                    pool.add(new String[]{"Chilli Garlic Veg Hakka Noodles", "High-flame wok noodles tossed with peppers & crisp scallions.", "219.00", "Chinese", "HOT", "440", "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    pool.add(new String[]{"Crispy Veg Manchurian Gravy Bowl", "Wok-tossed vegetable dumplings in dark soy-garlic glaze.", "229.00", "Chinese", "MEDIUM", "460", "https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80", "1", "0", "0"});
                    if (!pureVeg) {
                        pool.add(new String[]{"Schezwan Pepper Chicken Dimsums", "Juicy steamed chicken momos glazed with red garlic oil.", "209.00", "Momos", "HOT", "370", "https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=800&q=80", "0", "0", "0"});
                    }
                }
                for (String[] g : genericSidesVeg) {
                    pool.add(new String[]{g[0], g[1], g[2], g[3], g[4], g[5], g[6], "1", "0", g[7]});
                }

                int existing = existingCounts.getOrDefault(rid, 0);
                int needed = Math.max(0, 10 - existing);
                for (int idx = 0; idx < needed; idx++) {
                    int iid = nextId++;
                    String[] t = pool.get(idx % pool.size());
                    boolean isVegItem = "1".equals(t[7]);
                    if (pureVeg) isVegItem = true;
                    boolean isEggItem = !pureVeg && "1".equals(t[8]);
                    boolean isVegan = isVegItem && (idx % 3 == 1);
                    boolean isJain = pureVeg && "1".equals(t[9]);

                    psIns.setInt(1, iid);
                    psIns.setInt(2, rid);
                    psIns.setInt(3, rid);
                    psIns.setString(4, brandPrefix + " " + t[0] + (idx >= pool.size() ? (" #" + (idx + 1)) : ""));
                    psIns.setString(5, t[1]);
                    psIns.setBigDecimal(6, new BigDecimal(t[2]));
                    psIns.setBoolean(7, isVegItem);
                    psIns.setBoolean(8, isEggItem);
                    psIns.setBoolean(9, isVegan);
                    psIns.setBoolean(10, isJain);
                    psIns.setString(11, t[3]);
                    psIns.setBoolean(12, idx == 0);
                    psIns.setString(13, t[4]);
                    psIns.setInt(14, Integer.parseInt(t[5]));
                    psIns.setString(15, t[6]);
                    psIns.addBatch();
                }
            }
            psIns.executeBatch();
        }
    }

    private void syncCuisinesAndPureVegFlags(Connection conn) throws SQLException {
        String rcSql = "INSERT IGNORE INTO restaurant_cuisines (restaurant_id, cuisine_name) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(rcSql)) {
            for (String[] r : RESTAURANTS) {
                int rid = Integer.parseInt(r[0]);
                for (String c : r[3].split(",")) {
                    String trimmed = c.trim();
                    if (!trimmed.isEmpty()) {
                        ps.setInt(1, rid);
                        ps.setString(2, trimmed);
                        ps.addBatch();
                    }
                }
            }
            ps.executeBatch();
        }
    }
}
