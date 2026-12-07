# CraveKart — Setup Guide for Real External Services

When `app.mode=dev`, CraveKart runs locally with dev console logs for OTP SMS/Email (`ConsoleSmsProvider` / `ConsoleEmailProvider` when SMTP credentials are absent), a collapsible **Demo accounts** section on `/login`, and the **Simulate Delivery** helper on `/track`.

When `app.mode=prod`, **all mocks and dev helpers are disabled automatically**. Every external integration below requires real account credentials configured via environment variables (`CRAVEKART_<UPPER_SNAKE_KEY>`), JVM properties (`-Dcravekart.<key>=...`), or a private `src/main/resources/cravekart.properties` (never committed).

---

## 1. Switch to Production Mode
Set in environment variables or `cravekart.properties`:
```properties
app.mode=prod
app.baseUrl=https://your-domain.com/FoodDeliveryApp
security.cookieSecure=true
security.trackingTokenSecret=<64-char random secret>
```

---

## 2. Real Mobile SMS OTP (`SmsProvider`)

Pick **one** supported provider (`sms.provider=MSG91`, `TWILIO`, or `FAST2SMS`).

### Option A — MSG91 (Recommended for India / DLT)
1. Create an account at [msg91.com](https://msg91.com) and complete **DLT Entity & Template Registration** (required by TRAI in India; allow 24–72h for template approval).
2. Create an approved SMS template with variable `##OTP##`: e.g. `Your CraveKart OTP is ##OTP##. Valid for 5 minutes.`
3. Set:
   ```properties
   sms.provider=MSG91
   sms.msg91.authKey=YOUR_MSG91_AUTHKEY
   sms.msg91.templateId=YOUR_DLT_TEMPLATE_ID
   sms.msg91.senderId=CRAVEK
   ```

### Option B — Twilio Verify
1. Create a Twilio account + Verify Service at [console.twilio.com](https://console.twilio.com).
2. Set:
   ```properties
   sms.provider=TWILIO
   sms.twilio.accountSid=ACxxxxxxxxxxxxxxxx
   sms.twilio.authToken=YOUR_TWILIO_AUTH_TOKEN
   sms.twilio.verifyServiceSid=VAxxxxxxxxxxxxxxxx
   ```

### Option C — Fast2SMS (Quick India testing / DLT)
1. Generate an API key at [fast2sms.com](https://www.fast2sms.com).
2. Set:
   ```properties
   sms.provider=FAST2SMS
   sms.fast2sms.apiKey=YOUR_FAST2SMS_KEY
   ```

### Option D — Firebase Phone Auth (Free tier & easiest in India without DLT)
1. Create a Firebase project at [console.firebase.google.com](https://console.firebase.google.com), enable **Authentication → Sign-in method → Phone**, and add both `localhost` and your HTTPS tunnel domain under **Authorized domains**.
2. Set `sms.provider=FIREBASE`, `sms.firebase.apiKey=...`, and `sms.firebase.projectId=...` so the server verifies Firebase ID tokens via Google Identity Toolkit (`FirebasePhoneVerifier`).

---

## 3. Real Gmail / SMTP Email (`EmailProvider`)

Used for Email OTP sign-in, email verification links, password reset links, admin 2FA codes, admin approval notices, and order delivery invoices.

### Gmail (587 STARTTLS via App Password — Free & Fastest Real OTP)
1. Open [myaccount.google.com/security](https://myaccount.google.com/security) and turn on **2-Step Verification**.
2. Go to **App passwords**, create one for `CraveKart`, and copy the 16-character code.
3. Set in `cravekart.properties` / `config.properties` (either `mail.smtp.*` or `email.smtp.*` keys work):
   ```properties
   email.provider=SMTP
   email.smtp.host=smtp.gmail.com
   email.smtp.port=587
   email.smtp.starttls=true
   mail.smtp.user=youraddress@gmail.com
   mail.smtp.password=xxxx xxxx xxxx xxxx
   email.from=CraveKart <youraddress@gmail.com>
   ```
   *(SendGrid, Amazon SES, and Resend SMTP credentials also drop directly into `email.smtp.*`. Restart Tomcat and inspect `GET /api/health/otp` as Admin to check status.)*

---

## 4. Sign in with Google (OAuth 2.0 + PKCE)

1. Go to [console.cloud.google.com](https://console.cloud.google.com) → Create a project.
2. Open **APIs & Services → OAuth consent screen → External** → fill app name & email → add your Gmail addresses under **Test users** (add scopes `openid`, `email`, `profile`).
3. Open **Credentials → Create credentials → OAuth client ID → Web application**.
4. **Authorized JavaScript origins**: add `http://localhost:8080` and your HTTPS tunnel/domain (e.g. `https://your-tunnel.trycloudflare.com`).
5. **Authorized redirect URIs** *(must match your context path `/FoodDeliveryApp` exactly)*:
   - Localhost: `http://localhost:8080/FoodDeliveryApp/auth/google/callback` *(legacy alias `/oauth/google/callback` is also mapped)*
   - HTTPS tunnel / Production: `https://your-domain.com/FoodDeliveryApp/auth/google/callback`
6. Copy Client ID and Client Secret into `cravekart.properties`:
   ```properties
   oauth.google.clientId=123456-xxxx.apps.googleusercontent.com
   oauth.google.clientSecret=GOCSPX-xxxxxxxx
   oauth.google.redirectUri=http://localhost:8080/FoodDeliveryApp/auth/google/callback
   ```
   Restart Tomcat. While credentials are blank, `/login` cleanly renders the Google button **disabled** with an admin tooltip instead of erroring.

---

## 5. Admin Env Seed & Mandatory 2FA
Set OS/Tomcat environment variables before starting in prod:
- `ADMIN_EMAIL=ops@yourdomain.com`
- `ADMIN_PASSWORD=<strong-password>`
*(Or override via `CRAVEKART_ADMIN_...` keys.)* Admin password sign-in challenges with a mandatory 6-digit 2FA verification code via Email.

---

## 6. Real HTTPS for Two-Phone Live GPS Tracking
Mobile browsers disable `navigator.geolocation.watchPosition`, Screen Wake Lock, Web OTP API, and WebSockets on plain HTTP (except localhost). For real two-phone testing right now, expose `:8080` over HTTPS:
```bash
cloudflared tunnel --url http://localhost:8080
```
Open the generated `https://*.trycloudflare.com/FoodDeliveryApp/partner/app` on the Rider's phone and `https://*.trycloudflare.com/FoodDeliveryApp/track?orderId=...` on the Customer's phone. Full Nginx + Let's Encrypt production config is in [`DEPLOYMENT.md`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/DEPLOYMENT.md).

---

## 7. Razorpay Payments (Test or Live Mode)
1. Create keys at [dashboard.razorpay.com/app/keys](https://dashboard.razorpay.com/app/keys).
2. Configure webhook URL: `https://your-domain.com/FoodDeliveryApp/api/razorpay/webhook`
3. Set `payment.razorpay.keyId`, `payment.razorpay.keySecret`, and `payment.razorpay.webhookSecret`. *In `app.mode=dev` without keys, CraveKart runs local test gateway HMAC-SHA256 verification clearly labeled **Test/Demo Mode**.*
