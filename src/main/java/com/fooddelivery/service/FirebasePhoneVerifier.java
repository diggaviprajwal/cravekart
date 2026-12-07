package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifies Firebase Phone Authentication ID tokens server-side against Google Identity Toolkit.
 * Enables India phone OTP testing via Firebase Auth + reCAPTCHA without TRAI DLT registration.
 */
public final class FirebasePhoneVerifier {

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final Pattern PHONE_P = Pattern.compile("\"phoneNumber\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern UID_P = Pattern.compile("\"localId\"\\s*:\\s*\"([^\"]+)\"");

    private FirebasePhoneVerifier() {
    }

    public static class VerifiedPhone {
        private final String phone;
        private final String firebaseUid;

        public VerifiedPhone(String phone, String firebaseUid) {
            this.phone = phone;
            this.firebaseUid = firebaseUid;
        }

        public String getPhone() { return phone; }
        public String getFirebaseUid() { return firebaseUid; }
    }

    public static VerifiedPhone verifyIdToken(String idToken) {
        String apiKey = AppConfig.get("sms.firebase.apiKey", "");
        if (apiKey.isEmpty() || idToken == null || idToken.trim().isEmpty()) {
            return null;
        }
        try {
            String payload = "{\"idToken\":\"" + idToken.trim().replace("\"", "") + "\"}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=" + apiKey))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                return null;
            }
            Matcher mp = PHONE_P.matcher(resp.body());
            Matcher mu = UID_P.matcher(resp.body());
            if (mp.find()) {
                return new VerifiedPhone(OtpService.normalizePhone(mp.group(1)), mu.find() ? mu.group(1) : "");
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
