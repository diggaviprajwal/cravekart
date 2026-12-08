package com.fooddelivery.service;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.OrderItemDAO;
import com.fooddelivery.dao.PaymentDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.OrderItemDAOImpl;
import com.fooddelivery.dao.impl.PaymentDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.CartItem;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.OrderItem;
import com.fooddelivery.model.Payment;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.util.CouponUtil;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.websocket.OrderDispatchSocket;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Coordinates atomic multi-table order placement inside a single JDBC transaction.
 */
public class OrderCheckoutService {

    public static final BigDecimal FREE_DELIVERY_THRESHOLD = new BigDecimal("499.00");
    public static final BigDecimal STANDARD_DELIVERY_FEE = new BigDecimal("39.00");
    public static final BigDecimal TAX_RATE = new BigDecimal("0.05");
    public static final BigDecimal CRAVE_ONE_RATE = new BigDecimal("0.10");

    private final CartDAO cartDAO = new CartDAOImpl();
    private final AddressDAO addressDAO = new AddressDAOImpl();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final OrderDAO orderDAO = new OrderDAOImpl();
    private final OrderItemDAO orderItemDAO = new OrderItemDAOImpl();
    private final PaymentDAO paymentDAO = new PaymentDAOImpl();

    public static BigDecimal calculateDeliveryFee(BigDecimal itemSubtotal) {
        return calculateDeliveryFee(itemSubtotal, 2.5, false);
    }

    public static BigDecimal calculateDeliveryFee(BigDecimal itemSubtotal, boolean craveOne) {
        return calculateDeliveryFee(itemSubtotal, 2.5, craveOne);
    }

    public static BigDecimal calculateDeliveryFee(BigDecimal itemSubtotal, double distanceKm, boolean craveOne) {
        if (craveOne || (itemSubtotal != null && itemSubtotal.compareTo(FREE_DELIVERY_THRESHOLD) >= 0)) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        double extraKm = Math.max(0.0, Math.ceil(distanceKm - 2.0));
        BigDecimal fee = new BigDecimal("25.00").add(new BigDecimal("6.00").multiply(BigDecimal.valueOf(extraKm)));
        BigDecimal cap = new BigDecimal("85.00");
        if (fee.compareTo(cap) > 0) fee = cap;
        return fee.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculatePlatformFee() {
        return com.fooddelivery.util.AppConfig.getBigDecimal("payment.platformFee", "5.00")
                .setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculateTax(BigDecimal itemSubtotal) {
        return itemSubtotal.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculateCraveOneDiscount(BigDecimal itemSubtotal, boolean craveOne) {
        if (!craveOne || itemSubtotal == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal disc = itemSubtotal.multiply(CRAVE_ONE_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal cap = new BigDecimal("75.00");
        return disc.compareTo(cap) > 0 ? cap : disc;
    }

    public int placeOrder(int userId, int addressId, String paymentMethod, String specialInstructions) throws SQLException {
        return placeOrder(userId, addressId, paymentMethod, specialInstructions, null, false, BigDecimal.ZERO, null);
    }

    public int placeOrder(int userId, int addressId, String paymentMethod, String specialInstructions, String couponCode) throws SQLException {
        return placeOrder(userId, addressId, paymentMethod, specialInstructions, couponCode, false, BigDecimal.ZERO, null);
    }

    public int placeOrder(int userId, int addressId, String paymentMethod, String specialInstructions,
                          String couponCode, boolean craveOne, BigDecimal tipAmount) throws SQLException {
        return placeOrder(userId, addressId, paymentMethod, specialInstructions, couponCode, craveOne, tipAmount, null);
    }

    public int placeOrder(int userId, int addressId, String paymentMethod, String specialInstructions,
                          String couponCode, boolean craveOne, BigDecimal tipAmount, java.sql.Timestamp scheduledFor) throws SQLException {
        return placeOrder(userId, addressId, paymentMethod, specialInstructions, couponCode, craveOne, tipAmount, scheduledFor, null, null);
    }

    public int placeOrder(int userId, int addressId, String paymentMethod, String specialInstructions,
                          String couponCode, boolean craveOne, BigDecimal tipAmount, java.sql.Timestamp scheduledFor,
                          Double overrideLat, Double overrideLng) throws SQLException {
        List<CartItem> cartItems = cartDAO.getCartItemsByUserId(userId);
        if (cartItems.isEmpty()) {
            throw new IllegalStateException("Your cart is empty.");
        }

        Address address = addressDAO.getAddressById(addressId);
        if (address == null || address.getUserId() != userId) {
            throw new IllegalArgumentException("Please select a valid delivery address.");
        }

        int restaurantId = cartItems.get(0).getRestaurantId();
        Restaurant restaurant = restaurantDAO.getRestaurantById(restaurantId);
        if (restaurant == null || !restaurant.isOpen() || !restaurant.isApproved()) {
            throw new IllegalStateException("This restaurant is currently closed for orders.");
        }

        double[] addrCoords;
        boolean hasValidOverride = overrideLat != null && overrideLng != null
                && !Double.isNaN(overrideLat) && !Double.isNaN(overrideLng)
                && Math.abs(overrideLat) <= 90.0 && Math.abs(overrideLng) <= 180.0
                && (Math.abs(overrideLat) > 0.0001 || Math.abs(overrideLng) > 0.0001);
        if (hasValidOverride) {
            addrCoords = new double[]{overrideLat, overrideLng};
        } else if (address.getLat() != null && address.getLng() != null) {
            addrCoords = new double[]{address.getLat(), address.getLng()};
        } else {
            addrCoords = com.fooddelivery.util.LocationUtil.resolveCityFallbackCoords(
                    address.getLandmark() != null ? address.getLandmark() : address.getStreetAddress(),
                    address.getCity());
        }
        double[] restCoords = MapService.resolveRestaurantLatLng(restaurant);
        double distKm = MapService.calculateDistanceKm(restCoords[0], restCoords[1], addrCoords[0], addrCoords[1]);
        double radiusKm = MapService.getDeliveryRadiusKm(restaurant);
        if (distKm > radiusKm) {
            throw new IllegalStateException("Selected address is " + distKm + " km away — outside "
                    + restaurant.getName() + "'s " + radiusKm + " km delivery zone. Please select a closer address.");
        }

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItem ci : cartItems) {
            totalAmount = totalAmount.add(ci.getSubtotal());
        }
        totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal baseDistanceFee = calculateDeliveryFee(totalAmount, distKm, false);
        BigDecimal deliveryFee = calculateDeliveryFee(totalAmount, distKm, craveOne);
        BigDecimal platformFee = calculatePlatformFee();
        BigDecimal taxAmount = calculateTax(totalAmount);
        BigDecimal couponDiscount = CouponUtil.calculateDiscount(couponCode, totalAmount, deliveryFee);
        BigDecimal vipDiscount = calculateCraveOneDiscount(totalAmount, craveOne);
        BigDecimal totalSavings = couponDiscount.add(vipDiscount)
                .add(craveOne ? baseDistanceFee : BigDecimal.ZERO);
        BigDecimal safeTip = (tipAmount != null && tipAmount.compareTo(BigDecimal.ZERO) > 0 && tipAmount.compareTo(new BigDecimal("500")) <= 0)
                ? tipAmount.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal grandTotal = totalAmount.add(deliveryFee).add(platformFee).add(taxAmount).add(safeTip)
                .subtract(couponDiscount).subtract(vipDiscount);
        if (grandTotal.compareTo(BigDecimal.ONE) < 0) {
            grandTotal = BigDecimal.ONE;
        }
        grandTotal = grandTotal.setScale(2, RoundingMode.HALF_UP);

        StringBuilder noteBuilder = new StringBuilder(specialInstructions != null ? specialInstructions.trim() : "");
        if (craveOne) noteBuilder.append(" [CraveOne VIP: -₹").append(vipDiscount).append("]");
        if (couponDiscount.compareTo(BigDecimal.ZERO) > 0 && couponCode != null) {
            noteBuilder.append(" [Promo ").append(couponCode.trim().toUpperCase()).append(": -₹").append(couponDiscount).append("]");
        }
        if (safeTip.compareTo(BigDecimal.ZERO) > 0) {
            noteBuilder.append(" [Rider Tip: ₹").append(safeTip).append("]");
        }
        if (scheduledFor != null) {
            noteBuilder.append(" [Scheduled Delivery: ").append(scheduledFor).append("]");
        }
        String notes = noteBuilder.toString().trim();
        if (notes.length() > 250) notes = notes.substring(0, 250);

        String method = normalizePaymentMethod(paymentMethod);
        boolean isCod = "COD".equals(method);

        String otp = String.valueOf(1000 + new java.security.SecureRandom().nextInt(9000));
        String shareToken = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        java.sql.Timestamp shareExp = new java.sql.Timestamp(System.currentTimeMillis() + 12L * 3600L * 1000L);

        Order order = new Order();
        order.setUserId(userId);
        order.setRestaurantId(restaurantId);
        order.setAddressId(addressId);
        order.setTotalAmount(totalAmount);
        order.setDeliveryFee(deliveryFee);
        order.setPlatformFee(platformFee);
        order.setTipAmount(safeTip);
        order.setDiscountAmount(totalSavings);
        order.setTaxAmount(taxAmount);
        order.setGrandTotal(grandTotal);
        order.setOrderStatus(isCod ? "CONFIRMED" : "PLACED");
        order.setPaymentStatus("PENDING");
        order.setSpecialInstructions(notes);
        order.setDeliveryOtp(otp);
        order.setShareToken(shareToken);
        order.setShareExpiresAt(shareExp);
        order.setDeliveryLat(addrCoords[0]);
        order.setDeliveryLng(addrCoords[1]);
        order.setOrderMode("DELIVERY");
        order.setScheduledFor(scheduledFor);

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int orderId = orderDAO.createOrder(conn, order);
                if (orderId <= 0) {
                    throw new SQLException("Failed to insert order record.");
                }

                List<OrderItem> orderItems = new ArrayList<>();
                for (CartItem ci : cartItems) {
                    OrderItem oi = new OrderItem();
                    oi.setOrderId(orderId);
                    oi.setItemId(ci.getItemId());
                    oi.setItemName(ci.getItemName());
                    oi.setUnitPrice(ci.getItemPrice());
                    oi.setQuantity(ci.getQuantity());
                    oi.setSubtotal(ci.getSubtotal());
                    orderItems.add(oi);
                }
                orderItemDAO.insertOrderItemsBatch(conn, orderItems);

                String initialRemark = isCod
                        ? "Order confirmed with Cash on Delivery (OTP: " + otp + ")"
                        : "Order placed; awaiting online payment verification";
                orderDAO.insertStatusHistory(conn, orderId, order.getOrderStatus(), initialRemark, userId);

                Payment payment = new Payment();
                payment.setOrderId(orderId);
                payment.setUserId(userId);
                payment.setPaymentMethod(method);
                payment.setTransactionRef(isCod ? ("COD-" + orderId + "-" + System.currentTimeMillis()) : null);
                payment.setAmount(grandTotal);
                payment.setStatus("INITIATED");
                payment.setPaidAt(null);
                paymentDAO.createPayment(conn, payment);

                try (java.sql.PreparedStatement psN = conn.prepareStatement(
                        "INSERT INTO notifications (user_id, title, message, link_url) VALUES (?, ?, ?, ?)")) {
                    psN.setInt(1, userId);
                    psN.setString(2, "Order #" + orderId + " Placed");
                    psN.setString(3, restaurant.getName() + " received your order (₹" + grandTotal + "). OTP: " + otp);
                    psN.setString(4, "/track?orderId=" + orderId);
                    psN.executeUpdate();
                } catch (SQLException ignored) {}

                cartDAO.clearCart(conn, userId);

                conn.commit();
                OrderDispatchSocket.broadcastEvent("NEW_ORDER", orderId,
                        "New Order #" + orderId + " at " + restaurant.getName() + " (₹" + grandTotal + ")");
                if (isCod && (scheduledFor == null || scheduledFor.getTime() <= System.currentTimeMillis() + 30L * 60000L)) {
                    PartnerDispatchService.autoDispatchOrder(orderId);
                }
                return orderId;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private String normalizePaymentMethod(String method) {
        if (method == null) return "UPI";
        switch (method.trim().toUpperCase()) {
            case "COD":
            case "UPI":
            case "CARD":
            case "NETBANKING":
                return method.trim().toUpperCase();
            default:
                return "UPI";
        }
    }
}
