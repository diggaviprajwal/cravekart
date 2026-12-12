<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, java.math.BigDecimal, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Operations Console — CraveKart");
    List<Order> orders = (List<Order>) request.getAttribute("orders");
    List<Restaurant> restaurants = (List<Restaurant>) request.getAttribute("restaurants");
    List<DeliveryPartner> partners = (List<DeliveryPartner>) request.getAttribute("partners");
    List<User> users = (List<User>) request.getAttribute("users");
    List<Coupon> coupons = (List<Coupon>) request.getAttribute("coupons");
    BigDecimal totalRevenue = (BigDecimal) request.getAttribute("totalRevenue");
    Integer activeOrders = (Integer) request.getAttribute("activeOrders");
    Double cancelRate = (Double) request.getAttribute("cancelRate");
    Integer avgDeliveryMins = (Integer) request.getAttribute("avgDeliveryMins");
    Integer ordersLastHour = (Integer) request.getAttribute("ordersLastHour");
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin:14px 0 20px">
    <div>
        <h1 style="font-size:1.85rem">Operations Command Center</h1>
        <div class="muted">Real-time heatmap, KPIs, order dispatch, partner assignment, kitchen &amp; promo management</div>
    </div>
    <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
        <a href="<%= ctx %>/admin?export=csv" class="btn btn-outline btn-sm">⬇ Export Orders CSV</a>
        <a href="<%= ctx %>/restaurant-dashboard" class="btn btn-outline btn-sm">🍳 Kitchen Kanban</a>
        <span class="live-badge"><span class="live-dot"></span><span id="dispatch-ws-label">Connecting Live Dispatch...</span></span>
    </div>
</div>

<div class="saas-shell">
<aside class="saas-sidebar" aria-label="Operations Sidebar">
    <strong style="font-size:0.78rem;text-transform:uppercase;color:var(--ink-muted);padding:6px 10px">Operations HQ</strong>
    <a href="#adminOpsMap" class="saas-nav-item active">🔥 Live Heat Map</a>
    <a href="#tab-orders" class="saas-nav-item" onclick="switchAdminTab('orders', document.querySelector('.admin-tab-btn'))">📦 Live Queue</a>
    <a href="#tab-kitchens" class="saas-nav-item" onclick="switchAdminTab('kitchens', document.querySelectorAll('.admin-tab-btn')[2])">🍽 Kitchens</a>
    <a href="#tab-coupons" class="saas-nav-item" onclick="switchAdminTab('coupons', document.querySelectorAll('.admin-tab-btn')[3])">🏷 Coupons</a>
    <a href="<%= ctx %>/styleguide" class="saas-nav-item">🎨 Styleguide</a>
</aside>
<div>
<!-- Live Operations KPIs -->
<div class="admin-kpi-grid" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,165px),1fr));gap:14px;margin-bottom:18px">
    <div class="card card-pad ck-kpi-card"><div class="muted">Gross Revenue</div><strong style="font-size:1.45rem">₹<%= totalRevenue != null ? totalRevenue : "0.00" %></strong><svg width="86" height="22" viewBox="0 0 86 22" style="margin-top:6px"><polyline fill="none" stroke="var(--brand)" stroke-width="2" points="2,18 20,12 40,14 60,7 84,3"/></svg></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Active Orders</div><strong style="font-size:1.45rem;color:var(--brand)"><%= activeOrders != null ? activeOrders : 0 %> Live</strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Orders / Hour</div><strong style="font-size:1.45rem"><%= ordersLastHour != null ? ordersLastHour : 0 %> / hr</strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Avg Delivery Time</div><strong style="font-size:1.45rem;color:var(--green-dark)"><%= avgDeliveryMins != null ? avgDeliveryMins : 22 %> mins</strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Cancellation Rate</div><strong style="font-size:1.45rem"><%= cancelRate != null ? cancelRate : 0.0 %>%</strong></div>
</div>

<!-- Live Heat Map of Orders & Online Partners -->
<div class="card" style="margin-bottom:20px;overflow:hidden">
    <div style="padding:10px 16px;background:#0F172A;color:#FFF;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
        <strong style="font-size:0.95rem">🔥 Live Demand Heat Map &amp; Fleet Tracker</strong>
        <span class="muted" style="color:rgba(255,255,255,0.75);font-size:0.76rem">Hotspots · 🛵 Partners</span>
    </div>
    <div id="adminOpsMap" class="admin-ops-map"></div>
</div>

<%
    int pendingKitchenCnt = 0;
    if (restaurants != null) {
        for (Restaurant rCnt : restaurants) {
            if (!rCnt.isApproved()) pendingKitchenCnt++;
        }
    }
    int pendingPartnerCnt = 0;
    if (partners != null) {
        for (DeliveryPartner dpCnt : partners) {
            if (!"APPROVED".equalsIgnoreCase(dpCnt.getApprovalStatus())) pendingPartnerCnt++;
        }
    }
%>
<% if (pendingKitchenCnt > 0 || pendingPartnerCnt > 0) { %>
<div class="card card-pad" style="background:#FFF7ED;border:1px solid #FDBA74;margin-bottom:20px">
    <strong style="display:block;margin-bottom:10px;color:#9A3412">
        ⏳ Pending Approvals Waiting Your Action (<%= pendingKitchenCnt %> Kitchens · <%= pendingPartnerCnt %> Riders)
    </strong>
    <div style="display:flex;flex-direction:column;gap:8px">
        <% if (restaurants != null) {
            for (Restaurant pr : restaurants) {
                if (pr.isApproved()) continue; %>
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;padding:10px 12px;background:#FFF;border-radius:10px;border:1px solid #FED7AA">
            <div>
                <span class="status-chip status-PLACED">KITCHEN</span>
                <strong style="margin-left:6px"><%= ValidationUtil.escapeHtml(pr.getName()) %></strong>
                <span class="muted" style="font-size:0.82rem"> · <%= ValidationUtil.escapeHtml(pr.getCuisineType()) %> · <%= ValidationUtil.escapeHtml(pr.getCity()) %></span>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap">
                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                    <input type="hidden" name="action" value="toggleRestaurant">
                    <input type="hidden" name="restaurantId" value="<%= pr.getRestaurantId() %>">
                    <input type="hidden" name="open" value="true">
                    <input type="hidden" name="approved" value="true">
                    <button type="submit" class="btn btn-success btn-sm">✓ Approve Kitchen</button>
                </form>
                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                    <input type="hidden" name="action" value="toggleRestaurant">
                    <input type="hidden" name="restaurantId" value="<%= pr.getRestaurantId() %>">
                    <input type="hidden" name="open" value="false">
                    <input type="hidden" name="approved" value="false">
                    <button type="submit" class="btn btn-danger btn-sm">✕ Reject</button>
                </form>
            </div>
        </div>
        <%  }
        } %>
        <% if (partners != null) {
            for (DeliveryPartner pp : partners) {
                if ("APPROVED".equalsIgnoreCase(pp.getApprovalStatus())) continue; %>
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;padding:10px 12px;background:#FFF;border-radius:10px;border:1px solid #FED7AA">
            <div>
                <span class="status-chip status-CONFIRMED">RIDER</span>
                <strong style="margin-left:6px"><%= ValidationUtil.escapeHtml(pp.getFullName() != null ? pp.getFullName() : ("Partner #" + pp.getPartnerId())) %></strong>
                <span class="muted" style="font-size:0.82rem"> · <%= ValidationUtil.escapeHtml(pp.getVehicleType()) %> (<%= ValidationUtil.escapeHtml(pp.getVehicleNumber()) %>) · <%= ValidationUtil.escapeHtml(pp.getCurrentCity()) %></span>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap">
                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                    <input type="hidden" name="action" value="approvePartner">
                    <input type="hidden" name="partnerId" value="<%= pp.getPartnerId() %>">
                    <input type="hidden" name="decision" value="APPROVED">
                    <button type="submit" class="btn btn-success btn-sm">✓ Approve Rider</button>
                </form>
                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                    <input type="hidden" name="action" value="approvePartner">
                    <input type="hidden" name="partnerId" value="<%= pp.getPartnerId() %>">
                    <input type="hidden" name="decision" value="REJECTED">
                    <button type="submit" class="btn btn-danger btn-sm">✕ Reject</button>
                </form>
            </div>
        </div>
        <%  }
        } %>
    </div>
</div>
<% } %>

<div class="admin-tabs">
    <button type="button" class="admin-tab-btn active" onclick="switchAdminTab('orders', this)">Live Orders &amp; Dispatch</button>
    <button type="button" class="admin-tab-btn" onclick="switchAdminTab('catalog', this)">Add Kitchen &amp; Menu</button>
    <button type="button" class="admin-tab-btn" onclick="switchAdminTab('kitchens', this)">Manage Kitchens (<%= restaurants != null ? restaurants.size() : 0 %>)<%= pendingKitchenCnt > 0 ? (" · ⏳ " + pendingKitchenCnt + " Pending") : "" %></button>
    <button type="button" class="admin-tab-btn" onclick="switchAdminTab('coupons', this)">Coupons (<%= coupons != null ? coupons.size() : 0 %>)</button>
    <button type="button" class="admin-tab-btn" onclick="switchAdminTab('users', this)">Users &amp; Riders (<%= users != null ? users.size() : 0 %>)<%= pendingPartnerCnt > 0 ? (" · ⏳ " + pendingPartnerCnt) : "" %></button>
</div>

<!-- Tab 1: Live Orders -->
<div id="tab-orders" class="card card-pad" style="margin-bottom:28px">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px">
        <h2 style="font-size:1.25rem">Live Orders Queue</h2>
        <input type="text" id="adminOrderFilter" class="input" style="max-width:280px;padding:8px 14px;border-radius:999px" placeholder="Filter by order #, customer, kitchen..." oninput="filterAdminOrders()">
    </div>
    <div class="ck-swipe-hint">← Swipe table horizontally for Amount, Status &amp; Rider Assignment →</div>
    <div class="table-wrap">
        <table class="cw-table">
            <thead>
                <tr>
                    <th>Order</th>
                    <th>Customer &amp; Kitchen</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Update Status</th>
                    <th>Assign Rider</th>
                </tr>
            </thead>
            <tbody>
                <% if (orders != null) {
                    for (Order o : orders) { %>
                <tr class="js-admin-order-row" data-search="<%= ValidationUtil.escapeHtml(("#" + o.getOrderId() + " " + o.getCustomerName() + " " + o.getRestaurantName() + " " + o.getOrderStatus()).toLowerCase()) %>">
                    <td>
                        <strong>#<%= o.getOrderId() %></strong><% if (o.isSosTriggered()) { %> <span class="status-chip status-CANCELLED">🚨 SOS</span><% } %><br>
                        <a href="<%= ctx %>/track?orderId=<%= o.getOrderId() %>" style="color:var(--brand);font-size:0.8rem;font-weight:700">Live Map</a>
                    </td>
                    <td>
                        <strong><%= ValidationUtil.escapeHtml(o.getCustomerName()) %></strong><br>
                        <span class="muted"><%= ValidationUtil.escapeHtml(o.getRestaurantName()) %></span>
                    </td>
                    <td>
                        <strong>₹<%= o.getGrandTotal() %></strong><br>
                        <span class="status-chip status-<%= ValidationUtil.escapeHtml(o.getPaymentStatus()) %>"><%= ValidationUtil.escapeHtml(o.getPaymentStatus()) %></span>
                    </td>
                    <td><span class="status-chip status-<%= ValidationUtil.escapeHtml(o.getOrderStatus()) %>"><%= ValidationUtil.escapeHtml(o.getOrderStatus().replace('_', ' ')) %></span></td>
                    <td>
                        <form action="<%= ctx %>/admin" method="post" style="display:flex;gap:6px;align-items:center">
                            <input type="hidden" name="action" value="updateOrderStatus">
                            <input type="hidden" name="orderId" value="<%= o.getOrderId() %>">
                            <select name="orderStatus" class="select" style="padding:6px 8px;width:auto">
                                <option value="CONFIRMED" <%= "CONFIRMED".equals(o.getOrderStatus()) ? "selected" : "" %>>CONFIRMED</option>
                                <option value="PREPARING" <%= "PREPARING".equals(o.getOrderStatus()) ? "selected" : "" %>>PREPARING</option>
                                <option value="READY" <%= "READY".equals(o.getOrderStatus()) ? "selected" : "" %>>READY</option>
                                <option value="PICKED_UP" <%= "PICKED_UP".equals(o.getOrderStatus()) ? "selected" : "" %>>PICKED_UP</option>
                                <option value="OUT_FOR_DELIVERY" <%= "OUT_FOR_DELIVERY".equals(o.getOrderStatus()) ? "selected" : "" %>>OUT_FOR_DELIVERY</option>
                                <option value="NEARBY" <%= "NEARBY".equals(o.getOrderStatus()) ? "selected" : "" %>>NEARBY</option>
                                <option value="DELIVERED" <%= "DELIVERED".equals(o.getOrderStatus()) ? "selected" : "" %>>DELIVERED</option>
                                <option value="CANCELLED" <%= "CANCELLED".equals(o.getOrderStatus()) ? "selected" : "" %>>CANCELLED</option>
                            </select>
                            <button type="submit" class="btn btn-dark btn-sm">Save</button>
                        </form>
                    </td>
                    <td>
                        <form action="<%= ctx %>/admin" method="post" style="display:flex;gap:6px;align-items:center">
                            <input type="hidden" name="action" value="assignPartner">
                            <input type="hidden" name="orderId" value="<%= o.getOrderId() %>">
                            <select name="partnerId" class="select" style="padding:6px 8px;width:auto">
                                <% if (partners != null) {
                                    for (DeliveryPartner dp : partners) { %>
                                    <option value="<%= dp.getPartnerId() %>" <%= (o.getAssignment() != null && o.getAssignment().getPartnerId() == dp.getPartnerId()) ? "selected" : "" %>>
                                        <%= ValidationUtil.escapeHtml(dp.getFullName()) %> (<%= ValidationUtil.escapeHtml(dp.getAvailabilityStatus()) %>)
                                    </option>
                                <%  }
                                } %>
                            </select>
                            <button type="submit" class="btn btn-primary btn-sm">Assign</button>
                        </form>
                    </td>
                </tr>
                <%  }
                } %>
            </tbody>
        </table>
    </div>
</div>

<!-- Tab 2: Add Kitchen & Dish -->
<div id="tab-catalog" style="display:none;margin-bottom:28px">
    <div class="grid-2" style="align-items:start">
        <div class="card card-pad">
            <h3 style="margin-bottom:14px">Onboard New Restaurant</h3>
            <form action="<%= ctx %>/admin" method="post">
                <input type="hidden" name="action" value="addRestaurant">
                <div class="grid-2" style="gap:10px">
                    <div class="form-group"><label class="form-label">Name</label><input type="text" name="name" class="input" required></div>
                    <div class="form-group"><label class="form-label">Cuisine Type</label><input type="text" name="cuisineType" class="input" placeholder="Italian, Pizza" required></div>
                </div>
                <div class="form-group"><label class="form-label">Description</label><input type="text" name="description" class="input" required></div>
                <div class="grid-2" style="gap:10px">
                    <div class="form-group"><label class="form-label">Phone</label><input type="text" name="phone" class="input" value="+91 8041234999" required></div>
                    <div class="form-group"><label class="form-label">City</label><input type="text" name="city" id="adminRestCity" class="input" value="Bengaluru" required></div>
                </div>
                <div class="form-group"><label class="form-label">Street Address</label><input type="text" name="address" id="adminRestAddr" class="input" placeholder="100 Feet Road, Indiranagar" required></div>
                <div style="border:1px solid var(--border);border-radius:12px;overflow:hidden;margin-bottom:12px">
                    <div id="adminRestPinMap" style="height:185px;width:100%"></div>
                    <div style="padding:6px 10px;background:var(--canvas);font-size:0.76rem;color:var(--ink-muted)">
                        🍳 Click map or drag pin to set kitchen location &amp; preview delivery radius
                    </div>
                </div>
                <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px">
                    <div class="form-group"><label class="form-label">Latitude</label><input type="number" step="0.000001" name="latitude" id="adminRestLat" class="input" value="12.9784" required></div>
                    <div class="form-group"><label class="form-label">Longitude</label><input type="number" step="0.000001" name="longitude" id="adminRestLng" class="input" value="77.6408" required></div>
                    <div class="form-group"><label class="form-label">Radius (km)</label><input type="number" step="0.5" name="deliveryRadiusKm" id="adminRestRadius" class="input" value="8.5" oninput="updateAdminRadiusPreview()"></div>
                </div>
                <div class="grid-2" style="gap:10px">
                    <div class="form-group"><label class="form-label">Delivery ETA (mins)</label><input type="number" name="deliveryTimeMins" class="input" value="25"></div>
                    <div class="form-group"><label class="form-label">Photo URL</label><input type="text" name="imageUrl" class="input" value="https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80"></div>
                </div>
                <button type="submit" class="btn btn-primary">Add Restaurant</button>
            </form>
        </div>

        <div class="card card-pad">
            <h3 style="margin-bottom:14px">Add Dish to Menu</h3>
            <form action="<%= ctx %>/menu" method="post">
                <input type="hidden" name="action" value="addItem">
                <div class="form-group">
                    <label class="form-label">Restaurant</label>
                    <select name="restaurantId" class="select">
                        <% if (restaurants != null) {
                            for (Restaurant r : restaurants) { %>
                            <option value="<%= r.getRestaurantId() %>"><%= ValidationUtil.escapeHtml(r.getName()) %> (<%= ValidationUtil.escapeHtml(r.getCity()) %>)</option>
                        <%  }
                        } %>
                    </select>
                </div>
                <div class="grid-2" style="gap:10px">
                    <div class="form-group"><label class="form-label">Dish Name</label><input type="text" name="name" class="input" required></div>
                    <div class="form-group"><label class="form-label">Price (₹)</label><input type="number" step="0.01" name="price" class="input" value="249.00" required></div>
                </div>
                <div class="form-group"><label class="form-label">Description</label><input type="text" name="description" class="input" required></div>
                <div class="grid-2" style="gap:10px">
                    <div class="form-group"><label class="form-label">Photo URL</label><input type="text" name="imageUrl" class="input" value="https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80"></div>
                    <label style="display:flex;align-items:center;gap:8px;margin-top:22px;font-weight:700"><input type="checkbox" name="isVeg" checked> Vegetarian</label>
                </div>
                <button type="submit" class="btn btn-dark">Add Dish</button>
            </form>
        </div>
    </div>
</div>

<!-- Tab 3: Manage Kitchens -->
<div id="tab-kitchens" class="card card-pad" style="display:none;margin-bottom:28px">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:14px">
        <h3 style="margin:0">All Partner Kitchens (<%= restaurants != null ? restaurants.size() : 0 %>)</h3>
        <% if (pendingKitchenCnt > 0) { %>
            <span class="status-chip status-PLACED">⏳ <%= pendingKitchenCnt %> Pending Kitchen Approval</span>
        <% } %>
    </div>

    <% if (pendingKitchenCnt > 0 && restaurants != null) { %>
    <div style="padding:14px;border-radius:14px;background:#FFF7ED;border:1px solid #FDBA74;margin-bottom:16px">
        <strong style="display:block;margin-bottom:10px;color:#9A3412">⏳ New Kitchen Applications Waiting Approval (<%= pendingKitchenCnt %>)</strong>
        <div style="display:flex;flex-direction:column;gap:8px">
            <% for (Restaurant pr : restaurants) {
                if (pr.isApproved()) continue; %>
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;padding:10px 12px;background:#FFF;border-radius:10px;border:1px solid #FED7AA">
                <div>
                    <strong><%= ValidationUtil.escapeHtml(pr.getName()) %></strong>
                    <span class="muted" style="font-size:0.82rem"> · <%= ValidationUtil.escapeHtml(pr.getCuisineType()) %> · <%= ValidationUtil.escapeHtml(pr.getCity()) %></span>
                    <div class="muted" style="font-size:0.78rem"><%= ValidationUtil.escapeHtml(pr.getAddress()) %><%= pr.getFssaiNo() != null && !pr.getFssaiNo().isBlank() ? (" · FSSAI: " + ValidationUtil.escapeHtml(pr.getFssaiNo())) : "" %></div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap">
                    <form action="<%= ctx %>/admin" method="post" style="margin:0">
                        <input type="hidden" name="action" value="toggleRestaurant">
                        <input type="hidden" name="restaurantId" value="<%= pr.getRestaurantId() %>">
                        <input type="hidden" name="open" value="true">
                        <input type="hidden" name="approved" value="true">
                        <button type="submit" class="btn btn-success btn-sm">✓ Approve &amp; Go Live</button>
                    </form>
                    <form action="<%= ctx %>/admin" method="post" style="margin:0">
                        <input type="hidden" name="action" value="toggleRestaurant">
                        <input type="hidden" name="restaurantId" value="<%= pr.getRestaurantId() %>">
                        <input type="hidden" name="open" value="false">
                        <input type="hidden" name="approved" value="false">
                        <button type="submit" class="btn btn-danger btn-sm">✕ Reject / Suspend</button>
                    </form>
                </div>
            </div>
            <% } %>
        </div>
    </div>
    <% } %>

    <div class="ck-swipe-hint">← Swipe table horizontally for Kitchen Location, Rating &amp; Actions →</div>
    <div class="table-wrap">
        <table class="cw-table">
            <thead><tr><th>Name</th><th>Cuisine</th><th>Location &amp; Radius</th><th>City</th><th>Rating</th><th>Approval &amp; Status</th><th>Action</th></tr></thead>
            <tbody>
                <% if (restaurants != null) {
                    for (Restaurant r : restaurants) {
                        double rLat = r.getLatitude() != null ? r.getLatitude() : 12.9166;
                        double rLng = r.getLongitude() != null ? r.getLongitude() : 77.6101;
                %>
                <tr>
                    <td><strong><%= ValidationUtil.escapeHtml(r.getName()) %></strong></td>
                    <td><%= ValidationUtil.escapeHtml(r.getCuisineType()) %></td>
                    <td>
                        <div><%= ValidationUtil.escapeHtml(r.getAddress()) %></div>
                        <form action="<%= ctx %>/admin" method="post" style="display:flex;gap:4px;align-items:center;margin-top:4px;flex-wrap:wrap">
                            <input type="hidden" name="action" value="updateRestaurantGeo">
                            <input type="hidden" name="restaurantId" value="<%= r.getRestaurantId() %>">
                            <input type="number" step="0.0001" name="latitude" value="<%= rLat %>" class="input" style="width:82px;padding:3px 6px;font-size:0.74rem" title="Latitude">
                            <input type="number" step="0.0001" name="longitude" value="<%= rLng %>" class="input" style="width:82px;padding:3px 6px;font-size:0.74rem" title="Longitude">
                            <input type="number" step="0.5" name="deliveryRadiusKm" value="<%= r.getDeliveryRadiusKm() %>" class="input" style="width:58px;padding:3px 6px;font-size:0.74rem" title="Radius km">
                            <button type="submit" class="btn btn-dark btn-sm" style="padding:3px 8px;font-size:0.72rem">Set Pin</button>
                        </form>
                    </td>
                    <td><%= ValidationUtil.escapeHtml(r.getCity()) %></td>
                    <td><%= r.getRating() %> ★</td>
                    <td>
                        <% if (!r.isApproved()) { %>
                            <span class="status-chip status-PLACED">⏳ <%= ValidationUtil.escapeHtml(r.getStatus() != null ? r.getStatus() : "PENDING") %></span>
                        <% } else { %>
                            <span class="status-chip <%= r.isOpen() ? "status-DELIVERED" : "status-CANCELLED" %>">✅ APPROVED · <%= r.isOpen() ? "OPEN" : "CLOSED" %></span>
                        <% } %>
                    </td>
                    <td>
                        <div style="display:flex;gap:6px;flex-wrap:wrap">
                            <% if (!r.isApproved()) { %>
                                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                                    <input type="hidden" name="action" value="toggleRestaurant">
                                    <input type="hidden" name="restaurantId" value="<%= r.getRestaurantId() %>">
                                    <input type="hidden" name="open" value="true">
                                    <input type="hidden" name="approved" value="true">
                                    <button type="submit" class="btn btn-success btn-sm">✓ Approve &amp; Open</button>
                                </form>
                            <% } else { %>
                                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                                    <input type="hidden" name="action" value="toggleRestaurant">
                                    <input type="hidden" name="restaurantId" value="<%= r.getRestaurantId() %>">
                                    <input type="hidden" name="open" value="<%= !r.isOpen() %>">
                                    <input type="hidden" name="approved" value="true">
                                    <button type="submit" class="btn btn-outline btn-sm"><%= r.isOpen() ? "Close Kitchen" : "Open Kitchen" %></button>
                                </form>
                            <% } %>
                        </div>
                    </td>
                </tr>
                <%  }
                } %>
            </tbody>
        </table>
    </div>
</div>

<!-- Tab 4: DB Coupons Manager -->
<div id="tab-coupons" class="card card-pad" style="display:none;margin-bottom:28px">
    <div class="grid-2" style="align-items:start">
        <div>
            <h3 style="margin-bottom:14px">Create / Update Promo Coupon</h3>
            <form action="<%= ctx %>/admin" method="post">
                <input type="hidden" name="action" value="createCoupon">
                <div class="grid-2" style="gap:10px">
                    <div class="form-group"><label class="form-label">Coupon Code</label><input type="text" name="code" class="input" placeholder="FEAST150" required></div>
                    <div class="form-group">
                        <label class="form-label">Discount Type</label>
                        <select name="discountType" class="select">
                            <option value="FLAT">FLAT ₹ Off</option>
                            <option value="PERCENT">PERCENT % Off</option>
                            <option value="FREE_DELIVERY">FREE_DELIVERY</option>
                        </select>
                    </div>
                </div>
                <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px">
                    <div class="form-group"><label class="form-label">Value</label><input type="number" step="0.01" name="discountValue" class="input" value="75.00" required></div>
                    <div class="form-group"><label class="form-label">Min Order (₹)</label><input type="number" step="0.01" name="minOrderAmount" class="input" value="299.00" required></div>
                    <div class="form-group"><label class="form-label">Max Cap (₹)</label><input type="number" step="0.01" name="maxDiscount" class="input" value="150.00" required></div>
                </div>
                <div class="form-group"><label class="form-label">Description</label><input type="text" name="description" class="input" placeholder="Flat ₹75 off on weekend feasts" required></div>
                <button type="submit" class="btn btn-primary">Save Coupon</button>
            </form>
        </div>
        <div>
            <h3 style="margin-bottom:14px">Active Promotional Coupons</h3>
            <div style="display:flex;flex-direction:column;gap:8px">
                <% if (coupons != null) {
                    for (Coupon c : coupons) { %>
                    <div style="display:flex;justify-content:space-between;align-items:center;padding:12px;border:1px solid var(--border);border-radius:12px">
                        <div>
                            <strong><%= ValidationUtil.escapeHtml(c.getCode()) %></strong>
                            <span class="status-chip <%= c.isActive() ? "status-DELIVERED" : "status-CANCELLED" %>" style="margin-left:6px"><%= c.isActive() ? "ACTIVE" : "PAUSED" %></span>
                            <div class="muted" style="font-size:0.78rem"><%= ValidationUtil.escapeHtml(c.getDiscountType()) %> · Val <%= c.getDiscountValue() %> · Min ₹<%= c.getMinOrderAmount() %></div>
                        </div>
                        <div style="display:flex;gap:6px">
                            <form action="<%= ctx %>/admin" method="post" style="margin:0">
                                <input type="hidden" name="action" value="toggleCoupon">
                                <input type="hidden" name="couponId" value="<%= c.getCouponId() %>">
                                <input type="hidden" name="active" value="<%= !c.isActive() %>">
                                <button type="submit" class="btn btn-outline btn-sm"><%= c.isActive() ? "Pause" : "Enable" %></button>
                            </form>
                            <form action="<%= ctx %>/admin" method="post" style="margin:0">
                                <input type="hidden" name="action" value="deleteCoupon">
                                <input type="hidden" name="couponId" value="<%= c.getCouponId() %>">
                                <button type="submit" class="btn btn-danger btn-sm">✕</button>
                            </form>
                        </div>
                    </div>
                <%  }
                } %>
            </div>
        </div>
    </div>
</div>

<!-- Tab 5: Users & Riders Directory -->
<div id="tab-users" class="card card-pad" style="display:none;margin-bottom:28px">
    <h3 style="margin-bottom:12px">🛵 Delivery Partner KYC Approvals (<%= partners != null ? partners.size() : 0 %>)</h3>
    <div class="ck-swipe-hint">← Swipe table horizontally for Vehicle, License, Status &amp; Approve Actions →</div>
    <div class="table-wrap" style="margin-bottom:24px">
        <table class="cw-table">
            <thead><tr><th>Partner</th><th>Vehicle &amp; Plate</th><th>License / City</th><th>KYC Status</th><th>Action</th></tr></thead>
            <tbody>
                <% if (partners != null) {
                    for (DeliveryPartner dp : partners) {
                        boolean dpApproved = "APPROVED".equalsIgnoreCase(dp.getApprovalStatus());
                        boolean dpRejected = "REJECTED".equalsIgnoreCase(dp.getApprovalStatus());
                %>
                <tr>
                    <td>
                        <strong><%= ValidationUtil.escapeHtml(dp.getFullName() != null ? dp.getFullName() : ("Partner #" + dp.getPartnerId())) %></strong>
                        <div class="muted" style="font-size:0.78rem"><%= ValidationUtil.escapeHtml(dp.getPhone() != null ? dp.getPhone() : "") %></div>
                    </td>
                    <td><%= ValidationUtil.escapeHtml(dp.getVehicleType()) %> · <%= ValidationUtil.escapeHtml(dp.getVehicleNumber()) %></td>
                    <td><%= ValidationUtil.escapeHtml(dp.getLicenseNumber()) %> · <%= ValidationUtil.escapeHtml(dp.getCurrentCity()) %></td>
                    <td>
                        <span class="status-chip <%= dpApproved ? "status-DELIVERED" : (dpRejected ? "status-CANCELLED" : "status-PLACED") %>">
                            <%= dpApproved ? "✅ APPROVED" : (dpRejected ? "✕ REJECTED" : "⏳ " + ValidationUtil.escapeHtml(dp.getApprovalStatus() != null ? dp.getApprovalStatus() : "PENDING")) %>
                        </span>
                    </td>
                    <td>
                        <div style="display:flex;gap:6px;flex-wrap:wrap">
                            <% if (!dpApproved) { %>
                                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                                    <input type="hidden" name="action" value="approvePartner">
                                    <input type="hidden" name="partnerId" value="<%= dp.getPartnerId() %>">
                                    <input type="hidden" name="decision" value="APPROVED">
                                    <button type="submit" class="btn btn-success btn-sm">✓ Approve Rider</button>
                                </form>
                            <% } %>
                            <% if (!dpRejected) { %>
                                <form action="<%= ctx %>/admin" method="post" style="margin:0">
                                    <input type="hidden" name="action" value="approvePartner">
                                    <input type="hidden" name="partnerId" value="<%= dp.getPartnerId() %>">
                                    <input type="hidden" name="decision" value="REJECTED">
                                    <button type="submit" class="btn btn-danger btn-sm">✕ Reject</button>
                                </form>
                            <% } %>
                        </div>
                    </td>
                </tr>
                <%  }
                } %>
            </tbody>
        </table>
    </div>

    <h3 style="margin-bottom:14px">Registered Accounts</h3>
    <div class="table-wrap">
        <table class="cw-table">
            <thead><tr><th>ID</th><th>Name</th><th>Email</th><th>Phone</th><th>Role</th><th>Status</th></tr></thead>
            <tbody>
                <% if (users != null) {
                    for (User u : users) { %>
                <tr>
                    <td>#<%= u.getUserId() %></td>
                    <td><strong><%= ValidationUtil.escapeHtml(u.getFullName()) %></strong></td>
                    <td><%= ValidationUtil.escapeHtml(u.getEmail()) %></td>
                    <td><%= ValidationUtil.escapeHtml(u.getPhone()) %></td>
                    <td><span class="status-chip status-CONFIRMED"><%= ValidationUtil.escapeHtml(u.getRole()) %></span></td>
                    <td><span class="status-chip <%= u.isActive() ? "status-DELIVERED" : "status-CANCELLED" %>"><%= u.isActive() ? "ACTIVE" : "DISABLED" %></span></td>
                </tr>
                <%  }
                } %>
            </tbody>
        </table>
    </div>
</div>
</div>
</div>

<script>
var adminPinPicker = null;
var adminOpsMap = null;
var adminOpsLayer = null;

function initAdminOpsHeatmap() {
    if (!window.MapService || !window.L || !document.getElementById('adminOpsMap')) return;
    if (!adminOpsMap) {
        adminOpsMap = window.MapService.createMap('adminOpsMap', 12.9166, 77.6101, 12);
        adminOpsLayer = L.layerGroup().addTo(adminOpsMap);
    }
    fetch('<%= ctx %>/admin?format=heatmap')
        .then(function (r) { return r.json(); })
        .then(function (d) {
            if (!d.ok || !adminOpsLayer) return;
            adminOpsLayer.clearLayers();
            (d.orders || []).forEach(function (o) {
                L.circleMarker([o.lat, o.lng], {
                    radius: 16,
                    color: '#FF5200',
                    fillColor: '#FF5200',
                    fillOpacity: 0.35,
                    weight: 1.5
                }).bindPopup('Order #' + o.orderId + ' · ' + o.restaurant + ' (₹' + o.total + ')').addTo(adminOpsLayer);
            });
            (d.partners || []).forEach(function (p) {
                var bg = p.status === 'AVAILABLE' ? '#16A34A' : (p.status === 'BUSY' ? '#D97706' : '#64748B');
                L.marker([p.lat, p.lng], {
                    icon: L.divIcon({
                        html: '<div style="background:' + bg + ';color:#fff;width:30px;height:30px;border-radius:50%;display:grid;place-items:center;border:2px solid #fff;font-size:14px;box-shadow:0 3px 8px rgba(0,0,0,0.3)">🛵</div>',
                        className: '', iconSize: [30, 30]
                    })
                }).bindPopup(p.name + ' (' + p.status + ')').addTo(adminOpsLayer);
            });
        }).catch(function () {});
}

function initAdminRestMap() {
    if (!window.MapService || !document.getElementById('adminRestPinMap')) return;
    if (!adminPinPicker) {
        var lat = Number(document.getElementById('adminRestLat').value) || 12.9784;
        var lng = Number(document.getElementById('adminRestLng').value) || 77.6408;
        var rad = Number(document.getElementById('adminRestRadius').value) || 8.5;
        adminPinPicker = window.MapService.initPinPicker('adminRestPinMap', {
            lat: lat, lng: lng, zoom: 13, emoji: '🍳', radiusKm: rad,
            onChange: function (newLat, newLng) {
                document.getElementById('adminRestLat').value = newLat;
                document.getElementById('adminRestLng').value = newLng;
                window.MapService.reverseGeocode('<%= ctx %>', newLat, newLng).then(function (info) {
                    if (info.line1) document.getElementById('adminRestAddr').value = info.line1;
                    if (info.city) document.getElementById('adminRestCity').value = info.city;
                });
            }
        });
    } else {
        setTimeout(function () { adminPinPicker.map.invalidateSize(); }, 120);
    }
}
function updateAdminRadiusPreview() {
    if (!adminPinPicker) return;
    var rad = Number(document.getElementById('adminRestRadius').value) || 8.5;
    var lat = Number(document.getElementById('adminRestLat').value) || 12.9784;
    var lng = Number(document.getElementById('adminRestLng').value) || 77.6408;
    adminPinPicker.setPoint(lat, lng, rad);
}
function switchAdminTab(name, btn) {
    ['orders', 'catalog', 'kitchens', 'coupons', 'users'].forEach(function (t) {
        var el = document.getElementById('tab-' + t);
        if (el) el.style.display = (t === name) ? 'block' : 'none';
    });
    document.querySelectorAll('.admin-tab-btn').forEach(function (b) { b.classList.remove('active'); });
    if (btn) btn.classList.add('active');
    if (name === 'catalog') initAdminRestMap();
}
function filterAdminOrders() {
    var q = (document.getElementById('adminOrderFilter').value || '').toLowerCase();
    document.querySelectorAll('.js-admin-order-row').forEach(function (row) {
        var text = row.getAttribute('data-search') || '';
        row.style.display = (!q || text.indexOf(q) !== -1) ? '' : 'none';
    });
}
document.addEventListener('DOMContentLoaded', function () {
    connectDispatchFeed('<%= ctx %>');
    initAdminOpsHeatmap();
    setInterval(initAdminOpsHeatmap, 8000);
});
</script>
<jsp:include page="/WEB-INF/views/common/footer.jsp" />
