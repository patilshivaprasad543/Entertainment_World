package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "creator_campaign_applications",
        uniqueConstraints = @UniqueConstraint(name = "uk_cca_campaign_creator", columnNames = {"campaign_id", "creator_id"}),
        indexes = {
                @Index(name = "idx_cca_campaign", columnList = "campaign_id"),
                @Index(name = "idx_cca_creator", columnList = "creator_id"),
                @Index(name = "idx_cca_status", columnList = "status")
        })
public class CreatorCampaignApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    @Column(name = "creator_name", length = 160)
    private String creatorName;

    @Column(name = "pitch_message", columnDefinition = "TEXT")
    private String pitchMessage;

    @Column(name = "proposed_rate", nullable = false, precision = 12, scale = 2)
    private BigDecimal proposedRate = BigDecimal.ZERO;

    @Column(name = "gst_applicable", nullable = false)
    private boolean gstApplicable = false;

    @Column(name = "gst_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal gstAmount = BigDecimal.ZERO;

    @Column(name = "total_payable", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPayable = BigDecimal.ZERO;

    @Column(name = "portfolio_links_json", columnDefinition = "TEXT")
    private String portfolioLinksJson = "[]";

    @Column(nullable = false, length = 24)
    private String status = "APPLIED"; // APPLIED, SHORTLISTED, NEGOTIATING, ACCEPTED, REJECTED

    @Column(name = "brand_feedback_note", columnDefinition = "TEXT")
    private String brandFeedbackNote;

    @Column(name = "agreement_signed_at")
    private LocalDateTime agreementSignedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCampaignId() { return campaignId; }
    public void setCampaignId(Long campaignId) { this.campaignId = campaignId; }
    public Long getCreatorId() { return creatorId; }
    public void setCreatorId(Long creatorId) { this.creatorId = creatorId; }
    public String getCreatorName() { return creatorName; }
    public void setCreatorName(String creatorName) { this.creatorName = creatorName; }
    public String getPitchMessage() { return pitchMessage; }
    public void setPitchMessage(String pitchMessage) { this.pitchMessage = pitchMessage; }
    public BigDecimal getProposedRate() { return proposedRate; }
    public void setProposedRate(BigDecimal proposedRate) { this.proposedRate = proposedRate; }
    public boolean isGstApplicable() { return gstApplicable; }
    public void setGstApplicable(boolean gstApplicable) { this.gstApplicable = gstApplicable; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public BigDecimal getTotalPayable() { return totalPayable; }
    public void setTotalPayable(BigDecimal totalPayable) { this.totalPayable = totalPayable; }
    public String getPortfolioLinksJson() { return portfolioLinksJson; }
    public void setPortfolioLinksJson(String portfolioLinksJson) { this.portfolioLinksJson = portfolioLinksJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBrandFeedbackNote() { return brandFeedbackNote; }
    public void setBrandFeedbackNote(String brandFeedbackNote) { this.brandFeedbackNote = brandFeedbackNote; }
    public LocalDateTime getAgreementSignedAt() { return agreementSignedAt; }
    public void setAgreementSignedAt(LocalDateTime agreementSignedAt) { this.agreementSignedAt = agreementSignedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
