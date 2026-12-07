package com.fooddelivery.service;

import com.fooddelivery.util.AppConfig;

/**
 * Dev-only SMS provider. Refuses to fake sends in app.mode=prod.
 */
public class ConsoleSmsProvider implements SmsProvider {

    @Override
    public SmsSendResult sendOtp(String e164Phone, String otpCode, String purpose) {
        if (AppConfig.isProdMode()) {
            return new SmsSendResult(false, "UNCONFIGURED",
                    "SMS gateway is not configured on this server. Configure MSG91, Twilio, or Fast2SMS.");
        }
        String masked = e164Phone != null && e164Phone.length() > 4
                ? "******" + e164Phone.substring(e164Phone.length() - 4)
                : "unknown";
        System.out.println("[CraveKart DEV SMS] To " + masked + " (" + purpose + "): OTP=" + otpCode);
        return new SmsSendResult(true, "CONSOLE_DEV", "Dev-mode SMS OTP logged to server console.");
    }
}
