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
import com.fooddelivery.service.GeminiVoiceService;
import com.fooddelivery.service.VoiceOrderService;
import com.fooddelivery.service.VoiceSessionState;
import com.fooddelivery.service.VoiceToolExecutor;
import com.fooddelivery.service.WeatherService;
import com.fooddelivery.util.CouponUtil;
import com.fooddelivery.util.DBConnection;
import com.fooddelivery.util.DatabaseSyncListener;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.util.MiniJsonParser;
import com.fooddelivery.util.PasswordUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    @Test
    void voiceOrderingMatcherPreservesVariantsTyposAndAmbiguity() throws Exception {
        assertEquals(2, VoiceOrderService.extractQuantity("add two masala dosas from vishnu park"));
        assertEquals(3, VoiceOrderService.extractQuantity("order 3 cold coffees"));
        assertEquals("boneless chicken biryani", VoiceOrderService.normalizeForMatch("bone less chiken biriyani"));

        MenuItem m1 = mkItem(1, "Meghana Special Chicken Biryani", "340.00");
        MenuItem m2 = mkItem(2, "Chicken Biryani", "290.00");
        MenuItem m3 = mkItem(3, "Boneless Chicken Biryani", "320.00");
        MenuItem m4 = mkItem(4, "Mutton Biryani", "390.00");
        MenuItem m5 = mkItem(5, "Egg Biryani", "240.00");
        List<MenuItem> meghanaMenu = List.of(m1, m2, m3, m4, m5);

        // Generic "biryani" must ask for clarification instead of auto-picking #1
        VoiceOrderService.MenuSelectionResult generic = VoiceOrderService.selectMatchingItems("biryani", meghanaMenu);
        assertNull(generic.exactUnambiguous);
        assertEquals(5, generic.candidates.size());

        // Exact & modifier-specific selections
        VoiceOrderService.MenuSelectionResult spec = VoiceOrderService.selectMatchingItems("meghana special chicken biryani", meghanaMenu);
        assertNotNull(spec.exactUnambiguous);
        assertEquals("Meghana Special Chicken Biryani", spec.exactUnambiguous.getName());

        VoiceOrderService.MenuSelectionResult boneless = VoiceOrderService.selectMatchingItems("bone less chiken biriyani", meghanaMenu);
        assertNotNull(boneless.exactUnambiguous);
        assertEquals("Boneless Chicken Biryani", boneless.exactUnambiguous.getName());

        VoiceOrderService.MenuSelectionResult regularChicken = VoiceOrderService.selectMatchingItems("chiken biriani", meghanaMenu);
        assertNotNull(regularChicken.exactUnambiguous);
        assertEquals("Chicken Biryani", regularChicken.exactUnambiguous.getName());

        // Mutually exclusive proteins must never cross-match via typo distance
        VoiceOrderService.MenuSelectionResult muttonOnly = VoiceOrderService.selectMatchingItems("mutton biryani", List.of(m2, m3));
        assertNull(muttonOnly.exactUnambiguous);
        assertTrue(muttonOnly.candidates.isEmpty());

        // Fuzzy restaurant resolution handles speech mistakes cleanly
        Restaurant rMeghana = new Restaurant();
        rMeghana.setRestaurantId(10);
        rMeghana.setName("Meghana Foods");
        rMeghana.setOpen(true);
        Restaurant rPolar = new Restaurant();
        rPolar.setRestaurantId(11);
        rPolar.setName("Polar Bear");
        rPolar.setOpen(true);

        VoiceOrderService vos = new VoiceOrderService();
        Restaurant foundM = vos.findBestRestaurant("megana", List.of(rMeghana, rPolar));
        assertNotNull(foundM);
        assertEquals("Meghana Foods", foundM.getName());
        Restaurant foundP = vos.findBestRestaurant("polarbeer", List.of(rMeghana, rPolar));
        assertNotNull(foundP);
        assertEquals("Polar Bear", foundP.getName());

        // Live DB sanity check against actual approved MySQL restaurants
        VoiceOrderService.MatchResult dbRes = vos.interpret("Order biryani", null);
        assertNotNull(dbRes);
        assertNotNull(dbRes.getReply());
    }

    @Test
    void conversationalVoiceEngineHandlesMultiTurnContextCorrectionsAndSuggestions() throws Exception {
        VoiceOrderService vos = new VoiceOrderService();
        VoiceSessionState state = new VoiceSessionState();

        // 1. Open hunger / recommendation flow
        VoiceOrderService.MatchResult r1 = vos.converse("Hi, I am hungry. Can you suggest something good?", null, state, null, 1);
        assertEquals(VoiceOrderService.Status.SUGGEST_FOOD, r1.getStatus());
        assertTrue(state.isAwaitingPreference());

        VoiceOrderService.MatchResult r2 = vos.converse("Something non-vegetarian", null, state, null, 1);
        assertEquals(VoiceOrderService.Status.SUGGEST_FOOD, r2.getStatus());
        assertFalse(r2.getItemOptions().isEmpty());

        // 2. Dish first -> clarify or narrow -> restaurant -> boneless + quantity
        VoiceOrderService.MatchResult m1 = vos.converse("I feel like having chicken biryani from Meghana", null, state, null, 1);
        assertNotNull(m1.getRestaurant());
        assertEquals("Meghana Foods", m1.getRestaurant().getName());
        assertTrue(m1.getStatus() == VoiceOrderService.Status.AMBIGUOUS_ITEMS
                || m1.getStatus() == VoiceOrderService.Status.CONFIRM_ITEM);

        VoiceOrderService.MatchResult m2 = vos.converse("The boneless one, and make it two", null, state,
                m1.getMatchedItem() != null ? m1.getMatchedItem().getItemId() : null, 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, m2.getStatus());
        assertNotNull(m2.getMatchedItem());
        assertTrue(m2.getMatchedItem().getName().toLowerCase().contains("boneless"));
        assertEquals(2, m2.getQuantity());

        // 3. Mid-flow correction ("Actually, make it egg biryani") replaces instead of stacking
        VoiceOrderService.MatchResult m3 = vos.converse("Actually, make it egg biryani", null, state,
                m2.getMatchedItem().getItemId(), m2.getQuantity());
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, m3.getStatus());
        assertNotNull(m3.getMatchedItem());
        assertTrue(m3.getMatchedItem().getName().toLowerCase().contains("egg"));

        // 4. Polar Bear multi-turn discovery -> option readout -> "the second one" -> "Two"
        VoiceSessionState polarState = new VoiceSessionState();
        VoiceOrderService.MatchResult p1 = vos.converse("I want to order something from Polar Bear", null, polarState, null, 1);
        assertEquals(VoiceOrderService.Status.SHOW_MENU, p1.getStatus());
        assertEquals("Polar Bear", p1.getRestaurant().getName());

        VoiceOrderService.MatchResult p2 = vos.converse("Chocolate ice cream", null, polarState, null, 1);
        assertTrue(p2.getStatus() == VoiceOrderService.Status.ASK_OPTION_READOUT
                || p2.getStatus() == VoiceOrderService.Status.AMBIGUOUS_ITEMS);
        assertTrue(p2.getItemOptions().size() >= 2);

        if (p2.getStatus() == VoiceOrderService.Status.ASK_OPTION_READOUT) {
            VoiceOrderService.MatchResult p2b = vos.converse("Yes", null, polarState, null, 1);
            assertEquals(VoiceOrderService.Status.AMBIGUOUS_ITEMS, p2b.getStatus());
        }

        VoiceOrderService.MatchResult p3 = vos.converse("The second one", null, polarState, null, 1);
        assertEquals(VoiceOrderService.Status.ASK_QUANTITY, p3.getStatus());

        VoiceOrderService.MatchResult p4 = vos.converse("Two", null, polarState, null, 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, p4.getStatus());
        assertEquals(2, p4.getQuantity());

        // 5. Switch restaurant -> McDonald's + "aloo tikki" -> McAloo Tikki Double Cheese Burger
        VoiceOrderService.MatchResult sw = vos.converse("Let's change the restaurant", null, polarState,
                p4.getMatchedItem().getItemId(), 2);
        assertEquals(VoiceOrderService.Status.ASK_RESTAURANT, sw.getStatus());
        assertNull(polarState.getActiveRestaurantId());

        VoiceOrderService.MatchResult mc1 = vos.converse("Order from McDonald's", null, polarState, null, 1);
        assertEquals("McDonald's", mc1.getRestaurant().getName());

        VoiceOrderService.MatchResult mc2 = vos.converse("aloo tikki", null, polarState, null, 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, mc2.getStatus());
        assertEquals("McAloo Tikki Double Cheese Burger", mc2.getMatchedItem().getName());

        // 6. Cheaper query & abandonment
        VoiceOrderService.MatchResult cheap = vos.converse("What's cheaper?", null, polarState,
                mc2.getMatchedItem().getItemId(), 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, cheap.getStatus());
        assertNotNull(cheap.getMatchedItem());

        VoiceOrderService.MatchResult drop = vos.converse("I don't want it anymore", null, polarState,
                cheap.getMatchedItem().getItemId(), 1);
        assertEquals(VoiceOrderService.Status.CANCELLED, drop.getStatus());
        assertTrue(drop.isClearPendingConfirm());

        // 7. Indian accent / Hinglish speech-to-text errors & Gemini grounding safety verification
        VoiceSessionState zazaState = new VoiceSessionState();
        VoiceOrderService.MatchResult jyada = vos.converse("Jyada chicken dam biryani", null, zazaState, null, 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, jyada.getStatus());
        assertEquals("ZAZA Mughal Biryani", jyada.getRestaurant().getName());
        assertEquals("ZAZA Shahi Chicken Dum Biryani", jyada.getMatchedItem().getName());

        VoiceOrderService.MatchResult plusThree = vos.converse("Yes, make it three", null, zazaState,
                jyada.getMatchedItem().getItemId(), 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, plusThree.getStatus());
        assertEquals(3, plusThree.getQuantity());

        VoiceOrderService.MatchResult vegSwap = vos.converse("No, the veg one", null, zazaState,
                plusThree.getMatchedItem().getItemId(), 3);
        assertTrue(vegSwap.getStatus() == VoiceOrderService.Status.AMBIGUOUS_ITEMS
                || vegSwap.getStatus() == VoiceOrderService.Status.CONFIRM_ITEM);
        assertEquals("ZAZA Mughal Biryani", vegSwap.getRestaurant().getName());

        VoiceOrderService.MatchResult add3 = vos.converse("Add 3", null, zazaState,
                plusThree.getMatchedItem().getItemId(), 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, add3.getStatus());
        assertEquals(3, add3.getQuantity());

        VoiceOrderService.MatchResult sameOne = vos.converse("Same one", null, zazaState, null, 1);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, sameOne.getStatus());
        assertNotNull(sameOne.getMatchedItem());

        // 8. Verify GeminiVoiceService validates real MySQL IDs & rejects hallucinated/protein-mismatched IDs
        GeminiVoiceService gem = new GeminiVoiceService();
        List<Restaurant> approved = vos.loadApprovedRestaurantsCached();
        VoiceSessionState gemState = new VoiceSessionState();

        String validGemJson = "{\"intent\":\"SELECT_ITEM\",\"restaurantId\":16,\"itemId\":46,\"quantity\":3,\"reply\":\"Three ZAZA Shahi Chicken Dum Biryanis for 987 rupees.\"}";
        GeminiVoiceService.GeminiTurnOutcome validOut = gem.applyVerifiedGeminiJson("Yes, make it three", validGemJson, gemState, approved, null, 1);
        assertNotNull(validOut);
        assertNotNull(validOut.matchResult);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, validOut.matchResult.getStatus());
        assertEquals("ZAZA Shahi Chicken Dum Biryani", validOut.matchResult.getMatchedItem().getName());
        assertEquals(3, validOut.matchResult.getQuantity());

        String hallucinatedGemJson = "{\"intent\":\"SELECT_ITEM\",\"restaurantId\":16,\"itemId\":999999,\"quantity\":1,\"reply\":\"Fake item\"}";
        assertNull(gem.applyVerifiedGeminiJson("fake", hallucinatedGemJson, gemState, approved, null, 1));

        String unconfirmedCartJson = "{\"intent\":\"CONFIRM_ADD_CART\",\"restaurantId\":16,\"itemId\":46,\"quantity\":2,\"reply\":\"Added\"}";
        GeminiVoiceService.GeminiTurnOutcome blockedAutoCart = gem.applyVerifiedGeminiJson("autocart", unconfirmedCartJson, gemState, approved, null, 1);
        assertNotNull(blockedAutoCart);
        assertFalse(blockedAutoCart.executePendingCartAdd);
        assertEquals(VoiceOrderService.Status.CONFIRM_ITEM, blockedAutoCart.matchResult.getStatus());
    }

    @Test
    void miniJsonParserAndWeatherServiceWorkCleanly() {
        String sample = "{\"candidates\":[{\"content\":{\"parts\":[{\"functionCall\":{\"name\":\"manage_cart\",\"args\":{\"quantity\":2,\"dishQuery\":\"Podi\\u0020Rava\",\"replaceCart\":false},\"id\":\"c1\"},\"thoughtSignature\":\"sigABC\"}]}}]}";
        Map<String, Object> root = MiniJsonParser.parseObject(sample);
        List<Object> cands = MiniJsonParser.asList(root.get("candidates"));
        assertNotNull(cands);
        assertEquals(1, cands.size());
        Map<String, Object> c0 = MiniJsonParser.asMap(cands.get(0));
        Map<String, Object> content = MiniJsonParser.asMap(c0.get("content"));
        List<Object> parts = MiniJsonParser.asList(content.get("parts"));
        Map<String, Object> p0 = MiniJsonParser.asMap(parts.get(0));
        assertEquals("sigABC", MiniJsonParser.asString(p0.get("thoughtSignature"), ""));
        Map<String, Object> fc = MiniJsonParser.asMap(p0.get("functionCall"));
        assertEquals("manage_cart", MiniJsonParser.asString(fc.get("name"), ""));
        Map<String, Object> args = MiniJsonParser.asMap(fc.get("args"));
        assertEquals(2, MiniJsonParser.asInt(args.get("quantity")));
        assertEquals("Podi Rava", MiniJsonParser.asString(args.get("dishQuery"), ""));
        assertEquals(Boolean.FALSE, MiniJsonParser.asBool(args.get("replaceCart")));

        // Malformed JSON must terminate cleanly without infinite loop or OOM
        Map<String, Object> malformed = MiniJsonParser.parseObject("{\"bad\":[:::invalid]}");
        assertNotNull(malformed);

        String wx = WeatherService.getCurrentWeatherSummary("Bengaluru");
        assertNotNull(wx);
        assertFalse(wx.isBlank());
    }

    @Test
    void kanglishRecommendationsAndVoiceToolSafetyPass() throws Exception {
        VoiceOrderService vos = new VoiceOrderService();
        assertEquals(2, VoiceOrderService.extractQuantity("eradu dosa cart-ge haki"));
        assertEquals(3, VoiceOrderService.extractQuantity("muuru masala dosa"));
        assertEquals(2, VoiceOrderService.extractQuantity("ಎರಡು ದೋಸೆ ಕಾರ್ಟ್‌ಗೆ ಹಾಕಿ."));
        String knNorm = VoiceOrderService.normalizeForMatch("ಎರಡು ದೋಸೆ ಕಾರ್ಟ್‌ಗೆ ಹಾಕಿ.");
        assertTrue(knNorm.contains("dosa"));
        assertTrue(knNorm.contains("cart"));

        List<MenuItem> under200 = vos.queryRecommendations(null, false, false, false, false, false, 200, "biryani", 10);
        assertFalse(under200.isEmpty());
        for (MenuItem m : under200) {
            assertTrue(m.getPrice().compareTo(BigDecimal.valueOf(200)) <= 0, "Expected <= 200, got " + m.getPrice());
            assertFalse(m.getName().toLowerCase().contains("biryani"), "Excluded biryani still matched: " + m.getName());
            assertNotNull(m.getImageUrl());
        }

        VoiceToolExecutor exec = new VoiceToolExecutor();
        VoiceSessionState state = new VoiceSessionState();

        // Search NH1 & open menu
        Map<String, Object> searchArgs = new HashMap<>();
        searchArgs.put("query", "NH1");
        VoiceToolExecutor.ToolOutcome sr = exec.execute("search_restaurants", searchArgs, state, null, "/FoodDeliveryApp", "/restaurants");
        assertEquals("SHOW_MENU", sr.uiStatus);
        assertNotNull(sr.restaurant);
        assertTrue(sr.restaurant.getName().contains("NH1"));
        assertFalse(sr.itemOptions.isEmpty());

        // Menu filtered cheapest first & maxPrice 150
        Map<String, Object> menuArgs = new HashMap<>();
        menuArgs.put("cheapestFirst", Boolean.TRUE);
        menuArgs.put("maxPrice", 150);
        VoiceToolExecutor.ToolOutcome mr = exec.execute("get_restaurant_menu", menuArgs, state, null, "/FoodDeliveryApp", "/restaurants");
        assertEquals("SHOW_MENU", mr.uiStatus);
        assertFalse(mr.itemOptions.isEmpty());
        assertTrue(mr.itemOptions.get(0).getPrice().compareTo(BigDecimal.valueOf(150)) <= 0);

        // Unauthenticated cart add must require login without throwing
        Map<String, Object> addArgs = new HashMap<>();
        addArgs.put("operation", "ADD");
        addArgs.put("dishQuery", "Podi rava dosa");
        addArgs.put("quantity", 1);
        VoiceToolExecutor.ToolOutcome cartUnauth = exec.execute("manage_cart", addArgs, state, null, "/FoodDeliveryApp", "/restaurants");
        assertEquals("AUTH_REQUIRED", cartUnauth.uiStatus);
        assertNotNull(cartUnauth.matchedItem);
        assertTrue(cartUnauth.matchedItem.getName().toLowerCase().contains("podi rava"));

        // Unauthenticated order/checkout must require auth and never place order
        Map<String, Object> coArgs = new HashMap<>();
        coArgs.put("operation", "CONFIRM_PLACE_ORDER");
        VoiceToolExecutor.ToolOutcome coUnauth = exec.execute("order_and_checkout", coArgs, state, null, "/FoodDeliveryApp", "/restaurants");
        assertEquals("AUTH_REQUIRED", coUnauth.uiStatus);
        assertNull(coUnauth.orderId);
    }

    private static MenuItem mkItem(int id, String name, String price) {
        MenuItem m = new MenuItem();
        m.setItemId(id);
        m.setRestaurantId(10);
        m.setName(name);
        m.setPrice(new BigDecimal(price));
        m.setAvailable(true);
        return m;
    }
}
