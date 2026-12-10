<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    request.setAttribute("pageTitle", "Sign Up — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div class="auth-split">
    <div class="auth-visual">
        <img class="auth-visual-photo" src="https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=900&q=80" alt="Artisan Pizza">
        <div class="auth-brand-float">
            <img src="<%= ctx %>/images/logo.svg?v=20261210a" alt="CraveKart" style="width:26px;height:26px;border-radius:7px">
            <span>Crave<span style="color:#FF8A4C">Kart</span></span>
        </div>
        <div class="auth-visual-content">
            <h2>Join CraveKart.</h2>
            <p>"Good mood sponsored by hot cheese pull." · Code CRAVE100</p>
        </div>
    </div>

    <div class="auth-form-pane">
        <div style="margin-bottom:16px">
            <h1 style="font-size:1.65rem;font-weight:800;margin-bottom:4px">Sign up</h1>
            <p class="muted" style="margin:0;font-size:0.86rem">
                or <a href="<%= ctx %>/login" style="color:var(--brand);font-weight:700">login to your account</a>
            </p>
        </div>

        <form action="<%= ctx %>/register" method="post">
            <div class="form-group" style="margin-bottom:12px">
                <select name="role" id="roleSelect" class="select" onchange="toggleRoleFields()">
                    <option value="CUSTOMER">Customer — Order Food</option>
                    <option value="DELIVERY_PARTNER">Delivery Partner — Deliver Orders</option>
                    <option value="RESTAURANT_OWNER">Restaurant / Hotel Owner — Partner With Us</option>
                </select>
            </div>
            <div class="fl-field">
                <input type="text" name="fullName" id="regName" class="fl-input" placeholder=" " required>
                <label class="fl-label" for="regName">Full Name</label>
            </div>
            <div class="grid-2" style="gap:10px">
                <div class="fl-field">
                    <input type="email" name="email" id="regEmail" class="fl-input" placeholder=" " required>
                    <label class="fl-label" for="regEmail">Email</label>
                </div>
                <div class="fl-field">
                    <input type="text" name="phone" id="regPhone" class="fl-input" placeholder=" " required>
                    <label class="fl-label" for="regPhone">Phone (+91...)</label>
                </div>
            </div>
            <div class="fl-field">
                <div class="auth-input-wrap">
                    <input type="password" name="password" id="regPassword" class="fl-input" minlength="6" placeholder=" " required oninput="updatePasswordStrength(this.value, document.getElementById('regPwBar'), document.getElementById('regPwLabel'))">
                    <label class="fl-label" for="regPassword">Password (min 6 chars)</label>
                    <button type="button" class="auth-pw-toggle" onclick="var p=document.getElementById('regPassword');p.type=p.type==='password'?'text':'password';this.textContent=p.type==='text'?'Hide':'Show';">Show</button>
                </div>
                <div class="pw-meter"><div class="pw-meter-bar" id="regPwBar"></div></div>
                <div id="regPwLabel" style="font-size:0.74rem;font-weight:700;margin-top:4px"></div>
            </div>

            <div id="riderFields" style="display:none;padding:12px;background:var(--canvas);border-radius:12px;border:1px solid var(--border);margin-bottom:12px">
                <div class="grid-2" style="gap:8px">
                    <input type="text" name="vehicleType" class="input" placeholder="Vehicle (e.g. Scooter)">
                    <input type="text" name="vehicleNumber" class="input" placeholder="KA-01-EV-1234">
                    <input type="text" name="licenseNumber" class="input" placeholder="License No">
                    <input type="text" name="city" id="riderCity" class="input" value="Bengaluru">
                </div>
            </div>

            <div id="partnerFields" style="display:none;padding:12px;background:var(--canvas);border-radius:12px;border:1px solid var(--border);margin-bottom:12px">
                <div style="font-size:0.78rem;font-weight:700;margin-bottom:8px;color:var(--brand)">🍳 Restaurant / Hotel Details (Admin approves before going live)</div>
                <div class="grid-2" style="gap:8px;margin-bottom:8px">
                    <input type="text" name="restaurantName" class="input" placeholder="Restaurant / Hotel Name">
                    <input type="text" name="cuisineType" class="input" placeholder="Cuisines (e.g. North Indian, Biryani)">
                    <input type="text" name="fssaiNo" class="input" placeholder="FSSAI No (optional)">
                    <input type="text" name="partnerCity" class="input" value="Bengaluru" placeholder="City">
                </div>
                <input type="text" name="address" class="input" placeholder="Kitchen Street Address" style="margin-bottom:8px">
                <label style="display:flex;gap:8px;align-items:center;font-size:0.82rem">
                    <input type="checkbox" name="isPureVeg" value="true"> 🟢 100% Pure Vegetarian Kitchen
                </label>
            </div>

            <button type="submit" class="btn btn-primary" style="width:100%;padding:12px 18px;font-size:0.94rem">Continue →</button>
        </form>
    </div>
</div>

<!-- Animated Left-to-Right Order -> Delivery Scooter -> Happy Handshake Strip -->
<div class="delivery-road-strip" aria-hidden="true">
    <span class="road-point road-point-order">📱 Ordered!</span>
    <div class="road-dashes"></div>
    <div class="road-scooter-runner">
        <span class="road-scooter-tag">CraveKart</span>
        <span class="road-breeze">💨</span>
        <span class="road-scooter-flip">🛵</span>
    </div>
    <span class="road-point road-point-happy">
        <span class="road-happy-waiting">🏠 On the way...</span>
        <span class="road-happy-handshake">🤝 Delivered! 😊</span>
    </span>
</div>

<script>
function toggleRoleFields() {
    var role = document.getElementById('roleSelect').value;
    document.getElementById('riderFields').style.display = (role === 'DELIVERY_PARTNER') ? 'block' : 'none';
    document.getElementById('partnerFields').style.display = (role === 'RESTAURANT_OWNER') ? 'block' : 'none';
}
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
