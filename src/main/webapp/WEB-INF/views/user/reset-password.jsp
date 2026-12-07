<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Set New Password — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    String ctx = request.getContextPath();
    String validToken = (String) request.getAttribute("validToken");
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div class="card card-pad" style="max-width:460px;margin:28px auto">
    <h1 style="font-size:1.55rem;margin-bottom:6px">Choose a new password</h1>
    <% if (validToken != null) { %>
    <p class="muted" style="font-size:0.88rem;margin-bottom:16px">Minimum 6 characters. Updating will sign out all other active sessions.</p>
    <form action="<%= ctx %>/reset-password" method="post">
        <input type="hidden" name="token" value="<%= ValidationUtil.escapeHtml(validToken) %>">
        <div class="fl-field">
            <input type="password" name="password" id="rpPw" class="fl-input" placeholder=" " minlength="6" required>
            <label class="fl-label" for="rpPw">New Password</label>
        </div>
        <div class="fl-field">
            <input type="password" name="confirmPassword" id="rpPw2" class="fl-input" placeholder=" " minlength="6" required>
            <label class="fl-label" for="rpPw2">Confirm New Password</label>
        </div>
        <button type="submit" class="btn btn-primary" style="width:100%">Update Password ✓</button>
    </form>
    <% } else { %>
        <p class="muted">Request a fresh password reset link below.</p>
        <a href="<%= ctx %>/forgot-password" class="btn btn-primary" style="width:100%">Request New Link →</a>
    <% } %>
</div>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
