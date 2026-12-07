<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.fooddelivery.util.ValidationUtil" %>
<%
    request.setAttribute("pageTitle", "Forgot Password — CraveKart");
    request.setAttribute("minimalFooter", Boolean.TRUE);
    String ctx = request.getContextPath();
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div class="card card-pad" style="max-width:460px;margin:28px auto">
    <h1 style="font-size:1.55rem;margin-bottom:6px">Reset your password</h1>
    <p class="muted" style="font-size:0.88rem;margin-bottom:18px">Enter your registered Gmail / email address to receive a single-use password reset link valid for 30 minutes.</p>

    <% if (request.getAttribute("success") != null) { %>
        <div class="alert alert-success"><%= ValidationUtil.escapeHtml(String.valueOf(request.getAttribute("success"))) %></div>
    <% } %>

    <form action="<%= ctx %>/forgot-password" method="post">
        <div class="fl-field">
            <input type="email" name="email" id="fpEmail" class="fl-input" placeholder=" " required>
            <label class="fl-label" for="fpEmail">Registered Email Address</label>
        </div>
        <button type="submit" class="btn btn-primary" style="width:100%">Send Reset Link →</button>
    </form>

    <div style="margin-top:16px;text-align:center;font-size:0.86rem">
        <a href="<%= ctx %>/login" style="color:var(--brand);font-weight:700">← Back to Sign In (or use OTP login)</a>
    </div>
</div>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
