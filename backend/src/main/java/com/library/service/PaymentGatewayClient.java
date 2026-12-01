package com.library.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.config.PaymentGatewayProperties;
import com.library.exception.BadRequestException;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

@Service
public class PaymentGatewayClient {

    private final PaymentGatewayProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public PaymentGatewayClient(PaymentGatewayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public String getProvider() {
        return properties.getProvider();
    }

    public String getPublicKeyId() {
        return properties.isConfigured() ? properties.getKeyId() : null;
    }

    public String getCurrency() {
        return properties.getCurrency();
    }

    /**
     * Creates a remote payment gateway order only when real gateway credentials are configured.
     */
    public String createOrder(BigDecimal amountInMajorUnits, String internalRef) {
        if (!isConfigured()) {
            throw new BadRequestException(
                    "Online payment gateway credentials are not configured. Please set GATEWAY_KEY_ID and GATEWAY_KEY_SECRET or collect payment at the counter via CASH/UPI.");
        }

        long minorUnits = amountInMajorUnits.multiply(BigDecimal.valueOf(100)).longValueExact();
        try {
            String auth = Base64.getEncoder().encodeToString(
                    (properties.getKeyId().trim() + ":" + properties.getKeySecret().trim()).getBytes(StandardCharsets.UTF_8));
            String payload = objectMapper.writeValueAsString(Map.of(
                    "amount", minorUnits,
                    "currency", properties.getCurrency(),
                    "receipt", internalRef
            ));

            String baseUrl = properties.getApiBaseUrl().replaceAll("/+$", "");
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/orders"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BadRequestException("Payment gateway rejected order creation (HTTP " + response.statusCode() + ").");
            }
            JsonNode json = objectMapper.readTree(response.body());
            String orderId = json.path("id").asText("");
            if (orderId.isBlank()) {
                throw new BadRequestException("Payment gateway response did not include an order ID.");
            }
            return orderId;
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Failed to contact payment gateway: " + ex.getMessage());
        }
    }

    /**
     * Verifies gateway callback/checkout HMAC-SHA256 signature against the configured secret.
     */
    public boolean verifyPaymentSignature(String gatewayOrderId, String gatewayPaymentId, String gatewaySignature) {
        if (!isConfigured()) {
            throw new BadRequestException("Online payment gateway credentials are not configured.");
        }
        if (gatewayOrderId == null || gatewayPaymentId == null || gatewaySignature == null
                || gatewayOrderId.isBlank() || gatewayPaymentId.isBlank() || gatewaySignature.isBlank()) {
            return false;
        }
        try {
            String data = gatewayOrderId.trim() + "|" + gatewayPaymentId.trim();
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(
                    properties.getKeySecret().trim().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            byte[] expectedBytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            String expectedHex = HexFormat.of().formatHex(expectedBytes);
            return MessageDigest.isEqual(
                    expectedHex.getBytes(StandardCharsets.UTF_8),
                    gatewaySignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            return false;
        }
    }
}
