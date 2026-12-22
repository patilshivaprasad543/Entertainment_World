package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_agreements", indexes = {
        @Index(name = "idx_fragr_req", columnList = "face_request_id", unique = true),
        @Index(name = "idx_fragr_status", columnList = "status")
})
public class Agreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String agreementCode;

    @Column(name = "face_request_id", nullable = false, unique = true)
    private Long faceRequestId;

    private Long templateId;

    @Column(nullable = false, length = 180)
    private String templateName;

    @Column(nullable = false)
    private int templateVersion = 1;

    @Column(nullable = false, length = 20)
    private String feeType = "PERCENTAGE"; // PERCENTAGE or FIXED

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal feeValue = new BigDecimal("10.00");

    @Column(nullable = false)
    private int paymentDueDays = 7;

    @Column(nullable = false)
    private int actorPayoutDays = 5;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal beforeBookingAdvanceRefundPercent = new BigDecimal("100.00");

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal beforeBookingServiceFeeRefundPercent = new BigDecimal("100.00");

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal afterAcceptActorAdvanceRefundPercent = new BigDecimal("0.00");

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal afterAcceptBalanceRefundPercent = new BigDecimal("100.00");

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal gstRatePercent = new BigDecimal("18.00");

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal tdsRatePercent = new BigDecimal("10.00");

    @Column(columnDefinition = "TEXT")
    private String termsSnapshotText;

    @Column(nullable = false, length = 240)
    private String disclaimer = "Sample terms. Please have these reviewed by a lawyer before use.";

    @Column(nullable = false, length = 30)
    private String status = "PENDING"; // PENDING, PH_ACCEPTED, CC_ACCEPTED, BOTH_ACCEPTED

    @Column(nullable = false)
    private boolean phAccepted = false;

    private Long phAcceptedByUserId;

    @Column(length = 160)
    private String phAcceptedByName;

    private LocalDateTime phAcceptedAt;

    @Column(nullable = false)
    private boolean ccAccepted = false;

    private Long ccAcceptedByCompanyId;

    @Column(length = 160)
    private String ccAcceptedByName;

    private LocalDateTime ccAcceptedAt;

    @Column(nullable = false)
    private boolean readOnlyLocked = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getAgreementCode() { return agreementCode; }
    public void setAgreementCode(String agreementCode) { this.agreementCode = agreementCode; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public int getTemplateVersion() { return templateVersion; }
    public void setTemplateVersion(int templateVersion) { this.templateVersion = templateVersion; }
    public String getFeeType() { return feeType; }
    public void setFeeType(String feeType) { this.feeType = feeType; }
    public BigDecimal getFeeValue() { return feeValue; }
    public void setFeeValue(BigDecimal feeValue) { this.feeValue = feeValue; }
    public int getPaymentDueDays() { return paymentDueDays; }
    public void setPaymentDueDays(int paymentDueDays) { this.paymentDueDays = paymentDueDays; }
    public int getActorPayoutDays() { return actorPayoutDays; }
    public void setActorPayoutDays(int actorPayoutDays) { this.actorPayoutDays = actorPayoutDays; }
    public BigDecimal getBeforeBookingAdvanceRefundPercent() { return beforeBookingAdvanceRefundPercent; }
    public void setBeforeBookingAdvanceRefundPercent(BigDecimal beforeBookingAdvanceRefundPercent) { this.beforeBookingAdvanceRefundPercent = beforeBookingAdvanceRefundPercent; }
    public BigDecimal getBeforeBookingServiceFeeRefundPercent() { return beforeBookingServiceFeeRefundPercent; }
    public void setBeforeBookingServiceFeeRefundPercent(BigDecimal beforeBookingServiceFeeRefundPercent) { this.beforeBookingServiceFeeRefundPercent = beforeBookingServiceFeeRefundPercent; }
    public BigDecimal getAfterAcceptActorAdvanceRefundPercent() { return afterAcceptActorAdvanceRefundPercent; }
    public void setAfterAcceptActorAdvanceRefundPercent(BigDecimal afterAcceptActorAdvanceRefundPercent) { this.afterAcceptActorAdvanceRefundPercent = afterAcceptActorAdvanceRefundPercent; }
    public BigDecimal getAfterAcceptBalanceRefundPercent() { return afterAcceptBalanceRefundPercent; }
    public void setAfterAcceptBalanceRefundPercent(BigDecimal afterAcceptBalanceRefundPercent) { this.afterAcceptBalanceRefundPercent = afterAcceptBalanceRefundPercent; }
    public BigDecimal getGstRatePercent() { return gstRatePercent; }
    public void setGstRatePercent(BigDecimal gstRatePercent) { this.gstRatePercent = gstRatePercent; }
    public BigDecimal getTdsRatePercent() { return tdsRatePercent; }
    public void setTdsRatePercent(BigDecimal tdsRatePercent) { this.tdsRatePercent = tdsRatePercent; }
    public String getTermsSnapshotText() { return termsSnapshotText; }
    public void setTermsSnapshotText(String termsSnapshotText) { this.termsSnapshotText = termsSnapshotText; }
    public String getDisclaimer() { return disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isPhAccepted() { return phAccepted; }
    public void setPhAccepted(boolean phAccepted) { this.phAccepted = phAccepted; }
    public Long getPhAcceptedByUserId() { return phAcceptedByUserId; }
    public void setPhAcceptedByUserId(Long phAcceptedByUserId) { this.phAcceptedByUserId = phAcceptedByUserId; }
    public String getPhAcceptedByName() { return phAcceptedByName; }
    public void setPhAcceptedByName(String phAcceptedByName) { this.phAcceptedByName = phAcceptedByName; }
    public LocalDateTime getPhAcceptedAt() { return phAcceptedAt; }
    public void setPhAcceptedAt(LocalDateTime phAcceptedAt) { this.phAcceptedAt = phAcceptedAt; }
    public boolean isCcAccepted() { return ccAccepted; }
    public void setCcAccepted(boolean ccAccepted) { this.ccAccepted = ccAccepted; }
    public Long getCcAcceptedByCompanyId() { return ccAcceptedByCompanyId; }
    public void setCcAcceptedByCompanyId(Long ccAcceptedByCompanyId) { this.ccAcceptedByCompanyId = ccAcceptedByCompanyId; }
    public String getCcAcceptedByName() { return ccAcceptedByName; }
    public void setCcAcceptedByName(String ccAcceptedByName) { this.ccAcceptedByName = ccAcceptedByName; }
    public LocalDateTime getCcAcceptedAt() { return ccAcceptedAt; }
    public void setCcAcceptedAt(LocalDateTime ccAcceptedAt) { this.ccAcceptedAt = ccAcceptedAt; }
    public boolean isReadOnlyLocked() { return readOnlyLocked; }
    public void setReadOnlyLocked(boolean readOnlyLocked) { this.readOnlyLocked = readOnlyLocked; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
