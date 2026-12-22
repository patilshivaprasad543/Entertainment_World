package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Tracks realized box-office / OTT / rights revenue recoupment payouts distributed by a Casting Studio to an Investor.
 */
@Entity
@Table(name = "investment_payout_ledgers", indexes = {
        @Index(name = "idx_ipl_deal", columnList = "deal_id"),
        @Index(name = "idx_ipl_investor", columnList = "investor_user_id"),
        @Index(name = "idx_ipl_company", columnList = "casting_company_id")
})
public class InvestmentPayoutEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String payoutCode;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "casting_company_id")
    private Long castingCompanyId;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    @Column(name = "investor_user_id", nullable = false)
    private Long investorUserId;

    @Column(nullable = false, length = 60)
    private String revenueSource = "OTT_STREAMING"; // THEATRICAL, OTT_STREAMING, SATELLITE, MUSIC_RIGHTS, OTHER

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal grossCollectionInr = BigDecimal.ZERO;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal investorPayoutInr = BigDecimal.ZERO;

    private LocalDate payoutDate;

    @Column(nullable = false, length = 32)
    private String status = "PAID_OUT"; // RECORDED, PAID_OUT

    @Column(length = 120)
    private String referenceNote;

    private LocalDateTime createdAt;

    public InvestmentPayoutEntry() {}

    public Long getId() { return id; }
    public String getPayoutCode() { return payoutCode; }
    public void setPayoutCode(String payoutCode) { this.payoutCode = payoutCode; }
    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getInvestorUserId() { return investorUserId; }
    public void setInvestorUserId(Long investorUserId) { this.investorUserId = investorUserId; }
    public String getRevenueSource() { return revenueSource; }
    public void setRevenueSource(String revenueSource) { this.revenueSource = revenueSource; }
    public BigDecimal getGrossCollectionInr() { return grossCollectionInr; }
    public void setGrossCollectionInr(BigDecimal grossCollectionInr) { this.grossCollectionInr = grossCollectionInr; }
    public BigDecimal getInvestorPayoutInr() { return investorPayoutInr; }
    public void setInvestorPayoutInr(BigDecimal investorPayoutInr) { this.investorPayoutInr = investorPayoutInr; }
    public LocalDate getPayoutDate() { return payoutDate; }
    public void setPayoutDate(LocalDate payoutDate) { this.payoutDate = payoutDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReferenceNote() { return referenceNote; }
    public void setReferenceNote(String referenceNote) { this.referenceNote = referenceNote; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
