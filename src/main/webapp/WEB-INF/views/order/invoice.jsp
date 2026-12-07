<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    Order order = (Order) request.getAttribute("order");
    Restaurant rest = (Restaurant) request.getAttribute("restaurant");
    String ctx = request.getContextPath();
    request.setAttribute("pageTitle", "Tax Invoice #" + (order != null ? order.getOrderId() : "") + " — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<% if (order != null) { %>
<div class="card card-pad" style="max-width:740px;margin:20px auto">
    <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;border-bottom:2px dashed var(--border);padding-bottom:14px;margin-bottom:16px">
        <div>
            <h1 style="font-size:1.55rem;margin-bottom:4px">Tax Invoice · Order #<%= order.getOrderId() %></h1>
            <div class="muted" style="font-size:0.84rem">Issued: <%= order.getCreatedAt() %> · Status: <strong><%= ValidationUtil.escapeHtml(order.getOrderStatus()) %></strong></div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
            <button type="button" class="btn btn-outline btn-sm" onclick="window.print()">🖨️ Print / PDF</button>
            <form action="<%= ctx %>/invoice" method="post" style="margin:0">
                <input type="hidden" name="orderId" value="<%= order.getOrderId() %>">
                <button type="submit" class="btn btn-primary btn-sm">✉️ Email Invoice</button>
            </form>
        </div>
    </div>

    <div class="grid-2" style="gap:16px;margin-bottom:16px">
        <div>
            <div class="muted" style="font-size:0.74rem;font-weight:800;text-transform:uppercase">Kitchen</div>
            <strong><%= ValidationUtil.escapeHtml(order.getRestaurantName()) %></strong>
            <% if (rest != null && rest.getFssaiNo() != null) { %>
                <div class="muted" style="font-size:0.8rem">FSSAI Lic: <%= ValidationUtil.escapeHtml(rest.getFssaiNo()) %></div>
            <% } %>
        </div>
        <div>
            <div class="muted" style="font-size:0.74rem;font-weight:800;text-transform:uppercase">Delivered To</div>
            <strong><%= ValidationUtil.escapeHtml(order.getCustomerName()) %></strong>
            <div class="muted" style="font-size:0.8rem"><%= ValidationUtil.escapeHtml(order.getDeliveryAddressText()) %></div>
        </div>
    </div>

    <table class="data-table" style="margin-bottom:16px">
        <thead>
            <tr><th>Item</th><th>Qty</th><th>Rate</th><th>Amount</th></tr>
        </thead>
        <tbody>
            <% for (OrderItem it : order.getItems()) { %>
            <tr>
                <td><%= ValidationUtil.escapeHtml(it.getItemName()) %></td>
                <td><%= it.getQuantity() %></td>
                <td>₹<%= it.getUnitPrice() %></td>
                <td><strong>₹<%= it.getSubtotal() %></strong></td>
            </tr>
            <% } %>
        </tbody>
    </table>

    <div style="max-width:340px;margin-left:auto;display:flex;flex-direction:column;gap:6px;font-size:0.9rem">
        <div style="display:flex;justify-content:space-between"><span>Items Subtotal</span><span>₹<%= order.getTotalAmount() %></span></div>
        <div style="display:flex;justify-content:space-between"><span>Delivery Fee</span><span>₹<%= order.getDeliveryFee() %></span></div>
        <div style="display:flex;justify-content:space-between"><span>Platform Fee</span><span>₹<%= order.getPlatformFee() %></span></div>
        <div style="display:flex;justify-content:space-between"><span>GST Taxes (5%)</span><span>₹<%= order.getTaxAmount() %></span></div>
        <% if (order.getTipAmount() != null && order.getTipAmount().signum() > 0) { %>
        <div style="display:flex;justify-content:space-between"><span>Rider Tip</span><span>₹<%= order.getTipAmount() %></span></div>
        <% } %>
        <% if (order.getDiscountAmount() != null && order.getDiscountAmount().signum() > 0) { %>
        <div style="display:flex;justify-content:space-between;color:var(--green-dark)"><span>Savings &amp; Discounts</span><span>− ₹<%= order.getDiscountAmount() %></span></div>
        <% } %>
        <div style="display:flex;justify-content:space-between;font-size:1.12rem;font-weight:900;border-top:1px solid var(--border);padding-top:8px;margin-top:4px">
            <span>Grand Total</span><span>₹<%= order.getGrandTotal() %></span>
        </div>
        <div class="muted" style="font-size:0.78rem;text-align:right">
            Payment: <%= order.getPayment() != null ? ValidationUtil.escapeHtml(order.getPayment().getPaymentMethod() + " · " + order.getPaymentStatus()) : ValidationUtil.escapeHtml(order.getPaymentStatus()) %>
        </div>
    </div>
</div>
<% } %>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
