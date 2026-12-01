package com.library.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment")
public class PaymentGatewayProperties {
    private String provider = "RAZORPAY";
    private String keyId = "";
    private String keySecret = "";
    private String apiBaseUrl = "https://api.razorpay.com/v1";
    private String currency = "INR";

    public boolean isConfigured() {
        return isRealValue(keyId) && isRealValue(keySecret);
    }

    private boolean isRealValue(String value) {
        if (value == null) return false;
        String trimmed = value.trim();
        return !trimmed.isEmpty()
                && !trimmed.startsWith("your_")
                && !trimmed.equalsIgnoreCase("changeme");
    }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getKeyId() { return keyId; }
    public void setKeyId(String keyId) { this.keyId = keyId; }

    public String getKeySecret() { return keySecret; }
    public void setKeySecret(String keySecret) { this.keySecret = keySecret; }

    public String getApiBaseUrl() { return apiBaseUrl; }
    public void setApiBaseUrl(String apiBaseUrl) { this.apiBaseUrl = apiBaseUrl; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
}
