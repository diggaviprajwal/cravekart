package com.fooddelivery;

import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.RestaurantQuery;
import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.service.MapService;
import com.fooddelivery.service.OrderCheckoutService;
import com.fooddelivery.service.OrderStateMachine;
import com.fooddelivery.service.OtpService;
import com.fooddelivery.service.PaymentVerificationService;
import com.fooddelivery.service.RazorpayService;
import com.fooddelivery.service.TrackingAuthService;
import com.fooddelivery.util.CouponUtil;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.DatabaseSyncListener;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.util.PasswordUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive JUnit 5 suite verifying CraveKart pricing, coupons, geo/ETA,
 * state machine, PBKDF2/OTP/reset security, GPS smoothing, IDOR protection,
 * and all 7 real SQL filtering/sorting acceptance tests.
 */
class CraveKartDomainTest {

    private static final RestaurantDAOImpl REST_DAO = new RestaurantDAOImpl();
    private static final MenuDAOImpl MENU_DAO = new MenuDAOImpl();

    @BeforeAll
    static void ensureSchemaAndSeedSynced() {
        new DatabaseSyncListener().contextInitialized(null);
    }

    @Test
    void pricingCalculatesDistanceDeliveryFeePlatformFeeAndTax() {
        assertEquals(new BigDecimal("25.00"), OrderCheckoutService.calculateDeliveryFee(new BigDecimal("250.00"), 1.5, false));
        assertEquals(new BigDecimal("43.00"), OrderCheckoutService.calculateDeliveryFee(new BigDecimal("250.00"), 5.0, false));
        assertEquals(new BigDecimal("85.00"), OrderCheckoutService.calculateDeliveryFee(new BigDecimal("250.00"), 25.0, false));
        assertEquals(new BigDecimal("0.00"), OrderCheckoutService.calculateDeliveryFee(new BigDecimal("499.00"), 6.0, false));
        assertEquals(new BigDecimal("0.00"), OrderCheckoutService.calculateDeliveryFee(new BigDecimal("150.00"), 6.0, true));
        assertEquals(new BigDecimal("5.00"), OrderCheckoutService.calculatePlatformFee());
        assertEquals(new BigDecimal("10.00"), OrderCheckoutService.calculateTax(new BigDecimal("200.00")));
        assertEquals(new BigDecimal("30.00"), OrderCheckoutService.calculateCraveOneDiscount(new BigDecimal("300.00"), true));
        assertEquals(new BigDecimal("75.00"), OrderCheckoutService.calculateCraveOneDiscount(new BigDecimal("1200.00"), true));
    }

    @Test
    void couponEngineRespectsThresholdsPercentagesAndCaps() {
        assertEquals(new BigDecimal("0.00"), CouponUtil.evaluateFallback("CRAVE100", new BigDecimal("398.99"), new BigDecimal("30.00")));
        assertEquals(new BigDecimal("100.00"), CouponUtil.evaluateFallback("CRAVE100", new BigDecimal("450.00"), new BigDecimal("30.00")));
        assertEquals(new BigDecimal("75.00"), CouponUtil.evaluateFallback("WELCOME50", new BigDecimal("300.00"), new BigDecimal("30.00")));
        assertEquals(new BigDecimal("125.00"), CouponUtil.evaluateFallback("WELCOME50", new BigDecimal("800.00"), new BigDecimal("30.00")));
        assertEquals(new BigDecimal("43.00"), CouponUtil.evaluateFallback("FREEDEL", new BigDecimal("199.00"), new BigDecimal("43.00")));
        assertEquals(new BigDecimal("0.00"), CouponUtil.evaluateFallback("INVALID", new BigDecimal("500.00"), new BigDecimal("40.00")));
    }

    @Test
    void etaGeoAndServiceabilityWorkCorrectly() {
        double dist = MapService.calculateDistanceKm(12.9166, 77.6101, 12.9352, 77.6245);
        assertTrue(dist > 2.0 && dist < 3.5);
        assertEquals(29, MapService.calculateTotalEtaMins(18, 11));
        assertEquals(12, MapService.calculateTotalEtaMins(4, 2));

        Restaurant r = new Restaurant();
        r.setRestaurantId(1);
        r.setLatitude(12.9166);
        r.setLongitude(77.6101);
        r.setDeliveryRadiusKm(5.0);

        assertTrue(MapService.isServiceable(r, 12.9352, 77.6245));
        assertFalse(MapService.isServiceable(r, 13.1000, 77.8000));

        double bearingNorth = LocationUtil.calculateBearingDegrees(12.90, 77.60, 12.95, 77.60);
        assertTrue(bearingNorth < 5.0 || bearingNorth > 355.0);
    }

    @Test
    void orderStateMachineEnforcesLifecycleAndProgress() {
        assertTrue(OrderStateMachine.canTransition("PLACED", "CONFIRMED"));
        assertTrue(OrderStateMachine.canTransition("CONFIRMED", "PREPARING"));
        assertTrue(OrderStateMachine.canTransition("PREPARING", "READY"));
        assertTrue(OrderStateMachine.canTransition("READY", "PICKED_UP"));
        assertTrue(OrderStateMachine.canTransition("PICKED_UP", "OUT_FOR_DELIVERY"));
        assertTrue(OrderStateMachine.canTransition("OUT_FOR_DELIVERY", "NEARBY"));
        assertTrue(OrderStateMachine.canTransition("NEARBY", "DELIVERED"));

        assertFalse(OrderStateMachine.canTransition("PLACED", "DELIVERED"));
        assertFalse(OrderStateMachine.canTransition("DELIVERED", "CANCELLED"));
        assertFalse(OrderStateMachine.canTransition("CANCELLED", "PREPARING"));
        assertEquals(100, OrderStateMachine.getProgressPercent("DELIVERED"));
        assertEquals(94, OrderStateMachine.getProgressPercent("NEARBY"));
    }

    @Test
    void passwordHashingAndHmacVerificationWork() {
        String h1 = PasswordUtil.hashPassword("SecretPass!99");
        String h2 = PasswordUtil.hashPassword("SecretPass!99");
        assertTrue(h1.startsWith("$pbkdf2$120000$"));
        assertNotEquals(h1, h2);
        assertTrue(PasswordUtil.verifyPassword("SecretPass!99", h1));
        assertFalse(PasswordUtil.verifyPassword("WrongPass", h1));
        assertTrue(PasswordUtil.verifyPassword("demo123",
                "743053a1a7038bd187024bfeeeeb91a70a1fb1f9d026e9021728269432a992c7"));

        String sig = RazorpayService.generateDemoSignature("order_test_1", "pay_test_1");
        assertTrue(RazorpayService.verifySignature("order_test_1", "pay_test_1", sig));
        assertFalse(RazorpayService.verifySignature("order_test_1", "pay_test_1", "bad_sig"));
    }

    @Test
    void filterAcceptanceTest1And2_DietVegAndNonVegTruthful() throws Exception {
        // Acceptance 1: diet=veg returns strictly pure-veg kitchens with ZERO non-veg items
        RestaurantQuery vegQ = new RestaurantQuery();
        vegQ.setDiet("veg");
        vegQ.setPageSize(60);
        RestaurantQuery.QueryResult vegRes = REST_DAO.queryRestaurants(vegQ);
        assertTrue(vegRes.getTotalCount() >= 6, "Expected >=6 pure-veg restaurants, found " + vegRes.getTotalCount());
        for (Restaurant r : vegRes.getRestaurants()) {
            assertTrue(r.isPureVeg(), "Expected pure-veg kitchen: " + r.getName());
            List<MenuItem> items = MENU_DAO.getMenuItemsByRestaurant(r.getRestaurantId(), true);
            assertFalse(items.isEmpty());
            for (MenuItem m : items) {
                assertTrue(m.isVeg(), "Pure-veg kitchen contained non-veg item: " + m.getName());
            }
        }

        // Acceptance 2: diet=nonveg returns ZERO pure-veg kitchens and every kitchen has >=1 non-veg item
        RestaurantQuery nonVegQ = new RestaurantQuery();
        nonVegQ.setDiet("nonveg");
        nonVegQ.setPageSize(60);
        RestaurantQuery.QueryResult nonVegRes = REST_DAO.queryRestaurants(nonVegQ);
        assertTrue(nonVegRes.getTotalCount() >= 10);
        for (Restaurant r : nonVegRes.getRestaurants()) {
            assertFalse(r.isPureVeg(), "Non-veg filter returned pure-veg kitchen: " + r.getName());
            boolean hasNonVeg = MENU_DAO.getMenuItemsByRestaurant(r.getRestaurantId(), true).stream().anyMatch(m -> !m.isVeg());
            assertTrue(hasNonVeg, "Kitchen lacked any non-veg dish: " + r.getName());
        }
    }

    @Test
    void filterAcceptanceTest3And4_CuisineBiryaniCombinesWithDietTruthfully() throws Exception {
        // Acceptance 3: cuisine=Biryani
        RestaurantQuery birQ = new RestaurantQuery();
        birQ.addCuisine("Biryani");
        birQ.setPageSize(60);
        RestaurantQuery.QueryResult birRes = REST_DAO.queryRestaurants(birQ);
        assertTrue(birRes.getTotalCount() >= 6);
        for (Restaurant r : birRes.getRestaurants()) {
            assertTrue(r.getCuisineType().toLowerCase().contains("biryani"),
                    "Expected Biryani cuisine on " + r.getName() + " (" + r.getCuisineType() + ")");
        }

        // Acceptance 4: cuisine=Biryani & diet=veg
        RestaurantQuery vegBirQ = new RestaurantQuery();
        vegBirQ.addCuisine("Biryani");
        vegBirQ.setDiet("veg");
        vegBirQ.setPageSize(60);
        RestaurantQuery.QueryResult vegBirRes = REST_DAO.queryRestaurants(vegBirQ);
        assertTrue(vegBirRes.getTotalCount() >= 4 && vegBirRes.getTotalCount() < birRes.getTotalCount());
        for (Restaurant r : vegBirRes.getRestaurants()) {
            assertTrue(r.isPureVeg());
            assertTrue(r.getCuisineType().toLowerCase().contains("biryani"));
        }
    }

    @Test
    void filterAcceptanceTest5To7_SearchSortOffersAndTruthfulMetadata() throws Exception {
        // Acceptance 5: Search "pizza" and non-matching "xyzzy"
        RestaurantQuery pizzaQ = new RestaurantQuery();
        pizzaQ.setKeyword("pizza");
        pizzaQ.setPageSize(60);
        RestaurantQuery.QueryResult pizzaRes = REST_DAO.queryRestaurants(pizzaQ);
        assertTrue(pizzaRes.getTotalCount() >= 5);

        RestaurantQuery emptyQ = new RestaurantQuery();
        emptyQ.setKeyword("xyzzy_nonexistent_dish_999");
        assertEquals(0, REST_DAO.queryRestaurants(emptyQ).getTotalCount());

        // Acceptance 6: Sorts reorder accurately & offers=true is honest (non-null offer_text)
        RestaurantQuery ratingSort = new RestaurantQuery();
        ratingSort.setSort("rating");
        ratingSort.setPageSize(20);
        List<Restaurant> rated = REST_DAO.queryRestaurants(ratingSort).getRestaurants();
        for (int i = 1; i < rated.size(); i++) {
            if (rated.get(i - 1).isOpen() == rated.get(i).isOpen()) {
                assertTrue(rated.get(i - 1).getRating().compareTo(rated.get(i).getRating()) >= 0);
            }
        }

        RestaurantQuery offersQ = new RestaurantQuery();
        offersQ.setOffersOnly(true);
        offersQ.setPageSize(60);
        for (Restaurant r : REST_DAO.queryRestaurants(offersQ).getRestaurants()) {
            assertNotNull(r.getOfferText());
            assertFalse(r.getOfferText().isBlank());
        }
    }

    @Test
    void otpSecurityResetTokensGpsValidationAndIdorChecksPass() throws Exception {
        assertEquals("+919876543210", OtpService.normalizePhone("98765 43210"));
        assertEquals("+919876543210", OtpService.normalizePhone("+91-9876543210"));
        assertNull(OtpService.normalizePhone("12345"));

        String salt = OtpService.generateSalt();
        String hash = OtpService.hashOtp("482910", salt);
        assertTrue(OtpService.constantTimeEquals(hash, OtpService.hashOtp("482910", salt)));
        assertFalse(OtpService.constantTimeEquals(hash, OtpService.hashOtp("000000", salt)));

        // Cleanup test rate row first so repeated runs stay deterministic
        try (Connection c = DBConnection.getConnection();
             PreparedStatement del = c.prepareStatement("DELETE FROM otp_challenges WHERE identifier = '+919999000111'")) {
            del.executeUpdate();
        }
        OtpService.OtpResult sent = OtpService.sendOtp("9999000111", "PHONE", "TEST", "127.0.0.1");
        assertTrue(sent.isOk(), sent.getMessage());

        // Resend cooldown within 30s must block
        OtpService.OtpResult tooSoon = OtpService.sendOtp("9999000111", "PHONE", "TEST", "127.0.0.1");
        assertFalse(tooSoon.isOk());

        // Single-use reset token check for user #1
        String tok = AuthService.createResetToken(1);
        assertNotNull(tok);
        assertEquals(Integer.valueOf(1), AuthService.verifyAndConsumeResetToken(tok, false));
        assertEquals(Integer.valueOf(1), AuthService.verifyAndConsumeResetToken(tok, true));
        assertNull(AuthService.verifyAndConsumeResetToken(tok, true)); // Cannot reuse

        // GPS jump & poor accuracy filter
        assertTrue(TrackingAuthService.isValidGpsPing(9001, 12.9166, 77.6101, 18.0));
        assertFalse(TrackingAuthService.isValidGpsPing(9001, 12.9168, 77.6102, 220.0)); // >150m accuracy rejected
        assertFalse(TrackingAuthService.isValidGpsPing(9001, 13.5000, 78.2000, 12.0)); // >150km/h jump rejected

        // Tracking IDOR test: stranger userId=999999 cannot open existing order
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT order_id, user_id FROM orders LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                int oid = rs.getInt("order_id");
                int ownerId = rs.getInt("user_id");
                User owner = new User();
                owner.setUserId(ownerId);
                owner.setRole("CUSTOMER");
                assertTrue(TrackingAuthService.canAccessOrder(owner, oid, null));

                User stranger = new User();
                stranger.setUserId(999999);
                stranger.setRole("CUSTOMER");
                assertFalse(TrackingAuthService.canAccessOrder(stranger, oid, null));
                assertFalse(TrackingAuthService.canAccessOrder(null, oid, "invalid_token_xyz"));
            }
        }
    }

    @Test
    void upiValidationAndProdFallbackSignatureWorkWithoutRazorpayKeys() {
        assertTrue(PaymentVerificationService.isValidUpiId("cravekart@okaxis"));
        assertTrue(PaymentVerificationService.isValidUpiId("9876543210@ybl"));
        assertFalse(PaymentVerificationService.isValidUpiId("invalid_upi"));
        assertFalse(PaymentVerificationService.isValidUpiId("@okaxis"));

        String prev = System.getProperty("cravekart.app.mode");
        try {
            System.setProperty("cravekart.app.mode", "prod");
            String sig = RazorpayService.generateDemoSignature("order_ck_test", "pay_ck_test");
            assertFalse(sig.isEmpty());
            assertTrue(RazorpayService.verifySignature("order_ck_test", "pay_ck_test", sig));
        } finally {
            if (prev == null) {
                System.clearProperty("cravekart.app.mode");
            } else {
                System.setProperty("cravekart.app.mode", prev);
            }
        }
    }
}
