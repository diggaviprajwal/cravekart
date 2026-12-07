<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.model.DeliveryPartner, com.fooddelivery.model.Restaurant, com.fooddelivery.model.User, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Application Status — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    User u = (User) session.getAttribute("loggedUser");
    Restaurant myRest = (Restaurant) request.getAttribute("myRestaurant");
    DeliveryPartner myPartner = (DeliveryPartner) request.getAttribute("myPartner");
    String ctx = request.getContextPath();

    String icon = "⏳";
    String heading = "Application Status: PENDING";
    String badgeClass = "status-PLACED";
    String summary = session.getAttribute("approvalPendingMsg") != null
            ? String.valueOf(session.getAttribute("approvalPendingMsg"))
            : "Your Kitchen / Rider onboarding documents are under verification by CraveKart Operations.";

    if (myRest != null) {
        if (myRest.isApproved()) {
            icon = "🎉";
            heading = "Approved & Live: " + myRest.getName();
            badgeClass = "status-DELIVERED";
            summary = "Your restaurant has been approved by Admin, saved in All Restaurants, and unlocked in your Kitchen Dashboard. Add dishes and turn orders ON anytime.";
        } else if ("SUSPENDED".equalsIgnoreCase(myRest.getStatus())) {
            icon = "⛔";
            heading = "Kitchen Paused / Suspended: " + myRest.getName();
            badgeClass = "status-CANCELLED";
            summary = "Your kitchen application was suspended by Admin. Contact support for re-verification.";
        } else {
            heading = "Kitchen Pending Approval: " + myRest.getName();
            summary = "Submitted! Admin needs to click Approve in Ops Console (/admin -> Manage Kitchens). Once approved, your restaurant goes live in All Restaurants.";
        }
    } else if (myPartner != null) {
        String st = myPartner.getApprovalStatus() != null ? myPartner.getApprovalStatus() : "PENDING";
        if ("APPROVED".equalsIgnoreCase(st)) {
            icon = "🎉";
            heading = "Rider KYC Approved!";
            badgeClass = "status-DELIVERED";
            summary = "Your delivery partner account is approved. Open Delivery Hub to go Online and accept orders.";
        } else if ("REJECTED".equalsIgnoreCase(st)) {
            icon = "⛔";
            heading = "Rider Application Rejected";
            badgeClass = "status-CANCELLED";
            summary = "Your delivery partner application was declined by Admin.";
        } else {
            heading = "Rider KYC Pending Approval";
            summary = "Submitted! Once Admin approves your KYC in Ops Console (/admin -> Users), you can go Online in Delivery Hub.";
        }
    }
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div class="card card-pad" style="max-width:580px;margin:28px auto;text-align:center">
    <div style="font-size:2.5rem;margin-bottom:8px"><%= icon %></div>
    <span class="status-chip <%= badgeClass %>" style="margin-bottom:10px;display:inline-block">
        <%= myRest != null ? (myRest.isApproved() ? "APPROVED" : ValidationUtil.escapeHtml(myRest.getStatus())) : (myPartner != null ? ValidationUtil.escapeHtml(myPartner.getApprovalStatus()) : "PENDING") %>
    </span>
    <h1 style="font-size:1.5rem;margin-bottom:8px"><%= ValidationUtil.escapeHtml(heading) %></h1>
    <p class="muted"><%= ValidationUtil.escapeHtml(summary) %></p>
    <% if (u != null) { %>
        <div class="muted" style="font-size:0.84rem;margin:10px 0 18px">Account: <strong><%= ValidationUtil.escapeHtml(u.getEmail()) %></strong> · Role: <%= ValidationUtil.escapeHtml(u.getRole()) %></div>
    <% } %>
    <div style="display:flex;gap:10px;justify-content:center;flex-wrap:wrap">
        <% if (myRest != null && myRest.isApproved()) { %>
            <a href="<%= ctx %>/restaurant-dashboard?restaurantId=<%= myRest.getRestaurantId() %>" class="btn btn-primary">Open Kitchen Dashboard &amp; Add Menu →</a>
            <a href="<%= ctx %>/restaurant?id=<%= myRest.getRestaurantId() %>" class="btn btn-outline">View in All Restaurants</a>
        <% } else if (myPartner != null && "APPROVED".equalsIgnoreCase(myPartner.getApprovalStatus())) { %>
            <a href="<%= ctx %>/delivery" class="btn btn-primary">Open Delivery Hub →</a>
        <% } else { %>
            <a href="<%= ctx %>/approval-status" class="btn btn-primary">🔄 Check Status Again</a>
            <% if (myRest != null) { %>
                <a href="<%= ctx %>/restaurant-dashboard?restaurantId=<%= myRest.getRestaurantId() %>" class="btn btn-outline">Preview Kitchen Dashboard</a>
            <% } %>
        <% } %>
        <a href="<%= ctx %>/restaurants" class="btn btn-outline">Browse CraveKart</a>
    </div>
</div>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
