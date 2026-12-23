package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_promotion_requests", indexes = {
        @Index(name = "idx_bph_req_brand", columnList = "brand_id"),
        @Index(name = "idx_bph_req_ph", columnList = "accepted_production_house_id"),
        @Index(name = "idx_bph_req_status", columnList = "status"),
        @Index(name = "idx_bph_req_city", columnList = "city")
})
public class BphPromotionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(length = 200)
    private String brandName;

    @Column(name = "accepted_production_house_id")
    private Long acceptedProductionHouseId;

    @Column(length = 200)
    private String acceptedProductionHouseName;

    private Long acceptedProposalId;

    private Long sourcePitchId;

    @Column(nullable = false, length = 30)
    private String initiatedBy = "BRAND"; // BRAND | PRODUCTION_HOUSE

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private BphRequestStatus status = BphRequestStatus.DRAFT;

    @Column(nullable = false, length = 220)
    private String productName;

    @Column(columnDefinition = "TEXT")
    private String productImagesJson;

    @Column(length = 1200)
    private String keyMessage;

    @Column(length = 600)
    private String targetAudience;

    @Column(columnDefinition = "TEXT")
    private String platformsJson;

    @Column(precision = 14, scale = 2)
    private BigDecimal budgetMin;

    @Column(precision = 14, scale = 2)
    private BigDecimal budgetMax;

    @Column(length = 120)
    private String budgetRangeLabel;

    private LocalDate deadline;

    @Column(columnDefinition = "TEXT")
    private String deliverablesJson;

    @Column(columnDefinition = "TEXT")
    private String referenceLinksJson;

    @Column(length = 120)
    private String city;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false)
    private boolean marketplacePublished = false;

    @Column(precision = 14, scale = 2)
    private BigDecimal agreedAmount;

    @Column(nullable = false)
    private boolean agreementAcceptedByBrand = false;

    @Column(nullable = false)
    private boolean agreementAcceptedByPh = false;

    private LocalDateTime agreementSignedAt;
    private LocalDateTime advancePaidAt;
    private LocalDateTime completedAt;

    @Column(length = 600)
    private String disputeReason;

    @Column(length = 600)
    private String cancelReason;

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
    public Long getAcceptedProductionHouseId() { return acceptedProductionHouseId; }
    public void setAcceptedProductionHouseId(Long acceptedProductionHouseId) { this.acceptedProductionHouseId = acceptedProductionHouseId; }
    public String getAcceptedProductionHouseName() { return acceptedProductionHouseName; }
    public void setAcceptedProductionHouseName(String acceptedProductionHouseName) { this.acceptedProductionHouseName = acceptedProductionHouseName; }
    public Long getAcceptedProposalId() { return acceptedProposalId; }
    public void setAcceptedProposalId(Long acceptedProposalId) { this.acceptedProposalId = acceptedProposalId; }
    public Long getSourcePitchId() { return sourcePitchId; }
    public void setSourcePitchId(Long sourcePitchId) { this.sourcePitchId = sourcePitchId; }
    public String getInitiatedBy() { return initiatedBy; }
    public void setInitiatedBy(String initiatedBy) { this.initiatedBy = initiatedBy; }
    public BphRequestStatus getStatus() { return status; }
    public void setStatus(BphRequestStatus status) { this.status = status; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getProductImagesJson() { return productImagesJson; }
    public void setProductImagesJson(String productImagesJson) { this.productImagesJson = productImagesJson; }
    public String getKeyMessage() { return keyMessage; }
    public void setKeyMessage(String keyMessage) { this.keyMessage = keyMessage; }
    public String getTargetAudience() { return targetAudience; }
    public void setTargetAudience(String targetAudience) { this.targetAudience = targetAudience; }
    public String getPlatformsJson() { return platformsJson; }
    public void setPlatformsJson(String platformsJson) { this.platformsJson = platformsJson; }
    public BigDecimal getBudgetMin() { return budgetMin; }
    public void setBudgetMin(BigDecimal budgetMin) { this.budgetMin = budgetMin; }
    public BigDecimal getBudgetMax() { return budgetMax; }
    public void setBudgetMax(BigDecimal budgetMax) { this.budgetMax = budgetMax; }
    public String getBudgetRangeLabel() { return budgetRangeLabel; }
    public void setBudgetRangeLabel(String budgetRangeLabel) { this.budgetRangeLabel = budgetRangeLabel; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
    public String getDeliverablesJson() { return deliverablesJson; }
    public void setDeliverablesJson(String deliverablesJson) { this.deliverablesJson = deliverablesJson; }
    public String getReferenceLinksJson() { return referenceLinksJson; }
    public void setReferenceLinksJson(String referenceLinksJson) { this.referenceLinksJson = referenceLinksJson; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public boolean isMarketplacePublished() { return marketplacePublished; }
    public void setMarketplacePublished(boolean marketplacePublished) { this.marketplacePublished = marketplacePublished; }
    public BigDecimal getAgreedAmount() { return agreedAmount; }
    public void setAgreedAmount(BigDecimal agreedAmount) { this.agreedAmount = agreedAmount; }
    public boolean isAgreementAcceptedByBrand() { return agreementAcceptedByBrand; }
    public void setAgreementAcceptedByBrand(boolean agreementAcceptedByBrand) { this.agreementAcceptedByBrand = agreementAcceptedByBrand; }
    public boolean isAgreementAcceptedByPh() { return agreementAcceptedByPh; }
    public void setAgreementAcceptedByPh(boolean agreementAcceptedByPh) { this.agreementAcceptedByPh = agreementAcceptedByPh; }
    public LocalDateTime getAgreementSignedAt() { return agreementSignedAt; }
    public void setAgreementSignedAt(LocalDateTime agreementSignedAt) { this.agreementSignedAt = agreementSignedAt; }
    public LocalDateTime getAdvancePaidAt() { return advancePaidAt; }
    public void setAdvancePaidAt(LocalDateTime advancePaidAt) { this.advancePaidAt = advancePaidAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getDisputeReason() { return disputeReason; }
    public void setDisputeReason(String disputeReason) { this.disputeReason = disputeReason; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
