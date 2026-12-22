package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "promotion_campaigns")
public class PromotionCampaign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String campaignCode;

    @Column(nullable = false)
    private Long castingCompanyId;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    private Long projectId;

    @Column(nullable = false, length = 200)
    private String movieTitle;

    @Column(length = 500)
    private String posterOrMediaKitUrl;

    private LocalDate releaseOrAuditionDate;

    private LocalDate contractExpiryDate;

    @Column(nullable = false, length = 80)
    private String deliverableType = "Instagram Reel"; // Instagram Reel, YouTube Short, Trailer Reaction, Story Shoutout, Event Appearance

    @Column(length = 80)
    private String targetLanguage;

    @Column(length = 120)
    private String targetRegion;

    @Column(nullable = false, length = 40)
    private String offerType = "FIXED_PAID"; // FIXED_PAID, BARTER_PREMIERE, PAID_AFFILIATE

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal budgetPerInfluencer = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String guidelines;

    @Column(columnDefinition = "TEXT")
    private String talkingPoints;

    @Column(length = 500)
    private String mandatoryHashtags;

    @Column(nullable = false, length = 24)
    private String status = "ACTIVE"; // ACTIVE, PAUSED, COMPLETED

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public PromotionCampaign() {}

    public Long getId() { return id; }
    public String getCampaignCode() { return campaignCode; }
    public void setCampaignCode(String campaignCode) { this.campaignCode = campaignCode; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getMovieTitle() { return movieTitle; }
    public void setMovieTitle(String movieTitle) { this.movieTitle = movieTitle; }
    public String getPosterOrMediaKitUrl() { return posterOrMediaKitUrl; }
    public void setPosterOrMediaKitUrl(String posterOrMediaKitUrl) { this.posterOrMediaKitUrl = posterOrMediaKitUrl; }
    public LocalDate getReleaseOrAuditionDate() { return releaseOrAuditionDate; }
    public void setReleaseOrAuditionDate(LocalDate releaseOrAuditionDate) { this.releaseOrAuditionDate = releaseOrAuditionDate; }
    public String getDeliverableType() { return deliverableType; }
    public void setDeliverableType(String deliverableType) { this.deliverableType = deliverableType; }
    public String getTargetLanguage() { return targetLanguage; }
    public void setTargetLanguage(String targetLanguage) { this.targetLanguage = targetLanguage; }
    public String getTargetRegion() { return targetRegion; }
    public void setTargetRegion(String targetRegion) { this.targetRegion = targetRegion; }
    public String getOfferType() { return offerType; }
    public void setOfferType(String offerType) { this.offerType = offerType; }
    public BigDecimal getBudgetPerInfluencer() { return budgetPerInfluencer; }
    public void setBudgetPerInfluencer(BigDecimal budgetPerInfluencer) { this.budgetPerInfluencer = budgetPerInfluencer; }
    public String getGuidelines() { return guidelines; }
    public void setGuidelines(String guidelines) { this.guidelines = guidelines; }
    public String getTalkingPoints() { return talkingPoints; }
    public void setTalkingPoints(String talkingPoints) { this.talkingPoints = talkingPoints; }
    public String getMandatoryHashtags() { return mandatoryHashtags; }
    public void setMandatoryHashtags(String mandatoryHashtags) { this.mandatoryHashtags = mandatoryHashtags; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDate getContractExpiryDate() { return contractExpiryDate; }
    public void setContractExpiryDate(LocalDate contractExpiryDate) { this.contractExpiryDate = contractExpiryDate; }
}
