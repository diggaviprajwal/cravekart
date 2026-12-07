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
.ck-auth-stage {
    position: relative;
    padding: 28px 0 22px;
    overflow: hidden;
    border-radius: 28px;
    background:
        radial-gradient(circle at 12% 18%, rgba(255, 82, 0, 0.22), transparent 42%),
        radial-gradient(circle at 88% 82%, rgba(245, 158, 11, 0.16), transparent 45%),
        linear-gradient(145deg, #17110E 0%, #241812 52%, #130E0C 100%);
    box-shadow: 0 24px 60px rgba(20, 12, 8, 0.24);
    margin: 10px 0 18px;
}
.ck-auth-grid {
    position: relative;
    z-index: 2;
    display: grid;
    grid-template-columns: 1.05fr 0.95fr;
    gap: 22px;
    padding: 0 24px;
    align-items: stretch;
}
@media (max-width: 920px) {
    .ck-auth-grid { grid-template-columns: 1fr; padding: 0 14px; }
    .ck-auth-stage { padding: 16px 0; border-radius: 22px; }
}
.ck-bento-left {
    display: flex;
    flex-direction: column;
    gap: 16px;
}
.ck-hero-bento {
    position: relative;
    flex: 1;
    min-height: 330px;
    border-radius: 22px;
    overflow: hidden;
    border: 1px solid rgba(255, 255, 255, 0.12);
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    padding: 22px;
    color: #FFF;
}
.ck-hero-bento img.ck-bg-dish {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    filter: brightness(0.45) saturate(1.15);
    transition: transform 6s ease;
}
.ck-hero-bento:hover img.ck-bg-dish { transform: scale(1.04); }
.ck-hero-overlay {
    position: absolute;
    inset: 0;
    background: linear-gradient(180deg, rgba(16, 11, 9, 0.55) 0%, rgba(16, 11, 9, 0.22) 45%, rgba(16, 11, 9, 0.92) 100%);
}
.ck-hero-top, .ck-hero-bottom { position: relative; z-index: 2; }
.ck-hero-top {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
}
.ck-glass-pill {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 7px 13px;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.12);
    backdrop-filter: blur(12px);
    border: 1px solid rgba(255, 255, 255, 0.2);
    color: #FFF;
    font-size: 0.78rem;
    font-weight: 700;
}
.ck-radar-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #22C55E;
    box-shadow: 0 0 0 4px rgba(34, 197, 94, 0.25);
}
.ck-hero-bottom h2 {
    font-size: clamp(1.65rem, 2.5vw, 2.3rem);
    font-weight: 800;
    line-height: 1.12;
    margin: 10px 0 8px;
    letter-spacing: -0.02em;
    color: #FFF;
}
.ck-hero-bottom p {
    margin: 0;
    color: rgba(255, 255, 255, 0.8);
    font-size: 0.92rem;
    max-width: 420px;
}
.ck-dish-float {
    display: inline-flex;
    align-items: center;
    gap: 10px;
    padding: 8px 14px;
    border-radius: 14px;
    background: rgba(255, 255, 255, 0.14);
    backdrop-filter: blur(10px);
    border: 1px solid rgba(255, 255, 255, 0.18);
    font-size: 0.8rem;
}
.ck-bento-mini-row {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 14px;
}
@media (max-width: 540px) { .ck-bento-mini-row { grid-template-columns: 1fr; } }
.ck-mini-tile {
    background: rgba(255, 255, 255, 0.06);
    border: 1px solid rgba(255, 255, 255, 0.11);
    border-radius: 18px;
    padding: 15px 16px;
    color: #FFF;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    gap: 10px;
}
.ck-mini-tile-title {
    font-size: 0.72rem;
    text-transform: uppercase;
    letter-spacing: 0.08em;
    color: #FDBA74;
    font-weight: 800;
}
.ck-portal-links {
    display: flex;
    flex-direction: column;
    gap: 7px;
}
.ck-portal-chip {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 8px 11px;
    border-radius: 11px;
    background: rgba(255, 255, 255, 0.07);
    color: #FFF;
    text-decoration: none;
    font-size: 0.81rem;
    font-weight: 600;
    border: 1px solid transparent;
    transition: all 0.18s ease;
}
.ck-portal-chip:hover {
    background: rgba(255, 82, 0, 0.22);
    border-color: rgba(255, 138, 76, 0.55);
    transform: translateX(3px);
}
.ck-auth-card {
    background: #FFFFFF;
    border-radius: 24px;
    padding: 26px 26px 22px;
    box-shadow: 0 22px 48px rgba(0, 0, 0, 0.28);
    border: 1px solid rgba(255, 255, 255, 0.9);
    display: flex;
    flex-direction: column;
    justify-content: space-between;
}
@media (max-width: 540px) { .ck-auth-card { padding: 20px 16px; } }
.ck-auth-header {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: 12px;
    margin-bottom: 16px;
}
.ck-role-badge {
    font-size: 0.72rem;
    font-weight: 800;
    padding: 5px 10px;
    border-radius: 999px;
    background: #FFF1E8;
    color: #EA580C;
    border: 1px solid #FED7AA;
    white-space: nowrap;
}
.ck-seg-tabs {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 6px;
    padding: 5px;
    background: #F6F2EE;
    border-radius: 14px;
    margin-bottom: 16px;
}
.ck-seg-tabs .view-toggle-btn {
    border-radius: 10px;
    padding: 9px 12px;
    font-weight: 700;
    font-size: 0.85rem;
    border: none;
    transition: all 0.2s ease;
}
.ck-seg-tabs .view-toggle-btn.active {
    background: #FFFFFF;
    color: #1A120E;
    box-shadow: 0 4px 12px rgba(26, 18, 14, 0.08);
}
.ck-cta-main {
    width: 100%;
    padding: 13px 18px;
    font-size: 0.95rem;
    font-weight: 800;
    border-radius: 14px;
    box-shadow: 0 10px 22px rgba(255, 82, 0, 0.24);
}
.ck-divider {
    display: flex;
    align-items: center;
    gap: 10px;
    margin: 14px 0 12px;
    color: var(--ink-muted);
    font-size: 0.74rem;
    font-weight: 700;
    text-transform: uppercase;
    letter-spacing: 0.06em;
}
.ck-divider::before, .ck-divider::after {
    content: '';
    flex: 1;
    height: 1px;
    background: var(--border);
}
.ck-google-btn {
    width: 100%;
    display: flex;
    justify-content: center;
    align-items: center;
    gap: 10px;
    padding: 11px 16px;
    border-radius: 13px;
    background: #FFF;
    border: 1.5px solid #E7DDD5;
    color: #1A120E;
    font-weight: 700;
    font-size: 0.9rem;
    text-decoration: none;
    transition: all 0.18s ease;
}
.ck-google-btn:hover {
    border-color: #C7B9AE;
    background: #FCF9F6;
    transform: translateY(-1px);
}
.ck-demo-bento {
    margin-top: 14px;
    padding: 12px;
    border-radius: 16px;
    background: #FAF6F2;
    border: 1px dashed #E4D4C6;
}
.ck-demo-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 8px;
    margin-top: 8px;
}
.ck-demo-card {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 10px;
    border-radius: 11px;
    background: #FFF;
    border: 1px solid #E7DDD5;
    cursor: pointer;
    text-align: left;
    transition: all 0.16s ease;
}
.ck-demo-card:hover, .ck-demo-card.active {
    border-color: #FF5200;
    background: #FFF7F2;
    transform: translateY(-1px);
    box-shadow: 0 4px 12px rgba(255, 82, 0, 0.12);
}
.ck-demo-card strong { display: block; font-size: 0.8rem; color: #1A120E; }
.ck-demo-card span { display: block; font-size: 0.69rem; color: #7C6A60; }
.ck-auth-card .otp-digit {
    border-radius: 12px;
    border: 1.5px solid #DFD3C8;
    font-weight: 800;
    font-size: 1.1rem;
    height: 46px;
}
.ck-auth-card .otp-digit:focus {
    border-color: #FF5200;
    box-shadow: 0 0 0 3px rgba(255, 82, 0, 0.15);
}
</style>

<div class="ck-auth-stage">
    <div class="ck-auth-grid">
        <!-- LEFT BENTO COLUMN: Culinary Showcase & Quick Portals -->
        <div class="ck-bento-left">
            <div class="ck-hero-bento">
                <img class="ck-bg-dish" src="https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=1000&q=80" alt="CraveKart Feast">
                <div class="ck-hero-overlay"></div>

                <div class="ck-hero-top">
                    <div class="ck-glass-pill">
                        <img src="<%= ctx %>/images/logo.svg" alt="CraveKart" style="width:20px;height:20px;border-radius:6px">
                        <span>Crave<span style="color:#FF8A4C">Kart</span></span>
                    </div>
                    <div class="ck-glass-pill">
                        <span class="ck-radar-dot"></span>
                        <span>43+ Live Kitchens · Real-Time GPS</span>
                    </div>
                </div>

                <div class="ck-hero-bottom">
                    <div class="ck-dish-float">
                        <span>🍛</span>
                        <span><strong>Hyderabadi Dum Biryani</strong> · <span style="color:#FBBF24">22 min express</span></span>
                    </div>
                    <h2 id="authTaglineRotator"><%= partnerPortal ? "Rider & Kitchen Partner Portal" : "Hot plates. Zero wait." %></h2>
                    <p>"Some feelings can’t be texted — send warm food, tracked live from pan to doorstep."</p>
                </div>
            </div>

            <div class="ck-bento-mini-row">
                <div class="ck-mini-tile">
                    <div class="ck-mini-tile-title">New On CraveKart?</div>
                    <div class="ck-portal-links">
                        <a href="<%= ctx %>/register" class="ck-portal-chip"><span>🍽️ Create Customer Account</span><span>→</span></a>
                        <a href="<%= ctx %>/partner-with-us" class="ck-portal-chip"><span>🍳 Partner Your Restaurant</span><span>→</span></a>
                        <a href="<%= ctx %>/ride-with-us" class="ck-portal-chip"><span>🛵 Ride &amp; Earn With Us</span><span>→</span></a>
                    </div>
                </div>
                <div class="ck-mini-tile">
                    <div class="ck-mini-tile-title">Launch Perks &amp; Security</div>
                    <div style="font-size:0.86rem;line-height:1.45;color:rgba(255,255,255,0.88)">
                        Use code <strong style="color:#FBBF24;background:rgba(251,191,36,0.14);padding:2px 7px;border-radius:6px">CRAVE100</strong> for flat ₹100 off orders ₹399+.
                    </div>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;font-size:0.71rem;color:rgba(255,255,255,0.72)">
                        <span>🔒 PBKDF2 Auth</span> · <span>🛡️ CSRF Safe</span> · <span>📡 Live WSS</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- RIGHT BENTO COLUMN: Main Auth Card -->
        <div class="ck-auth-card">
            <div>
                <div class="ck-auth-header">
                    <div>
                        <h1 style="font-size:1.6rem;font-weight:800;margin:0 0 4px;letter-spacing:-0.02em">
                            <%= partnerPortal ? "Partner & Ops Sign In" : "Welcome to CraveKart" %>
                        </h1>
                        <p class="muted" style="margin:0;font-size:0.84rem">
                            <%= partnerPortal ? "Kitchens, Riders & Admin Operations HQ" : "Order faster, save addresses & track riders live" %>
                        </p>
                    </div>
                    <span class="ck-role-badge"><%= partnerPortal ? "PRO PORTAL" : "EXPRESS" %></span>
                </div>

                <% if (admin2faPending) { %>
                <div style="padding:14px;border-radius:14px;background:#FFF7ED;border:1px solid #FDBA74;margin-bottom:14px">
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
                        <button type="submit" class="btn btn-primary ck-cta-main">Verify Admin 2FA &amp; Open Ops HQ →</button>
                    </form>
                </div>
                <% } %>

                <!-- Auth Mode Switcher -->
                <div class="view-toggle-group ck-seg-tabs" style="width:100%">
                    <button type="button" id="tabBtnOtp" class="view-toggle-btn active" onclick="switchAuthTab('otp')">📱 Mobile / Email OTP</button>
                    <button type="button" id="tabBtnPw" class="view-toggle-btn" onclick="switchAuthTab('password')">🔑 Password Sign-In</button>
                </div>

                <!-- TAB 1: Real Smart OTP Flow -->
                <div id="authOtpPanel">
                    <div id="otpStep1">
                        <div class="fl-field">
                            <input type="text" id="otpIdentifier" class="fl-input" placeholder=" " autocomplete="username">
                            <label class="fl-label" for="otpIdentifier">10-digit Mobile (+91) or Gmail / Email</label>
                        </div>
                        <button type="button" id="sendOtpBtn" class="btn btn-primary ck-cta-main" onclick="requestRealOtp()">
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
                        <button type="button" id="verifyOtpBtn" class="btn btn-primary ck-cta-main" onclick="verifyRealOtp()">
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
                    <div style="display:flex;justify-content:space-between;align-items:center;margin:-6px 0 14px">
                        <a href="<%= ctx %>/register" style="color:var(--ink-muted);font-size:0.78rem;font-weight:600">Create account</a>
                        <a href="<%= ctx %>/forgot-password" style="color:var(--brand);font-size:0.78rem;font-weight:700">Forgot password?</a>
                    </div>
                    <button type="submit" class="btn btn-primary ck-cta-main">
                        Sign In →
                    </button>
                </form>

                <div class="ck-divider"><span>Or continue instantly</span></div>

                <!-- Real Google OAuth 2.0 + PKCE -->
                <div>
                    <% if (googleReady) { %>
                        <a href="<%= ctx %>/auth/google<%= nextParam != null && !nextParam.isBlank() ? ("?next=" + java.net.URLEncoder.encode(nextParam, "UTF-8")) : "" %>"
                           class="ck-google-btn">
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
                                class="ck-google-btn"
                                style="opacity:0.55;cursor:not-allowed">
                            <span style="font-weight:900">G</span>
                            <span>Continue with Google (Admin Setup Needed)</span>
                        </button>
                        <div class="muted" style="font-size:0.72rem;text-align:center;margin-top:4px">
                            Admin: add <code>oauth.google.clientId</code> &amp; <code>clientSecret</code> (see <code>SETUP_REAL_SERVICES.md</code>).
                        </div>
                    <% } %>
                </div>
            </div>

            <% if (devMode || AppConfig.isDemoQuickLoginEnabled()) { %>
            <div class="ck-demo-bento">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
                    <strong style="font-size:0.78rem;color:#1A120E">⚡ Quick Demo Access (1-Click Portal Login)</strong>
                    <span class="muted" style="font-size:0.69rem">pw: <code>demo123</code></span>
                </div>
                <div class="ck-demo-grid">
                    <button type="button" class="ck-demo-card auth-role-pill" onclick="fillDemo('customer@cravewave.com', this)">
                        <span style="font-size:1.25rem">🍽️</span>
                        <div><strong>Customer</strong><span>Order &amp; Track</span></div>
                    </button>
                    <button type="button" class="ck-demo-card auth-role-pill" onclick="fillDemo('owner@cravewave.com', this)">
                        <span style="font-size:1.25rem">🍳</span>
                        <div><strong>Kitchen</strong><span>Kanban &amp; Menu</span></div>
                    </button>
                    <button type="button" class="ck-demo-card auth-role-pill" onclick="fillDemo('rider@cravewave.com', this)">
                        <span style="font-size:1.25rem">🛵</span>
                        <div><strong>Rider</strong><span>Trips &amp; GPS</span></div>
                    </button>
                    <button type="button" class="ck-demo-card auth-role-pill" onclick="fillDemo('admin@cravewave.com', this)">
                        <span style="font-size:1.25rem">🛡️</span>
                        <div><strong>Demo Admin</strong><span>Ops HQ &amp; Approve</span></div>
                    </button>
                </div>
            </div>
            <% } %>
        </div>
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
