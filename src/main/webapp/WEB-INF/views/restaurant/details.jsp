<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, java.math.BigDecimal, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    Restaurant r = (Restaurant) request.getAttribute("restaurant");
    List<MenuItem> menuItems = (List<MenuItem>) request.getAttribute("menuItems");
    List<Review> reviews = (List<Review>) request.getAttribute("reviews");
    Map<Integer, Integer> cartQtyMap = (Map<Integer, Integer>) request.getAttribute("cartQtyMap");
    BigDecimal cartSubtotal = (BigDecimal) request.getAttribute("cartSubtotal");
    Integer cartItemTotal = (Integer) request.getAttribute("cartItemTotal");
    if (cartQtyMap == null) cartQtyMap = Collections.emptyMap();
    if (cartSubtotal == null) cartSubtotal = BigDecimal.ZERO;
    if (cartItemTotal == null) cartItemTotal = 0;

    String ctx = request.getContextPath();
    request.setAttribute("pageTitle", (r != null ? r.getName() : "Menu") + " | CraveKart");
    Double distanceKmObj = (Double) request.getAttribute("distanceKm");
    Double radiusKmObj = (Double) request.getAttribute("deliveryRadiusKm");
    Integer etaMinsObj = (Integer) request.getAttribute("etaMins");
    Boolean serviceableObj = (Boolean) request.getAttribute("serviceable");
    String routeProvider = (String) request.getAttribute("routeProvider");
    double roadDist = distanceKmObj != null ? distanceKmObj : 1.5;
    double radKm = radiusKmObj != null ? radiusKmObj : 8.5;
    int realEta = etaMinsObj != null ? etaMinsObj : (r != null ? r.getDeliveryTimeMins() : 25);
    boolean isServiceable = serviceableObj == null || serviceableObj;
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<% if (r != null) {
    String coverImg = (r.getImageUrl() != null && !r.getImageUrl().isBlank()) ? r.getImageUrl() : "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80";
    if (!coverImg.startsWith("http") && !coverImg.startsWith("/")) coverImg = ctx + "/" + coverImg;
%>
<div class="sw-menu-shell">
    <div class="sw-breadcrumb">
        <a href="<%= ctx %>/restaurants">Home</a> / Restaurants / <strong style="color:var(--ink)"><%= ValidationUtil.escapeHtml(r.getName()) %></strong>
    </div>

    <% if (!isServiceable) { %>
    <div class="alert alert-error" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px">
        <span>⚠ <strong>Outside Delivery Zone:</strong> This kitchen is <%= roadDist %> km away (delivers up to <%= radKm %> km). Switch your delivery location to order.</span>
        <button type="button" class="btn btn-dark btn-sm" onclick="openLocationModal()">Change Location</button>
    </div>
    <% } %>

    <div class="menu-cover-hero">
        <img src="<%= ValidationUtil.escapeHtml(coverImg) %>" alt="<%= ValidationUtil.escapeHtml(r.getName()) %>" onerror="this.src='https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'">
    </div>

    <div class="sw-menu-header-card">
        <div class="sw-menu-header-inner">
            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;margin-bottom:6px">
                <div style="min-width:0;flex:1">
                    <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:3px">
                        <h1 style="font-size:1.38rem;font-weight:800;line-height:1.2"><%= ValidationUtil.escapeHtml(r.getName()) %></h1>
                        <% if (Boolean.TRUE.equals(session.getAttribute("craveOneActive"))) { %>
                            <span class="vip-badge">👑 VIP</span>
                        <% } %>
                    </div>
                    <div style="color:var(--brand);font-weight:700;font-size:0.82rem"><%= ValidationUtil.escapeHtml(r.getCuisineType()) %></div>
                </div>
                <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                    <span class="rating-pill" style="font-size:0.82rem;padding:4px 9px"><%= r.getRating() %> ★</span>
                    <span class="status-chip <%= r.isOpen() ? "status-DELIVERED" : "status-CANCELLED" %>" style="font-size:0.68rem;padding:3px 9px"><%= r.isOpen() ? "OPEN" : "CLOSED" %></span>
                    <form action="<%= ctx %>/group-cart" method="post" style="margin:0">
                        <input type="hidden" name="action" value="create">
                        <input type="hidden" name="restaurantId" value="<%= r.getRestaurantId() %>">
                        <button type="submit" class="btn btn-outline btn-sm" style="padding:4px 10px;font-size:0.74rem;min-height:0">👥 Group Order</button>
                    </form>
                </div>
            </div>
            <p class="muted" style="margin:0 0 8px;font-size:0.8rem;line-height:1.4"><%= ValidationUtil.escapeHtml(r.getDescription()) %></p>
            <div style="display:flex;gap:12px;flex-wrap:wrap;font-size:0.78rem;font-weight:700;padding-top:8px;border-top:1px solid var(--border);color:var(--ink-2)">
                <span>⏱ <%= realEta %>–<%= realEta + 5 %> mins</span>
                <span>📍 <%= roadDist %> km · <%= ValidationUtil.escapeHtml(r.getAddress()) %></span>
                <span>💳 Min ₹<%= r.getMinOrderAmount() %></span>
                <% if (Boolean.TRUE.equals(session.getAttribute("craveOneActive"))) { %>
                    <span style="color:#B45309">🎁 ₹0 Delivery + 10% Off</span>
                <% } %>
            </div>
        </div>
    </div>

    <div class="sw-offers-strip">
        <div class="sw-offer-box" style="cursor:pointer" onclick="if(navigator.clipboard)navigator.clipboard.writeText('CRAVE100').catch(function(){}); showToast('Copied CRAVE100 — ₹100 Off above ₹399','success');">
            <div class="sw-offer-icon">%</div>
            <div style="min-width:0">
                <strong style="font-size:0.82rem;display:block">Flat ₹100 Off · CRAVE100</strong>
                <div class="muted" style="font-size:0.7rem">Orders above ₹399</div>
            </div>
        </div>
        <div class="sw-offer-box" style="cursor:pointer" onclick="if(navigator.clipboard)navigator.clipboard.writeText('WELCOME50').catch(function(){}); showToast('Copied WELCOME50 — 25% Off up to ₹125','success');">
            <div class="sw-offer-icon">⚡</div>
            <div style="min-width:0">
                <strong style="font-size:0.82rem;display:block">25% Off · WELCOME50</strong>
                <div class="muted" style="font-size:0.7rem">Up to ₹125 off</div>
            </div>
        </div>
        <div class="sw-offer-box" style="cursor:pointer" onclick="if(navigator.clipboard)navigator.clipboard.writeText('FREEDEL').catch(function(){}); showToast('Copied FREEDEL — Zero Delivery Fee','success');">
            <div class="sw-offer-icon">🛵</div>
            <div style="min-width:0">
                <strong style="font-size:0.82rem;display:block">Free Delivery · FREEDEL</strong>
                <div class="muted" style="font-size:0.7rem">No minimum order</div>
            </div>
        </div>
    </div>

    <%
        String menuDiet = (String) request.getAttribute("menuDiet");
        if (menuDiet == null) menuDiet = "all";
        String menuQ = (String) request.getAttribute("menuQ");
        if (menuQ == null) menuQ = "";
        String menuSpice = (String) request.getAttribute("menuSpice");
        if (menuSpice == null) menuSpice = "all";
        boolean bestsellerOnly = Boolean.TRUE.equals(request.getAttribute("bestsellerOnly"));
        String menuSort = (String) request.getAttribute("menuSort");
        if (menuSort == null) menuSort = "default";
        int highlightItemId = (request.getAttribute("highlightItemId") instanceof Integer) ? (Integer) request.getAttribute("highlightItemId") : -1;

        Set<String> menuCategories = new LinkedHashSet<>();
        if (menuItems != null) {
            for (MenuItem mi : menuItems) {
                if (mi.getCategoryName() != null && !mi.getCategoryName().isBlank()) {
                    menuCategories.add(mi.getCategoryName().trim());
                }
            }
        }
    %>
    <div class="sw-menu-toolbar">
        <form action="<%= ctx %>/restaurant" method="get" id="menuFilterForm" style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;width:100%;max-width:100%;min-width:0">
            <input type="hidden" name="id" value="<%= r.getRestaurantId() %>">
            <div style="flex:1 1 200px;min-width:0;max-width:100%;display:flex;gap:6px">
                <input type="text" name="q" id="menuSearchInput" class="input" style="border-radius:999px;padding:7px 14px;font-size:0.84rem;min-width:0;flex:1" value="<%= ValidationUtil.escapeHtml(menuQ) %>" placeholder="Search dishes..." oninput="filterMenu()">
                <button type="submit" class="btn btn-outline btn-sm" style="padding:6px 12px;font-size:0.78rem;flex-shrink:0" title="Apply server filter">Go</button>
            </div>
            <div class="sw-menu-filter-controls" style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;min-width:0;max-width:100%">
                <select name="diet" id="menuDietSelect" class="sw-chip" style="cursor:pointer;font-family:inherit;padding:6px 11px;font-size:0.78rem" onchange="this.form.submit()">
                    <option value="all" <%= "all".equals(menuDiet) ? "selected" : "" %>>All Dishes</option>
                    <option value="veg" <%= "veg".equals(menuDiet) ? "selected" : "" %>>🟢 Veg Only</option>
                    <option value="nonveg" <%= "nonveg".equals(menuDiet) ? "selected" : "" %>>🔺 Non-Veg Only</option>
                    <option value="egg" <%= "egg".equals(menuDiet) ? "selected" : "" %>>🥚 Egg</option>
                    <option value="vegan" <%= "vegan".equals(menuDiet) ? "selected" : "" %>>🌱 Vegan</option>
                    <option value="jain" <%= "jain".equals(menuDiet) ? "selected" : "" %>>🙏 Jain</option>
                </select>
                <label class="sw-chip" style="cursor:pointer;padding:6px 11px;font-size:0.78rem">
                    <input type="checkbox" name="bestseller" value="true" <%= bestsellerOnly ? "checked" : "" %> onchange="this.form.submit()"> ★ Bestsellers
                </label>
                <select name="spice" class="sw-chip" style="cursor:pointer;font-family:inherit;padding:6px 11px;font-size:0.78rem" onchange="this.form.submit()">
                    <option value="all" <%= "all".equalsIgnoreCase(menuSpice) ? "selected" : "" %>>Any Spice</option>
                    <option value="MILD" <%= "MILD".equalsIgnoreCase(menuSpice) ? "selected" : "" %>>Mild</option>
                    <option value="MEDIUM" <%= "MEDIUM".equalsIgnoreCase(menuSpice) ? "selected" : "" %>>Medium</option>
                    <option value="HOT" <%= "HOT".equalsIgnoreCase(menuSpice) ? "selected" : "" %>>🌶 Hot</option>
                </select>
                <select name="sort" class="sw-chip" style="cursor:pointer;font-family:inherit;padding:6px 11px;font-size:0.78rem" onchange="this.form.submit()">
                    <option value="default" <%= "default".equals(menuSort) ? "selected" : "" %>>Sort: Recommended</option>
                    <option value="popular" <%= "popular".equals(menuSort) ? "selected" : "" %>>Sort: Popular</option>
                    <option value="price_asc" <%= "price_asc".equals(menuSort) ? "selected" : "" %>>Price: Low to High</option>
                    <option value="price_desc" <%= "price_desc".equals(menuSort) ? "selected" : "" %>>Price: High to Low</option>
                </select>
                <label class="ck-switch sw-chip" style="padding:5px 10px;font-weight:700;font-size:0.76rem">
                    <input type="checkbox" id="vegOnlyToggle" <%= "veg".equals(menuDiet) ? "checked" : "" %> onchange="document.getElementById('menuDietSelect').value=this.checked?'veg':'all';document.getElementById('menuFilterForm').submit();">
                    <span class="ck-switch-track"><span class="ck-switch-thumb"></span></span>
                    <span class="veg-mark" style="width:12px;height:12px"></span> Veg
                </label>
                <span class="muted" id="menuVisibleCount" style="font-size:0.76rem;font-weight:700;white-space:nowrap"><%= menuItems != null ? menuItems.size() : 0 %> items</span>
            </div>
        </form>

        <% if (!menuCategories.isEmpty()) { %>
        <div style="display:flex;gap:6px;overflow-x:auto;padding-bottom:2px;scrollbar-width:none;width:100%;max-width:100%;min-width:0">
            <button type="button" class="sw-chip js-menu-cat-chip active" style="cursor:pointer;font-family:inherit;white-space:nowrap;flex-shrink:0;padding:5px 11px;font-size:0.76rem" onclick="setMenuCategory('ALL', this)">All</button>
            <% for (String mCat : menuCategories) {
                String jsCat = mCat.replace("\\", "\\\\").replace("'", "\\'");
            %>
            <button type="button" class="sw-chip js-menu-cat-chip" style="cursor:pointer;font-family:inherit;white-space:nowrap;flex-shrink:0;padding:5px 11px;font-size:0.76rem" onclick="setMenuCategory('<%= jsCat %>', this)"><%= ValidationUtil.escapeHtml(mCat) %></button>
            <% } %>
        </div>
        <% } %>
    </div>

    <div>
        <% if (menuItems != null && !menuItems.isEmpty()) {
            for (MenuItem item : menuItems) {
                int qtyInCart = cartQtyMap.getOrDefault(item.getItemId(), 0);
                String itemImg = (item.getImageUrl() != null && !item.getImageUrl().isBlank()) ? item.getImageUrl() : "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80";
                if (!itemImg.startsWith("http") && !itemImg.startsWith("/")) itemImg = ctx + "/" + itemImg;
                String safeJsName = item.getName().replace("\\", "\\\\").replace("'", "\\'");
                boolean isHighlighted = (item.getItemId() == highlightItemId);
        %>
        <div id="dish-<%= item.getItemId() %>" class="sw-dish-row js-menu-card" style="<%= isHighlighted ? "outline:2px solid var(--brand);background:var(--brand-soft)" : "" %>" data-veg="<%= item.isVeg() %>" data-name="<%= ValidationUtil.escapeHtml(item.getName()) %>" data-cat="<%= ValidationUtil.escapeHtml(item.getCategoryName() != null ? item.getCategoryName().trim() : "") %>">
            <div class="sw-dish-info">
                <div style="display:flex;align-items:center;gap:6px;margin-bottom:4px;flex-wrap:wrap">
                    <span class="veg-mark <%= item.isVeg() ? "" : "nonveg" %>" style="width:14px;height:14px"></span>
                    <% if (item.isBestseller()) { %>
                        <span style="color:var(--brand);font-size:0.7rem;font-weight:800;letter-spacing:0.02em">★ Bestseller</span>
                    <% } %>
                    <% if (item.isVegan()) { %>
                        <span style="color:var(--green-dark);font-size:0.68rem;font-weight:700">· 🌱 Vegan</span>
                    <% } else if (item.isJain()) { %>
                        <span style="color:var(--blue);font-size:0.68rem;font-weight:700">· 🙏 Jain</span>
                    <% } %>
                    <span class="muted" style="font-size:0.7rem;font-weight:600"><%= ValidationUtil.escapeHtml(item.getCategoryName()) %></span>
                </div>
                <h3 class="sw-dish-title"><%= ValidationUtil.escapeHtml(item.getName()) %></h3>
                <div class="sw-dish-price">₹<%= item.getPrice() %></div>
                <p class="sw-dish-desc"><%= ValidationUtil.escapeHtml(item.getDescription()) %></p>
            </div>

            <div class="sw-dish-img-wrap">
                <img src="<%= ValidationUtil.escapeHtml(itemImg) %>" alt="<%= ValidationUtil.escapeHtml(item.getName()) %>" loading="lazy" onerror="this.src='https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80'">
                <div class="sw-add-dock" id="menu-ctrl-<%= item.getItemId() %>">
                    <% if (!r.isOpen() || !item.isAvailable()) { %>
                        <span class="status-chip status-CANCELLED" style="font-size:0.68rem;padding:3px 8px">Unavailable</span>
                    <% } else if (qtyInCart > 0) { %>
                        <div class="qty-stepper">
                            <button type="button" onclick="changeMenuQty('<%= ctx %>', <%= item.getItemId() %>, '<%= safeJsName %>', -1, <%= qtyInCart %>)">-</button>
                            <span><%= qtyInCart %></span>
                            <button type="button" onclick="changeMenuQty('<%= ctx %>', <%= item.getItemId() %>, '<%= safeJsName %>', 1, <%= qtyInCart %>)">+</button>
                        </div>
                    <% } else { %>
                        <button type="button" class="sw-add-btn" onclick="addToCartAjax('<%= ctx %>', <%= item.getItemId() %>, '<%= safeJsName %>', this)">ADD</button>
                    <% } %>
                </div>
                <% if (r.isOpen() && item.isAvailable()) { %>
                <button type="button" onclick="openCustomizeModal('<%= ctx %>', <%= item.getItemId() %>, '<%= safeJsName %>', <%= item.getPrice() %>)"
                        style="display:block;margin:14px auto 0;background:none;border:none;color:var(--ink-muted);font-size:0.68rem;font-weight:700;cursor:pointer">
                    Customisable
                </button>
                <% } %>
            </div>
        </div>
        <%  }
        } else { %>
            <div class="card card-pad muted">No dishes added to this menu yet.</div>
        <% } %>
        <div id="menuEmptyState" class="card card-pad" style="display:none;text-align:center">
            <h3 style="margin-bottom:6px">No matching dishes found</h3>
            <p class="muted" style="margin:0">Try clearing your search or switching off Pure Veg filter.</p>
        </div>
    </div>

    <h2 style="font-size:1.35rem;margin:34px 0 14px">Verified Customer Reviews (<%= reviews != null ? reviews.size() : 0 %>)</h2>
    <div class="grid-2" style="gap:14px">
        <% if (reviews != null && !reviews.isEmpty()) {
            int revIdx = 1;
            for (Review rv : reviews) { %>
            <div class="card card-pad">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
                    <strong><%= ValidationUtil.escapeHtml(rv.getReviewerName()) %></strong>
                    <span class="rating-pill"><%= rv.getRating() %> ★</span>
                </div>
                <% if (rv.getFoodRating() != null || rv.getRiderRating() != null) { %>
                    <div class="muted" style="font-size:0.76rem;margin-bottom:6px">
                        <% if (rv.getFoodRating() != null) { %>🍽 Food: <%= rv.getFoodRating() %>★ <% } %>
                        <% if (rv.getRiderRating() != null) { %> · 🛵 Rider: <%= rv.getRiderRating() %>★<% } %>
                    </div>
                <% } %>
                <p class="muted" style="margin:0 0 10px"><%= ValidationUtil.escapeHtml(rv.getComment()) %></p>
                <% if (rv.getPhotoUrl() != null && !rv.getPhotoUrl().isBlank()) { %>
                    <img src="<%= ValidationUtil.escapeHtml(rv.getPhotoUrl()) %>" alt="Review Photo" loading="lazy" style="margin-bottom:10px;max-height:140px;border-radius:10px;object-fit:cover">
                <% } %>
                <button type="button" class="btn btn-outline btn-sm" style="min-height:32px;padding:3px 10px;font-size:0.74rem" onclick="markReviewHelpful(this, <%= revIdx++ %>)">👍 Helpful (<span><%= (rv.getReviewId() % 7) + 2 %></span>)</button>
            </div>
        <%  }
        } else { %>
            <div class="card card-pad muted">No reviews yet. Order and share the first rating!</div>
        <% } %>
    </div>
</div>

<!-- Swipe-to-Dismiss Dish Customization Bottom Sheet -->
<div id="customizeModal" class="ck-sheet-backdrop center-desktop">
    <div class="ck-sheet" role="dialog" aria-modal="true" aria-label="Customize Dish">
        <div class="ck-sheet-handle"></div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
            <h3 id="custDishTitle">Customize Dish</h3>
            <button type="button" class="btn btn-outline btn-sm" onclick="closeCustomizeSheet()">✕</button>
        </div>
        <div class="form-group">
            <label class="form-label">Portion / Size</label>
            <select id="custSize" class="select" onchange="calcCustomPrice()">
                <option value="Regular" data-extra="0">Regular Portion (Base price)</option>
                <option value="Large" data-extra="90">Large Family Pack (+₹90 preference note)</option>
            </select>
        </div>
        <div class="form-group">
            <label class="form-label">Spice Level</label>
            <select id="custSpice" class="select">
                <option value="Medium">Medium Spice (Chef Standard)</option>
                <option value="Mild">Mild / Kid-Friendly</option>
                <option value="Extra Fiery">Extra Fiery 🌶️</option>
            </select>
        </div>
        <div class="form-group">
            <label class="form-label">Add-ons (Included Preference)</label>
            <div style="display:flex;gap:12px;flex-wrap:wrap;font-size:0.86rem">
                <label><input type="checkbox" class="js-cust-addon" value="Extra Cheese" onchange="calcCustomPrice()"> Extra Cheese</label>
                <label><input type="checkbox" class="js-cust-addon" value="Mint Chutney" onchange="calcCustomPrice()"> Mint Chutney</label>
                <label><input type="checkbox" class="js-cust-addon" value="Garlic Mayo Dip" onchange="calcCustomPrice()"> Garlic Mayo Dip</label>
            </div>
        </div>
        <button type="button" id="custConfirmBtn" class="btn btn-primary" style="width:100%" onclick="confirmCustomDishAdd()">Add Item →</button>
    </div>
</div>

<div id="sticky-cart-bar" class="sticky-cart-bar" style="display:<%= cartItemTotal > 0 ? "flex" : "none" %>">
    <div>
        <strong id="sticky-cart-items"><%= cartItemTotal %> <%= cartItemTotal == 1 ? "item added" : "items added" %></strong>
        <span style="opacity:0.8;margin:0 8px">|</span>
        <strong id="sticky-cart-total">₹<%= cartSubtotal %></strong>
    </div>
    <a href="<%= ctx %>/cart" style="color:#FFF;font-weight:800;font-size:0.95rem">VIEW CART →</a>
</div>
<script>
var pendingCustomDish = null;
function openCustomizeModal(ctx, itemId, name, price) {
    pendingCustomDish = { ctx: ctx, itemId: itemId, name: name, price: Number(price) || 0 };
    document.getElementById('custDishTitle').textContent = name + ' (₹' + price + ')';
    document.getElementById('customizeModal').classList.add('open');
    document.getElementById('customizeModal').style.display = 'flex';
    calcCustomPrice();
}
function closeCustomizeSheet() {
    var m = document.getElementById('customizeModal');
    if (m) { m.classList.remove('open'); m.style.display = 'none'; }
}
function calcCustomPrice() {
    if (!pendingCustomDish) return;
    var sizeSel = document.getElementById('custSize');
    var extra = sizeSel && sizeSel.options[sizeSel.selectedIndex] ? Number(sizeSel.options[sizeSel.selectedIndex].dataset.extra || 0) : 0;
    var est = pendingCustomDish.price + extra;
    var btn = document.getElementById('custConfirmBtn');
    if (btn) btn.textContent = 'Add Customized Item · ~₹' + est.toFixed(0) + ' →';
}
function confirmCustomDishAdd() {
    if (!pendingCustomDish) return;
    var size = document.getElementById('custSize').value;
    var spice = document.getElementById('custSpice').value;
    var addons = [];
    document.querySelectorAll('.js-cust-addon:checked').forEach(function (cb) { addons.push(cb.value); });
    var note = size + ', ' + spice + (addons.length ? (', +' + addons.join(' & ')) : '');
    localStorage.setItem('cwCustom_' + pendingCustomDish.itemId, note);
    closeCustomizeSheet();
    addToCartAjax(pendingCustomDish.ctx, pendingCustomDish.itemId, pendingCustomDish.name, document.getElementById('custConfirmBtn'));
    showToast('Customized (' + note + ') added to cart!', 'success');
}
function markReviewHelpful(btn, idx) {
    if (btn.dataset.voted === '1') return;
    btn.dataset.voted = '1';
    var sp = btn.querySelector('span');
    if (sp) sp.textContent = String(Number(sp.textContent || 0) + 1);
    btn.style.borderColor = 'var(--brand)';
    btn.style.color = 'var(--brand)';
    if (typeof ckFeedback === 'function') ckFeedback('tap');
}

// Phase 5: Sticky category scroll-spy when browsing full menu
(function () {
    var rows = Array.prototype.slice.call(document.querySelectorAll('.js-menu-card'));
    var chips = Array.prototype.slice.call(document.querySelectorAll('.js-menu-cat-chip'));
    if (!rows.length || chips.length <= 1) return;
    window.addEventListener('scroll', function () {
        var allBtn = chips[0];
        if (!allBtn || !allBtn.classList.contains('active')) return;
        var currentCat = '';
        for (var i = 0; i < rows.length; i++) {
            var rect = rows[i].getBoundingClientRect();
            if (rect.top <= 170 && rect.bottom > 120) {
                currentCat = rows[i].getAttribute('data-cat') || '';
                break;
            }
        }
        if (currentCat) {
            chips.forEach(function (ch) {
                if (ch === allBtn) return;
                ch.classList.toggle('scroll-spy-active', ch.textContent.trim() === currentCat);
            });
        }
    }, { passive: true });
})();
</script>
<% } %>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
