package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "investment_transactions", indexes = {
        @Index(name = "idx_itx_request", columnList = "request_id"),
        @Index(name = "idx_itx_deal", columnList = "deal_id"),
        @Index(name = "idx_itx_investor", columnList = "investor_user_id")
})
public class InvestmentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id")
    private Long requestId;

    @Column(name = "deal_id")
    private Long dealId;

    @Column(name = "investor_user_id", nullable = false)
    private Long investorUserId;

    @Column(name = "casting_company_id")
    private Long castingCompanyId;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "remitter_bank_account_last4", nullable = false, length = 8)
    private String remitterBankAccountLast4;

    @Column(name = "remitter_ifsc", nullable = false, length = 20)
    private String remitterIfsc;

    @Column(name = "transaction_reference_utr", nullable = false, length = 100)
    private String transactionReferenceUtr;

    @Column(name = "amount_paid", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(name = "bank_receipt_url", length = 500)
    private String bankReceiptUrl;

    @Column(nullable = false, length = 32)
    private String status = "SUBMITTED"; // SUBMITTED, CONFIRMED, REJECTED, REFUNDED

    @Column(name = "refund_utr_number", length = 100)
    private String refundUtrNumber;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public InvestmentTransaction() {}

    public Long getId() { return id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }
    public Long getInvestorUserId() { return investorUserId; }
    public void setInvestorUserId(Long investorUserId) { this.investorUserId = investorUserId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getRemitterBankAccountLast4() { return remitterBankAccountLast4; }
    public void setRemitterBankAccountLast4(String remitterBankAccountLast4) { this.remitterBankAccountLast4 = remitterBankAccountLast4; }
    public String getRemitterIfsc() { return remitterIfsc; }
    public void setRemitterIfsc(String remitterIfsc) { this.remitterIfsc = remitterIfsc; }
    public String getTransactionReferenceUtr() { return transactionReferenceUtr; }
    public void setTransactionReferenceUtr(String transactionReferenceUtr) { this.transactionReferenceUtr = transactionReferenceUtr; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public void setAmountPaid(BigDecimal amountPaid) { this.amountPaid = amountPaid; }
    public String getBankReceiptUrl() { return bankReceiptUrl; }
    public void setBankReceiptUrl(String bankReceiptUrl) { this.bankReceiptUrl = bankReceiptUrl; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRefundUtrNumber() { return refundUtrNumber; }
    public void setRefundUtrNumber(String refundUtrNumber) { this.refundUtrNumber = refundUtrNumber; }
    public LocalDateTime getRefundedAt() { return refundedAt; }
    public void setRefundedAt(LocalDateTime refundedAt) { this.refundedAt = refundedAt; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
