<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<% String ctx = request.getContextPath(); %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Connection Paused — CraveKart</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body style="display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px">
<div class="card card-pad" style="max-width:480px;text-align:center">
    <svg width="88" height="88" viewBox="0 0 88 88" fill="none" style="margin:0 auto 12px" aria-hidden="true">
        <circle cx="44" cy="44" r="40" fill="var(--brand-soft)" stroke="var(--brand)" stroke-width="2"/>
        <path d="M26 50c0-8 7-14 15-14 6 0 11 3 13 8 5 0 9 4 9 9 0 5-4 9-9 9H30c-4 0-7-3-7-7 0-3 1-5 3-5z" stroke="var(--brand)" stroke-width="2.8" stroke-linejoin="round"/>
    </svg>
    <h1 style="font-size:1.7rem;margin-bottom:8px">Kitchen connection paused 😴</h1>
    <p class="muted" style="margin:0 0 20px">Either your internet dropped or the local Tomcat server restarted. Retry below, or check Eclipse Tomcat if running on port 8080.</p>
    <div style="display:flex;gap:10px;justify-content:center;flex-wrap:wrap">
        <button type="button" class="btn btn-primary" onclick="clearSwAndRetry('<%= ctx %>/restaurants')">↻ Retry Now</button>
        <a href="http://localhost:8080<%= ctx %>/restaurants" class="btn btn-outline">Try Port 8080</a>
    </div>
</div>
<script>
function clearSwAndRetry(url) {
    if ('serviceWorker' in navigator) {
        navigator.serviceWorker.getRegistrations().then(function (regs) {
            return Promise.all(regs.map(function (r) { return r.unregister(); }));
        }).finally(function () { window.location.href = url; });
    } else {
        window.location.href = url;
    }
}
</script>
</body>
</html>
