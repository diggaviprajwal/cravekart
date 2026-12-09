<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<% String cCtx = request.getContextPath(); %>
<div class="ck-sheet-backdrop center-desktop" id="cancelOrderModal" role="dialog" aria-modal="true" aria-labelledby="cancelModalTitle" onclick="if(event.target===this)closeCancelModal()">
    <div class="ck-sheet" style="max-width:480px;padding:14px 24px 24px">
        <div class="ck-sheet-handle" aria-hidden="true"></div>
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:14px">
            <div>
                <div style="font-size:0.74rem;font-weight:800;letter-spacing:0.06em;text-transform:uppercase;color:#DC2626">Order Cancellation</div>
                <h3 id="cancelModalTitle" style="font-size:1.3rem;margin:2px 0 4px">Cancel Order #<span id="cancelOrderNum"></span>?</h3>
                <div class="muted" id="cancelOrderMeta" style="font-size:0.86rem"></div>
            </div>
            <button type="button" class="btn btn-outline btn-sm" onclick="closeCancelModal()" aria-label="Close">✕</button>
        </div>

        <div id="cancelRefundBox" style="padding:12px 14px;border-radius:14px;margin-bottom:16px;font-size:0.86rem;line-height:1.45"></div>

        <form action="<%= cCtx %>/orders" method="post" id="cancelOrderForm">
            <input type="hidden" name="_csrf" value="<%= com.fooddelivery.util.ValidationUtil.escapeHtml(com.fooddelivery.filter.CsrfFilter.getOrCreateToken(session)) %>">
            <input type="hidden" name="action" value="cancel">
            <input type="hidden" name="orderId" id="cancelOrderIdInput" value="">
            <input type="hidden" name="redirect" id="cancelRedirectInput" value="orders">
            <input type="hidden" name="reason" id="cancelReasonFinal" value="Ordered by mistake">

            <div style="font-size:0.82rem;font-weight:800;margin-bottom:8px;color:var(--ink)">Why are you cancelling?</div>
            <div id="cancelReasonChips" style="display:flex;flex-wrap:wrap;gap:8px;margin-bottom:12px">
                <button type="button" class="btn btn-outline btn-sm cancel-chip active" data-reason="Ordered by mistake">Ordered by mistake</button>
                <button type="button" class="btn btn-outline btn-sm cancel-chip" data-reason="Want to change items or address">Modify items / address</button>
                <button type="button" class="btn btn-outline btn-sm cancel-chip" data-reason="Wait time is too long">Taking too long</button>
                <button type="button" class="btn btn-outline btn-sm cancel-chip" data-reason="Found a better offer">Found a better deal</button>
                <button type="button" class="btn btn-outline btn-sm cancel-chip" data-reason="Changed my plans">Changed plans</button>
            </div>

            <input type="text" id="cancelCustomNote" class="input" maxlength="160" placeholder="Optional note for the kitchen or support..." style="margin-bottom:16px">

            <div style="display:flex;gap:10px;justify-content:flex-end;flex-wrap:wrap">
                <button type="button" class="btn btn-outline" onclick="closeCancelModal()">Keep My Order</button>
                <button type="submit" class="btn btn-danger" id="confirmCancelSubmitBtn">Yes, Cancel Order</button>
            </div>
        </form>
    </div>
</div>
<style>
.cancel-chip { border-radius: 999px !important; font-size: 0.78rem !important; font-weight: 700 !important; }
.cancel-chip.active { background: #18181B !important; color: #FFF !important; border-color: #18181B !important; }
[data-theme="dark"] .cancel-chip.active { background: var(--brand) !important; color: #FFF !important; border-color: var(--brand) !important; }
.cancel-refund-paid { background: #ECFDF5; border: 1px solid #A7F3D0; color: #065F46; }
.cancel-refund-cod { background: #EFF6FF; border: 1px solid #BFDBFE; color: #1E40AF; }
[data-theme="dark"] .cancel-refund-paid { background: rgba(16,185,129,0.14); border-color: rgba(16,185,129,0.35); color: #6EE7B7; }
[data-theme="dark"] .cancel-refund-cod { background: rgba(59,130,246,0.14); border-color: rgba(59,130,246,0.35); color: #93C5FD; }
</style>
<script>
(function () {
    var modal = document.getElementById('cancelOrderModal');
    if (!modal || window._ckCancelInit) return;
    window._ckCancelInit = true;
    var selectedReason = 'Ordered by mistake';

    function syncReason() {
        var custom = (document.getElementById('cancelCustomNote').value || '').trim();
        document.getElementById('cancelReasonFinal').value = custom
            ? (selectedReason + ': ' + custom)
            : selectedReason;
    }

    document.getElementById('cancelReasonChips').addEventListener('click', function (e) {
        var btn = e.target.closest('.cancel-chip');
        if (!btn) return;
        selectedReason = btn.getAttribute('data-reason') || 'Cancelled by customer';
        var chips = document.querySelectorAll('#cancelReasonChips .cancel-chip');
        for (var i = 0; i < chips.length; i++) chips[i].classList.remove('active');
        btn.classList.add('active');
        syncReason();
    });

    document.getElementById('cancelCustomNote').addEventListener('input', syncReason);

    document.getElementById('cancelOrderForm').addEventListener('submit', function () {
        syncReason();
        var sub = document.getElementById('confirmCancelSubmitBtn');
        if (sub) {
            sub.disabled = true;
            sub.textContent = 'Cancelling...';
        }
    });

    window.openCancelModalFromBtn = function (btn) {
        var orderId = btn.getAttribute('data-order-id');
        var restName = btn.getAttribute('data-rest') || 'Restaurant';
        var total = btn.getAttribute('data-total') || '0';
        var payStatus = btn.getAttribute('data-pay') || 'PENDING';
        var redirect = btn.getAttribute('data-redirect') || 'orders';

        document.getElementById('cancelOrderIdInput').value = orderId;
        document.getElementById('cancelRedirectInput').value = redirect;
        document.getElementById('cancelOrderNum').textContent = orderId;
        document.getElementById('cancelOrderMeta').textContent = restName + ' · Total ₹' + total;
        document.getElementById('cancelCustomNote').value = '';
        syncReason();

        var refundBox = document.getElementById('cancelRefundBox');
        if (payStatus === 'PAID') {
            refundBox.className = 'cancel-refund-paid';
            refundBox.innerHTML = '<strong>✓ 100% Instant Refund Protected</strong><br>₹' + total + ' will be automatically refunded to your original payment method right away.';
        } else {
            refundBox.className = 'cancel-refund-cod';
            refundBox.innerHTML = '<strong>✓ Zero Cancellation Fee</strong><br>This order is unpaid / Cash on Delivery — no amount will be charged when you cancel.';
        }

        modal.classList.add('open');
    };

    window.closeCancelModal = function () {
        modal.classList.remove('open');
    };

    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && modal.classList.contains('open')) closeCancelModal();
    });
})();
</script>
