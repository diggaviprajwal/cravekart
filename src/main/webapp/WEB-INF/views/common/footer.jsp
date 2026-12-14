<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, com.fooddelivery.model.User, com.fooddelivery.model.Order, com.fooddelivery.dao.impl.OrderDAOImpl, com.fooddelivery.util.ValidationUtil" %>
<%
    User fUser = (User) session.getAttribute("loggedUser");
    String fCtx = request.getContextPath();
    String fUri = request.getRequestURI();
    Order activeOrder = null;
    if (fUser != null && "CUSTOMER".equals(fUser.getRole())
            && (fUri == null || (!fUri.contains("tracking.jsp") && !fUri.contains("details.jsp")))) {
        try {
            List<Order> userOrders = new OrderDAOImpl().getOrdersByUserId(fUser.getUserId());
            for (Order uo : userOrders) {
                if (!"DELIVERED".equals(uo.getOrderStatus()) && !"CANCELLED".equals(uo.getOrderStatus())) {
                    activeOrder = uo;
                    break;
                }
            }
        } catch (Exception ignored) {}
    }
%>
</main>

<% if (activeOrder != null) { %>
<a href="<%= fCtx %>/track?orderId=<%= activeOrder.getOrderId() %>" class="live-order-float" id="globalActiveOrderPill" data-order-id="<%= activeOrder.getOrderId() %>">
    <span class="live-dot"></span>
    <div>
        <div id="globalPillStatus" style="font-size:0.72rem;text-transform:uppercase;letter-spacing:0.04em;color:#FED7AA;font-weight:800">
            <%= ValidationUtil.escapeHtml(activeOrder.getOrderStatus().replace('_', ' ')) %>
        </div>
        <strong style="font-size:0.9rem">Order #<%= activeOrder.getOrderId() %> · <%= ValidationUtil.escapeHtml(activeOrder.getRestaurantName()) %></strong>
    </div>
    <span class="btn btn-primary btn-sm">Track Live →</span>
</a>
<script>
(function () {
    var pillTimer = setInterval(function () {
        var pill = document.getElementById('globalActiveOrderPill');
        if (!pill) { clearInterval(pillTimer); return; }
        fetch('<%= fCtx %>/track?orderId=' + pill.getAttribute('data-order-id') + '&format=json', { headers: { 'Accept': 'application/json' } })
            .then(function (r) {
                if (!r.ok) { clearInterval(pillTimer); pill.style.display = 'none'; return null; }
                return r.json();
            })
            .then(function (d) {
                if (!d || !d.ok) return;
                var st = document.getElementById('globalPillStatus');
                if (st) st.textContent = d.orderStatus.replace(/_/g, ' ') + (d.etaMins > 0 ? (' · ~' + d.etaMins + 'm') : '');
                if (d.orderStatus === 'DELIVERED' || d.orderStatus === 'CANCELLED') {
                    pill.style.display = 'none';
                    clearInterval(pillTimer);
                }
            }).catch(function () {});
    }, 8000);
})();
</script>
<% } %>

<% if (Boolean.TRUE.equals(request.getAttribute("minimalFooter"))) { %>
<footer style="margin-top:16px;padding:14px 0 18px;border-top:1px solid var(--border);color:var(--ink-muted);font-size:0.78rem">
    <div class="container" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
        <span>© 2026 CraveKart · Food you can almost taste.</span>
        <div style="display:flex;gap:14px">
            <a href="<%= fCtx %>/restaurants">Explore Kitchens</a>
            <a href="<%= fCtx %>/orders">Track Order</a>
            <a href="<%= fCtx %>/styleguide">Styleguide</a>
        </div>
    </div>
</footer>
<% } else { %>
<footer class="cw-footer">
    <div class="container">
        <div class="cw-footer-top">
            <div class="cw-footer-brand-inline">
                <img src="<%= fCtx %>/images/logo.svg?v=20261210a" alt="CraveKart" style="width:26px;height:26px;border-radius:7px">
                <span style="font-family:'Outfit',sans-serif;font-weight:800;font-size:1.08rem;color:#FFF">Crave<span style="color:var(--brand)">Kart</span></span>
                <span class="cw-footer-tag">Fresh hyperlocal delivery</span>
            </div>
            <div class="cw-footer-nav">
                <a href="<%= fCtx %>/restaurants">Explore</a>
                <a href="<%= fCtx %>/restaurants?fast=true">Express</a>
                <a href="<%= fCtx %>/restaurants?offers=true">Offers</a>
                <a href="<%= fCtx %>/orders">Orders</a>
                <a href="<%= fCtx %>/partner-with-us">Partner</a>
                <a href="<%= fCtx %>/ride-with-us">Ride</a>
                <a href="<%= fCtx %>/login">Account</a>
            </div>
            <div class="cw-footer-cities">
                <a href="<%= fCtx %>/restaurants?city=Bengaluru">Bengaluru</a> ·
                <a href="<%= fCtx %>/restaurants?city=Mumbai">Mumbai</a> ·
                <a href="<%= fCtx %>/restaurants?city=Hyderabad">Hyderabad</a> ·
                <a href="<%= fCtx %>/restaurants?city=Delhi+NCR">Delhi NCR</a>
            </div>
        </div>
        <div class="cw-footer-bottom">
            <span>© 2026 CraveKart · EN / हिं / ಕನ್</span>
            <span>24/7 Care · Instant Razorpay Refunds</span>
        </div>
    </div>
</footer>
<% } %>

<div id="ckSnackbar" class="ck-snackbar" role="status" aria-live="polite"></div>
<button type="button" id="backToTopBtn" class="ck-back-to-top" aria-label="Back to top" onclick="window.scrollTo({top:0,behavior:'smooth'})">↑</button>

<!-- Floating Help-Chat FAQ Bot -->
<button type="button" id="helpChatFab" class="help-chat-fab" aria-label="CraveKart AI Voice Assistant" title="CraveKart AI Voice Assistant" onclick="toggleHelpChat()"><svg viewBox="0 0 24 24" width="27" height="27" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v3"/><circle cx="12" cy="2" r="1" fill="currentColor"/><rect x="4" y="6" width="16" height="13" rx="5"/><circle cx="9.2" cy="12" r="1.4" fill="currentColor" stroke="none"/><circle cx="14.8" cy="12" r="1.4" fill="currentColor" stroke="none"/><path d="M9.5 15.5c1 .8 4 .8 5 0"/><path d="M2 11.5v2M22 11.5v2"/></svg></button>
<div id="helpChatPanel" class="help-chat-panel" role="dialog" aria-label="CraveKart AI Assistant">
    <div style="padding:12px 16px;background:var(--brand-grad);color:#FFF;display:flex;justify-content:space-between;align-items:center">
        <strong>🤖 CraveKart AI</strong>
        <div style="display:flex;align-items:center;gap:6px">
            <button type="button" id="helpVoiceLangBtn" onclick="window.cycleHelpVoiceLang && window.cycleHelpVoiceLang()" style="background:rgba(255,255,255,0.18);border:1px solid rgba(255,255,255,0.32);color:#FFF;border-radius:999px;padding:3px 8px;font-size:0.68rem;font-weight:700;cursor:pointer" title="Switch speech language (English / Kanglish / Kannada)">IN·EN</button>
            <button type="button" id="helpVoiceAiToggle" onclick="window.toggleJarvisVoiceMode && window.toggleJarvisVoiceMode()" style="background:rgba(255,255,255,0.2);border:1px solid rgba(255,255,255,0.35);color:#FFF;border-radius:999px;padding:3px 9px;font-size:0.72rem;font-weight:700;cursor:pointer" title="Turn on two-way speaking voice assistant">🗣️ Voice AI: OFF</button>
            <button type="button" onclick="toggleHelpChat()" style="background:none;border:none;color:#FFF;font-weight:800;cursor:pointer">✕</button>
        </div>
    </div>
    <div id="helpChatMessages" style="padding:12px;display:flex;flex-direction:column;gap:9px;max-height:310px;overflow-y:auto">
        <div style="background:var(--canvas-soft);color:var(--ink);padding:9px 12px;border-radius:14px 14px 14px 2px;font-size:0.82rem;line-height:1.42">
            Namaskara! Ask me anything — coding, jokes, weather, or speak in English / Kanglish to explore menus &amp; order food!
        </div>
    </div>
    <div style="padding:8px 10px;border-top:1px solid var(--border);display:flex;gap:6px;flex-wrap:wrap">
        <button type="button" class="btn btn-outline btn-sm" style="min-height:30px;padding:3px 9px;font-size:0.72rem" onclick="sendHelpQuery('Coupons?')">Coupons</button>
        <button type="button" class="btn btn-outline btn-sm" style="min-height:30px;padding:3px 9px;font-size:0.72rem" onclick="sendHelpQuery('Delivery OTP?')">OTP</button>
        <button type="button" class="btn btn-outline btn-sm" style="min-height:30px;padding:3px 9px;font-size:0.72rem" onclick="sendHelpQuery('Refunds?')">Refunds</button>
    </div>
    <div id="helpChatVoiceHint" class="help-chat-voice-hint" aria-live="polite"></div>
    <form id="helpChatForm" class="help-chat-form" onsubmit="return window.submitHelpChatForm ? window.submitHelpChatForm(event) : false;">
        <div class="help-chat-input-wrap">
            <input type="text" id="helpChatInput" class="input help-chat-input" placeholder="Ask FAQ or say order (e.g. 2 dosas)..." autocomplete="off" maxlength="180">
            <button type="button" id="helpChatMicBtn" class="help-chat-mic-btn" onclick="window.toggleVoiceChatMic && window.toggleVoiceChatMic()" aria-label="Voice input" title="Speak your order or question">
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <rect x="9" y="2" width="6" height="12" rx="3"/>
                    <path d="M5 10a7 7 0 0 0 14 0"/>
                    <line x1="12" y1="19" x2="12" y2="22"/>
                    <line x1="8" y1="22" x2="16" y2="22"/>
                </svg>
            </button>
        </div>
        <button type="submit" id="helpChatSendBtn" class="btn btn-primary btn-sm help-chat-send-btn">Send</button>
    </form>
</div>

<!-- 5-Tab Mobile Bottom Bar -->
<nav class="mobile-bottom-nav" aria-label="Mobile Navigation">
    <a href="<%= fCtx %>/restaurants" class="mobile-tab-item <%= fUri != null && fUri.contains("home") ? "active" : "" %>">
        <span style="font-size:1.1rem">🏠</span>
        <span data-i18n="mob_explore">Home</span>
    </a>
    <a href="<%= fCtx %>/restaurants#spotlightSearchInput" class="mobile-tab-item" onclick="var el=document.getElementById('spotlightSearchInput');if(el){el.focus();el.scrollIntoView({behavior:'smooth'});return false;}">
        <span style="font-size:1.1rem">🔍</span>
        <span>Search</span>
    </a>
    <a href="<%= fCtx %>/restaurants?offers=true" class="mobile-tab-item">
        <span style="font-size:1.1rem">🏷️</span>
        <span>Offers</span>
    </a>
    <a href="<%= fCtx %>/cart" class="mobile-tab-item <%= fUri != null && fUri.contains("cart") ? "active" : "" %>">
        <span style="font-size:1.1rem">🛒</span>
        <span class="mobile-tab-badge js-cart-count"><%= session.getAttribute("cartCount") != null ? session.getAttribute("cartCount") : 0 %></span>
        <span data-i18n="mob_cart">Cart</span>
    </a>
    <a href="<%= fCtx %>/<%= fUser != null ? "profile" : "login" %>" class="mobile-tab-item <%= fUri != null && fUri.contains("profile") ? "active" : "" %>">
        <span style="font-size:1.1rem">👤</span>
        <span data-i18n="mob_account"><%= fUser != null ? "Account" : "Sign In" %></span>
    </a>
</nav>

<script src="<%= fCtx %>/js/motion.js?v=20261214a"></script>
<script src="<%= fCtx %>/js/ui-kit.js?v=20261215e"></script>
<script src="<%= fCtx %>/js/map-service.js?v=20261214a"></script>
<script src="<%= fCtx %>/js/app.js?v=20261214a"></script>
<script src="<%= fCtx %>/js/i18n.js?v=20261214a"></script>
<script>
if ('serviceWorker' in navigator) {
    navigator.serviceWorker.register('<%= fCtx %>/sw.js').catch(function () {});
}
</script>
</body>
</html>
