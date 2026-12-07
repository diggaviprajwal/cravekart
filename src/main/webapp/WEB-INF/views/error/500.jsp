<%@ page contentType="text/html;charset=UTF-8" language="java" isErrorPage="true" %>
<% String ctx = request.getContextPath(); %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Something Went Wrong — CraveKart</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body style="display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px">
<div class="card card-pad" style="max-width:500px;text-align:center">
    <div style="font-size:3.2rem;margin-bottom:8px">🛵</div>
    <h1 style="font-size:1.85rem;color:var(--red);margin-bottom:8px">500 · Brief Kitchen Hiccup</h1>
    <p class="muted" style="margin:0 0 22px">We hit an unexpected server snag. No worries — your cart and saved orders are safe.</p>
    <div style="display:flex;gap:10px;justify-content:center;flex-wrap:wrap">
        <a href="<%= ctx %>/restaurants" class="btn btn-primary">Back to Home</a>
        <a href="<%= ctx %>/orders" class="btn btn-outline">My Orders</a>
    </div>
</div>
</body>
</html>
