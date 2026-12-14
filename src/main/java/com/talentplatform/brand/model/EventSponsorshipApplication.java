package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "event_sponsorship_applications", indexes = {
        @Index(name = "idx_esa_ref", columnList = "referenceCode"),
        @Index(name = "idx_esa_opp", columnList = "opportunityCode"),
        @Index(name = "idx_esa_brand_email", columnList = "brandEmail"),
        @Index(name = "idx_esa_org_email", columnList = "eventCompanyEmail")
})
public class EventSponsorshipApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String referenceCode;

    @Column(nullable = false, length = 40)
    private String opportunityCode;

    @Column(nullable = false, length = 200)
    private String eventTitle;

    @Column(length = 100)
    private String eventCategory;

    @Column(length = 120)
    private String eventCity;

    private LocalDate eventStartDate;

    private LocalDate eventEndDate;

    private Integer expectedFootfall;

    @Column(nullable = false, length = 180)
    private String eventCompanyName;

    @Column(nullable = false, length = 180)
    private String eventCompanyEmail;

    @Column(nullable = false, length = 180)
    private String brandCompanyName;

    @Column(nullable = false, length = 180)
    private String brandEmail;

    @Column(length = 600)
    private String brandLogoUrl;

    @Column(nullable = false, length = 60)
    private String selectedTier;

    @Column(length = 40)
    private String tierRateType = "INR";

    @Column(precision = 14, scale = 2)
    private BigDecimal tierRateInr;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String tierDeliverables;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String attachedPromoVideosJson;

    @Column(length = 1200)
    private String customDeliverableNotes;

    @Column(nullable = false, length = 40)
    private String status = "APPLIED";

    @Column(length = 30)
    private String paymentOption = "MILESTONE_50_50";

    @Column(length = 30)
    private String paymentStatus = "PENDING";

    @Column(length = 40)
    private String paymentMethod;

    @Column(length = 30)
    private String gstin;

    @Column(length = 50)
    private String invoiceNumber;

    @Column(precision = 14, scale = 2)
    private BigDecimal totalAmountInr;

    @Column(precision = 14, scale = 2)
    private BigDecimal advanceAmountInr;

    @Column(precision = 14, scale = 2)
    private BigDecimal advancePaidInr;

    @Column(length = 80)
    private String advancePaymentRef;

    private LocalDateTime advancePaidAt;

    @Column(precision = 14, scale = 2)
    private BigDecimal balanceAmountInr;

    @Column(precision = 14, scale = 2)
    private BigDecimal balancePaidInr;

    @Column(length = 80)
    private String balancePaymentRef;

    private LocalDateTime balancePaidAt;

    @Column(length = 500)
    private String barterDispatchNote;

    @Column(length = 120)
    private String barterTrackingNumber;

    private LocalDateTime barterDispatchedAt;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String proofFilesJson;

    @Column(length = 1000)
    private String proofNotes;

    private LocalDateTime proofUploadedAt;

    private Integer rating;

    @Column(length = 1000)
    private String feedback;

    private LocalDateTime ratedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public EventSponsorshipApplication() {
    }

    public Long getId() { return id; }

    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }

    public String getOpportunityCode() { return opportunityCode; }
    public void setOpportunityCode(String opportunityCode) { this.opportunityCode = opportunityCode; }

    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }

    public String getEventCategory() { return eventCategory; }
    public void setEventCategory(String eventCategory) { this.eventCategory = eventCategory; }

    public String getEventCity() { return eventCity; }
    public void setEventCity(String eventCity) { this.eventCity = eventCity; }

    public LocalDate getEventStartDate() { return eventStartDate; }
    public void setEventStartDate(LocalDate eventStartDate) { this.eventStartDate = eventStartDate; }

    public LocalDate getEventEndDate() { return eventEndDate; }
    public void setEventEndDate(LocalDate eventEndDate) { this.eventEndDate = eventEndDate; }

    public Integer getExpectedFootfall() { return expectedFootfall; }
    public void setExpectedFootfall(Integer expectedFootfall) { this.expectedFootfall = expectedFootfall; }

    public String getEventCompanyName() { return eventCompanyName; }
    public void setEventCompanyName(String eventCompanyName) { this.eventCompanyName = eventCompanyName; }

    public String getEventCompanyEmail() { return eventCompanyEmail; }
    public void setEventCompanyEmail(String eventCompanyEmail) { this.eventCompanyEmail = eventCompanyEmail; }

    public String getBrandCompanyName() { return brandCompanyName; }
    public void setBrandCompanyName(String brandCompanyName) { this.brandCompanyName = brandCompanyName; }

    public String getBrandEmail() { return brandEmail; }
    public void setBrandEmail(String brandEmail) { this.brandEmail = brandEmail; }

    public String getBrandLogoUrl() { return brandLogoUrl; }
    public void setBrandLogoUrl(String brandLogoUrl) { this.brandLogoUrl = brandLogoUrl; }

    public String getSelectedTier() { return selectedTier; }
    public void setSelectedTier(String selectedTier) { this.selectedTier = selectedTier; }

    public String getTierRateType() { return tierRateType; }
    public void setTierRateType(String tierRateType) { this.tierRateType = tierRateType; }

    public BigDecimal getTierRateInr() { return tierRateInr; }
    public void setTierRateInr(BigDecimal tierRateInr) { this.tierRateInr = tierRateInr; }

    public String getTierDeliverables() { return tierDeliverables; }
    public void setTierDeliverables(String tierDeliverables) { this.tierDeliverables = tierDeliverables; }

    public String getAttachedPromoVideosJson() { return attachedPromoVideosJson; }
    public void setAttachedPromoVideosJson(String attachedPromoVideosJson) { this.attachedPromoVideosJson = attachedPromoVideosJson; }

    public String getCustomDeliverableNotes() { return customDeliverableNotes; }
    public void setCustomDeliverableNotes(String customDeliverableNotes) { this.customDeliverableNotes = customDeliverableNotes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPaymentOption() { return paymentOption; }
    public void setPaymentOption(String paymentOption) { this.paymentOption = paymentOption; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }

    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }

    public BigDecimal getTotalAmountInr() { return totalAmountInr; }
    public void setTotalAmountInr(BigDecimal totalAmountInr) { this.totalAmountInr = totalAmountInr; }

    public BigDecimal getAdvanceAmountInr() { return advanceAmountInr; }
    public void setAdvanceAmountInr(BigDecimal advanceAmountInr) { this.advanceAmountInr = advanceAmountInr; }

    public BigDecimal getAdvancePaidInr() { return advancePaidInr; }
    public void setAdvancePaidInr(BigDecimal advancePaidInr) { this.advancePaidInr = advancePaidInr; }

    public String getAdvancePaymentRef() { return advancePaymentRef; }
    public void setAdvancePaymentRef(String advancePaymentRef) { this.advancePaymentRef = advancePaymentRef; }

    public LocalDateTime getAdvancePaidAt() { return advancePaidAt; }
    public void setAdvancePaidAt(LocalDateTime advancePaidAt) { this.advancePaidAt = advancePaidAt; }

    public BigDecimal getBalanceAmountInr() { return balanceAmountInr; }
    public void setBalanceAmountInr(BigDecimal balanceAmountInr) { this.balanceAmountInr = balanceAmountInr; }

    public BigDecimal getBalancePaidInr() { return balancePaidInr; }
    public void setBalancePaidInr(BigDecimal balancePaidInr) { this.balancePaidInr = balancePaidInr; }

    public String getBalancePaymentRef() { return balancePaymentRef; }
    public void setBalancePaymentRef(String balancePaymentRef) { this.balancePaymentRef = balancePaymentRef; }

    public LocalDateTime getBalancePaidAt() { return balancePaidAt; }
    public void setBalancePaidAt(LocalDateTime balancePaidAt) { this.balancePaidAt = balancePaidAt; }

    public String getBarterDispatchNote() { return barterDispatchNote; }
    public void setBarterDispatchNote(String barterDispatchNote) { this.barterDispatchNote = barterDispatchNote; }

    public String getBarterTrackingNumber() { return barterTrackingNumber; }
    public void setBarterTrackingNumber(String barterTrackingNumber) { this.barterTrackingNumber = barterTrackingNumber; }

    public LocalDateTime getBarterDispatchedAt() { return barterDispatchedAt; }
    public void setBarterDispatchedAt(LocalDateTime barterDispatchedAt) { this.barterDispatchedAt = barterDispatchedAt; }

    public String getProofFilesJson() { return proofFilesJson; }
    public void setProofFilesJson(String proofFilesJson) { this.proofFilesJson = proofFilesJson; }

    public String getProofNotes() { return proofNotes; }
    public void setProofNotes(String proofNotes) { this.proofNotes = proofNotes; }

    public LocalDateTime getProofUploadedAt() { return proofUploadedAt; }
    public void setProofUploadedAt(LocalDateTime proofUploadedAt) { this.proofUploadedAt = proofUploadedAt; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public String getFeedback() { return feedback; }
    public void setFeedback(String feedback) { this.feedback = feedback; }

    public LocalDateTime getRatedAt() { return ratedAt; }
    public void setRatedAt(LocalDateTime ratedAt) { this.ratedAt = ratedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
