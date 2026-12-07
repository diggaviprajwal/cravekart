<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.util.AppConfig, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Sign In — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    String nextParam = request.getParameter("next");
    String ctx = request.getContextPath();
    boolean devMode = AppConfig.isDevMode();
    boolean googleReady = AppConfig.isGoogleOAuthConfigured();
    boolean partnerPortal = Boolean.TRUE.equals(request.getAttribute("partnerPortal"));
    boolean admin2faPending = Boolean.TRUE.equals(request.getAttribute("admin2faPending"));
    String admin2faEmail = (String) request.getAttribute("admin2faEmail");
    String dev2faOtp = (String) request.getAttribute("dev2faOtp");
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<style>
@keyframes ckOrbitSpin {
    from { transform: rotate(0deg); }
    to { transform: rotate(360deg); }
}
@keyframes ckFloatSoft {
    0%, 100% { transform: translateY(0px); }
    50% { transform: translateY(-7px); }
}
.ck-editorial-login {
    position: relative;
    display: grid;
    grid-template-columns: 1.08fr 0.92fr;
    gap: clamp(28px, 5vw, 64px);
    align-items: center;
    padding: clamp(18px, 3vw, 40px) 0 28px;
    min-height: calc(100vh - 200px);
}
@media (max-width: 900px) {
    .ck-editorial-login {
        grid-template-columns: 1fr;
        gap: 28px;
        padding: 10px 0 20px;
    }
}
/* Left Open Sculptural Stage (Zero outer box) */
.ck-showcase {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 20px;
}
.ck-eyebrow {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    font-size: 0.78rem;
    font-weight: 800;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: #EA580C;
}
.ck-eyebrow-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #22C55E;
    box-shadow: 0 0 0 4px rgba(34, 197, 94, 0.22);
}
.ck-display-title {
    font-size: clamp(2.2rem, 4.2vw, 3.35rem);
    font-weight: 900;
    line-height: 1.04;
    letter-spacing: -0.04em;
    color: #1A120E;
    margin: 0;
}
.ck-display-accent {
    display: block;
    background: linear-gradient(120deg, #FF5200 0%, #F59E0B 100%);
    -webkit-background-clip: text;
    background-clip: text;
    color: transparent;
}
.ck-display-sub {
    font-size: 1rem;
    line-height: 1.55;
    color: #6B5B53;
    max-width: 440px;
    margin: 0;
}
/* Sculptural Circular Dish Composition */
.ck-orbit-stage {
    position: relative;
    width: clamp(250px, 28vw, 330px);
    height: clamp(250px, 28vw, 330px);
    margin: 6px 0;
    display: grid;
    place-items: center;
}
.ck-orbit-glow {
    position: absolute;
    inset: -14px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(255, 82, 0, 0.22) 0%, rgba(245, 158, 11, 0.08) 48%, transparent 72%);
    filter: blur(8px);
}
.ck-orbit-ring {
    position: absolute;
    inset: 0;
    border-radius: 50%;
    border: 1.5px dashed rgba(255, 82, 0, 0.34);
    animation: ckOrbitSpin 32s linear infinite;
}
.ck-plate-wrap {
    position: relative;
    width: 82%;
    height: 82%;
    border-radius: 50%;
    overflow: hidden;
    box-shadow: 0 28px 56px rgba(26, 18, 14, 0.22), 0 0 0 8px rgba(255, 255, 255, 0.9);
}
.ck-plate-wrap img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform 0.7s ease;
}
.ck-orbit-stage:hover .ck-plate-wrap img { transform: scale(1.06); }
.ck-float-tag {
    position: absolute;
    z-index: 3;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 8px 14px;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.94);
    backdrop-filter: blur(12px);
    box-shadow: 0 12px 28px rgba(26, 18, 14, 0.12);
    font-size: 0.78rem;
    font-weight: 700;
    color: #1A120E;
    white-space: nowrap;
    animation: ckFloatSoft 4.2s ease-in-out infinite;
}
.ck-float-tag--top { top: 14px; right: -22px; }
.ck-float-tag--bot { bottom: 18px; left: -14px; animation-delay: 1.4s; }
@media (max-width: 900px) {
    .ck-showcase { align-items: center; text-align: center; }
    .ck-orbit-stage { width: 220px; height: 220px; }
    .ck-float-tag--top { right: -10px; }
    .ck-float-tag--bot { left: -10px; }
}
.ck-inline-links {
    display: flex;
    align-items: center;
    gap: 18px;
    flex-wrap: wrap;
    font-size: 0.86rem;
    font-weight: 700;
}
@media (max-width: 900px) { .ck-inline-links { justify-content: center; } }
.ck-inline-links a {
    color: #1A120E;
    text-decoration: none;
    padding-bottom: 2px;
    border-bottom: 1.5px solid rgba(255, 82, 0, 0.35);
    transition: color 0.18s ease, border-color 0.18s ease;
}
.ck-inline-links a:hover {
    color: #FF5200;
    border-bottom-color: #FF5200;
}

/* Right Fluid Form Surface */
.ck-signin-surface {
    width: 100%;
    max-width: 440px;
    justify-self: end;
    background: rgba(255, 255, 255, 0.96);
    border-radius: 28px;
    padding: clamp(24px, 3vw, 34px);
    box-shadow: 0 24px 64px rgba(26, 18, 14, 0.08), 0 2px 10px rgba(26, 18, 14, 0.04);
    border: 1px solid rgba(26, 18, 14, 0.06);
}
@media (max-width: 900px) { .ck-signin-surface { justify-self: center; } }
.ck-signin-head {
    margin-bottom: 20px;
}
.ck-signin-head h1 {
    font-size: 1.7rem;
    font-weight: 800;
    letter-spacing: -0.03em;
    margin: 0 0 4px;
    color: #1A120E;
}
.ck-signin-head p {
    margin: 0;
    font-size: 0.86rem;
    color: #7C6A60;
}
.ck-pill-switch {
    display: grid;
    grid-template-columns: 1fr 1fr;
    background: #F4EFEA;
    padding: 4px;
    border-radius: 999px;
    margin-bottom: 20px;
}
.ck-pill-switch .view-toggle-btn {
    border-radius: 999px;
    padding: 9px 14px;
    font-size: 0.84rem;
    font-weight: 700;
    border: none;
    background: transparent;
    color: #6B5B53;
    transition: all 0.2s ease;
}
.ck-pill-switch .view-toggle-btn.active {
    background: #FFFFFF;
    color: #1A120E;
    box-shadow: 0 3px 10px rgba(26, 18, 14, 0.08);
}
.ck-signin-surface .fl-input {
    border-radius: 14px;
    border: 1.5px solid #EAE0D8;
    background: #FCF9F6;
    transition: border-color 0.18s ease, background 0.18s ease, box-shadow 0.18s ease;
}
.ck-signin-surface .fl-input:focus {
    background: #FFFFFF;
    border-color: #FF5200;
    box-shadow: 0 0 0 4px rgba(255, 82, 0, 0.1);
}
.ck-submit-pill {
    width: 100%;
    padding: 13px 20px;
    border-radius: 999px;
    font-size: 0.94rem;
    font-weight: 800;
    box-shadow: 0 12px 24px rgba(255, 82, 0, 0.24);
    transition: transform 0.16s ease, box-shadow 0.16s ease;
}
.ck-submit-pill:hover {
    transform: translateY(-1px);
    box-shadow: 0 14px 28px rgba(255, 82, 0, 0.3);
}
.ck-hairline-or {
    display: flex;
    align-items: center;
    gap: 12px;
    margin: 18px 0 14px;
    color: #9C8B82;
    font-size: 0.76rem;
    font-weight: 600;
}
.ck-hairline-or::before, .ck-hairline-or::after {
    content: '';
    flex: 1;
    height: 1px;
    background: #EFE7E0;
}
.ck-google-pill {
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10px;
    padding: 11px 18px;
    border-radius: 999px;
    background: #FFFFFF;
    border: 1.5px solid #E5DBD2;
    color: #1A120E;
    font-size: 0.89rem;
    font-weight: 700;
    text-decoration: none;
    transition: all 0.18s ease;
}
.ck-google-pill:hover {
    border-color: #C7B9AE;
    background: #FAF7F4;
}
.ck-demo-strip {
    margin-top: 18px;
    padding-top: 14px;
    border-top: 1px solid #F2EAE3;
    display: flex;
    flex-direction: column;
    gap: 8px;
}
.ck-demo-pills {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
}
.ck-demo-pill {
    border: 1px solid #EAE0D8;
    background: #FAF6F2;
    color: #3D2E27;
    padding: 6px 11px;
    border-radius: 999px;
    font-size: 0.76rem;
    font-weight: 700;
    cursor: pointer;
    transition: all 0.16s ease;
}
.ck-demo-pill:hover, .ck-demo-pill.active {
    background: #FF5200;
    border-color: #FF5200;
    color: #FFFFFF;
    transform: translateY(-1px);
}
.ck-signin-surface .otp-digit {
    border-radius: 14px;
    border: 1.5px solid #E5DBD2;
    background: #FCF9F6;
    font-weight: 800;
    font-size: 1.15rem;
    height: 48px;
}
.ck-signin-surface .otp-digit:focus {
    background: #FFFFFF;
    border-color: #FF5200;
    box-shadow: 0 0 0 4px rgba(255, 82, 0, 0.12);
}
</style>

<div class="ck-editorial-login">
    <!-- Left Open Sculptural Editorial Showcase (No boxy containers) -->
    <div class="ck-showcase">
        <span class="ck-eyebrow">
            <span class="ck-eyebrow-dot"></span>
            <span><%= partnerPortal ? "Partner & Rider Network" : "Live Kitchens · 4 Cities" %></span>
        </span>

        <h2 class="ck-display-title">
            <span id="authTaglineRotator"><%= partnerPortal ? "Kitchens, Riders & Ops." : "Hot plates." %></span>
            <span class="ck-display-accent"><%= partnerPortal ? "Synchronized live." : "Zero wait." %></span>
        </h2>

        <p class="ck-display-sub">
            <%= partnerPortal
                ? "Manage live orders, stream delivery GPS over WebSockets, or verify new restaurant partners in real time."
                : "Craving biryani, wood-fired pizza, or artisanal desserts? Order in seconds and watch your rider live on the map." %>
        </p>

        <div class="ck-orbit-stage" aria-hidden="true">
            <div class="ck-orbit-glow"></div>
            <div class="ck-orbit-ring"></div>
            <div class="ck-plate-wrap">
                <img src="https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=900&q=80" alt="Signature Dish">
            </div>
            <div class="ck-float-tag ck-float-tag--top">
                <span>🛵</span> <span>22 min · Live GPS</span>
            </div>
            <div class="ck-float-tag ck-float-tag--bot">
                <span>🏷️</span> <span>Code <strong>CRAVE100</strong> · ₹100 off</span>
            </div>
        </div>

        <div class="ck-inline-links">
            <a href="<%= ctx %>/register">Create account →</a>
            <a href="<%= ctx %>/partner-with-us">Partner your kitchen</a>
            <a href="<%= ctx %>/ride-with-us">Ride &amp; earn</a>
        </div>
    </div>

    <!-- Right Clean Floating Sign-In Surface -->
    <div class="ck-signin-surface">
        <div class="ck-signin-head">
            <h1><%= partnerPortal ? "Partner Sign In" : "Welcome back" %></h1>
            <p><%= partnerPortal ? "Access Kitchen Kanban, Delivery Hub, or Admin HQ" : "Sign in with OTP, password, or Google" %></p>
        </div>

        <% if (admin2faPending) { %>
        <div style="padding:14px;border-radius:16px;background:#FFF7ED;border:1px solid #FDBA74;margin-bottom:16px">
            <strong style="display:block;margin-bottom:4px">🛡️ Admin 2-Factor Verification</strong>
            <p class="muted" style="font-size:0.82rem;margin:0 0 10px">
                Enter the 6-digit security code sent to <strong><%= ValidationUtil.escapeHtml(admin2faEmail) %></strong>.
            </p>
            <% if (devMode && dev2faOtp != null && !dev2faOtp.isEmpty()) { %>
                <div class="alert alert-success" style="font-size:0.8rem;margin-bottom:10px">🛠️ Dev Mode 2FA Code: <strong><%= ValidationUtil.escapeHtml(dev2faOtp) %></strong></div>
            <% } %>
            <form action="<%= ctx %>/login" method="post">
                <input type="hidden" name="action" value="verifyAdmin2fa">
                <div class="fl-field">
                    <input type="text" name="otp" id="admin2faInput" class="fl-input" maxlength="6" inputmode="numeric" pattern="\d{6}" placeholder=" " autocomplete="one-time-code" required>
                    <label class="fl-label" for="admin2faInput">6-Digit Admin 2FA Code</label>
                </div>
                <button type="submit" class="btn btn-primary ck-submit-pill">Verify Admin 2FA →</button>
            </form>
        </div>
        <% } %>

        <!-- Sliding Pill Switcher -->
        <div class="view-toggle-group ck-pill-switch">
            <button type="button" id="tabBtnOtp" class="view-toggle-btn active" onclick="switchAuthTab('otp')">📱 Quick OTP</button>
            <button type="button" id="tabBtnPw" class="view-toggle-btn" onclick="switchAuthTab('password')">🔑 Password</button>
        </div>

        <!-- TAB 1: Real Smart OTP Flow -->
        <div id="authOtpPanel">
            <div id="otpStep1">
                <div class="fl-field">
                    <input type="text" id="otpIdentifier" class="fl-input" placeholder=" " autocomplete="username">
                    <label class="fl-label" for="otpIdentifier">10-digit Mobile (+91) or Gmail / Email</label>
                </div>
                <button type="button" id="sendOtpBtn" class="btn btn-primary ck-submit-pill" onclick="requestRealOtp()">
                    Send 6-Digit Verification OTP →
                </button>
                <div id="otpStep1Error" class="muted" style="font-size:0.78rem;color:#DC2626;margin-top:8px;display:none"></div>
            </div>

            <div id="otpStep2" style="display:none">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                    <span class="muted" style="font-size:0.82rem" id="otpSentToText">Enter 6-digit OTP</span>
                    <button type="button" style="background:none;border:none;color:var(--brand);font-weight:700;font-size:0.78rem;cursor:pointer" onclick="resetOtpStep()">Change</button>
                </div>
                <div id="otpNewNameWrap" class="fl-field" style="display:none;margin-bottom:10px">
                    <input type="text" id="otpNewName" class="fl-input" placeholder=" " autocomplete="name">
                    <label class="fl-label" for="otpNewName">Your Full Name (First-time signup)</label>
                </div>
                <div class="otp-box-row" style="grid-template-columns:repeat(6, 1fr);gap:8px;max-width:340px" id="otpGrid">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" autocomplete="one-time-code" aria-label="Digit 1">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 2">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 3">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 4">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 5">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 6">
                </div>
                <div id="otpStatusLine" class="muted" style="font-size:0.78rem;margin:6px 0 10px"></div>
                <button type="button" id="verifyOtpBtn" class="btn btn-primary ck-submit-pill" onclick="verifyRealOtp()">
                    Verify &amp; Continue ✓
                </button>
                <div style="text-align:center;margin-top:8px">
                    <button type="button" id="resendOtpBtn" class="btn btn-outline btn-sm" disabled onclick="requestRealOtp()">Resend OTP (30s)</button>
                </div>
            </div>
        </div>

        <!-- TAB 2: Password Sign-In -->
        <form action="<%= ctx %>/login" method="post" id="loginForm" style="display:none">
            <% if (nextParam != null && !nextParam.isBlank()) { %>
                <input type="hidden" name="next" value="<%= ValidationUtil.escapeHtml(nextParam) %>">
            <% } %>
            <div class="fl-field">
                <input type="text" name="email" id="loginEmail" class="fl-input" placeholder=" " autocomplete="username" required>
                <label class="fl-label" for="loginEmail">Email or Mobile (+91)</label>
            </div>
            <div class="fl-field">
                <div class="auth-input-wrap">
                    <input type="password" name="password" id="loginPassword" class="fl-input" placeholder=" " autocomplete="current-password" required>
                    <label class="fl-label" for="loginPassword">Password</label>
                    <button type="button" class="auth-pw-toggle" onclick="togglePasswordVis('loginPassword', this)">Show</button>
                </div>
            </div>
            <div style="display:flex;justify-content:flex-end;margin:-6px 0 14px">
                <a href="<%= ctx %>/forgot-password" style="color:var(--brand);font-size:0.78rem;font-weight:700">Forgot password?</a>
            </div>
            <button type="submit" class="btn btn-primary ck-submit-pill">
                Sign In →
            </button>
        </form>

        <div class="ck-hairline-or"><span>or</span></div>

        <!-- Real Google OAuth 2.0 + PKCE -->
        <div>
            <% if (googleReady) { %>
                <a href="<%= ctx %>/auth/google<%= nextParam != null && !nextParam.isBlank() ? ("?next=" + java.net.URLEncoder.encode(nextParam, "UTF-8")) : "" %>"
                   class="ck-google-pill">
                    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
                        <path fill="#EA4335" d="M12 5c1.6 0 3 .6 4.1 1.6l3.1-3.1C17.3 1.7 14.8 1 12 1 7.4 1 3.5 3.6 1.6 7.4l3.7 2.8C6.2 7.2 8.9 5 12 5z"/>
                        <path fill="#4285F4" d="M23.5 12.3c0-.8-.1-1.6-.2-2.3H12v4.5h6.5c-.3 1.5-1.1 2.8-2.4 3.6l3.7 2.9c2.2-2 3.7-5 3.7-8.7z"/>
                        <path fill="#FBBC05" d="M5.3 14.8c-.2-.8-.4-1.6-.4-2.5s.1-1.7.4-2.5L1.6 7C.6 9 0 11.2 0 13.5s.6 4.5 1.6 6.5l3.7-2.9z"/>
                        <path fill="#34A853" d="M12 24c3.2 0 6-1.1 8-3l-3.7-2.9c-1.1.7-2.5 1.2-4.3 1.2-3.1 0-5.8-2.1-6.7-5l-3.7 2.9C3.5 21.3 7.4 24 12 24z"/>
                    </svg>
                    <span>Continue with Google</span>
                </a>
            <% } else { %>
                <button type="button" disabled
                        title="Admin: add Google credentials (oauth.google.clientId / clientSecret)"
                        class="ck-google-pill"
                        style="opacity:0.55;cursor:not-allowed">
                    <span style="font-weight:900">G</span>
                    <span>Continue with Google (Admin Setup Needed)</span>
                </button>
                <div class="muted" style="font-size:0.72rem;text-align:center;margin-top:4px">
                    Admin: add <code>oauth.google.clientId</code> &amp; <code>clientSecret</code> (see <code>SETUP_REAL_SERVICES.md</code>).
                </div>
            <% } %>
        </div>

        <% if (devMode || AppConfig.isDemoQuickLoginEnabled()) { %>
        <div class="ck-demo-strip">
            <div style="display:flex;justify-content:space-between;align-items:center">
                <span class="muted" style="font-size:0.74rem;font-weight:700">⚡ Instant Demo Login</span>
                <span class="muted" style="font-size:0.7rem">pw: <code>demo123</code></span>
            </div>
            <div class="ck-demo-pills">
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('customer@cravewave.com', this)">🍽️ Customer</button>
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('owner@cravewave.com', this)">🍳 Kitchen</button>
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('rider@cravewave.com', this)">🛵 Rider</button>
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('admin@cravewave.com', this)">🛡️ Demo Admin</button>
            </div>
        </div>
        <% } %>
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
var otpTimer = null;
function switchAuthTab(tab) {
    var otpPanel = document.getElementById('authOtpPanel');
    var pwForm = document.getElementById('loginForm');
    document.getElementById('tabBtnOtp').classList.toggle('active', tab === 'otp');
    document.getElementById('tabBtnPw').classList.toggle('active', tab === 'password');
    otpPanel.style.display = tab === 'otp' ? 'block' : 'none';
    pwForm.style.display = tab === 'password' ? 'block' : 'none';
}
function togglePasswordVis(id, btn) {
    var inp = document.getElementById(id);
    if (!inp) return;
    var show = inp.type === 'password';
    inp.type = show ? 'text' : 'password';
    btn.textContent = show ? 'Hide' : 'Show';
}
function fillDemo(email, btn) {
    switchAuthTab('password');
    var form = document.getElementById('loginForm');
    document.getElementById('loginEmail').value = email;
    document.getElementById('loginPassword').value = 'demo123';
    if (window.CRAVEKART_CSRF && !form.querySelector('input[name="_csrf"]')) {
        var inp = document.createElement('input');
        inp.type = 'hidden';
        inp.name = '_csrf';
        inp.value = window.CRAVEKART_CSRF;
        form.appendChild(inp);
    }
    document.querySelectorAll('.auth-role-pill').forEach(function (el) { el.classList.remove('active'); });
    if (btn) btn.classList.add('active');
    form.submit();
}
function startResendCountdown(sec) {
    var btn = document.getElementById('resendOtpBtn');
    if (!btn) return;
    clearInterval(otpTimer);
    var rem = sec || 30;
    btn.disabled = true;
    btn.textContent = 'Resend OTP (' + rem + 's)';
    otpTimer = setInterval(function () {
        rem--;
        if (rem <= 0) {
            clearInterval(otpTimer);
            btn.disabled = false;
            btn.textContent = 'Resend OTP';
        } else {
            btn.textContent = 'Resend OTP (' + rem + 's)';
        }
    }, 1000);
}
function parseSafeJson(raw) {
    try { return JSON.parse(raw); } catch (e) { return null; }
}
function showOtpStep1Err(msg) {
    var errEl = document.getElementById('otpStep1Error');
    if (errEl) {
        errEl.textContent = msg || '';
        errEl.style.display = msg ? 'block' : 'none';
    }
}
function listenWebOtp() {
    if ('OTPCredential' in window && navigator.credentials) {
        var ac = new AbortController();
        setTimeout(function () { ac.abort(); }, 60000);
        navigator.credentials.get({ otp: { transport: ['sms'] }, signal: ac.signal })
            .then(function (cred) {
                if (cred && cred.code) {
                    var digits = String(cred.code).replace(/\D/g, '').slice(0, 6);
                    var boxes = document.querySelectorAll('.js-otp-box');
                    for (var i = 0; i < boxes.length; i++) boxes[i].value = digits[i] || '';
                    if (digits.length === 6) verifyRealOtp();
                }
            }).catch(function () {});
    }
}
function requestRealOtp(isAutoRetry) {
    var ident = (document.getElementById('otpIdentifier').value || '').trim();
    var btn = document.getElementById('sendOtpBtn');
    showOtpStep1Err('');
    if (!ident) { showToast('Enter a mobile number or email address.', 'error'); return; }
    btn.disabled = true;
    btn.textContent = 'Sending OTP...';
    fetch('<%= ctx %>/auth/send-otp', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/x-www-form-urlencoded',
            'Accept': 'application/json',
            'X-Requested-With': 'XMLHttpRequest',
            'X-CSRF-Token': window.CRAVEKART_CSRF || ''
        },
        body: 'action=sendOtp&identifier=' + encodeURIComponent(ident)
    }).then(function (r) {
        return r.text().then(function (raw) { return { status: r.status, raw: raw, d: parseSafeJson(raw) }; });
    }).then(function (res) {
        btn.disabled = false;
        btn.textContent = 'Send 6-Digit Verification OTP →';
        var d = res.d;
        if (d && d.freshCsrf && res.status === 403 && !isAutoRetry) {
            window.CRAVEKART_CSRF = d.freshCsrf;
            requestRealOtp(true);
            return;
        }
        if (!d) {
            var fallback = 'Server returned HTTP ' + res.status + ' while requesting OTP. Reload page and retry.';
            showOtpStep1Err(fallback);
            showToast(fallback, 'error');
            return;
        }
        if (!d.ok) {
            var errMsg = d.error || ('Could not send OTP (HTTP ' + res.status + ').');
            showOtpStep1Err(errMsg);
            showToast(errMsg, 'error');
            if (d.cooldownSeconds > 0) startResendCountdown(d.cooldownSeconds);
            return;
        }
        document.getElementById('otpStep1').style.display = 'none';
        document.getElementById('otpStep2').style.display = 'block';
        document.getElementById('otpSentToText').textContent = 'Code sent to ' + ident;
        document.getElementById('otpNewNameWrap').style.display = d.exists ? 'none' : 'block';
        var statusTxt = d.message || 'Check your messages for the 6-digit OTP.';
        if (d.devOtp) {
            statusTxt = '🛠️ Dev Mode OTP: ' + d.devOtp + ' (SMS/SMTP credentials not configured)';
            showToast('🛠️ Dev OTP: ' + d.devOtp, 'success');
        } else {
            showToast('OTP sent!', 'success');
        }
        document.getElementById('otpStatusLine').textContent = statusTxt;
        var firstBox = document.querySelector('.js-otp-box');
        if (firstBox) firstBox.focus();
        startResendCountdown(d.cooldownSeconds || 30);
        listenWebOtp();
    }).catch(function () {
        btn.disabled = false;
        btn.textContent = 'Send 6-Digit Verification OTP →';
        var msg = navigator.onLine === false
            ? 'You appear offline — reconnect to send OTP.'
            : 'Could not reach CraveKart server to send OTP — ensure Tomcat is running.';
        showOtpStep1Err(msg);
        showToast(msg, 'error');
    });
}
function resetOtpStep() {
    document.getElementById('otpStep2').style.display = 'none';
    document.getElementById('otpStep1').style.display = 'block';
    showOtpStep1Err('');
}
function getOtpString() {
    var out = '';
    document.querySelectorAll('.js-otp-box').forEach(function (b) { out += (b.value || '').trim(); });
    return out;
}
function verifyRealOtp(isAutoRetry) {
    var ident = (document.getElementById('otpIdentifier').value || '').trim();
    var otp = getOtpString();
    var fullName = (document.getElementById('otpNewName').value || '').trim();
    if (!/^\d{6}$/.test(otp)) {
        document.getElementById('otpGrid').animate([
            { transform: 'translateX(-6px)' }, { transform: 'translateX(6px)' }, { transform: 'translateX(0)' }
        ], { duration: 220 });
        showToast('Enter all 6 digits.', 'error');
        return;
    }
    var nextVal = '<%= nextParam != null ? ValidationUtil.escapeHtml(nextParam) : "" %>';
    fetch('<%= ctx %>/auth/verify-otp', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/x-www-form-urlencoded',
            'Accept': 'application/json',
            'X-Requested-With': 'XMLHttpRequest',
            'X-CSRF-Token': window.CRAVEKART_CSRF || ''
        },
        body: 'action=verifyOtp&identifier=' + encodeURIComponent(ident)
            + '&otp=' + encodeURIComponent(otp)
            + '&fullName=' + encodeURIComponent(fullName)
            + (nextVal ? '&next=' + encodeURIComponent(nextVal) : '')
    }).then(function (r) {
        return r.text().then(function (raw) { return { status: r.status, d: parseSafeJson(raw) }; });
    }).then(function (res) {
        var d = res.d;
        if (d && d.freshCsrf && res.status === 403 && !isAutoRetry) {
            window.CRAVEKART_CSRF = d.freshCsrf;
            verifyRealOtp(true);
            return;
        }
        if (!d) {
            showToast('Server returned HTTP ' + res.status + ' while verifying OTP. Reload page and retry.', 'error');
            return;
        }
        if (!d.ok) {
            showToast(d.error || ('OTP invalid (HTTP ' + res.status + ').'), 'error');
            document.getElementById('otpStatusLine').textContent = d.error || '';
            return;
        }
        window.location.href = d.redirectUrl || '<%= ctx %>/restaurants';
    }).catch(function () {
        showToast(navigator.onLine === false ? 'You are offline — reconnect to verify.' : 'Could not reach CraveKart server to verify OTP.', 'error');
    });
}

document.addEventListener('DOMContentLoaded', function () {
    var boxes = Array.prototype.slice.call(document.querySelectorAll('.js-otp-box'));
    boxes.forEach(function (box, idx) {
        box.addEventListener('input', function () {
            this.value = this.value.replace(/\D/g, '');
            if (this.value.length === 1 && idx < boxes.length - 1) boxes[idx + 1].focus();
            if (getOtpString().length === 6) verifyRealOtp();
        });
        box.addEventListener('keydown', function (e) {
            if (e.key === 'Backspace' && !this.value && idx > 0) boxes[idx - 1].focus();
        });
        box.addEventListener('paste', function (e) {
            var txt = (e.clipboardData || window.clipboardData).getData('text').replace(/\D/g, '').slice(0, 6);
            if (txt.length >= 2) {
                e.preventDefault();
                for (var k = 0; k < boxes.length; k++) boxes[k].value = txt[k] || '';
                if (txt.length === 6) verifyRealOtp();
            }
        });
    });

    // Rotating culinary headlines
    var lines = ['Hot plates.', 'Live GPS radar.', 'Crafted menus.'];
    var li = 0;
    setInterval(function () {
        var el = document.getElementById('authTaglineRotator');
        if (!el) return;
        li = (li + 1) % lines.length;
        el.textContent = lines[li];
    }, 3600);
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
