package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity(name = "BphPromotionAgreement")
@Table(name = "ew_prm_agreements", indexes = {
        @Index(name = "idx_ew_prm_code", columnList = "agreement_code", unique = true),
        @Index(name = "idx_ew_prm_brand_email", columnList = "brand_email"),
        @Index(name = "idx_ew_prm_ph_email", columnList = "production_email"),
        @Index(name = "idx_ew_prm_status", columnList = "status")
})
public class PromotionAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "agreement_code", nullable = false, unique = true, length = 32)
    private String agreementCode; // e.g. EW-PRM-1001

    @Column(name = "module_prefix", nullable = false, length = 16)
    private String modulePrefix = "EW-PRM";

    // Strict company identification (company_name & email — no DB IDs exposed)
    @Column(name = "brand_company_name", nullable = false, length = 200)
    private String brandCompanyName;

    @Column(name = "brand_email", nullable = false, length = 200)
    private String brandEmail;

    @Column(name = "production_company_name", nullable = false, length = 200)
    private String productionCompanyName;

    @Column(name = "production_email", nullable = false, length = 200)
    private String productionEmail;

    // Campaign / Promotional video scope
    @Column(nullable = false, length = 240)
    private String title;

    @Column(name = "video_brief", columnDefinition = "TEXT")
    private String videoBrief;

    @Column(name = "shoot_date")
    private LocalDate shootDate;

    @Column(name = "delivery_date")
    private LocalDate deliveryDate;

    @Column(name = "agreed_budget", precision = 15, scale = 2, nullable = false)
    private BigDecimal agreedBudget = BigDecimal.ZERO;

    @Column(name = "gst_rate", precision = 5, scale = 2, nullable = false)
    private BigDecimal gstRate = new BigDecimal("18.00");

    @Column(name = "gst_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal gstAmount = BigDecimal.ZERO;

    @Column(name = "total_amount_with_gst", precision = 15, scale = 2, nullable = false)
    private BigDecimal totalAmountWithGst = BigDecimal.ZERO;

    // Workflow status:
    // Pending Signature | Production Signed | Awaiting Countersign | Signed | Draft Submitted | Changes Requested | Approved | Completed
    @Column(nullable = false, length = 40)
    private String status = "Pending Signature";

    // Signatures
    @Column(name = "production_signed", nullable = false)
    private boolean productionSigned = false;

    @Column(name = "production_signed_by", length = 200)
    private String productionSignedBy;

    @Column(name = "production_signed_at")
    private LocalDateTime productionSignedAt;

    @Column(name = "brand_signed", nullable = false)
    private boolean brandSigned = false;

    @Column(name = "brand_signed_by", length = 200)
    private String brandSignedBy;

    @Column(name = "brand_signed_at")
    private LocalDateTime brandSignedAt;

    // Promotional Video Draft & Review
    @Column(name = "video_url", length = 1000)
    private String videoUrl;

    @Column(name = "video_version_notes", columnDefinition = "TEXT")
    private String videoVersionNotes;

    @Column(name = "video_is_final", nullable = false)
    private boolean videoIsFinal = false;

    @Column(name = "video_submitted_at")
    private LocalDateTime videoSubmittedAt;

    @Column(name = "draft_revision_count", nullable = false)
    private Integer draftRevisionCount = 0;

    @Column(name = "brand_feedback_notes", columnDefinition = "TEXT")
    private String brandFeedbackNotes;

    @Column(name = "video_approved_at")
    private LocalDateTime videoApprovedAt;

    @Column(name = "added_to_promo_library", nullable = false)
    private boolean addedToPromoLibrary = false;

    // Payment & Settlement
    @Column(name = "advance_paid", nullable = false)
    private boolean advancePaid = false;

    @Column(name = "advance_amount", precision = 15, scale = 2)
    private BigDecimal advanceAmount = BigDecimal.ZERO;

    @Column(name = "advance_payment_ref", length = 160)
    private String advancePaymentRef;

    @Column(name = "advance_paid_at")
    private LocalDateTime advancePaidAt;

    // Unpaid | Advance Paid | Settled via Razorpay | Mutual Cash Paid
    @Column(name = "payment_status", nullable = false, length = 40)
    private String paymentStatus = "Unpaid";

    @Column(name = "settlement_mode", length = 30)
    private String settlementMode; // RAZORPAY | MUTUAL_CASH

    @Column(name = "settlement_ref", length = 160)
    private String settlementRef;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @Column(name = "invoice_number", length = 80)
    private String invoiceNumber;

    // Completion & Rating
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    private Integer rating; // 1..5

    @Column(name = "rating_feedback", columnDefinition = "TEXT")
    private String ratingFeedback;

    @Column(name = "rated_at")
    private LocalDateTime ratedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    public void onCreate() {
        recalculateGst();
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate() {
        recalculateGst();
        this.updatedAt = LocalDateTime.now();
    }

    public void recalculateGst() {
        BigDecimal base = this.agreedBudget != null ? this.agreedBudget : BigDecimal.ZERO;
        BigDecimal rate = this.gstRate != null ? this.gstRate : new BigDecimal("18.00");
        this.gstAmount = base.multiply(rate).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        this.totalAmountWithGst = base.add(this.gstAmount);
    }

    // Getters & Setters
    public Long getId() { return id; }
    public String getAgreementCode() { return agreementCode; }
    public void setAgreementCode(String agreementCode) { this.agreementCode = agreementCode; }
    public String getModulePrefix() { return modulePrefix; }
    public void setModulePrefix(String modulePrefix) { this.modulePrefix = modulePrefix; }
    public String getBrandCompanyName() { return brandCompanyName; }
    public void setBrandCompanyName(String brandCompanyName) { this.brandCompanyName = brandCompanyName; }
    public String getBrandEmail() { return brandEmail; }
    public void setBrandEmail(String brandEmail) { this.brandEmail = brandEmail; }
    public String getProductionCompanyName() { return productionCompanyName; }
    public void setProductionCompanyName(String productionCompanyName) { this.productionCompanyName = productionCompanyName; }
    public String getProductionEmail() { return productionEmail; }
    public void setProductionEmail(String productionEmail) { this.productionEmail = productionEmail; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getVideoBrief() { return videoBrief; }
    public void setVideoBrief(String videoBrief) { this.videoBrief = videoBrief; }
    public LocalDate getShootDate() { return shootDate; }
    public void setShootDate(LocalDate shootDate) { this.shootDate = shootDate; }
    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
    public BigDecimal getAgreedBudget() { return agreedBudget; }
    public void setAgreedBudget(BigDecimal agreedBudget) { this.agreedBudget = agreedBudget; recalculateGst(); }
    public BigDecimal getGstRate() { return gstRate; }
    public void setGstRate(BigDecimal gstRate) { this.gstRate = gstRate; recalculateGst(); }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public BigDecimal getTotalAmountWithGst() { return totalAmountWithGst; }
    public void setTotalAmountWithGst(BigDecimal totalAmountWithGst) { this.totalAmountWithGst = totalAmountWithGst; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isProductionSigned() { return productionSigned; }
    public void setProductionSigned(boolean productionSigned) { this.productionSigned = productionSigned; }
    public String getProductionSignedBy() { return productionSignedBy; }
    public void setProductionSignedBy(String productionSignedBy) { this.productionSignedBy = productionSignedBy; }
    public LocalDateTime getProductionSignedAt() { return productionSignedAt; }
    public void setProductionSignedAt(LocalDateTime productionSignedAt) { this.productionSignedAt = productionSignedAt; }
    public boolean isBrandSigned() { return brandSigned; }
    public void setBrandSigned(boolean brandSigned) { this.brandSigned = brandSigned; }
    public String getBrandSignedBy() { return brandSignedBy; }
    public void setBrandSignedBy(String brandSignedBy) { this.brandSignedBy = brandSignedBy; }
    public LocalDateTime getBrandSignedAt() { return brandSignedAt; }
    public void setBrandSignedAt(LocalDateTime brandSignedAt) { this.brandSignedAt = brandSignedAt; }
    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public String getVideoVersionNotes() { return videoVersionNotes; }
    public void setVideoVersionNotes(String videoVersionNotes) { this.videoVersionNotes = videoVersionNotes; }
    public boolean isVideoIsFinal() { return videoIsFinal; }
    public void setVideoIsFinal(boolean videoIsFinal) { this.videoIsFinal = videoIsFinal; }
    public LocalDateTime getVideoSubmittedAt() { return videoSubmittedAt; }
    public void setVideoSubmittedAt(LocalDateTime videoSubmittedAt) { this.videoSubmittedAt = videoSubmittedAt; }
    public Integer getDraftRevisionCount() { return draftRevisionCount; }
    public void setDraftRevisionCount(Integer draftRevisionCount) { this.draftRevisionCount = draftRevisionCount; }
    public String getBrandFeedbackNotes() { return brandFeedbackNotes; }
    public void setBrandFeedbackNotes(String brandFeedbackNotes) { this.brandFeedbackNotes = brandFeedbackNotes; }
    public LocalDateTime getVideoApprovedAt() { return videoApprovedAt; }
    public void setVideoApprovedAt(LocalDateTime videoApprovedAt) { this.videoApprovedAt = videoApprovedAt; }
    public boolean isAddedToPromoLibrary() { return addedToPromoLibrary; }
    public void setAddedToPromoLibrary(boolean addedToPromoLibrary) { this.addedToPromoLibrary = addedToPromoLibrary; }
    public boolean isAdvancePaid() { return advancePaid; }
    public void setAdvancePaid(boolean advancePaid) { this.advancePaid = advancePaid; }
    public BigDecimal getAdvanceAmount() { return advanceAmount; }
    public void setAdvanceAmount(BigDecimal advanceAmount) { this.advanceAmount = advanceAmount; }
    public String getAdvancePaymentRef() { return advancePaymentRef; }
    public void setAdvancePaymentRef(String advancePaymentRef) { this.advancePaymentRef = advancePaymentRef; }
    public LocalDateTime getAdvancePaidAt() { return advancePaidAt; }
    public void setAdvancePaidAt(LocalDateTime advancePaidAt) { this.advancePaidAt = advancePaidAt; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public String getSettlementMode() { return settlementMode; }
    public void setSettlementMode(String settlementMode) { this.settlementMode = settlementMode; }
    public String getSettlementRef() { return settlementRef; }
    public void setSettlementRef(String settlementRef) { this.settlementRef = settlementRef; }
    public LocalDateTime getSettledAt() { return settledAt; }
    public void setSettledAt(LocalDateTime settledAt) { this.settledAt = settledAt; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getRatingFeedback() { return ratingFeedback; }
    public void setRatingFeedback(String ratingFeedback) { this.ratingFeedback = ratingFeedback; }
    public LocalDateTime getRatedAt() { return ratedAt; }
    public void setRatedAt(LocalDateTime ratedAt) { this.ratedAt = ratedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
