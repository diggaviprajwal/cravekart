<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.Map, java.util.Collections, com.fooddelivery.model.User, com.fooddelivery.model.Address, com.fooddelivery.model.DeliveryPartner, com.fooddelivery.model.Restaurant, com.fooddelivery.util.ValidationUtil" %>
<%
    String ctx = request.getContextPath();
    User user = (User) session.getAttribute("loggedUser");
    if (user == null) {
        response.sendRedirect(ctx + "/login?next=/profile");
        return;
    }

    request.setAttribute("pageTitle", "My Profile & Settings — CraveKart");
    List<Address> addresses = (List<Address>) request.getAttribute("addresses");
    if (addresses == null) addresses = Collections.emptyList();
    List<Map<String, Object>> loginHistory = (List<Map<String, Object>>) request.getAttribute("loginHistory");
    if (loginHistory == null) loginHistory = Collections.emptyList();
    DeliveryPartner myPartner = (DeliveryPartner) request.getAttribute("myPartner");
    Integer partnerDeliveredCount = (Integer) request.getAttribute("partnerDeliveredCount");
    int deliveredTrips = partnerDeliveredCount != null ? partnerDeliveredCount : 0;
    List<Restaurant> ownedRestaurants = (List<Restaurant>) request.getAttribute("ownedRestaurants");
    if (ownedRestaurants == null) ownedRestaurants = Collections.emptyList();

    String role = user.getRole() != null ? user.getRole() : "CUSTOMER";
    boolean isCustomer = "CUSTOMER".equals(role);
    boolean isRider = "DELIVERY_PARTNER".equals(role);
    boolean isOwner = "RESTAURANT_OWNER".equals(role);
    boolean isAdmin = "ADMIN".equals(role);

    String roleLabel = isRider ? "Delivery Rider"
            : (isOwner ? "Hotel & Restaurant Owner"
            : (isAdmin ? "Platform Admin" : "Customer"));
    String roleIcon = isRider ? "🛵" : (isOwner ? "🏪" : (isAdmin ? "🛡️" : "🍽️"));

    String fullName = user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : "CraveKart User";
    String[] parts = fullName.trim().split("\\s+");
    String initials = (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase();
    String emailVal = user.getEmail() != null ? user.getEmail() : "";
    String phoneVal = user.getPhone() != null ? user.getPhone() : "";
    String refCode = user.getReferralCode() != null && !user.getReferralCode().isBlank() ? user.getReferralCode() : ("CK" + user.getUserId());
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<style>
.prof-hero {
    background: linear-gradient(135deg, #211109 0%, #3d1d0f 55%, #190d07 100%);
    color: #fff8f1;
    border-radius: 22px;
    padding: 22px 24px;
    margin: 10px 0 20px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 16px;
    flex-wrap: wrap;
    max-width: 100%;
    overflow: hidden;
    box-shadow: var(--shadow-lg);
}
.prof-id-wrap { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; min-width: 0; flex: 1 1 260px; max-width: 100%; }
.prof-id-wrap > div:last-child { min-width: 0; flex: 1; word-break: break-word; }
.prof-avatar {
    width: 64px; height: 64px; border-radius: 50%;
    background: var(--brand-grad);
    color: #fff; font-family: 'Outfit', sans-serif; font-weight: 900; font-size: 1.4rem;
    display: grid; place-items: center;
    box-shadow: 0 10px 26px rgba(255, 82, 0, 0.45);
    border: 3px solid rgba(255,255,255,0.22);
    flex-shrink: 0;
}
.prof-chip-row { display: flex; gap: 6px; flex-wrap: wrap; margin-top: 8px; }
.prof-pill {
    display: inline-flex; align-items: center; gap: 5px;
    padding: 4px 10px; border-radius: 999px; font-size: 0.72rem; font-weight: 700;
    background: rgba(255,255,255,0.12); color: #fff8f1; border: 1px solid rgba(255,255,255,0.16);
}
.prof-pill.good { background: rgba(16,185,129,0.22); border-color: rgba(52,211,153,0.45); color: #a7f3d0; }
.prof-stats-row { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; min-width: 0; max-width: 100%; }
.prof-stat-box {
    background: rgba(255,255,255,0.08);
    border: 1px solid rgba(255,255,255,0.14);
    border-radius: 14px; padding: 9px 14px; min-width: 0; flex: 1 1 auto;
}
.prof-stat-box small { display: block; font-size: 0.68rem; opacity: 0.75; text-transform: uppercase; letter-spacing: 0.04em; }
.prof-stat-box strong { font-size: 1rem; color: #fff; }
.prof-sec-title { font-size: 1.15rem; margin: 22px 0 12px; display: flex; align-items: center; gap: 8px; }
@media (max-width: 680px) {
    .prof-hero { padding: 16px; border-radius: 18px; margin: 4px 0 16px; gap: 12px; }
    .prof-avatar { width: 52px; height: 52px; font-size: 1.15rem; }
    .prof-hero h1 { font-size: 1.24rem !important; }
    .prof-stats-row { width: 100%; }
    .prof-stats-row .btn { width: 100%; }
}
</style>

<!-- Unified Identity Hero Banner (All Roles) -->
<section class="prof-hero">
    <div class="prof-id-wrap">
        <div class="prof-avatar"><%= ValidationUtil.escapeHtml(initials) %></div>
        <div>
            <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
                <h1 style="margin:0;color:#fff;font-size:1.55rem"><%= ValidationUtil.escapeHtml(fullName) %></h1>
                <span class="vip-badge"><%= roleIcon %> <%= ValidationUtil.escapeHtml(roleLabel) %></span>
            </div>
            <div style="font-size:0.88rem;color:rgba(255,248,241,0.82);margin-top:4px">
                ✉️ <%= ValidationUtil.escapeHtml(emailVal) %>
                <% if (!phoneVal.isBlank()) { %> · 📞 <%= ValidationUtil.escapeHtml(phoneVal) %><% } %>
            </div>
            <div class="prof-chip-row">
                <span class="prof-pill <%= user.isEmailVerified() ? "good" : "" %>">
                    <%= user.isEmailVerified() ? "✓ Email Verified" : "Email Editable Below" %>
                </span>
                <span class="prof-pill <%= user.isPhoneVerified() ? "good" : "" %>">
                    <%= user.isPhoneVerified() ? "✓ Phone Verified" : (phoneVal.isBlank() ? "Add Phone Below" : "Phone Linked") %>
                </span>
                <span class="prof-pill">🔑 <%= ValidationUtil.escapeHtml(user.getAuthProvider() != null ? user.getAuthProvider() : "LOCAL") %></span>
                <span class="prof-pill">🆔 #<%= user.getUserId() %></span>
            </div>
        </div>
    </div>

    <div class="prof-stats-row">
        <div class="prof-stat-box">
            <small>Wallet Balance</small>
            <strong>₹<%= user.getWalletBalance() != null ? user.getWalletBalance() : "0.00" %></strong>
        </div>
        <div class="prof-stat-box">
            <small>CraveClub XP</small>
            <strong><%= user.getXpPoints() %> XP</strong>
        </div>
        <% if (isRider) { %>
            <a href="<%= ctx %>/delivery" class="btn btn-primary">🛵 Delivery Console →</a>
        <% } else if (isOwner) { %>
            <a href="<%= ctx %>/restaurant-dashboard" class="btn btn-primary">🏪 Kitchen Console →</a>
        <% } else if (isAdmin) { %>
            <a href="<%= ctx %>/admin" class="btn btn-primary">🛡️ Admin Console →</a>
        <% } else { %>
            <a href="<%= ctx %>/restaurants" class="btn btn-primary">🍽️ Browse Kitchens →</a>
        <% } %>
    </div>
</section>

<!-- Personal & Contact Details (Editable for Customer, Rider, Owner & Admin) -->
<div class="grid-2" style="align-items:start;margin-bottom:24px">
    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
            <div>
                <h3 style="margin:0">Personal &amp; Contact Details</h3>
                <div class="muted" style="font-size:0.8rem">Update your display name, email address, and mobile number</div>
            </div>
            <span class="status-chip status-CONFIRMED"><%= ValidationUtil.escapeHtml(role) %></span>
        </div>
        <form action="<%= ctx %>/profile" method="post">
            <input type="hidden" name="action" value="updateProfile">
            <div class="form-group">
                <label class="form-label" for="profFullName">Full Name</label>
                <input type="text" id="profFullName" name="fullName" class="input" value="<%= ValidationUtil.escapeHtml(user.getFullName()) %>" required>
            </div>
            <div class="form-group">
                <label class="form-label" for="profEmail">Email Address</label>
                <input type="email" id="profEmail" name="email" class="input" value="<%= ValidationUtil.escapeHtml(emailVal) %>" required>
                <small class="muted" style="display:block;margin-top:4px;font-size:0.75rem">Used for invoices, notifications &amp; account sign-in.</small>
            </div>
            <div class="form-group">
                <label class="form-label" for="profPhone">Phone Number</label>
                <input type="text" id="profPhone" name="phone" class="input" value="<%= ValidationUtil.escapeHtml(phoneVal) %>" placeholder="+91 9876543210">
                <small class="muted" style="display:block;margin-top:4px;font-size:0.75rem">Enter 10-digit mobile number or with +91 country code.</small>
            </div>
            <button type="submit" class="btn btn-primary">Save Contact Changes</button>
        </form>
    </div>

    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
            <div>
                <h3 style="margin:0">Password &amp; Sign-In Security</h3>
                <div class="muted" style="font-size:0.8rem">Keep your account credentials up to date</div>
            </div>
            <span class="status-chip status-PLACED">Protected</span>
        </div>
        <form action="<%= ctx %>/profile" method="post">
            <input type="hidden" name="action" value="changePassword">
            <% if (!"GOOGLE".equalsIgnoreCase(user.getAuthProvider())) { %>
            <div class="form-group">
                <label class="form-label" for="curPwd">Current Password</label>
                <input type="password" id="curPwd" name="currentPassword" class="input" placeholder="Enter current password" required>
            </div>
            <% } %>
            <div class="form-group">
                <label class="form-label" for="newPwd">New Password</label>
                <input type="password" id="newPwd" name="newPassword" class="input" minlength="6" placeholder="At least 6 characters" required>
            </div>
            <div class="form-group">
                <label class="form-label" for="confPwd">Confirm New Password</label>
                <input type="password" id="confPwd" name="confirmPassword" class="input" minlength="6" placeholder="Re-enter new password" required>
            </div>
            <button type="submit" class="btn btn-dark">Update Password</button>
        </form>
    </div>
</div>

<!-- ROLE-SPECIFIC SECTION 1: DELIVERY RIDER DETAILS (Editable) -->
<% if (isRider) {
    String vType = myPartner != null && myPartner.getVehicleType() != null ? myPartner.getVehicleType() : "Electric Scooter";
    String vNum = myPartner != null && myPartner.getVehicleNumber() != null ? myPartner.getVehicleNumber() : "";
    String lic = myPartner != null && myPartner.getLicenseNumber() != null ? myPartner.getLicenseNumber() : "";
    String rCity = myPartner != null && myPartner.getCurrentCity() != null ? myPartner.getCurrentCity() : "Bengaluru";
    String rZone = myPartner != null && myPartner.getZoneName() != null ? myPartner.getZoneName() : rCity;
    String rUpi = myPartner != null && myPartner.getPayoutUpi() != null ? myPartner.getPayoutUpi() : "";
    String rAvail = myPartner != null && myPartner.getAvailabilityStatus() != null ? myPartner.getAvailabilityStatus() : "OFFLINE";
    String rAppr = myPartner != null && myPartner.getApprovalStatus() != null ? myPartner.getApprovalStatus() : "PENDING";
%>
<h2 class="prof-sec-title">🛵 Rider Profile, Vehicle &amp; Payout Details</h2>
<div class="card card-pad" style="margin-bottom:24px;border:1.5px solid rgba(255,82,0,0.22)">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:16px">
        <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center">
            <span class="status-chip <%= "APPROVED".equals(rAppr) ? "status-DELIVERED" : "status-PLACED" %>">Approval: <%= ValidationUtil.escapeHtml(rAppr) %></span>
            <span class="status-chip status-CONFIRMED">Status: <%= ValidationUtil.escapeHtml(rAvail) %></span>
            <% if (myPartner != null && myPartner.getRating() != null) { %>
                <span class="status-chip status-PREPARING">★ <%= myPartner.getRating() %> Rating</span>
            <% } %>
            <span class="status-chip">📦 <%= deliveredTrips %> Deliveries Completed</span>
        </div>
        <a href="<%= ctx %>/approval-status" class="btn btn-outline btn-sm">Check Approval Status</a>
    </div>

    <form action="<%= ctx %>/profile" method="post">
        <input type="hidden" name="action" value="updateRiderProfile">
        <div class="grid-3" style="gap:12px">
            <div class="form-group">
                <label class="form-label">Vehicle Type</label>
                <select name="vehicleType" class="select">
                    <option value="Electric Scooter" <%= "Electric Scooter".equalsIgnoreCase(vType) ? "selected" : "" %>>Electric Scooter</option>
                    <option value="Motorcycle" <%= "Motorcycle".equalsIgnoreCase(vType) ? "selected" : "" %>>Motorcycle</option>
                    <option value="Scooter" <%= "Scooter".equalsIgnoreCase(vType) ? "selected" : "" %>>Scooter</option>
                    <option value="EV Bike" <%= "EV Bike".equalsIgnoreCase(vType) ? "selected" : "" %>>EV Bike</option>
                    <option value="Bicycle" <%= "Bicycle".equalsIgnoreCase(vType) ? "selected" : "" %>>Bicycle</option>
                </select>
            </div>
            <div class="form-group">
                <label class="form-label">Vehicle Registration Number</label>
                <input type="text" name="vehicleNumber" class="input" value="<%= ValidationUtil.escapeHtml(vNum) %>" placeholder="KA-01-EV-9000" required>
            </div>
            <div class="form-group">
                <label class="form-label">Driving License Number</label>
                <input type="text" name="licenseNumber" class="input" value="<%= ValidationUtil.escapeHtml(lic) %>" placeholder="DL-1420110012345">
            </div>
            <div class="form-group">
                <label class="form-label">Operating City</label>
                <input type="text" name="currentCity" class="input" value="<%= ValidationUtil.escapeHtml(rCity) %>" required>
            </div>
            <div class="form-group">
                <label class="form-label">Preferred Delivery Zone</label>
                <input type="text" name="zoneName" class="input" value="<%= ValidationUtil.escapeHtml(rZone) %>" placeholder="Koramangala / BTM">
            </div>
            <div class="form-group">
                <label class="form-label">Payout UPI ID</label>
                <input type="text" name="payoutUpi" class="input" value="<%= ValidationUtil.escapeHtml(rUpi) %>" placeholder="rider@okaxis">
            </div>
        </div>
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-top:8px">
            <div style="display:flex;align-items:center;gap:10px">
                <label class="form-label" style="margin:0">Duty Availability:</label>
                <select name="availabilityStatus" class="select" style="width:auto">
                    <option value="AVAILABLE" <%= "AVAILABLE".equals(rAvail) ? "selected" : "" %>>🟢 AVAILABLE (Online)</option>
                    <option value="OFFLINE" <%= "OFFLINE".equals(rAvail) ? "selected" : "" %>>⚫ OFFLINE</option>
                    <option value="BUSY" <%= "BUSY".equals(rAvail) ? "selected" : "" %>>🟡 BUSY</option>
                </select>
            </div>
            <button type="submit" class="btn btn-primary">Save Rider &amp; Vehicle Details</button>
        </div>
    </form>
</div>
<% } %>

<!-- ROLE-SPECIFIC SECTION 2: HOTEL / RESTAURANT OWNER DETAILS (Editable) -->
<% if (isOwner) { %>
<h2 class="prof-sec-title">🏪 Hotel &amp; Restaurant Details</h2>
    <% if (ownedRestaurants.isEmpty()) { %>
    <div class="card card-pad" style="margin-bottom:24px">
        <h3 style="margin-top:0">No Hotel / Kitchen Registered Yet</h3>
        <p class="muted">You haven't linked a restaurant kitchen to this owner account yet. Register your restaurant or check your onboarding status.</p>
        <div style="display:flex;gap:10px;flex-wrap:wrap">
            <a href="<%= ctx %>/partner-with-us" class="btn btn-primary">+ Register Your Hotel / Kitchen</a>
            <a href="<%= ctx %>/approval-status" class="btn btn-outline">View Approval Status</a>
        </div>
    </div>
    <% } else {
        for (Restaurant rest : ownedRestaurants) { %>
        <div class="card card-pad" style="margin-bottom:20px;border:1.5px solid rgba(255,82,0,0.2)">
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:16px">
                <div>
                    <h3 style="margin:0"><%= ValidationUtil.escapeHtml(rest.getName()) %> <small class="muted">#<%= rest.getRestaurantId() %></small></h3>
                    <div class="muted" style="font-size:0.82rem">★ <%= rest.getRating() %> (<%= rest.getRatingCount() %> ratings) · <%= ValidationUtil.escapeHtml(rest.getCity()) %></div>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap">
                    <span class="status-chip <%= rest.isApproved() ? "status-DELIVERED" : "status-PLACED" %>"><%= rest.isApproved() ? "APPROVED" : "PENDING APPROVAL" %></span>
                    <span class="status-chip <%= rest.isOpen() ? "status-CONFIRMED" : "status-CANCELLED" %>"><%= rest.isOpen() ? "OPEN NOW" : "CLOSED" %></span>
                    <a href="<%= ctx %>/restaurant-dashboard?restaurantId=<%= rest.getRestaurantId() %>" class="btn btn-outline btn-sm">Open Kitchen Orders →</a>
                </div>
            </div>

            <form action="<%= ctx %>/profile" method="post">
                <input type="hidden" name="action" value="updateOwnerRestaurant">
                <input type="hidden" name="restaurantId" value="<%= rest.getRestaurantId() %>">
                <div class="grid-3" style="gap:12px">
                    <div class="form-group">
                        <label class="form-label">Hotel / Kitchen Name</label>
                        <input type="text" name="restName" class="input" value="<%= ValidationUtil.escapeHtml(rest.getName()) %>" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Cuisine Types</label>
                        <input type="text" name="cuisineType" class="input" value="<%= ValidationUtil.escapeHtml(rest.getCuisineType()) %>" placeholder="Biryani, North Indian, South Indian" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Business Phone</label>
                        <input type="text" name="restPhone" class="input" value="<%= ValidationUtil.escapeHtml(rest.getPhone()) %>">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Business Email</label>
                        <input type="email" name="restEmail" class="input" value="<%= ValidationUtil.escapeHtml(rest.getEmail()) %>">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Street Address</label>
                        <input type="text" name="restAddress" class="input" value="<%= ValidationUtil.escapeHtml(rest.getAddress()) %>" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Locality / Area</label>
                        <input type="text" name="restArea" class="input" value="<%= ValidationUtil.escapeHtml(rest.getArea() != null ? rest.getArea() : rest.getCity()) %>">
                    </div>
                    <div class="form-group">
                        <label class="form-label">City</label>
                        <input type="text" name="restCity" class="input" value="<%= ValidationUtil.escapeHtml(rest.getCity()) %>" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">FSSAI License No.</label>
                        <input type="text" name="fssaiNo" class="input" value="<%= ValidationUtil.escapeHtml(rest.getFssaiNo()) %>" placeholder="11223344556677">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Promo Offer Banner</label>
                        <input type="text" name="offerText" class="input" value="<%= ValidationUtil.escapeHtml(rest.getOfferText()) %>" placeholder="FLAT 20% OFF above ₹299">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Cost for Two (₹)</label>
                        <input type="number" name="costForTwo" class="input" min="50" step="10" value="<%= rest.getCostForTwo() != null ? rest.getCostForTwo().intValue() : 350 %>">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Minimum Order (₹)</label>
                        <input type="number" name="minOrderAmount" class="input" min="0" step="10" value="<%= rest.getMinOrderAmount() != null ? rest.getMinOrderAmount().intValue() : 149 %>">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Est. Delivery Time (mins)</label>
                        <input type="number" name="deliveryTimeMins" class="input" min="10" max="90" value="<%= rest.getDeliveryTimeMins() %>">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Delivery Radius (km)</label>
                        <input type="number" name="deliveryRadiusKm" class="input" min="1" max="30" step="0.5" value="<%= rest.getDeliveryRadiusKm() %>">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Opening Time</label>
                        <input type="text" name="openingTime" class="input" value="<%= ValidationUtil.escapeHtml(rest.getOpeningTime()) %>" placeholder="08:00">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Closing Time</label>
                        <input type="text" name="closingTime" class="input" value="<%= ValidationUtil.escapeHtml(rest.getClosingTime()) %>" placeholder="23:30">
                    </div>
                </div>
                <div class="form-group">
                    <label class="form-label">Description</label>
                    <input type="text" name="restDescription" class="input" value="<%= ValidationUtil.escapeHtml(rest.getDescription()) %>">
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px">
                    <div style="display:flex;gap:18px;flex-wrap:wrap;font-size:0.9rem;font-weight:700">
                        <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
                            <input type="checkbox" name="isPureVeg" <%= rest.isPureVeg() ? "checked" : "" %>> 🟢 100% Pure Veg Kitchen
                        </label>
                        <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
                            <input type="checkbox" name="isOpen" <%= rest.isOpen() ? "checked" : "" %>> Accepting Live Orders Now
                        </label>
                    </div>
                    <button type="submit" class="btn btn-primary">Save Hotel Details</button>
                </div>
            </form>
        </div>
    <% }
    } %>
<% } %>

<!-- ROLE-SPECIFIC SECTION 3: CUSTOMER CRAVECLUB REWARDS & PREFERENCES -->
<% if (isCustomer) { %>
<div class="grid-3" style="margin-bottom:24px">
    <div class="card card-pad" style="background:linear-gradient(135deg,#261812,#14100E);color:#FFF;border:none">
        <div style="display:flex;justify-content:space-between;align-items:center">
            <span class="vip-badge">🏅 GOLD GOURMET</span>
            <strong style="color:var(--brand-3)">🔥 4-Week Streak</strong>
        </div>
        <h3 style="color:#FFF;margin:10px 0 4px"><%= user.getXpPoints() %> / 600 XP</h3>
        <div style="height:8px;border-radius:99px;background:rgba(255,255,255,0.16);overflow:hidden;margin-bottom:10px">
            <div style="width:<%= Math.min(100, Math.round(user.getXpPoints() * 100.0 / 600.0)) %>%;height:100%;background:var(--brand-grad)"></div>
        </div>
        <div style="font-size:0.78rem;opacity:0.8">Badges: ⚡ Express Hopper · 🍛 Biryani Lover</div>
    </div>

    <div class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <strong>🎁 Bonus Scratch Card</strong>
            <span class="status-chip status-PLACED">1 Ready</span>
        </div>
        <div id="scratchRevealBox" onclick="revealScratchReward(this)" style="cursor:pointer;padding:16px;border-radius:14px;background:repeating-linear-gradient(45deg,#FF5200,#FC8019 10px,#F59E0B 10px,#F59E0B 20px);color:#FFF;text-align:center;font-weight:800">
            ✨ Tap to Scratch &amp; Reveal Code
        </div>
        <div class="muted" style="font-size:0.76rem;margin-top:8px">Invite Friends: <strong><%= ValidationUtil.escapeHtml(refCode) %></strong> <button type="button" style="border:none;background:none;color:var(--brand);font-weight:800;cursor:pointer" onclick="navigator.clipboard&&navigator.clipboard.writeText('<%= ValidationUtil.escapeHtml(refCode) %>');showToast('Referral code copied!','success')">Copy</button></div>
    </div>

    <div class="card card-pad">
        <strong style="display:block;margin-bottom:10px">🔔 Notification Preferences</strong>
        <div style="display:flex;flex-direction:column;gap:8px;font-size:0.84rem">
            <label class="ck-switch"><input type="checkbox" checked onchange="showToast('Live order alerts updated','success')"><span class="ck-switch-track"><span class="ck-switch-thumb"></span></span> Live GPS &amp; Order Alerts</label>
            <label class="ck-switch"><input type="checkbox" checked onchange="showToast('Offer notifications updated','success')"><span class="ck-switch-track"><span class="ck-switch-thumb"></span></span> Weekend Drops &amp; Coupons</label>
        </div>
    </div>
</div>
<script>
function revealScratchReward(el) {
    if (el.dataset.done) return;
    el.dataset.done = '1';
    el.style.background = 'var(--green-soft)';
    el.style.color = 'var(--green-dark)';
    el.innerHTML = '🎉 Unlocked: <strong>CRAVE100</strong> (Flat ₹100 Off)';
    if (typeof launchOrderConfetti === 'function') launchOrderConfetti();
    showToast('Bonus coupon CRAVE100 unlocked!', 'success');
}
</script>
<% } %>

<!-- DELIVERY ADDRESSES + MAP PIN PICKER (All Roles Can Save Personal Addresses) -->
<div class="card card-pad" style="margin-bottom:24px">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px">
        <h3 style="margin:0">📍 Add New Saved Address</h3>
        <button type="button" class="btn btn-primary btn-sm" onclick="detectProfileGps()">📡 Use Current Location (GPS)</button>
    </div>
    <div class="grid-2" style="align-items:start;gap:18px">
        <div style="border:1px solid var(--border);border-radius:12px;overflow:hidden">
            <div id="profileAddrMap" style="height:240px;width:100%"></div>
            <div style="padding:8px 12px;background:var(--canvas);font-size:0.78rem;display:flex;justify-content:space-between;align-items:center">
                <span class="muted">📍 Drag pin to auto-fill address details</span>
                <span id="profPinLabel" style="font-weight:700">12.9166, 77.6101</span>
            </div>
        </div>
        <form action="<%= ctx %>/profile" method="post">
            <input type="hidden" name="action" value="addAddress">
            <input type="hidden" name="lat" id="profLatInput" value="12.9166">
            <input type="hidden" name="lng" id="profLngInput" value="77.6101">
            <div class="grid-2" style="gap:10px">
                <div class="form-group">
                    <label class="form-label">Label</label>
                    <select name="label" class="select">
                        <option value="Home">Home</option>
                        <option value="Work">Work</option>
                        <option value="Other">Other</option>
                    </select>
                </div>
                <div class="form-group">
                    <label class="form-label">Postal Code</label>
                    <input type="text" name="postalCode" id="profPostalInput" class="input" placeholder="560038" required>
                </div>
            </div>
            <div class="form-group">
                <label class="form-label">Street / Flat / Building</label>
                <input type="text" name="streetAddress" id="profStreetInput" class="input" placeholder="Flat 402, Skyview Residency" required>
            </div>
            <div class="form-group">
                <label class="form-label">Landmark (optional)</label>
                <input type="text" name="landmark" id="profLandmarkInput" class="input" placeholder="Near Indiranagar Metro">
            </div>
            <div class="grid-2" style="gap:10px">
                <div class="form-group">
                    <label class="form-label">City</label>
                    <input type="text" name="city" id="profCityInput" class="input" value="Bengaluru" required>
                </div>
                <div class="form-group">
                    <label class="form-label">State</label>
                    <input type="text" name="state" id="profStateInput" class="input" value="Karnataka" required>
                </div>
            </div>
            <label style="display:flex;align-items:center;gap:8px;margin-bottom:16px;font-size:0.9rem;font-weight:600">
                <input type="checkbox" name="isDefault" checked> Set as default delivery address
            </label>
            <button type="submit" class="btn btn-dark">Save Address</button>
        </form>
    </div>
</div>

<h2 class="prof-sec-title">Saved Addresses</h2>
<div class="grid-3">
    <% if (!addresses.isEmpty()) {
        for (Address a : addresses) { %>
        <div class="card card-pad">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                <strong><%= ValidationUtil.escapeHtml(a.getLabel()) %></strong>
                <% if (a.isDefaultAddress()) { %>
                    <span class="status-chip status-DELIVERED">Default</span>
                <% } %>
            </div>
            <p class="muted" style="margin:0 0 8px"><%= ValidationUtil.escapeHtml(a.getFormattedAddress()) %></p>
            <% if (a.getLat() != null && a.getLng() != null) { %>
                <div style="font-size:0.74rem;color:var(--brand);font-weight:700;margin-bottom:12px">📍 Pinned (<%= String.format(java.util.Locale.US, "%.4f, %.4f", a.getLat(), a.getLng()) %>)</div>
            <% } %>
            <div style="display:flex;gap:8px">
                <% if (!a.isDefaultAddress()) { %>
                <form action="<%= ctx %>/profile" method="post">
                    <input type="hidden" name="action" value="setDefault">
                    <input type="hidden" name="addressId" value="<%= a.getAddressId() %>">
                    <button type="submit" class="btn btn-outline btn-sm">Make Default</button>
                </form>
                <% } %>
                <form action="<%= ctx %>/profile" method="post">
                    <input type="hidden" name="action" value="deleteAddress">
                    <input type="hidden" name="addressId" value="<%= a.getAddressId() %>">
                    <button type="submit" class="btn btn-danger btn-sm">Delete</button>
                </form>
            </div>
        </div>
    <%  }
    } else { %>
        <div class="card card-pad muted">No saved addresses yet. Add one above for instant checkout!</div>
    <% } %>
</div>

<!-- Account Security & Login History -->
<div class="card card-pad" style="margin-top:24px">
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px">
        <div>
            <h3 style="margin:0">🛡️ Account Security &amp; Login History</h3>
            <div class="muted" style="font-size:0.82rem">Referral Code: <strong><%= ValidationUtil.escapeHtml(refCode) %></strong> · CraveClub XP: <strong><%= user.getXpPoints() %> XP</strong></div>
        </div>
        <form action="<%= ctx %>/profile" method="post" style="margin:0">
            <input type="hidden" name="action" value="logoutAll">
            <button type="submit" class="btn btn-danger btn-sm">Sign Out From All Devices</button>
        </form>
    </div>
    <% if (!loginHistory.isEmpty()) { %>
    <div class="table-wrap">
    <table class="data-table">
        <thead><tr><th>Method</th><th>IP</th><th>Status</th><th>Time</th></tr></thead>
        <tbody>
            <% for (Map<String, Object> lh : loginHistory) { %>
            <tr>
                <td><strong><%= ValidationUtil.escapeHtml(String.valueOf(lh.get("method"))) %></strong></td>
                <td><%= ValidationUtil.escapeHtml(String.valueOf(lh.get("ip"))) %></td>
                <td><span class="status-chip <%= Boolean.TRUE.equals(lh.get("success")) ? "status-DELIVERED" : "status-CANCELLED" %>"><%= Boolean.TRUE.equals(lh.get("success")) ? "SUCCESS" : "FAILED" %></span></td>
                <td class="muted"><%= lh.get("at") != null ? lh.get("at") : "—" %></td>
            </tr>
            <% } %>
        </tbody>
    </table>
    </div>
    <% } else { %>
        <div class="muted" style="font-size:0.84rem">Recent sign-in events will appear here automatically.</div>
    <% } %>
</div>

<script>
var profPinPicker = null;
function detectProfileGps() {
    var lbl = document.getElementById('profPinLabel');
    if (!navigator.geolocation) {
        showToast('Geolocation is not supported on this device.', 'error');
        return;
    }
    if (lbl) lbl.textContent = 'Locating GPS...';
    navigator.geolocation.getCurrentPosition(function (pos) {
        var lat = Number(pos.coords.latitude).toFixed(6);
        var lng = Number(pos.coords.longitude).toFixed(6);
        document.getElementById('profLatInput').value = lat;
        document.getElementById('profLngInput').value = lng;
        if (lbl) lbl.textContent = lat + ', ' + lng;
        if (profPinPicker) profPinPicker.setPoint(lat, lng);
        if (window.MapService) {
            window.MapService.reverseGeocode('<%= ctx %>', lat, lng).then(function (info) {
                if (info.line1) document.getElementById('profStreetInput').value = info.line1;
                if (info.area) document.getElementById('profLandmarkInput').value = info.area;
                if (info.city) document.getElementById('profCityInput').value = info.city;
                if (info.state) document.getElementById('profStateInput').value = info.state;
                if (info.pincode) document.getElementById('profPostalInput').value = info.pincode;
            });
        }
        showToast('Pinned your current GPS location!', 'success');
    }, function () {
        if (lbl) lbl.textContent = 'GPS permission denied';
        showToast('Please enable device Location permission.', 'error');
    }, { enableHighAccuracy: true, maximumAge: 0, timeout: 12000 });
}
document.addEventListener('DOMContentLoaded', function () {
    if (!window.MapService || !document.getElementById('profileAddrMap')) return;
    profPinPicker = window.MapService.initPinPicker('profileAddrMap', {
        lat: 12.9166,
        lng: 77.6101,
        zoom: 14,
        onChange: function (lat, lng) {
            document.getElementById('profLatInput').value = lat;
            document.getElementById('profLngInput').value = lng;
            document.getElementById('profPinLabel').textContent = lat + ', ' + lng;
            window.MapService.reverseGeocode('<%= ctx %>', lat, lng).then(function (info) {
                if (info.line1) document.getElementById('profStreetInput').value = info.line1;
                if (info.area) document.getElementById('profLandmarkInput').value = info.area;
                if (info.city) document.getElementById('profCityInput').value = info.city;
                if (info.state) document.getElementById('profStateInput').value = info.state;
                if (info.pincode) document.getElementById('profPostalInput').value = info.pincode;
            });
        }
    });
});
</script>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
