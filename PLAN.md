# CraveKart Final Master Upgrade — Execution Plan

> Executed slice by slice inside `c:\Users\shiva\Downloads\i\FoodDeliveryApp`, compiling cleanly with Tomcat 10.1 + JUnit 5 + headless Edge verification (`360px / 768px / 1280px` Light & Dark).

## Phase 0 — Audit & Grounding
- [x] Scan codebase (`controllers`, `dao`, `service`, `util`, `websocket`, `jsp`, `css/js`)
- [x] Create/update `AUDIT.md`, `FEATURE_MATRIX.md`, `SETUP_REAL_SERVICES.md`, `config.example.properties`, `PLAN.md`

## Phase 1 — Honest Data Model & 40+ / 400+ Multi-City Seed
- [ ] Copy `jakarta.mail-2.0.3.jar`, `jakarta.activation-api-2.1.3.jar`, `angus-activation-2.0.2.jar` into `WEB-INF/lib`, `pom.xml`, `.classpath`, `build-war.ps1`
- [ ] Upgrade `AppConfig.java` + `cravekart.properties` (`app.mode=dev`, SMS/SMTP/Google OAuth/VAPID keys)
- [ ] Extend `SchemaMigrationListener`: `restaurants` (`is_pure_veg`, `rating_count`, `cost_for_two`, `area`, `offer_text`, `is_promoted`, `fssai_no`, `status`), `restaurant_cuisines`, `menu_items` (`is_egg`, `is_vegan`, `is_jain`, `cuisine_tag`, `is_bestseller`, `spice_level`, `calories`), `orders` (`delivery_lat`, `delivery_lng`, `order_mode`), `otp_challenges`, `password_reset_tokens`, `user_login_history`, `delivery_locations`, `notifications`, `support_tickets` + indexes
- [ ] Expand `DatabaseSyncListener` seed to **42 restaurants & 400+ dishes** (>=6 Pure Veg, >=6 Biryani, >=6 Pizza, >=6 Burgers, etc.) with real images & verified `is_pure_veg` flags

## Phase 2 — Real Server-Side Filtering, Search & Sort
- [ ] Create `RestaurantQuery` + parameterized SQL builder in `RestaurantDAOImpl` returning `{restaurants, totalCount, vegCount, nonVegCount}`
- [ ] Upgrade `RestaurantServlet` + `SearchServlet` + `home.jsp`: All/Veg/Non-Veg segmented control with truthful counts, combinable cuisine + filter drawers, dish-aware search, removable active filter chips, pagination, FLIP + URL persistence
- [ ] Upgrade `RestaurantDetailsServlet` + `details.jsp`: URL-backed menu filtering (`?diet=veg&q=...&bestseller=true&spice=...&sort=...`) + category counts

## Phase 3 — Cart, Coupons, Payments, Orders & Zero Dead Links
- [ ] Fix `OrderCheckoutService` to store exact `delivery_lat`/`delivery_lng` + pickup/dine-in `order_mode`
- [ ] Add printable/emailable Order Invoice (`/invoice?orderId=...`) + Razorpay webhook/idempotency + real notification insertion on status updates
- [ ] Ensure every hero button, mood pill, ticker pill, footer link, Saved filter (`?saved=true`), notification drawer, and help ticket works end to end

## Phase 4 — Real Auth (Phone OTP, Gmail SMTP, Google OAuth PKCE, Session Security)
- [ ] Build `SmsProvider` (`Msg91`, `Twilio`, `Fast2SMS`, dev `Console`) + `EmailProvider` (`SmtpEmailProvider` via Jakarta Mail + dev `Console`)
- [ ] Build `OtpService` (6-digit `SecureRandom`, salted hash, 5m expiry, attempt/hour limits) + `AuthOtpServlet` + `PasswordResetServlet` + `GoogleOAuthServlet` (PKCE + ID token verify)
- [ ] Upgrade `LoginServlet` (session ID rotation, login history, lockouts, email/phone smart login), `RegisterServlet`, `PartnerOnboardingServlet` (`/partner-with-us`, `/ride-with-us` -> `PENDING` status)
- [ ] Upgrade `login.jsp` & `register.jsp`: real Phone OTP + Email OTP + Google Sign-In + Reset flow; move demo role pills behind `AppConfig.isDevMode()`

## Phase 5 & 6 — Real Customer Location + Real Live GPS Tracking (`Rider Phone -> Customer Phone`)
- [ ] Harden `/ws/track/{orderId}` with `ServerEndpointConfig.Configurator` session/role/share-token authorization (zero IDOR)
- [ ] Build `/ws/partner` WebSocket endpoint for authenticated riders with accuracy/speed smoothing + `delivery_locations` batch logging
- [ ] Upgrade `delivery/dashboard.jsp` Rider PWA (`watchPosition`, Wake Lock API, offline ping queue, accuracy banner) + add `mobile-rider-capacitor/` scaffold
- [ ] Gate `Simulate Delivery` strictly behind `AppConfig.isDevMode()`

## Phase 7–11 — Dashboards, Verification & Production Docs
- [ ] Wire Admin approvals (`PENDING` -> `APPROVED`/`REJECTED` + email/SMS notice), DB Notification Drawer API (`/api/notifications`), Menu availability toggle, Help tickets
- [ ] Write `DEPLOYMENT.md`, `TESTING.md`, update `README.md`
- [ ] Expand `CraveKartDomainTest.java` (all 7 Filter SQL acceptance tests + OTP + geofence + dispatch + coupons + state machine + WS auth) and run full JUnit + Edge (`360/768/1280` Light & Dark) verification
