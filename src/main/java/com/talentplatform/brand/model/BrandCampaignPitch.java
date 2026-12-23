package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_campaign_pitches")
public class BrandCampaignPitch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long brandId;
    private Long campaignId;
    private String campaignTitle;
    private Long applicantUserId;
    private String applicantName;
    private String applicantEmail;
    private String applicantRole;
    private String portfolioUrl;
    private BigDecimal quoteInr = BigDecimal.ZERO;

    @Column(length = 2000)
    private String pitchMessage;

    private String status = "PENDING";
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getCampaignId() { return campaignId; }
    public void setCampaignId(Long campaignId) { this.campaignId = campaignId; }
    public String getCampaignTitle() { return campaignTitle; }
    public void setCampaignTitle(String campaignTitle) { this.campaignTitle = campaignTitle; }
    public Long getApplicantUserId() { return applicantUserId; }
    public void setApplicantUserId(Long applicantUserId) { this.applicantUserId = applicantUserId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public String getApplicantEmail() { return applicantEmail; }
    public void setApplicantEmail(String applicantEmail) { this.applicantEmail = applicantEmail; }
    public String getApplicantRole() { return applicantRole; }
    public void setApplicantRole(String applicantRole) { this.applicantRole = applicantRole; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }
    public BigDecimal getQuoteInr() { return quoteInr; }
    public void setQuoteInr(BigDecimal quoteInr) { this.quoteInr = quoteInr; }
    public BigDecimal getQuoteAmount() { return quoteInr; }
    public void setQuoteAmount(BigDecimal quoteAmount) { this.quoteInr = quoteAmount; }
    public String getPitchMessage() { return pitchMessage; }
    public void setPitchMessage(String pitchMessage) { this.pitchMessage = pitchMessage; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
