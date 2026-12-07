package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Fast2SMS OTP API adapter for Indian mobile numbers, plus factory helper.
 */
public class Fast2SmsProvider implements SmsProvider {

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    @Override
    public SmsSendResult sendOtp(String e164Phone, String otpCode, String purpose) {
        String apiKey = AppConfig.get("sms.fast2sms.apiKey", "");
        if (apiKey.isEmpty()) {
            return new SmsSendResult(false, "FAST2SMS", "Fast2SMS API key is not configured.");
        }
        try {
            String local10 = e164Phone.replaceAll("^\\+91", "").replaceAll("[^0-9]", "");
            String form = "variables_values=" + URLEncoder.encode(otpCode, StandardCharsets.UTF_8)
                    + "&route=otp&numbers=" + URLEncoder.encode(local10, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://www.fast2sms.com/dev/bulkV2"))
                    .header("authorization", apiKey)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300 && resp.body().contains("\"return\":true")) {
                return new SmsSendResult(true, "FAST2SMS", "OTP SMS dispatched via Fast2SMS.");
            }
            return new SmsSendResult(false, "FAST2SMS", "Fast2SMS error HTTP " + resp.statusCode());
        } catch (Exception e) {
            return new SmsSendResult(false, "FAST2SMS", "Fast2SMS error: " + e.getMessage());
        }
    }

    public static SmsProvider getConfigured() {
        String p = AppConfig.get("sms.provider", "CONSOLE").toUpperCase();
        if ("MSG91".equals(p)) return new Msg91SmsProvider();
        if ("TWILIO".equals(p) || "TWILIO-VERIFY".equals(p) || "TWILIO_VERIFY".equals(p)) return new TwilioVerifySmsProvider();
        if ("FAST2SMS".equals(p)) return new Fast2SmsProvider();
        return new ConsoleSmsProvider();
    }
}
