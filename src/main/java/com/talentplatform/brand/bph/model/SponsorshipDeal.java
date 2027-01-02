package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_sponsorship_deals", indexes = {
        @Index(name = "idx_bph_sd_brand", columnList = "brand_id"),
        @Index(name = "idx_bph_sd_ph", columnList = "production_house_id"),
        @Index(name = "idx_bph_sd_status", columnList = "status")
})
public class SponsorshipDeal {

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

    @Column(name = "project_id")
    private Long projectId;

    @Column(length = 220)
    private String projectTitle;

    private Long briefId;
    private Long pitchId;
    private Long sourceOfferId;

    @Column(length = 30)
    private String sourceType = "BRAND_REQUEST"; // BRAND_REQUEST | PITCH_ACCEPTED

    @Column(length = 80)
    private String sponsorshipTier = "In-Scene Placement";

    @Column(length = 40)
    private String dealType = "CASH"; // CASH | BARTER | CASH_AND_BARTER

    @Column(precision = 15, scale = 2)
    private BigDecimal baseAmount = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    private BigDecimal gstAmount = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    private BigDecimal totalAmountWithGst = BigDecimal.ZERO;

    @Column(length = 500)
    private String productDetails;

    @Column(columnDefinition = "TEXT")
    private String integrationNotes;

    @Column(length = 120)
    private String screenTimeTerms = "Min 30 seconds clear brand visibility";

    @Column(length = 200)
    private String releaseWindow = "TBD";

    // REQUEST_SENT | PITCH_ACCEPTED | PENDING_AGREEMENT | PENDING_PAYMENT | OFFLINE_PROOF_SUBMITTED
    // BARTER_ACTIVE | ACTIVE_WORK | DRAFT_SUBMITTED | REVISION_REQUESTED | FINAL_PAYMENT_PENDING
    // COMPLETED | DECLINED | CANCELLED
    @Column(nullable = false, length = 40)
    private String status = "REQUEST_SENT";

    // Step 1: Digital Agreement
    @Column(columnDefinition = "TEXT")
    private String dealMemoText;

    @Column(nullable = false)
    private boolean brandSigned = false;
    private String brandSignedBy;
    private LocalDateTime brandSignedAt;
    @Column(columnDefinition = "TEXT")
    private String brandSignatureData;

    @Column(nullable = false)
    private boolean phSigned = false;
    private String phSignedBy;
    private LocalDateTime phSignedAt;
    @Column(columnDefinition = "TEXT")
    private String phSignatureData;

    // Step 2: Milestones (50% / 50%)
    @Column(nullable = false)
    private boolean advancePaid = false;
    private LocalDateTime advancePaidAt;
    @Column(length = 30)
    private String advancePaymentMode; // ONLINE | OFFLINE
    @Column(length = 120)
    private String advancePaymentRef;
    @Column(length = 80)
    private String advanceInvoiceNo;

    @Column(nullable = false)
    private boolean finalPaid = false;
    private LocalDateTime finalPaidAt;
    @Column(length = 30)
    private String finalPaymentMode;
    @Column(length = 120)
    private String finalPaymentRef;
    @Column(length = 80)
    private String finalInvoiceNo;

    // Brand Promotional Assets (Ad Video / Poster / Guidelines sent to Production House)
    @Column(length = 600)
    private String brandAdVideoUrl;
    @Column(length = 600)
    private String brandPosterUrl;
    @Column(columnDefinition = "TEXT")
    private String brandPromoGuidelines;
    private LocalDateTime brandAssetsUpdatedAt;

    // Step 3: Deliverable Review
    @Column(length = 500)
    private String draftMediaUrl;
    @Column(columnDefinition = "TEXT")
    private String draftNotes;
    private LocalDateTime draftSubmittedAt;
    @Column(nullable = false)
    private boolean deliverableApproved = false;
    private LocalDateTime deliverableApprovedAt;
    @Column(columnDefinition = "TEXT")
    private String revisionFeedback;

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
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getProjectTitle() { return projectTitle; }
    public void setProjectTitle(String projectTitle) { this.projectTitle = projectTitle; }
    public Long getBriefId() { return briefId; }
    public void setBriefId(Long briefId) { this.briefId = briefId; }
    public Long getPitchId() { return pitchId; }
    public void setPitchId(Long pitchId) { this.pitchId = pitchId; }
    public Long getSourceOfferId() { return sourceOfferId; }
    public void setSourceOfferId(Long sourceOfferId) { this.sourceOfferId = sourceOfferId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSponsorshipTier() { return sponsorshipTier; }
    public void setSponsorshipTier(String sponsorshipTier) { this.sponsorshipTier = sponsorshipTier; }
    public String getDealType() { return dealType; }
    public void setDealType(String dealType) { this.dealType = dealType; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public void setBaseAmount(BigDecimal baseAmount) { this.baseAmount = baseAmount; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public BigDecimal getTotalAmountWithGst() { return totalAmountWithGst; }
    public void setTotalAmountWithGst(BigDecimal totalAmountWithGst) { this.totalAmountWithGst = totalAmountWithGst; }
    public String getProductDetails() { return productDetails; }
    public void setProductDetails(String productDetails) { this.productDetails = productDetails; }
    public String getIntegrationNotes() { return integrationNotes; }
    public void setIntegrationNotes(String integrationNotes) { this.integrationNotes = integrationNotes; }
    public String getScreenTimeTerms() { return screenTimeTerms; }
    public void setScreenTimeTerms(String screenTimeTerms) { this.screenTimeTerms = screenTimeTerms; }
    public String getReleaseWindow() { return releaseWindow; }
    public void setReleaseWindow(String releaseWindow) { this.releaseWindow = releaseWindow; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDealMemoText() { return dealMemoText; }
    public void setDealMemoText(String dealMemoText) { this.dealMemoText = dealMemoText; }
    public boolean isBrandSigned() { return brandSigned; }
    public void setBrandSigned(boolean brandSigned) { this.brandSigned = brandSigned; }
    public String getBrandSignedBy() { return brandSignedBy; }
    public void setBrandSignedBy(String brandSignedBy) { this.brandSignedBy = brandSignedBy; }
    public LocalDateTime getBrandSignedAt() { return brandSignedAt; }
    public void setBrandSignedAt(LocalDateTime brandSignedAt) { this.brandSignedAt = brandSignedAt; }
    public String getBrandSignatureData() { return brandSignatureData; }
    public void setBrandSignatureData(String brandSignatureData) { this.brandSignatureData = brandSignatureData; }
    public boolean isPhSigned() { return phSigned; }
    public void setPhSigned(boolean phSigned) { this.phSigned = phSigned; }
    public String getPhSignedBy() { return phSignedBy; }
    public void setPhSignedBy(String phSignedBy) { this.phSignedBy = phSignedBy; }
    public LocalDateTime getPhSignedAt() { return phSignedAt; }
    public void setPhSignedAt(LocalDateTime phSignedAt) { this.phSignedAt = phSignedAt; }
    public String getPhSignatureData() { return phSignatureData; }
    public void setPhSignatureData(String phSignatureData) { this.phSignatureData = phSignatureData; }
    public boolean isAdvancePaid() { return advancePaid; }
    public void setAdvancePaid(boolean advancePaid) { this.advancePaid = advancePaid; }
    public LocalDateTime getAdvancePaidAt() { return advancePaidAt; }
    public void setAdvancePaidAt(LocalDateTime advancePaidAt) { this.advancePaidAt = advancePaidAt; }
    public String getAdvancePaymentMode() { return advancePaymentMode; }
    public void setAdvancePaymentMode(String advancePaymentMode) { this.advancePaymentMode = advancePaymentMode; }
    public String getAdvancePaymentRef() { return advancePaymentRef; }
    public void setAdvancePaymentRef(String advancePaymentRef) { this.advancePaymentRef = advancePaymentRef; }
    public String getAdvanceInvoiceNo() { return advanceInvoiceNo; }
    public void setAdvanceInvoiceNo(String advanceInvoiceNo) { this.advanceInvoiceNo = advanceInvoiceNo; }
    public boolean isFinalPaid() { return finalPaid; }
    public void setFinalPaid(boolean finalPaid) { this.finalPaid = finalPaid; }
    public LocalDateTime getFinalPaidAt() { return finalPaidAt; }
    public void setFinalPaidAt(LocalDateTime finalPaidAt) { this.finalPaidAt = finalPaidAt; }
    public String getFinalPaymentMode() { return finalPaymentMode; }
    public void setFinalPaymentMode(String finalPaymentMode) { this.finalPaymentMode = finalPaymentMode; }
    public String getFinalPaymentRef() { return finalPaymentRef; }
    public void setFinalPaymentRef(String finalPaymentRef) { this.finalPaymentRef = finalPaymentRef; }
    public String getFinalInvoiceNo() { return finalInvoiceNo; }
    public void setFinalInvoiceNo(String finalInvoiceNo) { this.finalInvoiceNo = finalInvoiceNo; }
    public String getBrandAdVideoUrl() { return brandAdVideoUrl; }
    public void setBrandAdVideoUrl(String brandAdVideoUrl) { this.brandAdVideoUrl = brandAdVideoUrl; }
    public String getBrandPosterUrl() { return brandPosterUrl; }
    public void setBrandPosterUrl(String brandPosterUrl) { this.brandPosterUrl = brandPosterUrl; }
    public String getBrandPromoGuidelines() { return brandPromoGuidelines; }
    public void setBrandPromoGuidelines(String brandPromoGuidelines) { this.brandPromoGuidelines = brandPromoGuidelines; }
    public LocalDateTime getBrandAssetsUpdatedAt() { return brandAssetsUpdatedAt; }
    public void setBrandAssetsUpdatedAt(LocalDateTime brandAssetsUpdatedAt) { this.brandAssetsUpdatedAt = brandAssetsUpdatedAt; }
    public String getDraftMediaUrl() { return draftMediaUrl; }
    public void setDraftMediaUrl(String draftMediaUrl) { this.draftMediaUrl = draftMediaUrl; }
    public String getDraftNotes() { return draftNotes; }
    public void setDraftNotes(String draftNotes) { this.draftNotes = draftNotes; }
    public LocalDateTime getDraftSubmittedAt() { return draftSubmittedAt; }
    public void setDraftSubmittedAt(LocalDateTime draftSubmittedAt) { this.draftSubmittedAt = draftSubmittedAt; }
    public boolean isDeliverableApproved() { return deliverableApproved; }
    public void setDeliverableApproved(boolean deliverableApproved) { this.deliverableApproved = deliverableApproved; }
    public LocalDateTime getDeliverableApprovedAt() { return deliverableApprovedAt; }
    public void setDeliverableApprovedAt(LocalDateTime deliverableApprovedAt) { this.deliverableApprovedAt = deliverableApprovedAt; }
    public String getRevisionFeedback() { return revisionFeedback; }
    public void setRevisionFeedback(String revisionFeedback) { this.revisionFeedback = revisionFeedback; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
