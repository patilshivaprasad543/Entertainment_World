package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "creator_brand_campaigns", indexes = {
        @Index(name = "idx_cbc_brand", columnList = "brand_id"),
        @Index(name = "idx_cbc_status", columnList = "status"),
        @Index(name = "idx_cbc_mode", columnList = "execution_mode")
})
public class CreatorBrandCampaign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "brand_name", length = 160)
    private String brandName;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 80)
    private String category;

    @Column(name = "cover_image_url", length = 500)
    private String coverImageUrl;

    @Column(name = "execution_mode", nullable = false, length = 32)
    private String executionMode = "CREATOR_SENDS_VIDEO"; // CREATOR_SENDS_VIDEO, ON_LOCATION_SHOOT, HYBRID, LIVE_EVENT, OTHERS

    @Column(name = "location_city", length = 120)
    private String locationCity;

    @Column(name = "exact_venue_address", length = 500)
    private String exactVenueAddress;

    @Column(name = "deliverables_json", columnDefinition = "TEXT")
    private String deliverablesJson = "[]";

    @Column(name = "guidelines_json", columnDefinition = "TEXT")
    private String guidelinesJson = "{}";

    @Column(name = "compensation_type", nullable = false, length = 24)
    private String compensationType = "FIXED_FEE"; // FIXED_FEE, BARTER, HYBRID

    @Column(name = "budget_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal budgetAmount = BigDecimal.ZERO;

    @Column(name = "is_negotiable", nullable = false)
    private boolean negotiable = true;

    private LocalDateTime deadline;

    @Column(nullable = false, length = 24)
    private String status = "OPEN"; // DRAFT, OPEN, IN_PROGRESS, COMPLETED, CLOSED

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
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getCoverImageUrl() { return coverImageUrl; }
    public void setCoverImageUrl(String coverImageUrl) { this.coverImageUrl = coverImageUrl; }
    public String getExecutionMode() { return executionMode; }
    public void setExecutionMode(String executionMode) { this.executionMode = executionMode; }
    public String getLocationCity() { return locationCity; }
    public void setLocationCity(String locationCity) { this.locationCity = locationCity; }
    public String getExactVenueAddress() { return exactVenueAddress; }
    public void setExactVenueAddress(String exactVenueAddress) { this.exactVenueAddress = exactVenueAddress; }
    public String getDeliverablesJson() { return deliverablesJson; }
    public void setDeliverablesJson(String deliverablesJson) { this.deliverablesJson = deliverablesJson; }
    public String getGuidelinesJson() { return guidelinesJson; }
    public void setGuidelinesJson(String guidelinesJson) { this.guidelinesJson = guidelinesJson; }
    public String getCompensationType() { return compensationType; }
    public void setCompensationType(String compensationType) { this.compensationType = compensationType; }
    public BigDecimal getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(BigDecimal budgetAmount) { this.budgetAmount = budgetAmount; }
    public boolean isNegotiable() { return negotiable; }
    public void setNegotiable(boolean negotiable) { this.negotiable = negotiable; }
    public LocalDateTime getDeadline() { return deadline; }
    public void setDeadline(LocalDateTime deadline) { this.deadline = deadline; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
