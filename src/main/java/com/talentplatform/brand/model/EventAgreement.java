package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_evt_agreements", indexes = {
        @Index(name = "idx_ew_evt_code", columnList = "agreement_code", unique = true),
        @Index(name = "idx_ew_evt_source_ref", columnList = "source_reference_code"),
        @Index(name = "idx_ew_evt_brand_email", columnList = "brand_email"),
        @Index(name = "idx_ew_evt_org_email", columnList = "event_company_email"),
        @Index(name = "idx_ew_evt_status", columnList = "status")
})
public class EventAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "agreement_code", nullable = false, unique = true, length = 32)
    private String agreementCode; // e.g. EW-EVT-0001

    @Column(name = "module_prefix", nullable = false, length = 16)
    private String modulePrefix = "EW-EVT";

    @Column(name = "source_type", nullable = false, length = 40)
    private String sourceType = "VENUE_ENQUIRY"; // VENUE_ENQUIRY | EVENT_SPONSORSHIP

    @Column(name = "source_reference_code", length = 80)
    private String sourceReferenceCode;

    // Strict company identification (company_name & email — NO DB IDs exposed)
    @Column(name = "brand_company_name", nullable = false, length = 200)
    private String brandCompanyName;

    @Column(name = "brand_email", nullable = false, length = 200)
    private String brandEmail;

    @Column(name = "event_company_name", nullable = false, length = 200)
    private String eventCompanyName;

    @Column(name = "event_company_email", nullable = false, length = 200)
    private String eventCompanyEmail;

    // Event & Service/Tier details
    @Column(name = "event_title", nullable = false, length = 240)
    private String eventTitle;

    @Column(name = "service_or_tier_type", nullable = false, length = 80)
    private String serviceOrTierType; // Venue | Full Event | Title Sponsor | Gold Sponsor | Booth Partner | Product Barter

    @Column(length = 120)
    private String city;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(columnDefinition = "TEXT")
    private String deliverables;

    @Column(name = "brand_logo_url", length = 600)
    private String brandLogoUrl;

    @Column(name = "attached_promo_videos_json", columnDefinition = "TEXT")
    private String attachedPromoVideosJson;

    // Pricing & GST (18%: CGST 9% + SGST 9% OR IGST 18%)
    @Column(name = "agreed_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal agreedAmount = BigDecimal.ZERO;

    @Column(name = "gst_rate", precision = 5, scale = 2, nullable = false)
    private BigDecimal gstRate = new BigDecimal("18.00");

    @Column(name = "gst_type", nullable = false, length = 20)
    private String gstType = "CGST_SGST"; // CGST_SGST | IGST

    @Column(name = "cgst_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Column(name = "sgst_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Column(name = "igst_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(name = "gst_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal gstAmount = BigDecimal.ZERO;

    @Column(name = "total_amount_with_gst", precision = 15, scale = 2, nullable = false)
    private BigDecimal totalAmountWithGst = BigDecimal.ZERO;

    @Column(name = "amount_paid", precision = 15, scale = 2, nullable = false)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(name = "remaining_balance", precision = 15, scale = 2, nullable = false)
    private BigDecimal remainingBalance = BigDecimal.ZERO;

    @Column(name = "advance_paid", nullable = false)
    private boolean advancePaid = false;

    // Workflow Status
    @Column(nullable = false, length = 60)
    private String status = "Pending Signature";

    // Signatures
    @Column(name = "brand_signed", nullable = false)
    private boolean brandSigned = false;

    @Column(name = "brand_signed_by", length = 200)
    private String brandSignedBy;

    @Column(name = "brand_signed_at")
    private LocalDateTime brandSignedAt;

    @Column(name = "event_company_signed", nullable = false)
    private boolean eventCompanySigned = false;

    @Column(name = "event_company_signed_by", length = 200)
    private String eventCompanySignedBy;

    @Column(name = "event_company_signed_at")
    private LocalDateTime eventCompanySignedAt;

    // Event Execution Proof
    @Column(name = "proof_media_url", columnDefinition = "TEXT")
    private String proofMediaUrl;

    @Column(name = "proof_notes", columnDefinition = "TEXT")
    private String proofNotes;

    @Column(name = "proof_uploaded_at")
    private LocalDateTime proofUploadedAt;

    @Column(name = "proof_approved", nullable = false)
    private boolean proofApproved = false;

    @Column(name = "proof_approved_at")
    private LocalDateTime proofApprovedAt;

    @Column(name = "proof_feedback_notes", columnDefinition = "TEXT")
    private String proofFeedbackNotes;

    // Payment & Settlement
    @Column(name = "payment_status", nullable = false, length = 60)
    private String paymentStatus = "Unpaid";

    @Column(name = "payment_mode", length = 40)
    private String paymentMode; // RAZORPAY | MUTUAL_CASH | DIRECT_UPI | NEFT_RTGS | BARTER

    @Column(name = "payment_ref", length = 160)
    private String paymentRef;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "offline_confirmed_by_event_company", nullable = false)
    private boolean offlineConfirmedByEventCompany = false;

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
        recalculateTotals();
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate() {
        recalculateTotals();
        this.updatedAt = LocalDateTime.now();
    }

    public void recalculateTotals() {
        BigDecimal base = this.agreedAmount != null ? this.agreedAmount : BigDecimal.ZERO;
        BigDecimal rate = this.gstRate != null ? this.gstRate : new BigDecimal("18.00");
        this.gstAmount = base.multiply(rate).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        if ("IGST".equalsIgnoreCase(this.gstType)) {
            this.igstAmount = this.gstAmount;
            this.cgstAmount = BigDecimal.ZERO;
            this.sgstAmount = BigDecimal.ZERO;
        } else {
            BigDecimal half = this.gstAmount.divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
            this.cgstAmount = half;
            this.sgstAmount = this.gstAmount.subtract(half);
            this.igstAmount = BigDecimal.ZERO;
        }
        this.totalAmountWithGst = base.add(this.gstAmount);
        BigDecimal paid = this.amountPaid != null ? this.amountPaid : BigDecimal.ZERO;
        BigDecimal rem = this.totalAmountWithGst.subtract(paid);
        this.remainingBalance = rem.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : rem;
    }

    // Getters & Setters
    public Long getId() { return id; }
    public String getAgreementCode() { return agreementCode; }
    public void setAgreementCode(String agreementCode) { this.agreementCode = agreementCode; }
    public String getModulePrefix() { return modulePrefix; }
    public void setModulePrefix(String modulePrefix) { this.modulePrefix = modulePrefix; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceReferenceCode() { return sourceReferenceCode; }
    public void setSourceReferenceCode(String sourceReferenceCode) { this.sourceReferenceCode = sourceReferenceCode; }
    public String getBrandCompanyName() { return brandCompanyName; }
    public void setBrandCompanyName(String brandCompanyName) { this.brandCompanyName = brandCompanyName; }
    public String getBrandEmail() { return brandEmail; }
    public void setBrandEmail(String brandEmail) { this.brandEmail = brandEmail; }
    public String getEventCompanyName() { return eventCompanyName; }
    public void setEventCompanyName(String eventCompanyName) { this.eventCompanyName = eventCompanyName; }
    public String getEventCompanyEmail() { return eventCompanyEmail; }
    public void setEventCompanyEmail(String eventCompanyEmail) { this.eventCompanyEmail = eventCompanyEmail; }
    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }
    public String getServiceOrTierType() { return serviceOrTierType; }
    public void setServiceOrTierType(String serviceOrTierType) { this.serviceOrTierType = serviceOrTierType; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getDeliverables() { return deliverables; }
    public void setDeliverables(String deliverables) { this.deliverables = deliverables; }
    public String getBrandLogoUrl() { return brandLogoUrl; }
    public void setBrandLogoUrl(String brandLogoUrl) { this.brandLogoUrl = brandLogoUrl; }
    public String getAttachedPromoVideosJson() { return attachedPromoVideosJson; }
    public void setAttachedPromoVideosJson(String attachedPromoVideosJson) { this.attachedPromoVideosJson = attachedPromoVideosJson; }
    public BigDecimal getAgreedAmount() { return agreedAmount; }
    public void setAgreedAmount(BigDecimal agreedAmount) { this.agreedAmount = agreedAmount; recalculateTotals(); }
    public BigDecimal getGstRate() { return gstRate; }
    public void setGstRate(BigDecimal gstRate) { this.gstRate = gstRate; recalculateTotals(); }
    public String getGstType() { return gstType; }
    public void setGstType(String gstType) { this.gstType = gstType; recalculateTotals(); }
    public BigDecimal getCgstAmount() { return cgstAmount; }
    public BigDecimal getSgstAmount() { return sgstAmount; }
    public BigDecimal getIgstAmount() { return igstAmount; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public BigDecimal getTotalAmountWithGst() { return totalAmountWithGst; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public void setAmountPaid(BigDecimal amountPaid) { this.amountPaid = amountPaid; recalculateTotals(); }
    public BigDecimal getRemainingBalance() { return remainingBalance; }
    public boolean isAdvancePaid() { return advancePaid; }
    public void setAdvancePaid(boolean advancePaid) { this.advancePaid = advancePaid; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isBrandSigned() { return brandSigned; }
    public void setBrandSigned(boolean brandSigned) { this.brandSigned = brandSigned; }
    public String getBrandSignedBy() { return brandSignedBy; }
    public void setBrandSignedBy(String brandSignedBy) { this.brandSignedBy = brandSignedBy; }
    public LocalDateTime getBrandSignedAt() { return brandSignedAt; }
    public void setBrandSignedAt(LocalDateTime brandSignedAt) { this.brandSignedAt = brandSignedAt; }
    public boolean isEventCompanySigned() { return eventCompanySigned; }
    public void setEventCompanySigned(boolean eventCompanySigned) { this.eventCompanySigned = eventCompanySigned; }
    public String getEventCompanySignedBy() { return eventCompanySignedBy; }
    public void setEventCompanySignedBy(String eventCompanySignedBy) { this.eventCompanySignedBy = eventCompanySignedBy; }
    public LocalDateTime getEventCompanySignedAt() { return eventCompanySignedAt; }
    public void setEventCompanySignedAt(LocalDateTime eventCompanySignedAt) { this.eventCompanySignedAt = eventCompanySignedAt; }
    public String getProofMediaUrl() { return proofMediaUrl; }
    public void setProofMediaUrl(String proofMediaUrl) { this.proofMediaUrl = proofMediaUrl; }
    public String getProofNotes() { return proofNotes; }
    public void setProofNotes(String proofNotes) { this.proofNotes = proofNotes; }
    public LocalDateTime getProofUploadedAt() { return proofUploadedAt; }
    public void setProofUploadedAt(LocalDateTime proofUploadedAt) { this.proofUploadedAt = proofUploadedAt; }
    public boolean isProofApproved() { return proofApproved; }
    public void setProofApproved(boolean proofApproved) { this.proofApproved = proofApproved; }
    public LocalDateTime getProofApprovedAt() { return proofApprovedAt; }
    public void setProofApprovedAt(LocalDateTime proofApprovedAt) { this.proofApprovedAt = proofApprovedAt; }
    public String getProofFeedbackNotes() { return proofFeedbackNotes; }
    public void setProofFeedbackNotes(String proofFeedbackNotes) { this.proofFeedbackNotes = proofFeedbackNotes; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public String getPaymentMode() { return paymentMode; }
    public void setPaymentMode(String paymentMode) { this.paymentMode = paymentMode; }
    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String paymentRef) { this.paymentRef = paymentRef; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public boolean isOfflineConfirmedByEventCompany() { return offlineConfirmedByEventCompany; }
    public void setOfflineConfirmedByEventCompany(boolean offlineConfirmedByEventCompany) { this.offlineConfirmedByEventCompany = offlineConfirmedByEventCompany; }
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
