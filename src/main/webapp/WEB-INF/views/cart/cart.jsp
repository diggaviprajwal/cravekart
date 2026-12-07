<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, java.math.BigDecimal, com.fooddelivery.model.CartItem, com.fooddelivery.service.OrderCheckoutService, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Your Cart — CraveKart");
    List<CartItem> cartItems = (List<CartItem>) request.getAttribute("cartItems");
    BigDecimal subtotal = (BigDecimal) request.getAttribute("subtotal");
    BigDecimal deliveryFee = (BigDecimal) request.getAttribute("deliveryFee");
    BigDecimal platformFee = (BigDecimal) request.getAttribute("platformFee");
    BigDecimal taxAmount = (BigDecimal) request.getAttribute("taxAmount");
    BigDecimal discountAmount = (BigDecimal) request.getAttribute("discountAmount");
    BigDecimal vipDiscount = (BigDecimal) request.getAttribute("vipDiscount");
    BigDecimal totalSavings = (BigDecimal) request.getAttribute("totalSavings");
    BigDecimal grandTotal = (BigDecimal) request.getAttribute("grandTotal");
    String appliedCoupon = (String) request.getAttribute("appliedCoupon");
    List<com.fooddelivery.model.Coupon> activeCoupons = (List<com.fooddelivery.model.Coupon>) request.getAttribute("activeCoupons");
    boolean craveOneActive = Boolean.TRUE.equals(request.getAttribute("craveOneActive"));
    if (subtotal == null) subtotal = BigDecimal.ZERO;
    if (deliveryFee == null) deliveryFee = BigDecimal.ZERO;
    if (platformFee == null) platformFee = BigDecimal.ZERO;
    if (taxAmount == null) taxAmount = BigDecimal.ZERO;
    if (discountAmount == null) discountAmount = BigDecimal.ZERO;
    if (vipDiscount == null) vipDiscount = BigDecimal.ZERO;
    if (totalSavings == null) totalSavings = BigDecimal.ZERO;
    if (grandTotal == null) grandTotal = BigDecimal.ZERO;
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<h1 style="font-size:1.85rem;margin:14px 0 20px">Your Food Cart</h1>

<% if (cartItems == null || cartItems.isEmpty()) { %>
    <div class="card card-pad" style="text-align:center;padding:54px 24px">
        <svg width="86" height="86" viewBox="0 0 86 86" fill="none" style="margin:0 auto 14px" aria-hidden="true">
            <circle cx="43" cy="43" r="41" fill="#FFF3EC" stroke="#FFD6BF" stroke-width="2"/>
            <path d="M24 30h44l-5 24H31l-7-24z" stroke="#FF5200" stroke-width="3" stroke-linejoin="round"/>
            <circle cx="35" cy="61" r="4" fill="#FF5200"/><circle cx="57" cy="61" r="4" fill="#FF5200"/>
        </svg>
        <h2 style="margin-bottom:8px" data-i18n="cart_empty_title">Your cart is empty</h2>
        <p class="muted" style="margin:0 0 20px">Explore delicious meals from top kitchens near you.</p>
        <a href="<%= ctx %>/restaurants" class="btn btn-primary" data-i18n="cta_browse">Browse Restaurants</a>
    </div>
<% } else {
    String restaurantName = cartItems.get(0).getRestaurantName();
    int restaurantId = cartItems.get(0).getRestaurantId();
    BigDecimal remainingForFree = OrderCheckoutService.FREE_DELIVERY_THRESHOLD.subtract(subtotal);
%>
<div class="tracker-steps" style="grid-template-columns:repeat(3,1fr);margin:10px 0 18px;max-width:560px">
    <div class="tracker-step current" style="padding:10px"><div style="font-weight:800;font-size:0.84rem">1. Review Cart</div></div>
    <div class="tracker-step" style="padding:10px"><div style="font-weight:700;font-size:0.84rem" class="muted">2. Address &amp; Delivery</div></div>
    <div class="tracker-step" style="padding:10px"><div style="font-weight:700;font-size:0.84rem" class="muted">3. Secure Payment</div></div>
</div>

<div class="checkout-layout">
    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;padding-bottom:12px;border-bottom:1px solid var(--border)">
            <div>
                <div class="muted" style="font-size:0.8rem;font-weight:700;text-transform:uppercase">Ordering From</div>
                <a href="<%= ctx %>/restaurant?id=<%= restaurantId %>" style="font-size:1.25rem;font-weight:800;color:var(--brand)"><%= ValidationUtil.escapeHtml(restaurantName) %></a>
            </div>
            <form action="<%= ctx %>/cart" method="post">
                <input type="hidden" name="action" value="clear">
                <button type="submit" class="btn btn-danger btn-sm">Clear Cart</button>
            </form>
        </div>

        <% for (CartItem ci : cartItems) {
            String safeJsCi = ci.getItemName() != null ? ci.getItemName().replace("\\", "\\\\").replace("'", "\\'") : "Item";
        %>
            <div style="display:flex;justify-content:space-between;align-items:center;gap:14px;padding:14px 0;border-bottom:1px solid var(--border)">
                <div style="display:flex;align-items:center;gap:10px">
                    <span class="veg-mark <%= ci.isVeg() ? "" : "nonveg" %>"></span>
                    <div>
                        <strong><%= ValidationUtil.escapeHtml(ci.getItemName()) %></strong>
                        <div class="muted">₹<%= ci.getItemPrice() %> each</div>
                    </div>
                </div>
                <div style="display:flex;align-items:center;gap:12px">
                    <div class="qty-stepper">
                        <button type="button" onclick="updateCartPageQty('<%= ctx %>', <%= ci.getItemId() %>, <%= ci.getQuantity() - 1 %>)">-</button>
                        <span><%= ci.getQuantity() %></span>
                        <button type="button" onclick="updateCartPageQty('<%= ctx %>', <%= ci.getItemId() %>, <%= ci.getQuantity() + 1 %>)">+</button>
                    </div>
                    <button type="button" class="btn btn-outline btn-sm" style="min-height:32px;padding:3px 9px;font-size:0.74rem" title="Remove with Undo" onclick="removeCartItemWithUndo('<%= ctx %>', <%= ci.getItemId() %>, '<%= safeJsCi %>')">✕</button>
                    <strong style="min-width:74px;text-align:right">₹<%= ci.getSubtotal() %></strong>
                </div>
            </div>
        <% } %>

        <div style="margin-top:16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
            <a href="<%= ctx %>/restaurant?id=<%= restaurantId %>" class="btn btn-outline btn-sm">+ Add More Items</a>
            <span class="muted" style="font-size:0.78rem">Tip: Remove items anytime with instant Undo recovery</span>
        </div>
    </div>
<script>
function removeCartItemWithUndo(ctx, itemId, name) {
    fetch(ctx + '/cart', { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-Requested-With': 'XMLHttpRequest' }, body: 'action=remove&ajax=1&itemId=' + itemId })
        .then(function () {
            if (typeof showSnackbar === 'function') {
                showSnackbar('Removed ' + name, 'Undo', function () {
                    fetch(ctx + '/cart', { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-Requested-With': 'XMLHttpRequest' }, body: 'action=add&quantity=1&ajax=1&itemId=' + itemId })
                        .then(function () { window.location.reload(); });
                });
                setTimeout(function () { if (!document.getElementById('ckSnackbar').classList.contains('show')) window.location.reload(); }, 4600);
            } else {
                window.location.reload();
            }
        });
}
</script>

    <div style="display:flex;flex-direction:column;gap:18px">
        <div class="card card-pad">
            <h3 style="margin-bottom:10px">Apply Coupon</h3>
            <% if (appliedCoupon != null) { %>
                <div style="display:flex;justify-content:space-between;align-items:center;background:var(--green-soft);padding:10px 14px;border-radius:12px;margin-bottom:8px">
                    <div>
                        <strong style="color:var(--green-dark)"><%= ValidationUtil.escapeHtml(appliedCoupon) %></strong>
                        <div class="muted" style="font-size:0.78rem">Saved ₹<%= discountAmount %> on this order</div>
                    </div>
                    <form action="<%= ctx %>/cart" method="post">
                        <input type="hidden" name="action" value="removeCoupon">
                        <button type="submit" class="btn btn-danger btn-sm">Remove</button>
                    </form>
                </div>
            <% } else { %>
                <form action="<%= ctx %>/cart" method="post" style="display:flex;gap:8px;margin-bottom:12px">
                    <input type="hidden" name="action" value="applyCoupon">
                    <input type="text" name="couponCode" id="couponInput" class="input" placeholder="Enter coupon (CRAVE100)" required>
                    <button type="submit" class="btn btn-dark btn-sm">Apply</button>
                </form>
                <div style="display:flex;gap:6px;flex-wrap:wrap">
                    <% if (activeCoupons != null && !activeCoupons.isEmpty()) {
                        for (com.fooddelivery.model.Coupon cp : activeCoupons) { %>
                        <button type="button" class="btn btn-outline btn-sm" onclick="document.getElementById('couponInput').value='<%= ValidationUtil.escapeHtml(cp.getCode()) %>'"><%= ValidationUtil.escapeHtml(cp.getCode()) %> (<%= ValidationUtil.escapeHtml(cp.getDescription()) %>)</button>
                    <%  }
                    } else { %>
                        <button type="button" class="btn btn-outline btn-sm" onclick="document.getElementById('couponInput').value='CRAVE100'">CRAVE100 (₹100 off ₹399+)</button>
                        <button type="button" class="btn btn-outline btn-sm" onclick="document.getElementById('couponInput').value='WELCOME50'">WELCOME50 (25% off)</button>
                        <button type="button" class="btn btn-outline btn-sm" onclick="document.getElementById('couponInput').value='FREEDEL'">FREEDEL (Free delivery)</button>
                    <% } %>
                </div>
            <% } %>
        </div>

        <div class="card card-pad" style="background:linear-gradient(125deg,#1E1B4B,#31102F);color:#FFF;border:1px solid rgba(251,191,36,0.35)">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:12px">
                <div>
                    <div style="font-size:0.74rem;font-weight:800;color:#FBBF24;letter-spacing:0.04em">👑 CRAVEONE VIP PASS</div>
                    <strong style="font-size:0.96rem"><%= craveOneActive ? "VIP Active: ₹0 Delivery + 10% Off" : "Unlock ₹0 Delivery + Extra 10% Off" %></strong>
                </div>
                <form method="post" action="<%= ctx %>/membership" style="margin:0">
                    <input type="hidden" name="redirect" value="<%= ctx %>/cart">
                    <button type="submit" class="vip-badge"><%= craveOneActive ? "Active ✓" : "Activate Free" %></button>
                </form>
            </div>
        </div>

        <div class="card card-pad">
            <h3 style="margin-bottom:14px">Bill Summary</h3>
            <% if (totalSavings.compareTo(BigDecimal.ZERO) > 0) { %>
                <div class="alert alert-success" style="margin-top:0;margin-bottom:10px">
                    🎉 <strong>You saved ₹<%= totalSavings %></strong> on this order!
                </div>
            <% } %>
            <% if (!craveOneActive && remainingForFree.compareTo(BigDecimal.ZERO) > 0) { %>
                <div class="alert alert-success" style="background:var(--amber-soft);color:var(--amber);border-color:#FDE68A;margin-top:0">
                    Add ₹<%= remainingForFree %> more for <strong>FREE Delivery</strong>!
                </div>
            <% } else { %>
                <div class="alert alert-success" style="margin-top:0">
                    You unlocked <strong>FREE Delivery</strong> <%= craveOneActive ? "with CraveOne VIP" : "on this order" %>!
                </div>
            <% } %>

            <div style="display:flex;flex-direction:column;gap:10px;font-size:0.95rem">
                <div style="display:flex;justify-content:space-between"><span class="muted">Item Total</span><strong>₹<%= subtotal %></strong></div>
                <div style="display:flex;justify-content:space-between"><span class="muted">Delivery Fee (Distance-tiered)</span><strong><%= deliveryFee.compareTo(BigDecimal.ZERO) == 0 ? "FREE" : ("₹" + deliveryFee) %></strong></div>
                <div style="display:flex;justify-content:space-between"><span class="muted">Platform Fee</span><strong>₹<%= platformFee %></strong></div>
                <div style="display:flex;justify-content:space-between"><span class="muted">GST &amp; Restaurant Charges (5%)</span><strong>₹<%= taxAmount %></strong></div>
                <% if (discountAmount.compareTo(BigDecimal.ZERO) > 0) { %>
                <div style="display:flex;justify-content:space-between;color:var(--green-dark)"><span>Coupon Discount (<%= ValidationUtil.escapeHtml(appliedCoupon) %>)</span><strong>- ₹<%= discountAmount %></strong></div>
                <% } %>
                <% if (vipDiscount.compareTo(BigDecimal.ZERO) > 0) { %>
                <div style="display:flex;justify-content:space-between;color:#B45309"><span>👑 CraveOne VIP Discount (10%)</span><strong>- ₹<%= vipDiscount %></strong></div>
                <% } %>
                <div style="display:flex;justify-content:space-between;padding-top:12px;border-top:2px solid var(--border);font-size:1.15rem">
                    <strong>To Pay</strong><strong>₹<%= grandTotal %></strong>
                </div>
            </div>

            <a href="<%= ctx %>/checkout" class="btn btn-primary" style="width:100%;margin-top:20px">Proceed to Checkout →</a>
        </div>
    </div>
</div>
<% } %>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
