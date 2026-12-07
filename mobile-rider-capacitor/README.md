# CraveKart Rider Native Wrapper (Capacitor APK)

Mobile web browsers throttle `navigator.geolocation.watchPosition()` when a rider switches apps or locks their screen. While our Rider PWA keeps the screen open via the **Screen Wake Lock API**, true background GPS on delivery bikes requires a native wrapper.

## Build Steps (Android APK)
1. Install Node.js 20+, Android Studio, and Java 17+.
2. Set your live HTTPS URL in `capacitor.config.json` (`https://your-domain.com/FoodDeliveryApp/delivery`).
3. Run:
   ```bash
   cd mobile-rider-capacitor
   npm install
   npx cap add android
   npx cap sync android
   npx cap open android
   ```
4. In `android/app/src/main/AndroidManifest.xml`, confirm `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`, and `FOREGROUND_SERVICE_LOCATION` permissions are enabled.
5. Build **Signed APK / AAB** inside Android Studio (`Build -> Build Bundle(s) / APK(s)`).
