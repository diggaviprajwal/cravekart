package com.fooddelivery.service;

import com.fooddelivery.controller.VoiceChatServlet;
import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.OrderDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.OrderDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.CartItem;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Order;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.util.CouponUtil;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.MiniJsonParser;
import jakarta.servlet.http.HttpSession;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Executes authenticated, MySQL-verified CraveKart backend tools on behalf of Gemini function calls.
 * Never trusts AI-supplied prices or arbitrary item IDs; enforces availability, ownership,
 * dietary boundaries, and confirmation safety before order placement.
 */
public class VoiceToolExecutor {

    public static final class ToolOutcome {
        public String toolResponseJson = "{}";
        public String uiStatus = "GENERAL_AI";
        public Restaurant restaurant;
        public MenuItem matchedItem;
        public int quantity = 1;
        public Integer cartCount;
        public String navigateUrl;
        public String loginUrl;
        public Integer orderId;
        public List<MenuItem> itemOptions = new ArrayList<>();
        public List<Restaurant> restaurantOptions = new ArrayList<>();
    }

    private final VoiceOrderService voiceOrderService;
    private final RestaurantDAO restaurantDAO;
    private final MenuDAO menuDAO;
    private final CartDAO cartDAO;
    private final AddressDAO addressDAO;
    private final OrderDAO orderDAO;
    private final OrderCheckoutService checkoutService;

    public VoiceToolExecutor() {
        this(new VoiceOrderService(), new RestaurantDAOImpl(), new MenuDAOImpl(),
                new CartDAOImpl(), new AddressDAOImpl(), new OrderDAOImpl(), new OrderCheckoutService());
    }

    public VoiceToolExecutor(VoiceOrderService vos, RestaurantDAO rDao, MenuDAO mDao,
                             CartDAO cDao, AddressDAO aDao, OrderDAO oDao, OrderCheckoutService coSvc) {
        this.voiceOrderService = vos;
        this.restaurantDAO = rDao;
        this.menuDAO = mDao;
        this.cartDAO = cDao;
        this.addressDAO = aDao;
        this.orderDAO = oDao;
        this.checkoutService = coSvc;
    }

    public ToolOutcome execute(String toolName,
                               Map<String, Object> args,
                               VoiceSessionState state,
                               HttpSession session,
                               String ctxPath,
                               String returnPath) throws SQLException {
        ToolOutcome out = new ToolOutcome();
        if (args == null) args = Collections.emptyMap();
        User loggedUser = (session != null && session.getAttribute("loggedUser") instanceof User)
                ? (User) session.getAttribute("loggedUser") : null;
        String ctx = (ctxPath != null) ? ctxPath : "";

        switch (toolName) {
            case "search_restaurants":
                handleSearchRestaurants(args, state, out, ctx);
                return out;
            case "get_restaurant_menu":
                handleGetRestaurantMenu(args, state, out, ctx);
                return out;
            case "recommend_food":
                handleRecommendFood(args, state, out);
                return out;
            case "manage_cart":
                handleManageCart(args, state, session, loggedUser, out, ctx, returnPath);
                return out;
            case "order_and_checkout":
                handleOrderAndCheckout(args, state, session, loggedUser, out, ctx, returnPath);
                return out;
            case "get_cravekart_support":
                handleSupport(args, out);
                return out;
            case "get_live_weather":
                String city = MiniJsonParser.asString(args.get("city"), "Bengaluru");
                String wx = WeatherService.getCurrentWeatherSummary(city);
                out.uiStatus = "GENERAL_AI";
                out.toolResponseJson = "{\"ok\":true,\"weather\":" + JsonUtil.quote(wx) + "}";
                return out;
            default:
                out.toolResponseJson = "{\"ok\":false,\"error\":\"Unknown tool\"}";
                return out;
        }
    }

    private void handleSearchRestaurants(Map<String, Object> args, VoiceSessionState state, ToolOutcome out, String ctx) throws SQLException {
        String query = MiniJsonParser.asString(args.get("query"), "").trim();
        String cuisine = MiniJsonParser.asString(args.get("cuisine"), "").trim();
        Boolean openOnlyObj = MiniJsonParser.asBool(args.get("openOnly"));
        boolean openOnly = openOnlyObj == null || openOnlyObj;

        List<Restaurant> approved = voiceOrderService.loadApprovedRestaurantsCached();
        Restaurant exact = !query.isEmpty() ? voiceOrderService.findBestRestaurant(query, approved) : null;
        if (exact != null && (!openOnly || exact.isOpen())) {
            state.setActiveRestaurant(exact);
            List<MenuItem> avail = menuDAO.getMenuItemsByRestaurant(exact.getRestaurantId(), true);
            List<MenuItem> top = avail.size() > 6 ? avail.subList(0, 6) : avail;
            state.setLastPresentedItems(top);
            out.uiStatus = "SHOW_MENU";
            out.restaurant = exact;
            out.itemOptions = top;
            out.navigateUrl = ctx + "/restaurant?id=" + exact.getRestaurantId();
            out.toolResponseJson = "{\"ok\":true,\"matchedExact\":true,\"restaurant\":" + restJson(exact)
                    + ",\"restaurantUrl\":" + JsonUtil.quote(out.navigateUrl)
                    + ",\"featuredItems\":" + itemsArrayJson(top, exact.getName()) + "}";
            return;
        }

        List<Restaurant> matched = new ArrayList<>();
        String qLow = query.toLowerCase(Locale.ROOT);
        String cLow = cuisine.toLowerCase(Locale.ROOT);
        for (Restaurant r : approved) {
            if (openOnly && !r.isOpen()) continue;
            String hay = ((r.getName() != null ? r.getName() : "") + " " + (r.getCuisineType() != null ? r.getCuisineType() : "")
                    + " " + (r.getArea() != null ? r.getArea() : "")).toLowerCase(Locale.ROOT);
            if ((qLow.isEmpty() || hay.contains(qLow)) && (cLow.isEmpty() || hay.contains(cLow))) {
                matched.add(r);
                if (matched.size() >= 6) break;
            }
        }
        if (matched.isEmpty()) matched = voiceOrderService.topOpenRestaurants(approved, 5);
        state.setLastRestaurantOptions(matched);
        out.uiStatus = "ASK_RESTAURANT";
        out.restaurantOptions = matched;
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < matched.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(restJson(matched.get(i)));
        }
        sb.append("]");
        out.toolResponseJson = "{\"ok\":true,\"matchedExact\":false,\"restaurants\":" + sb + "}";
    }

    private void handleGetRestaurantMenu(Map<String, Object> args, VoiceSessionState state, ToolOutcome out, String ctx) throws SQLException {
        List<Restaurant> approved = voiceOrderService.loadApprovedRestaurantsCached();
        Integer restId = MiniJsonParser.asInt(args.get("restaurantId"));
        String restQuery = MiniJsonParser.asString(args.get("restaurantQuery"), "").trim();

        Restaurant target = null;
        if (restId != null && restId > 0) target = voiceOrderService.findById(approved, restId);
        if (target == null && !restQuery.isEmpty()) target = voiceOrderService.findBestRestaurant(restQuery, approved);
        if (target == null && state.getActiveRestaurantId() != null) target = voiceOrderService.findById(approved, state.getActiveRestaurantId());

        if (target == null) {
            List<Restaurant> top = voiceOrderService.topOpenRestaurants(approved, 5);
            state.setLastRestaurantOptions(top);
            out.uiStatus = "ASK_RESTAURANT";
            out.restaurantOptions = top;
            out.toolResponseJson = "{\"ok\":false,\"reason\":\"NO_RESTAURANT_SELECTED\",\"openRestaurants\":" + restsArrayJson(top) + "}";
            return;
        }

        state.setActiveRestaurant(target);
        String filterKw = MiniJsonParser.asString(args.get("filterKeyword"), "").trim().toLowerCase(Locale.ROOT);
        Boolean vegOnlyObj = MiniJsonParser.asBool(args.get("vegOnly"));
        boolean vegOnly = Boolean.TRUE.equals(vegOnlyObj);
        Boolean spicyOnlyObj = MiniJsonParser.asBool(args.get("spicyOnly"));
        boolean spicyOnly = Boolean.TRUE.equals(spicyOnlyObj);
        Boolean cheapestFirstObj = MiniJsonParser.asBool(args.get("cheapestFirst"));
        boolean cheapestFirst = Boolean.TRUE.equals(cheapestFirstObj);
        Integer maxPrice = MiniJsonParser.asInt(args.get("maxPrice"));

        List<MenuItem> allAvail = menuDAO.getMenuItemsByRestaurant(target.getRestaurantId(), true);
        List<MenuItem> filtered = new ArrayList<>();
        for (MenuItem m : allAvail) {
            if (vegOnly && !m.isVeg()) continue;
            if (maxPrice != null && m.getPrice().compareTo(BigDecimal.valueOf(maxPrice)) > 0) continue;
            if (spicyOnly && !isItemSpicy(m)) continue;
            if (!filterKw.isEmpty()) {
                String text = (m.getName() + " " + (m.getDescription() != null ? m.getDescription() : "")).toLowerCase(Locale.ROOT);
                if (!text.contains(filterKw)) continue;
            }
            filtered.add(m);
        }
        if (filtered.isEmpty()) filtered = allAvail;
        if (cheapestFirst) {
            filtered = new ArrayList<>(filtered);
            filtered.sort(Comparator.comparing(MenuItem::getPrice));
        }

        List<MenuItem> top = filtered.size() > 8 ? filtered.subList(0, 8) : filtered;
        state.setLastPresentedItems(top);
        out.uiStatus = "SHOW_MENU";
        out.restaurant = target;
        out.itemOptions = top;
        out.navigateUrl = ctx + "/restaurant?id=" + target.getRestaurantId();
        out.toolResponseJson = "{\"ok\":true,\"restaurant\":" + restJson(target)
                + ",\"totalAvailableCount\":" + allAvail.size()
                + ",\"items\":" + itemsArrayJson(top, target.getName()) + "}";
    }

    private void handleRecommendFood(Map<String, Object> args, VoiceSessionState state, ToolOutcome out) throws SQLException {
        List<Restaurant> approved = voiceOrderService.loadApprovedRestaurantsCached();
        String restHint = MiniJsonParser.asString(args.get("restaurantQuery"), "").trim();
        Restaurant activeRest = null;
        if (!restHint.isEmpty()) activeRest = voiceOrderService.findBestRestaurant(restHint, approved);
        if (activeRest == null && state.getActiveRestaurantId() != null) {
            activeRest = voiceOrderService.findById(approved, state.getActiveRestaurantId());
        }

        boolean vegOnly = Boolean.TRUE.equals(MiniJsonParser.asBool(args.get("vegOnly")));
        boolean nonVegOnly = Boolean.TRUE.equals(MiniJsonParser.asBool(args.get("nonVegOnly")));
        boolean spicyOnly = Boolean.TRUE.equals(MiniJsonParser.asBool(args.get("spicyOnly")));
        boolean sweetOnly = Boolean.TRUE.equals(MiniJsonParser.asBool(args.get("sweetOnly")));
        boolean lightOnly = Boolean.TRUE.equals(MiniJsonParser.asBool(args.get("lightOnly")));
        Integer maxPrice = MiniJsonParser.asInt(args.get("maxPrice"));
        String excludeDish = MiniJsonParser.asString(args.get("excludeDish"), "").trim();
        String craving = MiniJsonParser.asString(args.get("craving"), "").trim().toLowerCase(Locale.ROOT);

        List<MenuItem> recs = voiceOrderService.queryRecommendations(
                activeRest, vegOnly, nonVegOnly, spicyOnly, sweetOnly, lightOnly, maxPrice, excludeDish, 24);
        if (recs.size() < 2 && activeRest != null && restHint.isEmpty()) {
            activeRest = null;
            recs = voiceOrderService.queryRecommendations(
                    null, vegOnly, nonVegOnly, spicyOnly, sweetOnly, lightOnly, maxPrice, excludeDish, 24);
        }
        if (!craving.isEmpty() && recs.size() > 5) {
            List<MenuItem> boosted = new ArrayList<>();
            for (MenuItem m : recs) {
                String txt = (m.getName() + " " + (m.getCategoryName() != null ? m.getCategoryName() : "")).toLowerCase(Locale.ROOT);
                if (txt.contains(craving)) boosted.add(m);
            }
            if (!boosted.isEmpty()) recs = boosted;
        }
        List<MenuItem> top = recs.size() > 5 ? recs.subList(0, 5) : recs;
        state.setLastPresentedItems(top);
        out.uiStatus = "SUGGEST_FOOD";
        out.restaurant = activeRest;
        out.itemOptions = top;
        out.toolResponseJson = "{\"ok\":true,\"activeRestaurant\":" + (activeRest != null ? restJson(activeRest) : "null")
                + ",\"recommendations\":" + itemsArrayJson(top, null) + "}";
    }

    private void handleManageCart(Map<String, Object> args,
                                  VoiceSessionState state,
                                  HttpSession session,
                                  User user,
                                  ToolOutcome out,
                                  String ctx,
                                  String returnPath) throws SQLException {
        String op = MiniJsonParser.asString(args.get("operation"), "VIEW").trim().toUpperCase(Locale.ROOT);
        String dishQuery = MiniJsonParser.asString(args.get("dishQuery"), "").trim();
        String restQuery = MiniJsonParser.asString(args.get("restaurantQuery"), "").trim();
        String specialInstr = MiniJsonParser.asString(args.get("specialInstructions"), "").trim();
        if (!specialInstr.isEmpty()) state.setPendingSpecialInstructions(specialInstr);
        Integer itemIdArg = MiniJsonParser.asInt(args.get("itemId"));
        Integer ordArg = MiniJsonParser.asInt(args.get("ordinalIndex"));
        Integer qtyArg = MiniJsonParser.asInt(args.get("quantity"));
        int qty = (qtyArg != null && qtyArg >= 1 && qtyArg <= 20) ? qtyArg : 1;
        boolean replaceCart = Boolean.TRUE.equals(MiniJsonParser.asBool(args.get("replaceCart")));

        if ("VIEW".equals(op)) {
            if (user == null) {
                out.uiStatus = "AUTH_REQUIRED";
                out.loginUrl = buildLoginUrl(ctx, returnPath);
                out.toolResponseJson = "{\"ok\":false,\"reason\":\"AUTH_REQUIRED\",\"message\":\"Customer needs to sign in to view saved cart.\"}";
                return;
            }
            List<CartItem> items = cartDAO.getCartItemsByUserId(user.getUserId());
            out.uiStatus = "CART_VIEW";
            out.cartCount = countCart(items);
            out.navigateUrl = ctx + "/cart";
            out.toolResponseJson = "{\"ok\":true,\"cart\":" + cartSummaryJson(items) + "}";
            return;
        }

        if ("CLEAR".equals(op)) {
            if (user == null) {
                out.uiStatus = "AUTH_REQUIRED";
                out.loginUrl = buildLoginUrl(ctx, returnPath);
                out.toolResponseJson = "{\"ok\":false,\"reason\":\"AUTH_REQUIRED\"}";
                return;
            }
            cartDAO.clearCart(user.getUserId());
            if (session != null) session.setAttribute("cartCount", 0);
            out.uiStatus = "CANCELLED";
            out.cartCount = 0;
            out.toolResponseJson = "{\"ok\":true,\"cleared\":true,\"cartCount\":0}";
            return;
        }

        if ("SET_QTY".equals(op) || "DECREMENT_OR_REMOVE".equals(op) || "REMOVE".equals(op)) {
            if (user == null) {
                out.uiStatus = "AUTH_REQUIRED";
                out.loginUrl = buildLoginUrl(ctx, returnPath);
                out.toolResponseJson = "{\"ok\":false,\"reason\":\"AUTH_REQUIRED\"}";
                return;
            }
            List<CartItem> cartItems = cartDAO.getCartItemsByUserId(user.getUserId());
            if (cartItems.isEmpty()) {
                out.uiStatus = "CART_VIEW";
                out.cartCount = 0;
                out.toolResponseJson = "{\"ok\":false,\"reason\":\"CART_EMPTY\",\"message\":\"Cart is currently empty.\"}";
                return;
            }
            CartItem targetCi = findTargetCartItem(cartItems, itemIdArg, dishQuery, state);
            if (targetCi == null) {
                out.uiStatus = "CART_VIEW";
                out.cartCount = countCart(cartItems);
                out.toolResponseJson = "{\"ok\":false,\"reason\":\"ITEM_NOT_IN_CART\",\"cart\":" + cartSummaryJson(cartItems) + "}";
                return;
            }
            int newQty;
            if ("REMOVE".equals(op)) {
                newQty = 0;
            } else if ("DECREMENT_OR_REMOVE".equals(op)) {
                newQty = Math.max(0, targetCi.getQuantity() - qty);
            } else {
                newQty = qty;
            }
            cartDAO.updateItemQuantity(user.getUserId(), targetCi.getItemId(), newQty);
            List<CartItem> updated = cartDAO.getCartItemsByUserId(user.getUserId());
            int totalCnt = countCart(updated);
            if (session != null) session.setAttribute("cartCount", totalCnt);
            out.uiStatus = "ADDED";
            out.cartCount = totalCnt;
            out.toolResponseJson = "{\"ok\":true,\"operation\":" + JsonUtil.quote(op)
                    + ",\"updatedItemName\":" + JsonUtil.quote(targetCi.getItemName())
                    + ",\"newQuantity\":" + newQty
                    + ",\"cart\":" + cartSummaryJson(updated) + "}";
            return;
        }

        // Default: ADD / ADD_OR_INCREMENT
        List<Restaurant> approved = voiceOrderService.loadApprovedRestaurantsCached();
        Restaurant restScope = !restQuery.isEmpty() ? voiceOrderService.findBestRestaurant(restQuery, approved) : null;
        if (restScope == null && state.getActiveRestaurantId() != null) {
            restScope = voiceOrderService.findById(approved, state.getActiveRestaurantId());
        }

        MenuItem resolvedItem = null;
        if (itemIdArg != null && itemIdArg > 0) {
            resolvedItem = menuDAO.getMenuItemById(itemIdArg);
        }
        if (resolvedItem == null && ordArg != null && ordArg >= 1 && ordArg <= state.getLastPresentedItems().size()) {
            MenuItem cand = state.getLastPresentedItems().get(ordArg - 1);
            resolvedItem = menuDAO.getMenuItemById(cand.getItemId());
        }
        if (resolvedItem == null && ("INCREMENT_LAST".equals(op) || "same".equalsIgnoreCase(dishQuery))
                && state.getLastConfirmedOrAddedItem() != null) {
            resolvedItem = menuDAO.getMenuItemById(state.getLastConfirmedOrAddedItem().getItemId());
        }
        if (resolvedItem == null && !dishQuery.isEmpty()) {
            // 1. Try narrowing from recently presented options first
            if (!state.getLastPresentedItems().isEmpty()) {
                VoiceOrderService.MenuSelectionResult presSel = VoiceOrderService.selectMatchingItems(dishQuery, state.getLastPresentedItems());
                if (presSel.exactUnambiguous != null) resolvedItem = presSel.exactUnambiguous;
                else if (presSel.candidates.size() == 1) resolvedItem = presSel.candidates.get(0);
            }
            // 2. Try matching inside active/explicit restaurant
            if (resolvedItem == null && restScope != null) {
                List<MenuItem> menu = menuDAO.getMenuItemsByRestaurant(restScope.getRestaurantId(), true);
                VoiceOrderService.MenuSelectionResult sel = VoiceOrderService.selectMatchingItems(dishQuery, menu);
                if (sel.exactUnambiguous != null) {
                    resolvedItem = sel.exactUnambiguous;
                } else if (sel.candidates.size() == 1) {
                    resolvedItem = sel.candidates.get(0);
                } else if (sel.candidates.size() > 1) {
                    List<MenuItem> top = sel.candidates.size() > 5 ? sel.candidates.subList(0, 5) : sel.candidates;
                    state.setLastPresentedItems(top);
                    out.uiStatus = "AMBIGUOUS_ITEMS";
                    out.restaurant = restScope;
                    out.itemOptions = top;
                    out.quantity = qty;
                    out.toolResponseJson = "{\"ok\":false,\"reason\":\"AMBIGUOUS_ITEMS\",\"options\":" + itemsArrayJson(top, restScope.getName()) + "}";
                    return;
                }
            }
            // 3. Global unambiguous search
            if (resolvedItem == null) {
                VoiceOrderService.MatchResult global = voiceOrderService.interpret(
                        dishQuery + (restScope != null ? (" from " + restScope.getName()) : ""),
                        restScope != null ? restScope.getRestaurantId() : null);
                if (global.getMatchedItem() != null && global.getStatus() == VoiceOrderService.Status.CONFIRM_ITEM) {
                    resolvedItem = global.getMatchedItem();
                } else if (!global.getItemOptions().isEmpty()) {
                    state.setLastPresentedItems(global.getItemOptions());
                    out.uiStatus = "AMBIGUOUS_ITEMS";
                    out.itemOptions = global.getItemOptions();
                    out.toolResponseJson = "{\"ok\":false,\"reason\":\"MULTIPLE_MATCHES\",\"options\":" + itemsArrayJson(global.getItemOptions(), null) + "}";
                    return;
                }
            }
        }
        if (resolvedItem == null && "ADD_OR_INCREMENT".equals(op) && state.getLastConfirmedOrAddedItem() != null) {
            resolvedItem = menuDAO.getMenuItemById(state.getLastConfirmedOrAddedItem().getItemId());
        }

        if (resolvedItem == null) {
            out.uiStatus = "NOT_FOUND";
            out.toolResponseJson = "{\"ok\":false,\"reason\":\"ITEM_NOT_FOUND\",\"message\":\"Could not identify an exact available dish yet.\"}";
            return;
        }
        Restaurant rest = restaurantDAO.getRestaurantById(resolvedItem.getRestaurantId());
        if (rest == null || !rest.isApproved() || !rest.isOpen() || !resolvedItem.isAvailable()) {
            out.uiStatus = "UNAVAILABLE";
            out.matchedItem = resolvedItem;
            out.restaurant = rest;
            out.toolResponseJson = "{\"ok\":false,\"reason\":\"UNAVAILABLE\",\"item\":" + JsonUtil.quote(resolvedItem.getName()) + "}";
            return;
        }

        state.setActiveRestaurant(rest);
        state.rememberLastItem(resolvedItem, rest, qty);
        out.restaurant = rest;
        out.matchedItem = resolvedItem;
        out.quantity = qty;

        if (user == null) {
            if (session != null) {
                session.setAttribute(VoiceChatServlet.SESSION_PENDING_LOGIN_ACTION,
                        new VoiceChatServlet.PendingItem(resolvedItem.getItemId(), rest.getRestaurantId(), qty));
            }
            out.uiStatus = "AUTH_REQUIRED";
            out.loginUrl = buildLoginUrl(ctx, returnPath);
            out.toolResponseJson = "{\"ok\":false,\"reason\":\"AUTH_REQUIRED\",\"loginUrl\":" + JsonUtil.quote(out.loginUrl)
                    + ",\"item\":" + JsonUtil.quote(resolvedItem.getName()) + ",\"price\":" + resolvedItem.getPrice() + ",\"quantity\":" + qty + "}";
            return;
        }

        try {
            cartDAO.addOrIncrementItem(user.getUserId(), resolvedItem.getItemId(), qty, replaceCart);
            List<CartItem> updated = cartDAO.getCartItemsByUserId(user.getUserId());
            int totalCnt = countCart(updated);
            if (session != null) {
                session.setAttribute("cartCount", totalCnt);
                session.removeAttribute(VoiceChatServlet.SESSION_PENDING_CONFIRM);
                session.removeAttribute(VoiceChatServlet.SESSION_PENDING_LOGIN_ACTION);
            }
            out.uiStatus = "ADDED";
            out.cartCount = totalCnt;
            out.navigateUrl = ctx + "/cart";
            out.toolResponseJson = "{\"ok\":true,\"addedItem\":" + JsonUtil.quote(resolvedItem.getName())
                    + ",\"addedQuantity\":" + qty
                    + ",\"unitPrice\":" + resolvedItem.getPrice()
                    + ",\"restaurantName\":" + JsonUtil.quote(rest.getName())
                    + ",\"cart\":" + cartSummaryJson(updated) + "}";
        } catch (IllegalStateException diffEx) {
            if ("DIFFERENT_RESTAURANT".equals(diffEx.getMessage())) {
                out.uiStatus = "DIFFERENT_RESTAURANT";
                out.toolResponseJson = "{\"ok\":false,\"reason\":\"DIFFERENT_RESTAURANT\",\"itemId\":" + resolvedItem.getItemId()
                        + ",\"itemName\":" + JsonUtil.quote(resolvedItem.getName())
                        + ",\"restaurantName\":" + JsonUtil.quote(rest.getName()) + "}";
                return;
            }
            throw diffEx;
        }
    }

    private void handleOrderAndCheckout(Map<String, Object> args,
                                        VoiceSessionState state,
                                        HttpSession session,
                                        User user,
                                        ToolOutcome out,
                                        String ctx,
                                        String returnPath) throws SQLException {
        String op = MiniJsonParser.asString(args.get("operation"), "TRACK_ORDERS").trim().toUpperCase(Locale.ROOT);
        if (user == null) {
            out.uiStatus = "AUTH_REQUIRED";
            out.loginUrl = buildLoginUrl(ctx, returnPath);
            out.toolResponseJson = "{\"ok\":false,\"reason\":\"AUTH_REQUIRED\",\"loginUrl\":" + JsonUtil.quote(out.loginUrl) + "}";
            return;
        }

        if ("TRACK_ORDERS".equals(op)) {
            List<Order> orders = orderDAO.getOrdersByUserId(user.getUserId());
            if (orders.isEmpty()) {
                out.uiStatus = "ORDERS_VIEW";
                out.navigateUrl = ctx + "/orders";
                out.toolResponseJson = "{\"ok\":true,\"hasOrders\":false,\"message\":\"No orders placed yet.\"}";
                return;
            }
            Order latest = orders.get(0);
            out.uiStatus = "ORDERS_VIEW";
            out.orderId = latest.getOrderId();
            out.navigateUrl = ctx + "/track?orderId=" + latest.getOrderId();
            out.toolResponseJson = "{\"ok\":true,\"hasOrders\":true,\"latestOrder\":{"
                    + "\"orderId\":" + latest.getOrderId()
                    + ",\"restaurantName\":" + JsonUtil.quote(latest.getRestaurantName())
                    + ",\"status\":" + JsonUtil.quote(latest.getOrderStatus())
                    + ",\"paymentStatus\":" + JsonUtil.quote(latest.getPaymentStatus())
                    + ",\"grandTotal\":" + (latest.getGrandTotal() != null ? latest.getGrandTotal() : latest.getTotalAmount())
                    + ",\"deliveryOtp\":" + JsonUtil.quote(latest.getDeliveryOtp())
                    + ",\"trackUrl\":" + JsonUtil.quote(out.navigateUrl) + "}}";
            return;
        }

        List<CartItem> cartItems = cartDAO.getCartItemsByUserId(user.getUserId());
        if (cartItems.isEmpty()) {
            out.uiStatus = "CART_VIEW";
            out.toolResponseJson = "{\"ok\":false,\"reason\":\"CART_EMPTY\",\"message\":\"Your cart is empty.\"}";
            return;
        }
        List<Address> addresses = addressDAO.getAddressesByUserId(user.getUserId());
        if (addresses.isEmpty()) {
            out.uiStatus = "NAVIGATE";
            out.navigateUrl = ctx + "/checkout";
            out.toolResponseJson = "{\"ok\":false,\"reason\":\"NO_SAVED_ADDRESS\",\"checkoutUrl\":" + JsonUtil.quote(out.navigateUrl) + "}";
            return;
        }

        Address chosenAddr = addresses.get(0);
        Restaurant rest = restaurantDAO.getRestaurantById(cartItems.get(0).getRestaurantId());
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem ci : cartItems) subtotal = subtotal.add(ci.getSubtotal());

        double[] rCoords = MapService.resolveRestaurantLatLng(rest);
        double aLat = chosenAddr.getLat() != null ? chosenAddr.getLat() : rCoords[0];
        double aLng = chosenAddr.getLng() != null ? chosenAddr.getLng() : rCoords[1];
        double distKm = MapService.calculateDistanceKm(rCoords[0], rCoords[1], aLat, aLng);

        boolean craveOne = session != null && Boolean.TRUE.equals(session.getAttribute("craveOneActive"));
        BigDecimal deliveryFee = OrderCheckoutService.calculateDeliveryFee(subtotal, distKm, craveOne);
        BigDecimal platformFee = OrderCheckoutService.calculatePlatformFee();
        BigDecimal tax = OrderCheckoutService.calculateTax(subtotal);
        String coupon = session != null ? (String) session.getAttribute("appliedCoupon") : null;
        BigDecimal couponDisc = CouponUtil.calculateDiscount(coupon, subtotal, deliveryFee);
        BigDecimal vipDisc = OrderCheckoutService.calculateCraveOneDiscount(subtotal, craveOne);
        BigDecimal grandTotal = subtotal.add(deliveryFee).add(platformFee).add(tax).subtract(couponDisc).subtract(vipDisc);
        if (grandTotal.compareTo(BigDecimal.ONE) < 0) grandTotal = BigDecimal.ONE;

        String payMethod = MiniJsonParser.asString(args.get("paymentMethod"), "COD").toUpperCase(Locale.ROOT);
        if (!"COD".equals(payMethod) && !"UPI".equals(payMethod)) payMethod = "COD";

        if ("CONFIRM_PLACE_ORDER".equals(op) && state.isAwaitingFinalOrderConfirm() && "COD".equals(payMethod)) {
            int addrId = state.getPendingCheckoutAddressId() != null ? state.getPendingCheckoutAddressId() : chosenAddr.getAddressId();
            try {
                int newOrderId = checkoutService.placeOrder(
                        user.getUserId(), addrId, "COD",
                        state.getPendingSpecialInstructions(), coupon, craveOne, BigDecimal.ZERO, null, null, null);
                state.clearPendingCheckout();
                state.setPendingSpecialInstructions(null);
                if (session != null) session.setAttribute("cartCount", 0);
                out.uiStatus = "ORDER_PLACED";
                out.orderId = newOrderId;
                out.cartCount = 0;
                out.navigateUrl = ctx + "/track?orderId=" + newOrderId;
                out.toolResponseJson = "{\"ok\":true,\"orderPlaced\":true,\"orderId\":" + newOrderId
                        + ",\"paymentMethod\":\"COD\",\"grandTotal\":" + grandTotal
                        + ",\"trackUrl\":" + JsonUtil.quote(out.navigateUrl) + "}";
                return;
            } catch (Exception ex) {
                out.uiStatus = "CART_VIEW";
                out.navigateUrl = ctx + "/checkout";
                out.toolResponseJson = "{\"ok\":false,\"reason\":\"ORDER_ERROR\",\"message\":" + JsonUtil.quote(ex.getMessage()) + "}";
                return;
            }
        }

        // PREPARE_CHECKOUT: always show summary and require confirmation first!
        state.setPendingCheckout(chosenAddr.getAddressId(), payMethod, grandTotal.toPlainString());
        out.uiStatus = "CHECKOUT_SUMMARY";
        out.navigateUrl = ctx + "/checkout";
        out.cartCount = countCart(cartItems);
        String addrLabel = (chosenAddr.getLabel() != null ? chosenAddr.getLabel() + " - " : "")
                + (chosenAddr.getStreetAddress() != null ? chosenAddr.getStreetAddress() : "");
        out.toolResponseJson = "{\"ok\":true,\"awaitingFinalConfirmation\":true"
                + ",\"restaurantName\":" + JsonUtil.quote(rest != null ? rest.getName() : "")
                + ",\"address\":" + JsonUtil.quote(addrLabel)
                + ",\"subtotal\":" + subtotal
                + ",\"deliveryFee\":" + deliveryFee
                + ",\"platformFee\":" + platformFee
                + ",\"tax\":" + tax
                + ",\"discount\":" + couponDisc.add(vipDisc)
                + ",\"grandTotal\":" + grandTotal
                + ",\"paymentMethod\":" + JsonUtil.quote(payMethod)
                + ",\"checkoutUrl\":" + JsonUtil.quote(out.navigateUrl)
                + ",\"cart\":" + cartSummaryJson(cartItems) + "}";
    }

    private void handleSupport(Map<String, Object> args, ToolOutcome out) {
        String topic = MiniJsonParser.asString(args.get("topic"), "").toLowerCase(Locale.ROOT);
        out.uiStatus = "GENERAL_AI";
        if (topic.contains("otp")) {
            out.toolResponseJson = "{\"ok\":true,\"policy\":\"4-digit Delivery OTP appears on the live tracking page; share it with your rider only at doorstep delivery.\"}";
        } else if (topic.contains("refund") || topic.contains("cancel")) {
            out.toolResponseJson = "{\"ok\":true,\"policy\":\"Orders in PLACED or CONFIRMED status cancel cleanly from My Orders with instant refund initiation.\"}";
        } else if (topic.contains("vip") || topic.contains("craveone")) {
            out.toolResponseJson = "{\"ok\":true,\"policy\":\"CraveOne VIP gives zero delivery fee and 10% extra discount (up to Rs.75) on eligible orders.\"}";
        } else {
            out.toolResponseJson = "{\"ok\":true,\"coupons\":[\"CRAVE100: Flat Rs.100 off on orders >= Rs.399\",\"WELCOME50: 25% off on orders >= Rs.199\",\"FREEDEL: Zero delivery fee\"]}";
        }
    }

    // --- Helpers ---

    private CartItem findTargetCartItem(List<CartItem> items, Integer itemIdArg, String dishQuery, VoiceSessionState state) {
        if (itemIdArg != null && itemIdArg > 0) {
            for (CartItem ci : items) if (ci.getItemId() == itemIdArg) return ci;
        }
        if (dishQuery != null && !dishQuery.isEmpty()) {
            String q = VoiceOrderService.normalizeForMatch(dishQuery);
            for (CartItem ci : items) {
                String n = VoiceOrderService.normalizeForMatch(ci.getItemName());
                if (n.contains(q) || q.contains(n)) return ci;
            }
            for (CartItem ci : items) {
                for (String tok : q.split("\\s+")) {
                    if (tok.length() >= 3 && VoiceOrderService.normalizeForMatch(ci.getItemName()).contains(tok)) {
                        return ci;
                    }
                }
            }
        }
        if (state.getLastConfirmedOrAddedItem() != null) {
            int lastId = state.getLastConfirmedOrAddedItem().getItemId();
            for (CartItem ci : items) if (ci.getItemId() == lastId) return ci;
        }
        return items.get(items.size() - 1);
    }

    private boolean isItemSpicy(MenuItem m) {
        String spice = m.getSpiceLevel() != null ? m.getSpiceLevel().toUpperCase(Locale.ROOT) : "";
        String low = m.getName() != null ? m.getName().toLowerCase(Locale.ROOT) : "";
        return "HOT".equals(spice) || low.contains("spicy") || low.contains("chilli") || low.contains("peri") || low.contains("andhra");
    }

    private int countCart(List<CartItem> items) {
        int sum = 0;
        for (CartItem ci : items) sum += ci.getQuantity();
        return sum;
    }

    private String buildLoginUrl(String ctx, String returnPath) {
        String safe = (returnPath != null && returnPath.startsWith("/")) ? returnPath : "/restaurants";
        return ctx + "/login?next=" + URLEncoder.encode(safe, StandardCharsets.UTF_8);
    }

    private String cartSummaryJson(List<CartItem> items) {
        BigDecimal subtotal = BigDecimal.ZERO;
        StringBuilder sb = new StringBuilder("{\"itemCount\":").append(countCart(items));
        if (!items.isEmpty()) {
            sb.append(",\"restaurantName\":").append(JsonUtil.quote(items.get(0).getRestaurantName()));
        }
        sb.append(",\"items\":[");
        for (int i = 0; i < items.size(); i++) {
            CartItem ci = items.get(i);
            subtotal = subtotal.add(ci.getSubtotal());
            if (i > 0) sb.append(",");
            sb.append("{\"itemId\":").append(ci.getItemId())
              .append(",\"name\":").append(JsonUtil.quote(ci.getItemName()))
              .append(",\"quantity\":").append(ci.getQuantity())
              .append(",\"unitPrice\":").append(ci.getItemPrice())
              .append(",\"lineTotal\":").append(ci.getSubtotal()).append("}");
        }
        sb.append("],\"subtotal\":").append(subtotal).append("}");
        return sb.toString();
    }

    private String restJson(Restaurant r) {
        return "{\"id\":" + r.getRestaurantId()
                + ",\"name\":" + JsonUtil.quote(r.getName())
                + ",\"cuisine\":" + JsonUtil.quote(r.getCuisineType())
                + ",\"rating\":" + (r.getRating() != null ? r.getRating() : "4.3")
                + ",\"deliveryMins\":" + r.getDeliveryTimeMins()
                + ",\"open\":" + r.isOpen() + "}";
    }

    private String restsArrayJson(List<Restaurant> rests) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < rests.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(restJson(rests.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    private String itemsArrayJson(List<MenuItem> items, String restOverride) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            MenuItem m = items.get(i);
            String rn = (restOverride != null) ? restOverride : m.getRestaurantName();
            if (i > 0) sb.append(",");
            sb.append("{\"itemId\":").append(m.getItemId())
              .append(",\"restaurantId\":").append(m.getRestaurantId())
              .append(",\"restaurantName\":").append(JsonUtil.quote(rn))
              .append(",\"name\":").append(JsonUtil.quote(m.getName()))
              .append(",\"price\":").append(m.getPrice())
              .append(",\"veg\":").append(m.isVeg())
              .append(",\"spice\":").append(JsonUtil.quote(m.getSpiceLevel()))
              .append(",\"bestseller\":").append(m.isBestseller()).append("}");
        }
        sb.append("]");
        return sb.toString();
    }
}
