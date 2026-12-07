<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, java.math.BigDecimal, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Checkout — CraveKart");
    List<CartItem> cartItems = (List<CartItem>) request.getAttribute("cartItems");
    List<Address> addresses = (List<Address>) request.getAttribute("addresses");
    BigDecimal subtotal = (BigDecimal) request.getAttribute("subtotal");
    BigDecimal deliveryFee = (BigDecimal) request.getAttribute("deliveryFee");
    BigDecimal platformFee = (BigDecimal) request.getAttribute("platformFee");
    BigDecimal taxAmount = (BigDecimal) request.getAttribute("taxAmount");
    BigDecimal discountAmount = (BigDecimal) request.getAttribute("discountAmount");
    BigDecimal vipDiscount = (BigDecimal) request.getAttribute("vipDiscount");
    BigDecimal totalSavings = (BigDecimal) request.getAttribute("totalSavings");
    BigDecimal grandTotal = (BigDecimal) request.getAttribute("grandTotal");
    String appliedCoupon = (String) request.getAttribute("appliedCoupon");
    boolean craveOneActive = Boolean.TRUE.equals(request.getAttribute("craveOneActive"));
    Restaurant rest = (Restaurant) request.getAttribute("restaurant");
    double restLat = (request.getAttribute("restLat") instanceof Double) ? (Double) request.getAttribute("restLat") : 12.9166;
    double restLng = (request.getAttribute("restLng") instanceof Double) ? (Double) request.getAttribute("restLng") : 77.6101;
    double deliveryRadiusKm = (request.getAttribute("deliveryRadiusKm") instanceof Double) ? (Double) request.getAttribute("deliveryRadiusKm") : 8.5;
    int prepMins = (rest != null && rest.getDeliveryTimeMins() > 0) ? Math.max(12, rest.getDeliveryTimeMins() - 6) : 16;
    if (platformFee == null) platformFee = BigDecimal.ZERO;
    if (discountAmount == null) discountAmount = BigDecimal.ZERO;
    if (vipDiscount == null) vipDiscount = BigDecimal.ZERO;
    if (totalSavings == null) totalSavings = BigDecimal.ZERO;
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<h1 style="font-size:1.85rem;margin:14px 0 20px">Secure Checkout</h1>

<div class="tracker-steps" style="grid-template-columns:repeat(3,1fr);margin:10px 0 18px;max-width:560px">
    <div class="tracker-step done" style="padding:10px"><div style="font-weight:800;font-size:0.84rem">1. Cart ✓</div></div>
    <div class="tracker-step current" style="padding:10px"><div style="font-weight:800;font-size:0.84rem">2. Address &amp; Delivery</div></div>
    <div class="tracker-step" style="padding:10px"><div style="font-weight:700;font-size:0.84rem" class="muted">3. Secure Payment</div></div>
</div>

<div class="checkout-layout">
    <div style="display:flex;flex-direction:column;gap:20px">
        <% if (addresses == null || addresses.isEmpty()) { %>
            <div class="card card-pad">
                <h3 style="margin-bottom:10px">Add a Delivery Address First</h3>
                <form action="<%= ctx %>/profile" method="post">
                    <input type="hidden" name="action" value="addAddress">
                    <input type="hidden" name="redirectTo" value="checkout">
                    <input type="hidden" name="lat" id="emptyCheckoutLat" value="12.9166">
                    <input type="hidden" name="lng" id="emptyCheckoutLng" value="77.6101">
                    <div id="emptyCheckoutMap" style="height:175px;border-radius:12px;border:1px solid var(--border);margin-bottom:12px"></div>
                    <div class="grid-2" style="gap:10px">
                        <div class="form-group"><label class="form-label">Label</label><select name="label" class="select"><option value="Home">Home</option><option value="Work">Work</option><option value="Other">Other</option></select></div>
                        <div class="form-group"><label class="form-label">Postal Code</label><input type="text" name="postalCode" id="emptyCheckoutPin" class="input" placeholder="560076" required></div>
                    </div>
                    <div class="form-group"><label class="form-label">Street / Flat</label><input type="text" name="streetAddress" id="emptyCheckoutLine1" class="input" placeholder="Flat 304, Sai Residency" required></div>
                    <div class="grid-2" style="gap:10px">
                        <div class="form-group"><label class="form-label">City</label><input type="text" name="city" id="emptyCheckoutCity" class="input" value="Bengaluru" required></div>
                        <div class="form-group"><label class="form-label">State</label><input type="text" name="state" id="emptyCheckoutState" class="input" value="Karnataka" required></div>
                    </div>
                    <input type="hidden" name="isDefault" value="true">
                    <button type="submit" class="btn btn-dark">Save &amp; Use This Address</button>
                </form>
            </div>
        <% } else { %>
            <form action="<%= ctx %>/orders" method="post" id="checkoutForm" style="display:flex;flex-direction:column;gap:20px" onsubmit="var b=document.getElementById('placeOrderBtn');if(b){b.classList.add('is-loading');b.textContent='Placing Order...';}">
                <div class="card card-pad">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
                        <h3>1. Select Delivery Address</h3>
                        <a href="<%= ctx %>/profile" class="btn btn-outline btn-sm">+ Manage Addresses</a>
                    </div>
                    <div style="display:flex;flex-direction:column;gap:10px">
                        <% for (Address a : addresses) {
                            double aLat = a.getLat() != null ? a.getLat() : restLat;
                            double aLng = a.getLng() != null ? a.getLng() : restLng;
                        %>
                            <label style="display:flex;align-items:flex-start;gap:12px;padding:14px;border:1.5px solid var(--border);border-radius:14px;cursor:pointer">
                                <input type="radio" name="addressId" class="js-checkout-addr" value="<%= a.getAddressId() %>"
                                       data-lat="<%= aLat %>" data-lng="<%= aLng %>"
                                       <%= a.isDefaultAddress() ? "checked" : "" %> required style="margin-top:4px" onchange="refreshCheckoutRoute()">
                                <div>
                                    <strong><%= ValidationUtil.escapeHtml(a.getLabel()) %></strong>
                                    <% if (a.isDefaultAddress()) { %><span class="status-chip status-DELIVERED" style="margin-left:6px">Default</span><% } %>
                                    <div class="muted"><%= ValidationUtil.escapeHtml(a.getFormattedAddress()) %></div>
                                </div>
                            </label>
                        <% } %>
                    </div>
                    <!-- Live Route Mini-Map & Serviceability Indicator -->
                    <div style="margin-top:14px;border:1px solid var(--border);border-radius:14px;overflow:hidden;background:var(--canvas)">
                        <div id="checkoutMiniMap" style="height:210px;width:100%"></div>
                        <div id="checkoutRouteStatus" style="padding:10px 14px;background:var(--surface);display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;font-size:0.84rem">
                            <span class="muted">Calculating route &amp; serviceability...</span>
                            <span id="checkoutEtaChip" class="status-chip status-CONFIRMED">-- mins</span>
                        </div>
                    </div>
                    <div id="outOfZoneBanner" class="alert alert-error" style="display:none;margin-top:12px">
                        ⚠ Selected address is outside this kitchen's delivery radius (<%= deliveryRadiusKm %> km). Please choose a closer address to place your order.
                    </div>
                </div>

                <div class="card card-pad">
                    <h3 style="margin-bottom:14px">2. Payment Method</h3>
                    <div class="grid-2" style="gap:10px">
                        <label style="display:flex;align-items:center;gap:10px;padding:14px;border:1.5px solid var(--border);border-radius:12px;cursor:pointer">
                            <input type="radio" name="paymentMethod" value="UPI" checked> <strong>UPI (GPay / PhonePe)</strong>
                        </label>
                        <label style="display:flex;align-items:center;gap:10px;padding:14px;border:1.5px solid var(--border);border-radius:12px;cursor:pointer">
                            <input type="radio" name="paymentMethod" value="CARD"> <strong>Credit / Debit Card</strong>
                        </label>
                        <label style="display:flex;align-items:center;gap:10px;padding:14px;border:1.5px solid var(--border);border-radius:12px;cursor:pointer">
                            <input type="radio" name="paymentMethod" value="NETBANKING"> <strong>NetBanking</strong>
                        </label>
                        <label style="display:flex;align-items:center;gap:10px;padding:14px;border:1.5px solid var(--border);border-radius:12px;cursor:pointer">
                            <input type="radio" name="paymentMethod" value="COD"> <strong>Cash on Delivery</strong>
                        </label>
                    </div>
                </div>

                <input type="hidden" name="tipAmount" id="tipAmountInput" value="0">

                <div class="card card-pad">
                    <h3 style="margin-bottom:6px">3. Tip Your Delivery Partner</h3>
                    <p class="muted" style="font-size:0.82rem;margin:0 0 12px">100% of your tip goes directly to your rider after safe delivery.</p>
                    <div style="display:flex;gap:10px;flex-wrap:wrap">
                        <button type="button" class="tip-chip active" onclick="selectDeliveryTip(0, this)">No Tip</button>
                        <button type="button" class="tip-chip" onclick="selectDeliveryTip(20, this)">😊 ₹20</button>
                        <button type="button" class="tip-chip" onclick="selectDeliveryTip(30, this)">🙌 ₹30</button>
                        <button type="button" class="tip-chip" onclick="selectDeliveryTip(50, this)">🌟 ₹50</button>
                    </div>
                </div>

                <div class="card card-pad">
                    <h3 style="margin-bottom:10px">4. Schedule &amp; Delivery Instructions</h3>
                    <div class="form-group">
                        <label class="form-label">Delivery Time Slot</label>
                        <select name="scheduleSlot" class="select" onchange="document.getElementById('customSchedBox').style.display=(this.value==='custom'?'block':'none')">
                            <option value="asap" selected>⚡ Deliver Now (Express ASAP)</option>
                            <option value="plus1h">🕒 Schedule: +1 Hour from now</option>
                            <option value="plus3h">🌙 Schedule: +3 Hours from now</option>
                            <option value="custom">📅 Custom Date &amp; Time...</option>
                        </select>
                    </div>
                    <div id="customSchedBox" class="form-group" style="display:none">
                        <label class="form-label">Pick Custom Date &amp; Time</label>
                        <input type="datetime-local" name="customScheduleTime" class="input">
                    </div>
                    <input type="text" name="specialInstructions" id="specialInstructionsInput" class="input" placeholder="e.g., Less spicy, ring the doorbell once">
                    <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px">
                        <button type="button" class="tip-chip" onclick="appendDeliveryPref('Leave at door')">🚪 Leave at door</button>
                        <button type="button" class="tip-chip" onclick="appendDeliveryPref('Do not ring bell')">🔕 No doorbell</button>
                        <button type="button" class="tip-chip" onclick="appendDeliveryPref('Call upon arrival')">📞 Call on arrival</button>
                        <button type="button" class="tip-chip" onclick="appendDeliveryPref('Send without cutlery')">🥄 No cutlery</button>
                    </div>
                </div>

                <button type="submit" id="placeOrderBtn" class="btn btn-primary" style="width:100%;padding:15px;font-size:1.05rem">
                    Place Order · ₹<%= grandTotal %> →
                </button>
            </form>
        <% } %>
    </div>

    <div class="card card-pad">
        <h3 style="margin-bottom:14px">Order Summary</h3>
        <% if (totalSavings.compareTo(BigDecimal.ZERO) > 0) { %>
            <div class="alert alert-success" style="margin-top:0;margin-bottom:12px">
                🎉 <strong>You saved ₹<%= totalSavings %></strong> on this order!
            </div>
        <% } %>
        <% if (cartItems != null && !cartItems.isEmpty()) { %>
            <div class="muted" style="font-weight:700;margin-bottom:10px"><%= ValidationUtil.escapeHtml(cartItems.get(0).getRestaurantName()) %></div>
            <% for (CartItem ci : cartItems) { %>
                <div style="display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid var(--border);font-size:0.9rem">
                    <span><%= ci.getQuantity() %>x <%= ValidationUtil.escapeHtml(ci.getItemName()) %></span>
                    <strong>₹<%= ci.getSubtotal() %></strong>
                </div>
            <% } %>
            <div style="display:flex;flex-direction:column;gap:8px;margin-top:14px;font-size:0.92rem">
                <div style="display:flex;justify-content:space-between"><span class="muted">Subtotal</span><strong>₹<%= subtotal %></strong></div>
                <div style="display:flex;justify-content:space-between"><span class="muted">Delivery Fee</span><strong><%= deliveryFee.compareTo(BigDecimal.ZERO) == 0 ? "FREE" : ("₹" + deliveryFee) %></strong></div>
                <div style="display:flex;justify-content:space-between"><span class="muted">Platform Fee</span><strong>₹<%= platformFee %></strong></div>
                <div style="display:flex;justify-content:space-between"><span class="muted">GST (5%)</span><strong>₹<%= taxAmount %></strong></div>
                <% if (discountAmount.compareTo(BigDecimal.ZERO) > 0) { %>
                <div style="display:flex;justify-content:space-between;color:var(--green-dark)"><span>Promo (<%= ValidationUtil.escapeHtml(appliedCoupon) %>)</span><strong>- ₹<%= discountAmount %></strong></div>
                <% } %>
                <% if (vipDiscount.compareTo(BigDecimal.ZERO) > 0) { %>
                <div style="display:flex;justify-content:space-between;color:#B45309"><span>👑 CraveOne VIP (10% Off)</span><strong>- ₹<%= vipDiscount %></strong></div>
                <% } %>
                <div id="tipSummaryRow" style="display:none;justify-content:space-between;color:var(--ink-2)">
                    <span>Delivery Partner Tip</span><strong id="tipSummaryVal">₹0</strong>
                </div>
                <div style="display:flex;justify-content:space-between;padding-top:10px;border-top:2px solid var(--border);font-size:1.15rem">
                    <strong>Grand Total</strong><strong id="checkoutGrandTotal">₹<%= grandTotal %></strong>
                </div>
            </div>
        <% } %>
    </div>
</div>

<script>
var baseCheckoutTotal = <%= grandTotal != null ? grandTotal.toPlainString() : "0" %>;
var checkoutCfg = {
    ctx: '<%= ctx %>',
    restLat: <%= restLat %>,
    restLng: <%= restLng %>,
    radiusKm: <%= deliveryRadiusKm %>,
    prepMins: <%= prepMins %>
};
var chkMap = null, chkCustMarker = null, chkLine = null;

function selectDeliveryTip(amount, btn) {
    var input = document.getElementById('tipAmountInput');
    if (input) input.value = amount;
    document.querySelectorAll('.tip-chip').forEach(function (el) {
        if (el.getAttribute('onclick') && el.getAttribute('onclick').indexOf('selectDeliveryTip') === 0) {
            el.classList.remove('active');
        }
    });
    if (btn) btn.classList.add('active');
    var tipRow = document.getElementById('tipSummaryRow');
    var tipVal = document.getElementById('tipSummaryVal');
    if (tipRow && tipVal) {
        tipRow.style.display = amount > 0 ? 'flex' : 'none';
        tipVal.textContent = '₹' + amount;
    }
    var newTotal = (Number(baseCheckoutTotal) + Number(amount)).toFixed(2);
    var gtEl = document.getElementById('checkoutGrandTotal');
    var btnEl = document.getElementById('placeOrderBtn');
    if (gtEl) gtEl.textContent = '₹' + newTotal;
    if (btnEl && !btnEl.disabled) btnEl.textContent = 'Place Order · ₹' + newTotal + ' →';
}
function appendDeliveryPref(note) {
    var box = document.getElementById('specialInstructionsInput');
    if (!box) return;
    var cur = box.value.trim();
    if (cur.indexOf(note) !== -1) return;
    box.value = cur ? (cur + ', ' + note) : note;
}

function refreshCheckoutRoute() {
    var sel = document.querySelector('.js-checkout-addr:checked') || document.querySelector('.js-checkout-addr');
    if (!sel || !window.MapService || !window.L) return;
    if (!sel.checked) sel.checked = true;
    var cLat = Number(sel.getAttribute('data-lat')) || checkoutCfg.restLat;
    var cLng = Number(sel.getAttribute('data-lng')) || checkoutCfg.restLng;

    if (!chkMap && document.getElementById('checkoutMiniMap')) {
        chkMap = window.MapService.createMap('checkoutMiniMap', checkoutCfg.restLat, checkoutCfg.restLng, 13);
        L.circle([checkoutCfg.restLat, checkoutCfg.restLng], {
            radius: checkoutCfg.radiusKm * 1000,
            color: '#FF5200', fillColor: '#FF5200', fillOpacity: 0.06, weight: 1.5, dashArray: '6,6'
        }).addTo(chkMap);
        L.marker([checkoutCfg.restLat, checkoutCfg.restLng], {
            icon: L.divIcon({ html: '<div style="font-size:22px">🍳</div>', className: '', iconSize: [24, 24] })
        }).addTo(chkMap).bindPopup('Restaurant Kitchen');
        chkCustMarker = L.marker([cLat, cLng], {
            icon: L.divIcon({ html: '<div style="font-size:22px">🏠</div>', className: '', iconSize: [24, 24] })
        }).addTo(chkMap).bindPopup('Delivery Address');
        chkLine = L.polyline([[checkoutCfg.restLat, checkoutCfg.restLng], [cLat, cLng]], { color: '#FF5200', weight: 4 }).addTo(chkMap);
    }

    if (chkCustMarker) chkCustMarker.setLatLng([cLat, cLng]);

    window.MapService.fetchRoute(checkoutCfg.ctx, checkoutCfg.restLat, checkoutCfg.restLng, cLat, cLng, checkoutCfg.prepMins, checkoutCfg.radiusKm)
        .then(function (d) {
            if (!d.ok) return;
            if (chkLine && Array.isArray(d.geometry) && d.geometry.length > 1) {
                chkLine.setLatLngs(d.geometry);
                chkMap.fitBounds(chkLine.getBounds(), { padding: [26, 26] });
            }
            var statusRow = document.getElementById('checkoutRouteStatus');
            var banner = document.getElementById('outOfZoneBanner');
            var submitBtn = document.getElementById('placeOrderBtn');
            if (statusRow) {
                statusRow.innerHTML = '<span>🛣 <strong>' + d.distanceKm + ' km</strong> road distance (' + d.provider + ' · Radius ' + d.radiusKm + ' km)</span>'
                    + '<span class="status-chip ' + (d.serviceable ? 'status-DELIVERED' : 'status-CANCELLED') + '">'
                    + (d.serviceable ? ('ETA ~' + d.etaMins + ' mins') : 'OUT OF RANGE') + '</span>';
            }
            if (banner) banner.style.display = d.serviceable ? 'none' : 'block';
            if (submitBtn) {
                submitBtn.disabled = !d.serviceable;
                submitBtn.style.opacity = d.serviceable ? '1' : '0.5';
                submitBtn.style.cursor = d.serviceable ? 'pointer' : 'not-allowed';
            }
        }).catch(function () {});
}

document.addEventListener('DOMContentLoaded', function () {
    if (document.getElementById('emptyCheckoutMap') && window.MapService) {
        window.MapService.initPinPicker('emptyCheckoutMap', {
            lat: checkoutCfg.restLat, lng: checkoutCfg.restLng, zoom: 14,
            onChange: function (lat, lng) {
                document.getElementById('emptyCheckoutLat').value = lat;
                document.getElementById('emptyCheckoutLng').value = lng;
                window.MapService.reverseGeocode(checkoutCfg.ctx, lat, lng).then(function (info) {
                    if (info.line1) document.getElementById('emptyCheckoutLine1').value = info.line1;
                    if (info.city) document.getElementById('emptyCheckoutCity').value = info.city;
                    if (info.state) document.getElementById('emptyCheckoutState').value = info.state;
                    if (info.pincode) document.getElementById('emptyCheckoutPin').value = info.pincode;
                });
            }
        });
    } else {
        refreshCheckoutRoute();
    }
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
