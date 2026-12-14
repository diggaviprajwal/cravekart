<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    Order order = (Order) request.getAttribute("order");
    String ctx = request.getContextPath();
    request.setAttribute("pageTitle", "Live Tracking #" + (order != null ? order.getOrderId() : "") + " — CraveKart");
    double restLat = request.getAttribute("restLat") instanceof Double ? (Double) request.getAttribute("restLat") : 12.9166;
    double restLng = request.getAttribute("restLng") instanceof Double ? (Double) request.getAttribute("restLng") : 77.6101;
    double custLat = request.getAttribute("custLat") instanceof Double ? (Double) request.getAttribute("custLat") : 12.9286;
    double custLng = request.getAttribute("custLng") instanceof Double ? (Double) request.getAttribute("custLng") : 77.6241;
    double riderLat = request.getAttribute("riderLat") instanceof Double ? (Double) request.getAttribute("riderLat") : restLat;
    double riderLng = request.getAttribute("riderLng") instanceof Double ? (Double) request.getAttribute("riderLng") : restLng;
    double bearing = request.getAttribute("bearing") instanceof Double ? (Double) request.getAttribute("bearing") : 0.0;
    double distanceKm = request.getAttribute("distanceKm") instanceof Double ? (Double) request.getAttribute("distanceKm") : 1.8;
    int etaMins = request.getAttribute("etaMins") instanceof Integer ? (Integer) request.getAttribute("etaMins") : 18;
    boolean viaShareToken = Boolean.TRUE.equals(request.getAttribute("viaShareToken"));
    String shareToken = request.getParameter("token");
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<% if (order != null) {
    String[] stages = {"PLACED", "CONFIRMED", "PREPARING", "READY", "PICKED_UP", "OUT_FOR_DELIVERY", "NEARBY", "DELIVERED"};
    String[] labels = {"Placed", "Confirmed", "Preparing", "Ready", "Picked Up", "On the Way", "Nearby", "Delivered"};
    String[] icons  = {"1", "2", "3", "4", "5", "6", "7", "8"};
    int currentIdx = Arrays.asList(stages).indexOf(order.getOrderStatus());
    boolean canCancelOrder = !viaShareToken && ("PLACED".equals(order.getOrderStatus())
            || "CONFIRMED".equals(order.getOrderStatus())
            || "PREPARING".equals(order.getOrderStatus()));
    boolean isCancelledOrder = "CANCELLED".equals(order.getOrderStatus());
    boolean showConfirmedTick = "1".equals(request.getParameter("confirmed")) && !isCancelledOrder;
%>
<% if (showConfirmedTick) { %>
<style>
@keyframes ckConfPop {
    0%   { opacity: 0; transform: translateY(-8px) scale(0.97); }
    100% { opacity: 1; transform: translateY(0) scale(1); }
}
@keyframes ckTickCircle {
    0%   { transform: scale(0.5); opacity: 0; }
    70%  { transform: scale(1.12); opacity: 1; }
    100% { transform: scale(1); opacity: 1; }
}
@keyframes ckTickDraw {
    to { stroke-dashoffset: 0; }
}
.ck-confirmed-card {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 14px;
    flex-wrap: wrap;
    margin: 6px 0 16px;
    padding: 14px 18px;
    border-radius: 16px;
    border: 1.5px solid #22C55E;
    background: linear-gradient(135deg, rgba(22, 163, 74, 0.14), rgba(34, 197, 94, 0.05));
    animation: ckConfPop 0.24s cubic-bezier(0.22, 1, 0.36, 1) forwards;
}
.ck-tick-badge {
    width: 48px;
    height: 48px;
    border-radius: 999px;
    background: #16A34A;
    color: #FFFFFF;
    display: grid;
    place-items: center;
    flex-shrink: 0;
    box-shadow: 0 8px 20px rgba(22, 163, 74, 0.32);
    animation: ckTickCircle 0.32s cubic-bezier(0.22, 1, 0.36, 1) forwards;
}
.ck-tick-path {
    stroke: #FFFFFF;
    stroke-width: 3.4;
    stroke-linecap: round;
    stroke-linejoin: round;
    fill: none;
    stroke-dasharray: 32;
    stroke-dashoffset: 32;
    animation: ckTickDraw 0.28s 0.12s ease-out forwards;
}
</style>
<div id="orderConfirmedHero" class="ck-confirmed-card" role="status" aria-live="polite">
    <div style="display:flex;align-items:center;gap:14px;min-width:0;flex:1">
        <div class="ck-tick-badge" aria-hidden="true">
            <svg viewBox="0 0 28 28" width="26" height="26">
                <path class="ck-tick-path" d="M6.5 14.5 L11.5 19.5 L21.5 8.5"/>
            </svg>
        </div>
        <div style="min-width:0">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                <strong style="font-size:1.12rem;color:var(--green, #16A34A)">Order Confirmed!</strong>
                <span class="status-chip status-DELIVERED" style="font-size:0.72rem">#<%= order.getOrderId() %> · ₹<%= order.getGrandTotal() %></span>
                <% if (order.getDeliveryOtp() != null && !order.getDeliveryOtp().isBlank()) { %>
                    <span class="status-chip" style="background:rgba(22,163,74,0.14);color:var(--green, #16A34A);font-size:0.72rem">OTP: <%= ValidationUtil.escapeHtml(order.getDeliveryOtp()) %></span>
                <% } %>
            </div>
            <div class="muted" style="font-size:0.84rem;margin-top:3px">
                <%= ValidationUtil.escapeHtml(order.getRestaurantName()) %> received your order · Estimated arrival ~<%= etaMins %> mins.
            </div>
        </div>
    </div>
    <button type="button" onclick="var el=document.getElementById('orderConfirmedHero');if(el)el.style.display='none';"
            style="background:none;border:1px solid rgba(22,163,74,0.35);color:var(--green, #16A34A);border-radius:999px;padding:4px 11px;font-size:0.78rem;font-weight:700;cursor:pointer">
        Dismiss ✓
    </button>
</div>
<script>
if (window.history && window.history.replaceState) {
    try {
        var cleanUrl = window.location.pathname + window.location.search.replace(/([?&])confirmed=1(&|$)/, function (m, p1, p2) {
            return p1 === '?' && p2 === '&' ? '?' : (p2 === '&' ? p1 : '');
        }).replace(/\?$/, '');
        window.history.replaceState(null, '', cleanUrl);
    } catch (e) {}
}
</script>
<% } %>
<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin:14px 0 18px">
    <div>
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
            <h1 style="font-size:1.75rem">Live Tracking · Order #<%= order.getOrderId() %></h1>
            <% if (!viaShareToken) { %>
                <a href="<%= ctx %>/orders" class="btn btn-outline btn-sm">All Orders</a>
            <% } %>
            <a href="<%= ctx %>/restaurant?id=<%= order.getRestaurantId() %>" class="btn btn-outline btn-sm">View Kitchen →</a>
        </div>
        <div class="muted" style="margin-top:4px"><%= ValidationUtil.escapeHtml(order.getRestaurantName()) %> → <%= ValidationUtil.escapeHtml(order.getDeliveryAddressText()) %></div>
    </div>
    <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap">
        <span class="live-badge"><span class="live-dot"></span><span id="ws-connection-label">Connecting Live...</span></span>
        <span id="live-order-status-badge" class="status-chip status-<%= ValidationUtil.escapeHtml(order.getOrderStatus()) %>"><%= ValidationUtil.escapeHtml(order.getOrderStatus().replace('_', ' ')) %></span>
        <span id="live-payment-status-badge" class="status-chip status-<%= ValidationUtil.escapeHtml(order.getPaymentStatus()) %>"><%= ValidationUtil.escapeHtml(order.getPaymentStatus()) %></span>
        <% if (!viaShareToken) { %>
            <button type="button" class="btn btn-outline btn-sm" onclick="shareTrackingLink('<%= ctx %>', <%= order.getOrderId() %>)">🔗 Share Live Link</button>
            <% if (canCancelOrder) { %>
                <button type="button" id="trackCancelBtn" class="btn btn-danger btn-sm"
                        data-order-id="<%= order.getOrderId() %>"
                        data-rest="<%= ValidationUtil.escapeHtml(order.getRestaurantName()) %>"
                        data-total="<%= order.getGrandTotal() %>"
                        data-pay="<%= ValidationUtil.escapeHtml(order.getPaymentStatus()) %>"
                        data-redirect="track"
                        onclick="openCancelModalFromBtn(this)">✕ Cancel Order</button>
            <% } %>
            <button type="button" class="btn btn-danger btn-sm" onclick="triggerOrderSos('<%= ctx %>', <%= order.getOrderId() %>)">🚨 SOS</button>
        <% } %>
    </div>
</div>

<div id="cancelledOrderBanner" class="card card-pad" style="<%= isCancelledOrder ? "" : "display:none;" %>margin-bottom:20px;border:1.5px solid #FECACA;background:linear-gradient(135deg,#FEF2F2,#FFF7ED)">
    <div style="display:flex;justify-content:space-between;align-items:center;gap:14px;flex-wrap:wrap">
        <div>
            <div style="font-size:0.74rem;font-weight:800;letter-spacing:0.06em;text-transform:uppercase;color:#DC2626">Order Cancelled</div>
            <h3 style="margin:2px 0 4px;font-size:1.18rem;color:#7F1D1D">Order #<%= order.getOrderId() %> from <%= ValidationUtil.escapeHtml(order.getRestaurantName()) %> was cancelled</h3>
            <p class="muted" id="cancelledRefundMsg" style="margin:0;color:#991B1B">
                <%= "REFUNDED".equals(order.getPaymentStatus())
                        ? ("✓ ₹" + order.getGrandTotal() + " full refund has been initiated to your original payment method.")
                        : "✓ No charges were deducted for this order." %>
            </p>
        </div>
        <% if (!viaShareToken) { %>
        <div style="display:flex;gap:10px;flex-wrap:wrap">
            <form action="<%= ctx %>/orders" method="post">
                <input type="hidden" name="action" value="reorder">
                <input type="hidden" name="orderId" value="<%= order.getOrderId() %>">
                <button type="submit" class="btn btn-primary btn-sm">↻ Reorder Same Meal</button>
            </form>
            <a href="<%= ctx %>/restaurants" class="btn btn-outline btn-sm">Explore Kitchens →</a>
        </div>
        <% } %>
    </div>
</div>

<!-- Immersive Interactive OpenStreetMap Live GPS Map -->
<div class="card" id="trackingMapCard" style="margin-bottom:20px;overflow:hidden">
    <div style="padding:14px 20px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;background:#0F172A;color:#FFF">
        <div style="display:flex;align-items:center;gap:12px;flex-wrap:wrap">
            <strong style="font-size:1rem">🗺 Live GPS Map</strong>
            <span class="muted" style="color:rgba(255,255,255,0.75)" id="live-eta-text">Tracking your order in real time...</span>
        </div>
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
            <span style="background:rgba(255,255,255,0.14);color:#FFF;padding:5px 12px;border-radius:999px;font-weight:800;font-size:0.8rem">
                ⏱ ETA Countdown: <span id="live-eta-countdown"><%= etaMins %>m 00s</span>
            </span>
            <span id="live-map-stats" style="background:var(--brand);color:#FFF;padding:5px 12px;border-radius:999px;font-weight:800;font-size:0.82rem">
                <%= distanceKm %> km away • ~<%= etaMins %> mins
            </span>
            <% if (com.fooddelivery.util.AppConfig.isDevMode() && !viaShareToken && !"DELIVERED".equals(order.getOrderStatus()) && !"CANCELLED".equals(order.getOrderStatus())) { %>
                <button type="button" id="simDeliveryBtn" class="btn btn-sm" style="background:#FBBF24;color:#111827;font-weight:800" onclick="startSimulatedDelivery('<%= ctx %>', <%= order.getOrderId() %>)">🎬 Simulate Delivery</button>
            <% } %>
            <% if (!viaShareToken) { %>
                <a href="<%= ctx %>/invoice?orderId=<%= order.getOrderId() %>" class="btn btn-sm" style="background:rgba(255,255,255,0.16);color:#FFF">🧾 Invoice</a>
            <% } %>
            <button type="button" class="btn btn-sm" style="background:rgba(255,255,255,0.16);color:#FFF" onclick="recenterTrackingMap()">🎯 Recenter</button>
            <button type="button" class="btn btn-sm" style="background:rgba(255,255,255,0.16);color:#FFF" onclick="toggleFullMap()">⛶ Expand</button>
        </div>
    </div>
    <div id="liveOrderMap" class="tracking-live-map"></div>
</div>

<div class="route-track-card">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:14px">
        <div style="display:flex;align-items:center;gap:14px">
            <div class="eta-ring-wrap">
                <svg class="eta-ring-svg" viewBox="0 0 100 100">
                    <circle class="eta-ring-bg" cx="50" cy="50" r="42" style="stroke:rgba(255,255,255,0.16)"></circle>
                    <circle id="trackingEtaRingFg" class="eta-ring-fg" cx="50" cy="50" r="42" stroke-dasharray="264" stroke-dashoffset="48"></circle>
                </svg>
                <div class="eta-ring-text" style="color:#FFF"><strong id="ringEtaNum" style="font-size:1.15rem"><%= etaMins %>m</strong><div style="font-size:0.65rem;opacity:0.8">LEFT</div></div>
            </div>
            <div>
                <div style="font-size:0.78rem;text-transform:uppercase;letter-spacing:0.05em;color:#FED7AA;font-weight:700">Live Order Theatre</div>
                <strong id="liveStatusSentence" style="font-size:1.08rem;color:#FFF">
                    <%= isCancelledOrder ? "This order has been cancelled."
                            : ("DELIVERED".equals(order.getOrderStatus()) ? "Delivered hot! Enjoy every bite."
                            : ("Your order from " + ValidationUtil.escapeHtml(order.getRestaurantName()) + " is in motion!")) %>
                </strong>
                <div style="font-size:0.8rem;opacity:0.85;margin-top:2px" id="gpsSignalHint">🛰️ Live telemetry active · Safe fallback when rider is in a tunnel</div>
            </div>
        </div>
        <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
            <% if ("DELIVERED".equals(order.getOrderStatus())) { %>
            <svg class="checkmark-draw" width="44" height="44" viewBox="0 0 52 52" fill="none">
                <circle cx="26" cy="26" r="24" fill="var(--green-soft)" stroke="var(--green)" stroke-width="2.5"></circle>
                <path d="M16 27l7 7 13-15" stroke="var(--green)" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"></path>
            </svg>
            <% } %>
            <% if (!viaShareToken && order.getDeliveryOtp() != null) { %>
                <span style="background:#FEF3C7;color:#92400E;padding:5px 13px;border-radius:999px;font-weight:800;font-size:0.84rem">🔐 Delivery OTP: <%= ValidationUtil.escapeHtml(order.getDeliveryOtp()) %></span>
            <% } %>
        </div>
    </div>
    <div class="route-rail">
        <div id="route-progress-fill" class="route-progress-fill" style="width:15%"></div>
        <div class="route-endpoint" style="left:-10px" title="Kitchen">🍳</div>
        <div id="route-rider-pin" class="route-rider-pin" style="left:calc(15% - 18px)" title="Delivery Partner">🛵</div>
        <div class="route-endpoint" style="right:-10px" title="Your Doorstep">🏠</div>
    </div>
</div>

<div class="card card-pad" style="margin-bottom:24px">
    <div class="tracker-steps" style="grid-template-columns:repeat(auto-fit,minmax(95px,1fr))">
        <% for (int i = 0; i < stages.length; i++) {
            String st = stages[i];
            String cls = "";
            if (!"CANCELLED".equals(order.getOrderStatus()) && !"FAILED".equals(order.getOrderStatus())) {
                if (i < currentIdx || ("DELIVERED".equals(order.getOrderStatus()) && i == stages.length - 1)) cls = "done";
                else if (i == currentIdx) cls = "current";
            }
        %>
        <div id="step-<%= st %>" class="tracker-step <%= cls %>">
            <div class="tracker-icon"><%= icons[i] %></div>
            <div style="font-weight:700;font-size:0.82rem"><%= labels[i] %></div>
        </div>
        <% } %>
    </div>
</div>

<div class="checkout-layout">
    <div style="display:flex;flex-direction:column;gap:20px">
        <div class="card card-pad">
            <h3 style="margin-bottom:12px">Assigned Delivery Partner</h3>
            <div id="live-partner-box">
                <% if (order.getAssignment() != null) {
                    DeliveryAssignment da = order.getAssignment(); %>
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
                        <div>
                            <strong><%= ValidationUtil.escapeHtml(da.getPartnerName()) %> · <span style="color:var(--green-dark)"><%= da.getPartnerRating() != null ? da.getPartnerRating() : "4.9" %> ★</span></strong>
                            <div class="muted"><%= ValidationUtil.escapeHtml(da.getVehicleType()) %> · <%= ValidationUtil.escapeHtml(da.getVehicleNumber()) %> · <%= ValidationUtil.escapeHtml(da.getPartnerPhone()) %></div>
                        </div>
                        <div style="display:flex;gap:8px;align-items:center">
                            <a href="tel:<%= ValidationUtil.escapeHtml(da.getPartnerPhone()) %>" class="btn btn-outline btn-sm">📞 Call Rider</a>
                            <span class="status-chip status-<%= ValidationUtil.escapeHtml(da.getDeliveryStatus()) %>"><%= ValidationUtil.escapeHtml(da.getDeliveryStatus().replace('_', ' ')) %></span>
                        </div>
                    </div>
                <% } else { %>
                    <div class="muted">Paging nearest available delivery partner (30s auto-dispatch)...</div>
                <% } %>
            </div>
        </div>

        <div class="card card-pad">
            <h3 style="margin-bottom:12px">Real-Time Status Timeline</h3>
            <div id="live-history-list">
                <% for (OrderStatusHistory h : order.getStatusHistory()) { %>
                    <div style="padding:10px 0;border-bottom:1px solid var(--border);display:flex;justify-content:space-between;gap:12px">
                        <div>
                            <strong><%= ValidationUtil.escapeHtml(h.getStatus().replace('_', ' ')) %></strong>
                            <div class="muted"><%= ValidationUtil.escapeHtml(h.getRemarks()) %></div>
                        </div>
                        <span class="muted" style="white-space:nowrap"><%= h.getChangedAt() %></span>
                    </div>
                <% } %>
            </div>
        </div>
    </div>

    <div class="card card-pad">
        <h3 style="margin-bottom:12px">Order Receipt</h3>
        <% for (OrderItem oi : order.getItems()) { %>
            <div style="display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid var(--border);font-size:0.9rem">
                <span><%= oi.getQuantity() %>x <%= ValidationUtil.escapeHtml(oi.getItemName()) %></span>
                <strong>₹<%= oi.getSubtotal() %></strong>
            </div>
        <% } %>
        <div style="display:flex;flex-direction:column;gap:8px;margin-top:12px;font-size:0.9rem">
            <div style="display:flex;justify-content:space-between"><span class="muted">Subtotal</span><strong>₹<%= order.getTotalAmount() %></strong></div>
            <div style="display:flex;justify-content:space-between"><span class="muted">Delivery</span><strong><%= order.getDeliveryFee().compareTo(java.math.BigDecimal.ZERO) == 0 ? "FREE" : ("₹" + order.getDeliveryFee()) %></strong></div>
            <div style="display:flex;justify-content:space-between"><span class="muted">GST (5%)</span><strong>₹<%= order.getTaxAmount() %></strong></div>
            <div style="display:flex;justify-content:space-between;padding-top:10px;border-top:2px solid var(--border);font-size:1.1rem">
                <strong>Total</strong><strong>₹<%= order.getGrandTotal() %></strong>
            </div>
        </div>
        <% if (order.getSpecialInstructions() != null && !order.getSpecialInstructions().isBlank()) { %>
            <div style="margin-top:14px;padding:10px 12px;border-radius:12px;background:var(--canvas-soft);font-size:0.84rem;color:var(--ink-2)">
                <strong>Note:</strong> <%= ValidationUtil.escapeHtml(order.getSpecialInstructions()) %>
            </div>
        <% } %>
    </div>
</div>

<script>
function toggleFullMap() {
    var mapEl = document.getElementById('liveOrderMap');
    if (!mapEl) return;
    var defaultH = window.innerWidth <= 680 ? '220px' : '300px';
    if (mapEl.style.height === '68vh') {
        mapEl.style.height = defaultH;
    } else {
        mapEl.style.height = '68vh';
    }
    if (window._activeTrackMap) setTimeout(function () { window._activeTrackMap.invalidateSize(); }, 180);
}
document.addEventListener('DOMContentLoaded', function () {
    connectOrderTracker('<%= ctx %>', <%= order.getOrderId() %>, {
        restLat: <%= restLat %>,
        restLng: <%= restLng %>,
        custLat: <%= custLat %>,
        custLng: <%= custLng %>,
        riderLat: <%= riderLat %>,
        riderLng: <%= riderLng %>,
        bearing: <%= bearing %>,
        etaMins: <%= etaMins %>,
        shareToken: '<%= shareToken != null ? ValidationUtil.escapeHtml(shareToken) : "" %>'
    });
    <% if ("PLACED".equals(order.getOrderStatus()) || "CONFIRMED".equals(order.getOrderStatus())) { %>
    if (!sessionStorage.getItem('ck_confetti_<%= order.getOrderId() %>') && typeof launchOrderConfetti === 'function') {
        sessionStorage.setItem('ck_confetti_<%= order.getOrderId() %>', '1');
        setTimeout(launchOrderConfetti, 250);
    }
    <% } %>
});
</script>
<% } else { %>
<div class="card card-pad"><h3>Tracking link invalid or expired</h3></div>
<% } %>

<% if (!viaShareToken) { %><jsp:include page="/WEB-INF/views/order/cancel-modal.jsp" /><% } %>
<jsp:include page="/WEB-INF/views/common/footer.jsp" />
