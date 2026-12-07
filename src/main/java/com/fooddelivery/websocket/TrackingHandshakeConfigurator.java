package com.fooddelivery.websocket;

import jakarta.servlet.http.HttpSession;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpointConfig;

import java.util.List;
import java.util.Map;

/**
 * Captures the authenticated HttpSession and optional share token during WebSocket upgrade handshake.
 */
public class TrackingHandshakeConfigurator extends ServerEndpointConfig.Configurator {

    public static final String USER_KEY = "wsUser";
    public static final String TOKEN_KEY = "wsShareToken";

    @Override
    public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
        Object httpSessionObj = request.getHttpSession();
        if (httpSessionObj instanceof HttpSession) {
            HttpSession session = (HttpSession) httpSessionObj;
            sec.getUserProperties().put(USER_KEY, session.getAttribute("loggedUser"));
        }
        Map<String, List<String>> params = request.getParameterMap();
        if (params != null && params.containsKey("token")) {
            List<String> vals = params.get("token");
            if (vals != null && !vals.isEmpty()) {
                sec.getUserProperties().put(TOKEN_KEY, vals.get(0));
            }
        }
    }
}
