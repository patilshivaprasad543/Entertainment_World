package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Multi-tenant contract between a Brand (Company) and a Professional.
 */
@Entity
@Table(name = "brand_professional_contracts")
public class BrandProfessionalContract {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long brandId;

    @Column(length = 40, unique = true)
    private String contractCode;

    @Column(nullable = false)
    private String brandName;

    @Column(nullable = false)
    private Long talentId;

    @Column(nullable = false)
    private String professionalName;

    private String professionalEmail;
    private Long professionalUserId;

    @Column(nullable = false, length = 60)
    private String templateType = "SERVICE_AGREEMENT";

    @Column(nullable = false, length = 220)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String scopeOfWork;

    @Column(columnDefinition = "TEXT")
    private String deliverables;

    @Column(columnDefinition = "TEXT")
    private String legalTerms;

    @Column(columnDefinition = "TEXT")
    private String terminationTerms;

    private LocalDate startDate;
    private LocalDate endDate;

    @Column(length = 40)
    private String renewalOption = "OPTIONAL";

    private LocalDate renewalUpToDate;

    @Column(precision = 14, scale = 2)
    private BigDecimal paymentAmount = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String paymentMilestones;

    @Column(nullable = false, length = 40)
    private String status = "DRAFT";

    @Column(length = 20)
    private String professionalSignatureType;

    @Column(columnDefinition = "TEXT")
    private String professionalSignatureData;

    private LocalDateTime professionalSignedAt;

    private String brandSignatureName;
    @Column(length = 20)
    private String brandSignatureType;
    @Column(columnDefinition = "TEXT")
    private String brandSignatureData;
    private LocalDateTime brandCountersignedAt;

    @Column(columnDefinition = "TEXT")
    private String revisionCommentsJson = "[]";

    @Column(columnDefinition = "TEXT")
    private String activityHistoryJson = "[]";

    private boolean notified7Days;
    private boolean notified1Day;
    private boolean notifiedExpired;
    private boolean disputeFrozen;
    private boolean requiresPhysicalShipment;

    @Column(length = 40)
    private String contractType = "PROFESSIONAL";

    @Column(length = 40)
    private String partyType = "PROFESSIONAL";

    @Column(length = 120)
    private String recipientId;

    @Column(length = 180)
    private String recipientName;

    @Column(columnDefinition = "TEXT")
    private String scopeOrTier;

    @Column(columnDefinition = "TEXT")
    private String eventName;

    @Column(columnDefinition = "TEXT")
    private String eventVenue;

    @Column(length = 120)
    private String eventCity;

    @Column(length = 120)
    private String eventDates;

    @Column(length = 40)
    private String counterpartyGstin;

    @Column(length = 80)
    private String sponsorshipTier;

    private BigDecimal baseAmount = BigDecimal.ZERO;
    private boolean gstAdded = false;
    private BigDecimal gstAmount = BigDecimal.ZERO;
    private boolean tdsDeducted = false;
    private BigDecimal tdsAmount = BigDecimal.ZERO;

    @Column(length = 40)
    private String payoutSplit = "50/50";

    private Integer payoutWindowDays = 7;

    @Column(length = 40)
    private String lateInterestPct = "1.5%/month";

    private Integer breachCureHours = 48;

    @Column(columnDefinition = "TEXT")
    private String refundTiersJson;

    @Column(columnDefinition = "TEXT")
    private String signedPdfUrl;

    @Column(columnDefinition = "TEXT")
    private String executionProofUrl;

    private boolean executionProofApproved = false;

    private Integer versionNumber = 1;

    @Column(length = 128)
    private String documentHash;

    private Long parentContractId;

    @Column(length = 30)
    private String paymentMethodChosen; // ONLINE_RAZORPAY, CASH

    @Column(length = 30)
    private String paymentSettlementStatus = "UNPAID"; // UNPAID, CASH_PENDING_MUTUAL, PARTIALLY_PAID, PAID

    private boolean cashPaidByBrand = false;
    private LocalDateTime cashPaidByBrandAt;

    private boolean cashPaidByProfessional = false;
    private LocalDateTime cashPaidByProfessionalAt;

    @Column(precision = 14, scale = 2)
    private BigDecimal cashPaidAmount;

    @Column(length = 500)
    private String cashPaymentNote;

    private Long settledPaymentRecordId;

    @Column(length = 120)
    private String settledRazorpayPaymentId;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getContractCode() { return contractCode; }
    public void setContractCode(String contractCode) { this.contractCode = contractCode; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public String getProfessionalName() { return professionalName; }
    public void setProfessionalName(String professionalName) { this.professionalName = professionalName; }
    public String getProfessionalEmail() { return professionalEmail; }
    public void setProfessionalEmail(String professionalEmail) { this.professionalEmail = professionalEmail; }
    public Long getProfessionalUserId() { return professionalUserId; }
    public void setProfessionalUserId(Long professionalUserId) { this.professionalUserId = professionalUserId; }
    public String getTemplateType() { return templateType; }
    public void setTemplateType(String templateType) { this.templateType = templateType; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getScopeOfWork() { return scopeOfWork; }
    public void setScopeOfWork(String scopeOfWork) { this.scopeOfWork = scopeOfWork; }
    public String getDeliverables() { return deliverables; }
    public void setDeliverables(String deliverables) { this.deliverables = deliverables; }
    public String getLegalTerms() { return legalTerms; }
    public void setLegalTerms(String legalTerms) { this.legalTerms = legalTerms; }
    public String getTerminationTerms() { return terminationTerms; }
    public void setTerminationTerms(String terminationTerms) { this.terminationTerms = terminationTerms; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getRenewalOption() { return renewalOption; }
    public void setRenewalOption(String renewalOption) { this.renewalOption = renewalOption; }
    public LocalDate getRenewalUpToDate() { return renewalUpToDate; }
    public void setRenewalUpToDate(LocalDate renewalUpToDate) { this.renewalUpToDate = renewalUpToDate; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public String getPaymentMilestones() { return paymentMilestones; }
    public void setPaymentMilestones(String paymentMilestones) { this.paymentMilestones = paymentMilestones; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getProfessionalSignatureType() { return professionalSignatureType; }
    public void setProfessionalSignatureType(String professionalSignatureType) { this.professionalSignatureType = professionalSignatureType; }
    public String getProfessionalSignatureData() { return professionalSignatureData; }
    public void setProfessionalSignatureData(String professionalSignatureData) { this.professionalSignatureData = professionalSignatureData; }
    public LocalDateTime getProfessionalSignedAt() { return professionalSignedAt; }
    public void setProfessionalSignedAt(LocalDateTime professionalSignedAt) { this.professionalSignedAt = professionalSignedAt; }
    public String getBrandSignatureName() { return brandSignatureName; }
    public void setBrandSignatureName(String brandSignatureName) { this.brandSignatureName = brandSignatureName; }
    public String getBrandSignatureType() { return brandSignatureType; }
    public void setBrandSignatureType(String brandSignatureType) { this.brandSignatureType = brandSignatureType; }
    public String getBrandSignatureData() { return brandSignatureData; }
    public void setBrandSignatureData(String brandSignatureData) { this.brandSignatureData = brandSignatureData; }
    public LocalDateTime getBrandCountersignedAt() { return brandCountersignedAt; }
    public void setBrandCountersignedAt(LocalDateTime brandCountersignedAt) { this.brandCountersignedAt = brandCountersignedAt; }
    public String getRevisionCommentsJson() { return revisionCommentsJson; }
    public void setRevisionCommentsJson(String revisionCommentsJson) { this.revisionCommentsJson = revisionCommentsJson; }
    public String getActivityHistoryJson() { return activityHistoryJson; }
    public void setActivityHistoryJson(String activityHistoryJson) { this.activityHistoryJson = activityHistoryJson; }
    public boolean isNotified7Days() { return notified7Days; }
    public void setNotified7Days(boolean notified7Days) { this.notified7Days = notified7Days; }
    public boolean isNotified1Day() { return notified1Day; }
    public void setNotified1Day(boolean notified1Day) { this.notified1Day = notified1Day; }
    public boolean isNotifiedExpired() { return notifiedExpired; }
    public void setNotifiedExpired(boolean notifiedExpired) { this.notifiedExpired = notifiedExpired; }
    public boolean isDisputeFrozen() { return disputeFrozen; }
    public void setDisputeFrozen(boolean disputeFrozen) { this.disputeFrozen = disputeFrozen; }
    public boolean isRequiresPhysicalShipment() { return requiresPhysicalShipment; }
    public void setRequiresPhysicalShipment(boolean requiresPhysicalShipment) { this.requiresPhysicalShipment = requiresPhysicalShipment; }

    public String getContractType() { return contractType; }
    public void setContractType(String contractType) { this.contractType = contractType; }

    public String getPartyType() { return partyType; }
    public void setPartyType(String partyType) { this.partyType = partyType; }

    public String getRecipientId() { return recipientId; }
    public void setRecipientId(String recipientId) { this.recipientId = recipientId; }

    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }

    public String getScopeOrTier() { return scopeOrTier; }
    public void setScopeOrTier(String scopeOrTier) { this.scopeOrTier = scopeOrTier; }

    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }

    public String getEventVenue() { return eventVenue; }
    public void setEventVenue(String eventVenue) { this.eventVenue = eventVenue; }

    public String getEventCity() { return eventCity; }
    public void setEventCity(String eventCity) { this.eventCity = eventCity; }

    public String getEventDates() { return eventDates; }
    public void setEventDates(String eventDates) { this.eventDates = eventDates; }

    public String getCounterpartyGstin() { return counterpartyGstin; }
    public void setCounterpartyGstin(String counterpartyGstin) { this.counterpartyGstin = counterpartyGstin; }

    public String getSponsorshipTier() { return sponsorshipTier; }
    public void setSponsorshipTier(String sponsorshipTier) { this.sponsorshipTier = sponsorshipTier; }

    public BigDecimal getBaseAmount() { return baseAmount; }
    public void setBaseAmount(BigDecimal baseAmount) { this.baseAmount = baseAmount; }

    public boolean isGstAdded() { return gstAdded; }
    public void setGstAdded(boolean gstAdded) { this.gstAdded = gstAdded; }

    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }

    public boolean isTdsDeducted() { return tdsDeducted; }
    public void setTdsDeducted(boolean tdsDeducted) { this.tdsDeducted = tdsDeducted; }

    public BigDecimal getTdsAmount() { return tdsAmount; }
    public void setTdsAmount(BigDecimal tdsAmount) { this.tdsAmount = tdsAmount; }

    public String getPayoutSplit() { return payoutSplit; }
    public void setPayoutSplit(String payoutSplit) { this.payoutSplit = payoutSplit; }

    public Integer getPayoutWindowDays() { return payoutWindowDays; }
    public void setPayoutWindowDays(Integer payoutWindowDays) { this.payoutWindowDays = payoutWindowDays; }

    public String getLateInterestPct() { return lateInterestPct; }
    public void setLateInterestPct(String lateInterestPct) { this.lateInterestPct = lateInterestPct; }

    public Integer getBreachCureHours() { return breachCureHours; }
    public void setBreachCureHours(Integer breachCureHours) { this.breachCureHours = breachCureHours; }

    public String getRefundTiersJson() { return refundTiersJson; }
    public void setRefundTiersJson(String refundTiersJson) { this.refundTiersJson = refundTiersJson; }

    public String getSignedPdfUrl() { return signedPdfUrl; }
    public void setSignedPdfUrl(String signedPdfUrl) { this.signedPdfUrl = signedPdfUrl; }

    public String getExecutionProofUrl() { return executionProofUrl; }
    public void setExecutionProofUrl(String executionProofUrl) { this.executionProofUrl = executionProofUrl; }

    public boolean isExecutionProofApproved() { return executionProofApproved; }
    public void setExecutionProofApproved(boolean executionProofApproved) { this.executionProofApproved = executionProofApproved; }
    public Integer getVersionNumber() { return versionNumber != null ? versionNumber : 1; }
    public void setVersionNumber(Integer versionNumber) { this.versionNumber = versionNumber; }
    public String getDocumentHash() { return documentHash; }
    public void setDocumentHash(String documentHash) { this.documentHash = documentHash; }
    public Long getParentContractId() { return parentContractId; }
    public void setParentContractId(Long parentContractId) { this.parentContractId = parentContractId; }
    public String getPaymentMethodChosen() { return paymentMethodChosen; }
    public void setPaymentMethodChosen(String paymentMethodChosen) { this.paymentMethodChosen = paymentMethodChosen; }
    public String getPaymentSettlementStatus() { return paymentSettlementStatus; }
    public void setPaymentSettlementStatus(String paymentSettlementStatus) { this.paymentSettlementStatus = paymentSettlementStatus; }
    public boolean isCashPaidByBrand() { return cashPaidByBrand; }
    public void setCashPaidByBrand(boolean cashPaidByBrand) { this.cashPaidByBrand = cashPaidByBrand; }
    public LocalDateTime getCashPaidByBrandAt() { return cashPaidByBrandAt; }
    public void setCashPaidByBrandAt(LocalDateTime cashPaidByBrandAt) { this.cashPaidByBrandAt = cashPaidByBrandAt; }
    public boolean isCashPaidByProfessional() { return cashPaidByProfessional; }
    public void setCashPaidByProfessional(boolean cashPaidByProfessional) { this.cashPaidByProfessional = cashPaidByProfessional; }
    public LocalDateTime getCashPaidByProfessionalAt() { return cashPaidByProfessionalAt; }
    public void setCashPaidByProfessionalAt(LocalDateTime cashPaidByProfessionalAt) { this.cashPaidByProfessionalAt = cashPaidByProfessionalAt; }
    public BigDecimal getCashPaidAmount() { return cashPaidAmount; }
    public void setCashPaidAmount(BigDecimal cashPaidAmount) { this.cashPaidAmount = cashPaidAmount; }
    public String getCashPaymentNote() { return cashPaymentNote; }
    public void setCashPaymentNote(String cashPaymentNote) { this.cashPaymentNote = cashPaymentNote; }
    public Long getSettledPaymentRecordId() { return settledPaymentRecordId; }
    public void setSettledPaymentRecordId(Long settledPaymentRecordId) { this.settledPaymentRecordId = settledPaymentRecordId; }
    public String getSettledRazorpayPaymentId() { return settledRazorpayPaymentId; }
    public void setSettledRazorpayPaymentId(String settledRazorpayPaymentId) { this.settledRazorpayPaymentId = settledRazorpayPaymentId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
