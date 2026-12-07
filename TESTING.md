# CraveKart Verification & Real Two-Phone Testing Script (`TESTING.md`)

---

## Part 1 — Automated Verification Commands

### 1. Full Compile + WAR Package
```powershell
powershell -ExecutionPolicy Bypass -File .\build-war.ps1
```

### 2. JUnit 5 Domain + SQL Acceptance + Security Test Suite
Covers:
- All **7 filter SQL acceptance tests** (`diet=veg`, `diet=nonveg`, `cuisine=Biryani`, `cuisine=Biryani&diet=veg`, dish search & empty state, sort ordering, pure-veg honesty guarantee)
- OTP hashing, constant-time compare, 3-step failure/rate-limit, `+91` phone normalization
- Pricing, GST tax, distance fee, CraveOne discounts, Razorpay HMAC signatures
- Order state machine transitions & cancellation rules
- WebSocket IDOR authorization (`TrackingAuthService.canAccessOrder`), GPS accuracy/teleport jump checks (`isValidGpsPing`)

```powershell
java -cp "build\classes;build\test-classes;..." com.fooddelivery.JUnitTestRunner
```

---

## Part 2 — End-to-End Two-Phone Real-Device Test Script

**Preconditions:**
- Deployed over HTTPS (Cloudflare Tunnel / Nginx TLS).
- `app.mode=prod` (or `dev` with real Gmail SMTP + SMS provider configured in `cravekart.properties`).
- **Phone A (Customer)** on cellular data (4G/5G), GPS ON.
- **Phone B (Delivery Partner)** on separate cellular data, GPS ON.
- **Laptop (Admin & Kitchen)** logged into `/admin` & `/restaurant-dashboard`.

### Step-by-Step Script
1. **Real Auth Signup (Phone A)**: Open `/login` -> enter Phone A's real mobile `+91...` OR real Gmail -> tap **Send 6-Digit Verification OTP** -> verify real SMS / Gmail arrives within 10s -> enter 6 digits -> signed in with clean session rotation. *(Also test **Sign in with Google** button cleanly).*
2. **Real Rider Onboarding & Admin Approval (Phone B)**: Open `/ride-with-us` -> submit name, real mobile/Gmail, scooter plate, licence, UPI ID -> lands on `/approval-status` (`PENDING`). On Laptop `/admin`, click **Approve** -> Phone B receives approval & sees online toggle unlocked.
3. **Truthful Filtering & Checkout (Phone A)**:
   - Open `/restaurants` -> tap **Veg** segmented filter -> verify every listed restaurant badge shows `🟢 Pure Veg` and zero non-veg kitchens appear.
   - Combine `Biryani` + `Pure Veg` -> verify only pure-veg Biryani kitchens appear.
   - Tap 📍 in navbar -> **Detect My Location (GPS)** -> drag pin accurately to Phone A's real doorstep -> **Confirm Pinned Location & Deliver Here**.
   - Select dish -> Add to cart -> apply promo (`CRAVE100`) -> Checkout -> Pay (Razorpay Test / COD). Confirm `orders.delivery_lat/lng` matches Phone A's real coordinates.
4. **Live Dispatch & Rider Phone GPS -> Customer Phone (Phone B -> Phone A)**:
   - On Phone B `/delivery`: toggle **AVAILABLE** -> accept 30s dispatch offer -> tap **📡 Stream Phone GPS** -> grant Precise Location -> verify `🔋 Screen Awake Lock Active` badge & telemetry banner `"📡 Live GPS streaming (±Xm)"`.
   - Walk/ride Phone B along street -> observe Phone A `/track` map gliding smoothly in real time over OSRM route, ETA ring depleting, remaining km & speed updating!
   - When Phone B moves within `300m` of Phone A -> verify automatic geofence transition to **NEARBY** ("Keep your OTP handy").
5. **OTP Handover, Invoice & Security Check**:
   - Phone A reads 4-digit Delivery OTP from `/track`.
   - Phone B enters OTP -> **DELIVERED**. Verify Phone A updates live without page refresh + `/invoice?orderId=X` shows accurate GST invoice + Email Invoice succeeds.
   - **IDOR Security Check**: On another browser incognito session, attempt `GET /track?orderId=X`, `GET /api/track-stream?orderId=X`, and WebSocket connect to `/ws/track/X` without share token -> confirm redirect / `403` / WebSocket `1008` policy closure!
