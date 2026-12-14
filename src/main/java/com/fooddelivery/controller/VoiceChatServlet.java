package com.fooddelivery.controller;

import com.fooddelivery.dao.CartDAO;
import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.CartDAOImpl;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.model.User;
import com.fooddelivery.service.GeminiVoiceService;
import com.fooddelivery.service.VoiceOrderService;
import com.fooddelivery.service.VoiceSessionState;
import com.fooddelivery.service.VoiceToolExecutor;
import com.fooddelivery.service.WeatherService;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Real-time conversational AI endpoint powering CraveKart AI.
 * Supports:
 * - Streaming SSE (`action=stream`) with Gemini function-calling tools & immediate token delivery
 * - JSON single-turn (`action=interpret`) with full tool execution & deterministic MySQL fallback
 * - Gemini Neural Indian English/Kannada audio (`action=tts`)
 * - Preserved quick actions (`confirm`, `pickItem`, `cancelPending`, `?action=session`, `?action=pending`)
 */
@WebServlet("/api/voice-chat")
public class VoiceChatServlet extends HttpServlet {

    public static final String SESSION_PENDING_CONFIRM = "voicePendingOrder";
    public static final String SESSION_PENDING_LOGIN_ACTION = "pendingVoiceCartAction";
    public static final String SESSION_ACTIVE_REST_ID = "activeChatRestaurantId";
    public static final String SESSION_DIALOGUE_STATE = "voiceSessionState";

    public static final class PendingItem implements Serializable {
        private static final long serialVersionUID = 1L;
        public final int itemId;
        public final int restaurantId;
        public final int quantity;

        public PendingItem(int itemId, int restaurantId, int quantity) {
            this.itemId = itemId;
            this.restaurantId = restaurantId;
            this.quantity = quantity;
        }
    }

    private final VoiceOrderService voiceService = new VoiceOrderService();
    private final RestaurantDAO restaurantDAO = new RestaurantDAOImpl();
    private final MenuDAO menuDAO = new MenuDAOImpl();
    private final CartDAO cartDAO = new CartDAOImpl();
    private final GeminiVoiceService geminiService = new GeminiVoiceService(voiceService, restaurantDAO, menuDAO);
    private final VoiceToolExecutor toolExecutor = new VoiceToolExecutor();

    @Override
    public void init() throws ServletException {
        super.init();
        geminiService.warmUpConnectionsAsync();
        Thread t = new Thread(() -> {
            try { voiceService.loadApprovedRestaurantsCached(); } catch (Exception ignored) {}
        }, "ck-voice-db-warmup");
        t.setDaemon(true);
        t.start();
    }

    private VoiceSessionState getOrCreateDialogueState(HttpSession session) {
        Object obj = session.getAttribute(SESSION_DIALOGUE_STATE);
        if (obj instanceof VoiceSessionState) {
            return (VoiceSessionState) obj;
        }
        VoiceSessionState fresh = new VoiceSessionState();
        session.setAttribute(SESSION_DIALOGUE_STATE, fresh);
        return fresh;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        String action = ValidationUtil.trimOrNull(req.getParameter("action"));
        HttpSession session = req.getSession(false);

        if ("session".equalsIgnoreCase(action)) {
            HttpSession active = req.getSession(true);
            String tok = com.fooddelivery.filter.CsrfFilter.getOrCreateToken(active);
            int cc = 0;
            if (active.getAttribute("cartCount") instanceof Integer) {
                cc = (Integer) active.getAttribute("cartCount");
            }
            resp.getWriter().write("{\"ok\":true,\"csrfToken\":" + JsonUtil.quote(tok)
                    + ",\"ctx\":" + JsonUtil.quote(req.getContextPath())
                    + ",\"aiPowered\":" + geminiService.isAvailableNow()
                    + ",\"cartCount\":" + cc + "}");
            return;
        }

        if ("pending".equalsIgnoreCase(action)) {
            if (session == null) {
                resp.getWriter().write("{\"ok\":true,\"hasPending\":false}");
                return;
            }
            Object userObj = session.getAttribute("loggedUser");
            Object pendingObj = session.getAttribute(SESSION_PENDING_LOGIN_ACTION);
            if (!(userObj instanceof User) || !(pendingObj instanceof PendingItem)) {
                resp.getWriter().write("{\"ok\":true,\"hasPending\":false}");
                return;
            }

            PendingItem pi = (PendingItem) pendingObj;
            session.removeAttribute(SESSION_PENDING_LOGIN_ACTION);
            try {
                MenuItem item = menuDAO.getMenuItemById(pi.itemId);
                Restaurant rest = (item != null) ? restaurantDAO.getRestaurantById(item.getRestaurantId()) : null;
                if (item == null || rest == null || !rest.isApproved()) {
                    resp.getWriter().write("{\"ok\":true,\"hasPending\":true,\"status\":\"UNAVAILABLE\",\"reply\":\"Welcome back! Unfortunately that item is no longer available.\"}");
                    return;
                }
                if (!rest.isOpen() || !item.isAvailable()) {
                    resp.getWriter().write("{\"ok\":true,\"hasPending\":true,\"status\":\"UNAVAILABLE\",\"reply\":"
                            + JsonUtil.quote("Welcome back! " + item.getName() + " from " + rest.getName() + " is currently unavailable.") + "}");
                    return;
                }
                session.setAttribute(SESSION_PENDING_CONFIRM, pi);
                VoiceSessionState state = getOrCreateDialogueState(session);
                state.setActiveRestaurant(rest);
                state.rememberLastItem(item, rest, pi.quantity);
                BigDecimal total = item.getPrice().multiply(BigDecimal.valueOf(pi.quantity));
                String reply = "Welcome back! Ready to add " + pi.quantity + " × " + item.getName()
                        + " from " + rest.getName() + " (₹" + item.getPrice() + " each, total ₹" + total + ") to your cart?";
                String spoken = "Welcome back! Ready to add " + pi.quantity + " " + item.getName()
                        + " from " + rest.getName() + " to your cart?";
                resp.getWriter().write("{"
                        + "\"ok\":true,\"hasPending\":true,\"status\":\"CONFIRM_ITEM\","
                        + "\"reply\":" + JsonUtil.quote(reply) + ","
                        + "\"spokenReply\":" + JsonUtil.quote(spoken) + ","
                        + "\"quantity\":" + pi.quantity + ","
                        + "\"restaurant\":" + restaurantJson(rest) + ","
                        + "\"item\":" + menuItemJson(item, rest.getName())
                        + "}");
            } catch (SQLException e) {
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                resp.getWriter().write("{\"ok\":false,\"error\":\"Unable to revalidate pending item.\"}");
            }
            return;
        }

        resp.getWriter().write("{\"ok\":true}");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(true);
        String action = ValidationUtil.trimOrNull(req.getParameter("action"));
        if (action == null) action = "interpret";

        try {
            if ("tts".equalsIgnoreCase(action)) {
                String text = ValidationUtil.trimOrNull(req.getParameter("text"));
                boolean preferFast = "1".equals(req.getParameter("fast")) || "true".equalsIgnoreCase(req.getParameter("fast"));
                GeminiVoiceService.TtsAudio audio = geminiService.synthesizeNaturalSpeechAudio(text, preferFast);
                if (audio != null && audio.bytes != null && audio.bytes.length > 0) {
                    resp.setContentType(audio.mimeType);
                    resp.setHeader("Cache-Control", "private, max-age=600");
                    resp.setContentLength(audio.bytes.length);
                    resp.getOutputStream().write(audio.bytes);
                } else {
                    resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
                }
                return;
            }
            if ("stream".equalsIgnoreCase(action)) {
                handleStreamTurn(req, resp, session);
                return;
            }
            resp.setContentType("application/json;charset=UTF-8");
            if ("confirm".equalsIgnoreCase(action)) {
                handleConfirmCartAdd(req, resp, session);
                return;
            }
            if ("cancelPending".equalsIgnoreCase(action)) {
                session.removeAttribute(SESSION_PENDING_CONFIRM);
                session.removeAttribute(SESSION_PENDING_LOGIN_ACTION);
                getOrCreateDialogueState(session).resetOrderDraft();
                resp.getWriter().write("{\"ok\":true,\"status\":\"CANCELLED\",\"reply\":\"Okay, skipped adding to cart. Tell me anytime if you'd like something else!\",\"spokenReply\":\"No problem, I cleared that. What else can I help with?\"}");
                return;
            }
            if ("pickItem".equalsIgnoreCase(action)) {
                handlePickItem(req, resp, session);
                return;
            }
            handleInterpret(req, resp, session);
        } catch (SQLException e) {
            resp.setContentType("application/json;charset=UTF-8");
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"ok\":false,\"status\":\"ERROR\",\"reply\":\"Database check failed. Please try again.\",\"spokenReply\":\"Sorry, I had trouble reaching the menu database. Please say that again.\"}");
        }
    }

    private void handleStreamTurn(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws SQLException, IOException {
        resp.setContentType("text/event-stream;charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");
        resp.setHeader("Cache-Control", "no-cache");
        resp.setHeader("Connection", "keep-alive");

        PrintWriter pw = resp.getWriter();
        String message = ValidationUtil.trimOrNull(req.getParameter("message"));
        if (message == null) {
            writeSseEvent(pw, "done", "{\"ok\":true,\"status\":\"NOT_FOUND\",\"reply\":\"Please type or speak something!\",\"spokenReply\":\"Go ahead, I am listening.\"}");
            return;
        }

        VoiceSessionState state = getOrCreateDialogueState(session);
        updateContextRestaurantFromReq(req, session, state);
        String langHint = ValidationUtil.trimOrNull(req.getParameter("langHint"));
        if (langHint != null && !langHint.isEmpty()) state.setPreferredLanguage(langHint);
        String returnPath = sanitizeNextPath(req.getParameter("returnPath"), req.getContextPath());

        // Fast-path exact pending confirm / navigation without roundtrip
        String fastJson = checkFastPathJson(req, session, state, message);
        if (fastJson != null) {
            writeSseEvent(pw, "done", fastJson);
            return;
        }

        state.appendConversationTurn("Customer", message);
        GeminiVoiceService.AgentTurnResult agentRes = null;

        if (geminiService.isAvailableNow()) {
            agentRes = geminiService.runAgentTurn(
                    message, state, session, toolExecutor, req.getContextPath(), returnPath,
                    delta -> writeSseEvent(pw, "delta", "{\"text\":" + JsonUtil.quote(delta) + "}"));
        }

        if (agentRes == null) {
            agentRes = executeDeterministicFallback(req, session, state, message);
            writeSseEvent(pw, "delta", "{\"text\":" + JsonUtil.quote(agentRes.reply) + "}");
        }

        state.appendConversationTurn("Assistant", agentRes.reply);
        syncSessionStateAfterAgent(session, state, agentRes);
        writeSseEvent(pw, "done", buildAgentResultJson(agentRes));
    }

    private void handleInterpret(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws SQLException, IOException {
        String message = ValidationUtil.trimOrNull(req.getParameter("message"));
        if (message == null) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"NOT_FOUND\",\"reply\":\"Please type or speak your message.\"}");
            return;
        }

        VoiceSessionState state = getOrCreateDialogueState(session);
        updateContextRestaurantFromReq(req, session, state);
        String langHint = ValidationUtil.trimOrNull(req.getParameter("langHint"));
        if (langHint != null && !langHint.isEmpty()) state.setPreferredLanguage(langHint);
        String returnPath = sanitizeNextPath(req.getParameter("returnPath"), req.getContextPath());

        String fastJson = checkFastPathJson(req, session, state, message);
        if (fastJson != null) {
            resp.getWriter().write(fastJson);
            return;
        }

        state.appendConversationTurn("Customer", message);
        GeminiVoiceService.AgentTurnResult agentRes = null;

        if (geminiService.isAvailableNow()) {
            agentRes = geminiService.runAgentTurn(
                    message, state, session, toolExecutor, req.getContextPath(), returnPath, null);
        }
        if (agentRes == null) {
            agentRes = executeDeterministicFallback(req, session, state, message);
        }

        state.appendConversationTurn("Assistant", agentRes.reply);
        syncSessionStateAfterAgent(session, state, agentRes);
        resp.getWriter().write(buildAgentResultJson(agentRes));
    }

    private void updateContextRestaurantFromReq(HttpServletRequest req, HttpSession session, VoiceSessionState state) throws SQLException {
        int ctxRestId = ValidationUtil.parseInt(req.getParameter("contextRestaurantId"), -1);
        if (ctxRestId > 0 && state.getActiveRestaurantId() == null) {
            Restaurant r = restaurantDAO.getRestaurantById(ctxRestId);
            if (r != null && r.isApproved()) {
                state.setActiveRestaurant(r);
                session.setAttribute(SESSION_ACTIVE_REST_ID, r.getRestaurantId());
            }
        }
        if (state.getActiveRestaurantId() == null) {
            Object sessRest = session.getAttribute(SESSION_ACTIVE_REST_ID);
            if (sessRest instanceof Integer && (Integer) sessRest > 0) {
                Restaurant r = restaurantDAO.getRestaurantById((Integer) sessRest);
                if (r != null) state.setActiveRestaurant(r);
            }
        }
        if (state.getActiveRestaurantId() == null && session.getAttribute("loggedUser") instanceof User) {
            User u = (User) session.getAttribute("loggedUser");
            Integer cartRestId = cartDAO.getCartRestaurantId(u.getUserId());
            if (cartRestId != null && cartRestId > 0) {
                Restaurant r = restaurantDAO.getRestaurantById(cartRestId);
                if (r != null) state.setActiveRestaurant(r);
            }
        }
    }

    private String checkFastPathJson(HttpServletRequest req, HttpSession session, VoiceSessionState state, String message) throws SQLException {
        String low = message.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();

        if (low.equals("open cart") || low.equals("go to cart") || low.equals("view cart")
                || low.equals("open my cart") || low.equals("take me to my cart")) {
            return "{\"ok\":true,\"engine\":\"fast-nav\",\"status\":\"NAVIGATE\",\"url\":"
                    + JsonUtil.quote(req.getContextPath() + "/cart")
                    + ",\"reply\":\"Opening your cart now.\",\"spokenReply\":\"Sure, opening your cart now.\"}";
        }
        if (low.equals("open orders") || low.equals("my orders") || low.equals("track my order")) {
            return "{\"ok\":true,\"engine\":\"fast-nav\",\"status\":\"NAVIGATE\",\"url\":"
                    + JsonUtil.quote(req.getContextPath() + "/orders")
                    + ",\"reply\":\"Opening your orders page.\",\"spokenReply\":\"Opening your orders page.\"}";
        }

        // Exact pending item confirmation ("Yes", "Autocart", "No")
        Object pendingObj = session.getAttribute(SESSION_PENDING_CONFIRM);
        PendingItem pending = (pendingObj instanceof PendingItem) ? (PendingItem) pendingObj : null;
        if (pending != null && !state.isAwaitingOptionReadout()) {
            if (isAffirmativeReply(low)) {
                return executeCartAddJson(req, session, state, pending.itemId, pending.quantity, false);
            }
            if (isShortNegativeReply(low)) {
                session.removeAttribute(SESSION_PENDING_CONFIRM);
                return "{\"ok\":true,\"engine\":\"fast-nav\",\"status\":\"CANCELLED\",\"reply\":\"No problem, skipped adding it.\",\"spokenReply\":\"Okay, skipped that.\"}";
            }
        }
        return null;
    }

    private GeminiVoiceService.AgentTurnResult executeDeterministicFallback(HttpServletRequest req, HttpSession session,
                                                                           VoiceSessionState state, String message) throws SQLException {
        String low = message != null ? message.toLowerCase(Locale.ROOT).trim() : "";
        String ctx = req.getContextPath() != null ? req.getContextPath() : "";
        String ret = sanitizeNextPath(req.getParameter("returnPath"), ctx);

        if (low.contains("weather") || low.contains("temperature") || low.contains("rain")) {
            String wx = WeatherService.getCurrentWeatherSummary("Bengaluru");
            GeminiVoiceService.AgentTurnResult r = new GeminiVoiceService.AgentTurnResult();
            r.engine = "open-meteo";
            r.uiStatus = "GENERAL_AI";
            r.reply = wx;
            r.spokenReply = wx;
            return r;
        }
        if (low.contains("cart alli") || low.contains("in my cart") || low.contains("show cart") || low.contains("view cart")) {
            VoiceToolExecutor.ToolOutcome t = toolExecutor.execute("manage_cart",
                    Collections.singletonMap("operation", "VIEW"), state, session, ctx, ret);
            return buildFallbackFromTool(t, "CART_VIEW".equals(t.uiStatus)
                    ? "Your cart has " + (t.cartCount != null ? t.cartCount : 0) + " item(s)." : "Please sign in to view your cart.");
        }
        if (low.contains("checkout") || low.contains("place order")) {
            VoiceToolExecutor.ToolOutcome t = toolExecutor.execute("order_and_checkout",
                    Collections.singletonMap("operation", "PREPARE_CHECKOUT"), state, session, ctx, ret);
            return buildFallbackFromTool(t, "CHECKOUT_SUMMARY".equals(t.uiStatus)
                    ? "Checkout is ready for ₹" + state.getPendingCheckoutGrandTotal() + " at your saved address. Shall I place your Cash on Delivery order?"
                    : "Please check your cart or sign in first.");
        }
        if (low.contains("order ellide") || low.contains("track order") || low.contains("my order")) {
            VoiceToolExecutor.ToolOutcome t = toolExecutor.execute("order_and_checkout",
                    Collections.singletonMap("operation", "TRACK_ORDERS"), state, session, ctx, ret);
            return buildFallbackFromTool(t, t.orderId != null
                    ? "Your latest order #" + t.orderId + " is ready to track." : "Please sign in or place an order to track it.");
        }
        if (low.contains("joke") || low.contains("explain ") || low.contains("inheritance") || low.contains("java ")
                || low.contains("python") || low.contains("artificial intelligence") || low.contains("suggest a movie")
                || low.contains("ಜೋಕ್") || low.contains("ಅರ್ಥಮಾಡಿಸಿ") || low.contains("ಜಾವಾ")) {
            GeminiVoiceService.AgentTurnResult r = new GeminiVoiceService.AgentTurnResult();
            r.engine = "nlu-mysql";
            r.uiStatus = "GENERAL_AI";
            r.reply = "AI quota is catching its breath for a few seconds—please ask that again right away!";
            r.spokenReply = "Give me just a few seconds to reconnect to Gemini and ask that again!";
            return r;
        }

        Object pendingObj = session.getAttribute(SESSION_PENDING_CONFIRM);
        PendingItem pending = (pendingObj instanceof PendingItem) ? (PendingItem) pendingObj : null;
        Integer pItemId = (pending != null) ? pending.itemId : null;
        int pQty = (pending != null) ? pending.quantity : 1;

        VoiceOrderService.MatchResult mr = voiceService.converse(message, state.getActiveRestaurantId(), state, pItemId, pQty);

        if (mr.getStatus() == VoiceOrderService.Status.CONFIRM_ITEM && mr.getMatchedItem() != null) {
            session.setAttribute(SESSION_PENDING_CONFIRM,
                    new PendingItem(mr.getMatchedItem().getItemId(), mr.getMatchedItem().getRestaurantId(), mr.getQuantity()));
        } else if (mr.isClearPendingConfirm() || mr.getStatus() == VoiceOrderService.Status.CANCELLED
                || mr.getStatus() == VoiceOrderService.Status.ASK_RESTAURANT
                || mr.getStatus() == VoiceOrderService.Status.ASK_QUANTITY
                || mr.getStatus() == VoiceOrderService.Status.AMBIGUOUS_ITEMS
                || mr.getStatus() == VoiceOrderService.Status.ASK_OPTION_READOUT) {
            session.removeAttribute(SESSION_PENDING_CONFIRM);
        }

        GeminiVoiceService.AgentTurnResult res = new GeminiVoiceService.AgentTurnResult();
        res.reply = mr.getReply();
        res.spokenReply = mr.getSpokenReply();
        res.uiStatus = mr.getStatus().name();
        res.engine = "nlu-mysql";
        res.restaurant = mr.getRestaurant();
        res.matchedItem = mr.getMatchedItem();
        res.quantity = mr.getQuantity();
        res.itemOptions = mr.getItemOptions() != null ? mr.getItemOptions() : Collections.emptyList();
        res.restaurantOptions = mr.getRestaurantOptions() != null ? mr.getRestaurantOptions() : Collections.emptyList();
        return res;
    }

    private GeminiVoiceService.AgentTurnResult buildFallbackFromTool(VoiceToolExecutor.ToolOutcome t, String msg) {
        GeminiVoiceService.AgentTurnResult res = new GeminiVoiceService.AgentTurnResult();
        res.engine = "nlu-mysql";
        res.uiStatus = t.uiStatus;
        res.restaurant = t.restaurant;
        res.matchedItem = t.matchedItem;
        res.quantity = t.quantity;
        res.cartCount = t.cartCount;
        res.navigateUrl = t.navigateUrl;
        res.loginUrl = t.loginUrl;
        res.orderId = t.orderId;
        res.reply = msg;
        res.spokenReply = msg;
        return res;
    }

    private void syncSessionStateAfterAgent(HttpSession session, VoiceSessionState state, GeminiVoiceService.AgentTurnResult agentRes) {
        if (state.getActiveRestaurantId() != null) {
            session.setAttribute(SESSION_ACTIVE_REST_ID, state.getActiveRestaurantId());
        } else {
            session.removeAttribute(SESSION_ACTIVE_REST_ID);
        }
        if ("CONFIRM_ITEM".equals(agentRes.uiStatus) && agentRes.matchedItem != null) {
            session.setAttribute(SESSION_PENDING_CONFIRM,
                    new PendingItem(agentRes.matchedItem.getItemId(), agentRes.matchedItem.getRestaurantId(), agentRes.quantity));
        }
    }

    private void handlePickItem(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws SQLException, IOException {
        int itemId = ValidationUtil.parseInt(req.getParameter("itemId"), -1);
        int qty = Math.max(1, Math.min(20, ValidationUtil.parseInt(req.getParameter("quantity"), 1)));
        if (itemId <= 0) {
            resp.getWriter().write("{\"ok\":false,\"status\":\"NOT_FOUND\",\"reply\":\"Invalid menu item selection.\"}");
            return;
        }
        MenuItem item = menuDAO.getMenuItemById(itemId);
        Restaurant rest = (item != null) ? restaurantDAO.getRestaurantById(item.getRestaurantId()) : null;
        if (item == null || rest == null || !rest.isApproved()) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"NOT_FOUND\",\"reply\":\"That item is no longer available.\"}");
            return;
        }
        if (!item.isAvailable() || !rest.isOpen()) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"UNAVAILABLE\",\"reply\":"
                    + JsonUtil.quote("Sorry, " + item.getName() + " from " + rest.getName() + " is currently unavailable.") + "}");
            return;
        }

        VoiceSessionState state = getOrCreateDialogueState(session);
        state.setActiveRestaurant(rest);
        state.setAwaitingOptionReadout(false);
        state.clearAwaitingQuantity();
        state.rememberLastItem(item, rest, qty);

        session.setAttribute(SESSION_ACTIVE_REST_ID, rest.getRestaurantId());
        session.setAttribute(SESSION_PENDING_CONFIRM, new PendingItem(item.getItemId(), rest.getRestaurantId(), qty));
        BigDecimal total = item.getPrice().multiply(BigDecimal.valueOf(qty));
        String reply = "I found " + qty + " × " + item.getName() + " from " + rest.getName()
                + " (₹" + item.getPrice() + " each, total ₹" + total + "). Shall I add it to your cart?";
        String spoken = "Great choice! " + qty + " " + item.getName() + " from " + rest.getName()
                + ", coming to " + total.stripTrailingZeros().toPlainString() + " rupees. Shall I add it to your cart?";
        resp.getWriter().write("{"
                + "\"ok\":true,\"status\":\"CONFIRM_ITEM\","
                + "\"reply\":" + JsonUtil.quote(reply) + ","
                + "\"spokenReply\":" + JsonUtil.quote(spoken) + ","
                + "\"quantity\":" + qty + ","
                + "\"restaurant\":" + restaurantJson(rest) + ","
                + "\"item\":" + menuItemJson(item, rest.getName())
                + "}");
    }

    private void handleConfirmCartAdd(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws SQLException, IOException {
        int itemId = ValidationUtil.parseInt(req.getParameter("itemId"), -1);
        int qty = ValidationUtil.parseInt(req.getParameter("quantity"), -1);
        boolean replace = "true".equalsIgnoreCase(req.getParameter("replace"));

        Object pendingObj = session.getAttribute(SESSION_PENDING_CONFIRM);
        if (itemId <= 0 && pendingObj instanceof PendingItem) {
            PendingItem pi = (PendingItem) pendingObj;
            itemId = pi.itemId;
            if (qty <= 0) qty = pi.quantity;
        }
        if (qty <= 0) qty = 1;
        qty = Math.min(20, qty);

        if (itemId <= 0) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"NOT_FOUND\",\"reply\":\"Nothing is awaiting confirmation. Tell me what dish you'd like to order!\"}");
            return;
        }
        resp.getWriter().write(executeCartAddJson(req, session, getOrCreateDialogueState(session), itemId, qty, replace));
    }

    private String executeCartAddJson(HttpServletRequest req, HttpSession session,
                                      VoiceSessionState state, int itemId, int qty, boolean replace) throws SQLException {
        MenuItem item = menuDAO.getMenuItemById(itemId);
        Restaurant rest = (item != null) ? restaurantDAO.getRestaurantById(item.getRestaurantId()) : null;
        if (item == null || rest == null || !rest.isApproved()) {
            session.removeAttribute(SESSION_PENDING_CONFIRM);
            return "{\"ok\":true,\"status\":\"NOT_FOUND\",\"reply\":\"Sorry, that menu item could not be verified.\"}";
        }
        if (!item.isAvailable() || !rest.isOpen()) {
            session.removeAttribute(SESSION_PENDING_CONFIRM);
            return "{\"ok\":true,\"status\":\"UNAVAILABLE\",\"reply\":"
                    + JsonUtil.quote("Sorry, " + item.getName() + " from " + rest.getName() + " is currently unavailable.") + "}";
        }

        Object userObj = session.getAttribute("loggedUser");
        if (!(userObj instanceof User)) {
            session.setAttribute(SESSION_PENDING_LOGIN_ACTION, new PendingItem(item.getItemId(), rest.getRestaurantId(), qty));
            String nextPath = sanitizeNextPath(req.getParameter("returnPath"), req.getContextPath());
            String loginUrl = req.getContextPath() + "/login?next=" + java.net.URLEncoder.encode(nextPath, java.nio.charset.StandardCharsets.UTF_8);
            String authMsg = "Please sign in first to save " + qty + " × " + item.getName() + " from " + rest.getName() + " to your cart. I'll keep it ready right after you log in!";
            return "{"
                    + "\"ok\":true,\"status\":\"AUTH_REQUIRED\","
                    + "\"loginUrl\":" + JsonUtil.quote(loginUrl) + ","
                    + "\"reply\":" + JsonUtil.quote(authMsg) + ","
                    + "\"spokenReply\":" + JsonUtil.quote("Sure! Please sign in first, and I will keep " + qty + " " + item.getName() + " ready for your cart right after login.")
                    + "}";
        }

        User user = (User) userObj;
        try {
            cartDAO.addOrIncrementItem(user.getUserId(), item.getItemId(), qty, replace);
            int cartCount = cartDAO.getCartItemCount(user.getUserId());
            session.setAttribute("cartCount", cartCount);
            session.removeAttribute(SESSION_PENDING_CONFIRM);
            session.removeAttribute(SESSION_PENDING_LOGIN_ACTION);
            state.rememberLastItem(item, rest, qty);
            state.setActiveRestaurant(rest);

            BigDecimal total = item.getPrice().multiply(BigDecimal.valueOf(qty));
            String reply = "✓ Added " + qty + " × " + item.getName() + " from " + rest.getName()
                    + " (₹" + total + ") to your cart.";
            String spoken = "Done! Added " + qty + " " + item.getName() + " to your cart. "
                    + "Want anything else, or shall I prepare checkout?";
            return "{"
                    + "\"ok\":true,\"status\":\"ADDED\","
                    + "\"cartCount\":" + cartCount + ","
                    + "\"url\":" + JsonUtil.quote(req.getContextPath() + "/cart") + ","
                    + "\"reply\":" + JsonUtil.quote(reply) + ","
                    + "\"spokenReply\":" + JsonUtil.quote(spoken)
                    + "}";
        } catch (IllegalStateException diffEx) {
            if ("DIFFERENT_RESTAURANT".equals(diffEx.getMessage())) {
                String diffMsg = "Your cart currently has items from another restaurant. Replace your cart with "
                        + qty + " × " + item.getName() + " from " + rest.getName() + "?";
                return "{"
                        + "\"ok\":true,\"status\":\"DIFFERENT_RESTAURANT\","
                        + "\"itemId\":" + item.getItemId() + ","
                        + "\"quantity\":" + qty + ","
                        + "\"reply\":" + JsonUtil.quote(diffMsg) + ","
                        + "\"spokenReply\":" + JsonUtil.quote("Your cart already has items from another restaurant. Replace your cart with " + qty + " " + item.getName() + " from " + rest.getName() + "?")
                        + "}";
            }
            throw diffEx;
        }
    }

    private String buildAgentResultJson(GeminiVoiceService.AgentTurnResult res) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"ok\":true");
        sb.append(",\"engine\":").append(JsonUtil.quote(res.engine));
        sb.append(",\"status\":").append(JsonUtil.quote(res.uiStatus != null ? res.uiStatus : "GENERAL_AI"));
        sb.append(",\"reply\":").append(JsonUtil.quote(res.reply));
        sb.append(",\"spokenReply\":").append(JsonUtil.quote(res.spokenReply));
        sb.append(",\"quantity\":").append(res.quantity);
        if (res.cartCount != null) sb.append(",\"cartCount\":").append(res.cartCount);
        if (res.navigateUrl != null) sb.append(",\"url\":").append(JsonUtil.quote(res.navigateUrl));
        if (res.loginUrl != null) sb.append(",\"loginUrl\":").append(JsonUtil.quote(res.loginUrl));
        if (res.orderId != null) sb.append(",\"orderId\":").append(res.orderId);
        if (res.restaurant != null) sb.append(",\"restaurant\":").append(restaurantJson(res.restaurant));
        if (res.matchedItem != null) {
            String rName = res.restaurant != null ? res.restaurant.getName() : res.matchedItem.getRestaurantName();
            sb.append(",\"item\":").append(menuItemJson(res.matchedItem, rName));
        }
        sb.append(",\"itemOptions\":[");
        for (int i = 0; i < res.itemOptions.size(); i++) {
            if (i > 0) sb.append(",");
            MenuItem m = res.itemOptions.get(i);
            String rName = res.restaurant != null ? res.restaurant.getName() : m.getRestaurantName();
            sb.append(menuItemJson(m, rName));
        }
        sb.append("],\"restaurantOptions\":[");
        for (int i = 0; i < res.restaurantOptions.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(restaurantJson(res.restaurantOptions.get(i)));
        }
        sb.append("]}");
        return sb.toString();
    }

    private static void writeSseEvent(PrintWriter pw, String eventName, String dataJson) {
        if (pw == null) return;
        synchronized (pw) {
            pw.write("event: " + eventName + "\n");
            pw.write("data: " + dataJson + "\n\n");
            pw.flush();
        }
    }

    private String restaurantJson(Restaurant r) {
        return "{"
                + "\"id\":" + r.getRestaurantId() + ","
                + "\"name\":" + JsonUtil.quote(r.getName()) + ","
                + "\"cuisine\":" + JsonUtil.quote(r.getCuisineType()) + ","
                + "\"open\":" + r.isOpen()
                + "}";
    }

    private String menuItemJson(MenuItem m, String restName) {
        return "{"
                + "\"itemId\":" + m.getItemId() + ","
                + "\"restaurantId\":" + m.getRestaurantId() + ","
                + "\"name\":" + JsonUtil.quote(m.getName()) + ","
                + "\"restaurantName\":" + JsonUtil.quote(restName) + ","
                + "\"price\":" + m.getPrice().toPlainString() + ","
                + "\"veg\":" + m.isVeg() + ","
                + "\"available\":" + m.isAvailable() + ","
                + "\"imageUrl\":" + JsonUtil.quote(m.getImageUrl())
                + "}";
    }

    private boolean isAffirmativeReply(String low) {
        return "yes".equals(low) || "yeah".equals(low) || "yep".equals(low) || "ok".equals(low)
                || "okay".equals(low) || "confirm".equals(low) || "add".equals(low)
                || "add it".equals(low) || "yes add".equals(low) || "yes add it".equals(low)
                || "yes please".equals(low) || "sure".equals(low) || "go ahead".equals(low)
                || "please add".equals(low) || "haan".equals(low) || "houdu".equals(low)
                || "autocart".equals(low) || "auto cart".equals(low)
                || "add to cart".equals(low) || "add to card".equals(low) || "add cart".equals(low);
    }

    private boolean isShortNegativeReply(String low) {
        return "no".equals(low) || "nope".equals(low) || "cancel".equals(low)
                || "skip".equals(low) || "no thanks".equals(low) || "dont add".equals(low) || "do not add".equals(low);
    }

    private String sanitizeNextPath(String returnPath, String ctx) {
        if (returnPath != null && returnPath.startsWith("/") && !returnPath.startsWith("//")) {
            if (ctx != null && !ctx.isEmpty() && returnPath.startsWith(ctx + "/")) {
                return returnPath.substring(ctx.length());
            }
            return returnPath;
        }
        return "/restaurants";
    }
}
