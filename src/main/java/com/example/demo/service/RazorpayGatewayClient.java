package com.example.demo.service;

import java.util.Map;
import java.util.Optional;

/**
 * Gateway client abstraction for Razorpay Orders, Payments, and Refunds APIs.
 */
public interface RazorpayGatewayClient {

    RazorpayOrderResult createOrder(
            String keyId,
            String keySecret,
            long amountPaise,
            String currency,
            String receipt,
            Map<String, String> notes
    );

    default Optional<RazorpayPaymentInfo> fetchPayment(
            String keyId,
            String keySecret,
            String paymentId
    ) {
        return Optional.empty();
    }

    default RazorpayRefundResult refundPayment(
            String keyId,
            String keySecret,
            String paymentId,
            long amountPaise,
            Map<String, String> notes,
            String speed
    ) {
        throw new UnsupportedOperationException("Razorpay refund is not implemented on this gateway client.");
    }

    record RazorpayOrderResult(
            String orderId,
            long amountPaise,
            String currency,
            String receipt,
            String status
    ) {
    }

    record RazorpayPaymentInfo(
            String paymentId,
            String orderId,
            long amountPaise,
            String currency,
            String method,
            String status
    ) {
    }

    record RazorpayRefundResult(
            String refundId,
            String paymentId,
            long amountPaise,
            String currency,
            String status
    ) {
    }
}
