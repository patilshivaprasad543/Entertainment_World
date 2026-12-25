package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_sponsorship_payments", indexes = {
        @Index(name = "idx_bph_spay_deal", columnList = "deal_id"),
        @Index(name = "idx_bph_spay_brand", columnList = "brand_id"),
        @Index(name = "idx_bph_spay_ph", columnList = "production_house_id")
})
public class SponsorshipPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(length = 220)
    private String projectTitle;

    @Column(nullable = false, length = 30)
    private String milestoneType = "ADVANCE"; // ADVANCE | FINAL

    @Column(nullable = false, length = 30)
    private String paymentMode = "ONLINE"; // ONLINE | OFFLINE

    @Column(length = 40)
    private String offlineMethod; // NEFT_RTGS | UPI | CHEQUE | CASH

    @Column(nullable = false)
    private boolean brandCashConfirmed = false;

    @Column(nullable = false)
    private boolean productionCashConfirmed = false;

    @Column(precision = 15, scale = 2, nullable = false)
    private BigDecimal baseAmount = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2, nullable = false)
    private BigDecimal gstAmount = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2, nullable = false)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(length = 120)
    private String transactionRef;

    private LocalDate paymentDate;

    @Column(length = 500)
    private String receiptUrl;

    @Column(length = 80)
    private String invoiceNumber;

    // PAID | OFFLINE_PROOF_SUBMITTED | CONFIRMED | REJECTED
    @Column(nullable = false, length = 40)
    private String status = "PAID";

    private LocalDateTime confirmedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public String getProjectTitle() { return projectTitle; }
    public void setProjectTitle(String projectTitle) { this.projectTitle = projectTitle; }
    public String getMilestoneType() { return milestoneType; }
    public void setMilestoneType(String milestoneType) { this.milestoneType = milestoneType; }
    public String getPaymentMode() { return paymentMode; }
    public void setPaymentMode(String paymentMode) { this.paymentMode = paymentMode; }
    public String getOfflineMethod() { return offlineMethod; }
    public void setOfflineMethod(String offlineMethod) { this.offlineMethod = offlineMethod; }
    public boolean isBrandCashConfirmed() { return brandCashConfirmed; }
    public void setBrandCashConfirmed(boolean brandCashConfirmed) { this.brandCashConfirmed = brandCashConfirmed; }
    public boolean isProductionCashConfirmed() { return productionCashConfirmed; }
    public void setProductionCashConfirmed(boolean productionCashConfirmed) { this.productionCashConfirmed = productionCashConfirmed; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public void setBaseAmount(BigDecimal baseAmount) { this.baseAmount = baseAmount; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String transactionRef) { this.transactionRef = transactionRef; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public String getReceiptUrl() { return receiptUrl; }
    public void setReceiptUrl(String receiptUrl) { this.receiptUrl = receiptUrl; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
