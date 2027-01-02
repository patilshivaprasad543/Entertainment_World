package com.talentplatform.brand.onsite.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "onsite_payments", indexes = {
        @Index(name = "idx_opay_proj", columnList = "project_id"),
        @Index(name = "idx_opay_brand", columnList = "brand_id"),
        @Index(name = "idx_opay_talent", columnList = "talent_id")
})
public class OnsitePayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private Long invitationId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "talent_id", nullable = false)
    private Long talentId;

    @Column(length = 180)
    private String talentName;

    @Column(length = 180)
    private String talentEmail;

    @Column(length = 60)
    private String milestoneType; // ADVANCE | ON_SHOOT | ON_APPROVAL | TRAVEL_ALLOWANCE

    @Column(precision = 14, scale = 2, nullable = false)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2)
    private BigDecimal penaltyAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 40)
    private String status = "PENDING"; // PENDING | PROCESSING | OFFLINE_CONFIRMATION_PENDING | PAID | FAILED

    @Column(length = 30)
    private String paymentMode = "ONLINE"; // ONLINE | OFFLINE

    @Column(length = 40)
    private String offlineMethod; // CASH | UPI | BANK_TRANSFER

    @Column(length = 500)
    private String receiptUrl;

    @Column(nullable = false)
    private boolean brandPaymentConfirmed = false;

    @Column(nullable = false)
    private boolean influencerPaymentConfirmed = false;

    @Column(length = 120)
    private String paymentRef;

    private LocalDateTime paidAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getInvitationId() { return invitationId; }
    public void setInvitationId(Long invitationId) { this.invitationId = invitationId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public String getTalentName() { return talentName; }
    public void setTalentName(String talentName) { this.talentName = talentName; }
    public String getTalentEmail() { return talentEmail; }
    public void setTalentEmail(String talentEmail) { this.talentEmail = talentEmail; }
    public String getMilestoneType() { return milestoneType; }
    public void setMilestoneType(String milestoneType) { this.milestoneType = milestoneType; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getPenaltyAmount() { return penaltyAmount; }
    public void setPenaltyAmount(BigDecimal penaltyAmount) { this.penaltyAmount = penaltyAmount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String paymentRef) { this.paymentRef = paymentRef; }
    public String getPaymentMode() { return paymentMode; }
    public void setPaymentMode(String paymentMode) { this.paymentMode = paymentMode; }
    public String getOfflineMethod() { return offlineMethod; }
    public void setOfflineMethod(String offlineMethod) { this.offlineMethod = offlineMethod; }
    public String getReceiptUrl() { return receiptUrl; }
    public void setReceiptUrl(String receiptUrl) { this.receiptUrl = receiptUrl; }
    public boolean isBrandPaymentConfirmed() { return brandPaymentConfirmed; }
    public void setBrandPaymentConfirmed(boolean brandPaymentConfirmed) { this.brandPaymentConfirmed = brandPaymentConfirmed; }
    public boolean isInfluencerPaymentConfirmed() { return influencerPaymentConfirmed; }
    public void setInfluencerPaymentConfirmed(boolean influencerPaymentConfirmed) { this.influencerPaymentConfirmed = influencerPaymentConfirmed; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
