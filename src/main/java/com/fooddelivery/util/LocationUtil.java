package com.fooddelivery.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core Java geospatial helper using the Haversine formula to compute
 * real distances (km), dynamic ETAs, city coordinates, and live rider GPS positions.
 */
public final class LocationUtil {

    public static final double DEFAULT_LAT = 12.9166;
    public static final double DEFAULT_LNG = 77.6101;

    private static final Map<Integer, double[]> LIVE_RIDER_COORDS = new ConcurrentHashMap<>();

    // Coordinates for all 36 restaurants across Bengaluru, Mumbai, Hyderabad, and Delhi NCR
    private static final double[][] RESTAURANT_COORDS = {
        {12.9166, 77.6101}, // 1 McDonald's (BTM)
        {12.9149, 77.6092}, // 2 Andhra Gunpowder (BTM)
        {12.9182, 77.6128}, // 3 Faasos (BTM 1st Stage)
        {12.9134, 77.6064}, // 4 Bakingo (BTM)
        {12.9175, 77.6152}, // 5 Theobroma (BTM)
        {12.9122, 77.6098}, // 6 Belgian Waffle (BTM 2nd Stage)
        {12.9161, 77.6054}, // 7 Domino's (BTM)
        {12.9110, 77.6135}, // 8 La Pino'z (BTM)
        {12.9190, 77.6085}, // 9 Pizza Hut (BTM)
        {12.9154, 77.6140}, // 10 KFC (BTM)
        {12.9138, 77.6080}, // 11 A2B (BTM)
        {12.9178, 77.6114}, // 12 Subway (BTM)
        {12.9105, 77.6106}, // 13 Beijing Bites (BTM)
        {12.9168, 77.6070}, // 14 Burger King (BTM)
        {12.9145, 77.6122}, // 15 Wow! Momo (BTM)
        {12.9201, 77.6118}, // 16 ZAZA (BTM)
        {12.9129, 77.6148}, // 17 Frozen Bottle (BTM)
        {12.9158, 77.6164}, // 18 WeFit (BTM)
        {12.9188, 77.6059}, // 19 Mani's (BTM)
        {12.9140, 77.6095}, // 20 Polar Bear (BTM)
        {12.9171, 77.6139}, // 21 Sharief Bhai (BTM)
        {12.9195, 77.6103}, // 22 NH1 Bowls (BTM)
        {12.9162, 77.6042}, // 23 Wendy's (BTM)
        {12.9117, 77.6074}, // 24 MOJO Pizza (BTM)
        {12.9345, 77.6165}, // 25 Meghana Foods (Koramangala)
        {12.9338, 77.6229}, // 26 Truffles (Koramangala)
        {12.9784, 77.6408}, // 27 Third Wave Coffee (Indiranagar)
        {12.9121, 77.6446}, // 28 Leon's Burgers & Wings (HSR Layout)
        {12.9698, 77.7499}, // 29 Behrouz Biryani (Whitefield)
        {12.9716, 77.6412}, // 30 Barbeque Nation (Indiranagar)
        {19.0596, 72.8295}, // 31 Natural Ice Cream (Bandra West, Mumbai)
        {19.1136, 72.8697}, // 32 Chaayos (Andheri East, Mumbai)
        {17.4401, 78.3489}, // 33 Paradise Biryani (Gachibowli, Hyderabad)
        {17.4435, 78.3772}, // 34 Keventers (Hitech City, Hyderabad)
        {28.6315, 77.2167}, // 35 Bikanervala (Connaught Place, Delhi NCR)
        {28.5245, 77.2066}, // 36 Punjab Grill (Saket, Delhi NCR)
        {13.0068, 77.5813}, // 37 Sattvam Pure Veg (Sadashivanagar, Bengaluru)
        {12.9552, 77.5855}, // 38 MTR 1924 (Lalbagh Rd, Bengaluru)
        {12.9299, 77.5848}, // 39 Cream Stone (Jayanagar, Bengaluru)
        {18.9220, 72.8318}, // 40 Kailash Parbat (Colaba, Mumbai)
        {28.6328, 77.2197}, // 41 Haldiram's (Connaught Place, Delhi NCR)
        {12.9116, 77.6389}, // 42 Oven Story Pizza (HSR Layout, Bengaluru)
        {12.9762, 77.6431}  // 43 1441 Pizzeria (Indiranagar, Bengaluru)
    };

    private LocationUtil() {
    }

    public static double[] getRestaurantCoords(int restaurantId) {
        if (restaurantId >= 1 && restaurantId <= RESTAURANT_COORDS.length) {
            return RESTAURANT_COORDS[restaurantId - 1];
        }
        double offsetLat = ((restaurantId % 7) - 3) * 0.004;
        double offsetLng = ((restaurantId % 5) - 2) * 0.004;
        return new double[]{DEFAULT_LAT + offsetLat, DEFAULT_LNG + offsetLng};
    }

    public static double[] resolveCityFallbackCoords(String area, String city) {
        String combined = ((area != null ? area : "") + " " + (city != null ? city : "")).toLowerCase();
        if (combined.contains("koramangala")) return new double[]{12.9352, 77.6245};
        if (combined.contains("indiranagar")) return new double[]{12.9784, 77.6408};
        if (combined.contains("hsr")) return new double[]{12.9121, 77.6446};
        if (combined.contains("whitefield")) return new double[]{12.9698, 77.7499};
        if (combined.contains("jayanagar")) return new double[]{12.9308, 77.5838};
        if (combined.contains("mg road")) return new double[]{12.9756, 77.6066};
        if (combined.contains("mumbai") || combined.contains("bandra") || combined.contains("andheri")) return new double[]{19.0760, 72.8777};
        if (combined.contains("hyderabad") || combined.contains("hitech") || combined.contains("gachibowli")) return new double[]{17.4401, 78.3489};
        if (combined.contains("delhi") || combined.contains("noida") || combined.contains("gurgaon")) return new double[]{28.6139, 77.2090};
        if (combined.contains("pune")) return new double[]{18.5204, 73.8567};
        if (combined.contains("chennai")) return new double[]{13.0827, 80.2707};
        return new double[]{DEFAULT_LAT, DEFAULT_LNG};
    }

    public static double calculateDistanceKm(double lat1, double lng1, double lat2, double lng2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        double km = R * c;
        return Math.round(km * 10.0) / 10.0;
    }

    public static int estimateEtaMins(double distanceKm, int basePrepMins) {
        int travel = (int) Math.round(distanceKm * 4.2);
        int total = basePrepMins + travel;
        if (total < 12) total = 12;
        if (total > 65) total = 65;
        return total;
    }

    private static final Map<Integer, Double> LIVE_RIDER_BEARING = new ConcurrentHashMap<>();

    public static void updateRiderLocation(int orderId, double lat, double lng) {
        double[] prev = LIVE_RIDER_COORDS.get(orderId);
        if (prev != null && (Math.abs(prev[0] - lat) > 1e-6 || Math.abs(prev[1] - lng) > 1e-6)) {
            LIVE_RIDER_BEARING.put(orderId, calculateBearingDegrees(prev[0], prev[1], lat, lng));
        }
        LIVE_RIDER_COORDS.put(orderId, new double[]{lat, lng});
    }

    public static boolean hasLiveLocation(int orderId) {
        return LIVE_RIDER_COORDS.containsKey(orderId);
    }

    public static void updateRiderLocation(int orderId, double lat, double lng, double bearing) {
        double[] prev = LIVE_RIDER_COORDS.get(orderId);
        if (bearing >= 0.0 && bearing <= 360.0) {
            LIVE_RIDER_BEARING.put(orderId, bearing);
        } else if (prev != null && (Math.abs(prev[0] - lat) > 1e-6 || Math.abs(prev[1] - lng) > 1e-6)) {
            LIVE_RIDER_BEARING.put(orderId, calculateBearingDegrees(prev[0], prev[1], lat, lng));
        }
        LIVE_RIDER_COORDS.put(orderId, new double[]{lat, lng});
    }

    public static double getRiderBearing(int orderId) {
        return LIVE_RIDER_BEARING.getOrDefault(orderId, 0.0);
    }

    public static double calculateBearingDegrees(double lat1, double lng1, double lat2, double lng2) {
        double p1 = Math.toRadians(lat1);
        double p2 = Math.toRadians(lat2);
        double dl = Math.toRadians(lng2 - lng1);
        double y = Math.sin(dl) * Math.cos(p2);
        double x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl);
        return (Math.toDegrees(Math.atan2(y, x)) + 360.0) % 360.0;
    }

    public static double[] getRiderLocation(int orderId, int restaurantId, String orderStatus, double custLat, double custLng) {
        double[] live = LIVE_RIDER_COORDS.get(orderId);
        if (live != null) {
            return live;
        }
        double[] rest = getRestaurantCoords(restaurantId);
        double fraction;
        if ("READY".equals(orderStatus)) fraction = 0.08;
        else if ("PREPARING".equals(orderStatus)) fraction = 0.05;
        else if ("PICKED_UP".equals(orderStatus)) fraction = 0.22;
        else if ("OUT_FOR_DELIVERY".equals(orderStatus)) fraction = 0.58;
        else if ("NEARBY".equals(orderStatus)) fraction = 0.90;
        else if ("DELIVERED".equals(orderStatus)) fraction = 1.0;
        else fraction = 0.0;

        double lat = rest[0] + (custLat - rest[0]) * fraction;
        double lng = rest[1] + (custLng - rest[1]) * fraction;
        return new double[]{lat, lng};
    }
}
