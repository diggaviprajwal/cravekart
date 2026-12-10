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
        <div style="background:linear-gradient(135deg,#261812 0%,#14100E 100%);border:1px solid rgba(255,255,255,0.1);border-radius:22px;padding:22px 26px;margin-bottom:32px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:16px">
            <div>
                <div style="font-size:0.74rem;font-weight:800;color:var(--brand-3);text-transform:uppercase;letter-spacing:0.06em">📱 CraveKart App &amp; PWA</div>
                <strong style="font-size:1.25rem;display:block;margin-top:2px">Install CraveKart on your home screen — instant 60fps ordering</strong>
            </div>
            <div style="display:flex;gap:10px;flex-wrap:wrap">
                <a href="<%= fCtx %>/restaurants" class="btn btn-primary btn-sm">Open Web App</a>
                <a href="<%= fCtx %>/styleguide" class="btn btn-outline btn-sm" style="color:#FFF;border-color:rgba(255,255,255,0.25)">Design System</a>
            </div>
        </div>

        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:28px">
            <div>
                <div style="display:flex;align-items:center;gap:10px;font-family:'Outfit',sans-serif;font-weight:800;font-size:1.35rem;color:#FFF;margin-bottom:10px">
                    <img src="<%= fCtx %>/images/logo.svg?v=20261210a" alt="CraveKart" style="width:36px;height:36px;border-radius:10px">
                    <span>Crave<span style="color:var(--brand)">Kart</span></span>
                </div>
                <p style="margin:0;opacity:0.78">Food you can almost taste. Real-time local kitchens delivered with live map telemetry.</p>
            </div>
            <div>
                <strong style="display:block;margin-bottom:10px">Discover</strong>
                <div style="display:flex;flex-direction:column;gap:6px;opacity:0.8">
                    <a href="<%= fCtx %>/restaurants">All Restaurants</a>
                    <a href="<%= fCtx %>/restaurants?fast=true">Express Delivery</a>
                    <a href="<%= fCtx %>/restaurants?topRated=true">Top Rated Kitchens</a>
                    <a href="<%= fCtx %>/restaurants?offers=true">Deals &amp; Offers</a>
                </div>
            </div>
            <div>
                <strong style="display:block;margin-bottom:10px">Cities We Serve</strong>
                <div style="display:flex;flex-direction:column;gap:6px;opacity:0.8">
                    <a href="<%= fCtx %>/restaurants?city=Bengaluru">Bengaluru</a>
                    <a href="<%= fCtx %>/restaurants?city=Mumbai">Mumbai</a>
                    <a href="<%= fCtx %>/restaurants?city=Hyderabad">Hyderabad</a>
                    <a href="<%= fCtx %>/restaurants?city=Delhi+NCR">Delhi NCR</a>
                </div>
            </div>
            <div>
                <strong style="display:block;margin-bottom:10px">Portals &amp; Studio</strong>
                <div style="display:flex;flex-direction:column;gap:6px;opacity:0.8">
                    <a href="<%= fCtx %>/orders">Track Your Order</a>
                    <a href="<%= fCtx %>/partner-with-us">Partner With Us</a>
                    <a href="<%= fCtx %>/ride-with-us">Ride With Us</a>
                    <a href="<%= fCtx %>/login">Sign In &amp; Operations</a>
                    <a href="<%= fCtx %>/styleguide">Styleguide &amp; Motion</a>
                </div>
            </div>
        </div>
        <div style="margin-top:28px;padding-top:18px;border-top:1px solid rgba(255,255,255,0.12);display:flex;justify-content:space-between;flex-wrap:wrap;gap:10px;font-size:0.82rem;opacity:0.74">
            <span>© 2026 CraveKart Technologies Pvt. Ltd. · EN / हिं / ಕನ್</span>
            <span>24/7 Live Support · Instant Razorpay Refunds</span>
        </div>
    </div>
</footer>
<% } %>

<div id="ckSnackbar" class="ck-snackbar" role="status" aria-live="polite"></div>
<button type="button" id="backToTopBtn" class="ck-back-to-top" aria-label="Back to top" onclick="window.scrollTo({top:0,behavior:'smooth'})">↑</button>

<!-- Floating Help-Chat FAQ Bot -->
<button type="button" id="helpChatFab" class="help-chat-fab" aria-label="CraveKart Help Chat" title="Need Help?" onclick="toggleHelpChat()">💬</button>
<div id="helpChatPanel" class="help-chat-panel" role="dialog" aria-label="Help Assistant">
    <div style="padding:12px 16px;background:var(--brand-grad);color:#FFF;display:flex;justify-content:space-between;align-items:center">
        <strong>🍲 CraveKart Care Bot</strong>
        <button type="button" onclick="toggleHelpChat()" style="background:none;border:none;color:#FFF;font-weight:800;cursor:pointer">✕</button>
    </div>
    <div id="helpChatMessages" style="padding:12px;display:flex;flex-direction:column;gap:8px;max-height:230px;overflow-y:auto">
        <div style="background:var(--canvas-soft);color:var(--ink);padding:8px 12px;border-radius:14px 14px 14px 2px;font-size:0.82rem">
            Hi! Ask about coupons, Delivery OTP, CraveOne VIP, or instant refunds.
        </div>
    </div>
    <div style="padding:8px 10px;border-top:1px solid var(--border);display:flex;gap:6px;flex-wrap:wrap">
        <button type="button" class="btn btn-outline btn-sm" style="min-height:30px;padding:3px 9px;font-size:0.72rem" onclick="sendHelpQuery('Coupons?')">Coupons</button>
        <button type="button" class="btn btn-outline btn-sm" style="min-height:30px;padding:3px 9px;font-size:0.72rem" onclick="sendHelpQuery('Delivery OTP?')">OTP</button>
        <button type="button" class="btn btn-outline btn-sm" style="min-height:30px;padding:3px 9px;font-size:0.72rem" onclick="sendHelpQuery('Refunds?')">Refunds</button>
    </div>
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

<script src="<%= fCtx %>/js/motion.js?v=20261209d"></script>
<script src="<%= fCtx %>/js/ui-kit.js?v=20261209d"></script>
<script src="<%= fCtx %>/js/map-service.js?v=20261209d"></script>
<script src="<%= fCtx %>/js/app.js?v=20261209d"></script>
<script src="<%= fCtx %>/js/i18n.js?v=20261209d"></script>
<script>
if ('serviceWorker' in navigator) {
    navigator.serviceWorker.register('<%= fCtx %>/sw.js').catch(function () {});
}
</script>
</body>
</html>
