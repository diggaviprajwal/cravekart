<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, com.fooddelivery.model.User, com.fooddelivery.model.Address, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "My Profile & Addresses — CraveKart");
    User user = (User) session.getAttribute("loggedUser");
    List<Address> addresses = (List<Address>) request.getAttribute("addresses");
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<h1 style="font-size:1.8rem;margin:12px 0 18px">Profile, CraveClub &amp; Addresses</h1>

<!-- CraveClub Gamification, Streak, Scratch Card & Referral -->
<div class="grid-3" style="margin-bottom:24px">
    <div class="card card-pad" style="background:linear-gradient(135deg,#261812,#14100E);color:#FFF;border:none">
        <div style="display:flex;justify-content:space-between;align-items:center">
            <span class="vip-badge">🏅 GOLD GOURMET</span>
            <strong style="color:var(--brand-3)">🔥 4-Week Streak</strong>
        </div>
        <h3 style="color:#FFF;margin:10px 0 4px">420 / 600 XP</h3>
        <div style="height:8px;border-radius:99px;background:rgba(255,255,255,0.16);overflow:hidden;margin-bottom:10px">
            <div style="width:70%;height:100%;background:var(--brand-grad)"></div>
        </div>
        <div style="font-size:0.78rem;opacity:0.8">Badges: ⚡ Express Hopper · 🍛 Biryani Lover</div>
    </div>

    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <strong>🎁 Bonus Scratch Card</strong>
            <span class="status-chip status-PLACED">1 Ready</span>
        </div>
        <div id="scratchRevealBox" onclick="revealScratchReward(this)" style="cursor:pointer;padding:16px;border-radius:14px;background:repeating-linear-gradient(45deg,#FF5200,#FC8019 10px,#F59E0B 10px,#F59E0B 20px);color:#FFF;text-align:center;font-weight:800">
            ✨ Tap to Scratch &amp; Reveal Code
        </div>
        <div class="muted" style="font-size:0.76rem;margin-top:8px">Invite Friends: <strong>CRAVE-REF-2026</strong> <button type="button" style="border:none;background:none;color:var(--brand);font-weight:800;cursor:pointer" onclick="navigator.clipboard&&navigator.clipboard.writeText('CRAVE-REF-2026');showToast('Referral code copied!','success')">Copy</button></div>
    </div>

    <div class="card card-pad">
        <strong style="display:block;margin-bottom:10px">🔔 Notification Preferences</strong>
        <div style="display:flex;flex-direction:column;gap:8px;font-size:0.84rem">
            <label class="ck-switch"><input type="checkbox" checked onchange="showToast('Live order alerts updated','success')"><span class="ck-switch-track"><span class="ck-switch-thumb"></span></span> Live GPS &amp; Order Alerts</label>
            <label class="ck-switch"><input type="checkbox" checked onchange="showToast('Offer notifications updated','success')"><span class="ck-switch-track"><span class="ck-switch-thumb"></span></span> Weekend Drops &amp; Coupons</label>
        </div>
    </div>
</div>
<script>
function revealScratchReward(el) {
    if (el.dataset.done) return;
    el.dataset.done = '1';
    el.style.background = 'var(--green-soft)';
    el.style.color = 'var(--green-dark)';
    el.innerHTML = '🎉 Unlocked: <strong>CRAVE100</strong> (Flat ₹100 Off)';
    if (typeof launchOrderConfetti === 'function') launchOrderConfetti();
    showToast('Bonus coupon CRAVE100 unlocked!', 'success');
}
</script>

<div class="grid-2" style="align-items:start">
    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
            <h3>Account Information</h3>
            <span class="status-chip status-CONFIRMED"><%= ValidationUtil.escapeHtml(user.getRole()) %></span>
        </div>
        <form action="<%= ctx %>/profile" method="post">
            <input type="hidden" name="action" value="updateProfile">
            <div class="form-group">
                <label class="form-label">Full Name</label>
                <input type="text" name="fullName" class="input" value="<%= ValidationUtil.escapeHtml(user.getFullName()) %>" required>
            </div>
            <div class="form-group">
                <label class="form-label">Email Address</label>
                <input type="email" class="input" value="<%= ValidationUtil.escapeHtml(user.getEmail()) %>" disabled>
            </div>
            <div class="form-group">
                <label class="form-label">Phone Number</label>
                <input type="text" name="phone" class="input" value="<%= ValidationUtil.escapeHtml(user.getPhone()) %>" required>
            </div>
            <button type="submit" class="btn btn-primary">Save Profile</button>
        </form>
    </div>

    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px">
            <h3 style="margin:0">Add New Delivery Address</h3>
            <button type="button" class="btn btn-primary btn-sm" onclick="detectProfileGps()">📡 Use Current Location (GPS)</button>
        </div>
        <div style="border:1px solid var(--border);border-radius:12px;overflow:hidden;margin-bottom:14px">
            <div id="profileAddrMap" style="height:185px;width:100%"></div>
            <div style="padding:7px 12px;background:var(--canvas);font-size:0.78rem;display:flex;justify-content:space-between;align-items:center">
                <span class="muted">📍 Drag pin to auto-fill address details</span>
                <span id="profPinLabel" style="font-weight:700">12.9166, 77.6101</span>
            </div>
        </div>
        <form action="<%= ctx %>/profile" method="post">
            <input type="hidden" name="action" value="addAddress">
            <input type="hidden" name="lat" id="profLatInput" value="12.9166">
            <input type="hidden" name="lng" id="profLngInput" value="77.6101">
            <div class="grid-2" style="gap:10px">
                <div class="form-group">
                    <label class="form-label">Label</label>
                    <select name="label" class="select">
                        <option value="Home">Home</option>
                        <option value="Work">Work</option>
                        <option value="Other">Other</option>
                    </select>
                </div>
                <div class="form-group">
                    <label class="form-label">Postal Code</label>
                    <input type="text" name="postalCode" id="profPostalInput" class="input" placeholder="560038" required>
                </div>
            </div>
            <div class="form-group">
                <label class="form-label">Street / Flat / Building</label>
                <input type="text" name="streetAddress" id="profStreetInput" class="input" placeholder="Flat 402, Skyview Residency" required>
            </div>
            <div class="form-group">
                <label class="form-label">Landmark (optional)</label>
                <input type="text" name="landmark" id="profLandmarkInput" class="input" placeholder="Near Indiranagar Metro">
            </div>
            <div class="grid-2" style="gap:10px">
                <div class="form-group">
                    <label class="form-label">City</label>
                    <input type="text" name="city" id="profCityInput" class="input" value="Bengaluru" required>
                </div>
                <div class="form-group">
                    <label class="form-label">State</label>
                    <input type="text" name="state" id="profStateInput" class="input" value="Karnataka" required>
                </div>
            </div>
            <label style="display:flex;align-items:center;gap:8px;margin-bottom:16px;font-size:0.9rem;font-weight:600">
                <input type="checkbox" name="isDefault" checked> Set as default delivery address
            </label>
            <button type="submit" class="btn btn-dark">Save Address</button>
        </form>
    </div>
</div>

<h2 style="font-size:1.35rem;margin:28px 0 14px">Saved Addresses</h2>
<div class="grid-3">
    <% if (addresses != null && !addresses.isEmpty()) {
        for (Address a : addresses) { %>
        <div class="card card-pad">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                <strong><%= ValidationUtil.escapeHtml(a.getLabel()) %></strong>
                <% if (a.isDefaultAddress()) { %>
                    <span class="status-chip status-DELIVERED">Default</span>
                <% } %>
            </div>
            <p class="muted" style="margin:0 0 8px"><%= ValidationUtil.escapeHtml(a.getFormattedAddress()) %></p>
            <% if (a.getLat() != null && a.getLng() != null) { %>
                <div style="font-size:0.74rem;color:var(--brand);font-weight:700;margin-bottom:12px">📍 Pinned (<%= String.format(java.util.Locale.US, "%.4f, %.4f", a.getLat(), a.getLng()) %>)</div>
            <% } %>
            <div style="display:flex;gap:8px">
                <% if (!a.isDefaultAddress()) { %>
                <form action="<%= ctx %>/profile" method="post">
                    <input type="hidden" name="action" value="setDefault">
                    <input type="hidden" name="addressId" value="<%= a.getAddressId() %>">
                    <button type="submit" class="btn btn-outline btn-sm">Make Default</button>
                </form>
                <% } %>
                <form action="<%= ctx %>/profile" method="post">
                    <input type="hidden" name="action" value="deleteAddress">
                    <input type="hidden" name="addressId" value="<%= a.getAddressId() %>">
                    <button type="submit" class="btn btn-danger btn-sm">Delete</button>
                </form>
            </div>
        </div>
    <%  }
    } else { %>
        <div class="card card-pad muted">No saved addresses yet. Add one above to speed up checkout!</div>
    <% } %>
</div>

<%
    List<Map<String, Object>> loginHistory = (List<Map<String, Object>>) request.getAttribute("loginHistory");
%>
<div class="card card-pad" style="margin-top:24px">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px">
        <div>
            <h3 style="margin:0">🛡️ Account Security &amp; Login History</h3>
            <div class="muted" style="font-size:0.82rem">Referral Code: <strong><%= user.getReferralCode() != null ? ValidationUtil.escapeHtml(user.getReferralCode()) : ("CK" + user.getUserId()) %></strong> · CraveClub XP: <strong><%= user.getXpPoints() %> XP</strong></div>
        </div>
        <form action="<%= ctx %>/profile" method="post" style="margin:0">
            <input type="hidden" name="action" value="logoutAll">
            <button type="submit" class="btn btn-danger btn-sm">Sign Out From All Devices</button>
        </form>
    </div>
    <% if (loginHistory != null && !loginHistory.isEmpty()) { %>
    <table class="data-table">
        <thead><tr><th>Method</th><th>IP</th><th>Status</th><th>Time</th></tr></thead>
        <tbody>
            <% for (Map<String, Object> lh : loginHistory) { %>
            <tr>
                <td><strong><%= ValidationUtil.escapeHtml(String.valueOf(lh.get("method"))) %></strong></td>
                <td><%= ValidationUtil.escapeHtml(String.valueOf(lh.get("ip"))) %></td>
                <td><span class="status-chip <%= Boolean.TRUE.equals(lh.get("success")) ? "status-DELIVERED" : "status-CANCELLED" %>"><%= Boolean.TRUE.equals(lh.get("success")) ? "SUCCESS" : "FAILED" %></span></td>
                <td class="muted"><%= lh.get("at") %></td>
            </tr>
            <% } %>
        </tbody>
    </table>
    <% } else { %>
        <div class="muted" style="font-size:0.84rem">Recent sign-in events will appear here automatically.</div>
    <% } %>
</div>

<script>
var profPinPicker = null;
function detectProfileGps() {
    var lbl = document.getElementById('profPinLabel');
    if (!navigator.geolocation) {
        showToast('Geolocation is not supported on this device.', 'error');
        return;
    }
    if (lbl) lbl.textContent = 'Locating GPS...';
    navigator.geolocation.getCurrentPosition(function (pos) {
        var lat = Number(pos.coords.latitude).toFixed(6);
        var lng = Number(pos.coords.longitude).toFixed(6);
        document.getElementById('profLatInput').value = lat;
        document.getElementById('profLngInput').value = lng;
        if (lbl) lbl.textContent = lat + ', ' + lng;
        if (profPinPicker) profPinPicker.setPoint(lat, lng);
        if (window.MapService) {
            window.MapService.reverseGeocode('<%= ctx %>', lat, lng).then(function (info) {
                if (info.line1) document.getElementById('profStreetInput').value = info.line1;
                if (info.area) document.getElementById('profLandmarkInput').value = info.area;
                if (info.city) document.getElementById('profCityInput').value = info.city;
                if (info.state) document.getElementById('profStateInput').value = info.state;
                if (info.pincode) document.getElementById('profPostalInput').value = info.pincode;
            });
        }
        showToast('Pinned your current GPS location!', 'success');
    }, function () {
        if (lbl) lbl.textContent = 'GPS permission denied';
        showToast('Please enable device Location permission.', 'error');
    }, { enableHighAccuracy: true, maximumAge: 0, timeout: 12000 });
}
document.addEventListener('DOMContentLoaded', function () {
    if (!window.MapService || !document.getElementById('profileAddrMap')) return;
    profPinPicker = window.MapService.initPinPicker('profileAddrMap', {
        lat: 12.9166,
        lng: 77.6101,
        zoom: 14,
        onChange: function (lat, lng) {
            document.getElementById('profLatInput').value = lat;
            document.getElementById('profLngInput').value = lng;
            document.getElementById('profPinLabel').textContent = lat + ', ' + lng;
            window.MapService.reverseGeocode('<%= ctx %>', lat, lng).then(function (info) {
                if (info.line1) document.getElementById('profStreetInput').value = info.line1;
                if (info.area) document.getElementById('profLandmarkInput').value = info.area;
                if (info.city) document.getElementById('profCityInput').value = info.city;
                if (info.state) document.getElementById('profStateInput').value = info.state;
                if (info.pincode) document.getElementById('profPostalInput').value = info.pincode;
            });
        }
    });
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
