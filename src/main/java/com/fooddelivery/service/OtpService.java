package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.DBConnection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Cryptographic OTP manager supporting Phone (+91 E.164) & Email channels with salted SHA-256 storage,
 * 5-minute TTL, max 5 failed attempts (15m lockout), max 3 sends/hour per identifier, and 30s resend cooldown.
 */
public final class OtpService {

    private static final SecureRandom RNG = new SecureRandom();
    public static final int OTP_EXPIRY_MINUTES = 5;
    public static final int MAX_ATTEMPTS = 5;
    public static final int LOCKOUT_MINUTES = 15;
    public static final int MAX_SENDS_PER_HOUR = 3;
    public static final int RESEND_COOLDOWN_SECONDS = 30;

    private static volatile String lastSendProvider = "NONE";
    private static volatile boolean lastSendOk = false;
    private static volatile String lastSendSummary = "No OTP dispatched yet in this session.";
    private static volatile long lastSendAtMs = 0L;

    private OtpService() {
    }

    public static class OtpResult {
        private final boolean ok;
        private final String message;
        private final int cooldownSeconds;
        private final int remainingAttempts;
        private final String provider;
        private final String errorCode;
        private final String devOtp;

        public OtpResult(boolean ok, String message, int cooldownSeconds, int remainingAttempts, String provider) {
            this(ok, message, cooldownSeconds, remainingAttempts, provider, null, null);
        }

        public OtpResult(boolean ok, String message, int cooldownSeconds, int remainingAttempts,
                         String provider, String errorCode, String devOtp) {
            this.ok = ok;
            this.message = message;
            this.cooldownSeconds = cooldownSeconds;
            this.remainingAttempts = remainingAttempts;
            this.provider = provider;
            this.errorCode = errorCode;
            this.devOtp = devOtp;
        }

        public boolean isOk() { return ok; }
        public String getMessage() { return message; }
        public int getCooldownSeconds() { return cooldownSeconds; }
        public int getRemainingAttempts() { return remainingAttempts; }
        public String getProvider() { return provider; }
        public String getErrorCode() { return errorCode; }
        public String getDevOtp() { return devOtp; }
    }

    public static String getLastSendProvider() { return lastSendProvider; }
    public static boolean isLastSendOk() { return lastSendOk; }
    public static String getLastSendSummary() { return lastSendSummary; }
    public static long getLastSendAtMs() { return lastSendAtMs; }

    /**
     * Normalizes Indian mobile numbers to strict +91XXXXXXXXXX format, or returns null if invalid.
     */
    public static String normalizePhone(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim().replaceAll("[\\s\\-()]", "");
        if (cleaned.matches("^\\+91[6-9]\\d{9}$")) {
            return cleaned;
        }
        if (cleaned.matches("^91[6-9]\\d{9}$")) {
            return "+" + cleaned;
        }
        if (cleaned.matches("^[6-9]\\d{9}$")) {
            return "+91" + cleaned;
        }
        if (cleaned.matches("^\\+[1-9]\\d{7,14}$")) {
            return cleaned;
        }
        return null;
    }

    public static String generateSixDigitOtp() {
        int val = RNG.nextInt(1_000_000);
        return String.format("%06d", val);
    }

    public static String generateSalt() {
        byte[] b = new byte[16];
        RNG.nextBytes(b);
        return Base64.getEncoder().encodeToString(b);
    }

    public static String hashOtp(String otp, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + otp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public static OtpResult sendOtp(String identifier, String channel, String purpose, String ipAddress) throws SQLException {
        String normChan = "EMAIL".equalsIgnoreCase(channel) ? "EMAIL" : "PHONE";
        String normId = "EMAIL".equals(normChan)
                ? (identifier != null ? identifier.trim().toLowerCase() : null)
                : normalizePhone(identifier);

        if (normId == null || normId.isEmpty()) {
            return new OtpResult(false, "PHONE".equals(normChan)
                    ? "Enter a valid 10-digit Indian mobile number (+91)."
                    : "Enter a valid email address.", 0, MAX_ATTEMPTS, normChan);
        }

        try (Connection conn = DBConnection.getConnection()) {
            // 1. Check active brute-force lock
            try (PreparedStatement psLock = conn.prepareStatement(
                    "SELECT locked_until FROM otp_challenges WHERE identifier = ? AND channel = ? AND locked_until > NOW() ORDER BY challenge_id DESC LIMIT 1")) {
                psLock.setString(1, normId);
                psLock.setString(2, normChan);
                try (ResultSet rs = psLock.executeQuery()) {
                    if (rs.next()) {
                        return new OtpResult(false, "Too many wrong attempts. Please wait 15 minutes before requesting a new OTP.", 60, 0, normChan);
                    }
                }
            }

            // 2. Check 30s resend cooldown and 3 sends / hour cap using MySQL clock (avoids UTC vs IST JDBC offset)
            try (PreparedStatement psRate = conn.prepareStatement(
                    "SELECT COUNT(*) AS cnt, TIMESTAMPDIFF(SECOND, MAX(created_at), NOW()) AS age_sec "
                    + "FROM otp_challenges WHERE identifier = ? AND channel = ? AND created_at >= DATE_SUB(NOW(), INTERVAL 1 HOUR)")) {
                psRate.setString(1, normId);
                psRate.setString(2, normChan);
                try (ResultSet rs = psRate.executeQuery()) {
                    if (rs.next()) {
                        int countLastHour = rs.getInt("cnt");
                        Object ageObj = rs.getObject("age_sec");
                        if (ageObj != null) {
                            long ageSec = ((Number) ageObj).longValue();
                            if (ageSec < RESEND_COOLDOWN_SECONDS) {
                                int wait = (int) Math.max(1L, RESEND_COOLDOWN_SECONDS - ageSec);
                                return new OtpResult(false, "Please wait " + wait + "s before resending OTP.", wait, MAX_ATTEMPTS, normChan, "COOLDOWN", null);
                            }
                        }
                        if (countLastHour >= MAX_SENDS_PER_HOUR) {
                            return new OtpResult(false, "Hourly OTP limit reached (3/hour). Try email login or wait an hour.", 600, 0, normChan, "RATE_LIMITED", null);
                        }
                    }
                }
            }

            String otp = generateSixDigitOtp();
            String salt = generateSalt();
            String hash = hashOtp(otp, salt);

            String providerUsed;
            String sendMsg;
            boolean delivered;
            if ("PHONE".equals(normChan)) {
                SmsProvider sms = Fast2SmsProvider.getConfigured();
                SmsProvider.SmsSendResult sr = sms.sendOtp(normId, otp, purpose);
                delivered = sr.isSuccess();
                providerUsed = sr.getProviderName();
                sendMsg = sr.getMessage();
            } else {
                EmailProvider emailer = EmailProvider.getConfigured();
                String html = EmailProvider.buildBrandedHtml(
                        "Your CraveKart Sign-In Code",
                        "ONE-TIME PASSCODE",
                        "<p>Use this 6-digit code to sign in to CraveKart. It expires in <strong>5 minutes</strong>.</p>"
                        + "<div style='font-size:30px;font-weight:900;letter-spacing:8px;color:#FF5200;margin:14px 0'>" + otp + "</div>"
                        + "<p style='font-size:13px;color:#4A3B33'>Never share this code with anyone, including delivery riders.</p>",
                        null, null);
                String text = "Your CraveKart OTP is " + otp + ". Valid for 5 minutes.";
                EmailProvider.EmailSendResult er = emailer.sendEmail(normId, "CraveKart Verification Code: " + otp, html, text);
                delivered = er.isSuccess();
                providerUsed = er.getProviderName();
                sendMsg = er.getMessage();
            }

            if (!delivered) {
                lastSendProvider = providerUsed;
                lastSendOk = false;
                lastSendSummary = sendMsg;
                lastSendAtMs = System.currentTimeMillis();
                String errCode = ("PHONE".equals(normChan) && ("UNCONFIGURED".equals(providerUsed) || !AppConfig.isSmsConfigured()))
                        ? "SMS_PROVIDER_NOT_CONFIGURED"
                        : (("EMAIL".equals(normChan) && "EMAIL_PROVIDER_NOT_CONFIGURED".equals(providerUsed))
                            ? "EMAIL_PROVIDER_NOT_CONFIGURED"
                            : "GATEWAY_ERROR");
                return new OtpResult(false, sendMsg, 0, MAX_ATTEMPTS, providerUsed, errCode, null);
            }

            // Invalidate previous unconsumed challenges for this identifier
            try (PreparedStatement psInv = conn.prepareStatement(
                    "UPDATE otp_challenges SET consumed = TRUE WHERE identifier = ? AND channel = ? AND consumed = FALSE")) {
                psInv.setString(1, normId);
                psInv.setString(2, normChan);
                psInv.executeUpdate();
            }

            try (PreparedStatement psIns = conn.prepareStatement(
                    "INSERT INTO otp_challenges (identifier, channel, purpose, otp_hash, salt, expires_at, ip_address) "
                    + "VALUES (?, ?, ?, ?, ?, DATE_ADD(NOW(), INTERVAL ? MINUTE), ?)")) {
                psIns.setString(1, normId);
                psIns.setString(2, normChan);
                psIns.setString(3, purpose != null ? purpose : "AUTH");
                psIns.setString(4, hash);
                psIns.setString(5, salt);
                psIns.setInt(6, OTP_EXPIRY_MINUTES);
                psIns.setString(7, ipAddress);
                psIns.executeUpdate();
            }

            lastSendProvider = providerUsed;
            lastSendOk = true;
            lastSendSummary = "Dispatched via " + providerUsed;
            lastSendAtMs = System.currentTimeMillis();

            boolean isConsoleDev = AppConfig.isDevMode() && providerUsed.contains("CONSOLE");
            String uiMsg = isConsoleDev
                    ? sendMsg + " (Dev Mode only — see dev toast / Tomcat console)"
                    : "6-digit OTP sent to " + ("EMAIL".equals(normChan) ? normId : "your mobile number") + ".";
            return new OtpResult(true, uiMsg, RESEND_COOLDOWN_SECONDS, MAX_ATTEMPTS, providerUsed, null, isConsoleDev ? otp : null);
        }
    }

    public static OtpResult verifyOtp(String identifier, String channel, String code) throws SQLException {
        String normChan = "EMAIL".equalsIgnoreCase(channel) ? "EMAIL" : "PHONE";
        String normId = "EMAIL".equals(normChan)
                ? (identifier != null ? identifier.trim().toLowerCase() : null)
                : normalizePhone(identifier);

        if (normId == null || code == null || !code.trim().matches("\\d{6}")) {
            return new OtpResult(false, "Please enter a valid 6-digit numeric OTP code.", 0, MAX_ATTEMPTS, normChan);
        }
        String cleanCode = code.trim();

        // Check Twilio Verify external OTP if TWILIO / TWILIO-VERIFY / TWILIO_VERIFY provider active on PHONE
        String smsProv = AppConfig.get("sms.provider", "CONSOLE").toUpperCase();
        if ("PHONE".equals(normChan) && smsProv.startsWith("TWILIO")) {
            SmsProvider sms = Fast2SmsProvider.getConfigured();
            if (sms.verifyExternalOtp(normId, cleanCode)) {
                try (Connection c = DBConnection.getConnection();
                     PreparedStatement upd = c.prepareStatement(
                             "UPDATE otp_challenges SET consumed = TRUE WHERE identifier = ? AND channel = 'PHONE' AND consumed = FALSE")) {
                    upd.setString(1, normId);
                    upd.executeUpdate();
                } catch (SQLException ignored) {}
                return new OtpResult(true, "Verified via Twilio Verify.", 0, MAX_ATTEMPTS, "TWILIO_VERIFY");
            }
        }

        try (Connection conn = DBConnection.getConnection()) {
            String sel = "SELECT challenge_id, otp_hash, salt, attempts, max_attempts, "
                    + "(locked_until IS NOT NULL AND locked_until > NOW()) AS is_locked, "
                    + "(expires_at IS NULL OR expires_at < NOW()) AS is_expired, consumed "
                    + "FROM otp_challenges WHERE identifier = ? AND channel = ? ORDER BY challenge_id DESC LIMIT 1";
            try (PreparedStatement ps = conn.prepareStatement(sel)) {
                ps.setString(1, normId);
                ps.setString(2, normChan);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return new OtpResult(false, "No OTP found. Request a new code.", 0, 0, normChan);
                    }
                    int cid = rs.getInt("challenge_id");
                    boolean consumed = rs.getBoolean("consumed");
                    boolean isLocked = rs.getBoolean("is_locked");
                    boolean isExpired = rs.getBoolean("is_expired");
                    int attempts = rs.getInt("attempts");
                    int maxAtt = rs.getInt("max_attempts");
                    String expectedHash = rs.getString("otp_hash");
                    String salt = rs.getString("salt");

                    if (isLocked) {
                        return new OtpResult(false, "Locked due to 5 incorrect attempts. Try again after 15 minutes.", 60, 0, normChan);
                    }
                    if (consumed) {
                        return new OtpResult(false, "This OTP has already been used. Request a fresh one.", 0, 0, normChan);
                    }
                    if (isExpired) {
                        return new OtpResult(false, "OTP expired (5 min limit). Request a new code.", 0, 0, normChan);
                    }

                    String candidateHash = hashOtp(cleanCode, salt);
                    if (constantTimeEquals(expectedHash, candidateHash)) {
                        try (PreparedStatement upd = conn.prepareStatement("UPDATE otp_challenges SET consumed = TRUE WHERE challenge_id = ?")) {
                            upd.setInt(1, cid);
                            upd.executeUpdate();
                        }
                        return new OtpResult(true, "OTP verified successfully.", 0, maxAtt - attempts, normChan);
                    } else {
                        int nextAtt = attempts + 1;
                        boolean lockNow = nextAtt >= maxAtt;
                        String lockExpr = lockNow ? ("DATE_ADD(NOW(), INTERVAL " + LOCKOUT_MINUTES + " MINUTE)") : "NULL";
                        try (PreparedStatement upd = conn.prepareStatement(
                                "UPDATE otp_challenges SET attempts = ?, locked_until = " + lockExpr + " WHERE challenge_id = ?")) {
                            upd.setInt(1, nextAtt);
                            upd.setInt(2, cid);
                            upd.executeUpdate();
                        }
                        int rem = Math.max(0, maxAtt - nextAtt);
                        String msg = lockNow
                                ? "Too many wrong OTPs. Account temporarily locked for 15 minutes."
                                : "Incorrect OTP. " + rem + " attempt(s) remaining.";
                        return new OtpResult(false, msg, 0, rem, normChan);
                    }
                }
            }
        }
    }
}
