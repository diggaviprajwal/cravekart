<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    request.setAttribute("pageTitle", "Design System & Motion Catalogue — CraveKart");
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<nav aria-label="Breadcrumb" style="font-size:0.82rem;color:var(--ink-muted);margin:10px 0 8px">
    <a href="<%= ctx %>/restaurants" style="color:var(--brand);font-weight:700">Home</a> › <span>Styleguide &amp; Motion Studio</span>
</nav>

<div class="card card-pad" style="margin-bottom:24px;background:var(--brand-grad);color:#FFF;border:none;box-shadow:var(--shadow-5)">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:14px">
        <div>
            <span class="badge" style="background:rgba(255,255,255,0.2);color:#FFF;padding:4px 11px;border-radius:999px;font-size:0.74rem;font-weight:800">CRAFT SYSTEM v2.0</span>
            <h1 class="ck-display" style="color:#FFF;margin-top:8px">Food you can <span style="font-family:'Fraunces',serif;font-style:italic;text-decoration:underline">almost</span> taste.</h1>
            <p style="margin:6px 0 0;opacity:0.92;max-width:620px">Interactive living library of CraveKart tokens, dark espresso contrast, mood engines, ripples, Bezier fly-to-cart, ticket-tear coupons, and accessible sheets.</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
            <button type="button" class="btn btn-dark" onclick="toggleThemeMode(event)">Toggle Light / Espresso Dark 🌙</button>
            <button type="button" class="btn" style="background:#FFF;color:#FF5200" onclick="launchOrderConfetti()">Trigger Confetti 🎉</button>
        </div>
    </div>
</div>

<!-- 1. Mood Accent Retinting -->
<section class="card card-pad" style="margin-bottom:22px">
    <h2 style="margin-bottom:6px">1. Mood Engine Accents</h2>
    <p class="muted" style="margin:0 0 12px">Tap a mood to dynamically retint the entire page accent palette.</p>
    <div class="mood-rail">
        <button type="button" class="mood-pill active" onclick="document.documentElement.removeAttribute('data-mood');setSgMood(this)">🔥 Comfort (Default)</button>
        <button type="button" class="mood-pill" onclick="document.documentElement.setAttribute('data-mood','hurry');setSgMood(this)">⚡ In a Hurry</button>
        <button type="button" class="mood-pill" onclick="document.documentElement.setAttribute('data-mood','sweet');setSgMood(this)">🍰 Sweet Craving</button>
        <button type="button" class="mood-pill" onclick="document.documentElement.setAttribute('data-mood','light');setSgMood(this)">🥗 Light &amp; Healthy</button>
        <button type="button" class="mood-pill" onclick="document.documentElement.setAttribute('data-mood','budget');setSgMood(this)">🪙 Budget Bites</button>
        <button type="button" class="mood-pill" onclick="document.documentElement.setAttribute('data-mood','latenight');setSgMood(this)">🌙 Late-Night Feast</button>
    </div>
</section>

<div class="grid-2" style="margin-bottom:22px">
    <!-- 2. Buttons, Loading Morph, Ripples & Micro-interactions -->
    <div class="card card-pad">
        <h3 style="margin-bottom:12px">2. Buttons, Morph &amp; Feedback</h3>
        <div style="display:flex;flex-wrap:wrap;gap:10px;margin-bottom:16px">
            <button type="button" class="btn btn-primary" onclick="demoMorphPay(this)">Primary · Tap to Morph →</button>
            <button type="button" class="btn btn-secondary">Secondary</button>
            <button type="button" class="btn btn-ghost">Ghost</button>
            <button type="button" class="btn btn-danger">Danger</button>
            <button type="button" class="btn btn-primary btn-icon" aria-label="Favorite Burst" onclick="spawnHeartBurst(this)">❤️</button>
            <button type="button" class="btn btn-dark" onclick="flyCurveToCart(this)">Fly to Cart Arc 🍽️</button>
        </div>
        <div style="display:flex;gap:12px;align-items:center;flex-wrap:wrap">
            <label class="ck-switch"><input type="checkbox" checked><span class="ck-switch-track"><span class="ck-switch-thumb"></span></span> <strong>Pure Veg Only</strong></label>
            <span class="ribbon-shimmer">★ Bestseller Shimmer</span>
            <span class="status-chip status-CANCELLED glow-pulse">🔥 Only 3 left</span>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:16px">
            <button type="button" class="btn btn-outline btn-sm" onclick="showToast('Coupon CRAVE100 copied to clipboard!','success')">Toast w/ Bar</button>
            <button type="button" class="btn btn-outline btn-sm" onclick="showSnackbar('Dish removed from cart','Undo',function(){showToast('Dish restored!','success')})">Undo Snackbar</button>
            <button type="button" class="btn btn-outline btn-sm" onclick="openCkSheet('sgDemoSheet')">Drag Bottom Sheet</button>
            <button type="button" class="btn btn-outline btn-sm" onclick="this.classList.add('ticket-tear-burst');var b=this;setTimeout(function(){b.classList.remove('ticket-tear-burst')},600)">Ticket Tear 🎟️</button>
        </div>
    </div>

    <!-- 3. Floating Labels, Password Strength & OTP Matrix -->
    <div class="card card-pad">
        <h3 style="margin-bottom:12px">3. Floating Forms, Meter &amp; OTP Matrix</h3>
        <div class="fl-field">
            <input type="text" id="sgName" class="fl-input" placeholder=" " value="Aarav Sharma">
            <label class="fl-label" for="sgName">Full Name</label>
        </div>
        <div class="fl-field">
            <input type="password" id="sgPw" class="fl-input" placeholder=" " oninput="updatePasswordStrength(this.value, document.getElementById('sgPwBar'), document.getElementById('sgPwLabel'))">
            <label class="fl-label" for="sgPw">Create Password</label>
            <div class="pw-meter"><div class="pw-meter-bar" id="sgPwBar"></div></div>
            <div id="sgPwLabel" style="font-size:0.74rem;font-weight:700;margin-top:4px"></div>
        </div>
        <div class="muted" style="font-size:0.78rem;text-align:center">Delivery PIN / OTP Boxes</div>
        <div class="otp-box-row">
            <input class="otp-digit" maxlength="1" inputmode="numeric" value="4" aria-label="Digit 1">
            <input class="otp-digit" maxlength="1" inputmode="numeric" value="8" aria-label="Digit 2">
            <input class="otp-digit" maxlength="1" inputmode="numeric" aria-label="Digit 3">
            <input class="otp-digit" maxlength="1" inputmode="numeric" aria-label="Digit 4">
        </div>
    </div>
</div>

<!-- 4. Sliding Tabs, ETA Ring, Skeletons & KPI Sparkline -->
<div class="grid-3" style="margin-bottom:24px">
    <div class="card card-pad">
        <h3 style="margin-bottom:12px">4. Sliding Tabs &amp; Accordion</h3>
        <div class="ck-tabs" style="margin-bottom:14px">
            <div class="ck-tab-ink"></div>
            <button type="button" class="ck-tab-btn active" data-tab-target="sgTab1">Delivery</button>
            <button type="button" class="ck-tab-btn" data-tab-target="sgTab2">Pickup</button>
            <button type="button" class="ck-tab-btn" data-tab-target="sgTab3">Group</button>
        </div>
        <div id="sgTab1" class="js-tab-pane muted">Hyperlocal scooter delivery under 25 mins.</div>
        <div id="sgTab2" class="js-tab-pane muted" style="display:none">Skip delivery fees by collecting fresh from the counter.</div>
        <div id="sgTab3" class="js-tab-pane muted" style="display:none">Invite friends to co-build one shared feast cart.</div>
        <div class="ck-accordion open" style="margin-top:14px">
            <button type="button" class="ck-acc-trigger"><span>How is ETA calculated?</span><span>▾</span></button>
            <div class="ck-acc-body">Preparation time + live OSRM road travel duration updated dynamically as your rider glides.</div>
        </div>
    </div>

    <div class="card card-pad">
        <h3 style="margin-bottom:12px">5. ETA Ring, Checkmark &amp; KPI</h3>
        <div style="display:flex;align-items:center;gap:18px">
            <div class="eta-ring-wrap">
                <svg class="eta-ring-svg" viewBox="0 0 100 100">
                    <circle class="eta-ring-bg" cx="50" cy="50" r="42"></circle>
                    <circle class="eta-ring-fg" cx="50" cy="50" r="42" stroke-dasharray="264" stroke-dashoffset="72"></circle>
                </svg>
                <div class="eta-ring-text"><strong style="font-size:1.15rem">14m</strong><div class="muted" style="font-size:0.68rem">ETA</div></div>
            </div>
            <svg class="checkmark-draw" width="52" height="52" viewBox="0 0 52 52" fill="none">
                <circle cx="26" cy="26" r="24" fill="var(--green-soft)" stroke="var(--green)" stroke-width="2.5"></circle>
                <path d="M16 27l7 7 13-15" stroke="var(--green)" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"></path>
            </svg>
        </div>
        <div class="ck-kpi-card" style="margin-top:16px;padding:12px;border-radius:14px;background:var(--canvas);border:1px solid var(--border)">
            <div class="muted" style="font-size:0.74rem">Live Orders Sparkline</div>
            <div style="display:flex;justify-content:space-between;align-items:flex-end">
                <strong style="font-size:1.3rem">₹84,920</strong>
                <svg width="96" height="28" viewBox="0 0 96 28"><polyline fill="none" stroke="var(--brand)" stroke-width="2.5" stroke-linecap="round" points="2,24 18,19 34,21 50,11 68,14 84,5 94,7"/></svg>
            </div>
        </div>
    </div>

    <div class="card card-pad">
        <h3 style="margin-bottom:12px">6. Skeleton &amp; Empty Illustration</h3>
        <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:16px">
            <div class="skeleton-box" style="height:56px"></div>
            <div class="skeleton-box" style="height:16px;width:72%"></div>
        </div>
        <div style="text-align:center;padding:8px;background:var(--canvas);border-radius:14px">
            <svg width="62" height="62" viewBox="0 0 84 84" fill="none" aria-hidden="true">
                <circle cx="42" cy="42" r="38" fill="var(--brand-soft)" stroke="var(--brand)" stroke-width="2"/>
                <path d="M27 46h30M32 30v10M42 27v13M52 30v10" stroke="var(--brand)" stroke-width="3" stroke-linecap="round"/>
            </svg>
            <div style="font-weight:800;font-size:0.86rem">Warm Plate Empty State</div>
        </div>
    </div>
</div>

<!-- Drag-to-dismiss Bottom Sheet Demo -->
<div id="sgDemoSheet" class="ck-sheet-backdrop center-desktop">
    <div class="ck-sheet" role="dialog" aria-modal="true" aria-label="Sample Bottom Sheet">
        <div class="ck-sheet-handle"></div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
            <h3>Swipeable Bottom Sheet</h3>
            <button type="button" class="btn btn-outline btn-sm" onclick="closeCkSheet('sgDemoSheet')">✕</button>
        </div>
        <p class="muted">On mobile screens, drag the pill bar down to dismiss naturally, or tap the backdrop.</p>
        <button type="button" class="btn btn-primary" style="width:100%" onclick="closeCkSheet('sgDemoSheet')">Confirm Action</button>
    </div>
</div>

<script>
function setSgMood(btn) {
    document.querySelectorAll('.mood-pill').forEach(function (b) { b.classList.remove('active'); });
    btn.classList.add('active');
}
function demoMorphPay(btn) {
    btn.classList.add('is-loading');
    btn.textContent = 'Confirming...';
    setTimeout(function () {
        btn.classList.remove('is-loading');
        btn.classList.add('is-success');
        btn.textContent = '✓ Confirmed!';
        ckFeedback('success');
        setTimeout(function () {
            btn.classList.remove('is-success');
            btn.textContent = 'Primary · Tap to Morph →';
        }, 1600);
    }, 900);
}
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
