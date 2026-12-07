package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Real India DLT SMS OTP sender via MSG91 v5 Flow/OTP API.
 */
public class Msg91SmsProvider implements SmsProvider {

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    @Override
    public SmsSendResult sendOtp(String e164Phone, String otpCode, String purpose) {
        String authKey = AppConfig.get("sms.msg91.authKey", "");
        String templateId = AppConfig.get("sms.msg91.templateId", "");
        String senderId = AppConfig.get("sms.msg91.senderId", "CRAVEK");
        if (authKey.isEmpty() || templateId.isEmpty()) {
            return new SmsSendResult(false, "MSG91", "MSG91 credentials are not configured.");
        }
        try {
            String digitsOnly = e164Phone.replaceAll("[^0-9]", "");
            String payload = "{\"template_id\":\"" + templateId + "\",\"sender\":\"" + senderId
                    + "\",\"short_url\":\"0\",\"recipients\":[{\"mobiles\":\"" + digitsOnly
                    + "\",\"otp\":\"" + otpCode + "\",\"OTP\":\"" + otpCode + "\"}]}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://control.msg91.com/api/v5/flow/"))
                    .header("authkey", authKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return new SmsSendResult(true, "MSG91", "OTP SMS dispatched via MSG91.");
            }
            return new SmsSendResult(false, "MSG91", "MSG91 returned HTTP " + resp.statusCode());
        } catch (Exception e) {
            return new SmsSendResult(false, "MSG91", "MSG91 network error: " + e.getMessage());
        }
    }
}
