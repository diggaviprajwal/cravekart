# CraveKart — Hyperlocal Real-Time Food Delivery Platform

> *"Food you can almost taste."*  
> Built with Jakarta EE 10 (Servlets 6, JSP 3.1, Jakarta WebSocket 2.1, Jakarta Mail 2.0), MySQL 8, HikariCP 5.1, Leaflet + OpenStreetMap + Nominatim + OSRM, and a custom 60fps vanilla Motion & Design System.

---

## Architecture & Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ USER_ADDRESSES : "saves"
    USERS ||--o{ OTP_CHALLENGES : "verifies"
    USERS ||--o{ ORDERS : "places"
    USERS ||--o{ USER_FAVORITES : "favorites"
    USERS ||--o{ NOTIFICATIONS : "receives"
    RESTAURANTS ||--o{ RESTAURANT_CUISINES : "serves_cuisine"
    RESTAURANTS ||--o{ MENU_ITEMS : "serves"
    RESTAURANTS ||--o{ ORDERS : "fulfills"
    ORDERS ||--|{ ORDER_ITEMS : "contains"
    ORDERS ||--|{ ORDER_STATUS_HISTORY : "logs"
    ORDERS ||--o| PAYMENTS : "settled_by"
    ORDERS ||--o| DELIVERY_ASSIGNMENTS : "dispatched_via"
    ORDERS ||--o{ DELIVERY_LOCATIONS : "telemetry_trail"
    DELIVERY_PARTNERS ||--o{ DELIVERY_ASSIGNMENTS : "delivers"
    DELIVERY_PARTNERS ||--o{ PARTNER_DISPATCH_OFFERS : "receives"
    ORDERS ||--o| REVIEWS : "rated_by"
```

---

## Core API & Servlet Routes

| Route | Method | Role | Responsibility |
|---|---|---|---|
| `/restaurants`, `/home` | GET | Public | Truthful SQL discovery (`RestaurantQuery`: All/Veg/Non-Veg counts, combinable cuisine/cost/rating/distance/offers/saved/pagination), Mood Engine, Map Near Me |
| `/restaurant` | GET | Public | Server-filtered menu (`?diet=&q=&spice=&bestseller=&sort=`), OSRM ETA, scroll-spy, swipe customization sheet |
| `/api/search`, `/search` | GET | Public | Typo-tolerant JSON search across restaurants, cuisines, areas & dishes |
| `/auth/otp` | POST | Public | Smart phone (`+91` MSG91/Twilio/Fast2SMS) & Gmail SMTP 6-digit hashed OTP auth |
| `/oauth/google`, `/oauth/google/callback` | GET | Public | Real Google OAuth 2.0 + PKCE login & ID-token verification |
| `/forgot-password`, `/reset-password` | GET/POST | Public | Single-use SHA-256 tokenized password reset email flow |
| `/partner-with-us`, `/ride-with-us`, `/approval-status` | GET/POST | Public | Self-serve Kitchen (FSSAI) & Rider (DL + UPI) `PENDING` onboarding |
| `/api/map` | GET | Public | Nominatim autocomplete/reverse proxy, OSRM routing, nearby bounds lookup |
| `/api/favorites`, `/api/notifications` | GET/POST | Customer | DB-synced wishlist (`user_favorites`) and persistent notification drawer feed |
| `/cart`, `/group-cart` | GET/POST | Customer | Persistent cart CRUD, Undo removal, shared Group-Order rooms |
| `/checkout`, `/orders`, `/invoice` | GET/POST | Customer | Radius guard, atomic DB transaction (saving exact `delivery_lat/lng`), GST Tax Invoice & email receipt |
| `/payment`, `/api/razorpay/webhook` | GET/POST | Customer/Webhook | Razorpay checkout HMAC-SHA256 verification + idempotent webhook capture |
| `/track`, `/api/track-stream` | GET/POST | Auth / Token | Authorized live map GPS tracking (zero IDOR), SSE fallback, OTP display, SOS, dev-gated simulate |
| `/reviews` | POST | Customer | Multi-dimension rating (Restaurant / Food / Rider) + photo review upload |
| `/restaurant-dashboard` | GET/POST | Owner / Admin | Live Kitchen Kanban (`New`/`Preparing`/`Ready`), chime alerts, item stock toggle, Chart.js |
| `/delivery` | GET/POST | Partner / Admin | Rider PWA (`watchPosition`, Wake Lock, offline queue), 30s dispatch accept/decline, OTP handover |
| `/admin` | GET/POST | Admin | Live heat map, approvals (`toggleRestaurant` / `approvePartner` + email), audit logs, coupon CRUD, CSV export |
| `/styleguide`, `/offline` | GET | Public | Interactive Design System & Motion Studio + Offline fallback |

---

## WebSocket Protocol
- **`/ws/partner`** (`PartnerLocationSocket` + `TrackingHandshakeConfigurator`)
  - Authenticated `DELIVERY_PARTNER` / `ADMIN` uplink receiving `{type:"PING", orderId, lat, lng, accuracy, speed, heading, battery}` or `{type:"HEARTBEAT"}`.
  - Validates accuracy (`<= 150m`) & velocity jumps (`<= 150 km/h`), logs `delivery_locations`, runs kitchen (`<=100m`) / customer (`<=300m`) geofences, and broadcasts downstream.
- **`/ws/track/{orderId}`** (`OrderTrackingSocket` + `TrackingHandshakeConfigurator`)
  - Rejects unauthorized callers (`1008 VIOLATED_POLICY` IDOR protection) unless customer owner, restaurant owner, assigned partner, admin, or valid `share_token` holder.
  - Broadcasts `STATUS` and `LOCATION` JSON frames in real time.
- **`/ws/dispatch`** (`OrderDispatchSocket`)
  - Broadcasts `NEW_ORDER`, `ORDER_PAID`, `DISPATCH_OFFER`, `ONBOARD_RESTAURANT`, `ONBOARD_RIDER`, and `SOS_ALERT`.

---

## Documentation Index
- [`SETUP_REAL_SERVICES.md`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/SETUP_REAL_SERVICES.md) — Configure MSG91/Twilio/Fast2SMS, Gmail App Password SMTP, Google OAuth PKCE, Razorpay, and `app.mode=prod`.
- [`DEPLOYMENT.md`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/DEPLOYMENT.md) — HTTPS setup (Cloudflare Tunnel / Nginx + Let's Encrypt + WebSocket proxy headers + Tomcat hardening).
- [`TESTING.md`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/TESTING.md) — Automated JUnit / security suite & step-by-step two-phone live GPS field test script.
- [`AUDIT.md`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/AUDIT.md) & [`FEATURE_MATRIX.md`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/FEATURE_MATRIX.md) — Control-by-control verification matrix.
- [`config.example.properties`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/config.example.properties) & [`mobile-rider-capacitor/`](file:///c:/Users/shiva/Downloads/i/FoodDeliveryApp/mobile-rider-capacitor/README.md).
