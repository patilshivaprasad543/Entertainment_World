package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "razorpay_webhook_logs", indexes = {
        @Index(name = "idx_rzpwh_key", columnList = "eventKey", unique = true),
        @Index(name = "idx_rzpwh_order", columnList = "razorpayOrderId"),
        @Index(name = "idx_rzpwh_pay", columnList = "razorpayPaymentId")
})
public class RazorpayWebhookLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 160)
    private String eventKey;

    @Column(nullable = false, length = 80)
    private String eventName;

    @Column(length = 80)
    private String razorpayOrderId;

    @Column(length = 80)
    private String razorpayPaymentId;

    @Column(length = 80)
    private String razorpayRefundId;

    @Column(nullable = false)
    private boolean verifiedSignature = false;

    @Column(nullable = false, length = 40)
    private String processingStatus = "PROCESSED"; // PROCESSED, DUPLICATE_IGNORED, FAILED, SIGNATURE_INVALID

    @Column(length = 500)
    private String processingNote;

    @Column(columnDefinition = "TEXT")
    private String payloadJson;

    @Column(nullable = false)
    private LocalDateTime receivedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getEventKey() { return eventKey; }
    public void setEventKey(String eventKey) { this.eventKey = eventKey; }
    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public String getRazorpayRefundId() { return razorpayRefundId; }
    public void setRazorpayRefundId(String razorpayRefundId) { this.razorpayRefundId = razorpayRefundId; }
    public boolean isVerifiedSignature() { return verifiedSignature; }
    public void setVerifiedSignature(boolean verifiedSignature) { this.verifiedSignature = verifiedSignature; }
    public String getProcessingStatus() { return processingStatus; }
    public void setProcessingStatus(String processingStatus) { this.processingStatus = processingStatus; }
    public String getProcessingNote() { return processingNote; }
    public void setProcessingNote(String processingNote) { this.processingNote = processingNote; }
    public String getPayloadJson() { return payloadJson; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
}
