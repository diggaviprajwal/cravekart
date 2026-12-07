<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.util.ValidationUtil" %>
<%
    String onboardType = (String) request.getAttribute("onboardType");
    boolean isRest = "RESTAURANT".equals(onboardType);
    request.setAttribute("pageTitle", (isRest ? "Partner With Us" : "Ride With Us") + " — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div style="max-width:680px;margin:20px auto">
    <div style="display:flex;gap:10px;margin-bottom:14px">
        <a href="<%= ctx %>/partner-with-us" class="sw-chip <%= isRest ? "active" : "" %>">🍳 Partner Kitchen Registration</a>
        <a href="<%= ctx %>/ride-with-us" class="sw-chip <%= !isRest ? "active" : "" %>">🛵 Delivery Partner Registration</a>
    </div>

    <div class="card card-pad">
        <h1 style="font-size:1.65rem;margin-bottom:6px"><%= isRest ? "Partner Your Kitchen With CraveKart" : "Ride & Earn With CraveKart" %></h1>
        <p class="muted" style="margin-bottom:18px"><%= isRest
                ? "Submit your FSSAI license, cuisines, and kitchen pin. Our ops team approves verified kitchens quickly."
                : "Submit your vehicle, driving license, and UPI payout ID. Admin approves verified riders to go online." %></p>

        <form action="<%= ctx %>/<%= isRest ? "partner-with-us" : "ride-with-us" %>" method="post">
            <div class="grid-2" style="gap:12px">
                <div class="form-group"><label class="form-label">Owner / Full Name</label><input type="text" name="fullName" class="input" required></div>
                <div class="form-group"><label class="form-label">Email Address</label><input type="email" name="email" class="input" required></div>
                <div class="form-group"><label class="form-label">Mobile (+91)</label><input type="tel" name="phone" class="input" placeholder="9876543210" required></div>
                <div class="form-group"><label class="form-label">Password (min 6 chars)</label><input type="password" name="password" class="input" minlength="6" required></div>
            </div>

            <% if (isRest) { %>
                <div class="grid-2" style="gap:12px;margin-top:6px">
                    <div class="form-group"><label class="form-label">Restaurant Name</label><input type="text" name="restaurantName" class="input" required></div>
                    <div class="form-group"><label class="form-label">Cuisines (comma separated)</label><input type="text" name="cuisineType" class="input" placeholder="Biryani, North Indian" required></div>
                    <div class="form-group"><label class="form-label">FSSAI Number</label><input type="text" name="fssaiNo" class="input" placeholder="11226334000999" required></div>
                    <div class="form-group"><label class="form-label">City</label><input type="text" name="city" class="input" value="Bengaluru" required></div>
                </div>
                <div class="form-group"><label class="form-label">Kitchen Street Address</label><input type="text" name="address" class="input" required></div>
                <div class="grid-2" style="gap:12px">
                    <div class="form-group"><label class="form-label">Latitude</label><input type="text" name="lat" class="input" value="12.9166" required></div>
                    <div class="form-group"><label class="form-label">Longitude</label><input type="text" name="lng" class="input" value="77.6101" required></div>
                </div>
                <label style="display:flex;gap:8px;align-items:center;margin-bottom:14px;font-size:0.88rem">
                    <input type="checkbox" name="isPureVeg" value="true"> 🟢 This kitchen is 100% Pure Vegetarian
                </label>
            <% } else { %>
                <div class="grid-2" style="gap:12px;margin-top:6px">
                    <div class="form-group"><label class="form-label">Vehicle Type</label><select name="vehicleType" class="select"><option value="Electric Scooter">Electric Scooter</option><option value="Motorcycle">Motorcycle</option><option value="Bicycle">E-Cycle</option></select></div>
                    <div class="form-group"><label class="form-label">Vehicle Plate Number</label><input type="text" name="vehicleNumber" class="input" placeholder="KA-01-EV-4820" required></div>
                    <div class="form-group"><label class="form-label">Driving License Number</label><input type="text" name="licenseNumber" class="input" placeholder="KA01-20240012345" required></div>
                    <div class="form-group"><label class="form-label">Payout UPI ID</label><input type="text" name="payoutUpi" class="input" placeholder="rider@okaxis" required></div>
                    <div class="form-group"><label class="form-label">Operating City / Zone</label><input type="text" name="city" class="input" value="Bengaluru" required></div>
                </div>
            <% } %>

            <button type="submit" class="btn btn-primary" style="width:100%">Submit Application for Verification →</button>
        </form>
    </div>
</div>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
