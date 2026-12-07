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

<div class="auth-split">
    <div class="auth-visual">
        <img class="auth-visual-photo" src="https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=900&q=80" alt="CraveKart Feast">
        <div class="auth-brand-float">
            <img src="<%= ctx %>/images/logo.svg" alt="CraveKart" style="width:26px;height:26px;border-radius:7px">
            <span>Crave<span style="color:#FF8A4C">Kart</span></span>
        </div>
        <div style="position:relative;z-index:2;align-self:flex-end;background:rgba(20,16,14,0.78);backdrop-filter:blur(12px);border:1px solid rgba(255,255,255,0.16);color:#FFF;padding:10px 14px;border-radius:14px;font-size:0.8rem">
            🍛 <strong>Hyderabadi Dum Biryani</strong> · <span style="color:#FBBF24">22 min</span>
        </div>
        <div class="auth-visual-content">
            <h2 id="authTaglineRotator"><%= partnerPortal ? "Rider & Kitchen Partner Portal" : "Hot plates. Zero wait." %></h2>
            <p>"Some feelings can’t be texted — send warm food."</p>
        </div>
    </div>

    <div class="auth-form-pane">
        <div style="margin-bottom:14px">
            <h1 style="font-size:1.65rem;font-weight:800;margin-bottom:4px"><%= partnerPortal ? "Partner & Rider Sign In" : "Welcome to CraveKart" %></h1>
            <p class="muted" style="margin:0;font-size:0.86rem">
                New here? <a href="<%= ctx %>/register" style="color:var(--brand);font-weight:700">Create account</a>
                · <a href="<%= ctx %>/partner-with-us" style="color:var(--ink-2);font-weight:700">Partner with us</a>
                · <a href="<%= ctx %>/ride-with-us" style="color:var(--ink-2);font-weight:700">Ride with us</a>
            </p>
        </div>

        <% if (admin2faPending) { %>
        <div style="padding:14px;border-radius:14px;background:var(--canvas-soft);border:1px solid var(--border);margin-bottom:14px">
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
                <button type="submit" class="btn btn-primary" style="width:100%">Verify Admin 2FA &amp; Open Ops HQ →</button>
            </form>
        </div>
        <% } %>

        <!-- Auth Mode Switcher: Smart Real OTP vs Password -->
        <div class="view-toggle-group" style="width:100%;margin-bottom:14px">
            <button type="button" id="tabBtnOtp" class="view-toggle-btn active" style="flex:1" onclick="switchAuthTab('otp')">📱 Mobile / Email OTP</button>
            <button type="button" id="tabBtnPw" class="view-toggle-btn" style="flex:1" onclick="switchAuthTab('password')">🔑 Password Sign-In</button>
        </div>

        <!-- TAB 1: Real Smart OTP Flow (Phone +91 / Email) -->
        <div id="authOtpPanel">
            <div id="otpStep1">
                <div class="fl-field">
                    <input type="text" id="otpIdentifier" class="fl-input" placeholder=" " autocomplete="username">
                    <label class="fl-label" for="otpIdentifier">10-digit Mobile (+91) or Gmail / Email</label>
                </div>
                <button type="button" id="sendOtpBtn" class="btn btn-primary" style="width:100%;padding:12px 18px" onclick="requestRealOtp()">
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
                <button type="button" id="verifyOtpBtn" class="btn btn-primary" style="width:100%;padding:12px 18px" onclick="verifyRealOtp()">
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
            <button type="submit" class="btn btn-primary" style="width:100%;padding:12px 18px;font-size:0.94rem">
                Sign In →
            </button>
        </form>

        <!-- Real Google OAuth 2.0 + PKCE -->
        <div style="margin-top:12px">
            <% if (googleReady) { %>
                <a href="<%= ctx %>/auth/google<%= nextParam != null && !nextParam.isBlank() ? ("?next=" + java.net.URLEncoder.encode(nextParam, "UTF-8")) : "" %>"
                   class="btn btn-outline" style="width:100%;display:flex;justify-content:center;gap:8px;align-items:center">
                    <span style="font-weight:900">G</span>
                    <span>Continue with Google</span>
                </a>
            <% } else { %>
                <button type="button" disabled
                        title="Admin: add Google credentials (oauth.google.clientId / clientSecret)"
                        class="btn btn-outline"
                        style="width:100%;display:flex;justify-content:center;gap:8px;align-items:center;opacity:0.55;cursor:not-allowed">
                    <span style="font-weight:900">G</span>
                    <span>Continue with Google (Admin Setup Needed)</span>
                </button>
                <div class="muted" style="font-size:0.72rem;text-align:center;margin-top:4px">
                    Admin: add <code>oauth.google.clientId</code> &amp; <code>clientSecret</code> (see <code>SETUP_REAL_SERVICES.md</code>).
                </div>
            <% } %>
        </div>

        <% if (devMode || AppConfig.isDemoQuickLoginEnabled()) { %>
        <details open style="margin-top:14px;padding-top:12px;border-top:1px solid var(--border)">
            <summary class="muted" style="font-size:0.76rem;font-weight:700;cursor:pointer">⚡ Quick Demo Login (1-Click Access · Customer, Kitchen, Rider, Admin)</summary>
            <div class="auth-demo-row" style="margin-top:8px">
                <button type="button" class="auth-role-pill" onclick="fillDemo('customer@cravewave.com', this)">🍽️ Customer</button>
                <button type="button" class="auth-role-pill" onclick="fillDemo('owner@cravewave.com', this)">🍳 Kitchen</button>
                <button type="button" class="auth-role-pill" onclick="fillDemo('rider@cravewave.com', this)">🛵 Rider</button>
                <button type="button" class="auth-role-pill" onclick="fillDemo('admin@cravewave.com', this)">🛡️ Demo Admin</button>
            </div>
            <div class="muted" style="font-size:0.7rem;margin-top:6px">
                Password for all demo accounts: <code>demo123</code> (set <code>CRAVEKART_DEMO_QUICKLOGIN=false</code> to hide later).
            </div>
        </details>
        <% } %>

        <p class="muted" style="margin:12px 0 0;font-size:0.74rem">
            Protected by salted PBKDF2, hashed 6-digit OTPs, and session ID rotation.
        </p>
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

    // Rotating culinary taglines
    var lines = ['Hot plates. Zero wait.', 'Live GPS scooter radar.', 'Crafted menus. Real flavours.'];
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
