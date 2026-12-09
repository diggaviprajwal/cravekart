<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, com.fooddelivery.model.Restaurant, com.fooddelivery.model.MenuItem, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "CraveKart — Discover & Order the Best Food Near You");
    List<Restaurant> restaurants = (List<Restaurant>) request.getAttribute("restaurants");
    List<MenuItem> trendingDishes = (List<MenuItem>) request.getAttribute("trendingDishes");
    Map<Integer, Double> distanceMap = (Map<Integer, Double>) request.getAttribute("distanceMap");
    Map<Integer, Integer> etaMap = (Map<Integer, Integer>) request.getAttribute("etaMap");
    Map<Integer, Boolean> serviceableMap = (Map<Integer, Boolean>) request.getAttribute("serviceableMap");
    if (distanceMap == null) distanceMap = Collections.emptyMap();
    if (etaMap == null) etaMap = Collections.emptyMap();
    if (serviceableMap == null) serviceableMap = Collections.emptyMap();
    double homeUserLat = (request.getAttribute("userLat") instanceof Double) ? (Double) request.getAttribute("userLat") : 12.9166;
    double homeUserLng = (request.getAttribute("userLng") instanceof Double) ? (Double) request.getAttribute("userLng") : 77.6101;
    String keyword = (String) request.getAttribute("keyword");
    String selectedCuisine = (String) request.getAttribute("selectedCuisine");
    List<String> selectedCuisines = (List<String>) request.getAttribute("selectedCuisines");
    if (selectedCuisines == null) selectedCuisines = Collections.emptyList();
    String selectedDiet = (String) request.getAttribute("selectedDiet");
    if (selectedDiet == null) selectedDiet = "all";
    String selectedSort = (String) request.getAttribute("selectedSort");
    if (selectedSort == null) selectedSort = "relevance";
    String selectedCity = (String) request.getAttribute("selectedCity");
    if (selectedCity == null) selectedCity = "All";
    String selectedCost = (String) request.getAttribute("selectedCost");
    if (selectedCost == null) selectedCost = "";
    double selectedRating = (request.getAttribute("selectedRating") instanceof Double) ? (Double) request.getAttribute("selectedRating") : 0.0;
    boolean openOnly = Boolean.TRUE.equals(request.getAttribute("openOnly"));
    boolean fastOnly = Boolean.TRUE.equals(request.getAttribute("fastOnly"));
    boolean topRated = Boolean.TRUE.equals(request.getAttribute("topRated"));
    boolean under200 = Boolean.TRUE.equals(request.getAttribute("under200"));
    boolean vegOnly = Boolean.TRUE.equals(request.getAttribute("vegOnly"));
    boolean offersOnly = Boolean.TRUE.equals(request.getAttribute("offersOnly"));
    boolean freeDeliveryOnly = Boolean.TRUE.equals(request.getAttribute("freeDeliveryOnly"));
    boolean newOnly = Boolean.TRUE.equals(request.getAttribute("newOnly"));
    boolean savedOnly = Boolean.TRUE.equals(request.getAttribute("savedOnly"));
    double maxDist = (request.getAttribute("maxDistanceKm") instanceof Double) ? (Double) request.getAttribute("maxDistanceKm") : 0.0;
    int totalCount = (request.getAttribute("totalCount") instanceof Integer) ? (Integer) request.getAttribute("totalCount") : (restaurants != null ? restaurants.size() : 0);
    int pureVegCount = (request.getAttribute("pureVegCount") instanceof Integer) ? (Integer) request.getAttribute("pureVegCount") : 0;
    int nonVegCount = (request.getAttribute("nonVegCount") instanceof Integer) ? (Integer) request.getAttribute("nonVegCount") : 0;
    int currentPage = (request.getAttribute("currentPage") instanceof Integer) ? (Integer) request.getAttribute("currentPage") : 1;
    int totalPages = (request.getAttribute("totalPages") instanceof Integer) ? (Integer) request.getAttribute("totalPages") : 1;
    List<String> allCuisinesList = (List<String>) request.getAttribute("allCuisinesList");
    if (allCuisinesList == null) allCuisinesList = Collections.emptyList();
    boolean craveOneActive = Boolean.TRUE.equals(session.getAttribute("craveOneActive"));
    String ctx = request.getContextPath();

    // Base query URL helper keeping combinable filters across toggle links
    Map<String, String> baseFilterParams = new LinkedHashMap<>();
    if (keyword != null && !keyword.isBlank()) baseFilterParams.put("q", keyword);
    if (selectedCuisine != null && !"All".equalsIgnoreCase(selectedCuisine)) baseFilterParams.put("cuisine", selectedCuisine);
    if (!"All".equalsIgnoreCase(selectedCity)) baseFilterParams.put("city", selectedCity);
    if (!"all".equalsIgnoreCase(selectedDiet)) baseFilterParams.put("diet", selectedDiet);
    if (fastOnly) baseFilterParams.put("fast", "true");
    if (topRated || selectedRating > 0) baseFilterParams.put("rating", selectedRating > 0 ? String.valueOf(selectedRating) : "4.6");
    if (under200) baseFilterParams.put("under200", "true");
    if (!selectedCost.isBlank()) baseFilterParams.put("cost", selectedCost);
    if (offersOnly) baseFilterParams.put("offers", "true");
    if (freeDeliveryOnly) baseFilterParams.put("freeDelivery", "true");
    if (openOnly) baseFilterParams.put("openOnly", "true");
    if (newOnly) baseFilterParams.put("newOnly", "true");
    if (savedOnly) baseFilterParams.put("saved", "true");
    if (maxDist > 0) baseFilterParams.put("distance", String.valueOf((int) maxDist));
    if (!"relevance".equalsIgnoreCase(selectedSort)) baseFilterParams.put("sort", selectedSort);

    String[][] mindCategories = {
        {"All",          "All Food",     "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=400&q=80"},
        {"Biryani",      "Biryani",      "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=400&q=80"},
        {"Pizzas",       "Pizzas",       "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=400&q=80"},
        {"Burgers",      "Burgers",      "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=400&q=80"},
        {"Bakery",       "Cakes",        "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=400&q=80"},
        {"South Indian", "Dosa & Idli",  "https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=400&q=80"},
        {"Chinese",      "Chinese",      "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=400&q=80"},
        {"Momos",        "Momos",        "https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=400&q=80"},
        {"Wraps",        "Rolls & Wraps","https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=400&q=80"},
        {"Waffle",       "Waffles",      "https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=400&q=80"},
        {"Healthy",      "Healthy Bowls","https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=400&q=80"},
        {"Ice Cream",    "Ice Cream",    "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=400&q=80"}
    };

    String[][] bestCuisines = {
        {"Biryani", "Biryani Restaurants Near Me"},
        {"Pizzas", "Artisanal Pizzas Near Me"},
        {"Burgers", "Gourmet Burgers Near Me"},
        {"South Indian", "South Indian Kitchens"},
        {"Chinese", "Chinese & Asian Bowls"},
        {"Bakery", "Cakes & Patisseries"},
        {"Healthy", "Salads & Protein Bowls"},
        {"Ice Cream", "Ice Cream & Desserts"}
    };
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<%
    String homeArea = (String) session.getAttribute("activeArea");
    String homeCity = (String) session.getAttribute("activeCity");
    String locationDisplay = (homeArea != null && !homeArea.isBlank())
            ? (homeArea + ", " + (homeCity != null ? homeCity : ""))
            : "your neighborhood";
%>

<!-- Session Splash Curtain (Progressively Enhanced Fail-Safe) -->
<div id="ckSplashCurtain" class="ck-splash" style="display:none;position:fixed;inset:0;z-index:5000" aria-hidden="true">
    <div class="ck-steam-row"><span class="ck-steam-wisp"></span><span class="ck-steam-wisp"></span><span class="ck-steam-wisp"></span></div>
    <svg class="ck-splash-plate" width="92" height="92" viewBox="0 0 96 96" fill="none">
        <circle cx="48" cy="48" r="44" fill="#FF5200"/>
        <circle cx="48" cy="48" r="34" fill="#FFF8F1"/>
        <circle cx="48" cy="48" r="24" fill="#FFEFE0" stroke="#FC8019" stroke-width="2" stroke-dasharray="6 4"/>
    </svg>
    <div style="font-family:'Outfit',sans-serif;font-size:1.55rem;font-weight:900">Crave<span style="color:#FC8019">Kart</span></div>
    <div style="font-size:0.86rem;opacity:0.8;letter-spacing:0.04em">Food you can almost taste.</div>
</div>
<script>
(function(){
    var sp = document.getElementById('ckSplashCurtain');
    if (!sp) return;
    if (!sessionStorage.getItem('ck_splash_seen') && !(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)) {
        sp.style.display = 'flex';
        setTimeout(function(){ if (sp && sp.parentNode) sp.classList.add('hide'); setTimeout(function(){ if (sp && sp.parentNode) sp.remove(); }, 760); }, 720);
    }
})();
</script>

<!-- Time & Mood Greeting Bar -->
<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin:4px 0 12px">
    <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
        <span id="smartTimeGreeting" style="font-family:'Outfit',sans-serif;font-weight:800;font-size:1.05rem">🍽️ Hungry? Same.</span>
        <span id="smartWeatherTag" class="ribbon-shimmer">✨ Peak Flavour Hour · <%= ValidationUtil.escapeHtml(locationDisplay) %></span>
    </div>
    <a href="<%= ctx %>/restaurants?fast=true" class="muted" style="font-size:0.82rem;font-weight:700">⚡ Express Kitchens under 25m →</a>
</div>

<!-- Slow-Mo Full-Bleed Culinary Video Hero Banner + Floating Ingredient Parallax -->
<section class="hero-slider-shell" id="heroSlider">
    <div class="hero-slider-track">
        <button type="button" id="heroMotionToggle" class="hero-motion-btn" onclick="toggleHeroMotion()" title="Pause or resume slow-motion kitchen reel">⏸ Slow-Mo 0.65x</button>

        <div class="hero-float-ingredients" aria-hidden="true">
            <span class="hero-float-item" style="top:14%;right:8%">🍅</span>
            <span class="hero-float-item" style="top:58%;right:14%;animation-delay:0.8s">🌿</span>
            <span class="hero-float-item" style="top:26%;right:22%;animation-delay:1.5s">🌶️</span>
            <span class="hero-float-item" style="bottom:20%;right:6%;animation-delay:2.1s">🧀</span>
        </div>

        <!-- Slide 1 -->
        <div class="hero-slide active">
            <img class="hero-slide-bg" src="https://assets.mixkit.co/videos/47555/47555-thumb-720-0.jpg" alt="Super Slow Motion Flying Asian Wok Meal">
            <video class="hero-video-bg" autoplay muted loop playsinline preload="auto" poster="https://assets.mixkit.co/videos/47555/47555-thumb-720-0.jpg">
                <source src="https://www.shutterstock.com/shutterstock/videos/3660746229/preview/stock-footage-super-slow-motion-of-flying-asian-meal-with-vegetable-and-prawns-into-wok-pan-filmed-on-high-speed.webm" type="video/webm">
                <source src="https://assets.mixkit.co/videos/46660/46660-720.mp4" type="video/mp4">
            </video>
            <div class="hero-slide-scrim"></div>
            <div class="hero-slide-content">
                <div class="hero-dialogue-pill">🔥 Wok-Tossed Fresh · <%= ValidationUtil.escapeHtml(locationDisplay) %></div>
                <h1 class="word-reveal"><span><em>Food</em></span> <span><em>you</em></span> <span><em>can</em></span> <span><em class="editorial-accent">almost</em></span> <span><em>taste.</em></span></h1>
                <p class="hero-sub">Piping hot wok bowls, smoky tandoor plates &amp; craft pizzas delivered live to your door in ~20 mins.</p>
                <div class="hero-cta-row">
                    <a href="<%= ctx %>/restaurants?cuisine=Biryani" class="btn btn-primary">Explore Specials →</a>
                    <button type="button" class="hero-offer-pill" onclick="copyPromoCode('CRAVE100')">Flat ₹100 OFF · Code CRAVE100</button>
                </div>
            </div>
        </div>

        <!-- Slide 2 -->
        <div class="hero-slide">
            <img class="hero-slide-bg" src="https://assets.mixkit.co/videos/42478/42478-thumb-720-0.jpg" alt="Chef Tossing Cheese on Pizza">
            <video class="hero-video-bg" muted loop playsinline preload="metadata" poster="https://assets.mixkit.co/videos/42478/42478-thumb-720-0.jpg">
                <source src="https://assets.mixkit.co/videos/42478/42478-720.mp4" type="video/mp4">
            </video>
            <div class="hero-slide-scrim"></div>
            <div class="hero-slide-content">
                <div class="hero-dialogue-pill">🍕 Wood-Fired Ovens · Pure Mozzarella</div>
                <h1>Hand-Tossed Sourdough &amp; <span class="editorial-accent">Molten</span> Cheese Pulls.</h1>
                <p class="hero-sub">Artisanal crusts generously topped with aged mozzarella and herb tomato sauce, baked fresh to order.</p>
                <div class="hero-cta-row">
                    <a href="<%= ctx %>/restaurants?cuisine=Pizzas" class="btn btn-primary">Order Pizzas →</a>
                    <button type="button" class="hero-offer-pill" onclick="copyPromoCode('WELCOME50')">25% OFF · Code WELCOME50</button>
                </div>
            </div>
        </div>

        <!-- Slide 3 -->
        <div class="hero-slide">
            <img class="hero-slide-bg" src="https://assets.mixkit.co/videos/47159/47159-thumb-720-3.jpg" alt="Crispy Fries Falling Next to Burger">
            <video class="hero-video-bg" muted loop playsinline preload="metadata" poster="https://assets.mixkit.co/videos/47159/47159-thumb-720-3.jpg">
                <source src="https://assets.mixkit.co/videos/47159/47159-720.mp4" type="video/mp4">
            </video>
            <div class="hero-slide-scrim"></div>
            <div class="hero-slide-content">
                <div class="hero-dialogue-pill">🍔 Express Burgers &amp; Crispy Sides</div>
                <h1>Double Smash Burgers &amp; <span class="editorial-accent">Golden</span> Fries.</h1>
                <p class="hero-sub">Seared smash patties and crisp sea-salt fries — explore pocket combos under ₹199.</p>
                <div class="hero-cta-row">
                    <a href="<%= ctx %>/restaurants?under200=true" class="btn btn-primary">Meals Under ₹199 →</a>
                    <a href="<%= ctx %>/restaurants?fast=true" class="hero-offer-pill">⚡ Express ≤ 25 mins</a>
                </div>
            </div>
        </div>

        <!-- Slide 4 -->
        <div class="hero-slide">
            <img class="hero-slide-bg" src="https://assets.mixkit.co/active_storage/video_items/100268/1722627967/100268-video-thumb-720-0.jpg" alt="Powdered Sugar Falling on Warm Donut">
            <video class="hero-video-bg" muted loop playsinline preload="metadata" poster="https://assets.mixkit.co/active_storage/video_items/100268/1722627967/100268-video-thumb-720-0.jpg">
                <source src="https://assets.mixkit.co/active_storage/video_items/100268/1722627967/100268-video-720.mp4" type="video/mp4">
            </video>
            <div class="hero-slide-scrim"></div>
            <div class="hero-slide-content">
                <div class="hero-dialogue-pill">🍰 Freshly Baked · Sweet Indulgence</div>
                <h1>Warm Belgian <span class="editorial-accent">Waffles</span>, Cakes &amp; Gelato.</h1>
                <p class="hero-sub">Dark chocolate ganache, flaky croissants, and thick shakes from top local patisseries.</p>
                <div class="hero-cta-row">
                    <a href="<%= ctx %>/restaurants?cuisine=Bakery" class="btn btn-primary">Explore Desserts →</a>
                    <button type="button" class="hero-offer-pill" onclick="copyPromoCode('FREEDEL')">Zero Delivery · Code FREEDEL</button>
                </div>
            </div>
        </div>

        <button type="button" class="hero-arrow prev" onclick="nextHeroSlide(-1)" aria-label="Previous slide">‹</button>
        <button type="button" class="hero-arrow next" onclick="nextHeroSlide(1)" aria-label="Next slide">›</button>

        <div class="hero-dots">
            <button type="button" class="hero-dot active" onclick="goToHeroSlide(0)" aria-label="Slide 1"></button>
            <button type="button" class="hero-dot" onclick="goToHeroSlide(1)" aria-label="Slide 2"></button>
            <button type="button" class="hero-dot" onclick="goToHeroSlide(2)" aria-label="Slide 3"></button>
            <button type="button" class="hero-dot" onclick="goToHeroSlide(3)" aria-label="Slide 4"></button>
        </div>
    </div>

    <!-- Floating Search Bar overlapping Hero bottom edge -->
    <div class="hero-floating-search">
        <div class="spotlight-wrap" style="max-width:100%">
            <form action="<%= ctx %>/restaurants" method="get" class="spotlight-search" style="box-shadow:var(--shadow-4)" onsubmit="saveRecentSearch()">
                <input type="text" name="q" id="spotlightSearchInput" autocomplete="off" value="<%= ValidationUtil.escapeHtml(keyword) %>" placeholder="Search biryani, wood-fired pizza, dumplings or cafes...">
                <button type="button" id="voiceSearchBtn" class="btn btn-outline btn-sm" style="border:none;font-size:1.1rem;padding:6px 10px" onclick="startVoiceSearch()" title="Voice Search">🎙️</button>
                <button type="submit" class="btn btn-primary">Find Food</button>
            </form>
            <div id="searchDropdown" class="search-dd-box"></div>
        </div>
    </div>
</section>

<!-- 7-Mood Engine (Retints Page Accent & FLIP Reorders Kitchens) -->
<section style="margin-bottom:20px" aria-label="Mood Engine">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:6px">
        <strong style="font-size:0.9rem">🎭 What's your food mood right now?</strong>
        <button type="button" class="btn btn-outline btn-sm" style="min-height:34px;padding:4px 12px;font-size:0.78rem" onclick="document.getElementById('tasteProfileCard').style.display=document.getElementById('tasteProfileCard').style.display==='none'?'block':'none'">🎛️ Tune Taste Profile</button>
    </div>
    <div class="mood-rail">
        <button type="button" class="mood-pill active" onclick="selectMood('', this)">🔥 Comfort</button>
        <button type="button" class="mood-pill" onclick="selectMood('hurry', this)">⚡ In a Hurry</button>
        <button type="button" class="mood-pill" onclick="selectMood('sweet', this)">🍰 Sweet Tooth</button>
        <button type="button" class="mood-pill" onclick="selectMood('light', this)">🥗 Clean &amp; Light</button>
        <button type="button" class="mood-pill" onclick="selectMood('budget', this)">🪙 Pocket Friendly</button>
        <button type="button" class="mood-pill" onclick="selectMood('latenight', this)">🌙 Midnight Feast</button>
        <button type="button" class="mood-pill" onclick="selectMood('party', this)">🎉 Group Party</button>
    </div>

    <!-- Collapsible Taste Profile Tuner -->
    <div id="tasteProfileCard" class="card card-pad" style="display:none;margin-top:8px">
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:16px;align-items:center">
            <div>
                <label class="form-label" style="font-size:0.8rem">🌶️ Spice Tolerance: <strong id="tpSpiceLabel">Medium</strong></label>
                <input type="range" min="1" max="3" value="2" id="tpSpiceRange" style="width:100%" oninput="updateTasteProfile()">
            </div>
            <div>
                <label class="form-label" style="font-size:0.8rem">💰 Target Meal Min: <strong>₹<span id="tpBudgetLabel">200</span></strong></label>
                <input type="range" min="100" max="400" step="50" value="200" id="tpBudgetRange" style="width:100%" oninput="updateTasteProfile()">
            </div>
            <div>
                <label class="ck-switch"><input type="checkbox" id="tpVegCheck" onchange="updateTasteProfile()"><span class="ck-switch-track"><span class="ck-switch-thumb"></span></span> <strong>Pure Veg Match Boost</strong></label>
            </div>
        </div>
    </div>
</section>

<!-- Order Again Strip -->
<%
    List<Map<String, Object>> orderAgainOrders = (List<Map<String, Object>>) request.getAttribute("orderAgainOrders");
    List<MenuItem> under200Dishes = (List<MenuItem>) request.getAttribute("under200Dishes");
    if (orderAgainOrders != null && !orderAgainOrders.isEmpty()) {
%>
<div class="sw-section-head" style="margin-top:8px">
    <h2 class="sw-section-title">🔁 Order Again (One-Tap Reorder)</h2>
</div>
<div class="trending-row" style="margin-bottom:24px">
    <% for (Map<String, Object> oa : orderAgainOrders) { %>
    <div class="trending-card" style="width:230px">
        <div class="trending-card-body">
            <div>
                <div class="muted" style="font-size:0.74rem;font-weight:700">Order #<%= oa.get("orderId") %></div>
                <strong style="font-size:0.96rem"><%= ValidationUtil.escapeHtml(String.valueOf(oa.get("restaurantName"))) %></strong>
            </div>
            <div style="display:flex;justify-content:space-between;align-items:center">
                <strong>₹<%= oa.get("grandTotal") %></strong>
                <form action="<%= ctx %>/orders" method="post" style="margin:0">
                    <input type="hidden" name="action" value="reorder">
                    <input type="hidden" name="orderId" value="<%= oa.get("orderId") %>">
                    <button type="submit" class="btn btn-primary btn-sm">↻ Reorder</button>
                </form>
            </div>
        </div>
    </div>
    <% } %>
</div>
<% } %>

<!-- Craving Circles -->
<div class="sw-section-head">
    <h2 class="sw-section-title">What's on your mind?</h2>
    <div class="sw-carousel-controls">
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('mindRow', -380)" aria-label="Scroll left">←</button>
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('mindRow', 380)" aria-label="Scroll right">→</button>
    </div>
</div>

<%!
    private String ckFilterUrl(String ctx, Map<String, String> base, String overrideKey, String overrideVal) {
        Map<String, String> copy = new java.util.LinkedHashMap<>(base);
        if (overrideKey != null) {
            if (overrideVal == null || overrideVal.isBlank() || "all".equalsIgnoreCase(overrideVal) && ("diet".equals(overrideKey) || "cuisine".equals(overrideKey))) {
                copy.remove(overrideKey);
            } else {
                copy.put(overrideKey, overrideVal);
            }
        }
        StringBuilder sb = new StringBuilder(ctx).append("/restaurants");
        boolean first = true;
        for (Map.Entry<String, String> e : copy.entrySet()) {
            sb.append(first ? "?" : "&");
            first = false;
            try {
                sb.append(java.net.URLEncoder.encode(e.getKey(), "UTF-8"))
                  .append("=")
                  .append(java.net.URLEncoder.encode(e.getValue(), "UTF-8"));
            } catch (Exception ignored) {}
        }
        return sb.toString();
    }
    private String ckToggleUrl(String ctx, Map<String, String> base, String key, String activeVal) {
        boolean isSet = base.containsKey(key) && (activeVal == null || activeVal.equalsIgnoreCase(base.get(key)));
        return ckFilterUrl(ctx, base, key, isSet ? null : activeVal);
    }
%>

<div class="sw-mind-row" id="mindRow">
    <% for (String[] cat : mindCategories) {
        boolean isActive = cat[0].equalsIgnoreCase(selectedCuisine);
        String url = ckFilterUrl(ctx, baseFilterParams, "cuisine", "All".equalsIgnoreCase(cat[0]) ? null : cat[0]);
    %>
        <a href="<%= url %>" class="sw-mind-item <%= isActive ? "active" : "" %>">
            <div class="sw-mind-circle">
                <img src="<%= cat[2] %>" alt="<%= cat[1] %>" loading="lazy" onerror="this.src='https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'">
            </div>
            <span class="sw-mind-label"><%= cat[1] %></span>
        </a>
    <% } %>
</div>

<!-- Trending Dishes + Live Popular Now Ticker -->
<% if (trendingDishes != null && !trendingDishes.isEmpty()) { %>
<div class="ck-marquee" aria-label="Popular dishes right now">
    <div class="ck-marquee-track">
        <% for (int pass = 0; pass < 2; pass++) {
            for (MenuItem mt : trendingDishes) { %>
                <a href="<%= ctx %>/restaurant?id=<%= mt.getRestaurantId() %>#dish-<%= mt.getItemId() %>" style="color:inherit;text-decoration:none">🔥 <strong><%= ValidationUtil.escapeHtml(mt.getName()) %></strong> · ₹<%= mt.getPrice() %></a>
        <%  }
        } %>
    </div>
</div>

<div class="sw-section-head">
    <h2 class="sw-section-title">🔥 Trending Dishes Near You</h2>
    <div class="sw-carousel-controls">
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('trendingDishRow', -360)" aria-label="Scroll left">←</button>
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('trendingDishRow', 360)" aria-label="Scroll right">→</button>
    </div>
</div>
<div class="trending-row" id="trendingDishRow">
    <% int tRank = 1;
       for (MenuItem td : trendingDishes) {
        String dImg = (td.getImageUrl() != null && !td.getImageUrl().isBlank()) ? td.getImageUrl() : "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80";
        if (!dImg.startsWith("http") && !dImg.startsWith("/")) dImg = ctx + "/" + dImg;
        String jsSafeDishName = td.getName() != null ? td.getName().replace("\\", "\\\\").replace("'", "\\'") : "Dish";
    %>
    <div class="trending-card shine-sweep" style="position:relative">
        <span class="ribbon-shimmer" style="position:absolute;top:8px;left:8px;z-index:2">#<%= tRank++ %> Trending</span>
        <a href="<%= ctx %>/restaurant?id=<%= td.getRestaurantId() %>#dish-<%= td.getItemId() %>">
            <img src="<%= ValidationUtil.escapeHtml(dImg) %>" alt="<%= ValidationUtil.escapeHtml(td.getName()) %>" loading="lazy" onerror="this.src='https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'">
        </a>
        <div class="trending-card-body">
            <div>
                <div style="display:flex;align-items:center;gap:6px;margin-bottom:3px">
                    <span class="veg-mark <%= td.isVeg() ? "" : "nonveg" %>"></span>
                    <span class="muted" style="font-size:0.74rem;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis"><%= ValidationUtil.escapeHtml(td.getCategoryName()) %></span>
                </div>
                <a href="<%= ctx %>/restaurant?id=<%= td.getRestaurantId() %>#dish-<%= td.getItemId() %>" style="font-weight:800;font-size:0.95rem;color:var(--ink);display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">
                    <%= ValidationUtil.escapeHtml(td.getName()) %>
                </a>
            </div>
            <div style="display:flex;align-items:center;justify-content:space-between;gap:8px">
                <strong style="font-size:0.98rem;color:var(--ink)">₹<%= td.getPrice() %></strong>
                <button type="button" class="sw-add-btn" style="padding:6px 14px;font-size:0.8rem" onclick="addToCartAjax('<%= ctx %>', <%= td.getItemId() %>, '<%= jsSafeDishName %>', this)">+ ADD</button>
            </div>
        </div>
    </div>
    <% } %>
</div>
<% } %>

<!-- Under ₹200 Strip -->
<% if (under200Dishes != null && !under200Dishes.isEmpty()) { %>
<div class="sw-section-head">
    <h2 class="sw-section-title">💎 Top Rated Dishes Under ₹200</h2>
    <div class="sw-carousel-controls">
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('under200Row', -360)" aria-label="Scroll left">←</button>
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('under200Row', 360)" aria-label="Scroll right">→</button>
    </div>
</div>
<div class="trending-row" id="under200Row">
    <% for (MenuItem u2 : under200Dishes) {
        String dImg = (u2.getImageUrl() != null && !u2.getImageUrl().isBlank()) ? u2.getImageUrl() : "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80";
        if (!dImg.startsWith("http") && !dImg.startsWith("/")) dImg = ctx + "/" + dImg;
        String jsSafeName = u2.getName() != null ? u2.getName().replace("\\", "\\\\").replace("'", "\\'") : "Dish";
    %>
    <div class="trending-card shine-sweep">
        <a href="<%= ctx %>/restaurant?id=<%= u2.getRestaurantId() %>#dish-<%= u2.getItemId() %>">
            <img src="<%= ValidationUtil.escapeHtml(dImg) %>" alt="<%= ValidationUtil.escapeHtml(u2.getName()) %>" loading="lazy" onerror="this.src='https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'">
        </a>
        <div class="trending-card-body">
            <div>
                <div style="display:flex;align-items:center;gap:6px;margin-bottom:3px">
                    <span class="veg-mark <%= u2.isVeg() ? "" : "nonveg" %>"></span>
                    <span class="muted" style="font-size:0.74rem;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis"><%= ValidationUtil.escapeHtml(u2.getCategoryName()) %></span>
                </div>
                <a href="<%= ctx %>/restaurant?id=<%= u2.getRestaurantId() %>#dish-<%= u2.getItemId() %>" style="font-weight:800;font-size:0.95rem;color:var(--ink);display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">
                    <%= ValidationUtil.escapeHtml(u2.getName()) %>
                </a>
            </div>
            <div style="display:flex;align-items:center;justify-content:space-between;gap:8px">
                <strong style="font-size:0.98rem;color:var(--green-dark)">₹<%= u2.getPrice() %></strong>
                <button type="button" class="sw-add-btn" style="padding:6px 14px;font-size:0.8rem" onclick="addToCartAjax('<%= ctx %>', <%= u2.getItemId() %>, '<%= jsSafeName %>', this)">+ ADD</button>
            </div>
        </div>
    </div>
    <% } %>
</div>
<% } %>

<% if (baseFilterParams.isEmpty()) { %>
<!-- Bento Deals Grid (CraveOne VIP + Clickable Ticket Coupons) -->
<section class="bento-grid" aria-label="Deals and CraveOne VIP">
    <div class="card card-pad bento-span-6" style="background:linear-gradient(135deg,#1F140E 0%,#3A1B0D 100%);color:#FFF;border:none;display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap">
        <div>
            <span class="vip-badge">👑 CRAVEONE VIP PASS</span>
            <h3 style="color:#FFF;margin:8px 0 4px;font-size:1.25rem"><%= craveOneActive ? "VIP Benefits Active!" : "Zero Delivery Fee + 10% Off" %></h3>
            <p style="margin:0;color:rgba(255,248,241,0.8);font-size:0.84rem">Free hyperlocal scooter delivery + extra VIP discount on every feast.</p>
        </div>
        <form method="post" action="<%= ctx %>/membership" style="margin:0">
            <input type="hidden" name="redirect" value="<%= ctx %>/restaurants">
            <button type="submit" class="btn btn-primary" style="background:linear-gradient(135deg,#F59E0B,#FBBF24);color:#1A120E"><%= craveOneActive ? "Manage VIP" : "Try Free →" %></button>
        </form>
    </div>

    <div class="promo-card bento-span-3" onclick="tearCouponCard(this,'CRAVE100')" style="cursor:pointer">
        <div><strong>Flat ₹100 Off</strong><div class="muted" style="font-size:0.78rem">Min ₹399 · Tap to apply</div></div>
        <span class="promo-code-badge">CRAVE100</span>
    </div>
    <div class="promo-card bento-span-3" onclick="tearCouponCard(this,'WELCOME50')" style="cursor:pointer">
        <div><strong>25% Off · ₹125 Cap</strong><div class="muted" style="font-size:0.78rem">Min ₹199 · Tap to apply</div></div>
        <span class="promo-code-badge">WELCOME50</span>
    </div>
</section>

<!-- Curated Collections -->
<div class="sw-section-head"><h2 class="sw-section-title">✨ Curated For This Moment</h2></div>
<div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(195px,1fr));gap:12px;margin-bottom:26px">
    <a href="<%= ctx %>/restaurants?cuisine=Biryani" class="card card-pad ck-curated-card" style="background:linear-gradient(135deg,#FFF0E5,#FFE2CE);border-color:rgba(255,82,0,0.2);color:#1A120E !important"><strong>☔ Rainy Day Comfort</strong><div style="font-size:0.78rem;color:#4A3B33">Warm biryani &amp; soups</div></a>
    <a href="<%= ctx %>/restaurants?under200=true" class="card card-pad ck-curated-card" style="background:linear-gradient(135deg,#FEF3C7,#FDE68A);border-color:rgba(217,119,6,0.2);color:#1A120E !important"><strong>💎 Feast Under ₹200</strong><div style="font-size:0.78rem;color:#4A3B33">Top rated budget hits</div></a>
    <a href="<%= ctx %>/restaurants?diet=veg" class="card card-pad ck-curated-card" style="background:linear-gradient(135deg,#DCFCE7,#BBF7D0);border-color:rgba(22,163,74,0.2);color:#1A120E !important"><strong>🟢 100% Pure Veg Kitchens</strong><div style="font-size:0.78rem;color:#15803D"><%= pureVegCount %> certified pure-veg places</div></a>
    <a href="<%= ctx %>/restaurants?fast=true" class="card card-pad ck-curated-card" style="background:linear-gradient(135deg,#E0F2FE,#BAE6FD);border-color:rgba(2,132,199,0.2);color:#1A120E !important"><strong>⚡ Late-Night &amp; Express</strong><div style="font-size:0.78rem;color:#0369A1">Hot bowls in ≤25 mins</div></a>
</div>
<% } %>

<!-- Band 2: Top restaurant chains -->
<%
    List<Restaurant> chainsList = (List<Restaurant>) request.getAttribute("chainShowcase");
    if (chainsList == null || chainsList.isEmpty()) chainsList = restaurants;
    if (baseFilterParams.isEmpty() && chainsList != null && !chainsList.isEmpty()) {
%>
<div class="sw-section-head">
    <h2 class="sw-section-title">Top restaurant chains</h2>
    <div class="sw-carousel-controls">
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('chainsRow', -580)" aria-label="Scroll left">←</button>
        <button type="button" class="sw-scroll-btn" onclick="scrollRow('chainsRow', 580)" aria-label="Scroll right">→</button>
    </div>
</div>

<div class="sw-chains-row" id="chainsRow">
    <% int chainIdx = 0;
       for (Restaurant r : chainsList) {
           if (chainIdx >= 12) break;
           String img = (r.getImageUrl() != null && !r.getImageUrl().isBlank()) ? r.getImageUrl() : "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80";
           if (!img.startsWith("http") && !img.startsWith("/")) img = ctx + "/" + img;
           String offerLabel = r.getOfferText();
           int dynEta = etaMap.getOrDefault(r.getRestaurantId(), r.getDeliveryTimeMins());
           double dynDist = distanceMap.getOrDefault(r.getRestaurantId(), 1.5);
           chainIdx++;
    %>
    <a href="<%= ctx %>/restaurant?id=<%= r.getRestaurantId() %>" class="sw-rest-card sw-chain-card">
        <div class="sw-rest-img-box">
            <img src="<%= ValidationUtil.escapeHtml(img) %>" alt="<%= ValidationUtil.escapeHtml(r.getName()) %>" onerror="this.src='https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'">
            <span class="sw-eta-pill"><%= dynEta %>–<%= dynEta + 5 %> mins · <%= dynDist %> km</span>
            <% if (offerLabel != null && !offerLabel.isBlank()) { %><span class="sw-offer-text"><%= ValidationUtil.escapeHtml(offerLabel) %></span><% } %>
            <% if (!r.isOpen()) { %><span class="sw-closed-overlay">CLOSED</span><% } %>
        </div>
        <div class="sw-rest-meta">
            <div class="sw-rest-name"><%= ValidationUtil.escapeHtml(r.getName()) %></div>
            <div class="sw-rating-eta">
                <span class="sw-star-circle">★</span>
                <span><%= r.getRating() %></span>
                <span>•</span>
                <span>Min ₹<%= r.getMinOrderAmount() %></span>
            </div>
            <div class="sw-rest-cuisine"><%= ValidationUtil.escapeHtml(r.getCuisineType()) %></div>
            <div class="sw-rest-locality"><%= ValidationUtil.escapeHtml(r.getAddress()) %>, <%= ValidationUtil.escapeHtml(r.getCity()) %></div>
        </div>
    </a>
    <% } %>
</div>
<% } %>

<!-- Band 3: All Restaurants Grid & Interactive Near Me Map -->
<div class="sw-section-head">
    <div>
        <h2 class="sw-section-title" style="margin:0">Restaurants delivering to <%= ValidationUtil.escapeHtml(locationDisplay) %></h2>
        <div class="muted" id="visibleRestCount" style="font-size:0.84rem;margin-top:2px">Showing <strong><%= restaurants != null ? restaurants.size() : 0 %></strong> of <strong><%= totalCount %></strong> matching kitchens</div>
    </div>
    <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
        <!-- Segmented All · Pure Veg · Non-Veg Control with Truthful Counts -->
        <div class="view-toggle-group" role="group" aria-label="Dietary Filter">
            <a href="<%= ckFilterUrl(ctx, baseFilterParams, "diet", null) %>" class="view-toggle-btn <%= "all".equalsIgnoreCase(selectedDiet) ? "active" : "" %>">All (<%= pureVegCount + nonVegCount %>)</a>
            <a href="<%= ckFilterUrl(ctx, baseFilterParams, "diet", "veg") %>" class="view-toggle-btn <%= "veg".equalsIgnoreCase(selectedDiet) ? "active" : "" %>" title="Only 100% Pure Veg kitchens"><span class="veg-mark" style="display:inline-block;vertical-align:middle;margin-right:4px"></span>Veg (<%= pureVegCount %>)</a>
            <a href="<%= ckFilterUrl(ctx, baseFilterParams, "diet", "nonveg") %>" class="view-toggle-btn <%= "nonveg".equalsIgnoreCase(selectedDiet) ? "active" : "" %>" title="Kitchens serving meat/poultry/egg dishes"><span class="veg-mark nonveg" style="display:inline-block;vertical-align:middle;margin-right:4px"></span>Non-Veg (<%= nonVegCount %>)</a>
        </div>
        <div class="view-toggle-group">
            <button type="button" id="btnListView" class="view-toggle-btn active" onclick="toggleExploreView('list')">☰ List</button>
            <button type="button" id="btnMapView" class="view-toggle-btn" onclick="toggleExploreView('map')">🗺 Map</button>
        </div>
    </div>
</div>

<!-- Combinable Sticky Filter Chips Bar + Sort -->
<div class="sw-filter-bar" id="stickyFilterBar" style="justify-content:space-between">
    <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
        <button type="button" class="sw-chip" style="cursor:pointer;font-family:inherit;font-weight:800" onclick="openCkSheet('allFiltersSheet')">⚙ All Filters</button>
        <a href="<%= ckToggleUrl(ctx, baseFilterParams, "fast", "true") %>" class="sw-chip <%= fastOnly ? "active" : "" %>">⚡ Fast ≤25m</a>
        <a href="<%= ckToggleUrl(ctx, baseFilterParams, "offers", "true") %>" class="sw-chip <%= offersOnly ? "active" : "" %>">🏷 Offers</a>
        <a href="<%= ckToggleUrl(ctx, baseFilterParams, "distance", "5") %>" class="sw-chip <%= maxDist > 0 ? "active" : "" %>">📍 Within 5 km</a>
        <a href="<%= ckToggleUrl(ctx, baseFilterParams, "under200", "true") %>" class="sw-chip <%= under200 ? "active" : "" %>">Under ₹199</a>
        <a href="<%= ckToggleUrl(ctx, baseFilterParams, "rating", "4.6") %>" class="sw-chip <%= topRated ? "active" : "" %>">Ratings 4.6+</a>
        <a href="<%= ckToggleUrl(ctx, baseFilterParams, "openOnly", "true") %>" class="sw-chip <%= openOnly ? "active" : "" %>">Open Now</a>
        <a href="<%= ckToggleUrl(ctx, baseFilterParams, "saved", "true") %>" id="favFilterBtn" class="sw-chip <%= savedOnly ? "active" : "" %>">❤️ Saved</a>
        <form action="<%= ctx %>/restaurants" method="get" style="display:inline-flex;align-items:center;gap:6px">
            <% for (Map.Entry<String, String> pe : baseFilterParams.entrySet()) {
                if ("sort".equals(pe.getKey())) continue; %>
                <input type="hidden" name="<%= ValidationUtil.escapeHtml(pe.getKey()) %>" value="<%= ValidationUtil.escapeHtml(pe.getValue()) %>">
            <% } %>
            <select name="sort" class="sw-chip" style="cursor:pointer;font-family:inherit" onchange="this.form.submit()">
                <option value="relevance" <%= "relevance".equals(selectedSort) ? "selected" : "" %>>Sort: Relevance</option>
                <option value="distance" <%= "distance".equals(selectedSort) ? "selected" : "" %>>Sort: Nearest Distance</option>
                <option value="fast" <%= "fast".equals(selectedSort) ? "selected" : "" %>>Sort: Delivery Time</option>
                <option value="rating" <%= "rating".equals(selectedSort) ? "selected" : "" %>>Sort: Rating (High–Low)</option>
                <option value="cost_asc" <%= ("cost_asc".equals(selectedSort) || "cost".equals(selectedSort)) ? "selected" : "" %>>Sort: Cost (Low–High)</option>
                <option value="cost_desc" <%= "cost_desc".equals(selectedSort) ? "selected" : "" %>>Sort: Cost (High–Low)</option>
            </select>
        </form>
    </div>
    <div style="min-width:210px">
        <input type="text" id="liveRestFilter" class="input" style="padding:8px 14px;border-radius:999px;font-size:0.86rem" placeholder="Quick narrow list..." oninput="liveFilterRestaurants()">
    </div>
</div>

<!-- Removable Active Filter Chips Row -->
<% if (!baseFilterParams.isEmpty()) { %>
<div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin:-6px 0 18px">
    <span class="muted" style="font-size:0.78rem;font-weight:700">Active:</span>
    <% for (Map.Entry<String, String> af : baseFilterParams.entrySet()) {
        if ("sort".equals(af.getKey())) continue; %>
        <a href="<%= ckFilterUrl(ctx, baseFilterParams, af.getKey(), null) %>" class="sw-chip active" style="padding:4px 10px;font-size:0.76rem">
            <%= ValidationUtil.escapeHtml(af.getKey() + ": " + af.getValue()) %> ✕
        </a>
    <% } %>
    <a href="<%= ctx %>/restaurants" style="font-size:0.78rem;font-weight:800;color:var(--brand);margin-left:4px">Clear all</a>
</div>
<% } %>

<!-- All Filters Drawer / Bottom Sheet -->
<div id="allFiltersSheet" class="ck-sheet-backdrop center-desktop">
    <div class="ck-sheet" role="dialog" aria-modal="true" aria-label="Filter Restaurants" style="max-width:560px">
        <div class="ck-sheet-handle"></div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
            <h3 style="margin:0">Filters &amp; Preferences</h3>
            <button type="button" class="btn btn-outline btn-sm" onclick="closeCkSheet('allFiltersSheet')">✕</button>
        </div>
        <form action="<%= ctx %>/restaurants" method="get">
            <% if (keyword != null && !keyword.isBlank()) { %><input type="hidden" name="q" value="<%= ValidationUtil.escapeHtml(keyword) %>"><% } %>
            <% if (!"All".equalsIgnoreCase(selectedCity)) { %><input type="hidden" name="city" value="<%= ValidationUtil.escapeHtml(selectedCity) %>"><% } %>
            <div class="grid-2" style="gap:12px;margin-bottom:12px">
                <div>
                    <label class="form-label">Dietary Mode</label>
                    <select name="diet" class="select">
                        <option value="all" <%= "all".equals(selectedDiet) ? "selected" : "" %>>All Kitchens</option>
                        <option value="veg" <%= "veg".equals(selectedDiet) ? "selected" : "" %>>🟢 Pure Veg Only</option>
                        <option value="nonveg" <%= "nonveg".equals(selectedDiet) ? "selected" : "" %>>🔺 Serves Non-Veg</option>
                        <option value="egg" <%= "egg".equals(selectedDiet) ? "selected" : "" %>>🥚 Has Egg Dishes</option>
                        <option value="vegan" <%= "vegan".equals(selectedDiet) ? "selected" : "" %>>🌱 Vegan Friendly</option>
                        <option value="jain" <%= "jain".equals(selectedDiet) ? "selected" : "" %>>🙏 Jain Options</option>
                    </select>
                </div>
                <div>
                    <label class="form-label">Minimum Rating</label>
                    <select name="rating" class="select">
                        <option value="">Any Rating</option>
                        <option value="4.0" <%= selectedRating >= 4.0 && selectedRating < 4.5 ? "selected" : "" %>>4.0★ &amp; above</option>
                        <option value="4.5" <%= selectedRating >= 4.5 && selectedRating < 4.6 ? "selected" : "" %>>4.5★ &amp; above</option>
                        <option value="4.6" <%= selectedRating >= 4.6 ? "selected" : "" %>>4.6★ Top Rated</option>
                    </select>
                </div>
                <div>
                    <label class="form-label">Cost for Two</label>
                    <select name="cost" class="select">
                        <option value="">Any Budget</option>
                        <option value="under200" <%= "under200".equals(selectedCost) ? "selected" : "" %>>Pocket Friendly (Under ₹250 / Min ≤₹199)</option>
                        <option value="200to400" <%= "200to400".equals(selectedCost) ? "selected" : "" %>>Mid Range (₹200 – ₹420)</option>
                        <option value="400plus" <%= "400plus".equals(selectedCost) ? "selected" : "" %>>Gourmet (₹420+)</option>
                    </select>
                </div>
                <div>
                    <label class="form-label">Max Distance</label>
                    <select name="distance" class="select">
                        <option value="">Any Distance</option>
                        <option value="2" <%= maxDist == 2 ? "selected" : "" %>>Within 2 km</option>
                        <option value="5" <%= maxDist == 5 ? "selected" : "" %>>Within 5 km</option>
                        <option value="10" <%= maxDist == 10 ? "selected" : "" %>>Within 10 km</option>
                    </select>
                </div>
            </div>
            <div style="margin-bottom:12px">
                <label class="form-label">Cuisines (Combinable)</label>
                <div style="display:flex;gap:8px;flex-wrap:wrap;max-height:120px;overflow-y:auto">
                    <% for (String cn : allCuisinesList) {
                        boolean chk = selectedCuisines.stream().anyMatch(sc -> sc.equalsIgnoreCase(cn));
                    %>
                    <label class="sw-chip" style="padding:4px 10px;font-size:0.78rem;cursor:pointer">
                        <input type="checkbox" name="cuisines" value="<%= ValidationUtil.escapeHtml(cn) %>" <%= chk ? "checked" : "" %>>
                        <%= ValidationUtil.escapeHtml(cn) %>
                    </label>
                    <% } %>
                </div>
            </div>
            <div style="display:flex;gap:12px;flex-wrap:wrap;margin-bottom:16px;font-size:0.84rem">
                <label><input type="checkbox" name="fast" value="true" <%= fastOnly ? "checked" : "" %>> ⚡ ≤25 mins</label>
                <label><input type="checkbox" name="offers" value="true" <%= offersOnly ? "checked" : "" %>> 🏷 Has Offers</label>
                <label><input type="checkbox" name="freeDelivery" value="true" <%= freeDeliveryOnly ? "checked" : "" %>> 🛵 Free Delivery</label>
                <label><input type="checkbox" name="openOnly" value="true" <%= openOnly ? "checked" : "" %>> 🕒 Open Now</label>
                <label><input type="checkbox" name="newOnly" value="true" <%= newOnly ? "checked" : "" %>> ✨ New Arrivals</label>
                <label><input type="checkbox" name="saved" value="true" <%= savedOnly ? "checked" : "" %>> ❤️ Saved Only</label>
            </div>
            <div style="display:flex;gap:10px">
                <a href="<%= ctx %>/restaurants" class="btn btn-outline" style="flex:1">Reset All</a>
                <button type="submit" class="btn btn-primary" style="flex:2">Apply Filters →</button>
            </div>
        </form>
    </div>
</div>

<!-- Near Me Clustered Map Container (hidden until Map Near Me toggled) -->
<div id="nearMeMapShell" class="nearme-map-shell" style="display:none">
    <button type="button" class="search-area-float-btn" onclick="searchNearMeBounds('<%= ctx %>')">🔍 Search this area</button>
    <div id="nearMeMap" data-user-lat="<%= homeUserLat %>" data-user-lng="<%= homeUserLng %>"></div>
    <div id="mapMiniCard" class="map-mini-card"></div>
</div>

<div class="sw-rest-grid" id="mainRestGrid">
    <% if (restaurants != null && !restaurants.isEmpty()) {
        for (Restaurant r : restaurants) {
            String img = (r.getImageUrl() != null && !r.getImageUrl().isBlank()) ? r.getImageUrl() : "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80";
            if (!img.startsWith("http") && !img.startsWith("/")) img = ctx + "/" + img;
            String offerLabel = r.getOfferText();
            int dynEta = etaMap.getOrDefault(r.getRestaurantId(), r.getDeliveryTimeMins());
            double dynDist = distanceMap.getOrDefault(r.getRestaurantId(), 1.5);
            boolean isServiceable = serviceableMap.getOrDefault(r.getRestaurantId(), true);
            String distBadge = dynDist <= 45.0 ? (dynDist + " km") : (dynDist + " km · " + ValidationUtil.escapeHtml(r.getCity()));
    %>
        <a href="<%= ctx %>/restaurant?id=<%= r.getRestaurantId() %>" class="sw-rest-card js-rest-card scroll-story-card <%= isServiceable ? "" : "rest-card-out-of-range" %>"
           data-rest-id="<%= r.getRestaurantId() %>"
           data-eta="<%= dynEta %>"
           data-rating="<%= r.getRating() %>"
           data-min="<%= r.getMinOrderAmount() %>"
           data-search="<%= ValidationUtil.escapeHtml((r.getName() + " " + r.getCuisineType() + " " + r.getAddress() + (r.isPureVeg() ? " pure veg" : "")).toLowerCase()) %>">
            <div class="sw-rest-img-box">
                <img src="<%= ValidationUtil.escapeHtml(img) %>" alt="<%= ValidationUtil.escapeHtml(r.getName()) %>" loading="lazy" onerror="this.src='https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'">
                <span class="sw-eta-pill"><%= dynEta %>–<%= dynEta + 5 %> mins · <%= distBadge %></span>
                <button type="button" class="fav-heart-btn js-fav-btn" data-id="<%= r.getRestaurantId() %>" onclick="toggleFav(event, <%= r.getRestaurantId() %>, this)" title="Save Favorite">🤍</button>
                <% if (offerLabel != null && !offerLabel.isBlank()) { %><span class="sw-offer-text"><%= ValidationUtil.escapeHtml(offerLabel) %></span><% } %>
                <% if (!r.isOpen()) { %>
                    <span class="sw-closed-overlay">CURRENTLY CLOSED</span>
                <% } else if (!isServiceable) { %>
                    <span class="sw-closed-overlay" style="background:rgba(153,27,27,0.86)">OUTSIDE DELIVERY ZONE</span>
                <% } %>
            </div>
            <div class="sw-rest-meta">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
                    <div class="sw-rest-name" style="margin:0"><%= ValidationUtil.escapeHtml(r.getName()) %></div>
                    <% if (r.isPureVeg()) { %>
                        <span class="status-chip status-DELIVERED" style="font-size:0.66rem;padding:2px 7px">🟢 Pure Veg</span>
                    <% } else { %>
                        <span class="ribbon-shimmer js-taste-match" style="font-size:0.68rem;padding:2px 8px">94% Match</span>
                    <% } %>
                </div>
                <div class="sw-rating-eta">
                    <span class="sw-star-circle">★</span>
                    <span><%= r.getRating() %> (<%= r.getRatingCount() %>+)</span>
                    <span>•</span>
                    <span>₹<%= r.getCostForTwo().intValue() %> for two</span>
                </div>
                <div class="sw-rest-cuisine"><%= ValidationUtil.escapeHtml(r.getCuisineType()) %></div>
                <div class="sw-rest-locality"><%= ValidationUtil.escapeHtml(r.getAddress()) %>, <%= ValidationUtil.escapeHtml(r.getCity()) %></div>
                <% if (!isServiceable) { %>
                    <span class="out-of-range-pill">📍 <%= dynDist %> km &gt; <%= r.getDeliveryRadiusKm() %> km limit</span>
                <% } %>
            </div>
        </a>
    <%  }
    } else { %>
        <div class="card card-pad" style="grid-column:1/-1;text-align:center">
            <svg width="76" height="76" viewBox="0 0 84 84" fill="none" style="margin:0 auto 10px" aria-hidden="true">
                <circle cx="42" cy="42" r="38" fill="var(--brand-soft)" stroke="var(--brand)" stroke-width="2"/>
                <path d="M27 46h30M32 30v10M42 27v13M52 30v10" stroke="var(--brand)" stroke-width="3" stroke-linecap="round"/>
            </svg>
            <h3>No kitchens matched this exact filter</h3>
            <p class="muted">Try removing a filter chip above or try popular searches like <a href="<%= ctx %>/restaurants?q=biryani">Biryani</a>, <a href="<%= ctx %>/restaurants?q=pizza">Pizza</a>, or <a href="<%= ctx %>/restaurants?diet=veg">Pure Veg</a>.</p>
            <a href="<%= ctx %>/restaurants" class="btn btn-primary">Show All Kitchens</a>
        </div>
    <% } %>
</div>

<% if (totalPages > 1) { %>
<nav aria-label="Restaurant pages" class="ck-pager-wrap">
    <div class="ck-pager">
        <a href="<%= ckFilterUrl(ctx, baseFilterParams, "page", String.valueOf(Math.max(1, currentPage - 1))) %>"
           class="ck-page-btn <%= currentPage <= 1 ? "disabled" : "" %>" aria-label="Previous page">‹ Prev</a>
        <% for (int pg = 1; pg <= totalPages; pg++) { %>
            <a href="<%= ckFilterUrl(ctx, baseFilterParams, "page", String.valueOf(pg)) %>"
               class="ck-page-btn <%= pg == currentPage ? "active" : "" %>"><%= pg %></a>
        <% } %>
        <a href="<%= ckFilterUrl(ctx, baseFilterParams, "page", String.valueOf(Math.min(totalPages, currentPage + 1))) %>"
           class="ck-page-btn <%= currentPage >= totalPages ? "disabled" : "" %>" aria-label="Next page">Next ›</a>
    </div>
    <span class="muted" style="font-size:0.78rem;font-weight:700">Page <strong><%= currentPage %></strong> of <strong><%= totalPages %></strong> · <strong><%= totalCount %></strong> matching kitchens</span>
</nav>
<% } %>

<!-- How It Works: Rich 3-Step Culinary Pipeline -->
<section class="ck-how-section">
    <span class="ck-section-kicker">✨ Live Hyperlocal Engine</span>
    <div class="sw-section-head" style="margin:0 0 18px">
        <h2 class="sw-section-title" style="margin:0">How CraveKart Delivers Freshness</h2>
        <a href="<%= ctx %>/restaurants?fast=true" class="btn btn-outline btn-sm" style="border-color:rgba(255,82,0,0.28);color:var(--brand)">⚡ Try Express Delivery →</a>
    </div>
    <div class="ck-how-grid">
        <div class="ck-step-card">
            <div>
                <div class="ck-step-top">
                    <div class="ck-step-icon">🍽️</div>
                    <span class="ck-step-pill">STEP 01</span>
                </div>
                <strong style="font-size:1.1rem;display:block;margin-top:14px">Mood-Matched Menus</strong>
                <p class="muted" style="margin:8px 0 0;font-size:0.86rem;line-height:1.58">Pick a craving mood, customize spice level &amp; toppings, or share a live group cart link with friends.</p>
            </div>
            <span class="ck-step-badge">🎛️ Taste Tuner + Group Cart</span>
        </div>
        <div class="ck-step-card">
            <div>
                <div class="ck-step-top">
                    <div class="ck-step-icon">⚡</div>
                    <span class="ck-step-pill">STEP 02</span>
                </div>
                <strong style="font-size:1.1rem;display:block;margin-top:14px">Auto-Dispatched Riders</strong>
                <p class="muted" style="margin:8px 0 0;font-size:0.86rem;line-height:1.58">Kitchen Kanban syncs prep countdown in real time while the nearest online partner locks your route in under 30s.</p>
            </div>
            <span class="ck-step-badge">⏱ &lt; 30s Smart Dispatch</span>
        </div>
        <div class="ck-step-card">
            <div>
                <div class="ck-step-top">
                    <div class="ck-step-icon">🛵</div>
                    <span class="ck-step-pill">STEP 03</span>
                </div>
                <strong style="font-size:1.1rem;display:block;margin-top:14px">Live Map Theatre &amp; OTP</strong>
                <p class="muted" style="margin:8px 0 0;font-size:0.86rem;line-height:1.58">Watch your rider glide over real OSRM roads with live bearing rotation, ETA rings &amp; 4-digit OTP safety.</p>
            </div>
            <span class="ck-step-badge">📡 2s GPS Telemetry + OTP</span>
        </div>
    </div>
</section>

<!-- Diner Love Stories Band -->
<section class="ck-love-band">
    <span class="ck-section-kicker">💬 Verified Order Stories</span>
    <div class="sw-section-head" style="margin:0 0 18px">
        <h2 class="sw-section-title" style="margin:0">Loved Across Bengaluru, Mumbai, Hyderabad &amp; NCR</h2>
        <span class="status-chip status-DELIVERED">★ 4.9 Average Diner Score</span>
    </div>
    <div class="grid-3">
        <article class="ck-story-card">
            <div>
                <div class="ck-story-stars" aria-label="5 out of 5 stars">★★★★★</div>
                <p class="ck-story-quote">“Watched my Hyderabadi biryani glide around BTM signal in real time — arrived piping hot in 19 mins flat.”</p>
            </div>
            <div class="ck-diner-head">
                <div class="ck-diner-avatar">AR</div>
                <div>
                    <strong style="display:block;font-size:0.9rem">Ananya R. · Koramangala</strong>
                    <span class="muted" style="font-size:0.76rem">Verified Order · Biryani Express · 19m</span>
                </div>
            </div>
        </article>
        <article class="ck-story-card">
            <div>
                <div class="ck-story-stars" aria-label="5 out of 5 stars">★★★★★</div>
                <p class="ck-story-quote">“Mood engine + CRAVE100 saved ₹140 on our Friday team feast. The live group cart link made ordering effortless.”</p>
            </div>
            <div class="ck-diner-head">
                <div class="ck-diner-avatar">RM</div>
                <div>
                    <strong style="display:block;font-size:0.9rem">Rohan M. · Indiranagar</strong>
                    <span class="muted" style="font-size:0.76rem">Verified Order · Team Feast · Saved ₹140</span>
                </div>
            </div>
        </article>
        <article class="ck-story-card">
            <div>
                <div class="ck-story-stars" aria-label="5 out of 5 stars">★★★★★</div>
                <p class="ck-story-quote">“Delivery OTP + dark mode late-night browsing feels leagues ahead of every other food delivery app.”</p>
            </div>
            <div class="ck-diner-head">
                <div class="ck-diner-avatar">MK</div>
                <div>
                    <strong style="display:block;font-size:0.9rem">Meera K. · Bandra West</strong>
                    <span class="muted" style="font-size:0.76rem">Verified Order · Late-Night Express</span>
                </div>
            </div>
        </article>
    </div>
</section>

<!-- Band 4: Destination Cities & Cuisine Explorer -->
<section class="ck-explore-showcase">
    <span class="ck-section-kicker">🧭 Explore Hubs &amp; Cravings</span>
    <h2 class="sw-section-title" style="margin:0 0 6px">Explore Cities &amp; Cuisines</h2>
    <p class="muted" style="margin:0;font-size:0.86rem">Jump straight into trending neighbourhoods or filter instantly by your favourite cuisine.</p>

    <div class="ck-city-grid">
        <a href="<%= ctx %>/restaurants?city=Bengaluru" class="ck-city-card <%= "Bengaluru".equalsIgnoreCase(selectedCity) ? "active" : "" %>">
            <div class="ck-city-emblem">🏙️</div>
            <div class="ck-city-info">
                <strong>Bengaluru</strong>
                <small>Indiranagar, Koramangala &amp; BTM</small>
            </div>
            <span class="ck-city-arrow">→</span>
        </a>
        <a href="<%= ctx %>/restaurants?city=Mumbai" class="ck-city-card <%= "Mumbai".equalsIgnoreCase(selectedCity) ? "active" : "" %>">
            <div class="ck-city-emblem">🌊</div>
            <div class="ck-city-info">
                <strong>Mumbai</strong>
                <small>Bandra West, Lower Parel &amp; Andheri</small>
            </div>
            <span class="ck-city-arrow">→</span>
        </a>
        <a href="<%= ctx %>/restaurants?city=Hyderabad" class="ck-city-card <%= "Hyderabad".equalsIgnoreCase(selectedCity) ? "active" : "" %>">
            <div class="ck-city-emblem">🍛</div>
            <div class="ck-city-info">
                <strong>Hyderabad</strong>
                <small>Hitech City, Jubilee &amp; Gachibowli</small>
            </div>
            <span class="ck-city-arrow">→</span>
        </a>
        <a href="<%= ctx %>/restaurants?city=Delhi+NCR" class="ck-city-card <%= "Delhi NCR".equalsIgnoreCase(selectedCity) ? "active" : "" %>">
            <div class="ck-city-emblem">🏛️</div>
            <div class="ck-city-info">
                <strong>Delhi NCR</strong>
                <small>Connaught Place, Gurugram &amp; Noida</small>
            </div>
            <span class="ck-city-arrow">→</span>
        </a>
    </div>

    <%
        Map<String, String> cuisineIcons = new HashMap<>();
        cuisineIcons.put("Biryani", "🍛");
        cuisineIcons.put("Pizzas", "🍕");
        cuisineIcons.put("Burgers", "🍔");
        cuisineIcons.put("South Indian", "🥞");
        cuisineIcons.put("Chinese", "🥡");
        cuisineIcons.put("Bakery", "🍰");
        cuisineIcons.put("Healthy", "🥗");
        cuisineIcons.put("Ice Cream", "🍨");
    %>
    <div class="ck-cuisine-wrap">
        <% for (String[] bc : bestCuisines) { %>
            <a href="<%= ctx %>/restaurants?cuisine=<%= java.net.URLEncoder.encode(bc[0], "UTF-8") %>" class="ck-cuisine-pill">
                <span><%= cuisineIcons.getOrDefault(bc[0], "🍽️") %></span>
                <span><%= bc[1] %></span>
            </a>
        <% } %>
    </div>
</section>

<script>
var favOnlyFilter = false;
function scrollRow(id, amount) {
    var el = document.getElementById(id);
    if (el) el.scrollBy({ left: amount, behavior: 'smooth' });
}
function copyPromoCode(code) {
    if (navigator.clipboard) navigator.clipboard.writeText(code).catch(function(){});
    showToast('Coupon ' + code + ' copied! Apply it in your cart.', 'success');
}
function tearCouponCard(el, code) {
    if (el) {
        el.classList.add('ticket-tear-burst');
        setTimeout(function () { el.classList.remove('ticket-tear-burst'); }, 600);
    }
    if (typeof ckFeedback === 'function') ckFeedback('success');
    copyPromoCode(code);
}
function applyFavHearts(favIds) {
    document.querySelectorAll('.js-fav-btn').forEach(function (btn) {
        btn.textContent = favIds.indexOf(Number(btn.getAttribute('data-id'))) !== -1 ? '❤️' : '🤍';
    });
}
function toggleFav(e, id, btn) {
    e.preventDefault();
    e.stopPropagation();
    var favs = JSON.parse(localStorage.getItem('cwFavs') || '[]');
    var idx = favs.indexOf(id);
    if (idx === -1) {
        favs.push(id);
        btn.textContent = '❤️';
        if (typeof spawnHeartBurst === 'function') spawnHeartBurst(btn);
        showToast('Saved to favorites', 'success');
    } else {
        favs.splice(idx, 1);
        btn.textContent = '🤍';
    }
    localStorage.setItem('cwFavs', JSON.stringify(favs));
    if (favOnlyFilter) liveFilterRestaurants();

    fetch('<%= ctx %>/api/favorites', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: 'restaurantId=' + encodeURIComponent(id)
    }).then(function (r) { return r.json(); })
      .then(function (d) {
          if (d && d.ok && Array.isArray(d.favorites)) {
              localStorage.setItem('cwFavs', JSON.stringify(d.favorites));
              applyFavHearts(d.favorites);
          }
      }).catch(function () {});
}
function toggleFavFilter(btn) {
    favOnlyFilter = !favOnlyFilter;
    if (btn) btn.classList.toggle('active', favOnlyFilter);
    liveFilterRestaurants();
}
function liveFilterRestaurants() {
    var q = (document.getElementById('liveRestFilter').value || '').toLowerCase();
    var favs = JSON.parse(localStorage.getItem('cwFavs') || '[]');
    var count = 0;
    document.querySelectorAll('.js-rest-card').forEach(function (card) {
        var text = card.getAttribute('data-search') || '';
        var id = Number(card.getAttribute('data-rest-id'));
        var matchText = !q || text.indexOf(q) !== -1;
        var matchFav = !favOnlyFilter || favs.indexOf(id) !== -1;
        var show = matchText && matchFav;
        card.style.display = show ? 'flex' : 'none';
        if (show) count++;
    });
    var label = document.getElementById('visibleRestCount');
    if (label) label.textContent = count + ' restaurants';
}
function selectMood(mood, btn) {
    if (mood) document.documentElement.setAttribute('data-mood', mood);
    else document.documentElement.removeAttribute('data-mood');
    document.querySelectorAll('.mood-pill').forEach(function (b) { b.classList.remove('active'); });
    if (btn) btn.classList.add('active');
    if (typeof ckFeedback === 'function') ckFeedback('tap');

    var grid = document.getElementById('mainRestGrid');
    if (grid && typeof flipReorder === 'function') {
        flipReorder(grid, function (a, b) {
            if (mood === 'hurry') return Number(a.dataset.eta || 25) - Number(b.dataset.eta || 25);
            if (mood === 'budget') return Number(a.dataset.min || 200) - Number(b.dataset.min || 200);
            if (mood === 'sweet') return ((b.dataset.search || '').match(/cake|waffle|ice cream|bakery|brownie/) ? 1 : 0) - ((a.dataset.search || '').match(/cake|waffle|ice cream|bakery|brownie/) ? 1 : 0);
            if (mood === 'light') return ((b.dataset.search || '').match(/healthy|salad|south|sandwich/) ? 1 : 0) - ((a.dataset.search || '').match(/healthy|salad|south|sandwich/) ? 1 : 0);
            if (mood === 'latenight' || mood === 'party') return ((b.dataset.search || '').match(/pizza|biryani|burger|wings/) ? 1 : 0) - ((a.dataset.search || '').match(/pizza|biryani|burger|wings/) ? 1 : 0);
            return Number(b.dataset.rating || 4.0) - Number(a.dataset.rating || 4.0);
        });
    }
    showToast('Mood switched: kitchens sorted & themed!', 'success');
}
function updateTasteProfile() {
    var sp = document.getElementById('tpSpiceRange');
    var bg = document.getElementById('tpBudgetRange');
    var veg = document.getElementById('tpVegCheck');
    var spiceNames = ['Mild', 'Medium', 'Fiery'];
    if (sp && document.getElementById('tpSpiceLabel')) document.getElementById('tpSpiceLabel').textContent = spiceNames[Number(sp.value) - 1] || 'Medium';
    if (bg && document.getElementById('tpBudgetLabel')) document.getElementById('tpBudgetLabel').textContent = bg.value;

    var maxBudget = Number(bg ? bg.value : 200);
    var preferVeg = veg && veg.checked;
    document.querySelectorAll('.js-rest-card').forEach(function (card) {
        var r = Number(card.dataset.rating || 4.2);
        var minOrd = Number(card.dataset.min || 199);
        var txt = card.dataset.search || '';
        var score = 82 + Math.round((r - 3.8) * 10);
        if (minOrd <= maxBudget) score += 6;
        if (preferVeg && txt.match(/south|bakery|healthy|salad|ice cream|waffle|cafe/)) score += 6;
        score = Math.min(99, Math.max(76, score));
        var badge = card.querySelector('.js-taste-match');
        if (badge) badge.textContent = score + '% Match';
    });
}
document.addEventListener('DOMContentLoaded', function () {
    initLiveSearch('<%= ctx %>');
    updateTasteProfile();

    // Time-aware Greeting
    var hr = new Date().getHours();
    var gEl = document.getElementById('smartTimeGreeting');
    if (gEl) {
        gEl.textContent = hr < 11 ? '☕ Good Morning — Hot Dosa, Coffee & Croissants'
            : (hr < 16 ? '🍛 Lunch O\'Clock — Biryani & Express Thalis'
            : (hr < 20 ? '🌇 Chai & Snacks Hour — Crispy Waffles & Rolls'
            : (hr < 23 ? '🔥 Dinner Feast Ready — Piping Hot Kitchens' : '🌙 Midnight Cravings? Kitchens Open Late')));
    }

    // Typewriter placeholder loop
    var sInput = document.getElementById('spotlightSearchInput');
    if (sInput && !sInput.value) {
        var phrases = ['Search Hyderabadi Biryani...', 'Try Cheese Burst Pizza...', 'Search Double Smash Burgers...', 'Voice search "Crispy Waffles" 🎙️'];
        var pIdx = 0, cIdx = 0;
        setInterval(function () {
            if (document.activeElement === sInput || sInput.value) return;
            var phrase = phrases[pIdx];
            cIdx++;
            sInput.setAttribute('placeholder', phrase.slice(0, cIdx));
            if (cIdx >= phrase.length + 10) { cIdx = 0; pIdx = (pIdx + 1) % phrases.length; }
        }, 90);
    }

    var favs = JSON.parse(localStorage.getItem('cwFavs') || '[]');
    applyFavHearts(favs);
    fetch('<%= ctx %>/api/favorites')
        .then(function (r) { return r.json(); })
        .then(function (d) {
            if (d && d.ok && d.authenticated && Array.isArray(d.favorites)) {
                localStorage.setItem('cwFavs', JSON.stringify(d.favorites));
                applyFavHearts(d.favorites);
            }
        }).catch(function () {});

    // Rich 60fps Scroll Director: hero depth parallax, sticky frosted filter dock, staggered GPU grid reveals
    (function initHomeScrollDirector() {
        var reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        var hero = document.getElementById('heroSlider');
        var heroTrack = hero ? hero.querySelector('.hero-slider-track') : null;
        var heroDock = hero ? hero.querySelector('.hero-floating-search') : null;
        var filterBar = document.getElementById('stickyFilterBar');

        var targets = document.querySelectorAll('#mainRestGrid .sw-rest-card, .bento-grid > *, .ck-curated-card, .sw-section-head, .ck-step-card, .ck-story-card, .ck-city-card, .ck-explore-showcase');
        if (!reduced && 'IntersectionObserver' in window && targets.length) {
            targets.forEach(function (el, idx) {
                var r = el.getBoundingClientRect();
                if (r.top < window.innerHeight * 0.94) return;
                el.style.setProperty('--ck-delay', ((idx % 4) * 55) + 'ms');
                el.classList.add('ck-scroll-reveal');
            });
            var io = new IntersectionObserver(function (entries) {
                entries.forEach(function (entry) {
                    if (!entry.isIntersecting) return;
                    var el = entry.target;
                    el.classList.add('is-in');
                    setTimeout(function () { el.classList.add('is-done'); }, 660);
                    io.unobserve(el);
                });
            }, { threshold: 0.06, rootMargin: '0px 0px -24px 0px' });
            targets.forEach(function (el) {
                if (el.classList.contains('ck-scroll-reveal')) io.observe(el);
            });
            setTimeout(function () {
                document.querySelectorAll('.ck-scroll-reveal:not(.is-in)').forEach(function (el) {
                    el.classList.add('is-in', 'is-done');
                });
            }, 2200);
        }

        if (!reduced && (heroTrack || filterBar)) {
            var scrollBusy = false;
            var onHomeScroll = function () {
                scrollBusy = false;
                var y = window.scrollY || window.pageYOffset || 0;
                if (heroTrack && hero) {
                    var h = hero.offsetHeight || 340;
                    var p = Math.min(1, Math.max(0, y / (h + 120)));
                    heroTrack.style.transform = 'translate3d(0,' + (p * 18).toFixed(1) + 'px,0) scale(' + (1 - p * 0.028).toFixed(4) + ')';
                    var activeContent = hero.querySelector('.hero-slide.active .hero-slide-content');
                    if (activeContent) {
                        activeContent.style.transform = 'translate3d(0,' + (-p * 14).toFixed(1) + 'px,0)';
                    }
                    if (heroDock) {
                        heroDock.style.transform = 'translate3d(0,' + (-p * 8).toFixed(1) + 'px,0)';
                    }
                }
                if (filterBar) {
                    filterBar.classList.toggle('is-stuck', filterBar.getBoundingClientRect().top <= 82);
                }
            };
            window.addEventListener('scroll', function () {
                if (!scrollBusy) {
                    scrollBusy = true;
                    requestAnimationFrame(onHomeScroll);
                }
            }, { passive: true });
            onHomeScroll();
        }
    })();
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
