package com.fooddelivery.service;

import com.fooddelivery.model.Restaurant;
import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.LocationUtil;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Provider-abstracted geospatial service wrapping OpenStreetMap + Nominatim + OSRM
 * (with clean configuration swap hook for Google Maps via cravekart.properties).
 */
public final class MapService {

    public static final class RouteEstimate {
        private final double distanceKm;
        private final int travelMins;
        private final List<double[]> polyline; // [lat, lng]
        private final String provider;

        public RouteEstimate(double distanceKm, int travelMins, List<double[]> polyline, String provider) {
            this.distanceKm = distanceKm;
            this.travelMins = travelMins;
            this.polyline = polyline;
            this.provider = provider;
        }

        public double getDistanceKm() { return distanceKm; }
        public int getTravelMins() { return travelMins; }
        public List<double[]> getPolyline() { return polyline; }
        public String getProvider() { return provider; }
    }

    private static final class CachedRoute {
        final RouteEstimate route;
        final long expiresAt;
        CachedRoute(RouteEstimate route, long ttlMs) {
            this.route = route;
            this.expiresAt = System.currentTimeMillis() + ttlMs;
        }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(2200))
            .build();
    private static final Map<String, CachedRoute> ROUTE_CACHE = new ConcurrentHashMap<>();
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    private static final Pattern ROUTE_DIST_PATTERN = Pattern.compile("\"distance\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern ROUTE_DUR_PATTERN = Pattern.compile("\"duration\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern COORD_PAIR_PATTERN = Pattern.compile("\\[\\s*(-?[0-9]+(?:\\.[0-9]+)?)\\s*,\\s*(-?[0-9]+(?:\\.[0-9]+)?)\\s*\\]");

    private MapService() {
    }

    public static String getActiveProvider() {
        return AppConfig.getMapProvider();
    }

    public static double[] resolveRestaurantLatLng(Restaurant r) {
        if (r != null && r.getLatitude() != null && r.getLongitude() != null
                && (r.getLatitude() != 0.0 || r.getLongitude() != 0.0)) {
            return new double[]{r.getLatitude(), r.getLongitude()};
        }
        int id = (r != null) ? r.getRestaurantId() : 1;
        return LocationUtil.getRestaurantCoords(id);
    }

    public static double getDeliveryRadiusKm(Restaurant r) {
        if (r != null && r.getDeliveryRadiusKm() > 0) {
            return r.getDeliveryRadiusKm();
        }
        return AppConfig.getDouble("map.defaultRadiusKm", 8.5);
    }

    public static double calculateDistanceKm(double lat1, double lng1, double lat2, double lng2) {
        return LocationUtil.calculateDistanceKm(lat1, lng1, lat2, lng2);
    }

    public static boolean isServiceable(Restaurant r, double userLat, double userLng) {
        double[] restCoords = resolveRestaurantLatLng(r);
        double dist = calculateDistanceKm(restCoords[0], restCoords[1], userLat, userLng);
        return dist <= getDeliveryRadiusKm(r);
    }

    public static int calculateTotalEtaMins(int prepTimeMins, int travelMins) {
        int safePrep = prepTimeMins > 0 ? prepTimeMins : 15;
        int safeTravel = Math.max(2, travelMins);
        return Math.max(12, safePrep + safeTravel);
    }

    public static int estimateListEtaMins(int prepTimeMins, double straightKm) {
        int travelMins = Math.max(3, (int) Math.round(straightKm * 3.8));
        return calculateTotalEtaMins(prepTimeMins, travelMins);
    }

    /**
     * Fetches driving route via configured provider (OSRM by default; falls back gracefully
     * to road-factored Haversine geometry if OSRM is unreachable or timed out).
     */
    public static RouteEstimate getRouteEstimate(double fromLat, double fromLng, double toLat, double toLng) {
        String key = String.format(Locale.US, "%.4f,%.4f->%.4f,%.4f", fromLat, fromLng, toLat, toLng);
        CachedRoute cached = ROUTE_CACHE.get(key);
        if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
            return cached.route;
        }

        RouteEstimate est = null;
        if ("OSM_OSRM".equals(getActiveProvider())) {
            est = fetchOsrmRoute(fromLat, fromLng, toLat, toLng);
        }
        if (est == null) {
            est = buildFallbackRoute(fromLat, fromLng, toLat, toLng);
        }
        ROUTE_CACHE.put(key, new CachedRoute(est, CACHE_TTL_MS));
        return est;
    }

    private static RouteEstimate fetchOsrmRoute(double fromLat, double fromLng, double toLat, double toLng) {
        try {
            String baseUrl = AppConfig.get("map.osrm.baseUrl", "https://router.project-osrm.org");
            String url = String.format(Locale.US,
                    "%s/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                    baseUrl, fromLng, fromLat, toLng, toLat);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(2600))
                    .header("User-Agent", "CraveKart/2.0 (food-delivery-platform)")
                    .GET()
                    .build();

            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200 && resp.body() != null && resp.body().contains("\"Ok\"")) {
                String body = resp.body();
                Matcher dm = ROUTE_DIST_PATTERN.matcher(body);
                Matcher tm = ROUTE_DUR_PATTERN.matcher(body);
                if (dm.find() && tm.find()) {
                    double meters = Double.parseDouble(dm.group(1));
                    double seconds = Double.parseDouble(tm.group(1));
                    double distKm = Math.round((meters / 1000.0) * 10.0) / 10.0;
                    int mins = Math.max(2, (int) Math.round(seconds / 60.0));

                    List<double[]> poly = new ArrayList<>();
                    int coordsIdx = body.indexOf("\"coordinates\"");
                    if (coordsIdx > 0) {
                        int arrStart = body.indexOf("[[", coordsIdx);
                        int arrEnd = body.indexOf("]]", arrStart);
                        if (arrStart > 0 && arrEnd > arrStart) {
                            String slice = body.substring(arrStart, arrEnd + 2);
                            Matcher pm = COORD_PAIR_PATTERN.matcher(slice);
                            while (pm.find()) {
                                double lng = Double.parseDouble(pm.group(1));
                                double lat = Double.parseDouble(pm.group(2));
                                poly.add(new double[]{lat, lng});
                            }
                        }
                    }
                    if (poly.size() < 2) {
                        poly.add(new double[]{fromLat, fromLng});
                        poly.add(new double[]{toLat, toLng});
                    }
                    return new RouteEstimate(distKm, mins, poly, "OSRM");
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static RouteEstimate buildFallbackRoute(double fromLat, double fromLng, double toLat, double toLng) {
        double directKm = calculateDistanceKm(fromLat, fromLng, toLat, toLng);
        double roadKm = Math.round(directKm * 1.28 * 10.0) / 10.0;
        int travelMins = Math.max(2, (int) Math.round(roadKm * 3.6));
        List<double[]> poly = new ArrayList<>();
        int steps = 10;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double curve = Math.sin(t * Math.PI) * 0.0012;
            poly.add(new double[]{
                    fromLat + (toLat - fromLat) * t + curve,
                    fromLng + (toLng - fromLng) * t - curve
            });
        }
        return new RouteEstimate(roadKm, travelMins, poly, "HAVERSINE_FALLBACK");
    }

    public static String proxyNominatimSearch(String query) {
        try {
            String base = AppConfig.get("map.nominatim.baseUrl", "https://nominatim.openstreetmap.org");
            String url = base + "/search?format=json&addressdetails=1&limit=6&countrycodes=in&q="
                    + URLEncoder.encode(query, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(2600))
                    .header("User-Agent", "CraveKart/2.0 (support@cravekart.local)")
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                return resp.body();
            }
        } catch (Exception ignored) {
        }
        return "[]";
    }

    public static String proxyNominatimReverse(double lat, double lng) {
        try {
            String base = AppConfig.get("map.nominatim.baseUrl", "https://nominatim.openstreetmap.org");
            String url = String.format(Locale.US, "%s/reverse?format=json&addressdetails=1&lat=%.6f&lon=%.6f", base, lat, lng);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(2600))
                    .header("User-Agent", "CraveKart/2.0 (support@cravekart.local)")
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                return resp.body();
            }
        } catch (Exception ignored) {
        }
        return "{}";
    }
}
