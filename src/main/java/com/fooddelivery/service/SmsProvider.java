package com.fooddelivery.service;

/**
 * Abstraction over real SMS OTP providers (MSG91, Twilio Verify, Fast2SMS)
 * and dev-only Console logging when app.mode=dev.
 */
public interface SmsProvider {

    class SmsSendResult {
        private final boolean success;
        private final String providerName;
        private final String message;

        public SmsSendResult(boolean success, String providerName, String message) {
            this.success = success;
            this.providerName = providerName;
            this.message = message;
        }

        public boolean isSuccess() { return success; }
        public String getProviderName() { return providerName; }
        public String getMessage() { return message; }
    }

    SmsSendResult sendOtp(String e164Phone, String otpCode, String purpose);

    default boolean verifyExternalOtp(String e164Phone, String otpCode) {
        return false;
    }
}
