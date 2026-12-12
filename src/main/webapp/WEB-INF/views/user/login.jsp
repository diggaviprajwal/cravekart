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
.ck-login-wrap {
    max-width: 900px;
    margin: 22px auto 34px;
    background: var(--surface, #FFFFFF);
    border-radius: 26px;
    border: 1px solid rgba(26, 18, 14, 0.08);
    box-shadow: 0 22px 54px -20px rgba(26, 18, 14, 0.14);
    display: grid;
    grid-template-columns: 1fr 1fr;
    overflow: hidden;
    align-items: stretch;
}
.ck-login-art {
    background: radial-gradient(circle at 50% 48%, #FFFBF5 0%, #FDF2E6 100%);
    padding: 28px 24px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    border-right: 1px solid rgba(26, 18, 14, 0.06);
}
.ck-login-art img {
    width: min(100%, 340px);
    aspect-ratio: 1 / 1;
    object-fit: cover;
    border-radius: 24px;
    box-shadow: 0 18px 38px -18px rgba(176, 72, 10, 0.28);
}
.ck-login-form-pane {
    padding: 32px 34px;
    display: flex;
    flex-direction: column;
    justify-content: center;
}
.ck-login-brand {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 16px;
}
.ck-login-brand img {
    width: 34px;
    height: 34px;
    border-radius: 9px;
}
.ck-login-brand span {
    font-family: 'Outfit', sans-serif;
    font-size: 1.35rem;
    font-weight: 800;
    color: var(--ink);
}
.ck-login-brand span em {
    font-style: normal;
    color: var(--brand);
}
.ck-login-sub {
    margin: 2px 0 18px;
    font-size: 0.85rem;
    color: var(--ink-muted);
}
.ck-pill-switch {
    display: grid;
    grid-template-columns: 1fr 1fr;
    width: 100%;
    padding: 3px;
    margin-bottom: 18px;
}
.ck-pill-switch .view-toggle-btn {
    padding: 8px 10px;
    justify-content: center;
    font-size: 0.82rem;
}
.ck-field-grp {
    margin-bottom: 14px;
}
.ck-field-lbl {
    display: block;
    font-size: 0.78rem;
    font-weight: 700;
    color: var(--ink-2);
    margin-bottom: 5px;
}
.ck-clean-input {
    width: 100%;
    padding: 11px 14px;
    border-radius: 12px;
    border: 1.5px solid var(--border);
    background: #FFF;
    font-family: inherit;
    font-size: 0.92rem;
    color: var(--ink);
    outline: none;
    transition: border-color 0.2s, box-shadow 0.2s;
}
.ck-clean-input:focus {
    border-color: var(--brand);
    box-shadow: 0 0 0 3px rgba(255, 82, 0, 0.12);
}
[data-theme="dark"] .ck-clean-input {
    background: var(--canvas);
    color: var(--ink);
}
.ck-pw-wrap {
    position: relative;
}
.ck-pw-wrap .ck-clean-input {
    padding-right: 60px;
}
.ck-pw-btn {
    position: absolute;
    right: 12px;
    top: 50%;
    transform: translateY(-50%);
    border: none;
    background: none;
    font-size: 0.76rem;
    font-weight: 700;
    color: var(--brand);
    cursor: pointer;
}
.ck-submit-btn {
    width: 100%;
    padding: 12px 18px;
    border-radius: 12px;
    font-size: 0.94rem;
    font-weight: 800;
}
.ck-or-line {
    display: flex;
    align-items: center;
    gap: 12px;
    margin: 16px 0;
    color: var(--ink-muted);
    font-size: 0.78rem;
    font-weight: 600;
}
.ck-or-line::before, .ck-or-line::after {
    content: "";
    flex: 1;
    height: 1px;
    background: var(--border);
}
.ck-google-btn {
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10px;
    padding: 11px 16px;
    border-radius: 12px;
    border: 1.5px solid var(--border);
    background: var(--surface);
    color: var(--ink);
    font-weight: 700;
    font-size: 0.88rem;
    cursor: pointer;
    transition: border-color 0.2s, background 0.2s;
}
.ck-google-btn:hover {
    border-color: var(--brand);
    background: var(--canvas);
}
.ck-login-foot {
    margin-top: 18px;
    padding-top: 14px;
    border-top: 1px solid var(--border);
    text-align: center;
    font-size: 0.82rem;
    color: var(--ink-muted);
}
.ck-login-foot a {
    color: var(--brand);
    font-weight: 700;
}
.ck-demo-strip {
    margin-top: 14px;
    padding-top: 12px;
    border-top: 1px dashed var(--border);
}
.ck-demo-pills {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-top: 6px;
}
.ck-demo-pill {
    border: 1px solid var(--border);
    background: var(--canvas);
    color: var(--ink-2);
    padding: 5px 10px;
    border-radius: 999px;
    font-size: 0.74rem;
    font-weight: 700;
    cursor: pointer;
}
.ck-demo-pill:hover, .ck-demo-pill.active {
    background: var(--brand);
    border-color: var(--brand);
    color: #FFF;
}
@media (max-width: 780px) {
    .ck-login-wrap {
        grid-template-columns: 1fr;
        margin: 8px auto 20px;
        border-radius: 20px;
    }
    .ck-login-art {
        padding: 16px;
        border-right: none;
        border-bottom: 1px solid var(--border);
    }
    .ck-login-art img {
        width: 150px;
        border-radius: 18px;
    }
    .ck-login-form-pane {
        padding: 22px 18px;
    }
}
</style>

<div class="ck-login-wrap">
    <!-- Left Minimal 3D Chef Frame -->
    <div class="ck-login-art">
        <img src="<%= ctx %>/images/login-chef.jpg" alt="CraveKart Gourmet Chef">
    </div>

    <!-- Right Clean Sign-In Card -->
    <div class="ck-login-form-pane">
        <div class="ck-login-brand">
            <img src="<%= ctx %>/images/logo.svg?v=20261210a" alt="CraveKart">
            <span>Crave<em>Kart</em></span>
        </div>

        <h1 style="font-size:1.35rem;margin:0"><%= partnerPortal ? "Partner & Ops Sign In" : "Sign in to order" %></h1>
        <p class="ck-login-sub">Quick OTP or password login to continue.</p>

        <% if (admin2faPending) { %>
        <div style="padding:12px;border-radius:14px;background:#FFF7ED;border:1px solid #FDBA74;margin-bottom:14px">
            <strong style="display:block;font-size:0.88rem;margin-bottom:4px">🛡️ Admin 2-Factor Verification</strong>
            <p class="muted" style="font-size:0.78rem;margin:0 0 8px">
                Enter the 6-digit code sent to <strong><%= ValidationUtil.escapeHtml(admin2faEmail) %></strong>.
            </p>
            <% if (devMode && dev2faOtp != null && !dev2faOtp.isEmpty()) { %>
                <div class="alert alert-success" style="font-size:0.78rem;margin-bottom:8px">🛠️ Dev 2FA Code: <strong><%= ValidationUtil.escapeHtml(dev2faOtp) %></strong></div>
            <% } %>
            <form action="<%= ctx %>/login" method="post">
                <input type="hidden" name="action" value="verifyAdmin2fa">
                <div class="ck-field-grp">
                    <label class="ck-field-lbl" for="admin2faInput">6-Digit 2FA Code</label>
                    <input type="text" name="otp" id="admin2faInput" class="ck-clean-input" maxlength="6" inputmode="numeric" pattern="\d{6}" placeholder="Enter 6-digit code" autocomplete="one-time-code" required>
                </div>
                <button type="submit" class="btn btn-primary ck-submit-btn">Verify Admin 2FA</button>
            </form>
        </div>
        <% } %>

        <div class="view-toggle-group ck-pill-switch">
            <button type="button" id="tabBtnOtp" class="view-toggle-btn active" onclick="switchAuthTab('otp')">Mobile / Email OTP</button>
            <button type="button" id="tabBtnPw" class="view-toggle-btn" onclick="switchAuthTab('password')">Password</button>
        </div>

        <!-- TAB 1: Smart OTP Flow -->
        <div id="authOtpPanel">
            <div id="otpStep1">
                <div class="ck-field-grp">
                    <label class="ck-field-lbl" for="otpIdentifier">Mobile Number or Email</label>
                    <input type="text" id="otpIdentifier" class="ck-clean-input" placeholder="Enter mobile (+91) or email" autocomplete="username">
                </div>
                <button type="button" id="sendOtpBtn" class="btn btn-primary ck-submit-btn" onclick="requestRealOtp()">
                    Send OTP
                </button>
                <div id="otpStep1Error" style="font-size:0.78rem;color:#DC2626;margin-top:8px;display:none"></div>
            </div>

            <div id="otpStep2" style="display:none">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                    <span class="muted" style="font-size:0.8rem" id="otpSentToText">Enter 6-digit OTP</span>
                    <button type="button" style="background:none;border:none;color:var(--brand);font-weight:700;font-size:0.78rem;cursor:pointer" onclick="resetOtpStep()">Change</button>
                </div>
                <div id="otpNewNameWrap" class="ck-field-grp" style="display:none">
                    <label class="ck-field-lbl" for="otpNewName">Your Full Name</label>
                    <input type="text" id="otpNewName" class="ck-clean-input" placeholder="Enter your full name" autocomplete="name">
                </div>
                <div class="otp-box-row" style="grid-template-columns:repeat(6, 1fr);gap:8px;margin-bottom:10px" id="otpGrid">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" autocomplete="one-time-code" aria-label="Digit 1">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 2">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 3">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 4">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 5">
                    <input class="otp-digit js-otp-box" maxlength="1" inputmode="numeric" aria-label="Digit 6">
                </div>
                <div id="otpStatusLine" class="muted" style="font-size:0.76rem;margin-bottom:10px"></div>
                <button type="button" id="verifyOtpBtn" class="btn btn-primary ck-submit-btn" onclick="verifyRealOtp()">
                    Verify &amp; Continue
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
            <div class="ck-field-grp">
                <label class="ck-field-lbl" for="loginEmail">Email or Mobile</label>
                <input type="text" name="email" id="loginEmail" class="ck-clean-input" placeholder="Enter your email or mobile" autocomplete="username" required>
            </div>
            <div class="ck-field-grp">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:5px">
                    <label class="ck-field-lbl" for="loginPassword" style="margin:0">Password</label>
                    <a href="<%= ctx %>/forgot-password" style="color:var(--brand);font-size:0.74rem;font-weight:700">Forgot?</a>
                </div>
                <div class="ck-pw-wrap">
                    <input type="password" name="password" id="loginPassword" class="ck-clean-input" placeholder="Enter password" autocomplete="current-password" required>
                    <button type="button" class="ck-pw-btn" onclick="togglePasswordVis('loginPassword', this)">Show</button>
                </div>
            </div>
            <button type="submit" class="btn btn-primary ck-submit-btn">Sign In</button>
        </form>

        <div class="ck-or-line"><span>Or</span></div>

        <% if (googleReady) { %>
            <a href="<%= ctx %>/auth/google<%= nextParam != null && !nextParam.isBlank() ? ("?next=" + java.net.URLEncoder.encode(nextParam, "UTF-8")) : "" %>"
               class="ck-google-btn">
                <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
                    <path fill="#EA4335" d="M12 5c1.6 0 3 .6 4.1 1.6l3.1-3.1C17.3 1.7 14.8 1 12 1 7.4 1 3.5 3.6 1.6 7.4l3.7 2.8C6.2 7.2 8.9 5 12 5z"/>
                    <path fill="#4285F4" d="M23.5 12.3c0-.8-.1-1.6-.2-2.3H12v4.5h6.5c-.3 1.5-1.1 2.8-2.4 3.6l3.7 2.9c2.2-2 3.7-5 3.7-8.7z"/>
                    <path fill="#FBBC05" d="M5.3 14.8c-.2-.8-.4-1.6-.4-2.5s.1-1.7.4-2.5L1.6 7C.6 9 0 11.2 0 13.5s.6 4.5 1.6 6.5l3.7-2.9z"/>
                    <path fill="#34A853" d="M12 24c3.2 0 6-1.1 8-3l-3.7-2.9c-1.1.7-2.5 1.2-4.3 1.2-3.1 0-5.8-2.1-6.7-5l-3.7 2.9C3.5 21.3 7.4 24 12 24z"/>
                </svg>
                <span>Sign in with Google</span>
            </a>
        <% } else { %>
            <button type="button" disabled class="ck-google-btn" style="opacity:0.55;cursor:not-allowed">
                <span style="font-weight:900">G</span>
                <span>Sign in with Google</span>
            </button>
        <% } %>

        <div class="ck-login-foot">
            New to CraveKart? <a href="<%= ctx %>/register">Create account</a>
            <div style="margin-top:6px;font-size:0.74rem">
                <a href="<%= ctx %>/partner-with-us" style="color:var(--ink-muted);font-weight:600">Partner With Us</a> ·
                <a href="<%= ctx %>/ride-with-us" style="color:var(--ink-muted);font-weight:600">Ride With Us</a>
            </div>
        </div>

        <% if (devMode || AppConfig.isDemoQuickLoginEnabled()) { %>
        <div class="ck-demo-strip">
            <div style="display:flex;justify-content:space-between;align-items:center">
                <span class="muted" style="font-size:0.72rem;font-weight:700">⚡ Demo Accounts</span>
                <span class="muted" style="font-size:0.68rem">pw: <code>demo123</code></span>
            </div>
            <div class="ck-demo-pills">
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('customer@cravewave.com', this)">Customer</button>
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('owner@cravewave.com', this)">Kitchen</button>
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('rider@cravewave.com', this)">Rider</button>
                <button type="button" class="ck-demo-pill auth-role-pill" onclick="fillDemo('admin@cravewave.com', this)">Admin</button>
            </div>
        </div>
        <% } %>
    </div>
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
        btn.textContent = 'Send OTP';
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
            statusTxt = '🛠️ Dev Mode OTP: ' + d.devOtp;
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
        btn.textContent = 'Send OTP';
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
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
