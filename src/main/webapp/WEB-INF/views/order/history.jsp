<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "My Orders — CraveKart");
    List<Order> orders = (List<Order>) request.getAttribute("orders");
    Map<Integer, Boolean> reviewedMap = (Map<Integer, Boolean>) request.getAttribute("reviewedMap");
    if (reviewedMap == null) reviewedMap = Collections.emptyMap();
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<h1 style="font-size:1.85rem;margin:14px 0 20px">My Orders &amp; History</h1>

<% if (orders == null || orders.isEmpty()) { %>
    <div class="card card-pad" style="text-align:center;padding:48px 24px">
        <svg width="84" height="84" viewBox="0 0 84 84" fill="none" style="margin:0 auto 14px" aria-hidden="true">
            <circle cx="42" cy="42" r="40" fill="#EFF6FF" stroke="#BFDBFE" stroke-width="2"/>
            <rect x="26" y="22" width="32" height="40" rx="6" stroke="#2563EB" stroke-width="3"/>
            <path d="M33 34h18M33 43h14M33 52h10" stroke="#2563EB" stroke-width="2.6" stroke-linecap="round"/>
        </svg>
        <h3 data-i18n="orders_empty_title">No orders placed yet</h3>
        <p class="muted">Pick a restaurant and place your first order to track it live!</p>
        <a href="<%= ctx %>/restaurants" class="btn btn-primary" data-i18n="cta_browse">Explore Kitchens</a>
    </div>
<% } else { %>
<div style="display:flex;flex-direction:column;gap:18px">
    <% for (Order o : orders) {
        boolean canCancel = "PLACED".equals(o.getOrderStatus())
                || "CONFIRMED".equals(o.getOrderStatus())
                || "PREPARING".equals(o.getOrderStatus());
        boolean needsPay = !"PAID".equals(o.getPaymentStatus()) && !"CANCELLED".equals(o.getOrderStatus())
                && (o.getPayment() == null || !"COD".equals(o.getPayment().getPaymentMethod()));
        boolean canReview = "DELIVERED".equals(o.getOrderStatus()) && !reviewedMap.getOrDefault(o.getOrderId(), false);
    %>
    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:14px;flex-wrap:wrap;padding-bottom:14px;border-bottom:1px solid var(--border)">
            <div>
                <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
                    <strong style="font-size:1.15rem">Order #<%= o.getOrderId() %> · <%= ValidationUtil.escapeHtml(o.getRestaurantName()) %></strong>
                    <span class="status-chip status-<%= ValidationUtil.escapeHtml(o.getOrderStatus()) %>"><%= ValidationUtil.escapeHtml(o.getOrderStatus().replace('_', ' ')) %></span>
                    <span class="status-chip status-<%= ValidationUtil.escapeHtml(o.getPaymentStatus()) %>">Pay: <%= ValidationUtil.escapeHtml(o.getPaymentStatus()) %></span>
                    <% if (o.getScheduledFor() != null) { %>
                        <span class="status-chip status-PLACED">📅 Scheduled: <%= o.getScheduledFor() %></span>
                    <% } %>
                </div>
                <div class="muted" style="margin-top:4px"><%= ValidationUtil.escapeHtml(o.getDeliveryAddressText()) %> · <%= o.getCreatedAt() %></div>
            </div>
            <div style="text-align:right">
                <strong style="font-size:1.2rem">₹<%= o.getGrandTotal() %></strong>
                <div class="muted"><%= o.getPayment() != null ? ValidationUtil.escapeHtml(o.getPayment().getPaymentMethod()) : "" %></div>
            </div>
        </div>

        <div style="padding:12px 0;font-size:0.9rem">
            <% for (OrderItem oi : o.getItems()) { %>
                <span style="display:inline-block;background:var(--canvas);padding:5px 11px;border-radius:8px;margin:3px 6px 3px 0;border:1px solid var(--border)">
                    <strong><%= oi.getQuantity() %>x</strong> <%= ValidationUtil.escapeHtml(oi.getItemName()) %> (₹<%= oi.getSubtotal() %>)
                </span>
            <% } %>
        </div>

        <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;margin-top:8px">
            <a href="<%= ctx %>/track?orderId=<%= o.getOrderId() %>" class="btn btn-dark btn-sm">Track Live →</a>
            <a href="<%= ctx %>/invoice?orderId=<%= o.getOrderId() %>" class="btn btn-outline btn-sm">🧾 Invoice</a>
            <form action="<%= ctx %>/orders" method="post">
                <input type="hidden" name="action" value="reorder">
                <input type="hidden" name="orderId" value="<%= o.getOrderId() %>">
                <button type="submit" class="btn btn-outline btn-sm">↻ Reorder</button>
            </form>
            <% if (needsPay) { %>
                <a href="<%= ctx %>/payment?orderId=<%= o.getOrderId() %>" class="btn btn-primary btn-sm">Complete Payment</a>
            <% } %>
            <% if (canCancel) { %>
                <button type="button" class="btn btn-danger btn-sm"
                        data-order-id="<%= o.getOrderId() %>"
                        data-rest="<%= ValidationUtil.escapeHtml(o.getRestaurantName()) %>"
                        data-total="<%= o.getGrandTotal() %>"
                        data-pay="<%= ValidationUtil.escapeHtml(o.getPaymentStatus()) %>"
                        data-redirect="orders"
                        onclick="openCancelModalFromBtn(this)">✕ Cancel Order</button>
            <% } else if ("CANCELLED".equals(o.getOrderStatus())) { %>
                <span class="status-chip status-<%= "REFUNDED".equals(o.getPaymentStatus()) ? "DELIVERED" : "CANCELLED" %>" style="font-size:0.78rem">
                    <%= "REFUNDED".equals(o.getPaymentStatus()) ? ("✓ Refunded ₹" + o.getGrandTotal()) : "Cancelled · No charge" %>
                </span>
            <% } %>
        </div>

        <% if (canReview) { %>
        <form action="<%= ctx %>/reviews" method="post" style="margin-top:16px;padding:14px;background:var(--canvas);border-radius:12px;border:1px solid var(--border);display:flex;flex-direction:column;gap:10px">
            <input type="hidden" name="orderId" value="<%= o.getOrderId() %>">
            <input type="hidden" name="photoUrl" id="revPhotoData-<%= o.getOrderId() %>" value="">
            <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center">
                <strong style="font-size:0.88rem">Rate Order:</strong>
                <select name="rating" class="select" style="width:auto">
                    <option value="5">Overall 5 ★</option><option value="4">4 ★</option><option value="3">3 ★</option><option value="2">2 ★</option><option value="1">1 ★</option>
                </select>
                <select name="foodRating" class="select" style="width:auto">
                    <option value="5">🍽 Food 5 ★</option><option value="4">Food 4 ★</option><option value="3">Food 3 ★</option><option value="2">Food 2 ★</option>
                </select>
                <select name="riderRating" class="select" style="width:auto">
                    <option value="5">🛵 Rider 5 ★</option><option value="4">Rider 4 ★</option><option value="3">Rider 3 ★</option><option value="2">Rider 2 ★</option>
                </select>
                <label class="btn btn-outline btn-sm" style="cursor:pointer;margin:0">
                    📷 Add Photo <input type="file" accept="image/*" style="display:none" onchange="encodeReviewPhoto(this, <%= o.getOrderId() %>)">
                </label>
            </div>
            <div style="display:flex;gap:10px;flex-wrap:wrap">
                <input type="text" name="comment" class="input" style="flex:1;min-width:200px" placeholder="Share feedback on food quality & delivery..." required>
                <button type="submit" class="btn btn-primary btn-sm">Submit Review</button>
            </div>
        </form>
        <% } %>
    </div>
    <% } %>
</div>
<script>
function encodeReviewPhoto(input, orderId) {
    if (!input.files || !input.files[0]) return;
    var reader = new FileReader();
    reader.onload = function (e) {
        var img = new Image();
        img.onload = function () {
            var c = document.createElement('canvas');
            var scale = Math.min(1, 420 / img.width);
            c.width = img.width * scale;
            c.height = img.height * scale;
            c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
            document.getElementById('revPhotoData-' + orderId).value = c.toDataURL('image/jpeg', 0.72);
            showToast('Photo attached to review!', 'success');
        };
        img.src = e.target.result;
    };
    reader.readAsDataURL(input.files[0]);
}
</script>
<% } %>

<jsp:include page="/WEB-INF/views/order/cancel-modal.jsp" />
<jsp:include page="/WEB-INF/views/common/footer.jsp" />
