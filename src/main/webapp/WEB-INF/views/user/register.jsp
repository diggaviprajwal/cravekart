<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    request.setAttribute("pageTitle", "Sign Up — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<style>
.ck-signup-card {
    max-width: 470px;
    margin: 14px auto 22px;
    background: var(--surface, #FFFFFF);
    border-radius: 22px;
    border: 1px solid rgba(26, 18, 14, 0.08);
    box-shadow: 0 18px 46px -20px rgba(26, 18, 14, 0.14);
    padding: 24px 26px;
}
.ck-signup-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    margin-bottom: 14px;
}
.ck-signup-brand {
    display: flex;
    align-items: center;
    gap: 8px;
}
.ck-signup-brand img { width: 28px; height: 28px; border-radius: 8px; }
.ck-signup-brand span { font-family: 'Outfit', sans-serif; font-weight: 800; font-size: 1.15rem; color: var(--ink); }
.ck-signup-brand span em { font-style: normal; color: var(--brand); }
.ck-field-grp { margin-bottom: 10px; }
.ck-field-lbl { display: block; font-size: 0.74rem; font-weight: 700; color: var(--ink-2); margin-bottom: 4px; }
.ck-clean-input {
    width: 100%;
    padding: 9px 12px;
    border-radius: 10px;
    border: 1.5px solid var(--border);
    background: #FFF;
    font-family: inherit;
    font-size: 0.88rem;
    color: var(--ink);
    outline: none;
    transition: border-color 0.2s, box-shadow 0.2s;
}
.ck-clean-input:focus {
    border-color: var(--brand);
    box-shadow: 0 0 0 3px rgba(255, 82, 0, 0.12);
}
[data-theme="dark"] .ck-clean-input { background: var(--canvas); color: var(--ink); }
.ck-pw-wrap { position: relative; }
.ck-pw-wrap .ck-clean-input { padding-right: 54px; }
.ck-pw-btn {
    position: absolute;
    right: 10px;
    top: 50%;
    transform: translateY(-50%);
    border: none;
    background: none;
    font-size: 0.74rem;
    font-weight: 700;
    color: var(--brand);
    cursor: pointer;
}
@media (max-width: 680px) {
    .ck-signup-card { padding: 18px 16px; margin: 6px auto 16px; border-radius: 18px; }
}
</style>

<div class="ck-signup-card">
    <div class="ck-signup-head">
        <div>
            <div class="ck-signup-brand">
                <img src="<%= ctx %>/images/logo.svg?v=20261210a" alt="CraveKart">
                <span>Crave<em>Kart</em></span>
            </div>
            <h1 style="font-size:1.3rem;font-weight:800;margin:6px 0 2px">Create account</h1>
            <p class="muted" style="margin:0;font-size:0.8rem">
                Already have an account? <a href="<%= ctx %>/login" style="color:var(--brand);font-weight:700">Sign in</a>
            </p>
        </div>
    </div>

    <form action="<%= ctx %>/register" method="post">
        <div class="ck-field-grp">
            <label class="ck-field-lbl" for="roleSelect">Account Type</label>
            <select name="role" id="roleSelect" class="ck-clean-input" onchange="toggleRoleFields()">
                <option value="CUSTOMER">Customer — Order Food</option>
                <option value="DELIVERY_PARTNER">Delivery Partner — Deliver Orders</option>
                <option value="RESTAURANT_OWNER">Restaurant / Hotel Owner — Partner With Us</option>
            </select>
        </div>
        <div class="ck-field-grp">
            <label class="ck-field-lbl" for="regName">Full Name</label>
            <input type="text" name="fullName" id="regName" class="ck-clean-input" placeholder="Enter your full name" required>
        </div>
        <div class="grid-2" style="gap:10px">
            <div class="ck-field-grp">
                <label class="ck-field-lbl" for="regEmail">Email</label>
                <input type="email" name="email" id="regEmail" class="ck-clean-input" placeholder="you@example.com" required>
            </div>
            <div class="ck-field-grp">
                <label class="ck-field-lbl" for="regPhone">Mobile Number</label>
                <input type="text" name="phone" id="regPhone" class="ck-clean-input" placeholder="+91 9876543210" required>
            </div>
        </div>
        <div class="ck-field-grp">
            <label class="ck-field-lbl" for="regPassword">Password</label>
            <div class="ck-pw-wrap">
                <input type="password" name="password" id="regPassword" class="ck-clean-input" minlength="6" placeholder="Min 6 characters" required oninput="updatePasswordStrength(this.value, document.getElementById('regPwBar'), document.getElementById('regPwLabel'))">
                <button type="button" class="ck-pw-btn" onclick="var p=document.getElementById('regPassword');p.type=p.type==='password'?'text':'password';this.textContent=p.type==='text'?'Hide':'Show';">Show</button>
            </div>
            <div class="pw-meter" style="margin-top:6px"><div class="pw-meter-bar" id="regPwBar"></div></div>
            <div id="regPwLabel" style="font-size:0.72rem;font-weight:700;margin-top:3px"></div>
        </div>

        <div id="riderFields" style="display:none;padding:10px;background:var(--canvas);border-radius:12px;border:1px solid var(--border);margin-bottom:10px">
            <div class="grid-2" style="gap:8px">
                <input type="text" name="vehicleType" class="ck-clean-input" placeholder="Vehicle (e.g. Scooter)">
                <input type="text" name="vehicleNumber" class="ck-clean-input" placeholder="KA-01-EV-1234">
                <input type="text" name="licenseNumber" class="ck-clean-input" placeholder="License No">
                <input type="text" name="city" id="riderCity" class="ck-clean-input" value="Bengaluru">
            </div>
        </div>

        <div id="partnerFields" style="display:none;padding:10px;background:var(--canvas);border-radius:12px;border:1px solid var(--border);margin-bottom:10px">
            <div style="font-size:0.74rem;font-weight:700;margin-bottom:6px;color:var(--brand)">🍳 Restaurant Details (Admin approves before going live)</div>
            <div class="grid-2" style="gap:8px;margin-bottom:8px">
                <input type="text" name="restaurantName" class="ck-clean-input" placeholder="Restaurant / Hotel Name">
                <input type="text" name="cuisineType" class="ck-clean-input" placeholder="Cuisines (e.g. Biryani)">
                <input type="text" name="fssaiNo" class="ck-clean-input" placeholder="FSSAI No (optional)">
                <input type="text" name="partnerCity" class="ck-clean-input" value="Bengaluru" placeholder="City">
            </div>
            <input type="text" name="address" class="ck-clean-input" placeholder="Kitchen Street Address" style="margin-bottom:8px">
            <label style="display:flex;gap:8px;align-items:center;font-size:0.78rem">
                <input type="checkbox" name="isPureVeg" value="true"> 🟢 100% Pure Veg Kitchen
            </label>
        </div>

        <button type="submit" class="btn btn-primary" style="width:100%;padding:11px 16px;border-radius:10px;font-size:0.9rem;font-weight:800;margin-top:4px">Create Account →</button>
    </form>
</div>

<script>
function toggleRoleFields() {
    var role = document.getElementById('roleSelect').value;
    document.getElementById('riderFields').style.display = (role === 'DELIVERY_PARTNER') ? 'block' : 'none';
    document.getElementById('partnerFields').style.display = (role === 'RESTAURANT_OWNER') ? 'block' : 'none';
}
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
