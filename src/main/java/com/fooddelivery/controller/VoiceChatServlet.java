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
import com.fooddelivery.service.VoiceOrderService;
import com.fooddelivery.service.VoiceSessionState;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

/**
 * Stateful MySQL-backed conversational endpoint powering the CraveKart Care Bot & Jarvis Voice Agent.
 * Reuses MenuDAO, RestaurantDAO, CartDAO, CsrfFilter, VoiceSessionState, and existing session authentication.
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
        resp.setContentType("application/json;charset=UTF-8");
        HttpSession session = req.getSession(true);
        String action = ValidationUtil.trimOrNull(req.getParameter("action"));
        if (action == null) action = "interpret";

        try {
            if ("confirm".equalsIgnoreCase(action)) {
                handleConfirmCartAdd(req, resp, session);
                return;
            }
            if ("cancelPending".equalsIgnoreCase(action)) {
                session.removeAttribute(SESSION_PENDING_CONFIRM);
                session.removeAttribute(SESSION_PENDING_LOGIN_ACTION);
                getOrCreateDialogueState(session).resetOrderDraft();
                resp.getWriter().write("{\"ok\":true,\"status\":\"CANCELLED\",\"reply\":\"Okay, skipped adding to cart. Tell me anytime if you'd like something else!\",\"spokenReply\":\"No problem, I cleared that. What else can I get for you?\"}");
                return;
            }
            if ("pickItem".equalsIgnoreCase(action)) {
                handlePickItem(req, resp, session);
                return;
            }
            handleInterpret(req, resp, session);
        } catch (SQLException e) {
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write("{\"ok\":false,\"status\":\"ERROR\",\"reply\":\"Database check failed. Please try again.\",\"spokenReply\":\"Sorry, I had trouble reaching the menu database. Please say that again.\"}");
        }
    }

    private void handleInterpret(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws SQLException, IOException {
        String message = ValidationUtil.trimOrNull(req.getParameter("message"));
        if (message == null) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"NOT_FOUND\",\"reply\":\"Please type or speak your order.\"}");
            return;
        }

        VoiceSessionState state = getOrCreateDialogueState(session);
        String low = message.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();

        if (low.equals("open cart") || low.equals("go to cart") || low.equals("view cart") || low.equals("show cart")
                || low.equals("my cart") || low.equals("open my cart") || low.equals("take me to my cart")) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"NAVIGATE\",\"url\":"
                    + JsonUtil.quote(req.getContextPath() + "/cart")
                    + ",\"reply\":\"Opening your cart now.\",\"spokenReply\":\"Sure, opening your cart now.\"}");
            return;
        }
        if (low.equals("checkout") || low.equals("go to checkout") || low.equals("open checkout")
                || low.equals("proceed to checkout") || low.equals("take me to checkout")) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"NAVIGATE\",\"url\":"
                    + JsonUtil.quote(req.getContextPath() + "/checkout")
                    + ",\"reply\":\"Opening checkout for your review.\",\"spokenReply\":\"Opening checkout so you can review and place your order.\"}");
            return;
        }
        if (low.equals("my orders") || low.equals("open orders") || low.equals("track order") || low.equals("track my order")) {
            resp.getWriter().write("{\"ok\":true,\"status\":\"NAVIGATE\",\"url\":"
                    + JsonUtil.quote(req.getContextPath() + "/orders")
                    + ",\"reply\":\"Opening your orders page.\",\"spokenReply\":\"Opening your orders page.\"}");
            return;
        }

        Object pendingObj = session.getAttribute(SESSION_PENDING_CONFIRM);
        PendingItem pending = (pendingObj instanceof PendingItem) ? (PendingItem) pendingObj : null;
        if (pending != null && !state.isAwaitingOptionReadout()) {
            if (isAffirmativeReply(low)) {
                executeCartAdd(req, resp, session, state, pending.itemId, pending.quantity, false);
                return;
            }
            if (isShortNegativeReply(low)) {
                session.removeAttribute(SESSION_PENDING_CONFIRM);
                resp.getWriter().write("{\"ok\":true,\"status\":\"CANCELLED\",\"reply\":\"No problem, I didn't add it. What else can I find for you?\",\"spokenReply\":\"Okay, I won't add that. What else sounds good?\"}");
                return;
            }
        }

        int ctxRestId = ValidationUtil.parseInt(req.getParameter("contextRestaurantId"), -1);
        Integer effectiveCtx = (ctxRestId > 0) ? ctxRestId : null;
        if (effectiveCtx == null && state.getActiveRestaurantId() != null) {
            effectiveCtx = state.getActiveRestaurantId();
        }
        if (effectiveCtx == null) {
            Object sessRest = session.getAttribute(SESSION_ACTIVE_REST_ID);
            if (sessRest instanceof Integer && (Integer) sessRest > 0) {
                effectiveCtx = (Integer) sessRest;
            }
        }
        if (effectiveCtx == null && session.getAttribute("loggedUser") instanceof User) {
            User u = (User) session.getAttribute("loggedUser");
            effectiveCtx = cartDAO.getCartRestaurantId(u.getUserId());
        }

        Integer pItemId = (pending != null) ? pending.itemId : null;
        int pQty = (pending != null) ? pending.quantity : 1;

        VoiceOrderService.MatchResult res = voiceService.converse(message, effectiveCtx, state, pItemId, pQty);

        if (res.getRestaurant() != null) {
            session.setAttribute(SESSION_ACTIVE_REST_ID, res.getRestaurant().getRestaurantId());
        } else if (state.getActiveRestaurantId() == null) {
            session.removeAttribute(SESSION_ACTIVE_REST_ID);
        }

        if (res.getStatus() == VoiceOrderService.Status.CONFIRM_ITEM && res.getMatchedItem() != null) {
            session.setAttribute(SESSION_PENDING_CONFIRM,
                    new PendingItem(res.getMatchedItem().getItemId(),
                            res.getMatchedItem().getRestaurantId(),
                            res.getQuantity()));
        } else if (res.isClearPendingConfirm() || res.getStatus() == VoiceOrderService.Status.CANCELLED
                || res.getStatus() == VoiceOrderService.Status.ASK_RESTAURANT
                || res.getStatus() == VoiceOrderService.Status.ASK_QUANTITY
                || res.getStatus() == VoiceOrderService.Status.AMBIGUOUS_ITEMS
                || res.getStatus() == VoiceOrderService.Status.ASK_OPTION_READOUT) {
            session.removeAttribute(SESSION_PENDING_CONFIRM);
        }

        writeMatchResultJson(resp, res);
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
        executeCartAdd(req, resp, session, getOrCreateDialogueState(session), itemId, qty, replace);
    }

    private void executeCartAdd(HttpServletRequest req, HttpServletResponse resp, HttpSession session,
                                VoiceSessionState state, int itemId, int qty, boolean replace) throws SQLException, IOException {
        MenuItem item = menuDAO.getMenuItemById(itemId);
        Restaurant rest = (item != null) ? restaurantDAO.getRestaurantById(item.getRestaurantId()) : null;
        if (item == null || rest == null || !rest.isApproved()) {
            session.removeAttribute(SESSION_PENDING_CONFIRM);
            resp.getWriter().write("{\"ok\":true,\"status\":\"NOT_FOUND\",\"reply\":\"Sorry, that menu item could not be verified.\"}");
            return;
        }
        if (!item.isAvailable() || !rest.isOpen()) {
            session.removeAttribute(SESSION_PENDING_CONFIRM);
            resp.getWriter().write("{\"ok\":true,\"status\":\"UNAVAILABLE\",\"reply\":"
                    + JsonUtil.quote("Sorry, " + item.getName() + " from " + rest.getName() + " is currently unavailable.") + "}");
            return;
        }

        Object userObj = session.getAttribute("loggedUser");
        if (!(userObj instanceof User)) {
            session.setAttribute(SESSION_PENDING_LOGIN_ACTION, new PendingItem(item.getItemId(), rest.getRestaurantId(), qty));
            String nextPath = sanitizeNextPath(req.getParameter("returnPath"), req.getContextPath());
            String loginUrl = req.getContextPath() + "/login?next=" + java.net.URLEncoder.encode(nextPath, "UTF-8");
            String authMsg = "Please sign in first to save " + qty + " × " + item.getName() + " from " + rest.getName() + " to your cart. I'll keep it ready right after you log in!";
            resp.getWriter().write("{"
                    + "\"ok\":true,\"status\":\"AUTH_REQUIRED\","
                    + "\"loginUrl\":" + JsonUtil.quote(loginUrl) + ","
                    + "\"reply\":" + JsonUtil.quote(authMsg) + ","
                    + "\"spokenReply\":" + JsonUtil.quote("Sure! Please sign in first, and I will keep " + qty + " " + item.getName() + " ready for your cart right after login.")
                    + "}");
            return;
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
            String spoken = "Done! I've added " + qty + " " + item.getName() + " to your cart. "
                    + "Want anything else from " + rest.getName() + ", or should I open checkout?";
            resp.getWriter().write("{"
                    + "\"ok\":true,\"status\":\"ADDED\","
                    + "\"cartCount\":" + cartCount + ","
                    + "\"cartUrl\":" + JsonUtil.quote(req.getContextPath() + "/cart") + ","
                    + "\"reply\":" + JsonUtil.quote(reply) + ","
                    + "\"spokenReply\":" + JsonUtil.quote(spoken)
                    + "}");
        } catch (IllegalStateException diffEx) {
            if ("DIFFERENT_RESTAURANT".equals(diffEx.getMessage())) {
                String diffMsg = "Your cart currently has items from another restaurant. Replace your cart with "
                        + qty + " × " + item.getName() + " from " + rest.getName() + "?";
                resp.getWriter().write("{"
                        + "\"ok\":true,\"status\":\"DIFFERENT_RESTAURANT\","
                        + "\"itemId\":" + item.getItemId() + ","
                        + "\"quantity\":" + qty + ","
                        + "\"reply\":" + JsonUtil.quote(diffMsg) + ","
                        + "\"spokenReply\":" + JsonUtil.quote("Your cart already has items from another kitchen. Want me to replace your cart with " + qty + " " + item.getName() + " from " + rest.getName() + "?")
                        + "}");
                return;
            }
            throw diffEx;
        }
    }

    private void writeMatchResultJson(HttpServletResponse resp, VoiceOrderService.MatchResult res) throws IOException {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"ok\":true");
        sb.append(",\"status\":").append(JsonUtil.quote(res.getStatus().name()));
        sb.append(",\"reply\":").append(JsonUtil.quote(res.getReply()));
        sb.append(",\"spokenReply\":").append(JsonUtil.quote(res.getSpokenReply()));
        sb.append(",\"quantity\":").append(res.getQuantity());
        if (res.getRestaurant() != null) {
            sb.append(",\"restaurant\":").append(restaurantJson(res.getRestaurant()));
        }
        if (res.getMatchedItem() != null) {
            String rName = res.getRestaurant() != null ? res.getRestaurant().getName() : res.getMatchedItem().getRestaurantName();
            sb.append(",\"item\":").append(menuItemJson(res.getMatchedItem(), rName));
        }
        sb.append(",\"itemOptions\":[");
        List<MenuItem> opts = res.getItemOptions();
        for (int i = 0; i < opts.size(); i++) {
            if (i > 0) sb.append(",");
            MenuItem m = opts.get(i);
            String rName = res.getRestaurant() != null ? res.getRestaurant().getName() : m.getRestaurantName();
            sb.append(menuItemJson(m, rName));
        }
        sb.append("],\"restaurantOptions\":[");
        List<Restaurant> ropts = res.getRestaurantOptions();
        for (int i = 0; i < ropts.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(restaurantJson(ropts.get(i)));
        }
        sb.append("]}");
        resp.getWriter().write(sb.toString());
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
                + "\"available\":" + m.isAvailable()
                + "}";
    }

    private boolean isAffirmativeReply(String low) {
        return "yes".equals(low) || "yeah".equals(low) || "yep".equals(low) || "ok".equals(low)
                || "okay".equals(low) || "confirm".equals(low) || "add".equals(low)
                || "add it".equals(low) || "yes add".equals(low) || "yes add it".equals(low)
                || "yes please".equals(low) || "sure".equals(low) || "go ahead".equals(low)
                || "please add".equals(low) || "haan".equals(low) || "houdu".equals(low);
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
