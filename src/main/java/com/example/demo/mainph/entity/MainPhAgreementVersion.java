package com.example.demo.mainph.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "mph_agreement_versions", indexes = {
        @Index(name = "idx_mph_agr_deal", columnList = "deal_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_mph_agr_deal_ver", columnNames = {"deal_id", "version_number"})
})
public class MainPhAgreementVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String contentBody;

    // Structured key economic fields captured per version
    @Column(precision = 18, scale = 2)
    private BigDecimal movieBudget;

    @Column(precision = 18, scale = 2)
    private BigDecimal investmentAmount;

    @Column(precision = 6, scale = 2)
    private BigDecimal investorPoolPercent;

    @Column(length = 300)
    private String paymentDates;

    @Column(length = 64, nullable = false)
    private String sha256Hash;

    @Column(nullable = false)
    private boolean adminApproved = false;

    @Column(nullable = false)
    private boolean investorApproved = false;

    private LocalDateTime adminApprovedAt;
    private LocalDateTime investorApprovedAt;

    @Column(nullable = false)
    private boolean signed = false;

    private LocalDateTime signedAt;

    @Column(length = 160)
    private String createdBy;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }

    public int getVersionNumber() { return versionNumber; }
    public void setVersionNumber(int versionNumber) { this.versionNumber = versionNumber; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContentBody() { return contentBody; }
    public void setContentBody(String contentBody) { this.contentBody = contentBody; }

    public BigDecimal getMovieBudget() { return movieBudget; }
    public void setMovieBudget(BigDecimal movieBudget) { this.movieBudget = movieBudget; }

    public BigDecimal getInvestmentAmount() { return investmentAmount; }
    public void setInvestmentAmount(BigDecimal investmentAmount) { this.investmentAmount = investmentAmount; }

    public BigDecimal getInvestorPoolPercent() { return investorPoolPercent; }
    public void setInvestorPoolPercent(BigDecimal investorPoolPercent) { this.investorPoolPercent = investorPoolPercent; }

    public String getPaymentDates() { return paymentDates; }
    public void setPaymentDates(String paymentDates) { this.paymentDates = paymentDates; }

    public String getSha256Hash() { return sha256Hash; }
    public void setSha256Hash(String sha256Hash) { this.sha256Hash = sha256Hash; }

    public boolean isAdminApproved() { return adminApproved; }
    public void setAdminApproved(boolean adminApproved) { this.adminApproved = adminApproved; }

    public boolean isInvestorApproved() { return investorApproved; }
    public void setInvestorApproved(boolean investorApproved) { this.investorApproved = investorApproved; }

    public LocalDateTime getAdminApprovedAt() { return adminApprovedAt; }
    public void setAdminApprovedAt(LocalDateTime adminApprovedAt) { this.adminApprovedAt = adminApprovedAt; }

    public LocalDateTime getInvestorApprovedAt() { return investorApprovedAt; }
    public void setInvestorApprovedAt(LocalDateTime investorApprovedAt) { this.investorApprovedAt = investorApprovedAt; }

    public boolean isSigned() { return signed; }
    public void setSigned(boolean signed) { this.signed = signed; }

    public LocalDateTime getSignedAt() { return signedAt; }
    public void setSignedAt(LocalDateTime signedAt) { this.signedAt = signedAt; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
