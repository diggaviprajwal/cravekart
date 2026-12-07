<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.model.User, com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Application Status — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    User u = (User) session.getAttribute("loggedUser");
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div class="card card-pad" style="max-width:540px;margin:28px auto;text-align:center">
    <div style="font-size:2.4rem;margin-bottom:8px">⏳</div>
    <h1 style="font-size:1.55rem;margin-bottom:8px">Application Status: PENDING</h1>
    <p class="muted">
        <%= session.getAttribute("approvalPendingMsg") != null
                ? ValidationUtil.escapeHtml(String.valueOf(session.getAttribute("approvalPendingMsg")))
                : "Your Kitchen / Rider onboarding documents are under verification by CraveKart Operations." %>
    </p>
    <% if (u != null) { %>
        <div class="muted" style="font-size:0.84rem;margin:10px 0 18px">Account: <strong><%= ValidationUtil.escapeHtml(u.getEmail()) %></strong> · Role: <%= ValidationUtil.escapeHtml(u.getRole()) %></div>
    <% } %>
    <div style="display:flex;gap:10px;justify-content:center;flex-wrap:wrap">
        <a href="<%= ctx %>/restaurants" class="btn btn-outline">Browse CraveKart</a>
        <a href="<%= ctx %>/profile" class="btn btn-primary">My Profile →</a>
    </div>
</div>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
