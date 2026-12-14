package com.fooddelivery.util;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Properties;

/**
 * Loads application configuration from classpath cravekart.properties with environment variable
 * (CRAVEKART_<UPPER_SNAKE_KEY>) and JVM system property (-Dcravekart.<key>) overrides.
 */
public final class AppConfig {

    private static final Properties PROPS = new Properties();
    private static final String EPHEMERAL_HMAC_SECRET = generateEphemeralSecret();

    static {
        for (String res : new String[]{"cravekart.properties", "config.properties"}) {
            try (InputStream is = AppConfig.class.getClassLoader().getResourceAsStream(res)) {
                if (is != null) {
                    PROPS.load(is);
                }
            } catch (IOException ignored) {
            }
        }
    }

    private AppConfig() {
    }

    private static String generateEphemeralSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public static String get(String key, String defaultVal) {
        String envKey = "CRAVEKART_" + key.toUpperCase().replace('.', '_').replace('-', '_');
        String env = System.getenv(envKey);
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        String sys = System.getProperty("cravekart." + key);
        if (sys != null && !sys.trim().isEmpty()) {
            return sys.trim();
        }
        String val = PROPS.getProperty(key);
        return (val != null && !val.trim().isEmpty()) ? val.trim() : defaultVal;
    }

    public static boolean getBoolean(String key, boolean defaultVal) {
        String raw = get(key, "");
        if (raw.isEmpty()) return defaultVal;
        return "true".equalsIgnoreCase(raw) || "1".equals(raw) || "yes".equalsIgnoreCase(raw);
    }

    public static double getDouble(String key, double defaultVal) {
        try {
            return Double.parseDouble(get(key, String.valueOf(defaultVal)));
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    public static int getInt(String key, int defaultVal) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultVal)));
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    public static BigDecimal getBigDecimal(String key, String defaultVal) {
        try {
            return new BigDecimal(get(key, defaultVal));
        } catch (NumberFormatException e) {
            return new BigDecimal(defaultVal);
        }
    }

    public static String getAppMode() {
        String mode = get("app.mode", "dev").toLowerCase();
        return "prod".equals(mode) || "production".equals(mode) ? "prod" : "dev";
    }

    public static boolean isDevMode() {
        return "dev".equals(getAppMode());
    }

    public static boolean isProdMode() {
        return "prod".equals(getAppMode());
    }

    public static boolean isDemoQuickLoginEnabled() {
        return getBoolean("demo.quickLogin", true);
    }

    public static String getTrackingTokenSecret() {
        String configured = get("security.trackingTokenSecret", "");
        if (!configured.isEmpty()) {
            return configured;
        }
        return EPHEMERAL_HMAC_SECRET;
    }

    public static String getMapProvider() {
        String p = get("map.provider", "OSM_OSRM").toUpperCase();
        String gKey = get("map.google.api.key", "");
        if ("GOOGLE".equals(p) && gKey.isEmpty()) {
            return "OSM_OSRM";
        }
        return p;
    }

    public static String getSmtpUsername() {
        String u = get("email.smtp.username", "");
        if (u.isEmpty()) u = get("mail.smtp.user", "");
        return u;
    }

    public static String getSmtpPassword() {
        String p = get("email.smtp.password", "");
        if (p.isEmpty()) p = get("mail.smtp.password", "");
        return p;
    }

    public static boolean isSmtpConfigured() {
        return !getSmtpUsername().isEmpty() && !getSmtpPassword().isEmpty();
    }

    public static boolean isBrevoConfigured() {
        return !get("email.brevo.apiKey", "").isEmpty();
    }

    public static boolean isResendConfigured() {
        return !get("email.resend.apiKey", "").isEmpty();
    }

    public static boolean isEmailConfigured() {
        return isBrevoConfigured() || isResendConfigured() || isSmtpConfigured();
    }

    public static boolean isGoogleOAuthConfigured() {
        return !get("oauth.google.clientId", "").isEmpty() && !get("oauth.google.clientSecret", "").isEmpty();
    }

    public static boolean isFirebasePhoneConfigured() {
        return !get("sms.firebase.apiKey", "").isEmpty() && !get("sms.firebase.projectId", "").isEmpty();
    }

    public static boolean isSmsConfigured() {
        String p = get("sms.provider", "CONSOLE").toUpperCase();
        if ("MSG91".equals(p)) {
            return !get("sms.msg91.authKey", "").isEmpty() && !get("sms.msg91.templateId", "").isEmpty();
        }
        if ("TWILIO".equals(p) || "TWILIO-VERIFY".equals(p) || "TWILIO_VERIFY".equals(p)) {
            return !get("sms.twilio.accountSid", "").isEmpty()
                    && !get("sms.twilio.authToken", "").isEmpty()
                    && !get("sms.twilio.verifyServiceSid", "").isEmpty();
        }
        if ("FAST2SMS".equals(p)) {
            return !get("sms.fast2sms.apiKey", "").isEmpty();
        }
        if ("FIREBASE".equals(p)) {
            return isFirebasePhoneConfigured();
        }
        return false;
    }

    public static boolean isRazorpayConfigured() {
        return !get("payment.razorpay.keyId", "").isEmpty() && !get("payment.razorpay.keySecret", "").isEmpty();
    }

    public static String getGeminiApiKey() {
        String key = get("gemini.api.key", "");
        if (!key.isEmpty()) return key;
        String stdEnv = System.getenv("GEMINI_API_KEY");
        if (stdEnv != null && !stdEnv.trim().isEmpty()) return stdEnv.trim();
        String sysProp = System.getProperty("GEMINI_API_KEY");
        return (sysProp != null && !sysProp.trim().isEmpty()) ? sysProp.trim() : "";
    }

    public static String getGeminiModel() {
        String m = get("gemini.model", "");
        if (!m.isEmpty()) return m;
        String env = System.getenv("GEMINI_MODEL");
        return (env != null && !env.trim().isEmpty()) ? env.trim() : "gemini-2.5-flash";
    }

    public static boolean isGeminiConfigured() {
        return !getGeminiApiKey().isEmpty();
    }
}
