<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Delivery Partner Hub — CraveKart");
    DeliveryPartner partner = (DeliveryPartner) request.getAttribute("partner");
    List<DeliveryAssignment> assignments = (List<DeliveryAssignment>) request.getAttribute("assignments");
    List<Map<String, Object>> pendingOffers = (List<Map<String, Object>>) request.getAttribute("pendingOffers");
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin:14px 0 22px">
    <div>
        <h1 style="font-size:1.85rem">Delivery Partner Hub</h1>
        <% if (partner != null) { %>
            <div class="muted"><%= ValidationUtil.escapeHtml(partner.getVehicleType()) %> · <%= ValidationUtil.escapeHtml(partner.getVehicleNumber()) %> · Rating <%= partner.getRating() %> ★</div>
        <% } %>
    </div>
    <% if (partner != null) {
        boolean riderApproved = "APPROVED".equalsIgnoreCase(partner.getApprovalStatus());
    %>
        <form action="<%= ctx %>/delivery" method="post" style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
            <input type="hidden" name="action" value="toggleAvailability">
            <span class="status-chip status-<%= riderApproved ? "DELIVERED" : "PLACED" %>">KYC: <%= ValidationUtil.escapeHtml(partner.getApprovalStatus()) %></span>
            <span class="status-chip status-<%= ValidationUtil.escapeHtml(partner.getAvailabilityStatus()) %>"><%= ValidationUtil.escapeHtml(partner.getAvailabilityStatus()) %></span>
            <button type="submit" class="btn btn-dark btn-sm" <%= riderApproved ? "" : "disabled title=\"Admin must approve your KYC before going online\"" %>>
                <%= "AVAILABLE".equals(partner.getAvailabilityStatus()) ? "Go Offline" : (riderApproved ? "Go Online (Available)" : "Pending Admin Approval") %>
            </button>
        </form>
    <% } %>
</div>
<% if (partner != null && !"APPROVED".equalsIgnoreCase(partner.getApprovalStatus())) { %>
<div class="alert alert-error" style="margin-bottom:16px">
    ⏳ <strong>Verification <%= ValidationUtil.escapeHtml(partner.getApprovalStatus()) %>:</strong> You can sign in and view your profile, but Admin must approve your license &amp; vehicle before you can toggle ONLINE or receive orders.
</div>
<% } %>

<% if (partner != null) {
    Integer completedTrips = (Integer) request.getAttribute("completedTrips");
    java.math.BigDecimal totalEarnings = (java.math.BigDecimal) request.getAttribute("totalEarnings");
%>
<div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:14px;margin-bottom:22px">
    <div class="card card-pad ck-kpi-card"><div class="muted">Active Status</div><strong style="font-size:1.35rem;color:var(--brand)"><%= ValidationUtil.escapeHtml(partner.getAvailabilityStatus()) %></strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Completed Trips</div><strong style="font-size:1.35rem"><%= completedTrips != null ? completedTrips : 0 %> Trips</strong></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Estimated Earnings</div><strong style="font-size:1.35rem;color:var(--green-dark)">₹<%= totalEarnings != null ? totalEarnings : "0.00" %></strong><svg width="86" height="22" viewBox="0 0 86 22" style="margin-top:6px"><polyline fill="none" stroke="var(--green)" stroke-width="2" points="2,18 22,14 44,10 64,12 84,3"/></svg></div>
    <div class="card card-pad ck-kpi-card"><div class="muted">Rider Rating</div><strong style="font-size:1.35rem"><%= partner.getRating() %> ★</strong></div>
</div>
<% } %>

<% if (partner == null) { %>
    <div class="card card-pad" style="max-width:520px">
        <h3>Complete Your Rider Onboarding</h3>
        <form action="<%= ctx %>/delivery" method="post" style="margin-top:14px">
            <input type="hidden" name="action" value="registerPartner">
            <div class="form-group"><label class="form-label">Vehicle Type</label><input type="text" name="vehicleType" class="input" value="Electric Scooter" required></div>
            <div class="form-group"><label class="form-label">Vehicle Plate</label><input type="text" name="vehicleNumber" class="input" value="KA-01-EV-4820" required></div>
            <div class="form-group"><label class="form-label">License Number</label><input type="text" name="licenseNumber" class="input" value="DL-KA-2026-101" required></div>
            <div class="form-group"><label class="form-label">City</label><input type="text" name="currentCity" class="input" value="Bengaluru" required></div>
            <button type="submit" class="btn btn-primary">Activate Rider Profile</button>
        </form>
    </div>
<% } else { %>
    <!-- Incoming 30s Dispatch Offers -->
    <% if (pendingOffers != null && !pendingOffers.isEmpty()) { %>
    <div style="margin-bottom:22px">
        <h3 style="margin-bottom:10px;color:var(--brand)">🔔 Incoming Auto-Dispatch Offers</h3>
        <div class="grid-2">
            <% for (Map<String, Object> off : pendingOffers) { %>
            <div class="card card-pad" style="border:2px solid var(--brand);background:var(--brand-soft)">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                    <strong>Offer · Order #<%= off.get("orderId") %> · ₹<%= off.get("grandTotal") %></strong>
                    <span class="status-chip status-PLACED js-offer-timer" data-sec="<%= off.get("secondsLeft") %>"><%= off.get("secondsLeft") %>s left</span>
                </div>
                <div style="font-size:0.88rem;margin-bottom:12px">
                    <div><strong>Pickup:</strong> <%= ValidationUtil.escapeHtml(String.valueOf(off.get("restaurantName"))) %> (<%= ValidationUtil.escapeHtml(String.valueOf(off.get("restaurantAddress"))) %>)</div>
                    <div style="margin-top:4px"><strong>Drop:</strong> <%= ValidationUtil.escapeHtml(String.valueOf(off.get("deliveryAddress"))) %></div>
                    <% if (off.get("custLat") != null && off.get("custLng") != null) { %>
                    <div style="margin-top:4px;font-size:0.78rem;color:var(--brand);font-weight:700">
                        📍 Exact Customer Pin: <%= String.format(java.util.Locale.US, "%.5f, %.5f", ((Number) off.get("custLat")).doubleValue(), ((Number) off.get("custLng")).doubleValue()) %>
                        · <a href="https://www.google.com/maps/search/?api=1&query=<%= off.get("custLat") %>,<%= off.get("custLng") %>" target="_blank" rel="noopener" style="text-decoration:underline">Preview Pin ↗</a>
                    </div>
                    <% } %>
                </div>
                <div style="display:flex;gap:10px">
                    <form action="<%= ctx %>/delivery" method="post" style="margin:0">
                        <input type="hidden" name="action" value="acceptOffer">
                        <input type="hidden" name="offerId" value="<%= off.get("offerId") %>">
                        <button type="submit" class="btn btn-success btn-sm">Accept Offer ✓</button>
                    </form>
                    <form action="<%= ctx %>/delivery" method="post" style="margin:0">
                        <input type="hidden" name="action" value="declineOffer">
                        <input type="hidden" name="offerId" value="<%= off.get("offerId") %>">
                        <button type="submit" class="btn btn-danger btn-sm">Decline ✕</button>
                    </form>
                </div>
            </div>
            <% } %>
        </div>
    </div>
    <% } %>

    <% if (assignments == null || assignments.isEmpty()) { %>
        <div class="card card-pad" style="text-align:center;padding:48px 24px">
            <h3>No deliveries assigned yet</h3>
            <p class="muted">Stay <strong>AVAILABLE</strong> to receive incoming 30-second auto-dispatch offers.</p>
        </div>
    <% } else {
        DeliveryAssignment primaryActive = null;
        for (DeliveryAssignment cand : assignments) {
            if (!"DELIVERED".equals(cand.getDeliveryStatus()) && !"CANCELLED".equals(cand.getDeliveryStatus())) {
                primaryActive = cand;
                break;
            }
        }
    %>
        <% if (primaryActive != null && primaryActive.getCustLat() != null && primaryActive.getCustLng() != null) {
            String primaryGmapsUrl = "https://www.google.com/maps/dir/?api=1&destination=" + primaryActive.getCustLat() + "," + primaryActive.getCustLng() + "&travelmode=driving";
        %>
        <div class="card" style="margin-bottom:20px;overflow:hidden">
            <div style="padding:12px 18px;background:#0F172A;color:#FFF;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
                <div>
                    <strong id="riderNavTitle" style="font-size:0.98rem">🧭 Live Customer Navigation · Order #<%= primaryActive.getOrderId() %></strong>
                    <div id="riderNavSubtitle" style="font-size:0.78rem;color:rgba(255,255,255,0.78)">
                        Drop-off: <%= ValidationUtil.escapeHtml(primaryActive.getCustomerName()) %> (<%= String.format(java.util.Locale.US, "%.5f, %.5f", primaryActive.getCustLat(), primaryActive.getCustLng()) %>)
                    </div>
                </div>
                <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap">
                    <span id="riderNavRouteStats" style="background:var(--brand);color:#FFF;padding:4px 11px;border-radius:999px;font-weight:800;font-size:0.78rem">Locating your GPS...</span>
                    <button type="button" class="btn btn-sm" style="background:rgba(255,255,255,0.16);color:#FFF" onclick="focusRiderNavOrder()">🎯 Fit Route</button>
                    <a id="riderPrimaryGmapsBtn" href="<%= primaryGmapsUrl %>" target="_blank" rel="noopener" class="btn btn-sm" style="background:#22C55E;color:#052E16;font-weight:800">🧭 Open Google Maps ↗</a>
                </div>
            </div>
            <div id="riderLiveNavMap" style="height:310px;width:100%;z-index:1"></div>
        </div>
        <% } %>
        <div class="grid-2">
            <% for (DeliveryAssignment da : assignments) {
                boolean hasCustCoords = da.getCustLat() != null && da.getCustLng() != null;
                boolean isDoneOrder = "DELIVERED".equals(da.getDeliveryStatus()) || "CANCELLED".equals(da.getDeliveryStatus());
                String gmapsUrl = hasCustCoords
                        ? ("https://www.google.com/maps/dir/?api=1&destination=" + da.getCustLat() + "," + da.getCustLng() + "&travelmode=driving")
                        : ("https://www.google.com/maps/search/?api=1&query=" + java.net.URLEncoder.encode(da.getDeliveryAddress(), "UTF-8"));
                String navUrl = (da.getRestLat() != null && hasCustCoords)
                        ? ("https://www.openstreetmap.org/directions?engine=fossgis_osrm_car&route=" + da.getRestLat() + "," + da.getRestLng() + ";" + da.getCustLat() + "," + da.getCustLng())
                        : ("https://www.openstreetmap.org/search?query=" + java.net.URLEncoder.encode(da.getDeliveryAddress(), "UTF-8"));
            %>
            <div class="card card-pad">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
                    <strong style="font-size:1.15rem">Order #<%= da.getOrderId() %> · ₹<%= da.getGrandTotal() %></strong>
                    <span class="status-chip status-<%= ValidationUtil.escapeHtml(da.getDeliveryStatus()) %>"><%= ValidationUtil.escapeHtml(da.getDeliveryStatus().replace('_', ' ')) %></span>
                </div>
                <div style="background:var(--canvas);padding:12px;border-radius:12px;border:1px solid var(--border);margin-bottom:14px;font-size:0.88rem">
                    <div><strong>Pickup:</strong> <%= ValidationUtil.escapeHtml(da.getRestaurantName()) %> (<%= ValidationUtil.escapeHtml(da.getRestaurantAddress()) %>)</div>
                    <div style="margin-top:6px"><strong>Drop-off:</strong> <%= ValidationUtil.escapeHtml(da.getCustomerName()) %> — <%= ValidationUtil.escapeHtml(da.getDeliveryAddress()) %></div>
                    <% if (hasCustCoords) { %>
                    <div style="margin-top:6px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:6px;font-size:0.78rem">
                        <span style="color:var(--brand);font-weight:700">📍 Customer Pin: <%= String.format(java.util.Locale.US, "%.5f, %.5f", da.getCustLat(), da.getCustLng()) %></span>
                        <% if (!isDoneOrder) { %>
                        <span class="js-rider-drop-dist muted"
                              data-order-id="<%= da.getOrderId() %>"
                              data-status="<%= ValidationUtil.escapeHtml(da.getDeliveryStatus()) %>"
                              data-rest-lat="<%= da.getRestLat() != null ? da.getRestLat() : "" %>"
                              data-rest-lng="<%= da.getRestLng() != null ? da.getRestLng() : "" %>"
                              data-cust-lat="<%= da.getCustLat() %>"
                              data-cust-lng="<%= da.getCustLng() %>">Calculating distance...</span>
                        <% } %>
                    </div>
                    <% } %>
                    <div style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap">
                        <a href="<%= gmapsUrl %>" target="_blank" rel="noopener" class="btn btn-primary btn-sm">🧭 Google Maps to Customer ↗</a>
                        <a href="<%= navUrl %>" target="_blank" rel="noopener" class="btn btn-outline btn-sm js-osm-nav-link"
                           data-cust-lat="<%= hasCustCoords ? da.getCustLat() : "" %>"
                           data-cust-lng="<%= hasCustCoords ? da.getCustLng() : "" %>"
                           data-rest-lat="<%= da.getRestLat() != null ? da.getRestLat() : "" %>"
                           data-rest-lng="<%= da.getRestLng() != null ? da.getRestLng() : "" %>"
                           data-status="<%= ValidationUtil.escapeHtml(da.getDeliveryStatus()) %>">🗺 OSM Route ↗</a>
                        <% if (!isDoneOrder && hasCustCoords) { %>
                        <button type="button" class="btn btn-outline btn-sm"
                                onclick="selectRiderNavTarget(<%= da.getOrderId() %>, '<%= ValidationUtil.escapeHtml(da.getCustomerName()).replace("'", "\\'") %>', '<%= ValidationUtil.escapeHtml(da.getDeliveryAddress()).replace("'", "\\'") %>', '<%= ValidationUtil.escapeHtml(da.getDeliveryStatus()) %>', <%= da.getRestLat() != null ? da.getRestLat() : da.getCustLat() %>, <%= da.getRestLng() != null ? da.getRestLng() : da.getCustLng() %>, <%= da.getCustLat() %>, <%= da.getCustLng() %>)">📍 Focus Hub Map</button>
                        <% } %>
                        <a href="<%= ctx %>/track?orderId=<%= da.getOrderId() %>" class="btn btn-outline btn-sm">Customer View</a>
                    </div>
                </div>

                <% if (!"DELIVERED".equals(da.getDeliveryStatus()) && !"CANCELLED".equals(da.getDeliveryStatus())) { %>
                <div style="display:flex;gap:8px;flex-wrap:wrap">
                    <% if ("ASSIGNED".equals(da.getDeliveryStatus())) { %>
                    <form action="<%= ctx %>/delivery" method="post">
                        <input type="hidden" name="action" value="updateDeliveryStatus">
                        <input type="hidden" name="assignmentId" value="<%= da.getAssignmentId() %>">
                        <input type="hidden" name="orderId" value="<%= da.getOrderId() %>">
                        <input type="hidden" name="deliveryStatus" value="ARRIVED_RESTAURANT">
                        <button type="submit" class="btn btn-outline btn-sm">Arrived Kitchen</button>
                    </form>
                    <% } %>
                    <% if ("ASSIGNED".equals(da.getDeliveryStatus()) || "ARRIVED_RESTAURANT".equals(da.getDeliveryStatus())) { %>
                    <form action="<%= ctx %>/delivery" method="post">
                        <input type="hidden" name="action" value="updateDeliveryStatus">
                        <input type="hidden" name="assignmentId" value="<%= da.getAssignmentId() %>">
                        <input type="hidden" name="orderId" value="<%= da.getOrderId() %>">
                        <input type="hidden" name="deliveryStatus" value="PICKED_UP">
                        <button type="submit" class="btn btn-primary btn-sm">Picked Up</button>
                    </form>
                    <% } %>
                    <% if (!"IN_TRANSIT".equals(da.getDeliveryStatus()) && !"NEARBY".equals(da.getDeliveryStatus())) { %>
                    <form action="<%= ctx %>/delivery" method="post">
                        <input type="hidden" name="action" value="updateDeliveryStatus">
                        <input type="hidden" name="assignmentId" value="<%= da.getAssignmentId() %>">
                        <input type="hidden" name="orderId" value="<%= da.getOrderId() %>">
                        <input type="hidden" name="deliveryStatus" value="IN_TRANSIT">
                        <button type="submit" class="btn btn-dark btn-sm">Out for Delivery</button>
                    </form>
                    <% } %>
                    <form action="<%= ctx %>/delivery" method="post" style="display:flex;gap:6px;align-items:center">
                        <input type="hidden" name="action" value="updateDeliveryStatus">
                        <input type="hidden" name="assignmentId" value="<%= da.getAssignmentId() %>">
                        <input type="hidden" name="orderId" value="<%= da.getOrderId() %>">
                        <input type="hidden" name="deliveryStatus" value="DELIVERED">
                        <input type="text" name="otp" class="input" style="width:128px;padding:6px 8px;font-size:0.8rem" placeholder="<%= com.fooddelivery.util.AppConfig.isDevMode() && da.getDeliveryOtp() != null ? ("Dev OTP: " + ValidationUtil.escapeHtml(da.getDeliveryOtp())) : "Customer 4-digit OTP" %>" required>
                        <button type="submit" class="btn btn-success btn-sm">Complete ✓</button>
                    </form>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;padding-top:10px;border-top:1px dashed var(--border)">
                    <% if (com.fooddelivery.util.AppConfig.isDevMode()) { %>
                    <button type="button" class="btn btn-outline btn-sm" onclick="pushRiderHop('<%= ctx %>', <%= da.getOrderId() %>)">🛵 Dev Hop</button>
                    <% } %>
                    <button type="button" class="btn btn-primary btn-sm" data-gps-order-id="<%= da.getOrderId() %>" onclick="togglePartnerPwaGps(<%= da.getOrderId() %>, this)">📡 Stream Phone GPS</button>
                </div>
                <% } %>
            </div>
            <% } %>
        </div>
    <% } %>
<% } %>

<div class="card card-pad" style="margin-top:18px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;background:var(--canvas-soft)">
    <div>
        <strong>🛰️ Rider Telemetry &amp; Wake Lock</strong>
        <div id="partnerGpsStatus" class="muted" style="font-size:0.8rem">Keep this screen open while delivering — browser throttles background GPS. (Native APK option in <code>mobile-rider-capacitor/</code>)</div>
    </div>
    <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap">
        <span class="live-badge"><span class="live-dot"></span><span id="dispatch-ws-label">Connecting Live Dispatch...</span></span>
        <span id="partnerWakeBadge" class="status-chip status-PLACED">🔋 WakeLock: Standby</span>
    </div>
</div>
<script>
var partnerWs = null;
var partnerHeartbeatTimer = null;
var partnerWatchId = null;
var partnerWakeLock = null;
var partnerBatteryPct = -1;
var activeGpsOrderId = null;
var activeGpsBtn = null;
var gpsQueue = JSON.parse(localStorage.getItem('ckPartnerGpsQueue') || '[]');
var isPartnerAvailable = <%= (partner != null && "AVAILABLE".equalsIgnoreCase(String.valueOf(partner.getAvailabilityStatus()))) ? "true" : "false" %>;
var riderNavMap = null;
var riderNavSelfMarker = null;
var riderNavRestMarker = null;
var riderNavCustMarker = null;
var riderNavRouteLine = null;
var riderNavPreviewLine = null;
var lastRiderNavRouteAt = 0;
var lastRiderPos = (<%= (partner != null && partner.getCurrentLat() != null && partner.getCurrentLng() != null)
        ? ("{ lat: " + partner.getCurrentLat() + ", lng: " + partner.getCurrentLng() + " }")
        : "null" %>);
<%
    DeliveryAssignment jsPrimary = null;
    if (assignments != null) {
        for (DeliveryAssignment cand : assignments) {
            if (!"DELIVERED".equals(cand.getDeliveryStatus()) && !"CANCELLED".equals(cand.getDeliveryStatus())) {
                jsPrimary = cand;
                break;
            }
        }
    }
%>
var riderNavTarget = <% if (jsPrimary != null && jsPrimary.getCustLat() != null && jsPrimary.getCustLng() != null) { %>{
    orderId: <%= jsPrimary.getOrderId() %>,
    customerName: "<%= ValidationUtil.escapeHtml(jsPrimary.getCustomerName()).replace("\"", "\\\"") %>",
    deliveryAddress: "<%= ValidationUtil.escapeHtml(jsPrimary.getDeliveryAddress()).replace("\"", "\\\"") %>",
    status: "<%= ValidationUtil.escapeHtml(jsPrimary.getDeliveryStatus()) %>",
    restLat: <%= jsPrimary.getRestLat() != null ? jsPrimary.getRestLat() : jsPrimary.getCustLat() %>,
    restLng: <%= jsPrimary.getRestLng() != null ? jsPrimary.getRestLng() : jsPrimary.getCustLng() %>,
    custLat: <%= jsPrimary.getCustLat() %>,
    custLng: <%= jsPrimary.getCustLng() %>
}<% } else { %>null<% } %>;

function sendGpsPayloadHttp(payload) {
    var body = new URLSearchParams();
    body.set('action', 'updateLocation');
    body.set('ajax', '1');
    body.set('orderId', String(payload.orderId || 0));
    body.set('lat', String(payload.lat));
    body.set('lng', String(payload.lng));
    body.set('accuracy', String(payload.accuracy || 0));
    body.set('speed', String(payload.speed || 0));
    body.set('heading', String(payload.heading != null ? payload.heading : -1));
    body.set('battery', String(payload.battery != null ? payload.battery : -1));
    body.set('ts', String(payload.ts || Date.now()));
    return fetch('<%= ctx %>/delivery', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
            'X-Requested-With': 'XMLHttpRequest',
            'X-CSRF-Token': window.CRAVEKART_CSRF || ''
        },
        body: body.toString(),
        credentials: 'same-origin'
    }).then(function (res) {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.json();
    });
}

function queueGpsPing(payload) {
    gpsQueue.push(payload);
    if (gpsQueue.length > 50) gpsQueue.shift();
    localStorage.setItem('ckPartnerGpsQueue', JSON.stringify(gpsQueue));
}

function connectPartnerTelemetryWs() {
    if (partnerWs && (partnerWs.readyState === 0 || partnerWs.readyState === 1)) return;
    var proto = window.location.protocol === 'https:' ? 'wss://' : 'ws://';
    var url = proto + window.location.host + '<%= ctx %>/ws/partner';
    partnerWs = new WebSocket(url);
    partnerWs.onopen = function () {
        flushQueuedGpsPings();
        if (!partnerHeartbeatTimer) {
            partnerHeartbeatTimer = setInterval(function () {
                if (partnerWs && partnerWs.readyState === 1) partnerWs.send('{"type":"HEARTBEAT"}');
            }, 15000);
        }
    };
    partnerWs.onclose = function () {
        setTimeout(connectPartnerTelemetryWs, 4000);
    };
}

function flushQueuedGpsPings() {
    if (!gpsQueue.length) return;
    if (partnerWs && partnerWs.readyState === 1) {
        while (gpsQueue.length) {
            partnerWs.send(JSON.stringify(gpsQueue.shift()));
        }
        localStorage.setItem('ckPartnerGpsQueue', '[]');
    } else if (navigator.onLine !== false) {
        var latest = gpsQueue[gpsQueue.length - 1];
        gpsQueue = [];
        localStorage.setItem('ckPartnerGpsQueue', '[]');
        sendGpsPayloadHttp(latest).catch(function () { queueGpsPing(latest); });
    }
}

async function acquirePartnerWakeLock() {
    var badge = document.getElementById('partnerWakeBadge');
    if ('wakeLock' in navigator) {
        try {
            partnerWakeLock = await navigator.wakeLock.request('screen');
            if (badge) { badge.textContent = '🔋 Screen Awake Lock Active'; badge.className = 'status-chip status-DELIVERED'; }
            partnerWakeLock.addEventListener('release', function () {
                if (badge) { badge.textContent = '🔋 WakeLock Released'; badge.className = 'status-chip status-PLACED'; }
            });
        } catch (e) {
            if (badge) badge.textContent = '⚠️ Screen lock needs HTTPS/tap';
        }
    }
}

function formatGpsTelemetryText(channel, payload, acc) {
    var speedKmh = payload.speed > 0.2 ? ' · ' + (payload.speed * 3.6).toFixed(1) + ' km/h' : ' · Stationary';
    return '📡 Live GPS (' + channel + ') · ' + Number(payload.lat).toFixed(5) + ', ' + Number(payload.lng).toFixed(5) + ' (±' + acc + 'm' + speedKmh + ')';
}

function stopPartnerPwaGps() {
    if (partnerWatchId != null) {
        navigator.geolocation.clearWatch(partnerWatchId);
        partnerWatchId = null;
    }
    if (activeGpsBtn) {
        activeGpsBtn.textContent = '📡 Stream Phone GPS';
        activeGpsBtn.className = 'btn btn-primary btn-sm';
    }
    activeGpsOrderId = null;
    activeGpsBtn = null;
    var statusEl = document.getElementById('partnerGpsStatus');
    if (statusEl) statusEl.textContent = '⏸️ Phone GPS streaming paused. Tap Stream Phone GPS to resume.';
}

function togglePartnerPwaGps(orderId, btn) {
    if (partnerWatchId != null && Number(activeGpsOrderId || 0) === Number(orderId || 0)) {
        stopPartnerPwaGps();
        return;
    }
    startPartnerPwaGps(orderId, btn);
}

function startPartnerPwaGps(orderId, btn) {
    if (!navigator.geolocation) {
        showToast('Geolocation not supported on this device.', 'error');
        return;
    }
    if (!partnerWs || partnerWs.readyState > 1) connectPartnerTelemetryWs();
    acquirePartnerWakeLock();
    if (navigator.getBattery) {
        navigator.getBattery().then(function (b) { partnerBatteryPct = Math.round(b.level * 100); }).catch(function () {});
    }
    if (partnerWatchId != null) navigator.geolocation.clearWatch(partnerWatchId);
    if (activeGpsBtn && activeGpsBtn !== btn) {
        activeGpsBtn.textContent = '📡 Stream Phone GPS';
        activeGpsBtn.className = 'btn btn-primary btn-sm';
    }
    activeGpsOrderId = orderId || 0;
    activeGpsBtn = btn || null;
    var statusEl = document.getElementById('partnerGpsStatus');
    if (statusEl) statusEl.textContent = '🛰️ Acquiring your phone GPS fix... Allow Location access if prompted.';
    var lastSent = 0;

    partnerWatchId = navigator.geolocation.watchPosition(function (pos) {
        var now = Date.now();
        if (now - lastSent < 2000) return;
        lastSent = now;
        var acc = Math.round(pos.coords.accuracy || 0);
        if (acc > 500) {
            if (statusEl) statusEl.textContent = '⚠️ Weak GPS accuracy (±' + acc + 'm) — move near a window or outdoors.';
            return;
        }
        var rawHdg = pos.coords.heading;
        var hdg = (rawHdg != null && !isNaN(rawHdg) && rawHdg >= 0) ? rawHdg : -1;
        var rawSpd = pos.coords.speed;
        var spd = (rawSpd != null && !isNaN(rawSpd) && rawSpd >= 0) ? rawSpd : 0;
        var payload = {
            type: 'PING',
            orderId: orderId || 0,
            lat: pos.coords.latitude,
            lng: pos.coords.longitude,
            accuracy: acc,
            speed: spd,
            heading: hdg,
            battery: partnerBatteryPct,
            ts: now
        };
        if (partnerWs && partnerWs.readyState === 1 && navigator.onLine !== false) {
            flushQueuedGpsPings();
            partnerWs.send(JSON.stringify(payload));
            if (statusEl) statusEl.textContent = formatGpsTelemetryText('WSS', payload, acc);
        } else if (navigator.onLine !== false) {
            sendGpsPayloadHttp(payload).then(function (resp) {
                if (statusEl && resp && resp.ok !== false) {
                    statusEl.textContent = formatGpsTelemetryText('HTTP', payload, acc);
                }
            }).catch(function () {
                queueGpsPing(payload);
                if (statusEl) statusEl.textContent = '📴 Connection interrupted — queued ' + gpsQueue.length + ' GPS points.';
            });
        } else {
            queueGpsPing(payload);
            if (statusEl) statusEl.textContent = '📴 Offline — queued ' + gpsQueue.length + ' GPS points for auto-flush.';
        }
        updateRiderNavigationMap(payload.lat, payload.lng, false);
        if (btn) { btn.textContent = '📡 Live GPS On ✓'; btn.className = 'btn btn-success btn-sm'; }
    }, function (err) {
        if (statusEl) {
            statusEl.textContent = err.code === 1
                ? '❌ Location permission denied. Enable Precise Location in browser settings.'
                : '❌ GPS signal unavailable. Turn on device Location / GPS.';
        }
        showToast('Please enable device GPS permission.', 'error');
    }, { enableHighAccuracy: true, maximumAge: 0, timeout: 12000 });
}

function initRiderNavigationMap() {
    var el = document.getElementById('riderLiveNavMap');
    if (!el || !window.MapService || !window.L || !riderNavTarget) return;
    var startLat = lastRiderPos ? lastRiderPos.lat : riderNavTarget.restLat;
    var startLng = lastRiderPos ? lastRiderPos.lng : riderNavTarget.restLng;
    riderNavMap = window.MapService.createMap('riderLiveNavMap', riderNavTarget.custLat, riderNavTarget.custLng, 14);
    if (!riderNavMap) return;

    riderNavRestMarker = L.marker([riderNavTarget.restLat, riderNavTarget.restLng], {
        icon: L.divIcon({ html: '<div style="font-size:24px">🍳</div>', className: '', iconSize: [26, 26] })
    }).addTo(riderNavMap).bindPopup('Pickup Kitchen');

    riderNavCustMarker = L.marker([riderNavTarget.custLat, riderNavTarget.custLng], {
        icon: L.divIcon({ html: '<div style="font-size:26px;filter:drop-shadow(0 2px 6px rgba(0,0,0,0.4))">🏠</div>', className: '', iconSize: [28, 28] })
    }).addTo(riderNavMap).bindPopup('<strong>' + riderNavTarget.customerName + '</strong><br>' + riderNavTarget.deliveryAddress);

    riderNavSelfMarker = L.marker([startLat, startLng], {
        icon: L.divIcon({ html: '<div style="font-size:26px;filter:drop-shadow(0 2px 6px rgba(0,0,0,0.4))">🛵</div>', className: '', iconSize: [28, 28] }),
        zIndexOffset: 600
    }).addTo(riderNavMap).bindPopup('Your Live Location (Rider)');

    riderNavPreviewLine = L.polyline([[riderNavTarget.restLat, riderNavTarget.restLng], [riderNavTarget.custLat, riderNavTarget.custLng]], {
        color: '#94A3B8', weight: 3, dashArray: '6 6', opacity: 0.75
    }).addTo(riderNavMap);

    riderNavRouteLine = L.polyline([[startLat, startLng], [riderNavTarget.custLat, riderNavTarget.custLng]], {
        color: '#16A34A', weight: 5, opacity: 0.9
    }).addTo(riderNavMap);

    focusRiderNavOrder();
    updateRiderNavigationMap(startLat, startLng, true);
}

function focusRiderNavOrder() {
    if (!riderNavMap || !riderNavTarget || !window.L) return;
    var pts = [
        [riderNavTarget.custLat, riderNavTarget.custLng],
        [riderNavTarget.restLat, riderNavTarget.restLng]
    ];
    if (lastRiderPos) pts.push([lastRiderPos.lat, lastRiderPos.lng]);
    riderNavMap.fitBounds(L.latLngBounds(pts), { padding: [36, 36] });
}

function selectRiderNavTarget(orderId, customerName, deliveryAddress, status, restLat, restLng, custLat, custLng) {
    riderNavTarget = {
        orderId: orderId,
        customerName: customerName,
        deliveryAddress: deliveryAddress,
        status: status,
        restLat: Number(restLat),
        restLng: Number(restLng),
        custLat: Number(custLat),
        custLng: Number(custLng)
    };
    var titleEl = document.getElementById('riderNavTitle');
    var subEl = document.getElementById('riderNavSubtitle');
    var gBtn = document.getElementById('riderPrimaryGmapsBtn');
    if (titleEl) titleEl.textContent = '🧭 Live Customer Navigation · Order #' + orderId;
    if (subEl) subEl.textContent = 'Drop-off: ' + customerName + ' (' + Number(custLat).toFixed(5) + ', ' + Number(custLng).toFixed(5) + ')';
    if (gBtn) gBtn.href = 'https://www.google.com/maps/dir/?api=1&destination=' + custLat + ',' + custLng + '&travelmode=driving';
    if (riderNavRestMarker) riderNavRestMarker.setLatLng([riderNavTarget.restLat, riderNavTarget.restLng]);
    if (riderNavCustMarker) {
        riderNavCustMarker.setLatLng([riderNavTarget.custLat, riderNavTarget.custLng]);
        riderNavCustMarker.bindPopup('<strong>' + customerName + '</strong><br>' + deliveryAddress);
    }
    if (riderNavPreviewLine) {
        riderNavPreviewLine.setLatLngs([[riderNavTarget.restLat, riderNavTarget.restLng], [riderNavTarget.custLat, riderNavTarget.custLng]]);
    }
    var curLat = lastRiderPos ? lastRiderPos.lat : riderNavTarget.restLat;
    var curLng = lastRiderPos ? lastRiderPos.lng : riderNavTarget.restLng;
    focusRiderNavOrder();
    updateRiderNavigationMap(curLat, curLng, true);
    var mapEl = document.getElementById('riderLiveNavMap');
    if (mapEl) mapEl.scrollIntoView({ behavior: 'smooth', block: 'center' });
}

function updateRiderNavigationMap(riderLat, riderLng, forceReroute) {
    var rLat = Number(riderLat), rLng = Number(riderLng);
    if (!Number.isFinite(rLat) || !Number.isFinite(rLng)) return;
    lastRiderPos = { lat: rLat, lng: rLng };

    // Update live distance badges & dynamic OSM nav links on all active order cards
    document.querySelectorAll('.js-rider-drop-dist').forEach(function (el) {
        var cLat = Number(el.getAttribute('data-cust-lat'));
        var cLng = Number(el.getAttribute('data-cust-lng'));
        var st = el.getAttribute('data-status') || '';
        var restLat = Number(el.getAttribute('data-rest-lat'));
        var restLng = Number(el.getAttribute('data-rest-lng'));
        var toKitchen = (st === 'ASSIGNED' || st === 'ARRIVED_RESTAURANT') && Number.isFinite(restLat);
        var tgtLat = toKitchen ? restLat : cLat;
        var tgtLng = toKitchen ? restLng : cLng;
        if (window.MapService && Number.isFinite(tgtLat) && Number.isFinite(tgtLng)) {
            var kmToCust = window.MapService.haversineKm(rLat, rLng, cLat, cLng);
            var kmToTgt = window.MapService.haversineKm(rLat, rLng, tgtLat, tgtLng);
            el.textContent = toKitchen
                ? (kmToTgt + ' km to kitchen · ' + kmToCust + ' km to customer')
                : ('🛣 ' + kmToCust + ' km to customer pin');
        }
    });

    document.querySelectorAll('.js-osm-nav-link').forEach(function (a) {
        var cLat = Number(a.getAttribute('data-cust-lat'));
        var cLng = Number(a.getAttribute('data-cust-lng'));
        if (Number.isFinite(cLat) && Number.isFinite(cLng)) {
            a.href = 'https://www.openstreetmap.org/directions?engine=fossgis_osrm_car&route=' + rLat.toFixed(6) + ',' + rLng.toFixed(6) + ';' + cLat + ',' + cLng;
        }
    });

    if (!riderNavMap || !riderNavTarget || !window.MapService) return;
    if (riderNavSelfMarker) riderNavSelfMarker.setLatLng([rLat, rLng]);

    var toPickup = (riderNavTarget.status === 'ASSIGNED' || riderNavTarget.status === 'ARRIVED_RESTAURANT');
    var targetLat = toPickup ? riderNavTarget.restLat : riderNavTarget.custLat;
    var targetLng = toPickup ? riderNavTarget.restLng : riderNavTarget.custLng;
    var directKm = window.MapService.haversineKm(rLat, rLng, riderNavTarget.custLat, riderNavTarget.custLng);
    var statsEl = document.getElementById('riderNavRouteStats');

    if (forceReroute || (Date.now() - lastRiderNavRouteAt > 8000)) {
        lastRiderNavRouteAt = Date.now();
        window.MapService.fetchRoute('<%= ctx %>', rLat, rLng, targetLat, targetLng, 0, 50)
            .then(function (d) {
                if (!d || !d.ok) return;
                if (riderNavRouteLine && Array.isArray(d.geometry) && d.geometry.length > 1) {
                    riderNavRouteLine.setLatLngs(d.geometry);
                }
                if (statsEl) {
                    statsEl.textContent = (toPickup ? 'To Kitchen: ' : 'To Customer: ') + d.distanceKm + ' km (~' + d.etaMins + ' mins)';
                }
            }).catch(function () {
                if (statsEl) statsEl.textContent = directKm + ' km to customer pin';
            });
    } else if (statsEl && statsEl.textContent === 'Locating your GPS...') {
        statsEl.textContent = directKm + ' km to customer pin';
    }
}

document.addEventListener('DOMContentLoaded', function () {
    initRiderNavigationMap();
    connectDispatchFeed('<%= ctx %>');
    connectPartnerTelemetryWs();
    window.addEventListener('online', flushQueuedGpsPings);
    document.addEventListener('visibilitychange', function () {
        if (document.visibilityState === 'visible' && (activeGpsOrderId != null || isPartnerAvailable)) {
            acquirePartnerWakeLock();
            connectPartnerTelemetryWs();
        }
    });

    var primaryGpsBtn = document.querySelector('[data-gps-order-id]');
    if (primaryGpsBtn) {
        var activeOrderId = Number(primaryGpsBtn.getAttribute('data-gps-order-id') || 0);
        if (activeOrderId > 0) startPartnerPwaGps(activeOrderId, primaryGpsBtn);
    } else if (isPartnerAvailable) {
        startPartnerPwaGps(0, null);
    }

    setInterval(function () {
        document.querySelectorAll('.js-offer-timer').forEach(function (el) {
            var s = Math.max(0, Number(el.getAttribute('data-sec')) - 1);
            el.setAttribute('data-sec', s);
            el.textContent = s + 's left';
        });
    }, 1000);
});
</script>
<jsp:include page="/WEB-INF/views/common/footer.jsp" />
