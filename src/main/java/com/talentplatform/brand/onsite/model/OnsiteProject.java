package com.talentplatform.brand.onsite.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "onsite_projects", indexes = {
        @Index(name = "idx_op_brand", columnList = "brand_id"),
        @Index(name = "idx_op_status", columnList = "status"),
        @Index(name = "idx_op_city", columnList = "shoot_city")
})
public class OnsiteProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(length = 200)
    private String brandName;

    @Column(nullable = false, length = 220)
    private String projectName;

    @Column(length = 220)
    private String brandProduct;

    @Column(length = 400)
    private String objective;

    @Column(columnDefinition = "TEXT")
    private String brief;

    @Column(length = 80)
    private String projectType = "ON_SITE"; // ON_SITE | REMOTE | HYBRID

    @Column(length = 80)
    private String collaborationCategory = "OTHER"; // PRODUCT_LAUNCH | PRODUCT_REVIEW | EVENT_APPEARANCE | BRAND_COMMERCIAL | GIVEAWAY_FESTIVE | BRAND_AMBASSADORSHIP | OTHER

    @Column(nullable = false)
    private boolean shippingRequired = false;

    private LocalDate draftDeadline;
    private LocalDate finalPostDate;

    @Column(columnDefinition = "TEXT")
    private String genderSlotsJson; // [{gender, requiredCount, hiredCount, budgetPerCreator}]

    @Column(name = "shoot_city", length = 120)
    private String shootCity;

    @Column(length = 500)
    private String venueAddress; // Hidden until influencer accepts!

    private LocalDate shootDate;
    private LocalDate shootEndDate;

    @Column(length = 80)
    private String timeSlot;

    @Column(length = 80)
    private String shootDuration;

    private Integer shootDays = 1;

    @Column(columnDefinition = "TEXT")
    private String platformsJson;

    @Column(columnDefinition = "TEXT")
    private String deliverablesJson;

    @Column(precision = 14, scale = 2)
    private BigDecimal budgetPerInfluencer = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2)
    private BigDecimal totalBudget = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean travelStayCovered = false;

    @Column(precision = 14, scale = 2)
    private BigDecimal travelAllowance = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean wardrobeMakeupProvided = false;

    @Column(length = 80)
    private String reportingTime;

    @Column(length = 160)
    private String contactPerson;

    @Column(length = 60)
    private String contactPhone;

    private LocalDate inviteDeadline;

    @Column(columnDefinition = "TEXT")
    private String categoriesJson;

    @Column(columnDefinition = "TEXT")
    private String genderRequirementJson;

    private Long followerMin;
    private Long followerMax;

    @Column(columnDefinition = "TEXT")
    private String languagesJson;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(columnDefinition = "TEXT")
    private String referenceLinksJson;

    @Column(length = 500)
    private String coverImageUrl;

    @Column(length = 500)
    private String brandLogoUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private OnsiteProjectStatus status = OnsiteProjectStatus.DRAFT;

    @Column(nullable = false)
    private boolean archived = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void touch() { this.updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getBrandProduct() { return brandProduct; }
    public void setBrandProduct(String brandProduct) { this.brandProduct = brandProduct; }
    public String getObjective() { return objective; }
    public void setObjective(String objective) { this.objective = objective; }
    public String getBrief() { return brief; }
    public void setBrief(String brief) { this.brief = brief; }
    public String getProjectType() { return projectType; }
    public void setProjectType(String projectType) { this.projectType = projectType; }
    public String getCollaborationCategory() { return collaborationCategory; }
    public void setCollaborationCategory(String collaborationCategory) { this.collaborationCategory = collaborationCategory; }
    public boolean isShippingRequired() { return shippingRequired; }
    public void setShippingRequired(boolean shippingRequired) { this.shippingRequired = shippingRequired; }
    public LocalDate getDraftDeadline() { return draftDeadline; }
    public void setDraftDeadline(LocalDate draftDeadline) { this.draftDeadline = draftDeadline; }
    public LocalDate getFinalPostDate() { return finalPostDate; }
    public void setFinalPostDate(LocalDate finalPostDate) { this.finalPostDate = finalPostDate; }
    public String getGenderSlotsJson() { return genderSlotsJson; }
    public void setGenderSlotsJson(String genderSlotsJson) { this.genderSlotsJson = genderSlotsJson; }
    public String getShootCity() { return shootCity; }
    public void setShootCity(String shootCity) { this.shootCity = shootCity; }
    public String getVenueAddress() { return venueAddress; }
    public void setVenueAddress(String venueAddress) { this.venueAddress = venueAddress; }
    public LocalDate getShootDate() { return shootDate; }
    public void setShootDate(LocalDate shootDate) { this.shootDate = shootDate; }
    public LocalDate getShootEndDate() { return shootEndDate; }
    public void setShootEndDate(LocalDate shootEndDate) { this.shootEndDate = shootEndDate; }
    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }
    public String getShootDuration() { return shootDuration; }
    public void setShootDuration(String shootDuration) { this.shootDuration = shootDuration; }
    public Integer getShootDays() { return shootDays; }
    public void setShootDays(Integer shootDays) { this.shootDays = shootDays; }
    public String getPlatformsJson() { return platformsJson; }
    public void setPlatformsJson(String platformsJson) { this.platformsJson = platformsJson; }
    public String getDeliverablesJson() { return deliverablesJson; }
    public void setDeliverablesJson(String deliverablesJson) { this.deliverablesJson = deliverablesJson; }
    public BigDecimal getBudgetPerInfluencer() { return budgetPerInfluencer; }
    public void setBudgetPerInfluencer(BigDecimal budgetPerInfluencer) { this.budgetPerInfluencer = budgetPerInfluencer; }
    public BigDecimal getTotalBudget() { return totalBudget; }
    public void setTotalBudget(BigDecimal totalBudget) { this.totalBudget = totalBudget; }
    public boolean isTravelStayCovered() { return travelStayCovered; }
    public void setTravelStayCovered(boolean travelStayCovered) { this.travelStayCovered = travelStayCovered; }
    public BigDecimal getTravelAllowance() { return travelAllowance; }
    public void setTravelAllowance(BigDecimal travelAllowance) { this.travelAllowance = travelAllowance; }
    public boolean isWardrobeMakeupProvided() { return wardrobeMakeupProvided; }
    public void setWardrobeMakeupProvided(boolean wardrobeMakeupProvided) { this.wardrobeMakeupProvided = wardrobeMakeupProvided; }
    public String getReportingTime() { return reportingTime; }
    public void setReportingTime(String reportingTime) { this.reportingTime = reportingTime; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public LocalDate getInviteDeadline() { return inviteDeadline; }
    public void setInviteDeadline(LocalDate inviteDeadline) { this.inviteDeadline = inviteDeadline; }
    public String getCategoriesJson() { return categoriesJson; }
    public void setCategoriesJson(String categoriesJson) { this.categoriesJson = categoriesJson; }
    public String getGenderRequirementJson() { return genderRequirementJson; }
    public void setGenderRequirementJson(String genderRequirementJson) { this.genderRequirementJson = genderRequirementJson; }
    public Long getFollowerMin() { return followerMin; }
    public void setFollowerMin(Long followerMin) { this.followerMin = followerMin; }
    public Long getFollowerMax() { return followerMax; }
    public void setFollowerMax(Long followerMax) { this.followerMax = followerMax; }
    public String getLanguagesJson() { return languagesJson; }
    public void setLanguagesJson(String languagesJson) { this.languagesJson = languagesJson; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getReferenceLinksJson() { return referenceLinksJson; }
    public void setReferenceLinksJson(String referenceLinksJson) { this.referenceLinksJson = referenceLinksJson; }
    public String getCoverImageUrl() { return coverImageUrl; }
    public void setCoverImageUrl(String coverImageUrl) { this.coverImageUrl = coverImageUrl; }
    public String getBrandLogoUrl() { return brandLogoUrl; }
    public void setBrandLogoUrl(String brandLogoUrl) { this.brandLogoUrl = brandLogoUrl; }
    public OnsiteProjectStatus getStatus() { return status; }
    public void setStatus(OnsiteProjectStatus status) { this.status = status; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
