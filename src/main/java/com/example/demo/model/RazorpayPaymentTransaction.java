package com.example.demo.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "razorpay_transactions", indexes = {
        @Index(name = "idx_rzp_order_id", columnList = "razorpay_order_id", unique = true),
        @Index(name = "idx_rzp_payment_id", columnList = "razorpay_payment_id"),
        @Index(name = "idx_rzp_payer_user", columnList = "payer_user_id"),
        @Index(name = "idx_rzp_payer_company", columnList = "payer_company_id"),
        @Index(name = "idx_rzp_module_ref", columnList = "module_type,reference_id")
})
public class RazorpayPaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "internal_txn_ref", nullable = false, unique = true, length = 48)
    private String internalTxnRef;

    @Column(name = "razorpay_order_id", nullable = false, unique = true, length = 80)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", length = 80)
    private String razorpayPaymentId;

    @Column(name = "razorpay_signature", length = 256)
    private String razorpaySignature;

    @Column(name = "module_type", nullable = false, length = 48)
    private String moduleType = "GENERAL";

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "payer_user_id")
    private Long payerUserId;

    @Column(name = "payer_company_id")
    private Long payerCompanyId;

    @Column(name = "payer_role", length = 40)
    private String payerRole;

    @Column(name = "payer_name", length = 160)
    private String payerName;

    @Column(name = "payer_email", length = 160)
    private String payerEmail;

    @Column(name = "amount_inr", nullable = false, precision = 14, scale = 2)
    private BigDecimal amountInr = BigDecimal.ZERO;

    @Column(name = "amount_paise", nullable = false)
    private Long amountPaise = 0L;

    @Column(nullable = false, length = 12)
    private String currency = "INR";

    @Column(length = 64)
    private String receipt;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(nullable = false, length = 32)
    private String status = "CREATED"; // CREATED, PAID, FAILED, SIGNATURE_MISMATCH

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "webhook_event_id", length = 120)
    private String webhookEventId;

    @Column(name = "payment_method", length = 40)
    private String paymentMethod;

    @Column(name = "last_webhook_event", length = 80)
    private String lastWebhookEvent;

    @Column(name = "webhook_payload_json", columnDefinition = "TEXT")
    private String webhookPayloadJson;

    @Column(name = "refunded_amount_inr", precision = 14, scale = 2)
    private BigDecimal refundedAmountInr = BigDecimal.ZERO;

    @Column(name = "refund_id", length = 80)
    private String refundId;

    @Column(name = "refund_status", length = 40)
    private String refundStatus;

    @Column(name = "payment_request_id")
    private Long paymentRequestId;

    @Column(name = "face_request_id")
    private Long faceRequestId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    public RazorpayPaymentTransaction() {
    }

    public Long getId() { return id; }
    public String getInternalTxnRef() { return internalTxnRef; }
    public void setInternalTxnRef(String internalTxnRef) { this.internalTxnRef = internalTxnRef; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public String getRazorpaySignature() { return razorpaySignature; }
    public void setRazorpaySignature(String razorpaySignature) { this.razorpaySignature = razorpaySignature; }
    public String getModuleType() { return moduleType; }
    public void setModuleType(String moduleType) { this.moduleType = moduleType; }
    public Long getReferenceId() { return referenceId; }
    public void setReferenceId(Long referenceId) { this.referenceId = referenceId; }
    public Long getPayerUserId() { return payerUserId; }
    public void setPayerUserId(Long payerUserId) { this.payerUserId = payerUserId; }
    public Long getPayerCompanyId() { return payerCompanyId; }
    public void setPayerCompanyId(Long payerCompanyId) { this.payerCompanyId = payerCompanyId; }
    public String getPayerRole() { return payerRole; }
    public void setPayerRole(String payerRole) { this.payerRole = payerRole; }
    public String getPayerName() { return payerName; }
    public void setPayerName(String payerName) { this.payerName = payerName; }
    public String getPayerEmail() { return payerEmail; }
    public void setPayerEmail(String payerEmail) { this.payerEmail = payerEmail; }
    public BigDecimal getAmountInr() { return amountInr; }
    public void setAmountInr(BigDecimal amountInr) { this.amountInr = amountInr; }
    public Long getAmountPaise() { return amountPaise; }
    public void setAmountPaise(Long amountPaise) { this.amountPaise = amountPaise; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getReceipt() { return receipt; }
    public void setReceipt(String receipt) { this.receipt = receipt; }
    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
    public String getWebhookEventId() { return webhookEventId; }
    public void setWebhookEventId(String webhookEventId) { this.webhookEventId = webhookEventId; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getLastWebhookEvent() { return lastWebhookEvent; }
    public void setLastWebhookEvent(String lastWebhookEvent) { this.lastWebhookEvent = lastWebhookEvent; }
    public String getWebhookPayloadJson() { return webhookPayloadJson; }
    public void setWebhookPayloadJson(String webhookPayloadJson) { this.webhookPayloadJson = webhookPayloadJson; }
    public BigDecimal getRefundedAmountInr() { return refundedAmountInr == null ? BigDecimal.ZERO : refundedAmountInr; }
    public void setRefundedAmountInr(BigDecimal refundedAmountInr) { this.refundedAmountInr = refundedAmountInr; }
    public String getRefundId() { return refundId; }
    public void setRefundId(String refundId) { this.refundId = refundId; }
    public String getRefundStatus() { return refundStatus; }
    public void setRefundStatus(String refundStatus) { this.refundStatus = refundStatus; }
    public Long getPaymentRequestId() { return paymentRequestId; }
    public void setPaymentRequestId(Long paymentRequestId) { this.paymentRequestId = paymentRequestId; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
}
