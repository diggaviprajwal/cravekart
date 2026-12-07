package com.fooddelivery.websocket;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.MapService;
import com.fooddelivery.service.TrackingAuthService;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.LocationUtil;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.sql.Timestamp;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Authorized Jakarta WebSocket endpoint (/ws/track/{orderId}).
 * Prevents IDOR by rejecting unauthenticated/unrelated subscribers at connection open.
 */
@ServerEndpoint(value = "/ws/track/{orderId}", configurator = TrackingHandshakeConfigurator.class)
public class OrderTrackingSocket {

    private static final Map<Integer, Set<Session>> ORDER_SUBSCRIBERS = new ConcurrentHashMap<>();
    private static final Pattern LAT_P = Pattern.compile("\"lat\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern LNG_P = Pattern.compile("\"lng\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern BRG_P = Pattern.compile("\"bearing\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern ACC_P = Pattern.compile("\"accuracy\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");

    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("orderId") String orderIdStr) {
        int orderId = parseOrderId(orderIdStr);
        User wsUser = (User) config.getUserProperties().get(TrackingHandshakeConfigurator.USER_KEY);
        String shareToken = (String) config.getUserProperties().get(TrackingHandshakeConfigurator.TOKEN_KEY);

        try {
            if (orderId <= 0 || !TrackingAuthService.canAccessOrder(wsUser, orderId, shareToken)) {
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized order channel"));
                return;
            }
            session.getUserProperties().put(TrackingHandshakeConfigurator.USER_KEY, wsUser);
            ORDER_SUBSCRIBERS.computeIfAbsent(orderId, k -> ConcurrentHashMap.newKeySet()).add(session);
        } catch (Exception e) {
            try { session.close(); } catch (IOException ignored) {}
        }
    }

    @OnMessage
    public void onMessage(Session session, String message, @PathParam("orderId") String orderIdStr) {
        int orderId = parseOrderId(orderIdStr);
        if (orderId <= 0 || message == null || !message.contains("lat")) {
            return;
        }
        User wsUser = (User) session.getUserProperties().get(TrackingHandshakeConfigurator.USER_KEY);
        try {
            if (!TrackingAuthService.canSendLocationUpdate(wsUser, orderId)) {
                return;
            }
        } catch (Exception e) {
            return;
        }

        Matcher mLat = LAT_P.matcher(message);
        Matcher mLng = LNG_P.matcher(message);
        if (!mLat.find() || !mLng.find()) return;

        double lat = Double.parseDouble(mLat.group(1));
        double lng = Double.parseDouble(mLng.group(1));
        Matcher mAcc = ACC_P.matcher(message);
        double acc = mAcc.find() ? Double.parseDouble(mAcc.group(1)) : 20.0;
        if (!TrackingAuthService.isValidGpsPing(orderId, lat, lng, acc)) {
            return;
        }

        Matcher mBrg = BRG_P.matcher(message);
        if (mBrg.find()) {
            LocationUtil.updateRiderLocation(orderId, lat, lng, Double.parseDouble(mBrg.group(1)));
        } else {
            LocationUtil.updateRiderLocation(orderId, lat, lng);
        }

        processAndBroadcastRiderPing(orderId, null, lat, lng, LocationUtil.getRiderBearing(orderId), acc, 0, -1);
    }

    public static void processAndBroadcastRiderPing(int orderId, Integer partnerId, double lat, double lng,
                                                    double bearing, double accuracyM, double speedMps, int batteryPct) {
        TrackingAuthService.persistPartnerLocation(orderId, partnerId, lat, lng, accuracyM, speedMps, bearing, batteryPct);
        try {
            OrderDAO orderDAO = new OrderDAOImpl();
            AddressDAO addrDAO = new AddressDAOImpl();
            RestaurantDAO restDAO = new RestaurantDAOImpl();
            Order order = orderDAO.getOrderById(orderId);
            if (order == null) return;

            Address custAddr = addrDAO.getAddressById(order.getAddressId());
            Restaurant rest = restDAO.getRestaurantById(order.getRestaurantId());
            double[] restCoords = MapService.resolveRestaurantLatLng(rest);
            double custLat = order.getDeliveryLat() != null ? order.getDeliveryLat()
                    : ((custAddr != null && custAddr.getLat() != null) ? custAddr.getLat() : restCoords[0] + 0.014);
            double custLng = order.getDeliveryLng() != null ? order.getDeliveryLng()
                    : ((custAddr != null && custAddr.getLng() != null) ? custAddr.getLng() : restCoords[1] + 0.015);

            double distToCust = MapService.calculateDistanceKm(lat, lng, custLat, custLng);
            double distToRest = MapService.calculateDistanceKm(lat, lng, restCoords[0], restCoords[1]);
            int etaMins = "DELIVERED".equals(order.getOrderStatus()) ? 0 : Math.max(1, (int) Math.round(distToCust * 3.8) + 1);

            if (distToRest <= 0.10 && ("CONFIRMED".equals(order.getOrderStatus()) || "PREPARING".equals(order.getOrderStatus()))) {
                orderDAO.updateOrderStatus(orderId, "READY", "Geofence: Rider arrived at kitchen (<=100m)", null);
                broadcastStatus(orderId, "READY", order.getPaymentStatus(), "Rider has arrived at the restaurant!");
            } else if (distToCust <= 0.30 && ("PICKED_UP".equals(order.getOrderStatus()) || "OUT_FOR_DELIVERY".equals(order.getOrderStatus()))) {
                orderDAO.updateOrderStatus(orderId, "NEARBY", "Geofence: Rider is <300m from your doorstep!", null);
                broadcastStatus(orderId, "NEARBY", order.getPaymentStatus(), "Rider is nearby (<300m)! Keep your OTP handy.");
            }

            broadcastLocation(orderId, lat, lng, bearing, distToCust, etaMins,
                    "Live GPS ping (" + distToCust + " km away)");
        } catch (Exception ignored) {
        }
    }

    @OnClose
    public void onClose(Session session, @PathParam("orderId") String orderIdStr) {
        int orderId = parseOrderId(orderIdStr);
        Set<Session> sessions = ORDER_SUBSCRIBERS.get(orderId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) ORDER_SUBSCRIBERS.remove(orderId);
        }
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        ORDER_SUBSCRIBERS.values().forEach(set -> set.remove(session));
    }

    public static void broadcastStatus(int orderId, String orderStatus, String paymentStatus, String remarks) {
        String now = new Timestamp(System.currentTimeMillis()).toString();
        String payload = "{"
                + "\"type\":\"STATUS\","
                + "\"orderId\":" + orderId + ","
                + "\"orderStatus\":" + JsonUtil.quote(orderStatus) + ","
                + "\"paymentStatus\":" + JsonUtil.quote(paymentStatus) + ","
                + "\"remarks\":" + JsonUtil.quote(remarks) + ","
                + "\"timestamp\":" + JsonUtil.quote(now)
                + "}";
        sendToOrderSubscribers(orderId, payload);
    }

    public static void broadcastLocation(int orderId, double lat, double lng, double distanceKm, int etaMins, String remarks) {
        broadcastLocation(orderId, lat, lng, LocationUtil.getRiderBearing(orderId), distanceKm, etaMins, remarks);
    }

    public static void broadcastLocation(int orderId, double lat, double lng, double bearing, double distanceKm, int etaMins, String remarks) {
        String now = new Timestamp(System.currentTimeMillis()).toString();
        String payload = "{"
                + "\"type\":\"LOCATION\","
                + "\"orderId\":" + orderId + ","
                + "\"lat\":" + lat + ","
                + "\"lng\":" + lng + ","
                + "\"bearing\":" + Math.round(bearing * 10.0) / 10.0 + ","
                + "\"distanceKm\":" + distanceKm + ","
                + "\"etaMins\":" + etaMins + ","
                + "\"remarks\":" + JsonUtil.quote(remarks) + ","
                + "\"timestamp\":" + JsonUtil.quote(now)
                + "}";
        sendToOrderSubscribers(orderId, payload);
    }

    private static void sendToOrderSubscribers(int orderId, String payload) {
        Set<Session> sessions = ORDER_SUBSCRIBERS.get(orderId);
        if (sessions == null || sessions.isEmpty()) return;
        for (Session s : sessions) {
            if (s.isOpen()) {
                try {
                    s.getBasicRemote().sendText(payload);
                } catch (IOException ignored) {
                    sessions.remove(s);
                }
            }
        }
    }

    private int parseOrderId(String val) {
        try { return Integer.parseInt(val); } catch (NumberFormatException e) { return -1; }
    }
}
