package com.fooddelivery.websocket;

import com.fooddelivery.util.JsonUtil;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Real-time WebSocket broadcast channel for Admin Console and Delivery Partner Hub.
 * Alerts connected operations dashboards immediately when a new order arrives or updates.
 */
@ServerEndpoint("/ws/dispatch")
public class OrderDispatchSocket {

    private static final Set<Session> SUBSCRIBERS = ConcurrentHashMap.newKeySet();

    @OnOpen
    public void onOpen(Session session) {
        SUBSCRIBERS.add(session);
    }

    @OnClose
    public void onClose(Session session) {
        SUBSCRIBERS.remove(session);
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        SUBSCRIBERS.remove(session);
    }

    public static void broadcastEvent(String eventType, int orderId, String message) {
        if (SUBSCRIBERS.isEmpty()) return;
        String payload = "{"
                + "\"event\":" + JsonUtil.quote(eventType) + ","
                + "\"orderId\":" + orderId + ","
                + "\"message\":" + JsonUtil.quote(message)
                + "}";
        for (Session s : SUBSCRIBERS) {
            if (s.isOpen()) {
                try {
                    s.getBasicRemote().sendText(payload);
                } catch (IOException ignored) {
                    SUBSCRIBERS.remove(s);
                }
            }
        }
    }
}
