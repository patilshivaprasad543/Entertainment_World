package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_promo_payments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_eppay_app", columnNames = {"applicationId"})
}, indexes = {
        @Index(name = "idx_eppay_order", columnList = "razorpayOrderId"),
        @Index(name = "idx_eppay_ph", columnList = "productionHouseId"),
        @Index(name = "idx_eppay_user", columnList = "professionalUserId")
})
public class PromotionPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long applicationId;

    @Column(nullable = false)
    private Long promotionPostId;

    @Column(nullable = false)
    private Long productionHouseId;

    @Column(nullable = false)
    private Long professionalUserId;

    @Column(precision = 14, scale = 2)
    private BigDecimal agreedAmountInr = BigDecimal.ZERO;

    @Column(nullable = false)
    private long amountInPaise = 0L;

    @Column(nullable = false, length = 10)
    private String currency = "INR";

    @Column(nullable = false, length = 30)
    private String status = "NEGOTIATING"; // NEGOTIATING, AGREED, FUNDED_ESCROW, RELEASED_PAID, FAILED

    @Column(length = 80)
    private String receipt;

    @Column(length = 80)
    private String razorpayOrderId;

    @Column(length = 80)
    private String razorpayPaymentId;

    @Column(length = 200)
    private String razorpaySignature;

    @Column(length = 80)
    private String razorpayTransferId;

    @Column(length = 80)
    private String linkedAccountId;

    @Column(length = 500)
    private String proofUrl;

    private LocalDateTime proofSubmittedAt;

    private LocalDateTime fundedAt;

    private LocalDateTime releasedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getPromotionPostId() { return promotionPostId; }
    public void setPromotionPostId(Long promotionPostId) { this.promotionPostId = promotionPostId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getProfessionalUserId() { return professionalUserId; }
    public void setProfessionalUserId(Long professionalUserId) { this.professionalUserId = professionalUserId; }
    public BigDecimal getAgreedAmountInr() { return agreedAmountInr; }
    public void setAgreedAmountInr(BigDecimal agreedAmountInr) { this.agreedAmountInr = agreedAmountInr; }
    public long getAmountInPaise() { return amountInPaise; }
    public void setAmountInPaise(long amountInPaise) { this.amountInPaise = amountInPaise; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReceipt() { return receipt; }
    public void setReceipt(String receipt) { this.receipt = receipt; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public String getRazorpaySignature() { return razorpaySignature; }
    public void setRazorpaySignature(String razorpaySignature) { this.razorpaySignature = razorpaySignature; }
    public String getRazorpayTransferId() { return razorpayTransferId; }
    public void setRazorpayTransferId(String razorpayTransferId) { this.razorpayTransferId = razorpayTransferId; }
    public String getLinkedAccountId() { return linkedAccountId; }
    public void setLinkedAccountId(String linkedAccountId) { this.linkedAccountId = linkedAccountId; }
    public String getProofUrl() { return proofUrl; }
    public void setProofUrl(String proofUrl) { this.proofUrl = proofUrl; }
    public LocalDateTime getProofSubmittedAt() { return proofSubmittedAt; }
    public void setProofSubmittedAt(LocalDateTime proofSubmittedAt) { this.proofSubmittedAt = proofSubmittedAt; }
    public LocalDateTime getFundedAt() { return fundedAt; }
    public void setFundedAt(LocalDateTime fundedAt) { this.fundedAt = fundedAt; }
    public LocalDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(LocalDateTime releasedAt) { this.releasedAt = releasedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
