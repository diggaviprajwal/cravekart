<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, java.math.BigDecimal, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Kitchen Command Dashboard — CraveKart");
    List<Restaurant> ownedRestaurants = (List<Restaurant>) request.getAttribute("ownedRestaurants");
    Restaurant activeRest = (Restaurant) request.getAttribute("activeRestaurant");
    List<Order> newOrders = (List<Order>) request.getAttribute("newOrders");
    List<Order> preparingOrders = (List<Order>) request.getAttribute("preparingOrders");
    List<Order> readyOrders = (List<Order>) request.getAttribute("readyOrders");
    List<MenuItem> menuItems = (List<MenuItem>) request.getAttribute("menuItems");
    Map<String, BigDecimal> salesByDay = (Map<String, BigDecimal>) request.getAttribute("salesByDay");
    BigDecimal todayRevenue = (BigDecimal) request.getAttribute("todayRevenue");
    Integer totalRestOrders = (Integer) request.getAttribute("totalRestOrders");
    String ctx = request.getContextPath();
    int rid = activeRest != null ? activeRest.getRestaurantId() : 0;
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin:14px 0 20px">
    <div>
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
            <h1 style="font-size:1.8rem">🍳 <%= activeRest != null ? ValidationUtil.escapeHtml(activeRest.getName()) : "Kitchen Live Kanban" %></h1>
            <% if (activeRest != null) { %>
                <% if (!activeRest.isApproved()) { %>
                    <span class="status-chip status-PLACED">⏳ <%= ValidationUtil.escapeHtml(activeRest.getStatus() != null ? activeRest.getStatus() : "PENDING") %> ADMIN APPROVAL</span>
                <% } else { %>
                    <span class="status-chip <%= activeRest.isOpen() ? "status-DELIVERED" : "status-CANCELLED" %>">
                        ✅ APPROVED · <%= activeRest.isOpen() ? "ACCEPTING ORDERS" : "PAUSED / CLOSED" %>
                    </span>
                <% } %>
            <% } %>
        </div>
        <div class="muted">Real-time ticket board with live WebSocket chime alerts, prep timer &amp; menu management</div>
    </div>

    <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
        <span class="live-badge"><span class="live-dot"></span><span id="dispatch-ws-label">Connecting Live Kitchen...</span></span>
        <button type="button" class="btn btn-outline btn-sm" onclick="testKitchenChime()">🔔 Test Sound</button>
        <% if (activeRest != null && activeRest.isApproved()) { %>
            <a href="<%= ctx %>/restaurant?id=<%= rid %>" class="btn btn-outline btn-sm">🏪 View in All Restaurants</a>
        <% } %>
        <% if (ownedRestaurants != null && ownedRestaurants.size() > 1) { %>
        <form action="<%= ctx %>/restaurant-dashboard" method="get" style="margin:0">
            <select name="restaurantId" class="select" onchange="this.form.submit()" style="padding:7px 12px">
                <% for (Restaurant r : ownedRestaurants) { %>
                    <option value="<%= r.getRestaurantId() %>" <%= r.getRestaurantId() == rid ? "selected" : "" %>><%= ValidationUtil.escapeHtml(r.getName()) %></option>
                <% } %>
            </select>
        </form>
        <% } %>
        <% if (activeRest != null && activeRest.isApproved()) { %>
        <form action="<%= ctx %>/restaurant-dashboard" method="post" style="margin:0">
            <input type="hidden" name="action" value="toggleKitchenOpen">
            <input type="hidden" name="restaurantId" value="<%= rid %>">
            <input type="hidden" name="open" value="<%= !activeRest.isOpen() %>">
            <button type="submit" class="btn btn-dark btn-sm"><%= activeRest.isOpen() ? "Pause Orders" : "Resume Orders" %></button>
        </form>
        <% } %>
    </div>
</div>

<% if (activeRest != null && !activeRest.isApproved()) { %>
<div class="card card-pad" style="background:#FFF7ED;border:1px solid #FDBA74;margin-bottom:18px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px">
    <div>
        <strong style="color:#9A3412">⏳ Waiting for Admin Approval</strong>
        <div class="muted" style="font-size:0.86rem;margin-top:2px">
            Your restaurant <strong><%= ValidationUtil.escapeHtml(activeRest.getName()) %></strong> is in Admin's <em>Manage Kitchens</em> queue. Once Admin clicks <strong>Approve &amp; Go Live</strong>, it appears automatically in <strong>All Restaurants</strong>!
        </div>
    </div>
    <a href="<%= ctx %>/approval-status" class="btn btn-primary btn-sm">🔄 Check Approval Status</a>
</div>
<% } %>

<div class="saas-shell">
<aside class="saas-sidebar" aria-label="Kitchen Portal Navigation">
    <strong style="font-size:0.78rem;text-transform:uppercase;color:var(--ink-muted);padding:6px 10px">Kitchen SaaS</strong>
    <a href="#kanbanSection" class="saas-nav-item active">📋 Live Kanban</a>
    <a href="#stockSection" class="saas-nav-item">🍽 Menu Stock</a>
    <a href="#revenueSection" class="saas-nav-item">📈 Revenue Chart</a>
    <a href="<%= ctx %>/restaurants" class="saas-nav-item">🏪 Storefront</a>
</aside>
<div>
<!-- Top KPI Strip -->
<div id="kanbanSection" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(175px,1fr));gap:14px;margin-bottom:22px">
    <div class="card card-pad ck-kpi-card"><div class="muted">Incoming Queue</div><strong style="font-size:1.55rem;color:var(--brand)"><%= newOrders != null ? newOrders.size() : 0 %> New</strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">In Kitchen (Cooking)</div><strong style="font-size:1.55rem;color:#D97706"><%= preparingOrders != null ? preparingOrders.size() : 0 %> Active</strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Ready for Pickup</div><strong style="font-size:1.55rem;color:var(--green-dark)"><%= readyOrders != null ? readyOrders.size() : 0 %> Ready</strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Gross Kitchen Sales</div><strong style="font-size:1.55rem">₹<%= todayRevenue != null ? todayRevenue : "0.00" %></strong><svg width="86" height="22" viewBox="0 0 86 22" style="margin-top:6px"><polyline fill="none" stroke="var(--brand)" stroke-width="2" points="2,18 18,14 34,15 52,8 70,10 84,3"/></svg></div>
</div>

<!-- Live 3-Column Kanban Board -->
<div class="grid-3" style="align-items:start;margin-bottom:28px">
    <!-- Column 1: NEW -->
    <div class="card card-pad" style="background:var(--canvas);border-top:4px solid var(--brand)">
        <h3 style="margin-bottom:14px">🆕 New Orders (<%= newOrders != null ? newOrders.size() : 0 %>)</h3>
        <% if (newOrders == null || newOrders.isEmpty()) { %>
            <div class="muted" style="font-size:0.86rem">No waiting orders right now.</div>
        <% } else {
            for (Order o : newOrders) { %>
            <div class="card card-pad" style="margin-bottom:12px;padding:14px">
                <div style="display:flex;justify-content:space-between;margin-bottom:6px">
                    <strong>#<%= o.getOrderId() %> · ₹<%= o.getGrandTotal() %></strong>
                    <span class="status-chip status-<%= ValidationUtil.escapeHtml(o.getOrderStatus()) %>"><%= ValidationUtil.escapeHtml(o.getOrderStatus()) %></span>
                </div>
                <div class="muted" style="font-size:0.8rem;margin-bottom:8px"><%= ValidationUtil.escapeHtml(o.getCustomerName()) %></div>
                <div style="font-size:0.82rem;margin-bottom:10px">
                    <% for (OrderItem oi : o.getItems()) { %>
                        <div><strong><%= oi.getQuantity() %>x</strong> <%= ValidationUtil.escapeHtml(oi.getItemName()) %></div>
                    <% } %>
                </div>
                <form action="<%= ctx %>/restaurant-dashboard" method="post" style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:6px">
                    <input type="hidden" name="action" value="acceptOrder">
                    <input type="hidden" name="restaurantId" value="<%= rid %>">
                    <input type="hidden" name="orderId" value="<%= o.getOrderId() %>">
                    <select name="prepMins" class="select" style="width:auto;padding:5px 8px;font-size:0.78rem">
                        <option value="15">15m prep</option>
                        <option value="20" selected>20m prep</option>
                        <option value="30">30m prep</option>
                    </select>
                    <button type="submit" class="btn btn-primary btn-sm">Accept ✓</button>
                </form>
                <form action="<%= ctx %>/restaurant-dashboard" method="post" style="margin:0" onsubmit="return confirm('Decline and refund Order #<%= o.getOrderId() %>?');">
                    <input type="hidden" name="action" value="rejectOrder">
                    <input type="hidden" name="restaurantId" value="<%= rid %>">
                    <input type="hidden" name="orderId" value="<%= o.getOrderId() %>">
                    <button type="submit" class="btn btn-danger btn-sm">Reject</button>
                </form>
            </div>
        <%  }
        } %>
    </div>

    <!-- Column 2: PREPARING -->
    <div class="card card-pad" style="background:var(--canvas);border-top:4px solid #F59E0B">
        <h3 style="margin-bottom:14px">🔥 Preparing (<%= preparingOrders != null ? preparingOrders.size() : 0 %>)</h3>
        <% if (preparingOrders == null || preparingOrders.isEmpty()) { %>
            <div class="muted" style="font-size:0.86rem">Kitchen line is clear.</div>
        <% } else {
            for (Order o : preparingOrders) { %>
            <div class="card card-pad" style="margin-bottom:12px;padding:14px">
                <div style="display:flex;justify-content:space-between;margin-bottom:6px">
                    <strong>#<%= o.getOrderId() %> · ₹<%= o.getGrandTotal() %></strong>
                    <span class="status-chip status-PREPARING">COOKING</span>
                </div>
                <div style="font-size:0.82rem;margin-bottom:10px">
                    <% for (OrderItem oi : o.getItems()) { %>
                        <div><strong><%= oi.getQuantity() %>x</strong> <%= ValidationUtil.escapeHtml(oi.getItemName()) %></div>
                    <% } %>
                </div>
                <form action="<%= ctx %>/restaurant-dashboard" method="post" style="margin:0">
                    <input type="hidden" name="action" value="markReady">
                    <input type="hidden" name="restaurantId" value="<%= rid %>">
                    <input type="hidden" name="orderId" value="<%= o.getOrderId() %>">
                    <button type="submit" class="btn btn-success btn-sm" style="width:100%">Mark Packed &amp; Ready ✓</button>
                </form>
            </div>
        <%  }
        } %>
    </div>

    <!-- Column 3: READY -->
    <div class="card card-pad" style="background:var(--canvas);border-top:4px solid var(--green)">
        <h3 style="margin-bottom:14px">📦 Ready for Pickup (<%= readyOrders != null ? readyOrders.size() : 0 %>)</h3>
        <% if (readyOrders == null || readyOrders.isEmpty()) { %>
            <div class="muted" style="font-size:0.86rem">No parcels awaiting pickup.</div>
        <% } else {
            for (Order o : readyOrders) { %>
            <div class="card card-pad" style="margin-bottom:12px;padding:14px">
                <div style="display:flex;justify-content:space-between;margin-bottom:6px">
                    <strong>#<%= o.getOrderId() %> · ₹<%= o.getGrandTotal() %></strong>
                    <span class="status-chip status-DELIVERED"><%= ValidationUtil.escapeHtml(o.getOrderStatus().replace('_',' ')) %></span>
                </div>
                <div class="muted" style="font-size:0.8rem">OTP: <strong><%= o.getDeliveryOtp() != null ? ValidationUtil.escapeHtml(o.getDeliveryOtp()) : "--" %></strong></div>
                <a href="<%= ctx %>/track?orderId=<%= o.getOrderId() %>" class="btn btn-outline btn-sm" style="margin-top:8px">Track Rider →</a>
            </div>
        <%  }
        } %>
    </div>
</div>

<div class="grid-2" style="align-items:start;margin-bottom:28px">
    <!-- Menu Item Stock Toggles & Add Dish -->
    <div class="card card-pad" id="stockSection">
        <h3 style="margin-bottom:12px">Menu &amp; Stock Control (<%= menuItems != null ? menuItems.size() : 0 %> items)</h3>
        <% if (activeRest != null) { %>
        <details <%= (menuItems == null || menuItems.isEmpty()) ? "open" : "" %> style="margin-bottom:14px;padding:10px 12px;border-radius:12px;background:var(--canvas);border:1px solid var(--border)">
            <summary style="font-weight:700;font-size:0.86rem;cursor:pointer;color:var(--brand)">+ Add New Dish to Menu</summary>
            <form action="<%= ctx %>/menu" method="post" style="margin-top:10px">
                <input type="hidden" name="action" value="addItem">
                <input type="hidden" name="restaurantId" value="<%= rid %>">
                <input type="hidden" name="redirectTo" value="kitchen">
                <div class="grid-2" style="gap:8px;margin-bottom:8px">
                    <input type="text" name="name" class="input" placeholder="Dish Name (e.g. Paneer Tikka)" required>
                    <input type="number" step="0.01" name="price" class="input" value="199.00" placeholder="Price (₹)" required>
                </div>
                <input type="text" name="description" class="input" placeholder="Short dish description" style="margin-bottom:8px" required>
                <div class="grid-2" style="gap:8px;align-items:center">
                    <input type="text" name="imageUrl" class="input" value="https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80" placeholder="Photo URL">
                    <label style="display:flex;align-items:center;gap:6px;font-size:0.84rem;font-weight:700"><input type="checkbox" name="isVeg" checked> Vegetarian</label>
                </div>
                <button type="submit" class="btn btn-primary btn-sm" style="margin-top:10px">Add Dish →</button>
            </form>
        </details>
        <% } %>
        <div style="display:flex;flex-direction:column;gap:8px;max-height:380px;overflow-y:auto">
            <% if (menuItems != null) {
                for (MenuItem mi : menuItems) { %>
                <div style="display:flex;justify-content:space-between;align-items:center;padding:10px;border:1px solid var(--border);border-radius:12px">
                    <div>
                        <strong><%= ValidationUtil.escapeHtml(mi.getName()) %></strong>
                        <div class="muted" style="font-size:0.78rem">₹<%= mi.getPrice() %> · <%= mi.isVeg() ? "Veg" : "Non-Veg" %></div>
                    </div>
                    <form action="<%= ctx %>/restaurant-dashboard" method="post" style="margin:0">
                        <input type="hidden" name="action" value="toggleItem">
                        <input type="hidden" name="restaurantId" value="<%= rid %>">
                        <input type="hidden" name="itemId" value="<%= mi.getItemId() %>">
                        <input type="hidden" name="available" value="<%= !mi.isAvailable() %>">
                        <button type="submit" class="btn btn-sm <%= mi.isAvailable() ? "btn-success" : "btn-danger" %>">
                            <%= mi.isAvailable() ? "In Stock ✓" : "Sold Out ✕" %>
                        </button>
                    </form>
                </div>
            <%  }
            } %>
        </div>
    </div>

    <!-- Sales Revenue Chart (Chart.js + Fallback) -->
    <div class="card card-pad" id="revenueSection">
        <h3 style="margin-bottom:14px">Daily Revenue Overview</h3>
        <% if (salesByDay == null || salesByDay.isEmpty()) { %>
            <div class="muted" style="padding:28px;text-align:center">Place orders for this kitchen to populate live revenue charts.</div>
        <% } else {
            BigDecimal maxRev = BigDecimal.ONE;
            for (BigDecimal v : salesByDay.values()) if (v.compareTo(maxRev) > 0) maxRev = v;
        %>
            <canvas id="kitchenRevenueChart" height="190" style="display:none;max-height:220px"></canvas>
            <div id="kitchenRevFallback" style="display:flex;align-items:flex-end;gap:14px;height:210px;padding:16px 8px 0;border-bottom:2px solid var(--border)">
                <% for (Map.Entry<String, BigDecimal> entry : salesByDay.entrySet()) {
                    int hPct = Math.max(12, entry.getValue().multiply(new BigDecimal("100")).divide(maxRev, 0, java.math.RoundingMode.HALF_UP).intValue());
                %>
                <div style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:flex-end;height:100%">
                    <span style="font-size:0.72rem;font-weight:800;margin-bottom:4px">₹<%= entry.getValue().intValue() %></span>
                    <div style="width:100%;max-width:46px;height:<%= hPct %>%;background:linear-gradient(180deg,var(--brand),#FB923C);border-radius:8px 8px 0 0" title="₹<%= entry.getValue() %>"></div>
                    <span class="muted" style="font-size:0.72rem;margin-top:6px"><%= ValidationUtil.escapeHtml(entry.getKey()) %></span>
                </div>
                <% } %>
            </div>
        <% } %>
    </div>
</div>
</div>
</div>

<script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.4/dist/chart.umd.min.js" defer></script>
<script>
function testKitchenChime() {
    try {
        var ctxAudio = new (window.AudioContext || window.webkitAudioContext)();
        [587.33, 880].forEach(function (freq, i) {
            var osc = ctxAudio.createOscillator();
            var gain = ctxAudio.createGain();
            osc.type = 'sine';
            osc.frequency.setValueAtTime(freq, ctxAudio.currentTime + i * 0.14);
            gain.gain.setValueAtTime(0.18, ctxAudio.currentTime + i * 0.14);
            gain.gain.exponentialRampToValueAtTime(0.001, ctxAudio.currentTime + i * 0.14 + 0.3);
            osc.connect(gain);
            gain.connect(ctxAudio.destination);
            osc.start(ctxAudio.currentTime + i * 0.14);
            osc.stop(ctxAudio.currentTime + i * 0.14 + 0.32);
        });
        showToast('🔔 New order kitchen bell alert active!', 'success');
    } catch (e) {}
}
document.addEventListener('DOMContentLoaded', function () {
    <% if (salesByDay != null && !salesByDay.isEmpty()) { %>
    if (window.Chart && document.getElementById('kitchenRevenueChart')) {
        var cv = document.getElementById('kitchenRevenueChart');
        var fb = document.getElementById('kitchenRevFallback');
        cv.style.display = 'block';
        if (fb) fb.style.display = 'none';
        new Chart(cv, {
            type: 'bar',
            data: {
                labels: [<% int li = 0; for (String k : salesByDay.keySet()) { %><%= li++ > 0 ? "," : "" %>'<%= k.replace("'", "\\'") %>'<% } %>],
                datasets: [{ label: 'Revenue (₹)', data: [<% int vi = 0; for (BigDecimal v : salesByDay.values()) { %><%= vi++ > 0 ? "," : "" %><%= v %><% } %>], backgroundColor: '#FF5200', borderRadius: 8 }]
            },
            options: { responsive: true, plugins: { legend: { display: false } } }
        });
    }
    <% } %>
    var proto = window.location.protocol === 'https:' ? 'wss://' : 'ws://';
    var lbl = document.getElementById('dispatch-ws-label');
    try {
        var ws = new WebSocket(proto + window.location.host + '<%= ctx %>/ws/dispatch');
        ws.onopen = function () { if (lbl) lbl.textContent = 'Live Kitchen WS Connected'; };
        ws.onmessage = function (evt) {
            var msg = JSON.parse(evt.data);
            if (msg.event === 'NEW_ORDER' || msg.event === 'ORDER_PAID') {
                testKitchenChime();
            }
            showToast('🍳 ' + (msg.message || 'Kitchen update'), 'success');
            setTimeout(function () { window.location.reload(); }, 1300);
        };
    } catch (e) {}
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
