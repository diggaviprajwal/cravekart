package com.fooddelivery.util;

import com.fooddelivery.dao.impl.CouponDAOImpl;
import com.fooddelivery.model.Coupon;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;

/**
 * Evaluates promotional coupon codes from MySQL `coupons` table on the server
 * (with deterministic built-in fallback for offline/unit testing).
 */
public final class CouponUtil {

    private CouponUtil() {
    }

    public static BigDecimal calculateDiscount(String code, BigDecimal subtotal, BigDecimal deliveryFee) {
        if (code == null || code.trim().isEmpty() || subtotal == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        String normalized = code.trim().toUpperCase();
        try {
            Coupon dbCoupon = new CouponDAOImpl().findActiveByCode(normalized);
            if (dbCoupon != null) {
                return evaluateCoupon(dbCoupon, subtotal, deliveryFee);
            }
        } catch (SQLException ignored) {
        }
        return evaluateFallback(normalized, subtotal, deliveryFee);
    }

    public static BigDecimal evaluateCoupon(Coupon c, BigDecimal subtotal, BigDecimal deliveryFee) {
        if (c == null || subtotal == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal minReq = c.getMinOrderAmount() != null ? c.getMinOrderAmount() : BigDecimal.ZERO;
        if (subtotal.compareTo(minReq) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        String type = c.getDiscountType() != null ? c.getDiscountType().toUpperCase() : "FLAT";
        BigDecimal cap = c.getMaxDiscount() != null && c.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0
                ? c.getMaxDiscount() : new BigDecimal("500.00");

        BigDecimal disc;
        if ("FREE_DELIVERY".equals(type)) {
            disc = deliveryFee != null ? deliveryFee : BigDecimal.ZERO;
        } else if ("PERCENT".equals(type)) {
            BigDecimal pct = c.getDiscountValue() != null ? c.getDiscountValue() : BigDecimal.ZERO;
            disc = subtotal.multiply(pct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        } else {
            disc = c.getDiscountValue() != null ? c.getDiscountValue() : BigDecimal.ZERO;
        }
        if (disc.compareTo(cap) > 0) disc = cap;
        if (disc.compareTo(subtotal.add(deliveryFee != null ? deliveryFee : BigDecimal.ZERO)) > 0) {
            disc = subtotal;
        }
        return disc.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal evaluateFallback(String normalized, BigDecimal subtotal, BigDecimal deliveryFee) {
        switch (normalized) {
            case "CRAVE100":
                return subtotal.compareTo(new BigDecimal("399.00")) >= 0
                        ? new BigDecimal("100.00")
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            case "WELCOME50":
                if (subtotal.compareTo(new BigDecimal("199.00")) >= 0) {
                    BigDecimal pct = subtotal.multiply(new BigDecimal("0.25")).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal cap = new BigDecimal("125.00");
                    return pct.compareTo(cap) > 0 ? cap : pct;
                }
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            case "FREEDEL":
                return deliveryFee != null ? deliveryFee.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            default:
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
    }

    public static String describeValidationError(String code, BigDecimal subtotal) {
        if (code == null || code.trim().isEmpty()) return null;
        String normalized = code.trim().toUpperCase();
        try {
            Coupon c = new CouponDAOImpl().findActiveByCode(normalized);
            if (c != null) {
                BigDecimal minReq = c.getMinOrderAmount() != null ? c.getMinOrderAmount() : BigDecimal.ZERO;
                if (subtotal.compareTo(minReq) < 0) {
                    return normalized + " requires a minimum item total of ₹" + minReq.stripTrailingZeros().toPlainString() + ".";
                }
                return null;
            }
        } catch (SQLException ignored) {
        }
        switch (normalized) {
            case "CRAVE100":
                return subtotal.compareTo(new BigDecimal("399.00")) >= 0 ? null : "CRAVE100 requires a minimum item total of ₹399.";
            case "WELCOME50":
                return subtotal.compareTo(new BigDecimal("199.00")) >= 0 ? null : "WELCOME50 requires a minimum item total of ₹199.";
            case "FREEDEL":
                return null;
            default:
                return "Invalid or expired coupon code. Try CRAVE100, WELCOME50, or FREEDEL.";
        }
    }
}
