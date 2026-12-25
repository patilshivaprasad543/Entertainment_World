package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_sponsorship_briefs", indexes = {
        @Index(name = "idx_bph_sb_brand", columnList = "brand_id"),
        @Index(name = "idx_bph_sb_status", columnList = "status")
})
public class SponsorshipBrief {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(length = 200)
    private String brandName;

    @Column(nullable = false, length = 240)
    private String title;

    @Column(nullable = false, length = 200)
    private String productName;

    @Column(columnDefinition = "TEXT")
    private String targetFormats; // comma-separated: Feature Film,Web Series,Reality Show,Music Video

    @Column(length = 120)
    private String integrationType; // Hero Product Usage, Background Prop/Logo, Verbal Mention, Co-Branded Promotion

    @Column(length = 300)
    private String targetAudience;

    @Column(length = 300)
    private String targetLanguages;

    private LocalDate releaseFrom;
    private LocalDate releaseTo;

    @Column(precision = 15, scale = 2)
    private BigDecimal budgetMin = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    private BigDecimal budgetMax = BigDecimal.ZERO;

    @Column(length = 40)
    private String dealType = "CASH"; // CASH | BARTER | CASH_AND_BARTER

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean productShippingRequired = false;

    @Column(nullable = false, length = 30)
    private String status = "OPEN"; // OPEN | CLOSED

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
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getTargetFormats() { return targetFormats; }
    public void setTargetFormats(String targetFormats) { this.targetFormats = targetFormats; }
    public String getIntegrationType() { return integrationType; }
    public void setIntegrationType(String integrationType) { this.integrationType = integrationType; }
    public String getTargetAudience() { return targetAudience; }
    public void setTargetAudience(String targetAudience) { this.targetAudience = targetAudience; }
    public String getTargetLanguages() { return targetLanguages; }
    public void setTargetLanguages(String targetLanguages) { this.targetLanguages = targetLanguages; }
    public LocalDate getReleaseFrom() { return releaseFrom; }
    public void setReleaseFrom(LocalDate releaseFrom) { this.releaseFrom = releaseFrom; }
    public LocalDate getReleaseTo() { return releaseTo; }
    public void setReleaseTo(LocalDate releaseTo) { this.releaseTo = releaseTo; }
    public BigDecimal getBudgetMin() { return budgetMin; }
    public void setBudgetMin(BigDecimal budgetMin) { this.budgetMin = budgetMin; }
    public BigDecimal getBudgetMax() { return budgetMax; }
    public void setBudgetMax(BigDecimal budgetMax) { this.budgetMax = budgetMax; }
    public String getDealType() { return dealType; }
    public void setDealType(String dealType) { this.dealType = dealType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isProductShippingRequired() { return productShippingRequired; }
    public void setProductShippingRequired(boolean productShippingRequired) { this.productShippingRequired = productShippingRequired; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
