package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_pitches", indexes = {
        @Index(name = "idx_bph_pitch_brand", columnList = "brand_id"),
        @Index(name = "idx_bph_pitch_ph", columnList = "production_house_id")
})
public class BphPitch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(length = 200)
    private String brandName;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(length = 200)
    private String productionHouseName;

    @Column(nullable = false, length = 220)
    private String productName;

    @Column(length = 1200)
    private String keyMessage;

    @Column(length = 600)
    private String targetAudience;

    @Column(columnDefinition = "TEXT")
    private String platformsJson;

    @Column(columnDefinition = "TEXT")
    private String deliverablesJson;

    @Column(precision = 14, scale = 2)
    private BigDecimal proposedBudget;

    @Column(length = 120)
    private String city;

    private LocalDate targetDeadline;

    @Column(length = 200)
    private String timeline;

    @Column(columnDefinition = "TEXT")
    private String conceptDescription;

    @Column(columnDefinition = "TEXT")
    private String pastWorkLinksJson;

    private Integer revisionsIncluded = 2;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(precision = 14, scale = 2)
    private BigDecimal counterOfferBudget;

    @Column(length = 1000)
    private String counterOfferNotes;

    @Column(nullable = false, length = 30)
    private String status = "SUBMITTED"; // SUBMITTED | COUNTER_OFFERED | ACCEPTED | DECLINED

    private Long convertedRequestId;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public String getProductionHouseName() { return productionHouseName; }
    public void setProductionHouseName(String productionHouseName) { this.productionHouseName = productionHouseName; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getKeyMessage() { return keyMessage; }
    public void setKeyMessage(String keyMessage) { this.keyMessage = keyMessage; }
    public String getTargetAudience() { return targetAudience; }
    public void setTargetAudience(String targetAudience) { this.targetAudience = targetAudience; }
    public String getPlatformsJson() { return platformsJson; }
    public void setPlatformsJson(String platformsJson) { this.platformsJson = platformsJson; }
    public String getDeliverablesJson() { return deliverablesJson; }
    public void setDeliverablesJson(String deliverablesJson) { this.deliverablesJson = deliverablesJson; }
    public BigDecimal getProposedBudget() { return proposedBudget; }
    public void setProposedBudget(BigDecimal proposedBudget) { this.proposedBudget = proposedBudget; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public LocalDate getTargetDeadline() { return targetDeadline; }
    public void setTargetDeadline(LocalDate targetDeadline) { this.targetDeadline = targetDeadline; }
    public String getTimeline() { return timeline; }
    public void setTimeline(String timeline) { this.timeline = timeline; }
    public String getConceptDescription() { return conceptDescription; }
    public void setConceptDescription(String conceptDescription) { this.conceptDescription = conceptDescription; }
    public String getPastWorkLinksJson() { return pastWorkLinksJson; }
    public void setPastWorkLinksJson(String pastWorkLinksJson) { this.pastWorkLinksJson = pastWorkLinksJson; }
    public Integer getRevisionsIncluded() { return revisionsIncluded; }
    public void setRevisionsIncluded(Integer revisionsIncluded) { this.revisionsIncluded = revisionsIncluded; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public BigDecimal getCounterOfferBudget() { return counterOfferBudget; }
    public void setCounterOfferBudget(BigDecimal counterOfferBudget) { this.counterOfferBudget = counterOfferBudget; }
    public String getCounterOfferNotes() { return counterOfferNotes; }
    public void setCounterOfferNotes(String counterOfferNotes) { this.counterOfferNotes = counterOfferNotes; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getConvertedRequestId() { return convertedRequestId; }
    public void setConvertedRequestId(Long convertedRequestId) { this.convertedRequestId = convertedRequestId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
