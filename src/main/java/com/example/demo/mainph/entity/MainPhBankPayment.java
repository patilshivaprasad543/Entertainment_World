package com.example.demo.mainph.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "mph_bank_payments", indexes = {
        @Index(name = "idx_mph_pay_deal", columnList = "deal_id")
})
public class MainPhBankPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "investor_user_id", nullable = false)
    private Long investorUserId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 120)
    private String bankReferenceUtr;

    private LocalDate paymentDate;

    @Column(length = 500)
    private String proofStorageKey; // stored in private storage, NOT public static

    @Column(length = 260)
    private String proofFileName;

    @Column(length = 120)
    private String proofContentType;

    @Column(nullable = false, length = 30)
    private String status = "SUBMITTED"; // SUBMITTED, VERIFIED, REJECTED

    @Column(length = 1000)
    private String adminNote;

    private LocalDateTime submittedAt = LocalDateTime.now();
    private LocalDateTime verifiedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }

    public Long getInvestorUserId() { return investorUserId; }
    public void setInvestorUserId(Long investorUserId) { this.investorUserId = investorUserId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getBankReferenceUtr() { return bankReferenceUtr; }
    public void setBankReferenceUtr(String bankReferenceUtr) { this.bankReferenceUtr = bankReferenceUtr; }

    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }

    public String getProofStorageKey() { return proofStorageKey; }
    public void setProofStorageKey(String proofStorageKey) { this.proofStorageKey = proofStorageKey; }

    public String getProofFileName() { return proofFileName; }
    public void setProofFileName(String proofFileName) { this.proofFileName = proofFileName; }

    public String getProofContentType() { return proofContentType; }
    public void setProofContentType(String proofContentType) { this.proofContentType = proofContentType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAdminNote() { return adminNote; }
    public void setAdminNote(String adminNote) { this.adminNote = adminNote; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
}
