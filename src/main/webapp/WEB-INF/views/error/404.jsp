<%@ page contentType="text/html;charset=UTF-8" language="java" isErrorPage="true" %>
<% String ctx = request.getContextPath(); %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>404 Page Not Found — CraveKart</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body style="display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px">
<div class="card card-pad" style="max-width:480px;text-align:center">
    <div style="font-size:3.2rem;margin-bottom:8px">🍽️</div>
    <h1 style="font-size:2rem;color:var(--brand);margin-bottom:8px">404 · Kitchen Not Found</h1>
    <p class="muted" style="margin:0 0 22px">Looks like this plate took a wrong turn! Let's take you back to fresh kitchens near you.</p>
    <a href="<%= ctx %>/restaurants" class="btn btn-primary">Explore Restaurants →</a>
</div>
</body>
</html>
