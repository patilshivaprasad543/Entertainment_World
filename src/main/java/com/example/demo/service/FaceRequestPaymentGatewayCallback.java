package com.example.demo.service;

import com.example.demo.model.RazorpayPaymentTransaction;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Callback interface decoupling RazorpayPaymentService from FaceRequestFinanceService
 * so webhook and checkout settlements stay transactional and cycle-free.
 */
public interface FaceRequestPaymentGatewayCallback {

    BigDecimal resolveAuthoritativePayableInr(Long payerUserId, Long paymentRequestId);

    Map<String, Object> onRazorpayPaymentCaptured(RazorpayPaymentTransaction tx, String resolvedPaymentMethod);

    void onRazorpayPaymentFailed(RazorpayPaymentTransaction tx, String failureReason);

    void onRazorpayRefundProcessed(
            String razorpayPaymentId,
            String razorpayRefundId,
            long refundAmountPaise,
            String refundStatus,
            String rawWebhookPayloadJson
    );
}
