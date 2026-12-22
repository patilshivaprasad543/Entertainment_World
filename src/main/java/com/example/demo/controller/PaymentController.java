package com.example.demo.controller;

import com.example.demo.service.RazorpayPaymentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final RazorpayPaymentService razorpayPaymentService;

    public PaymentController(RazorpayPaymentService razorpayPaymentService) {
        this.razorpayPaymentService = razorpayPaymentService;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return razorpayPaymentService.getPublicConfig();
    }

    @PostMapping("/create-order")
    public ResponseEntity<Map<String, Object>> createOrder(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(razorpayPaymentService.createOrder(request, body));
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verify(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        Map<String, Object> result = razorpayPaymentService.verifyPayment(request, body);
        boolean verified = Boolean.TRUE.equals(result.get("verified"));
        return ResponseEntity.status(verified ? HttpStatus.OK : HttpStatus.BAD_REQUEST).body(result);
    }

    @PostMapping("/failure")
    public Map<String, Object> recordFailure(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return razorpayPaymentService.recordFailure(request, body);
    }

    @PostMapping("/webhook")
    public Map<String, Object> webhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signatureHeader,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventIdHeader
    ) {
        return razorpayPaymentService.handleWebhook(rawBody, signatureHeader, eventIdHeader);
    }

    @GetMapping("/my")
    public List<Map<String, Object>> myTransactions(HttpServletRequest request) {
        return razorpayPaymentService.listMyTransactions(request);
    }
}
