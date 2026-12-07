package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Real SMS OTP sender via Fast2SMS / Twilio Verify APIs.
 */
public class TwilioVerifySmsProvider implements SmsProvider {

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    @Override
    public SmsSendResult sendOtp(String e164Phone, String otpCode, String purpose) {
        String sid = AppConfig.get("sms.twilio.accountSid", "");
        String tok = AppConfig.get("sms.twilio.authToken", "");
        String vsid = AppConfig.get("sms.twilio.verifyServiceSid", "");
        if (sid.isEmpty() || tok.isEmpty() || vsid.isEmpty()) {
            return new SmsSendResult(false, "TWILIO", "Twilio Verify credentials are not configured.");
        }
        try {
            String form = "To=" + URLEncoder.encode(e164Phone, StandardCharsets.UTF_8) + "&Channel=sms";
            String auth = Base64.getEncoder().encodeToString((sid + ":" + tok).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://verify.twilio.com/v2/Services/" + vsid + "/Verifications"))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return new SmsSendResult(true, "TWILIO_VERIFY", "OTP SMS dispatched via Twilio Verify.");
            }
            return new SmsSendResult(false, "TWILIO_VERIFY", "Twilio returned HTTP " + resp.statusCode());
        } catch (Exception e) {
            return new SmsSendResult(false, "TWILIO_VERIFY", "Twilio error: " + e.getMessage());
        }
    }

    @Override
    public boolean verifyExternalOtp(String e164Phone, String otpCode) {
        String sid = AppConfig.get("sms.twilio.accountSid", "");
        String tok = AppConfig.get("sms.twilio.authToken", "");
        String vsid = AppConfig.get("sms.twilio.verifyServiceSid", "");
        if (sid.isEmpty() || tok.isEmpty() || vsid.isEmpty()) return false;
        try {
            String form = "To=" + URLEncoder.encode(e164Phone, StandardCharsets.UTF_8)
                    + "&Code=" + URLEncoder.encode(otpCode, StandardCharsets.UTF_8);
            String auth = Base64.getEncoder().encodeToString((sid + ":" + tok).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://verify.twilio.com/v2/Services/" + vsid + "/VerificationCheck"))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            return resp.statusCode() >= 200 && resp.statusCode() < 300 && resp.body().contains("\"approved\"");
        } catch (Exception e) {
            return false;
        }
    }
}
