# CraveKart Full Codebase & Interactive Control Audit (`Phase 0 Baseline`)

> Audited at `c:\Users\shiva\Downloads\i\FoodDeliveryApp` against **CraveKart Final Merged Master Prompt** (Two Laws: every control works end-to-end; nothing fake in prod).

---

## 1. Existing Architecture Inventory
- **Controllers**: `RestaurantServlet` (`/restaurants`, `/home`), `RestaurantDetailsServlet` (`/restaurant`), `SearchServlet` (`/api/search`), `LocationServlet` (`/location`), `MapApiServlet` (`/api/map`), `CartServlet` (`/cart`), `GroupCartServlet` (`/group-cart`), `CheckoutServlet` (`/checkout`), `OrderServlet` (`/orders`), `PaymentServlet` (`/payment`), `OrderTrackingServlet` (`/track`), `OrderTrackSseServlet` (`/api/track-stream`), `FavoritesServlet` (`/api/favorites`), `ReviewServlet` (`/reviews`), `CraveOneServlet` (`/membership`), `LoginServlet` (`/login`), `RegisterServlet` (`/register`), `LogoutServlet` (`/logout`), `UserProfileServlet` (`/profile`), `RestaurantDashboardServlet` (`/restaurant-dashboard`), `DeliveryServlet` (`/delivery`), `AdminServlet` (`/admin`), `StyleguideServlet` (`/styleguide`), `OfflineServlet` (`/offline`).
- **WebSockets**: `OrderTrackingSocket` (`/ws/track/{orderId}`), `OrderDispatchSocket` (`/ws/dispatch`). *(Missing `/ws/partner` + session auth configurators).*
- **Filters**: `AuthFilter`, `CsrfFilter`, `RateLimitFilter`.
- **Services & Utils**: `AppConfig`, `DBConnection` (HikariCP), `DatabaseSyncListener`, `SchemaMigrationListener`, `MapService`, `OrderCheckoutService`, `OrderStateMachine`, `PartnerDispatchService`, `PaymentVerificationService`, `RazorpayService`, `CouponUtil`, `LocationUtil`, `PasswordUtil`, `ValidationUtil`, `JsonUtil`.

---

## 2. Truthfulness & Control Audit (`✅ Works` | `⚠️ Partial / Flawed` | `❌ Fake / Stub / Missing`)

| Surface | Control / Feature | Audit Finding & Status |
|---|---|---|
| **DB Schema & Seed** | `restaurants` & `menu_items` | ⚠️ Partial — Only 36 restaurants / 108 items; lacks `is_pure_veg`, `cost_for_two`, `area`, `offer_text`, `fssai_no`, `status`, `restaurant_cuisines` join table, `is_egg`/`is_vegan`/`is_jain`/`is_bestseller`/`spice_level`/`calories`. |
| **Filters (`/restaurants`)** | `Pure Veg` (`veg=true` / `diet=veg`) | ❌ Fake — `loadPureVegRestaurantIds()` matches ANY restaurant having >=1 veg item, returning KFC/McDonald's/pizza joints as "Pure Veg". Must match `is_pure_veg = TRUE` / zero non-veg items! |
| **Filters (`/restaurants`)** | `Non-Veg` (`diet=nonveg`), `Egg`, `Vegan`, `Jain` | ❌ Missing — No All / Veg / Non-Veg segmented control with truthful counts or non-veg enforcement. |
| **Filters (`/restaurants`)** | `Offers` (`offers=true`) | ❌ Fake — `if (offersOnly && (rid % 2 != 0))` checks even restaurant ID! Must check real `offer_text` / active DB coupons. |
| **Filters (`/restaurants`)** | `Search q`, multi-cuisine, `cost`, `distance`, `openOnly`, `rating`, `Saved` | ⚠️ Partial — Search ignores dish names (`menu_items.name`) & `area`; Saved (`toggleFavFilter`) filters DOM `localStorage` only instead of URL/DB `?saved=true`; no pagination or removable active-filter chips. |
| **Menu (`/restaurant`)** | Veg switch, dish search, category tabs, sort, spice/bestseller filter | ⚠️ Partial — Client-side DOM hide only; not mirrored in URL (`?veg=1&q=...`); lacks spice/bestseller/sort server params & dish count badges. |
| **Auth (`/login`)** | Google Sign-In button | ❌ Fake — Calls `showToast('Google OAuth placeholder...')`. Must run real OAuth 2.0 + PKCE when configured, or honest message/admin check. |
| **Auth (`/login`)** | Phone OTP & Forgot Password sheet | ❌ Fake — Prompt says `"Enter any 4-digit test OTP to simulate code verification"` without verifying server-side OTP! Must use real `OtpService` (6-digit salted hash, expiry, lockouts, rate limit, `SmsProvider` / `EmailProvider`). |
| **Auth & Security** | Email verification, Reset password link, Session fixation, Login History, Partner/Rider onboarding | ❌ Missing — No `req.changeSessionId()`, no tokenized password reset, no self-serve "Partner with us" / "Ride with us" `PENDING` approval flows, Demo pills shown even outside dev mode. |
| **Payments (`/payment`)** | Razorpay + Invoices + Webhook/Idempotency | ⚠️ Partial — Demo HMAC flow works locally without Razorpay API order creation / webhook endpoint or downloadable order receipt/invoice + email. |
| **Customer Location** | Geo detect, draggable pin, saved `user_addresses`, out-of-range block | ✅/⚠️ Works — Good Nominatim/Leaflet foundation; needs explicit `delivery_lat`/`delivery_lng` stored on every `orders` row and GPS accuracy field. |
| **Live Tracking (`/ws/track/{id}`)** | WebSocket security (IDOR check) | ❌ Flawed — `@ServerEndpoint("/ws/track/{orderId}")` allows ANY caller knowing `orderId` to subscribe without checking session/user/role/share-token! |
| **Live Tracking (`/ws/partner`)** | Rider Phone GPS (`watchPosition` + Wake Lock + Capacitor) | ⚠️ Partial — Partner hub lacked dedicated `/ws/partner` authenticated stream, Wake Lock banner, offline queue, accuracy/speed jump smoothing, `delivery_locations` table, and Capacitor scaffold. |
| **Live Tracking (`/track`)** | Simulate Delivery button | ⚠️ Dev guard missing — Shown even if production mode wants mocks disabled (`app.mode=dev` gate needed). |
| **Dashboards & Notifications** | Admin Approvals (`PENDING`/`APPROVED`), Notification Drawer, Help Order Support | ⚠️ Partial — Notification bell marks client demo read instead of DB `notifications` feed; admin needs rider/kitchen document/FSSAI approval queue with real email/SMS alert hooks. |
