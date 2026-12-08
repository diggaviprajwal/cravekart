package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.OrderItemDAO;
import com.fooddelivery.dao.PaymentDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.OrderItemDAOImpl;
import com.fooddelivery.dao.impl.PaymentDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.OrderStatusHistory;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.MapService;
import com.fooddelivery.service.OrderStateMachine;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.util.ValidationUtil;
import com.fooddelivery.websocket.OrderDispatchSocket;
import com.fooddelivery.websocket.OrderTrackingSocket;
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
 * Live GPS tracking page controller, JSON snapshot API, shareable tokenized link viewer,
 * SOS safety trigger, and realistic Simulate Delivery demo stepper.
 */
@WebServlet("/track")
public class OrderTrackingServlet extends HttpServlet {

    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final OrderItemDAO orderItemDAO = new OrderItemDAOImpl();
    private final PaymentDAO paymentDAO = new PaymentDAOImpl();
    private final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
        String token = ValidationUtil.trimOrNull(req.getParameter("token"));
        String format = req.getParameter("format");

        try {
            Order order = null;
            boolean viaShareToken = false;
            if (!ValidationUtil.isBlank(token)) {
                order = orderDAO.getOrderByShareToken(token);
                viaShareToken = true;
            } else if (orderId > 0) {
                order = orderDAO.getOrderById(orderId);
            }

            boolean authorized = order != null
                    && com.fooddelivery.service.TrackingAuthService.canAccessOrder(
                            user, order.getOrderId(), viaShareToken ? token : null);

            if (order == null || !authorized) {
                if ("json".equalsIgnoreCase(format)) {
                    resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    resp.setContentType("application/json;charset=UTF-8");
                    resp.getWriter().write("{\"ok\":false}");
                    return;
                }
                resp.sendRedirect(req.getContextPath() + (user != null ? "/orders" : "/login"));
                return;
            }

            orderId = order.getOrderId();
            List<OrderStatusHistory> history = orderDAO.getStatusHistory(orderId);
            order.setStatusHistory(history);
            order.setAssignment(deliveryDAO.getAssignmentByOrderId(orderId));

            Restaurant rest = restaurantDAO.getRestaurantById(order.getRestaurantId());
            double[] restCoords = MapService.resolveRestaurantLatLng(rest);
            Address custAddr = addressDAO.getAddressById(order.getAddressId());
            double custLat = (order.getDeliveryLat() != null)
                    ? order.getDeliveryLat()
                    : ((custAddr != null && custAddr.getLat() != null) ? custAddr.getLat() : (restCoords[0] + 0.014));
            double custLng = (order.getDeliveryLng() != null)
                    ? order.getDeliveryLng()
                    : ((custAddr != null && custAddr.getLng() != null) ? custAddr.getLng() : (restCoords[1] + 0.015));

            if (order.getDeliveryLat() == null && (custAddr == null || custAddr.getLat() == null)
                    && Math.abs(custLat - restCoords[0]) < 0.0015 && Math.abs(custLng - restCoords[1]) < 0.0015) {
                custLat += 0.012;
                custLng += 0.014;
            }
            if (!LocationUtil.hasLiveLocation(orderId)) {
                hydrateLatestGpsFromDb(orderId);
            }
            double[] riderCoords = LocationUtil.getRiderLocation(orderId, order.getRestaurantId(), order.getOrderStatus(), custLat, custLng);
            double bearing = LocationUtil.getRiderBearing(orderId);
            double distanceKm = MapService.calculateDistanceKm(riderCoords[0], riderCoords[1], custLat, custLng);
            int etaMins = "DELIVERED".equals(order.getOrderStatus()) ? 0 : Math.max(1, (int) Math.round(distanceKm * 3.8) + 1);

            if ("json".equalsIgnoreCase(format)) {
                StringBuilder histJson = new StringBuilder("[");
                for (int i = 0; i < history.size(); i++) {
                    OrderStatusHistory h = history.get(i);
                    if (i > 0) histJson.append(",");
                    histJson.append("{")
                            .append("\"status\":").append(JsonUtil.quote(h.getStatus())).append(",")
                            .append("\"remarks\":").append(JsonUtil.quote(h.getRemarks())).append(",")
                            .append("\"changedAt\":").append(JsonUtil.quote(String.valueOf(h.getChangedAt())))
                            .append("}");
                }
                histJson.append("]");

                String partnerJson = "null";
                if (order.getAssignment() != null) {
                    String ratingStr = order.getAssignment().getPartnerRating() != null
                            ? order.getAssignment().getPartnerRating().toPlainString() : "4.9";
                    partnerJson = "{"
                            + "\"name\":" + JsonUtil.quote(order.getAssignment().getPartnerName()) + ","
                            + "\"phone\":" + JsonUtil.quote(order.getAssignment().getPartnerPhone()) + ","
                            + "\"rating\":" + JsonUtil.quote(ratingStr) + ","
                            + "\"vehicle\":" + JsonUtil.quote(order.getAssignment().getVehicleType() + " • " + order.getAssignment().getVehicleNumber()) + ","
                            + "\"deliveryStatus\":" + JsonUtil.quote(order.getAssignment().getDeliveryStatus())
                            + "}";
                }

                resp.setContentType("application/json;charset=UTF-8");
                resp.getWriter().write("{"
                        + "\"ok\":true,"
                        + "\"orderId\":" + order.getOrderId() + ","
                        + "\"orderStatus\":" + JsonUtil.quote(order.getOrderStatus()) + ","
                        + "\"paymentStatus\":" + JsonUtil.quote(order.getPaymentStatus()) + ","
                        + "\"progressPct\":" + OrderStateMachine.getProgressPercent(order.getOrderStatus()) + ","
                        + "\"deliveryOtp\":" + JsonUtil.quote(viaShareToken ? "Protected" : (order.getDeliveryOtp() != null ? order.getDeliveryOtp() : "4829")) + ","
                        + "\"sosTriggered\":" + order.isSosTriggered() + ","
                        + "\"restLat\":" + restCoords[0] + ","
                        + "\"restLng\":" + restCoords[1] + ","
                        + "\"custLat\":" + custLat + ","
                        + "\"custLng\":" + custLng + ","
                        + "\"riderLat\":" + riderCoords[0] + ","
                        + "\"riderLng\":" + riderCoords[1] + ","
                        + "\"bearing\":" + Math.round(bearing * 10.0) / 10.0 + ","
                        + "\"distanceKm\":" + distanceKm + ","
                        + "\"etaMins\":" + etaMins + ","
                        + "\"partner\":" + partnerJson + ","
                        + "\"history\":" + histJson
                        + "}");
                return;
            }

            order.setItems(orderItemDAO.getItemsByOrderId(orderId));
            order.setPayment(paymentDAO.getPaymentByOrderId(orderId));
            req.setAttribute("order", order);
            req.setAttribute("viaShareToken", viaShareToken);
            req.setAttribute("restLat", restCoords[0]);
            req.setAttribute("restLng", restCoords[1]);
            req.setAttribute("custLat", custLat);
            req.setAttribute("custLng", custLng);
            req.setAttribute("riderLat", riderCoords[0]);
            req.setAttribute("riderLng", riderCoords[1]);
            req.setAttribute("bearing", bearing);
            req.setAttribute("distanceKm", distanceKm);
            req.setAttribute("etaMins", etaMins);
            req.getRequestDispatcher("/WEB-INF/views/order/tracking.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to track order: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/order/tracking.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        resp.setContentType("application/json;charset=UTF-8");
        if (user == null) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.getWriter().write("{\"ok\":false,\"error\":\"Authentication required\"}");
            return;
        }

        int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
        String action = ValidationUtil.trimOrNull(req.getParameter("action"));

        try {
            Order order = orderDAO.getOrderById(orderId);
            if (order == null || (order.getUserId() != user.getUserId() && !"ADMIN".equals(user.getRole()))) {
                resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                resp.getWriter().write("{\"ok\":false,\"error\":\"Unauthorized\"}");
                return;
            }

            if ("sos".equals(action)) {
                orderDAO.triggerSos(orderId, user.getUserId());
                OrderTrackingSocket.broadcastStatus(orderId, order.getOrderStatus(), order.getPaymentStatus(),
                        "🚨 SOS Safety Alert sent to CraveKart 24/7 Support!");
                OrderDispatchSocket.broadcastEvent("SOS_ALERT", orderId,
                        "🚨 URGENT SOS Alert triggered on Order #" + orderId + " (" + user.getFullName() + ")");
                resp.getWriter().write("{\"ok\":true,\"message\":\"SOS emergency alert sent to safety support desk!\"}");
                return;
            }

            if ("refreshShare".equals(action)) {
                String tok = orderDAO.createOrRefreshShareToken(orderId);
                String shareUrl = req.getScheme() + "://" + req.getServerName()
                        + ((req.getServerPort() == 80 || req.getServerPort() == 443) ? "" : ":" + req.getServerPort())
                        + req.getContextPath() + "/track?token=" + tok;
                resp.getWriter().write("{\"ok\":true,\"token\":" + JsonUtil.quote(tok) + ",\"shareUrl\":" + JsonUtil.quote(shareUrl) + "}");
                return;
            }

            if ("simulateStep".equals(action)) {
                if (!com.fooddelivery.util.AppConfig.isDevMode()) {
                    resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    resp.getWriter().write("{\"ok\":false,\"error\":\"Simulation is disabled in production mode.\"}");
                    return;
                }
                double lat = Double.parseDouble(req.getParameter("lat"));
                double lng = Double.parseDouble(req.getParameter("lng"));
                double bearing = req.getParameter("bearing") != null ? Double.parseDouble(req.getParameter("bearing")) : 0.0;
                String nextStatus = ValidationUtil.trimOrNull(req.getParameter("status"));
                String remark = ValidationUtil.trimOrNull(req.getParameter("remark"));

                LocationUtil.updateRiderLocation(orderId, lat, lng, bearing);
                if (!ValidationUtil.isBlank(nextStatus) && OrderStateMachine.isValidState(nextStatus)
                        && !nextStatus.equals(order.getOrderStatus())) {
                    orderDAO.updateOrderStatus(orderId, nextStatus, remark != null ? remark : ("Demo simulation -> " + nextStatus), user.getUserId());
                    if ("DELIVERED".equals(nextStatus)) {
                        try (java.sql.Connection c = com.fooddelivery.util.DBConnection.getConnection();
                             java.sql.PreparedStatement ps = c.prepareStatement("UPDATE orders SET payment_status = 'PAID' WHERE order_id = ?")) {
                            ps.setInt(1, orderId);
                            ps.executeUpdate();
                        }
                    }
                    OrderTrackingSocket.broadcastStatus(orderId, nextStatus,
                            "DELIVERED".equals(nextStatus) ? "PAID" : order.getPaymentStatus(),
                            remark != null ? remark : OrderStateMachine.describeStatus(nextStatus));
                }

                Address custAddr = addressDAO.getAddressById(order.getAddressId());
                Restaurant rest = restaurantDAO.getRestaurantById(order.getRestaurantId());
                double[] restCoords = MapService.resolveRestaurantLatLng(rest);
                double custLat = order.getDeliveryLat() != null ? order.getDeliveryLat()
                        : ((custAddr != null && custAddr.getLat() != null) ? custAddr.getLat() : restCoords[0] + 0.014);
                double custLng = order.getDeliveryLng() != null ? order.getDeliveryLng()
                        : ((custAddr != null && custAddr.getLng() != null) ? custAddr.getLng() : restCoords[1] + 0.015);
                double distKm = MapService.calculateDistanceKm(lat, lng, custLat, custLng);
                int etaMins = "DELIVERED".equals(nextStatus) ? 0 : Math.max(1, (int) Math.round(distKm * 3.8) + 1);

                OrderTrackingSocket.broadcastLocation(orderId, lat, lng, bearing, distKm, etaMins,
                        "Simulated rider (" + distKm + " km away)");
                resp.getWriter().write("{\"ok\":true,\"distanceKm\":" + distKm + ",\"etaMins\":" + etaMins + "}");
                return;
            }

            resp.getWriter().write("{\"ok\":false,\"error\":\"Unsupported action\"}");
        } catch (Exception e) {
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"ok\":false,\"error\":" + JsonUtil.quote(e.getMessage()) + "}");
        }
    }

    private void hydrateLatestGpsFromDb(int orderId) {
        String sql = "SELECT lat, lng, heading_deg FROM delivery_locations WHERE order_id = ? ORDER BY loc_id DESC LIMIT 1";
        try (java.sql.Connection conn = com.fooddelivery.util.DBConnection.getConnection();
             java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    double lat = rs.getDouble("lat");
                    double lng = rs.getDouble("lng");
                    double hdg = rs.getObject("heading_deg") != null ? rs.getDouble("heading_deg") : -1.0;
                    LocationUtil.updateRiderLocation(orderId, lat, lng, hdg);
                }
            }
        } catch (SQLException ignored) {
        }
    }
}
