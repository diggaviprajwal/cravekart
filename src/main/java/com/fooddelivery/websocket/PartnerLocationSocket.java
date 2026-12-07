package com.fooddelivery.websocket;

import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.model.DeliveryAssignment;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.User;
import com.fooddelivery.service.TrackingAuthService;
import com.fooddelivery.util.LocationUtil;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dedicated authenticated WebSocket endpoint (/ws/partner) for Delivery Partner PWA telemetry uplink
 * (live watchPosition stream + heartbeat) pushing directly to assigned order tracking subscribers.
 */
@ServerEndpoint(value = "/ws/partner", configurator = TrackingHandshakeConfigurator.class)
public class PartnerLocationSocket {

    private static final Map<Integer, Session> PARTNER_SESSIONS = new ConcurrentHashMap<>();
    private static final Pattern ORDER_ID_P = Pattern.compile("\"orderId\"\\s*:\\s*([0-9]+)");
    private static final Pattern LAT_P = Pattern.compile("\"lat\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern LNG_P = Pattern.compile("\"lng\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern ACC_P = Pattern.compile("\"accuracy\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern SPD_P = Pattern.compile("\"speed\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern HDG_P = Pattern.compile("\"heading\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern BAT_P = Pattern.compile("\"battery\"\\s*:\\s*(-?[0-9]+)");

    @OnOpen
    public void onOpen(Session session, EndpointConfig config) {
        User wsUser = (User) config.getUserProperties().get(TrackingHandshakeConfigurator.USER_KEY);
        if (wsUser == null || (!"DELIVERY_PARTNER".equals(wsUser.getRole()) && !"ADMIN".equals(wsUser.getRole()))) {
            try {
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Delivery Partner login required"));
            } catch (IOException ignored) {}
            return;
        }
        try {
            DeliveryPartner dp = new DeliveryDAOImpl().getPartnerByUserId(wsUser.getUserId());
            session.getUserProperties().put(TrackingHandshakeConfigurator.USER_KEY, wsUser);
            if (dp != null) {
                session.getUserProperties().put("partnerId", dp.getPartnerId());
                PARTNER_SESSIONS.put(dp.getPartnerId(), session);
            }
            session.getBasicRemote().sendText("{\"type\":\"CONNECTED\",\"partnerOnline\":true}");
        } catch (Exception ignored) {}
    }

    @OnMessage
    public void onMessage(Session session, String msg) {
        if (msg == null) return;
        if (msg.contains("\"HEARTBEAT\"")) {
            try { session.getBasicRemote().sendText("{\"type\":\"PONG\"}"); } catch (IOException ignored) {}
            return;
        }

        User wsUser = (User) session.getUserProperties().get(TrackingHandshakeConfigurator.USER_KEY);
        Integer partnerId = (Integer) session.getUserProperties().get("partnerId");
        if (wsUser == null) return;

        Matcher mLat = LAT_P.matcher(msg);
        Matcher mLng = LNG_P.matcher(msg);
        if (!mLat.find() || !mLng.find()) return;

        double lat = Double.parseDouble(mLat.group(1));
        double lng = Double.parseDouble(mLng.group(1));
        double acc = parseMatcherDouble(ACC_P.matcher(msg), 15.0);
        double spd = parseMatcherDouble(SPD_P.matcher(msg), 0.0);
        double hdg = parseMatcherDouble(HDG_P.matcher(msg), -1.0);
        int bat = (int) parseMatcherDouble(BAT_P.matcher(msg), -1.0);

        Matcher mOrd = ORDER_ID_P.matcher(msg);
        int explicitOrderId = mOrd.find() ? Integer.parseInt(mOrd.group(1)) : -1;

        try {
            DeliveryDAO dao = new DeliveryDAOImpl();
            if (explicitOrderId > 0) {
                if (!TrackingAuthService.canSendLocationUpdate(wsUser, explicitOrderId)
                        || !TrackingAuthService.isValidGpsPing(explicitOrderId, lat, lng, acc)) {
                    return;
                }
                LocationUtil.updateRiderLocation(explicitOrderId, lat, lng, hdg);
                OrderTrackingSocket.processAndBroadcastRiderPing(explicitOrderId, partnerId, lat, lng,
                        LocationUtil.getRiderBearing(explicitOrderId), acc, spd, bat);
            } else if (partnerId != null) {
                TrackingAuthService.persistPartnerLocation(null, partnerId, lat, lng, acc, spd, hdg, bat);
                List<DeliveryAssignment> active = dao.getAssignmentsByPartnerId(partnerId);
                for (DeliveryAssignment da : active) {
                    if (!"DELIVERED".equals(da.getDeliveryStatus()) && !"CANCELLED".equals(da.getDeliveryStatus())) {
                        int oid = da.getOrderId();
                        if (TrackingAuthService.isValidGpsPing(oid, lat, lng, acc)) {
                            LocationUtil.updateRiderLocation(oid, lat, lng, hdg);
                            OrderTrackingSocket.processAndBroadcastRiderPing(oid, partnerId, lat, lng,
                                    LocationUtil.getRiderBearing(oid), acc, spd, bat);
                        }
                    }
                }
            }
            session.getBasicRemote().sendText("{\"type\":\"ACK\",\"lat\":" + lat + ",\"lng\":" + lng + "}");
        } catch (Exception ignored) {
        }
    }

    @OnClose
    public void onClose(Session session) {
        Integer pid = (Integer) session.getUserProperties().get("partnerId");
        if (pid != null) PARTNER_SESSIONS.remove(pid, session);
    }

    @OnError
    public void onError(Session session, Throwable t) {
        onClose(session);
    }

    private double parseMatcherDouble(Matcher m, double def) {
        return m.find() ? Double.parseDouble(m.group(1)) : def;
    }
}
