package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_sponsorship_pitches", indexes = {
        @Index(name = "idx_bph_sp_brief", columnList = "brief_id"),
        @Index(name = "idx_bph_sp_brand", columnList = "brand_id"),
        @Index(name = "idx_bph_sp_ph", columnList = "production_house_id")
})
public class SponsorshipPitch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brief_id", nullable = false)
    private Long briefId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(length = 200)
    private String productionHouseName;

    @Column(name = "project_id")
    private Long projectId;

    @Column(length = 220)
    private String projectTitle;

    @Column(columnDefinition = "TEXT")
    private String integrationIdea;

    @Column(length = 120)
    private String screenTime;

    @Column(length = 240)
    private String releasePlan;

    @Column(length = 500)
    private String pitchDeckUrl;

    @Column(length = 80)
    private String sponsorshipTier = "In-Scene Placement";

    @Column(length = 40)
    private String dealType = "CASH"; // CASH | BARTER | CASH_AND_BARTER

    @Column(precision = 15, scale = 2)
    private BigDecimal quotedPrice = BigDecimal.ZERO;

    @Column(nullable = false, length = 30)
    private String status = "PENDING"; // PENDING | ACCEPTED | DECLINED

    private Long convertedDealId;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getBriefId() { return briefId; }
    public void setBriefId(Long briefId) { this.briefId = briefId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public String getProductionHouseName() { return productionHouseName; }
    public void setProductionHouseName(String productionHouseName) { this.productionHouseName = productionHouseName; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getProjectTitle() { return projectTitle; }
    public void setProjectTitle(String projectTitle) { this.projectTitle = projectTitle; }
    public String getIntegrationIdea() { return integrationIdea; }
    public void setIntegrationIdea(String integrationIdea) { this.integrationIdea = integrationIdea; }
    public String getScreenTime() { return screenTime; }
    public void setScreenTime(String screenTime) { this.screenTime = screenTime; }
    public String getReleasePlan() { return releasePlan; }
    public void setReleasePlan(String releasePlan) { this.releasePlan = releasePlan; }
    public String getPitchDeckUrl() { return pitchDeckUrl; }
    public void setPitchDeckUrl(String pitchDeckUrl) { this.pitchDeckUrl = pitchDeckUrl; }
    public String getSponsorshipTier() { return sponsorshipTier; }
    public void setSponsorshipTier(String sponsorshipTier) { this.sponsorshipTier = sponsorshipTier; }
    public String getDealType() { return dealType; }
    public void setDealType(String dealType) { this.dealType = dealType; }
    public BigDecimal getQuotedPrice() { return quotedPrice; }
    public void setQuotedPrice(BigDecimal quotedPrice) { this.quotedPrice = quotedPrice; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getConvertedDealId() { return convertedDealId; }
    public void setConvertedDealId(Long convertedDealId) { this.convertedDealId = convertedDealId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
