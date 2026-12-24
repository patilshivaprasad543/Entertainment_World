package com.example.demo.controller;

import com.example.demo.service.AutoMatchedPromotionService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class RazorpayWebhookController {

    private final AutoMatchedPromotionService autoMatchedPromotionService;

    public RazorpayWebhookController(AutoMatchedPromotionService autoMatchedPromotionService) {
        this.autoMatchedPromotionService = autoMatchedPromotionService;
    }

    @PostMapping("/api/webhooks/razorpay")
    public Map<String, Object> handleRazorpayWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "x-razorpay-event-id", required = false) String eventId
    ) {
        return autoMatchedPromotionService.handleWebhook(rawBody, signature, eventId);
    }
}
