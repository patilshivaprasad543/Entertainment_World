package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "campaigns")
public class Campaign {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long brandId;
    private String title;
    private String shootType;
    private String shootCity;
    private String location;
    private String startDate;
    private String endDate;
    private String moodBoardUrl;
    private String deliverables;
    private String professionalTypes;
    private String contractDuration;
    @Column(length = 2000)
    private String applicationInstructions;
    private String usageRightsDuration;
    private boolean productShippingRequired;
    private String courierTrackingId;
    private BigDecimal budgetPerTalent = BigDecimal.ZERO;
    @Column(length = 4000)
    private String brief;
    
    // Status workflow: DRAFT, IN_REVIEW, CHANGES_REQUESTED, APPROVED, LIVE, COMPLETED_PAID (legacy: ACCEPTING_APPLICATIONS, etc.)
    private String status = "DRAFT";

    @Column(length = 2000)
    private String reviewNotes;
    private Long lastReviewedByUserId;
    private Long approvedByUserId;
    private LocalDateTime approvedAt;
    private Long publishedByUserId;
    private LocalDateTime publishedAt;
    private LocalDateTime paidAt;
    
    // Call sheet and location pin for workspace execution
    @Column(length = 4000)
    private String callSheetNotes;
    private String locationPinUrl;
    
    // Consolidated Escrow fields
    private boolean isEscrowFunded = false;
    private boolean disputeFrozen = false;

    @Column(columnDefinition = "TEXT")
    private String backgroundImageUrl;

    @Column(columnDefinition = "TEXT")
    private String backgroundAttachment = "scroll";

    @Column(columnDefinition = "TEXT")
    private String overlayDarkness = "dark85";

    @Column(length = 24)
    private String backgroundType = "gradient";

    @Column(columnDefinition = "TEXT")
    private String backgroundValue;

    private Integer overlayOpacity = 55;

    @Column(length = 32)
    private String layoutTemplate = "editorial";

    @Column(length = 16)
    private String textTheme = "auto";

    @Column(length = 32)
    private String backgroundPosition = "center";

    private Integer backgroundZoom = 100;

    @Column(columnDefinition = "TEXT")
    private String executionMode;

    @Column(columnDefinition = "TEXT")
    private String executionModeCustom;

    private boolean includeLocationPin = false;
    private boolean requireVideoSubmission = false;

    @Column(columnDefinition = "TEXT")
    private String videoAspectRatio;

    @Column(columnDefinition = "TEXT")
    private String videoMaxDuration;

    @Column(columnDefinition = "TEXT")
    private String videoScriptBrief;
    private BigDecimal totalTalentFees = BigDecimal.ZERO;
    private BigDecimal platformFee = BigDecimal.ZERO;
    private BigDecimal gstAmount = BigDecimal.ZERO;
    private BigDecimal totalEscrowAmount = BigDecimal.ZERO;
    
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getShootType() { return shootType; }
    public void setShootType(String shootType) { this.shootType = shootType; }
    public String getShootCity() { return shootCity; }
    public void setShootCity(String shootCity) { this.shootCity = shootCity; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
    public String getMoodBoardUrl() { return moodBoardUrl; }
    public void setMoodBoardUrl(String moodBoardUrl) { this.moodBoardUrl = moodBoardUrl; }
    public String getDeliverables() { return deliverables; }
    public void setDeliverables(String deliverables) { this.deliverables = deliverables; }
    public String getProfessionalTypes() { return professionalTypes; }
    public void setProfessionalTypes(String professionalTypes) { this.professionalTypes = professionalTypes; }
    public String getContractDuration() { return contractDuration; }
    public void setContractDuration(String contractDuration) { this.contractDuration = contractDuration; }
    public String getApplicationInstructions() { return applicationInstructions; }
    public void setApplicationInstructions(String applicationInstructions) { this.applicationInstructions = applicationInstructions; }
    public String getUsageRightsDuration() { return usageRightsDuration; }
    public void setUsageRightsDuration(String usageRightsDuration) { this.usageRightsDuration = usageRightsDuration; }
    public boolean isProductShippingRequired() { return productShippingRequired; }
    public void setProductShippingRequired(boolean productShippingRequired) { this.productShippingRequired = productShippingRequired; }
    public String getCourierTrackingId() { return courierTrackingId; }
    public void setCourierTrackingId(String courierTrackingId) { this.courierTrackingId = courierTrackingId; }
    public BigDecimal getBudgetPerTalent() { return budgetPerTalent; }
    public void setBudgetPerTalent(BigDecimal budgetPerTalent) { this.budgetPerTalent = budgetPerTalent; }
    public String getBrief() { return brief; }
    public void setBrief(String brief) { this.brief = brief; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCallSheetNotes() { return callSheetNotes; }
    public void setCallSheetNotes(String callSheetNotes) { this.callSheetNotes = callSheetNotes; }
    public String getLocationPinUrl() { return locationPinUrl; }
    public void setLocationPinUrl(String locationPinUrl) { this.locationPinUrl = locationPinUrl; }
    public boolean isEscrowFunded() { return isEscrowFunded; }
    public void setEscrowFunded(boolean escrowFunded) { isEscrowFunded = escrowFunded; }
    public boolean isDisputeFrozen() { return disputeFrozen; }
    public void setDisputeFrozen(boolean disputeFrozen) { this.disputeFrozen = disputeFrozen; }

    public String getBackgroundImageUrl() { return backgroundImageUrl; }
    public void setBackgroundImageUrl(String backgroundImageUrl) { this.backgroundImageUrl = backgroundImageUrl; }

    public String getBackgroundAttachment() { return backgroundAttachment; }
    public void setBackgroundAttachment(String backgroundAttachment) { this.backgroundAttachment = backgroundAttachment; }

    public String getOverlayDarkness() { return overlayDarkness; }
    public void setOverlayDarkness(String overlayDarkness) { this.overlayDarkness = overlayDarkness; }

    public String getExecutionMode() { return executionMode; }
    public void setExecutionMode(String executionMode) { this.executionMode = executionMode; }

    public String getExecutionModeCustom() { return executionModeCustom; }
    public void setExecutionModeCustom(String executionModeCustom) { this.executionModeCustom = executionModeCustom; }

    public boolean isIncludeLocationPin() { return includeLocationPin; }
    public void setIncludeLocationPin(boolean includeLocationPin) { this.includeLocationPin = includeLocationPin; }

    public boolean isRequireVideoSubmission() { return requireVideoSubmission; }
    public void setRequireVideoSubmission(boolean requireVideoSubmission) { this.requireVideoSubmission = requireVideoSubmission; }

    public String getVideoAspectRatio() { return videoAspectRatio; }
    public void setVideoAspectRatio(String videoAspectRatio) { this.videoAspectRatio = videoAspectRatio; }

    public String getVideoMaxDuration() { return videoMaxDuration; }
    public void setVideoMaxDuration(String videoMaxDuration) { this.videoMaxDuration = videoMaxDuration; }

    public String getVideoScriptBrief() { return videoScriptBrief; }
    public void setVideoScriptBrief(String videoScriptBrief) { this.videoScriptBrief = videoScriptBrief; }
    public BigDecimal getTotalTalentFees() { return totalTalentFees; }
    public void setTotalTalentFees(BigDecimal totalTalentFees) { this.totalTalentFees = totalTalentFees; }
    public BigDecimal getPlatformFee() { return platformFee; }
    public void setPlatformFee(BigDecimal platformFee) { this.platformFee = platformFee; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public BigDecimal getTotalEscrowAmount() { return totalEscrowAmount; }
    public void setTotalEscrowAmount(BigDecimal totalEscrowAmount) { this.totalEscrowAmount = totalEscrowAmount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getReviewNotes() { return reviewNotes; }
    public void setReviewNotes(String reviewNotes) { this.reviewNotes = reviewNotes; }
    public Long getLastReviewedByUserId() { return lastReviewedByUserId; }
    public void setLastReviewedByUserId(Long lastReviewedByUserId) { this.lastReviewedByUserId = lastReviewedByUserId; }
    public Long getApprovedByUserId() { return approvedByUserId; }
    public void setApprovedByUserId(Long approvedByUserId) { this.approvedByUserId = approvedByUserId; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public Long getPublishedByUserId() { return publishedByUserId; }
    public void setPublishedByUserId(Long publishedByUserId) { this.publishedByUserId = publishedByUserId; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public String getBackgroundType() { return backgroundType; }
    public void setBackgroundType(String backgroundType) { this.backgroundType = backgroundType; }
    public String getBackgroundValue() { return backgroundValue; }
    public void setBackgroundValue(String backgroundValue) { this.backgroundValue = backgroundValue; }
    public Integer getOverlayOpacity() { return overlayOpacity; }
    public void setOverlayOpacity(Integer overlayOpacity) { this.overlayOpacity = overlayOpacity; }
    public String getLayoutTemplate() { return layoutTemplate; }
    public void setLayoutTemplate(String layoutTemplate) { this.layoutTemplate = layoutTemplate; }
    public String getTextTheme() { return textTheme; }
    public void setTextTheme(String textTheme) { this.textTheme = textTheme; }
    public String getBackgroundPosition() { return backgroundPosition; }
    public void setBackgroundPosition(String backgroundPosition) { this.backgroundPosition = backgroundPosition; }
    public Integer getBackgroundZoom() { return backgroundZoom; }
    public void setBackgroundZoom(Integer backgroundZoom) { this.backgroundZoom = backgroundZoom; }
}
