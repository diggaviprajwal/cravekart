package com.fooddelivery.controller;

import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.service.MapService;
import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

/**
 * REST/JSON geospatial gateway powering MapService JS:
 * routing (OSRM), geocoding/reverse (Nominatim), restaurant bounds search, and provider config.
 */
@WebServlet("/api/map")
public class MapApiServlet extends HttpServlet {

    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String action = ValidationUtil.trimOrNull(req.getParameter("action"));
        resp.setContentType("application/json;charset=UTF-8");

        if ("config".equals(action)) {
            String provider = MapService.getActiveProvider();
            resp.getWriter().write("{"
                    + "\"ok\":true,"
                    + "\"provider\":" + JsonUtil.quote(provider) + ","
                    + "\"googleKeyConfigured\":" + (!AppConfig.get("map.google.api.key", "").isEmpty()) + ","
                    + "\"tileUrl\":\"https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png\""
                    + "}");
            return;
        }

        if ("route".equals(action)) {
            double fromLat = parseDouble(req.getParameter("fromLat"), 12.9166);
            double fromLng = parseDouble(req.getParameter("fromLng"), 77.6101);
            double toLat = parseDouble(req.getParameter("toLat"), 12.9266);
            double toLng = parseDouble(req.getParameter("toLng"), 77.6201);
            int prepMins = ValidationUtil.parseInt(req.getParameter("prepMins"), 15);
            double radiusKm = parseDouble(req.getParameter("radiusKm"), 8.5);

            MapService.RouteEstimate est = MapService.getRouteEstimate(fromLat, fromLng, toLat, toLng);
            double directKm = MapService.calculateDistanceKm(fromLat, fromLng, toLat, toLng);
            boolean serviceable = directKm <= radiusKm;
            int totalEta = MapService.calculateTotalEtaMins(prepMins, est.getTravelMins());

            StringBuilder pts = new StringBuilder("[");
            List<double[]> poly = est.getPolyline();
            for (int i = 0; i < poly.size(); i++) {
                if (i > 0) pts.append(",");
                pts.append("[").append(poly.get(i)[0]).append(",").append(poly.get(i)[1]).append("]");
            }
            pts.append("]");

            resp.getWriter().write("{"
                    + "\"ok\":true,"
                    + "\"distanceKm\":" + est.getDistanceKm() + ","
                    + "\"directKm\":" + directKm + ","
                    + "\"travelMins\":" + est.getTravelMins() + ","
                    + "\"etaMins\":" + totalEta + ","
                    + "\"serviceable\":" + serviceable + ","
                    + "\"radiusKm\":" + radiusKm + ","
                    + "\"provider\":" + JsonUtil.quote(est.getProvider()) + ","
                    + "\"geometry\":" + pts
                    + "}");
            return;
        }

        if ("geocode".equals(action)) {
            String q = ValidationUtil.trimOrNull(req.getParameter("q"));
            if (q == null || q.length() < 2) {
                resp.getWriter().write("[]");
                return;
            }
            resp.getWriter().write(MapService.proxyNominatimSearch(q));
            return;
        }

        if ("reverse".equals(action)) {
            double lat = parseDouble(req.getParameter("lat"), 12.9166);
            double lng = parseDouble(req.getParameter("lng"), 77.6101);
            resp.getWriter().write(MapService.proxyNominatimReverse(lat, lng));
            return;
        }

        if ("nearby".equals(action)) {
            HttpSession session = req.getSession(false);
            double userLat = (session != null && session.getAttribute("userLat") instanceof Double)
                    ? (Double) session.getAttribute("userLat") : 12.9166;
            double userLng = (session != null && session.getAttribute("userLng") instanceof Double)
                    ? (Double) session.getAttribute("userLng") : 77.6101;

            Double south = parseNullableDouble(req.getParameter("south"));
            Double north = parseNullableDouble(req.getParameter("north"));
            Double west = parseNullableDouble(req.getParameter("west"));
            Double east = parseNullableDouble(req.getParameter("east"));

            try {
                List<Restaurant> all = restaurantDAO.getApprovedRestaurants();
                StringBuilder arr = new StringBuilder("[");
                boolean first = true;
                for (Restaurant r : all) {
                    double[] rc = MapService.resolveRestaurantLatLng(r);
                    if (south != null && north != null && west != null && east != null) {
                        if (rc[0] < south || rc[0] > north || rc[1] < west || rc[1] > east) {
                            continue;
                        }
                    }
                    double dist = MapService.calculateDistanceKm(userLat, userLng, rc[0], rc[1]);
                    double rad = MapService.getDeliveryRadiusKm(r);
                    boolean serviceable = dist <= rad;
                    int eta = MapService.estimateListEtaMins(r.getDeliveryTimeMins(), dist);
                    if (!first) arr.append(",");
                    first = false;
                    arr.append("{")
                            .append("\"id\":").append(r.getRestaurantId()).append(",")
                            .append("\"name\":").append(JsonUtil.quote(r.getName())).append(",")
                            .append("\"cuisine\":").append(JsonUtil.quote(r.getCuisineType())).append(",")
                            .append("\"city\":").append(JsonUtil.quote(r.getCity())).append(",")
                            .append("\"address\":").append(JsonUtil.quote(r.getAddress())).append(",")
                            .append("\"imageUrl\":").append(JsonUtil.quote(r.getImageUrl())).append(",")
                            .append("\"rating\":").append(r.getRating()).append(",")
                            .append("\"lat\":").append(rc[0]).append(",")
                            .append("\"lng\":").append(rc[1]).append(",")
                            .append("\"radiusKm\":").append(rad).append(",")
                            .append("\"distanceKm\":").append(dist).append(",")
                            .append("\"etaMins\":").append(eta).append(",")
                            .append("\"open\":").append(r.isOpen()).append(",")
                            .append("\"serviceable\":").append(serviceable)
                            .append("}");
                }
                arr.append("]");
                resp.getWriter().write("{\"ok\":true,\"userLat\":" + userLat + ",\"userLng\":" + userLng + ",\"restaurants\":" + arr + "}");
            } catch (SQLException e) {
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                resp.getWriter().write("{\"ok\":false}");
            }
            return;
        }

        resp.getWriter().write("{\"ok\":false,\"error\":\"Unsupported map action\"}");
    }

    private double parseDouble(String s, double def) {
        if (s == null || s.trim().isEmpty()) return def;
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private Double parseNullableDouble(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
