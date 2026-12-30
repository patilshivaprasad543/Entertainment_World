package com.talentplatform.brand.adpipeline.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_ad_campaign_requests", indexes = {
        @Index(name = "idx_ew_ad_req_brand", columnList = "brandId"),
        @Index(name = "idx_ew_ad_req_status", columnList = "status"),
        @Index(name = "idx_ew_ad_req_channel_slot", columnList = "adChannel,placementSlot")
})
public class AdCampaignRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String requestCode;

    @Column(nullable = false)
    private Long brandId;

    @Column(length = 180)
    private String brandCompanyName;

    @Column(length = 180)
    private String brandEmail;

    @Column(nullable = false, length = 200)
    private String campaignTitle;

    // HOMEPAGE | OTT
    @Column(nullable = false, length = 30)
    private String adChannel;

    // HERO_TOP_BANNER | MID_PAGE_SPOTLIGHT | PRE_ROLL | MID_ROLL
    @Column(nullable = false, length = 40)
    private String placementSlot;

    // FULL_DAY_RUN | TIME_SHIFT_SLOT | IMPRESSION_CPM | WEEKLY_MONTHLY | CUSTOM_QUOTE
    // (also accepts legacy RUN_TIME_DAYS | VIEWS_CPM | CLICKS_CPC)
    @Column(nullable = false, length = 40)
    private String billingModel;

    // Comma-separated shifts: MORNING, AFTERNOON, EVENING_PRIME, NIGHT (when TIME_SHIFT / TIME_SHIFT_SLOT)
    @Column(length = 120)
    private String preferredTimeShift;

    // Target impressions (when IMPRESSION_CPM)
    private Long targetImpressions;

    // Admin Quote fields
    @Column(precision = 12, scale = 2)
    private BigDecimal adminQuotedPriceInr;

    @Column(nullable = false)
    private Boolean includeGst = Boolean.FALSE;

    @Column(precision = 12, scale = 2)
    private BigDecimal gstAmountInr = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2)
    private BigDecimal baseAmountInr;

    @Column(length = 120)
    private String razorpayPaymentId;

    @Column(length = 120)
    private String razorpayOrderId;

    @Column(length = 32)
    private String brandGstin;

    private LocalDateTime quotedAt;
    private LocalDateTime paidAt;

    // Number of days, views, or clicks purchased
    @Column(nullable = false)
    private Long quantity;

    private LocalDate startDate;
    private LocalDate endDate;

    // 15 or 30 seconds for OTT video ads
    private Integer durationSeconds;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal unitRateInr = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal totalFeeInr = BigDecimal.ZERO;

    @Column(length = 1000, nullable = false)
    private String mediaUrl;

    @Column(length = 100)
    private String ctaText = "Visit Brand / Shop Now";

    @Column(length = 1000, nullable = false)
    private String destinationUrl;

    // PENDING_ADMIN_APPROVAL | LIVE | PAUSED | REJECTED | COMPLETED
    @Column(nullable = false, length = 40)
    private String status = "PENDING_ADMIN_APPROVAL";

    @Column(length = 500)
    private String rejectionReason;

    @Column(nullable = false)
    private Long impressions = 0L;

    @Column(nullable = false)
    private Long completedViews = 0L;

    @Column(nullable = false)
    private Long clicks = 0L;

    private LocalDateTime lastServedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRequestCode() { return requestCode; }
    public void setRequestCode(String requestCode) { this.requestCode = requestCode; }

    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }

    public String getBrandCompanyName() { return brandCompanyName; }
    public void setBrandCompanyName(String brandCompanyName) { this.brandCompanyName = brandCompanyName; }

    public String getBrandEmail() { return brandEmail; }
    public void setBrandEmail(String brandEmail) { this.brandEmail = brandEmail; }

    public String getCampaignTitle() { return campaignTitle; }
    public void setCampaignTitle(String campaignTitle) { this.campaignTitle = campaignTitle; }

    public String getAdChannel() { return adChannel; }
    public void setAdChannel(String adChannel) { this.adChannel = adChannel; }

    public String getPlacementSlot() { return placementSlot; }
    public void setPlacementSlot(String placementSlot) { this.placementSlot = placementSlot; }

    public String getBillingModel() { return billingModel; }
    public void setBillingModel(String billingModel) { this.billingModel = billingModel; }

    public String getPreferredTimeShift() { return preferredTimeShift; }
    public void setPreferredTimeShift(String preferredTimeShift) { this.preferredTimeShift = preferredTimeShift; }

    public Long getTargetImpressions() { return targetImpressions; }
    public void setTargetImpressions(Long targetImpressions) { this.targetImpressions = targetImpressions; }

    public BigDecimal getAdminQuotedPriceInr() { return adminQuotedPriceInr; }
    public void setAdminQuotedPriceInr(BigDecimal adminQuotedPriceInr) { this.adminQuotedPriceInr = adminQuotedPriceInr; }

    public Boolean getIncludeGst() { return includeGst != null && includeGst; }
    public void setIncludeGst(Boolean includeGst) { this.includeGst = includeGst != null && includeGst; }

    public BigDecimal getGstAmountInr() { return gstAmountInr == null ? BigDecimal.ZERO : gstAmountInr; }
    public void setGstAmountInr(BigDecimal gstAmountInr) { this.gstAmountInr = gstAmountInr == null ? BigDecimal.ZERO : gstAmountInr; }

    public BigDecimal getBaseAmountInr() { return baseAmountInr; }
    public void setBaseAmountInr(BigDecimal baseAmountInr) { this.baseAmountInr = baseAmountInr; }

    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }

    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }

    public String getBrandGstin() { return brandGstin; }
    public void setBrandGstin(String brandGstin) { this.brandGstin = brandGstin; }

    public LocalDateTime getQuotedAt() { return quotedAt; }
    public void setQuotedAt(LocalDateTime quotedAt) { this.quotedAt = quotedAt; }

    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }

    public Long getQuantity() { return quantity; }
    public void setQuantity(Long quantity) { this.quantity = quantity; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public Integer getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Integer durationSeconds) { this.durationSeconds = durationSeconds; }

    public BigDecimal getUnitRateInr() { return unitRateInr; }
    public void setUnitRateInr(BigDecimal unitRateInr) { this.unitRateInr = unitRateInr; }

    public BigDecimal getTotalFeeInr() { return totalFeeInr; }
    public void setTotalFeeInr(BigDecimal totalFeeInr) { this.totalFeeInr = totalFeeInr; }

    public String getMediaUrl() { return mediaUrl; }
    public void setMediaUrl(String mediaUrl) { this.mediaUrl = mediaUrl; }

    public String getCtaText() { return ctaText; }
    public void setCtaText(String ctaText) { this.ctaText = ctaText; }

    public String getDestinationUrl() { return destinationUrl; }
    public void setDestinationUrl(String destinationUrl) { this.destinationUrl = destinationUrl; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public Long getImpressions() { return impressions == null ? 0L : impressions; }
    public void setImpressions(Long impressions) { this.impressions = impressions == null ? 0L : impressions; }

    public Long getCompletedViews() { return completedViews == null ? 0L : completedViews; }
    public void setCompletedViews(Long completedViews) { this.completedViews = completedViews == null ? 0L : completedViews; }

    public Long getClicks() { return clicks == null ? 0L : clicks; }
    public void setClicks(Long clicks) { this.clicks = clicks == null ? 0L : clicks; }

    public LocalDateTime getLastServedAt() { return lastServedAt; }
    public void setLastServedAt(LocalDateTime lastServedAt) { this.lastServedAt = lastServedAt; }

    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
