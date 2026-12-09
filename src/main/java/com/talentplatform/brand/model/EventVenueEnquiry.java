package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "event_venue_enquiries", indexes = {
        @Index(name = "idx_eve_brand_id", columnList = "brandId"),
        @Index(name = "idx_eve_company_email", columnList = "eventCompanyEmail")
})
public class EventVenueEnquiry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String enquiryCode;

    @Column(nullable = false)
    private Long brandId;

    @Column(nullable = false, length = 180)
    private String brandName;

    @Column(nullable = false, length = 180)
    private String brandEmail;

    @Column(length = 40)
    private String brandPhone;

    @Column(length = 140)
    private String brandContactPerson;

    @Column(nullable = false, length = 180)
    private String eventCompanyName;

    @Column(nullable = false, length = 180)
    private String eventCompanyEmail;

    @Column(length = 120)
    private String eventCompanyCity;

    @Column(nullable = false, length = 80)
    private String serviceType;

    @Column(length = 220)
    private String selectedVenueName;

    @Column(length = 600)
    private String eventTypes;

    @Column(length = 300)
    private String placeLocality;

    private LocalDate startDate;
    private LocalDate endDate;

    @Column(length = 30)
    private String startTime;

    @Column(length = 30)
    private String endTime;

    @Column(length = 40)
    private String setupBufferHours;

    @Column(precision = 14, scale = 2)
    private BigDecimal budgetAmount;

    @Column(length = 12)
    private String currency = "INR";

    @Column(length = 40)
    private String rateUnit = "Full Event";

    private Integer expectedGuests;

    @Column(length = 1200)
    private String supportNeeded;

    @Column(columnDefinition = "TEXT")
    private String attachedPromoVideosJson;

    @Column(length = 2000)
    private String additionalNotes;

    @Column(nullable = false, length = 40)
    private String status = "Enquiry Sent";

    @Column(precision = 14, scale = 2)
    private BigDecimal quoteAmount;

    @Column(length = 40)
    private String quoteUnit;

    @Column(length = 1200)
    private String quoteNotes;

    private LocalDateTime quotedAt;
    private LocalDateTime approvedAt;

    private Integer rating;

    @Column(length = 1500)
    private String feedback;

    private LocalDateTime ratedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }

    public String getEnquiryCode() { return enquiryCode; }
    public void setEnquiryCode(String enquiryCode) { this.enquiryCode = enquiryCode; }

    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }

    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }

    public String getBrandEmail() { return brandEmail; }
    public void setBrandEmail(String brandEmail) { this.brandEmail = brandEmail; }

    public String getBrandPhone() { return brandPhone; }
    public void setBrandPhone(String brandPhone) { this.brandPhone = brandPhone; }

    public String getBrandContactPerson() { return brandContactPerson; }
    public void setBrandContactPerson(String brandContactPerson) { this.brandContactPerson = brandContactPerson; }

    public String getEventCompanyName() { return eventCompanyName; }
    public void setEventCompanyName(String eventCompanyName) { this.eventCompanyName = eventCompanyName; }

    public String getEventCompanyEmail() { return eventCompanyEmail; }
    public void setEventCompanyEmail(String eventCompanyEmail) { this.eventCompanyEmail = eventCompanyEmail; }

    public String getEventCompanyCity() { return eventCompanyCity; }
    public void setEventCompanyCity(String eventCompanyCity) { this.eventCompanyCity = eventCompanyCity; }

    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }

    public String getSelectedVenueName() { return selectedVenueName; }
    public void setSelectedVenueName(String selectedVenueName) { this.selectedVenueName = selectedVenueName; }

    public String getEventTypes() { return eventTypes; }
    public void setEventTypes(String eventTypes) { this.eventTypes = eventTypes; }

    public String getPlaceLocality() { return placeLocality; }
    public void setPlaceLocality(String placeLocality) { this.placeLocality = placeLocality; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getSetupBufferHours() { return setupBufferHours; }
    public void setSetupBufferHours(String setupBufferHours) { this.setupBufferHours = setupBufferHours; }

    public BigDecimal getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(BigDecimal budgetAmount) { this.budgetAmount = budgetAmount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getRateUnit() { return rateUnit; }
    public void setRateUnit(String rateUnit) { this.rateUnit = rateUnit; }

    public Integer getExpectedGuests() { return expectedGuests; }
    public void setExpectedGuests(Integer expectedGuests) { this.expectedGuests = expectedGuests; }

    public String getSupportNeeded() { return supportNeeded; }
    public void setSupportNeeded(String supportNeeded) { this.supportNeeded = supportNeeded; }

    public String getAttachedPromoVideosJson() { return attachedPromoVideosJson; }
    public void setAttachedPromoVideosJson(String attachedPromoVideosJson) { this.attachedPromoVideosJson = attachedPromoVideosJson; }

    public String getAdditionalNotes() { return additionalNotes; }
    public void setAdditionalNotes(String additionalNotes) { this.additionalNotes = additionalNotes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getQuoteAmount() { return quoteAmount; }
    public void setQuoteAmount(BigDecimal quoteAmount) { this.quoteAmount = quoteAmount; }

    public String getQuoteUnit() { return quoteUnit; }
    public void setQuoteUnit(String quoteUnit) { this.quoteUnit = quoteUnit; }

    public String getQuoteNotes() { return quoteNotes; }
    public void setQuoteNotes(String quoteNotes) { this.quoteNotes = quoteNotes; }

    public LocalDateTime getQuotedAt() { return quotedAt; }
    public void setQuotedAt(LocalDateTime quotedAt) { this.quotedAt = quotedAt; }

    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }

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
