package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_agreement_templates", indexes = {
        @Index(name = "idx_frat_active", columnList = "active")
})
public class AgreementTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String templateName;

    @Column(nullable = false)
    private int version = 1;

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

    @Column(columnDefinition = "TEXT")
    private String actorDropoutRule;

    @Column(columnDefinition = "TEXT")
    private String latePayoutEscalationRule;

    @Column(columnDefinition = "TEXT")
    private String taxTermsText;

    @Column(columnDefinition = "TEXT")
    private String cancellationTermsText;

    @Column(columnDefinition = "TEXT")
    private String customTermsText;

    @Column(nullable = false, length = 240)
    private String disclaimer = "Sample terms. Please have these reviewed by a lawyer before use.";

    @Column(nullable = false)
    private boolean active = true;

    @Column(length = 160)
    private String updatedBy;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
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
    public String getActorDropoutRule() { return actorDropoutRule; }
    public void setActorDropoutRule(String actorDropoutRule) { this.actorDropoutRule = actorDropoutRule; }
    public String getLatePayoutEscalationRule() { return latePayoutEscalationRule; }
    public void setLatePayoutEscalationRule(String latePayoutEscalationRule) { this.latePayoutEscalationRule = latePayoutEscalationRule; }
    public String getTaxTermsText() { return taxTermsText; }
    public void setTaxTermsText(String taxTermsText) { this.taxTermsText = taxTermsText; }
    public String getCancellationTermsText() { return cancellationTermsText; }
    public void setCancellationTermsText(String cancellationTermsText) { this.cancellationTermsText = cancellationTermsText; }
    public String getCustomTermsText() { return customTermsText; }
    public void setCustomTermsText(String customTermsText) { this.customTermsText = customTermsText; }
    public String getDisclaimer() { return disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
