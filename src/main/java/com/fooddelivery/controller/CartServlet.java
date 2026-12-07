package com.fooddelivery.controller;

import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.model.CartItem;
import com.fooddelivery.model.User;
import com.fooddelivery.service.OrderCheckoutService;
import com.fooddelivery.util.CouponUtil;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.ValidationUtil;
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

@WebServlet("/cart")
public class CartServlet extends HttpServlet {

    private final CartDAO cartDAO = new CartDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");

        try {
            List<CartItem> items = cartDAO.getCartItemsByUserId(user.getUserId());
            BigDecimal subtotal = BigDecimal.ZERO;
            int totalCount = 0;
            for (CartItem ci : items) {
                subtotal = subtotal.add(ci.getSubtotal());
                totalCount += ci.getQuantity();
            }
            boolean craveOne = Boolean.TRUE.equals(session.getAttribute("craveOneActive"));
            BigDecimal standardDelivery = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculateDeliveryFee(subtotal, false);
            BigDecimal deliveryFee = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculateDeliveryFee(subtotal, craveOne);
            BigDecimal platformFee = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculatePlatformFee();
            BigDecimal taxAmount = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculateTax(subtotal);

            String appliedCoupon = (String) session.getAttribute("appliedCoupon");
            BigDecimal discountAmount = items.isEmpty() ? BigDecimal.ZERO : CouponUtil.calculateDiscount(appliedCoupon, subtotal, deliveryFee);
            if (discountAmount.compareTo(BigDecimal.ZERO) == 0 && appliedCoupon != null) {
                session.removeAttribute("appliedCoupon");
                appliedCoupon = null;
            }
            BigDecimal vipDiscount = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculateCraveOneDiscount(subtotal, craveOne);
            BigDecimal totalSavings = discountAmount.add(vipDiscount).add(craveOne ? standardDelivery : BigDecimal.ZERO);
            BigDecimal grandTotal = subtotal.add(deliveryFee).add(platformFee).add(taxAmount).subtract(discountAmount).subtract(vipDiscount);
            if (!items.isEmpty() && grandTotal.compareTo(BigDecimal.ONE) < 0) {
                grandTotal = BigDecimal.ONE;
            }

            session.setAttribute("cartCount", totalCount);
            req.setAttribute("cartItems", items);
            req.setAttribute("subtotal", subtotal);
            req.setAttribute("deliveryFee", deliveryFee);
            req.setAttribute("platformFee", platformFee);
            req.setAttribute("taxAmount", taxAmount);
            req.setAttribute("appliedCoupon", appliedCoupon);
            req.setAttribute("discountAmount", discountAmount);
            req.setAttribute("vipDiscount", vipDiscount);
            req.setAttribute("totalSavings", totalSavings);
            req.setAttribute("activeCoupons", new com.fooddelivery.dao.impl.CouponDAOImpl().getActiveCoupons());
            req.setAttribute("craveOneActive", craveOne);
            req.setAttribute("grandTotal", grandTotal);
            req.getRequestDispatcher("/WEB-INF/views/cart/cart.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "Unable to load cart: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/cart/cart.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");
        int itemId = ValidationUtil.parseInt(req.getParameter("itemId"), -1);
        int quantity = ValidationUtil.parseInt(req.getParameter("quantity"), 1);
        boolean replaceCart = "true".equals(req.getParameter("replace"));
        boolean isAjax = "1".equals(req.getParameter("ajax"))
                || "XMLHttpRequest".equals(req.getHeader("X-Requested-With"));

        try {
            if ("add".equals(action) && itemId > 0) {
                cartDAO.addOrIncrementItem(user.getUserId(), itemId, quantity, replaceCart);
            } else if ("update".equals(action) && itemId > 0) {
                cartDAO.updateItemQuantity(user.getUserId(), itemId, quantity);
            } else if ("remove".equals(action) && itemId > 0) {
                cartDAO.removeItem(user.getUserId(), itemId);
            } else if ("clear".equals(action)) {
                cartDAO.clearCart(user.getUserId());
                session.removeAttribute("appliedCoupon");
            } else if ("applyCoupon".equals(action)) {
                String code = ValidationUtil.trimOrNull(req.getParameter("couponCode"));
                List<CartItem> current = cartDAO.getCartItemsByUserId(user.getUserId());
                BigDecimal sub = BigDecimal.ZERO;
                for (CartItem ci : current) sub = sub.add(ci.getSubtotal());
                String err = CouponUtil.describeValidationError(code, sub);
                if (err != null) {
                    session.setAttribute("flashError", err);
                } else {
                    session.setAttribute("appliedCoupon", code.toUpperCase());
                    session.setAttribute("flashSuccess", "Coupon " + code.toUpperCase() + " applied!");
                }
                resp.sendRedirect(req.getContextPath() + "/cart");
                return;
            } else if ("removeCoupon".equals(action)) {
                session.removeAttribute("appliedCoupon");
                session.setAttribute("flashSuccess", "Coupon removed.");
                resp.sendRedirect(req.getContextPath() + "/cart");
                return;
            }

            List<CartItem> items = cartDAO.getCartItemsByUserId(user.getUserId());
            int totalCount = 0;
            BigDecimal subtotal = BigDecimal.ZERO;
            int itemQty = 0;
            for (CartItem ci : items) {
                totalCount += ci.getQuantity();
                subtotal = subtotal.add(ci.getSubtotal());
                if (ci.getItemId() == itemId) {
                    itemQty = ci.getQuantity();
                }
            }
            session.setAttribute("cartCount", totalCount);

            if (isAjax) {
                boolean craveOne = Boolean.TRUE.equals(session.getAttribute("craveOneActive"));
                BigDecimal deliveryFee = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculateDeliveryFee(subtotal, craveOne);
                BigDecimal platformFee = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculatePlatformFee();
                BigDecimal taxAmount = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculateTax(subtotal);
                String appliedCoupon = (String) session.getAttribute("appliedCoupon");
                BigDecimal couponDiscount = items.isEmpty() ? BigDecimal.ZERO : CouponUtil.calculateDiscount(appliedCoupon, subtotal, deliveryFee);
                BigDecimal vipDiscount = items.isEmpty() ? BigDecimal.ZERO : OrderCheckoutService.calculateCraveOneDiscount(subtotal, craveOne);
                BigDecimal grandTotal = subtotal.add(deliveryFee).add(platformFee).add(taxAmount).subtract(couponDiscount).subtract(vipDiscount);
                if (!items.isEmpty() && grandTotal.compareTo(BigDecimal.ONE) < 0) {
                    grandTotal = BigDecimal.ONE;
                }

                resp.setContentType("application/json;charset=UTF-8");
                resp.getWriter().write("{"
                        + "\"ok\":true,"
                        + "\"cartCount\":" + totalCount + ","
                        + "\"itemQty\":" + itemQty + ","
                        + "\"subtotal\":" + subtotal.toPlainString() + ","
                        + "\"deliveryFee\":" + deliveryFee.toPlainString() + ","
                        + "\"platformFee\":" + platformFee.toPlainString() + ","
                        + "\"vipDiscount\":" + vipDiscount.toPlainString() + ","
                        + "\"taxAmount\":" + taxAmount.toPlainString() + ","
                        + "\"grandTotal\":" + grandTotal.toPlainString()
                        + "}");
                return;
            }
        } catch (IllegalStateException ex) {
            if ("DIFFERENT_RESTAURANT".equals(ex.getMessage())) {
                if (isAjax) {
                    resp.setStatus(HttpServletResponse.SC_CONFLICT);
                    resp.setContentType("application/json;charset=UTF-8");
                    resp.getWriter().write("{\"ok\":false,\"code\":\"DIFFERENT_RESTAURANT\",\"error\":\"Your cart contains items from another restaurant. Replace cart?\"}");
                    return;
                }
                session.setAttribute("flashError", "Your cart has items from another restaurant. Clear cart first to switch restaurants.");
            }
        } catch (SQLException e) {
            if (isAjax) {
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                resp.setContentType("application/json;charset=UTF-8");
                resp.getWriter().write("{\"ok\":false,\"error\":" + JsonUtil.quote(e.getMessage()) + "}");
                return;
            }
            session.setAttribute("flashError", "Cart update failed: " + e.getMessage());
        }

        String referer = req.getHeader("Referer");
        resp.sendRedirect((referer != null && !referer.isBlank()) ? referer : (req.getContextPath() + "/cart"));
    }
}
