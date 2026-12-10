<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, com.fooddelivery.model.User, com.fooddelivery.model.Address, com.fooddelivery.dao.impl.AddressDAOImpl, com.fooddelivery.util.ValidationUtil" %>
<%
    User navUser = (User) session.getAttribute("loggedUser");
    Integer navCartCount = (Integer) session.getAttribute("cartCount");
    int cartBadge = (navCartCount != null) ? navCartCount : 0;
    String ctx = request.getContextPath();
    String pageTitle = (String) request.getAttribute("pageTitle");
    if (pageTitle == null) pageTitle = "CraveKart — Real-Time Food Delivery";

    String activeCity = (String) session.getAttribute("activeCity");
    String activeArea = (String) session.getAttribute("activeArea");
    if (activeCity == null) activeCity = "Bengaluru";
    if (activeArea == null) activeArea = "Set Delivery Location";

    List<Address> navAddresses = Collections.emptyList();
    if (navUser != null) {
        try {
            navAddresses = new AddressDAOImpl().getAddressesByUserId(navUser.getUserId());
        } catch (Exception ignored) {}
    }

    String flashSuccess = (String) session.getAttribute("flashSuccess");
    String flashError = (String) session.getAttribute("flashError");
    if (flashSuccess != null) session.removeAttribute("flashSuccess");
    if (flashError != null) session.removeAttribute("flashError");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="theme-color" content="#FF5200">
    <meta name="description" content="CraveKart — Food you can almost taste. Real-time local food delivery with live GPS tracking.">
    <meta property="og:title" content="<%= ValidationUtil.escapeHtml(pageTitle) %>">
    <meta property="og:description" content="Order fresh hot plates delivered fast with real-time map tracking.">
    <title><%= ValidationUtil.escapeHtml(pageTitle) %></title>
    <link rel="preconnect" href="https://fonts.googleapis.com" crossorigin>
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link rel="icon" type="image/svg+xml" href="<%= ctx %>/images/logo.svg?v=20261210a">
    <link rel="manifest" href="<%= ctx %>/manifest.json">
    <script>if (localStorage.getItem('cravekart_theme') === 'dark') document.documentElement.setAttribute('data-theme', 'dark');</script>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css?v=20261209d">
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
    <link rel="stylesheet" href="https://unpkg.com/leaflet.markercluster@1.5.3/dist/MarkerCluster.css">
    <link rel="stylesheet" href="https://unpkg.com/leaflet.markercluster@1.5.3/dist/MarkerCluster.Default.css">
    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
    <script src="https://unpkg.com/leaflet.markercluster@1.5.3/dist/leaflet.markercluster.js"></script>
    <script>
        window.CRAVEKART_CTX = '<%= ctx %>';
        window.CRAVEKART_CSRF = '<%= ValidationUtil.escapeHtml(com.fooddelivery.filter.CsrfFilter.getOrCreateToken(session)) %>';
        (function () {
            if (window.fetch) {
                var origFetch = window.fetch;
                window.fetch = function (input, init) {
                    var opts = init ? Object.assign({}, init) : {};
                    var method = (opts.method || 'GET').toUpperCase();
                    if (method !== 'GET' && method !== 'HEAD') {
                        var hdrs = new Headers(opts.headers || {});
                        if (!hdrs.has('X-CSRF-Token')) hdrs.set('X-CSRF-Token', window.CRAVEKART_CSRF);
                        opts.headers = hdrs;
                    }
                    return origFetch.call(this, input, opts);
                };
            }
            function injectCsrfForms() {
                document.querySelectorAll('form').forEach(function (f) {
                    if ((f.method || 'GET').toUpperCase() === 'POST' && !f.querySelector('input[name="_csrf"]')) {
                        var inp = document.createElement('input');
                        inp.type = 'hidden'; inp.name = '_csrf'; inp.value = window.CRAVEKART_CSRF;
                        f.appendChild(inp);
                    }
                });
            }
            document.addEventListener('DOMContentLoaded', injectCsrfForms);
            document.addEventListener('submit', function (e) {
                var f = e.target;
                if (f && f.tagName === 'FORM' && (f.method || 'GET').toUpperCase() === 'POST' && !f.querySelector('input[name="_csrf"]')) {
                    var inp = document.createElement('input');
                    inp.type = 'hidden'; inp.name = '_csrf'; inp.value = window.CRAVEKART_CSRF;
                    f.appendChild(inp);
                }
            }, true);
        })();
    </script>
</head>
<body>
<a href="#main-content" class="skip-link">Skip to content</a>
<div class="ambient-blobs" aria-hidden="true">
    <div class="ambient-blob ambient-blob-1"></div>
    <div class="ambient-blob ambient-blob-2"></div>
</div>
<div id="scrollProgressBar" class="scroll-progress-bar" aria-hidden="true"></div>
<div id="ckOfflineBanner" class="offline-banner" role="status" aria-live="polite">
    <span>⚡ You appear offline — browsing cached shell.</span>
    <button type="button" class="btn btn-primary btn-sm" style="min-height:30px;padding:4px 12px" onclick="window.location.reload()">Retry</button>
</div>
<header class="cw-navbar">
    <div class="container cw-nav-inner">
        <div class="cw-brand-area">
            <a href="<%= ctx %>/restaurants" class="cw-brand">
                <img src="<%= ctx %>/images/logo.svg?v=20261210a" alt="CraveKart Logo" style="width:40px;height:40px;border-radius:12px;box-shadow:0 6px 16px rgba(255,82,0,0.28)">
                <span>Crave<span style="color:var(--brand)">Kart</span></span>
            </a>

            <button type="button" class="cw-city-picker" style="cursor:pointer" onclick="openLocationModal()" title="Change Delivery Location, Enter Address, or Use GPS">
                <span>📍</span>
                <span style="max-width:155px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap"><%= ValidationUtil.escapeHtml(activeArea) %></span>
                <span style="opacity:0.65">· <%= ValidationUtil.escapeHtml(activeCity) %> ▾</span>
            </button>
        </div>

        <div class="cw-mobile-utils">
            <button type="button" class="theme-toggle-btn" onclick="openLocationModal()" aria-label="Set Delivery Location" title="Set Location">📍</button>
            <button type="button" class="theme-toggle-btn" onclick="toggleThemeMode(event)" aria-label="Toggle Dark Mode" title="Dark Mode">🌙</button>
            <button type="button" class="theme-toggle-btn" onclick="toggleNotifDrawer()" aria-label="Notifications" title="Notifications">🔔</button>
        </div>

        <nav class="cw-nav-links" aria-label="Main Navigation">
            <%
                String fwdUri = (String) request.getAttribute("jakarta.servlet.forward.request_uri");
                String qStr = (String) request.getAttribute("jakarta.servlet.forward.query_string");
                String vipRedirect = (fwdUri != null && !fwdUri.contains("/WEB-INF/"))
                        ? (fwdUri + (qStr != null && !qStr.isBlank() ? ("?" + qStr) : ""))
                        : (ctx + "/restaurants");
            %>
            <select id="langSelect" class="lang-select" aria-label="Language" onchange="setAppLanguage(this.value)">
                <option value="en">EN</option>
                <option value="hi">हिं</option>
                <option value="kn">ಕನ್</option>
            </select>
            <button type="button" id="soundToggleBtn" class="theme-toggle-btn" onclick="toggleSoundPref()" aria-label="Toggle UI Sounds" title="Toggle Feedback Sound">🔊</button>
            <button type="button" id="themeToggleBtn" class="theme-toggle-btn" onclick="toggleThemeMode(event)" aria-label="Toggle Dark Mode" title="Toggle Espresso Dark Mode">🌙</button>
            <button type="button" id="notifBellBtn" class="theme-toggle-btn" onclick="toggleNotifDrawer()" aria-label="Notifications" title="Notification Centre" style="position:relative">
                🔔<span id="notifUnreadBadge" style="position:absolute;top:-3px;right:-3px;width:9px;height:9px;border-radius:50%;background:var(--brand)"></span>
            </button>
            <% if (navUser == null || "CUSTOMER".equals(navUser.getRole())) { %>
            <form method="post" action="<%= ctx %>/membership" style="display:inline;margin:0">
                <input type="hidden" name="redirect" value="<%= ValidationUtil.escapeHtml(vipRedirect) %>">
                <button type="submit" class="vip-badge" style="border:none;cursor:pointer" title="Toggle CraveOne VIP Pass (Free Delivery + 10% Extra Off)">
                    <%= Boolean.TRUE.equals(session.getAttribute("craveOneActive")) ? "👑 CraveOne VIP" : "👑 Try CraveOne" %>
                </button>
            </form>
            <% } %>
            <a href="<%= ctx %>/restaurants" class="cw-nav-link" data-i18n="nav_explore">Explore</a>
            <% if (navUser == null || "CUSTOMER".equals(navUser.getRole())) { %>
            <a href="<%= ctx %>/restaurants?fast=true" class="cw-nav-link"><span data-i18n="nav_express">Express</span> <span class="cw-new-tag">FAST</span></a>
            <% } %>
            <% if (navUser != null) { %>
                <a href="<%= ctx %>/orders" class="cw-nav-link" data-i18n="nav_orders">Orders</a>
                <% if ("RESTAURANT_OWNER".equals(navUser.getRole()) || "ADMIN".equals(navUser.getRole())) { %>
                    <a href="<%= ctx %>/restaurant-dashboard" class="cw-nav-link">Kitchen</a>
                <% } %>
                <% if ("DELIVERY_PARTNER".equals(navUser.getRole()) || "ADMIN".equals(navUser.getRole())) { %>
                    <a href="<%= ctx %>/delivery" class="cw-nav-link">Delivery</a>
                <% } %>
                <% if ("ADMIN".equals(navUser.getRole())) { %>
                    <a href="<%= ctx %>/admin" class="cw-nav-link">Admin</a>
                <% } %>
                <a href="<%= ctx %>/profile" class="cw-nav-link"><%= ValidationUtil.escapeHtml((navUser.getFullName() != null && !navUser.getFullName().isBlank()) ? navUser.getFullName().trim().split("\\s+")[0] : "Profile") %></a>
                <a href="<%= ctx %>/cart" class="cw-cart-pill">
                    <span data-i18n="nav_cart">Cart</span>
                    <span class="cw-cart-badge js-cart-count"><%= cartBadge %></span>
                </a>
                <a href="<%= ctx %>/logout" class="cw-nav-link" style="color:var(--red)">Logout</a>
            <% } else { %>
                <a href="<%= ctx %>/login" class="cw-nav-link" data-i18n="nav_signin">Sign In</a>
                <a href="<%= ctx %>/register" class="btn btn-primary btn-sm" data-i18n="nav_getstarted">Get Started</a>
            <% } %>
        </nav>
    </div>
</header>

<!-- Notification Centre Drawer -->
<aside id="notifDrawer" class="notif-drawer" aria-label="Notification Centre">
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;padding-bottom:8px;border-bottom:1px solid var(--border)">
        <strong>🔔 Notifications</strong>
        <button type="button" class="btn btn-outline btn-sm" style="min-height:30px;padding:4px 10px" onclick="toggleNotifDrawer()">✕</button>
    </div>
    <div id="notifDrawerList" style="display:flex;flex-direction:column;gap:10px;font-size:0.84rem">
        <div style="padding:10px;border-radius:12px;background:var(--brand-soft)">
            <strong>🎉 Code CRAVE100 Active</strong>
            <div class="muted" style="font-size:0.78rem">Flat ₹100 off on feasts above ₹399.</div>
        </div>
    </div>
    <a href="<%= ctx %>/styleguide" class="muted" style="display:block;margin-top:10px;font-size:0.78rem;text-align:right;font-weight:700;color:var(--brand)">Open Design System &amp; Motion Studio →</a>
</aside>
<script>
document.addEventListener('DOMContentLoaded', function () {
    fetch('<%= ctx %>/api/notifications').then(function (r) { return r.json(); }).then(function (d) {
        if (!d || !d.ok) return;
        var badge = document.getElementById('notifUnreadBadge');
        if (badge) badge.style.display = d.unread > 0 ? 'inline-block' : 'none';
        var box = document.getElementById('notifDrawerList');
        if (box && d.items && d.items.length) {
            box.innerHTML = d.items.map(function (n) {
                var href = n.linkUrl ? ('<%= ctx %>' + n.linkUrl) : '<%= ctx %>/orders';
                return '<a href="' + href + '" style="display:block;padding:10px;border-radius:12px;background:' + (n.read ? 'var(--canvas)' : 'var(--brand-soft)') + ';border:1px solid var(--border);color:var(--ink)">'
                    + '<strong>' + (n.title || 'Update') + '</strong>'
                    + '<div class="muted" style="font-size:0.78rem">' + (n.message || '') + '</div></a>';
            }).join('');
        }
    }).catch(function () {});
});
</script>

<!-- Swiggy-Style Slide-In Location & Address Drawer -->
<div id="locationModal" style="display:none;position:fixed;inset:0;background:rgba(15,23,42,0.55);backdrop-filter:blur(5px);z-index:3000;justify-content:flex-start">
    <div style="width:min(440px,100%);height:100%;background:#FFF;padding:28px 26px;overflow-y:auto;box-shadow:var(--shadow-lg);display:flex;flex-direction:column;gap:16px">
        <div style="display:flex;justify-content:space-between;align-items:center">
            <h3 style="font-size:1.35rem">Select Delivery Location</h3>
            <button type="button" class="btn btn-outline btn-sm" onclick="closeLocationModal()">✕</button>
        </div>

        <!-- Live Area / Address Search -->
        <div style="position:relative">
            <input type="text" id="locSearchInput" class="input" placeholder="Search for area, street name, city..." autocomplete="off" oninput="searchPlacesLive('<%= ctx %>', this.value)">
            <div id="locSearchResults" class="search-dd-box" style="top:calc(100% + 6px)"></div>
        </div>

        <!-- GPS Button -->
        <button type="button" class="btn btn-primary" style="width:100%" onclick="detectGpsLocation('<%= ctx %>')">
            📡 Detect My Location (GPS)
        </button>
        <div id="gpsStatusMsg" class="muted" style="font-size:0.82rem;text-align:center"></div>

        <!-- Draggable Map Pin Picker + Reverse Geocoding -->
        <div style="border:1px solid var(--border);border-radius:14px;overflow:hidden;background:var(--canvas)">
            <div id="locPickerMap" style="height:195px;width:100%"></div>
            <div style="padding:10px 12px;display:flex;flex-direction:column;gap:8px;background:#FFF">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px">
                    <div id="pinnedAddrPreview" style="font-size:0.82rem;font-weight:700;color:var(--ink)">Drag pin to refine exact delivery spot</div>
                    <span id="pinnedCoordsBadge" class="muted" style="font-size:0.72rem;white-space:nowrap"></span>
                </div>
                <button type="button" id="confirmPinnedLocBtn" class="btn btn-dark btn-sm" style="width:100%" onclick="confirmPinnedLocation('<%= ctx %>')">
                    Confirm Pinned Location &amp; Deliver Here
                </button>
            </div>
        </div>

        <!-- Saved Delivery Addresses (when logged in) -->
        <% if (navUser != null) { %>
        <div style="border-top:1px solid var(--border);padding-top:14px">
            <div class="muted" style="font-size:0.74rem;font-weight:800;text-transform:uppercase;margin-bottom:8px">Saved Addresses</div>
            <% if (!navAddresses.isEmpty()) { %>
                <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:12px">
                <% for (Address addr : navAddresses) { %>
                    <form action="<%= ctx %>/location" method="post" style="margin:0">
                        <input type="hidden" name="action" value="selectAddress">
                        <input type="hidden" name="addressId" value="<%= addr.getAddressId() %>">
                        <button type="submit" style="width:100%;text-align:left;background:<%= addr.isDefaultAddress() ? "var(--brand-soft)" : "#FFF" %>;border:1.5px solid <%= addr.isDefaultAddress() ? "var(--brand)" : "var(--border)" %>;border-radius:12px;padding:10px 12px;cursor:pointer;font-family:inherit">
                            <div style="display:flex;justify-content:space-between;align-items:center">
                                <strong><%= ValidationUtil.escapeHtml(addr.getLabel()) %></strong>
                                <% if (addr.isDefaultAddress()) { %><span class="status-chip status-DELIVERED">Active</span><% } %>
                            </div>
                            <div class="muted" style="font-size:0.8rem"><%= ValidationUtil.escapeHtml(addr.getFormattedAddress()) %></div>
                        </button>
                    </form>
                <% } %>
                </div>
            <% } %>

            <!-- Add New Address Inline -->
            <details style="background:var(--canvas);border:1px solid var(--border);border-radius:12px;padding:10px 12px">
                <summary style="font-weight:800;font-size:0.88rem;cursor:pointer;color:var(--brand)">+ Add &amp; Save Pinned Address to Book</summary>
                <form action="<%= ctx %>/location" method="post" style="margin-top:12px;display:flex;flex-direction:column;gap:8px">
                    <input type="hidden" name="action" value="saveAddress">
                    <input type="hidden" name="lat" id="navPinLat" value="<%= session.getAttribute("userLat") != null ? session.getAttribute("userLat") : "12.9166" %>">
                    <input type="hidden" name="lng" id="navPinLng" value="<%= session.getAttribute("userLng") != null ? session.getAttribute("userLng") : "77.6101" %>">
                    <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
                        <select name="label" class="select"><option value="Home">Home</option><option value="Work">Work</option><option value="Other">Other</option></select>
                        <input type="text" name="postalCode" id="navPinPincode" class="input" placeholder="PIN Code" required>
                    </div>
                    <input type="text" name="streetAddress" id="navPinLine1" class="input" placeholder="Flat / House / Street Address" required>
                    <input type="text" name="landmark" id="navPinLandmark" class="input" placeholder="Area / Landmark (e.g. Indiranagar)" required>
                    <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
                        <input type="text" name="city" id="navPinCity" class="input" value="<%= ValidationUtil.escapeHtml(activeCity) %>" placeholder="City" required>
                        <input type="text" name="state" id="navPinState" class="input" value="Karnataka" placeholder="State" required>
                    </div>
                    <button type="submit" class="btn btn-dark btn-sm">Save &amp; Deliver Here</button>
                </form>
            </details>
        </div>
        <% } %>

        <!-- Popular Areas / Cities -->
        <div style="border-top:1px solid var(--border);padding-top:14px">
            <div class="muted" style="font-size:0.74rem;font-weight:800;text-transform:uppercase;margin-bottom:8px">Popular Hubs</div>
            <div style="display:flex;gap:8px;flex-wrap:wrap">
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Bengaluru','BTM Layout',12.9166,77.6101)">BTM Layout</button>
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Bengaluru','Koramangala',12.9352,77.6245)">Koramangala</button>
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Bengaluru','Indiranagar',12.9784,77.6408)">Indiranagar</button>
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Bengaluru','HSR Layout',12.9121,77.6446)">HSR Layout</button>
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Bengaluru','Whitefield',12.9698,77.7499)">Whitefield</button>
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Mumbai','Bandra West',19.0596,72.8295)">Mumbai</button>
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Hyderabad','Hitech City',17.4435,78.3772)">Hyderabad</button>
                <button type="button" class="btn btn-outline btn-sm" onclick="setAreaLocation('<%= ctx %>','Delhi NCR','Connaught Place',28.6315,77.2167)">Delhi NCR</button>
            </div>
        </div>
    </div>
</div>

<div id="toast-container"></div>

<main id="main-content" class="container" style="padding-top:12px">
    <% if (flashSuccess != null) { %>
        <div class="alert alert-success"><%= ValidationUtil.escapeHtml(flashSuccess) %></div>
    <% } %>
    <% if (flashError != null) { %>
        <div class="alert alert-error"><%= ValidationUtil.escapeHtml(flashError) %></div>
    <% } %>
    <% if (request.getAttribute("error") != null) { %>
        <div class="alert alert-error"><%= ValidationUtil.escapeHtml(String.valueOf(request.getAttribute("error"))) %></div>
    <% } %>
