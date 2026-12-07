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
@keyframes ckOrbitSpinRev {
    from { transform: rotate(360deg); }
    to { transform: rotate(0deg); }
}
@keyframes ckFloatSoft {
    0%, 100% { transform: translateY(0px); }
    50% { transform: translateY(-8px); }
}
@keyframes ckFloatAlt {
    0%, 100% { transform: translateY(0px); }
    50% { transform: translateY(7px); }
}
@keyframes ckPulseGlow {
    0%, 100% { transform: scale(0.96); opacity: 0.78; }
    50% { transform: scale(1.08); opacity: 1; }
}
@keyframes ckFadeRise {
    from { opacity: 0; transform: translateY(14px); }
    to { opacity: 1; transform: translateY(0); }
}
@keyframes ckProgressFill {
    from { transform: scaleX(0); }
    to { transform: scaleX(1); }
}
@keyframes ckBadgePop {
    0% { opacity: 0.35; transform: translateY(6px) scale(0.95); }
    100% { opacity: 1; transform: translateY(0) scale(1); }
}
.ck-editorial-login {
    max-width: 1120px;
    margin: 0 auto;
    display: grid;
    grid-template-columns: 1.08fr 445px;
    gap: clamp(28px, 4.5vw, 60px);
    align-items: center;
    padding: clamp(14px, 2.5vw, 32px) 0 20px;
}
@media (max-width: 940px) {
    .ck-editorial-login {
        grid-template-columns: 1fr;
        gap: 28px;
        padding: 10px 0 20px;
    }
}
/* Left Showcase */
.ck-showcase {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 14px;
}
.ck-reveal { opacity: 0; animation: ckFadeRise 0.55s cubic-bezier(0.22, 1, 0.36, 1) forwards; }
.ck-reveal-1 { animation-delay: 0.04s; }
.ck-reveal-2 { animation-delay: 0.12s; }
.ck-reveal-3 { animation-delay: 0.2s; }
.ck-reveal-4 { animation-delay: 0.28s; }
.ck-eyebrow {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    font-size: 0.78rem;
    font-weight: 800;
    letter-spacing: 0.09em;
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
    font-size: clamp(2.25rem, 4vw, 3.25rem);
    font-weight: 900;
    line-height: 1.03;
    letter-spacing: -0.04em;
    color: #1A120E;
    margin: 0;
}
.ck-display-accent {
    display: block;
    background: linear-gradient(120deg, #FF5200 0%, #F59E0B 60%, #EA580C 100%);
    -webkit-background-clip: text;
    background-clip: text;
    color: transparent;
}
.ck-display-sub {
    font-size: 0.96rem;
    line-height: 1.55;
    color: #6B5B53;
    max-width: 440px;
    margin: 0;
}

/* Bigger Interactive 3D Orbit Stage */
/* Left Showcase & Balanced Stage Row (Fills empty space beside dish orbit cleanly) */
.ck-stage-row {
    display: flex;
    align-items: center;
    gap: 24px;
    width: 100%;
    margin: 6px 0 4px;
}
.ck-orbit-stage {
    position: relative;
    flex-shrink: 0;
    width: clamp(255px, 25vw, 310px);
    height: clamp(255px, 25vw, 310px);
    display: grid;
    place-items: center;
    perspective: 900px;
    transition: transform 0.22s ease-out;
}
@keyframes ckBeamFlow {
    0% { background-position: 0% 0%; }
    100% { background-position: 0% 200%; }
}
@keyframes ckMiniRide {
    0% { left: 6%; }
    50% { left: 78%; }
    100% { left: 6%; }
}
.ck-live-rail {
    position: relative;
    flex: 1;
    min-width: 215px;
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding-left: 18px;
}
.ck-live-rail::before {
    content: '';
    position: absolute;
    left: 4px;
    top: 18px;
    bottom: 18px;
    width: 2.5px;
    border-radius: 999px;
    background: linear-gradient(180deg, rgba(255, 82, 0, 0.18), #FF5200, #F59E0B, rgba(34, 197, 94, 0.35), rgba(255, 82, 0, 0.18));
    background-size: 100% 200%;
    animation: ckBeamFlow 3.2s linear infinite;
}
.ck-pulse-node {
    position: relative;
    display: flex;
    align-items: center;
    gap: 11px;
    padding: 11px 14px;
    border-radius: 18px;
    background: rgba(255, 255, 255, 0.86);
    backdrop-filter: blur(12px);
    box-shadow: 0 10px 28px rgba(26, 18, 14, 0.06);
    border: 1px solid rgba(255, 255, 255, 0.95);
    transition: transform 0.22s ease, box-shadow 0.22s ease;
}
.ck-pulse-node::before {
    content: '';
    position: absolute;
    left: -18px;
    top: 50%;
    transform: translateY(-50%);
    width: 9px;
    height: 9px;
    border-radius: 50%;
    background: #FF5200;
    border: 2px solid #FFF;
    box-shadow: 0 0 0 3px rgba(255, 82, 0, 0.22);
}
.ck-pulse-node:nth-child(1) { animation: ckFloatSoft 4.2s ease-in-out infinite; }
.ck-pulse-node:nth-child(2) { animation: ckFloatAlt 4.8s ease-in-out infinite; margin-left: 10px; }
.ck-pulse-node:nth-child(3) { animation: ckFloatSoft 5.2s ease-in-out infinite; animation-delay: 0.7s; }
.ck-pulse-node:hover {
    transform: translateX(4px);
    box-shadow: 0 14px 32px rgba(255, 82, 0, 0.12);
}
.ck-pulse-ico {
    width: 34px;
    height: 34px;
    border-radius: 11px;
    background: #FFF2E8;
    display: grid;
    place-items: center;
    font-size: 1rem;
    flex-shrink: 0;
}
.ck-pulse-body { flex: 1; min-width: 0; }
.ck-pulse-body strong {
    display: block;
    font-size: 0.82rem;
    font-weight: 800;
    color: #1A120E;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
.ck-pulse-body span {
    display: block;
    font-size: 0.72rem;
    color: #7C6A60;
}
.ck-mini-track {
    position: relative;
    height: 4px;
    border-radius: 999px;
    background: #F3E6DC;
    margin-top: 6px;
    overflow: visible;
}
.ck-mini-track-fill {
    width: 68%;
    height: 100%;
    border-radius: 999px;
    background: linear-gradient(90deg, #FF5200, #F59E0B);
}
.ck-mini-scooter {
    position: absolute;
    top: -9px;
    font-size: 0.78rem;
    animation: ckMiniRide 4.5s ease-in-out infinite;
}
.ck-orbit-glow {
    position: absolute;
    inset: -18px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(255, 82, 0, 0.26) 0%, rgba(245, 158, 11, 0.12) 48%, transparent 72%);
    filter: blur(10px);
    animation: ckPulseGlow 4.6s ease-in-out infinite;
}
.ck-orbit-ring {
    position: absolute;
    inset: 0;
    border-radius: 50%;
    border: 1.5px dashed rgba(255, 82, 0, 0.36);
    animation: ckOrbitSpin 26s linear infinite;
}
.ck-orbit-sat {
    position: absolute;
    width: 28px;
    height: 28px;
    border-radius: 50%;
    background: #FFFFFF;
    box-shadow: 0 6px 16px rgba(26, 18, 14, 0.14);
    display: grid;
    place-items: center;
    font-size: 0.85rem;
}
.ck-orbit-sat--a { top: -14px; left: 50%; transform: translateX(-50%); }
.ck-orbit-sat--b { bottom: -14px; left: 50%; transform: translateX(-50%); }
.ck-orbit-ring-inner {
    position: absolute;
    inset: 18px;
    border-radius: 50%;
    border: 1px solid rgba(245, 158, 11, 0.3);
    animation: ckOrbitSpinRev 19s linear infinite;
}
.ck-orbit-dot-inner {
    position: absolute;
    top: 50%;
    right: -5px;
    width: 9px;
    height: 9px;
    border-radius: 50%;
    background: #FF5200;
    box-shadow: 0 0 10px rgba(255, 82, 0, 0.6);
}
.ck-plate-wrap {
    position: relative;
    width: 78%;
    height: 78%;
    border-radius: 50%;
    overflow: hidden;
    box-shadow: 0 30px 60px rgba(26, 18, 14, 0.24), 0 0 0 8px rgba(255, 255, 255, 0.96);
    background: #1A120E;
}
.ck-dish-slide {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    opacity: 0;
    transform: scale(1.14) rotate(2deg);
    transition: opacity 0.85s cubic-bezier(0.22, 1, 0.36, 1), transform 4.2s ease-out;
}
.ck-dish-slide.active {
    opacity: 1;
    transform: scale(1.01) rotate(0deg);
}
.ck-float-tag {
    position: absolute;
    z-index: 4;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 9px 15px;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.96);
    backdrop-filter: blur(12px);
    box-shadow: 0 14px 32px rgba(26, 18, 14, 0.13);
    border: 1px solid rgba(255, 255, 255, 0.9);
    font-size: 0.8rem;
    font-weight: 700;
    color: #1A120E;
    white-space: nowrap;
}
.ck-float-tag--top {
    top: 10px;
    right: -36px;
    animation: ckFloatSoft 4.2s ease-in-out infinite;
}
.ck-float-tag--top.pop {
    animation: ckBadgePop 0.4s ease, ckFloatSoft 4.2s ease-in-out infinite;
}
.ck-float-tag--bot {
    bottom: 14px;
    left: -24px;
    animation: ckFloatAlt 4.6s ease-in-out infinite;
}

/* Interactive Thumbnail Dish Switcher */
.ck-dish-thumbs {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
    margin-top: 2px;
}
.ck-dish-thumb {
    position: relative;
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 6px 12px 8px 6px;
    border-radius: 999px;
    border: 1px solid #EAE0D8;
    background: rgba(255, 255, 255, 0.88);
    cursor: pointer;
    font-size: 0.76rem;
    font-weight: 700;
    color: #5C4B43;
    overflow: hidden;
    transition: all 0.2s ease;
}
.ck-dish-thumb img {
    width: 24px;
    height: 24px;
    border-radius: 50%;
    object-fit: cover;
}
.ck-dish-thumb:hover {
    border-color: #FF8A4C;
    transform: translateY(-2px);
}
.ck-dish-thumb.active {
    border-color: #FF5200;
    background: #FFFFFF;
    color: #1A120E;
    box-shadow: 0 8px 18px rgba(255, 82, 0, 0.14);
}
.ck-dish-thumb .ck-thumb-bar {
    position: absolute;
    left: 0;
    right: 0;
    bottom: 0;
    height: 2.5px;
    background: linear-gradient(90deg, #FF5200, #F59E0B);
    transform-origin: left center;
    transform: scaleX(0);
}
.ck-dish-thumb.active .ck-thumb-bar {
    animation: ckProgressFill 3.8s linear forwards;
}

@media (max-width: 940px) {
    .ck-showcase { align-items: center; text-align: center; }
    .ck-stage-row { flex-direction: column; gap: 18px; }
    .ck-orbit-stage { width: 248px; height: 248px; }
    .ck-live-rail { width: 100%; max-width: 360px; padding-left: 16px; text-align: left; }
    .ck-pulse-node:nth-child(2) { margin-left: 0; }
    .ck-float-tag--top { right: -10px; }
    .ck-float-tag--bot { left: -10px; }
    .ck-dish-thumbs { justify-content: center; }
}

/* Right Elevated Sign-In Surface */
.ck-signin-surface {
    width: 100%;
    max-width: 445px;
    justify-self: center;
    background: rgba(255, 255, 255, 0.98);
    border-radius: 28px;
    padding: 28px 30px 24px;
    box-shadow: 0 26px 70px rgba(26, 18, 14, 0.09), 0 2px 12px rgba(26, 18, 14, 0.04);
    border: 1px solid rgba(26, 18, 14, 0.06);
}
@media (max-width: 540px) { .ck-signin-surface { padding: 22px 18px; } }
.ck-signin-head { margin-bottom: 16px; }
.ck-signin-head h1 {
    font-size: 1.68rem;
    font-weight: 800;
    letter-spacing: -0.03em;
    margin: 0 0 6px;
    color: #1A120E;
}
.ck-signin-links {
    margin: 0;
    font-size: 0.84rem;
    color: #7C6A60;
    line-height: 1.45;
}
.ck-signin-links a { font-weight: 700; text-decoration: none; }
.ck-signin-links a.ck-link-brand { color: var(--brand); }
.ck-signin-links a.ck-link-sub { color: #3D2E27; }
.ck-signin-links a:hover { text-decoration: underline; }
.ck-pill-switch {
    display: grid;
    grid-template-columns: 1fr 1fr;
    background: #F4EFEA;
    padding: 4px;
    border-radius: 999px;
    margin-bottom: 16px;
}
.ck-pill-switch .view-toggle-btn {
    border-radius: 999px;
    padding: 9px 12px;
    font-size: 0.85rem;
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
    box-shadow: 0 12px 24px rgba(255, 82, 0, 0.22);
    transition: transform 0.16s ease, box-shadow 0.16s ease;
}
.ck-submit-pill:hover {
    transform: translateY(-1px);
    box-shadow: 0 15px 28px rgba(255, 82, 0, 0.28);
}
.ck-hairline-or {
    display: flex;
    align-items: center;
    gap: 12px;
    margin: 15px 0 12px;
    color: #9C8B82;
    font-size: 0.74rem;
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
    padding: 11px 16px;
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
    margin-top: 15px;
    padding-top: 13px;
    border-top: 1px solid #F2EAE3;
    display: flex;
    flex-direction: column;
    gap: 8px;
}
.ck-demo-pills { display: flex; flex-wrap: wrap; gap: 6px; }
.ck-demo-pill {
    border: 1px solid #EAE0D8;
    background: #FAF6F2;
    color: #3D2E27;
    padding: 6px 12px;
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
    font-size: 1.12rem;
    height: 48px;
}
.ck-signin-surface .otp-digit:focus {
    background: #FFFFFF;
    border-color: #FF5200;
    box-shadow: 0 0 0 4px rgba(255, 82, 0, 0.12);
}
</style>

<div class="ck-editorial-login">
    <!-- Left Bigger Animated Culinary Showcase -->
    <div class="ck-showcase">
        <span class="ck-eyebrow ck-reveal ck-reveal-1">
            <span class="ck-eyebrow-dot"></span>
            <span><%= partnerPortal ? "Partner & Rider Network" : "43+ Live Kitchens · Real-Time GPS" %></span>
        </span>

        <h2 class="ck-display-title ck-reveal ck-reveal-2">
            <span id="authTaglineRotator"><%= partnerPortal ? "Kitchens & Riders." : "Hot plates." %></span>
            <span class="ck-display-accent"><%= partnerPortal ? "Synced in real time." : "Zero wait." %></span>
        </h2>

        <p class="ck-display-sub ck-reveal ck-reveal-3">
            <%= partnerPortal
                ? "Manage live orders, stream delivery GPS over WebSockets, or onboard restaurant partners seamlessly."
                : "From Hyderabadi biryani to wood-fired pizzas — order in seconds and watch your rider live on the map." %>
        </p>

        <div class="ck-stage-row ck-reveal ck-reveal-4">
            <div class="ck-orbit-stage" id="ckOrbitStage" aria-hidden="true">
                <div class="ck-orbit-glow"></div>
                <div class="ck-orbit-ring">
                    <span class="ck-orbit-sat ck-orbit-sat--a">✨</span>
                    <span class="ck-orbit-sat ck-orbit-sat--b">🔥</span>
                </div>
                <div class="ck-orbit-ring-inner">
                    <span class="ck-orbit-dot-inner"></span>
                </div>
                <div class="ck-plate-wrap">
                    <img class="ck-dish-slide active" src="https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=900&q=80" alt="Hyderabadi Dum Biryani">
                    <img class="ck-dish-slide" src="https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=900&q=80" alt="Wood-Fired Pizza">
                    <img class="ck-dish-slide" src="https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=900&q=80" alt="Crispy Burger">
                    <img class="ck-dish-slide" src="https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=900&q=80" alt="Belgian Truffle Dessert">
                </div>
                <div class="ck-float-tag ck-float-tag--top" id="ckDishBadge">
                    <span>🍛</span> <span>Dum Biryani · 22 min</span>
                </div>
                <div class="ck-float-tag ck-float-tag--bot">
                    <span>★</span> <span>4.8 Rated · Fresh</span>
                </div>
            </div>

            <!-- Live Kitchen-to-Doorstep Animated Constellation filling right space -->
            <div class="ck-live-rail" aria-hidden="true">
                <div class="ck-pulse-node">
                    <div class="ck-pulse-ico" id="ckNodeIcon">🍛</div>
                    <div class="ck-pulse-body">
                        <strong id="ckNodeTitle">Meghana Special Biryani</strong>
                        <span id="ckNodeSub">Fresh off stove · ₹345</span>
                    </div>
                </div>
                <div class="ck-pulse-node">
                    <div class="ck-pulse-ico">🛵</div>
                    <div class="ck-pulse-body">
                        <strong>Live Rider GPS Radar</strong>
                        <span>1.8 km away · Real-time WSS</span>
                        <div class="ck-mini-track">
                            <div class="ck-mini-track-fill"></div>
                            <span class="ck-mini-scooter">🛵</span>
                        </div>
                    </div>
                </div>
                <div class="ck-pulse-node">
                    <div class="ck-pulse-ico">🏷️</div>
                    <div class="ck-pulse-body">
                        <strong>Code CRAVE100 Active</strong>
                        <span>₹100 off orders ₹399+ · 43 kitchens</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- Interactive Multi-Dish Selector Pills -->
        <div class="ck-dish-thumbs ck-reveal ck-reveal-4" role="group" aria-label="Featured dishes">
            <button type="button" class="ck-dish-thumb active" onclick="selectDishScene(0)">
                <img src="https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=120&q=70" alt="">
                <span>Biryani</span>
                <span class="ck-thumb-bar"></span>
            </button>
            <button type="button" class="ck-dish-thumb" onclick="selectDishScene(1)">
                <img src="https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=120&q=70" alt="">
                <span>Pizza</span>
                <span class="ck-thumb-bar"></span>
            </button>
            <button type="button" class="ck-dish-thumb" onclick="selectDishScene(2)">
                <img src="https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=120&q=70" alt="">
                <span>Burger</span>
                <span class="ck-thumb-bar"></span>
            </button>
            <button type="button" class="ck-dish-thumb" onclick="selectDishScene(3)">
                <img src="https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=120&q=70" alt="">
                <span>Dessert</span>
                <span class="ck-thumb-bar"></span>
            </button>
        </div>
    </div>

    <!-- Right Balanced Sign-In Surface (Unified Create Account / Partner / Rider links inside) -->
    <div class="ck-signin-surface ck-reveal ck-reveal-2">
        <div class="ck-signin-head">
            <h1><%= partnerPortal ? "Partner & Ops Sign In" : "Welcome to CraveKart" %></h1>
            <p class="ck-signin-links">
                New here? <a href="<%= ctx %>/register" class="ck-link-brand">Create account</a>
                · <a href="<%= ctx %>/partner-with-us" class="ck-link-sub">Partner with us</a>
                · <a href="<%= ctx %>/ride-with-us" class="ck-link-sub">Ride with us</a>
            </p>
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
var dishAutoTimer = null;
var activeDishIdx = 0;
var partnerMode = <%= partnerPortal ? "true" : "false" %>;
var dishScenes = [
    { line: partnerMode ? 'Kitchens & Riders.' : 'Hot plates.', icon: '🍛', label: 'Dum Biryani · 22 min', dish: 'Meghana Special Biryani', meta: 'Fresh off stove · ₹345' },
    { line: partnerMode ? 'Live Order Alerts.' : 'Fresh from oven.', icon: '🍕', label: 'Wood-Fired Pizza · 18 min', dish: '1441 Neapolitan Pizza', meta: 'Oak-fired crust · ₹329' },
    { line: partnerMode ? 'Live GPS Radar.' : 'Live GPS radar.', icon: '🍔', label: 'Flame Burger · 17 min', dish: 'Truffles Crispy Burger', meta: 'Double cheese melt · ₹249' },
    { line: partnerMode ? 'Instant Payouts.' : 'Crafted flavours.', icon: '🍫', label: 'Truffle Cake · 15 min', dish: 'Theobroma Belgian Cake', meta: 'Dense dark cocoa · ₹185' }
];

function selectDishScene(newIdx) {
    var slides = document.querySelectorAll('.ck-dish-slide');
    var thumbs = document.querySelectorAll('.ck-dish-thumb');
    var badge = document.getElementById('ckDishBadge');
    var rotator = document.getElementById('authTaglineRotator');
    var nIco = document.getElementById('ckNodeIcon');
    var nTitle = document.getElementById('ckNodeTitle');
    var nSub = document.getElementById('ckNodeSub');
    if (!slides.length) return;
    slides.forEach(function (el, i) { el.classList.toggle('active', i === newIdx); });
    thumbs.forEach(function (el, i) {
        el.classList.remove('active');
        if (i === newIdx) {
            void el.offsetWidth; // restart progress bar animation cleanly
            el.classList.add('active');
        }
    });
    activeDishIdx = newIdx;
    if (rotator) rotator.textContent = dishScenes[newIdx].line;
    if (nIco) nIco.textContent = dishScenes[newIdx].icon;
    if (nTitle) nTitle.textContent = dishScenes[newIdx].dish;
    if (nSub) nSub.textContent = dishScenes[newIdx].meta;
    if (badge) {
        badge.classList.remove('pop');
        void badge.offsetWidth;
        badge.innerHTML = '<span>' + dishScenes[newIdx].icon + '</span> <span>' + dishScenes[newIdx].label + '</span>';
        badge.classList.add('pop');
    }
    clearInterval(dishAutoTimer);
    dishAutoTimer = setInterval(function () {
        selectDishScene((activeDishIdx + 1) % dishScenes.length);
    }, 3800);
}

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

    // Start interactive animated showcase
    dishAutoTimer = setInterval(function () {
        selectDishScene((activeDishIdx + 1) % dishScenes.length);
    }, 3800);

    // Subtle pointer 3D parallax on desktop
    var stage = document.getElementById('ckOrbitStage');
    if (stage && window.matchMedia('(pointer: fine)').matches) {
        stage.addEventListener('mousemove', function (e) {
            var rect = stage.getBoundingClientRect();
            var rx = ((e.clientY - rect.top) / rect.height - 0.5) * -8;
            var ry = ((e.clientX - rect.left) / rect.width - 0.5) * 8;
            stage.style.transform = 'rotateX(' + rx.toFixed(2) + 'deg) rotateY(' + ry.toFixed(2) + 'deg)';
        });
        stage.addEventListener('mouseleave', function () {
            stage.style.transform = '';
        });
    }
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
