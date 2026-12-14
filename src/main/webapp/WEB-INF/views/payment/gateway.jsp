<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.model.Order, com.fooddelivery.model.Payment, com.fooddelivery.util.ValidationUtil" %>
<%
    boolean isRazorpayLive = Boolean.TRUE.equals(request.getAttribute("isRazorpayLive"));
    request.setAttribute("pageTitle", isRazorpayLive ? "Razorpay Secure Payment — CraveKart" : "Secure Instant Payment — CraveKart");
    Order order = (Order) request.getAttribute("order");
    Payment payment = (Payment) request.getAttribute("payment");
    String razorpayKeyId = (String) request.getAttribute("razorpayKeyId");
    String rzpOrderId = (String) request.getAttribute("rzpOrderId");
    String demoPayId = (String) request.getAttribute("demoPayId");
    String demoSignature = (String) request.getAttribute("demoSignature");
    String ctx = request.getContextPath();
    String selectedMethod = (payment != null && payment.getPaymentMethod() != null) ? payment.getPaymentMethod() : "UPI";
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<% if (order != null) { %>
<div style="max-width:560px;margin:28px auto">
    <div class="card card-pad" style="box-shadow:var(--shadow-lg)">
        <div style="display:flex;justify-content:space-between;align-items:center;padding-bottom:16px;border-bottom:1px solid var(--border);margin-bottom:18px">
            <div>
                <div style="font-size:0.75rem;font-weight:800;text-transform:uppercase;color:var(--green);letter-spacing:0.04em">
                    <%= isRazorpayLive ? "🔒 Razorpay Checkout · HMAC Verified" : "🔒 CraveKart Instant Payment · Validated Checkout" %>
                </div>
                <h2 style="font-size:1.5rem;margin-top:2px">Pay ₹<%= order.getGrandTotal() %></h2>
            </div>
            <div style="text-align:right">
                <div class="muted" style="font-size:0.78rem">Order #<%= order.getOrderId() %></div>
                <strong style="font-size:0.9rem"><%= ValidationUtil.escapeHtml(order.getRestaurantName()) %></strong>
            </div>
        </div>

        <% if (order.getDiscountAmount() != null && order.getDiscountAmount().compareTo(java.math.BigDecimal.ZERO) > 0) { %>
            <div class="alert alert-success" style="margin-top:0;margin-bottom:14px">
                🎉 <strong>You saved ₹<%= order.getDiscountAmount() %></strong> on this order!
            </div>
        <% } %>

        <div style="background:var(--canvas);padding:12px 14px;border-radius:12px;border:1px solid var(--border);margin-bottom:18px;font-size:0.84rem">
            <span class="muted">Delivering to:</span> <strong><%= ValidationUtil.escapeHtml(order.getDeliveryAddressText()) %></strong>
        </div>

        <form action="<%= ctx %>/payment" method="post" id="payGatewayForm" onsubmit="return onPaySubmit(this)">
            <input type="hidden" name="orderId" value="<%= order.getOrderId() %>">
            <input type="hidden" name="paymentMethod" id="payMethodInput" value="<%= ValidationUtil.escapeHtml(selectedMethod) %>">
            <input type="hidden" name="razorpay_order_id" id="rzpOrderIdInput" value="<%= ValidationUtil.escapeHtml(rzpOrderId) %>">
            <input type="hidden" name="razorpay_payment_id" id="rzpPayIdInput" value="<%= ValidationUtil.escapeHtml(demoPayId) %>">
            <input type="hidden" name="razorpay_signature" id="rzpSigInput" value="<%= ValidationUtil.escapeHtml(demoSignature) %>">

            <div class="pay-tabs">
                <button type="button" class="pay-tab-btn <%= "UPI".equals(selectedMethod) ? "active" : "" %>" onclick="selectPayTab('UPI', this)">UPI / QR</button>
                <button type="button" class="pay-tab-btn <%= "CARD".equals(selectedMethod) ? "active" : "" %>" onclick="selectPayTab('CARD', this)">Credit / Debit Card</button>
                <button type="button" class="pay-tab-btn <%= "NETBANKING".equals(selectedMethod) ? "active" : "" %>" onclick="selectPayTab('NETBANKING', this)">NetBanking</button>
            </div>

            <div id="pane-UPI" style="display:<%= "UPI".equals(selectedMethod) ? "block" : "none" %>">
                <div style="display:flex;gap:16px;align-items:center;padding:14px;border:1px solid var(--border);border-radius:14px;margin-bottom:14px">
                    <div style="width:74px;height:74px;background:#FFF;border:1px solid var(--border);border-radius:10px;display:grid;place-items:center;flex-shrink:0">
                        <svg viewBox="0 0 36 36" width="58" height="58"><rect width="36" height="36" fill="#fff"/><rect x="3" y="3" width="10" height="10" fill="#0f172a"/><rect x="5" y="5" width="6" height="6" fill="#fff"/><rect x="7" y="7" width="2" height="2" fill="#0f172a"/><rect x="23" y="3" width="10" height="10" fill="#0f172a"/><rect x="25" y="5" width="6" height="6" fill="#fff"/><rect x="27" y="7" width="2" height="2" fill="#0f172a"/><rect x="3" y="23" width="10" height="10" fill="#0f172a"/><rect x="5" y="25" width="6" height="6" fill="#fff"/><rect x="7" y="27" width="2" height="2" fill="#0f172a"/><rect x="16" y="16" width="6" height="6" fill="#ff5200"/><rect x="24" y="20" width="4" height="4" fill="#0f172a"/><rect x="18" y="26" width="5" height="5" fill="#0f172a"/></svg>
                    </div>
                    <div style="flex:1">
                        <strong style="font-size:0.92rem">Instant UPI Payment</strong>
                        <div class="muted" style="font-size:0.8rem">Enter any valid UPI ID (GPay, PhonePe, Paytm) or tap Pay below</div>
                    </div>
                </div>
                <div class="form-group">
                    <label class="form-label" for="upiIdInput">UPI ID / VPA</label>
                    <input type="text" name="upiId" id="upiIdInput" class="input" value="cravekart@okaxis" placeholder="yourname@okaxis" autocomplete="off">
                    <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px">
                        <button type="button" class="btn btn-outline btn-sm" onclick="applyUpiSuffix('@okaxis')">@okaxis</button>
                        <button type="button" class="btn btn-outline btn-sm" onclick="applyUpiSuffix('@ybl')">@ybl</button>
                        <button type="button" class="btn btn-outline btn-sm" onclick="applyUpiSuffix('@okicici')">@okicici</button>
                        <button type="button" class="btn btn-outline btn-sm" onclick="applyUpiSuffix('@paytm')">@paytm</button>
                    </div>
                    <div id="upiClientError" style="display:none;color:var(--red);font-size:0.78rem;margin-top:6px;font-weight:600">
                        Please enter a valid UPI ID (for example: name@okaxis or 9876543210@ybl).
                    </div>
                </div>
            </div>

            <div id="pane-CARD" style="display:<%= "CARD".equals(selectedMethod) ? "block" : "none" %>">
                <div class="form-group">
                    <label class="form-label">Card Number (Test Mode)</label>
                    <input type="text" class="input" value="4111 •••• •••• 1111" maxlength="19" placeholder="XXXX XXXX XXXX XXXX">
                </div>
                <div class="grid-2" style="gap:10px">
                    <div class="form-group"><label class="form-label">Valid Thru</label><input type="text" class="input" value="08/29" placeholder="MM/YY"></div>
                    <div class="form-group"><label class="form-label">CVV</label><input type="password" class="input" value="123" maxlength="4" placeholder="CVV"></div>
                </div>
            </div>

            <div id="pane-NETBANKING" style="display:<%= "NETBANKING".equals(selectedMethod) ? "block" : "none" %>">
                <div class="form-group">
                    <label class="form-label">Select Bank</label>
                    <select class="select">
                        <option>HDFC Bank</option>
                        <option>ICICI Bank</option>
                        <option>State Bank of India</option>
                        <option>Axis Bank</option>
                        <option>Kotak Mahindra Bank</option>
                    </select>
                </div>
            </div>

            <div class="muted" style="font-size:0.74rem;margin:6px 0 12px;word-break:break-all">
                <%= isRazorpayLive ? "Gateway Order Ref: <code>" + ValidationUtil.escapeHtml(rzpOrderId) + "</code>" : "✓ Direct UPI / Card / NetBanking Validation Active" %>
            </div>

            <% if (isRazorpayLive && razorpayKeyId != null && !razorpayKeyId.isBlank()) { %>
            <button type="button" class="btn btn-dark" style="width:100%;padding:13px;margin-bottom:8px" onclick="openRazorpayModal()">
                Launch Razorpay Test Modal · ₹<%= order.getGrandTotal() %>
            </button>
            <% } %>

            <button type="submit" name="outcome" value="success" id="paySubmitBtn" class="btn btn-primary" style="width:100%;padding:14px;font-size:1rem">
                Pay ₹<%= order.getGrandTotal() %> Securely →
            </button>

            <div style="text-align:center;margin-top:14px">
                <button type="submit" name="outcome" value="fail" formnovalidate onclick="window.__skipPayValidate=true" style="background:none;border:none;color:var(--ink-muted);font-size:0.78rem;cursor:pointer;text-decoration:underline">
                    Simulate Payment Decline
                </button>
            </div>
        </form>
    </div>
</div>

<% if (isRazorpayLive && razorpayKeyId != null && !razorpayKeyId.isBlank()) { %>
<script src="https://checkout.razorpay.com/v1/checkout.js"></script>
<script>
function openRazorpayModal() {
    var options = {
        key: '<%= ValidationUtil.escapeHtml(razorpayKeyId) %>',
        amount: <%= order.getGrandTotal().movePointRight(2).longValue() %>,
        currency: 'INR',
        name: 'CraveKart',
        description: 'Order #<%= order.getOrderId() %>',
        order_id: '<%= ValidationUtil.escapeHtml(rzpOrderId) %>',
        handler: function (response) {
            document.getElementById('rzpPayIdInput').value = response.razorpay_payment_id;
            document.getElementById('rzpOrderIdInput').value = response.razorpay_order_id;
            document.getElementById('rzpSigInput').value = response.razorpay_signature;
            document.getElementById('payGatewayForm').submit();
        }
    };
    new Razorpay(options).open();
}
</script>
<% } %>

<script>
function applyUpiSuffix(suffix) {
    var el = document.getElementById('upiIdInput');
    var err = document.getElementById('upiClientError');
    if (err) err.style.display = 'none';
    if (!el) return;
    var val = (el.value || '').trim();
    var userPart = val.indexOf('@') > 0 ? val.split('@')[0] : (val || 'cravekart');
    el.value = userPart + suffix;
}
function selectPayTab(method, btn) {
    document.getElementById('payMethodInput').value = method;
    document.querySelectorAll('.pay-tab-btn').forEach(function (b) { b.classList.remove('active'); });
    btn.classList.add('active');
    ['UPI', 'CARD', 'NETBANKING'].forEach(function (m) {
        document.getElementById('pane-' + m).style.display = (m === method) ? 'block' : 'none';
    });
}
function onPaySubmit() {
    if (window.__skipPayValidate) {
        window.__skipPayValidate = false;
        return true;
    }
    var method = document.getElementById('payMethodInput').value;
    if (method === 'UPI') {
        var upiEl = document.getElementById('upiIdInput');
        var errEl = document.getElementById('upiClientError');
        var vpa = upiEl ? upiEl.value.trim() : '';
        if (!/^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9.-]{2,32}$/.test(vpa)) {
            if (errEl) errEl.style.display = 'block';
            if (upiEl) upiEl.focus();
            return false;
        }
        if (errEl) errEl.style.display = 'none';
    }
    var btn = document.getElementById('paySubmitBtn');
    if (btn) {
        btn.classList.add('is-loading');
        btn.textContent = 'Validating payment...';
        setTimeout(function () {
            btn.classList.remove('is-loading');
            btn.classList.add('is-success');
            btn.textContent = '✓ Payment Confirmed';
        }, 180);
    }
    return true;
}
</script>
<% } %>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
