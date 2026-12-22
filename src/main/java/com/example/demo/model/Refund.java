package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_refunds", indexes = {
        @Index(name = "idx_frref_req", columnList = "face_request_id"),
        @Index(name = "idx_frref_pr", columnList = "payment_request_id"),
        @Index(name = "idx_frref_rzp", columnList = "razorpayRefundId")
})
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String refundCode;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(name = "payment_request_id", nullable = false)
    private Long paymentRequestId;

    private Long invoiceId;

    private Long actorPaymentId;

    @Column(nullable = false, length = 40)
    private String refundType = "FULL_CANCELLATION"; // FULL_CANCELLATION, PARTIAL_CANCELLATION, ACTOR_DROPOUT, DISPUTE_ADJUSTMENT

    @Column(nullable = false, length = 30)
    private String channel = "RAZORPAY"; // RAZORPAY or OFFLINE_MANUAL

    @Column(length = 80)
    private String razorpayPaymentId;

    @Column(length = 80)
    private String razorpayRefundId;

    @Column(length = 120)
    private String manualRefundReference;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal advanceRefundAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal serviceFeeRefundAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal gstRefundAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal refundAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(nullable = false, length = 30)
    private String status = "INITIATED"; // INITIATED, PROCESSED, FAILED

    @Column(length = 40)
    private String initiatedByRole;

    @Column(length = 160)
    private String initiatedByName;

    private LocalDateTime processedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getRefundCode() { return refundCode; }
    public void setRefundCode(String refundCode) { this.refundCode = refundCode; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getPaymentRequestId() { return paymentRequestId; }
    public void setPaymentRequestId(Long paymentRequestId) { this.paymentRequestId = paymentRequestId; }
    public Long getInvoiceId() { return invoiceId; }
    public void setInvoiceId(Long invoiceId) { this.invoiceId = invoiceId; }
    public Long getActorPaymentId() { return actorPaymentId; }
    public void setActorPaymentId(Long actorPaymentId) { this.actorPaymentId = actorPaymentId; }
    public String getRefundType() { return refundType; }
    public void setRefundType(String refundType) { this.refundType = refundType; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public String getRazorpayRefundId() { return razorpayRefundId; }
    public void setRazorpayRefundId(String razorpayRefundId) { this.razorpayRefundId = razorpayRefundId; }
    public String getManualRefundReference() { return manualRefundReference; }
    public void setManualRefundReference(String manualRefundReference) { this.manualRefundReference = manualRefundReference; }
    public BigDecimal getAdvanceRefundAmount() { return advanceRefundAmount; }
    public void setAdvanceRefundAmount(BigDecimal advanceRefundAmount) { this.advanceRefundAmount = advanceRefundAmount; }
    public BigDecimal getServiceFeeRefundAmount() { return serviceFeeRefundAmount; }
    public void setServiceFeeRefundAmount(BigDecimal serviceFeeRefundAmount) { this.serviceFeeRefundAmount = serviceFeeRefundAmount; }
    public BigDecimal getGstRefundAmount() { return gstRefundAmount; }
    public void setGstRefundAmount(BigDecimal gstRefundAmount) { this.gstRefundAmount = gstRefundAmount; }
    public BigDecimal getRefundAmount() { return refundAmount; }
    public void setRefundAmount(BigDecimal refundAmount) { this.refundAmount = refundAmount; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getInitiatedByRole() { return initiatedByRole; }
    public void setInitiatedByRole(String initiatedByRole) { this.initiatedByRole = initiatedByRole; }
    public String getInitiatedByName() { return initiatedByName; }
    public void setInitiatedByName(String initiatedByName) { this.initiatedByName = initiatedByName; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
