package com.example.demo.mainph.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "mph_payouts", indexes = {
        @Index(name = "idx_mph_payout_deal", columnList = "deal_id")
})
public class MainPhPayout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "investor_user_id", nullable = false)
    private Long investorUserId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal budgetSnapshot;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal investmentSnapshot;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal investorPoolPercentSnapshot;

    @Column(nullable = false, precision = 18, scale = 12)
    private BigDecimal contributionRatio;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal totalReceipts;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal totalDeductions;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal netProfitOrLoss;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal payoutAmount;

    @Column(nullable = false, length = 16)
    private String outcome; // PROFIT, LOSS, BREAK_EVEN

    @Column(length = 120)
    private String bankReferenceUtr;

    private LocalDate payoutDate;

    @Column(nullable = false, length = 30)
    private String status = "RECORDED"; // RECORDED, CONFIRMED

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private LocalDateTime recordedAt = LocalDateTime.now();

    private LocalDateTime confirmedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }

    public Long getInvestorUserId() { return investorUserId; }
    public void setInvestorUserId(Long investorUserId) { this.investorUserId = investorUserId; }

    public BigDecimal getBudgetSnapshot() { return budgetSnapshot; }
    public void setBudgetSnapshot(BigDecimal budgetSnapshot) { this.budgetSnapshot = budgetSnapshot; }

    public BigDecimal getInvestmentSnapshot() { return investmentSnapshot; }
    public void setInvestmentSnapshot(BigDecimal investmentSnapshot) { this.investmentSnapshot = investmentSnapshot; }

    public BigDecimal getInvestorPoolPercentSnapshot() { return investorPoolPercentSnapshot; }
    public void setInvestorPoolPercentSnapshot(BigDecimal investorPoolPercentSnapshot) { this.investorPoolPercentSnapshot = investorPoolPercentSnapshot; }

    public BigDecimal getContributionRatio() { return contributionRatio; }
    public void setContributionRatio(BigDecimal contributionRatio) { this.contributionRatio = contributionRatio; }

    public BigDecimal getTotalReceipts() { return totalReceipts; }
    public void setTotalReceipts(BigDecimal totalReceipts) { this.totalReceipts = totalReceipts; }

    public BigDecimal getTotalDeductions() { return totalDeductions; }
    public void setTotalDeductions(BigDecimal totalDeductions) { this.totalDeductions = totalDeductions; }

    public BigDecimal getNetProfitOrLoss() { return netProfitOrLoss; }
    public void setNetProfitOrLoss(BigDecimal netProfitOrLoss) { this.netProfitOrLoss = netProfitOrLoss; }

    public BigDecimal getPayoutAmount() { return payoutAmount; }
    public void setPayoutAmount(BigDecimal payoutAmount) { this.payoutAmount = payoutAmount; }

    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }

    public String getBankReferenceUtr() { return bankReferenceUtr; }
    public void setBankReferenceUtr(String bankReferenceUtr) { this.bankReferenceUtr = bankReferenceUtr; }

    public LocalDate getPayoutDate() { return payoutDate; }
    public void setPayoutDate(LocalDate payoutDate) { this.payoutDate = payoutDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }

    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
}
