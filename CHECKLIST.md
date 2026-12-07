# CraveKart Verification Checklist (`CHECKLIST.md`)

> Verified on Apache Tomcat 10.1 (`:8090`) + MySQL 8 (`food_delivery_db`) + Headless Microsoft Edge CDP (`1280px`, `768px`, `360px` Light & Espresso Dark) + JUnit 5 CLI Runner.

| Route / Module | Status | Verified Viewports, Modes & Notes |
|---|---|---|
| `/styleguide` (Design System & Motion Studio) | ✅ | Light & Dark (`360 / 768 / 1280`) · 0 console errors · 0 horizontal overflow |
| Global Shell (`header.jsp`, `footer.jsp`, Notifications, Help Chat, Bottom Nav) | ✅ | Skip-link, glass navbar, scroll meter, notification drawer, 5-tab mobile bar, FAQ bot, offline banner |
| `/restaurants` (Hero, Mood Engine, Taste Profile, Bento, Collections, Map Near Me) | ✅ | Light & Dark (`360 / 768 / 1280`) · Video hero, parallax layer, typewriter search, 7-mood FLIP reorder, OSRM/Nominatim map |
| `/restaurant?id=1` (Menu, Scroll-Spy, Customization Bottom Sheet, Reviews) | ✅ | `360` Dark & `1280` Light · Drag-to-dismiss customization sheet, live price estimate, kcal/Chef badges, helpful review votes |
| `/cart` & `/checkout` & `/payment` (Steps, Undo Snackbar, Ticket Tear, HMAC) | ✅ | E2E verified creating Order #14 -> Paid via HMAC signature (`pay_ck_14_*`) with 3-step bar & loading/success morph |
| `/track` (Full-Screen Map, Circular ETA Ring, Bearing Glider, Simulate Delivery) | ✅ | Verified on Order #14 · Live WebSocket Connected, OSRM route line, ETA ring, confetti burst, Delivery OTP pill |
| `/login` & `/register` (OTP Matrix, Google PKCE, Forgot/Reset, Onboarding) | ✅ | Tested `/auth/otp` POST (200 send / wrong-OTP reject / 429 cooldown), `/partner-with-us`, `/ride-with-us`, `/forgot-password`, & Dark/Light CDP (`360/768/1280`) |
| `/profile` & `/orders` & `/invoice` (CraveClub XP, Scratch Card, 1-Tap Reorder) | ✅ | Verified Light & Dark · Tier/streak bar, interactive scratch coupon card, pinned address book map, order history, printable/emailed invoice |
| `/restaurant-dashboard`, `/delivery`, `/admin` (SaaS Sidebar, Charts, Sparklines) | ✅ | Verified across Kitchen Kanban, Rider PWA GPS view (`/ws/partner`), and Admin Dark Ops HQ (heat map, KPI sparklines, partner approvals, CSV) |
| `/404`, `/500`, `/offline`, `sw.js`, `manifest.json`, i18n (`en`/`hi`/`kn`) | ✅ | `/offline` & `/styleguide` returned HTTP `200`, `sw.js` offline response guard verified |
| Security, HikariCP, PreparedStatements & JUnit 5 Suite | ✅ | `CraveKartDomainTest`: `9 / 9` JUnit 5 tests passed (0 skipped, 0 failed); IDOR checks on `/track` & `/api/track-stream` verified |
