package com.example.demo.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Production Razorpay REST API client using Java HttpClient and HTTP Basic Auth.
 */
@Service
public class HttpRazorpayGatewayClient implements RazorpayGatewayClient {

    private static final URI ORDERS_URI = URI.create("https://api.razorpay.com/v1/orders");
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public HttpRazorpayGatewayClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Override
    public RazorpayOrderResult createOrder(
            String keyId,
            String keySecret,
            long amountPaise,
            String currency,
            String receipt,
            Map<String, String> notes
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("amount", amountPaise);
        payload.put("currency", currency);
        if (receipt != null && !receipt.isBlank()) {
            payload.put("receipt", receipt.length() > 40 ? receipt.substring(0, 40) : receipt);
        }
        if (notes != null && !notes.isEmpty()) {
            payload.put("notes", notes);
        }

        String jsonBody = objectMapper.writeValueAsString(payload);
        String basicToken = Base64.getEncoder()
                .encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(ORDERS_URI)
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Basic " + basicToken)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        IOException lastIo = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    String reason = extractRazorpayError(response.body(), response.statusCode());
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, reason);
                }
                Map<String, Object> parsed = objectMapper.readValue(response.body(), MAP_TYPE);
                String orderId = parsed != null && parsed.get("id") != null ? String.valueOf(parsed.get("id")) : "";
                if (orderId.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay API returned an empty order ID.");
                }
                long returnedAmount = parsed.get("amount") != null ? Long.parseLong(String.valueOf(parsed.get("amount"))) : amountPaise;
                String returnedCurrency = parsed.get("currency") != null ? String.valueOf(parsed.get("currency")) : currency;
                String returnedReceipt = parsed.get("receipt") != null ? String.valueOf(parsed.get("receipt")) : (receipt != null ? receipt : "");
                String status = parsed.get("status") != null ? String.valueOf(parsed.get("status")) : "created";
                return new RazorpayOrderResult(orderId, returnedAmount, returnedCurrency, returnedReceipt, status);
            } catch (ResponseStatusException ex) {
                throw ex;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay request was interrupted.");
            } catch (IOException ex) {
                lastIo = ex;
            }
        }
        String errDetail = lastIo != null
                ? (lastIo.getMessage() != null && !lastIo.getMessage().isBlank()
                    ? lastIo.getMessage()
                    : lastIo.getClass().getSimpleName())
                : "Unknown network error";
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to reach Razorpay API: " + errDetail);
    }

    @Override
    public Optional<RazorpayPaymentInfo> fetchPayment(String keyId, String keySecret, String paymentId) {
        if (paymentId == null || paymentId.isBlank() || keyId == null || keySecret == null) {
            return Optional.empty();
        }
        String basicToken = Base64.getEncoder()
                .encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
        String encodedId = URLEncoder.encode(paymentId.trim(), StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.razorpay.com/v1/payments/" + encodedId))
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + basicToken)
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return Optional.empty();
            }
            Map<String, Object> parsed = objectMapper.readValue(response.body(), MAP_TYPE);
            if (parsed == null || parsed.get("id") == null) return Optional.empty();
            long amt = parsed.get("amount") != null ? Long.parseLong(String.valueOf(parsed.get("amount"))) : 0L;
            String cur = parsed.get("currency") != null ? String.valueOf(parsed.get("currency")) : "INR";
            String ord = parsed.get("order_id") != null ? String.valueOf(parsed.get("order_id")) : "";
            String method = parsed.get("method") != null ? String.valueOf(parsed.get("method")) : "";
            String status = parsed.get("status") != null ? String.valueOf(parsed.get("status")) : "";
            return Optional.of(new RazorpayPaymentInfo(String.valueOf(parsed.get("id")), ord, amt, cur, method, status));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    @Override
    public RazorpayRefundResult refundPayment(
            String keyId,
            String keySecret,
            String paymentId,
            long amountPaise,
            Map<String, String> notes,
            String speed
    ) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Razorpay payment ID is required for refund.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        if (amountPaise > 0) {
            payload.put("amount", amountPaise);
        }
        payload.put("speed", (speed != null && !speed.isBlank()) ? speed.trim().toLowerCase() : "normal");
        if (notes != null && !notes.isEmpty()) {
            payload.put("notes", notes);
        }
        String jsonBody = objectMapper.writeValueAsString(payload);
        String basicToken = Base64.getEncoder()
                .encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
        String encodedId = URLEncoder.encode(paymentId.trim(), StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.razorpay.com/v1/payments/" + encodedId + "/refund"))
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Basic " + basicToken)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, extractRazorpayError(response.body(), response.statusCode()));
            }
            Map<String, Object> parsed = objectMapper.readValue(response.body(), MAP_TYPE);
            String refundId = parsed != null && parsed.get("id") != null ? String.valueOf(parsed.get("id")) : "";
            if (refundId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay refund API returned an empty refund ID.");
            }
            long returnedAmount = parsed.get("amount") != null ? Long.parseLong(String.valueOf(parsed.get("amount"))) : amountPaise;
            String cur = parsed.get("currency") != null ? String.valueOf(parsed.get("currency")) : "INR";
            String status = parsed.get("status") != null ? String.valueOf(parsed.get("status")) : "processed";
            return new RazorpayRefundResult(refundId, paymentId, returnedAmount, cur, status);
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay refund request was interrupted.");
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to reach Razorpay refund API: " + ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private String extractRazorpayError(String body, int statusCode) {
        try {
            if (body != null && !body.isBlank()) {
                Map<String, Object> root = objectMapper.readValue(body, MAP_TYPE);
                if (root != null && root.get("error") instanceof Map<?, ?> errMap) {
                    Object desc = errMap.get("description");
                    if (desc != null && !String.valueOf(desc).isBlank()) {
                        return "Razorpay order creation failed (" + statusCode + "): " + desc;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "Razorpay order creation failed with HTTP " + statusCode + ".";
    }
}
