# CraveKart Production & Real-Phone Deployment Guide (`DEPLOYMENT.md`)

Browsers enforce strict security boundaries: **`navigator.geolocation.watchPosition()`**, **Screen Wake Lock**, **Service Workers**, **PWA installation**, and **Web Push** only run on `https://` origins (or `http://localhost` on the developer laptop itself).

---

## Option 1 — Quick Two-Phone Test Over Mobile Data (Cloudflare Tunnel / ngrok)

1. Run CraveKart locally on `:8080` or `:8090`.
2. Expose HTTPS + WebSockets cleanly in 1 command:
   ```bash
   # Cloudflare Quick Tunnel (zero signup required)
   cloudflared tunnel --url http://localhost:8080

   # OR ngrok
   ngrok http 8080
   ```
3. Copy the HTTPS URL (`https://random-word.trycloudflare.com/FoodDeliveryApp`) and set:
   ```properties
   app.baseUrl=https://random-word.trycloudflare.com/FoodDeliveryApp
   oauth.google.redirectUri=https://random-word.trycloudflare.com/FoodDeliveryApp/oauth/google/callback
   ```
4. Open the tunnel URL on **Phone 1 (Customer)** and **Phone 2 (Delivery Partner)** over **4G/5G mobile data** (separate networks!).

---

## Option 2 — Production VPS / Cloud Deployment (Nginx + Let's Encrypt + Tomcat 10.1 + MySQL 8)

### 1. Environment Variables (`/etc/systemd/system/tomcat.service.d/cravekart.conf`)
Never store production secrets inside git or `WEB-INF/classes/cravekart.properties`. Inject via `Environment=`:
```ini
[Service]
Environment="CRAVEKART_APP_MODE=prod"
Environment="CRAVEKART_APP_BASEURL=https://cravekart.example.com/FoodDeliveryApp"
Environment="CRAVEKART_DB_URL=jdbc:mysql://db-host:3306/food_delivery_db?useSSL=true&requireSSL=true&serverTimezone=UTC"
Environment="CRAVEKART_DB_USERNAME=cravekart_prod"
Environment="CRAVEKART_DB_PASSWORD=<STRONG_PASSWORD>"
Environment="CRAVEKART_SECURITY_COOKIESECURE=true"
Environment="CRAVEKART_SECURITY_TRACKINGTOKENSECRET=<64_CHAR_RANDOM_HEX>"
Environment="CRAVEKART_SMS_PROVIDER=MSG91"
Environment="CRAVEKART_SMS_MSG91_AUTHKEY=<KEY>"
Environment="CRAVEKART_SMS_MSG91_TEMPLATEID=<TEMPLATE_ID>"
Environment="CRAVEKART_EMAIL_SMTP_USERNAME=you@gmail.com"
Environment="CRAVEKART_EMAIL_SMTP_PASSWORD=<16_CHAR_APP_PASSWORD>"
Environment="CRAVEKART_OAUTH_GOOGLE_CLIENTID=<CLIENT_ID>"
Environment="CRAVEKART_OAUTH_GOOGLE_CLIENTSECRET=<CLIENT_SECRET>"
Environment="CRAVEKART_PAYMENT_RAZORPAY_KEYID=<RZP_KEY>"
Environment="CRAVEKART_PAYMENT_RAZORPAY_KEYSECRET=<RZP_SECRET>"
```

### 2. Nginx Reverse Proxy + WebSocket Upgrade Headers
```nginx
server {
    listen 443 ssl http2;
    server_name cravekart.example.com;

    ssl_certificate /etc/letsencrypt/live/cravekart.example.com/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/cravekart.example.com/privkey.pem;

    location /FoodDeliveryApp/ws/ {
        proxy_pass http://127.0.0.1:8080/FoodDeliveryApp/ws/;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "Upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 3600s;
    }

    location /FoodDeliveryApp/ {
        proxy_pass http://127.0.0.1:8080/FoodDeliveryApp/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```
> Important: Check `server.xml` `<Connector port="8080" ...>` in Tomcat and add `<Valve className="org.apache.catalina.valves.RemoteIpValve" protocolHeader="X-Forwarded-Proto" />` so `request.isSecure()` reflects Nginx HTTPS accurately!

### 3. Operational Checklist
- **Database Pool**: HikariCP (`max=20`, `minIdle=5`, `connectionTimeout=30s`) runs inside `DBConnection.java`.
- **Backups**: Nightly `mysqldump --single-transaction food_delivery_db | gzip > /backups/ck-$(date +%F).sql.gz`.
- **Health Check**: Poll `GET /FoodDeliveryApp/api/search?q=biryani` every 30s expecting HTTP 200 JSON.
- **Log Rotation**: Configure `logrotate` on `$CATALINA_BASE/logs/catalina.out` (daily, 14-day retention).
- **Hardening**: Remove Tomcat default `manager`, `host-manager`, `examples`, `docs` apps in prod; keep `app.mode=prod`.

---

## Option 3 — 100% Free Cloud Hosting on Render + Free MySQL (Multi-Device Live Test)

> **Why host on Render (and NOT split `.jsp` pages onto Vercel):** CraveKart renders server-side Jakarta **JSP views** (`WEB-INF/views/*.jsp`), uses stateful `JSESSIONID` + CSRF cookies, and streams real-time GPS over **Jakarta WebSockets** (`/ws/partner`, `/ws/track/{orderId}`). Vercel only serves static files / serverless Node functions and does **not** run Apache Tomcat or proxy long-lived WebSockets. Hosting the provided [`Dockerfile`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/Dockerfile) on **Render** serves both frontend + backend + `https://` + `wss://` WebSockets on a **single free URL** that works cleanly on customer, rider, kitchen, and admin phones simultaneously!

1. **Create Free Cloud MySQL 8 Database** ([aiven.io](https://aiven.io) Free MySQL plan or Railway/TiDB):
   - Import [`database/schema.sql`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/database/schema.sql) (and optionally [`database/seed.sql`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/database/seed.sql); `DatabaseSyncListener` also syncs the 43 restaurants & 430+ dishes automatically on first boot).
   - Copy JDBC URL: `jdbc:mysql://<HOST>:<PORT>/<DB_NAME>?useSSL=true&requireSSL=true&serverTimezone=UTC`
2. **Deploy to Render ([render.com](https://render.com)) Free Tier**:
   - Push this repo to GitHub (the repo already includes [`Dockerfile`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/Dockerfile) and [`render.yaml`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/render.yaml)).
   - On Render: **New + → Blueprint** (or **Web Service → Docker**), connect your repo, select **Free** plan, and set `CRAVEKART_DB_URL`, `CRAVEKART_DB_USERNAME`, `CRAVEKART_DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `CRAVEKART_MAIL_SMTP_USER`, `CRAVEKART_MAIL_SMTP_PASSWORD`, and optional Twilio/Google keys.
3. **Google OAuth Redirect URI on Render**:
   - Add `https://<your-app>.onrender.com` (JS Origin) and `https://<your-app>.onrender.com/FoodDeliveryApp/auth/google/callback` (Redirect URI) in Google Cloud Console.
   - *(Note: Render's free tier spins down after 15 min of inactivity, taking ~30–50s to wake on the first request.)*

