package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.CartItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.MapService;
import com.fooddelivery.service.OrderCheckoutService;
import com.fooddelivery.util.CouponUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

@WebServlet("/checkout")
public class CheckoutServlet extends HttpServlet {

    private final CartDAO cartDAO = new CartDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");

        try {
            List<CartItem> items = cartDAO.getCartItemsByUserId(user.getUserId());
            if (items.isEmpty()) {
                session.setAttribute("flashError", "Add some delicious items to your cart before checking out.");
                resp.sendRedirect(req.getContextPath() + "/restaurants");
                return;
            }
            List<Address> addresses = addressDAO.getAddressesByUserId(user.getUserId());
            int restId = items.get(0).getRestaurantId();
            Restaurant rest = restaurantDAO.getRestaurantById(restId);
            double[] restCoords = MapService.resolveRestaurantLatLng(rest);
            double deliveryRadiusKm = MapService.getDeliveryRadiusKm(rest);

            double addrLat = restCoords[0];
            double addrLng = restCoords[1];
            Object sesLatObj = session.getAttribute("userLat");
            Object sesLngObj = session.getAttribute("userLng");
            if (!addresses.isEmpty() && addresses.get(0).getLat() != null && addresses.get(0).getLng() != null) {
                addrLat = addresses.get(0).getLat();
                addrLng = addresses.get(0).getLng();
            } else if (sesLatObj instanceof Double && sesLngObj instanceof Double) {
                addrLat = (Double) sesLatObj;
                addrLng = (Double) sesLngObj;
            }
            req.setAttribute("sessionLat", sesLatObj instanceof Double ? (Double) sesLatObj : null);
            req.setAttribute("sessionLng", sesLngObj instanceof Double ? (Double) sesLngObj : null);
            double distKm = MapService.calculateDistanceKm(restCoords[0], restCoords[1], addrLat, addrLng);

            BigDecimal subtotal = BigDecimal.ZERO;
            for (CartItem ci : items) {
                subtotal = subtotal.add(ci.getSubtotal());
            }
            boolean craveOne = Boolean.TRUE.equals(session.getAttribute("craveOneActive"));
            BigDecimal baseDistFee = OrderCheckoutService.calculateDeliveryFee(subtotal, distKm, false);
            BigDecimal deliveryFee = OrderCheckoutService.calculateDeliveryFee(subtotal, distKm, craveOne);
            BigDecimal platformFee = OrderCheckoutService.calculatePlatformFee();
            BigDecimal taxAmount = OrderCheckoutService.calculateTax(subtotal);
            String appliedCoupon = (String) session.getAttribute("appliedCoupon");
            BigDecimal discountAmount = CouponUtil.calculateDiscount(appliedCoupon, subtotal, deliveryFee);
            BigDecimal vipDiscount = OrderCheckoutService.calculateCraveOneDiscount(subtotal, craveOne);
            BigDecimal totalSavings = discountAmount.add(vipDiscount).add(craveOne ? baseDistFee : BigDecimal.ZERO);
            BigDecimal grandTotal = subtotal.add(deliveryFee).add(platformFee).add(taxAmount).subtract(discountAmount).subtract(vipDiscount);
            if (grandTotal.compareTo(BigDecimal.ONE) < 0) grandTotal = BigDecimal.ONE;

            req.setAttribute("cartItems", items);
            req.setAttribute("addresses", addresses);
            req.setAttribute("restaurant", rest);
            req.setAttribute("restLat", restCoords[0]);
            req.setAttribute("restLng", restCoords[1]);
            req.setAttribute("deliveryRadiusKm", deliveryRadiusKm);
            req.setAttribute("distanceKm", distKm);
            req.setAttribute("subtotal", subtotal);
            req.setAttribute("deliveryFee", deliveryFee);
            req.setAttribute("platformFee", platformFee);
            req.setAttribute("taxAmount", taxAmount);
            req.setAttribute("appliedCoupon", appliedCoupon);
            req.setAttribute("discountAmount", discountAmount);
            req.setAttribute("vipDiscount", vipDiscount);
            req.setAttribute("totalSavings", totalSavings);
            req.setAttribute("craveOneActive", craveOne);
            req.setAttribute("grandTotal", grandTotal);
            req.getRequestDispatcher("/WEB-INF/views/order/checkout.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to prepare checkout: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/order/checkout.jsp").forward(req, resp);
        }
    }
}
