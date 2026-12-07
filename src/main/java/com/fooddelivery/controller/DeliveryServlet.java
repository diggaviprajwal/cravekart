package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.DeliveryDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.DeliveryDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.DeliveryAssignment;
import com.fooddelivery.model.DeliveryPartner;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.MapService;
import com.fooddelivery.service.PartnerDispatchService;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.util.ValidationUtil;
import com.fooddelivery.websocket.OrderTrackingSocket;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/delivery", "/partner/app"})
public class DeliveryServlet extends HttpServlet {

    private final DeliveryDAO deliveryDAO = new DeliveryDAOImpl();
    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");

        try {
            DeliveryPartner partner = deliveryDAO.getPartnerByUserId(user.getUserId());
            List<DeliveryAssignment> assignments = (partner != null)
                    ? deliveryDAO.getAssignmentsByPartnerId(partner.getPartnerId())
                    : Collections.emptyList();
            List<Map<String, Object>> pendingOffers = (partner != null)
                    ? PartnerDispatchService.getPendingOffersForPartner(partner.getPartnerId())
                    : Collections.emptyList();

            int completedTrips = 0;
            java.math.BigDecimal totalEarnings = java.math.BigDecimal.ZERO;
            for (DeliveryAssignment da : assignments) {
                if ("DELIVERED".equals(da.getDeliveryStatus())) {
                    completedTrips++;
                    totalEarnings = totalEarnings.add(new java.math.BigDecimal("45.00"));
                }
            }

            req.setAttribute("partner", partner);
            req.setAttribute("assignments", assignments);
            req.setAttribute("pendingOffers", pendingOffers);
            req.setAttribute("completedTrips", completedTrips);
            req.setAttribute("totalEarnings", totalEarnings);
            req.getRequestDispatcher("/WEB-INF/views/delivery/dashboard.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to load delivery console: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/delivery/dashboard.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");
        boolean isAjax = "1".equals(req.getParameter("ajax"))
                || "XMLHttpRequest".equals(req.getHeader("X-Requested-With"));

        try {
            DeliveryPartner partner = deliveryDAO.getPartnerByUserId(user.getUserId());
            if ("registerPartner".equals(action) && partner == null) {
                DeliveryPartner dp = new DeliveryPartner();
                dp.setUserId(user.getUserId());
                dp.setVehicleType(ValidationUtil.trimOrNull(req.getParameter("vehicleType")));
                dp.setVehicleNumber(ValidationUtil.trimOrNull(req.getParameter("vehicleNumber")));
                dp.setLicenseNumber(ValidationUtil.trimOrNull(req.getParameter("licenseNumber")));
                dp.setCurrentCity(ValidationUtil.trimOrNull(req.getParameter("currentCity")));
                dp.setAvailabilityStatus("OFFLINE");
                deliveryDAO.registerPartner(dp);
                session.setAttribute("flashSuccess", "Delivery partner profile submitted for Admin KYC approval.");
            } else if ("toggleAvailability".equals(action) && partner != null) {
                if (!"AVAILABLE".equals(partner.getAvailabilityStatus())
                        && !"APPROVED".equalsIgnoreCase(partner.getApprovalStatus())) {
                    session.setAttribute("flashError", "Your rider account status is "
                            + partner.getApprovalStatus() + ". Wait for Admin KYC approval before going online.");
                    resp.sendRedirect(req.getContextPath() + req.getServletPath());
                    return;
                }
                String nextStatus = "AVAILABLE".equals(partner.getAvailabilityStatus()) ? "OFFLINE" : "AVAILABLE";
                deliveryDAO.updateAvailability(partner.getPartnerId(), nextStatus);
                session.setAttribute("flashSuccess", "Status switched to " + nextStatus);
            } else if ("acceptOffer".equals(action) && partner != null) {
                int offerId = ValidationUtil.parseInt(req.getParameter("offerId"), -1);
                if (offerId > 0 && PartnerDispatchService.acceptOffer(offerId, partner.getPartnerId(), user.getUserId())) {
                    session.setAttribute("flashSuccess", "Order offer accepted! Head to pickup.");
                } else {
                    session.setAttribute("flashError", "Offer expired or already reassigned.");
                }
            } else if ("declineOffer".equals(action) && partner != null) {
                int offerId = ValidationUtil.parseInt(req.getParameter("offerId"), -1);
                if (offerId > 0) {
                    PartnerDispatchService.declineOffer(offerId, partner.getPartnerId());
                    session.setAttribute("flashSuccess", "Offer declined and reassigned to next nearest rider.");
                }
            } else if ("updateLocation".equals(action) && partner != null) {
                int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
                Order order = orderDAO.getOrderById(orderId);
                if (order != null) {
                    Restaurant rest = restaurantDAO.getRestaurantById(order.getRestaurantId());
                    double[] restCoords = MapService.resolveRestaurantLatLng(rest);
                    Address custAddr = addressDAO.getAddressById(order.getAddressId());
                    double custLat = (custAddr != null && custAddr.getLat() != null) ? custAddr.getLat() : restCoords[0] + 0.012;
                    double custLng = (custAddr != null && custAddr.getLng() != null) ? custAddr.getLng() : restCoords[1] + 0.014;

                    double lat;
                    double lng;
                    if ("hop".equals(req.getParameter("mode"))) {
                        double[] current = LocationUtil.getRiderLocation(orderId, order.getRestaurantId(), order.getOrderStatus(), custLat, custLng);
                        lat = current[0] + (custLat - current[0]) * 0.35;
                        lng = current[1] + (custLng - current[1]) * 0.35;
                    } else {
                        lat = parseDoubleOrDefault(req.getParameter("lat"), custLat);
                        lng = parseDoubleOrDefault(req.getParameter("lng"), custLng);
                    }
                    LocationUtil.updateRiderLocation(orderId, lat, lng);
                    deliveryDAO.updatePartnerLocation(partner.getPartnerId(), lat, lng);

                    double distToCust = MapService.calculateDistanceKm(lat, lng, custLat, custLng);
                    double distToRest = MapService.calculateDistanceKm(lat, lng, restCoords[0], restCoords[1]);
                    int eta = Math.max(1, (int) Math.round(distToCust * 3.8) + 1);

                    // Geofence checks
                    if (distToRest <= 0.10 && ("CONFIRMED".equals(order.getOrderStatus()) || "PREPARING".equals(order.getOrderStatus()))) {
                        orderDAO.updateOrderStatus(orderId, "READY", "Geofence: Rider arrived at kitchen (<=100m)", user.getUserId());
                        OrderTrackingSocket.broadcastStatus(orderId, "READY", order.getPaymentStatus(), "Rider arrived at kitchen!");
                    } else if (distToCust <= 0.30 && ("PICKED_UP".equals(order.getOrderStatus()) || "OUT_FOR_DELIVERY".equals(order.getOrderStatus()))) {
                        orderDAO.updateOrderStatus(orderId, "NEARBY", "Geofence: Rider is nearby (<300m)!", user.getUserId());
                        OrderTrackingSocket.broadcastStatus(orderId, "NEARBY", order.getPaymentStatus(), "Rider is <300m away!");
                    }

                    OrderTrackingSocket.broadcastLocation(orderId, lat, lng, LocationUtil.getRiderBearing(orderId), distToCust, eta,
                            "Rider GPS updated (" + distToCust + " km away)");
                    if (isAjax) {
                        resp.setContentType("application/json;charset=UTF-8");
                        resp.getWriter().write("{\"ok\":true,\"lat\":" + lat + ",\"lng\":" + lng + ",\"distanceKm\":" + distToCust + ",\"etaMins\":" + eta + "}");
                        return;
                    }
                    session.setAttribute("flashSuccess", "Live GPS pushed to customer map (" + distToCust + " km away).");
                }
            } else if ("updateDeliveryStatus".equals(action) && partner != null) {
                int assignmentId = ValidationUtil.parseInt(req.getParameter("assignmentId"), -1);
                int orderId = ValidationUtil.parseInt(req.getParameter("orderId"), -1);
                String status = req.getParameter("deliveryStatus");
                if ("DELIVERED".equals(status)) {
                    String enteredOtp = ValidationUtil.trimOrNull(req.getParameter("otp"));
                    if (!orderDAO.verifyDeliveryOtp(orderId, enteredOtp)) {
                        session.setAttribute("flashError", "Invalid Delivery OTP! Ask the customer for the 4-digit OTP.");
                        resp.sendRedirect(req.getContextPath() + "/delivery");
                        return;
                    }
                }
                if (assignmentId > 0 && ("ARRIVED_RESTAURANT".equals(status) || "PICKED_UP".equals(status)
                        || "IN_TRANSIT".equals(status) || "NEARBY".equals(status) || "DELIVERED".equals(status))) {
                    deliveryDAO.updateDeliveryStatus(assignmentId, status, user.getUserId());
                    Order updated = orderDAO.getOrderById(orderId);
                    if (updated != null) {
                        String msg = "DELIVERED".equals(status)
                                ? "Delivered! Enjoy your meal."
                                : "Rider update: " + status.replace('_', ' ');
                        OrderTrackingSocket.broadcastStatus(orderId, updated.getOrderStatus(), updated.getPaymentStatus(), msg);
                    }
                    session.setAttribute("flashSuccess", "Delivery updated to " + status);
                }
            }
        } catch (SQLException e) {
            if (isAjax) {
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                resp.setContentType("application/json;charset=UTF-8");
                resp.getWriter().write("{\"ok\":false}");
                return;
            }
            session.setAttribute("flashError", "Delivery update failed: " + e.getMessage());
        }

        resp.sendRedirect(req.getContextPath() + "/delivery");
    }

    private double parseDoubleOrDefault(String val, double def) {
        if (ValidationUtil.isBlank(val)) return def;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
