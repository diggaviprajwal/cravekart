package com.fooddelivery.controller;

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
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;

/**
 * Authorized Server-Sent Events (SSE) fallback endpoint for live tracking updates
 * when WebSockets cannot be established.
 */
@WebServlet("/api/track-stream")
public class OrderTrackSseServlet extends HttpServlet {

    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
        String token = ValidationUtil.trimOrNull(req.getParameter("token"));
        HttpSession session = req.getSession(false);
        User user = session != null ? (User) session.getAttribute("loggedUser") : null;

        resp.setContentType("text/event-stream;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-cache");
        resp.setHeader("Connection", "keep-alive");

        PrintWriter out = resp.getWriter();
        try {
            Order order = !ValidationUtil.isBlank(token)
                    ? orderDAO.getOrderByShareToken(token)
                    : orderDAO.getOrderById(orderId);
            if (order == null || !TrackingAuthService.canAccessOrder(user, order.getOrderId(), token)) {
                resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                out.write("event: error\ndata: {\"ok\":false,\"error\":\"Unauthorized\"}\n\n");
                out.flush();
                return;
            }
            Address custAddr = addressDAO.getAddressById(order.getAddressId());
            Restaurant rest = restaurantDAO.getRestaurantById(order.getRestaurantId());
            double[] restCoords = MapService.resolveRestaurantLatLng(rest);
            double custLat = order.getDeliveryLat() != null ? order.getDeliveryLat()
                    : ((custAddr != null && custAddr.getLat() != null) ? custAddr.getLat() : restCoords[0] + 0.012);
            double custLng = order.getDeliveryLng() != null ? order.getDeliveryLng()
                    : ((custAddr != null && custAddr.getLng() != null) ? custAddr.getLng() : restCoords[1] + 0.014);
            double[] rider = LocationUtil.getRiderLocation(order.getOrderId(), order.getRestaurantId(), order.getOrderStatus(), custLat, custLng);
            double dist = MapService.calculateDistanceKm(rider[0], rider[1], custLat, custLng);
            int eta = "DELIVERED".equals(order.getOrderStatus()) ? 0 : Math.max(1, (int) Math.round(dist * 3.8) + 1);
            double bearing = LocationUtil.getRiderBearing(order.getOrderId());

            String json = "{"
                    + "\"orderId\":" + order.getOrderId() + ","
                    + "\"orderStatus\":" + JsonUtil.quote(order.getOrderStatus()) + ","
                    + "\"riderLat\":" + rider[0] + ","
                    + "\"riderLng\":" + rider[1] + ","
                    + "\"bearing\":" + Math.round(bearing * 10.0) / 10.0 + ","
                    + "\"distanceKm\":" + dist + ","
                    + "\"etaMins\":" + eta
                    + "}";
            out.write("retry: 4000\n");
            out.write("event: update\n");
            out.write("data: " + json + "\n\n");
            out.flush();
        } catch (Exception e) {
            out.write("event: error\ndata: {\"ok\":false}\n\n");
            out.flush();
        }
    }
}
