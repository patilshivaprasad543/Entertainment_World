package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "investment_deals", indexes = {
        @Index(name = "idx_id_investor", columnList = "investor_user_id"),
        @Index(name = "idx_id_company", columnList = "casting_company_id"),
        @Index(name = "idx_id_project", columnList = "project_id")
})
public class InvestmentDeal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String dealCode;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "casting_company_id")
    private Long castingCompanyId;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    @Column(name = "production_project_id")
    private Long productionProjectId;

    @Column(name = "investor_user_id", nullable = false)
    private Long investorUserId;

    @Column(name = "investment_request_id")
    private Long investmentRequestId;

    @Column(nullable = false, length = 32)
    private String dealStage = "REQUEST_SENT"; // REQUEST_SENT, UNDER_REVIEW, NDA_SIGNED, INTEREST_EXPRESSED, DUE_DILIGENCE, TERM_SHEET, COMMITTED, FUNDED

    @Column(nullable = false, length = 24)
    private String priorityLevel = "NORMAL"; // NORMAL, HIGH, VIP

    @Column(nullable = false)
    private boolean ndaSigned = false;

    private LocalDateTime ndaSignedAt;

    @Column(columnDefinition = "TEXT")
    private String tranchesJson;

    @Column(precision = 6, scale = 2)
    private BigDecimal projectedRoiPercent;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal committedAmount = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    private BigDecimal actualReturnedAmount = BigDecimal.ZERO;

    @Column(length = 1500)
    private String agreedTerms;

    @Column(length = 200)
    private String termSheetTitle;

    @Column(precision = 6, scale = 2)
    private BigDecimal equityOrSharePercent;

    @Column(length = 120)
    private String recoupmentPriority;

    @Column(length = 2000)
    private String termSheetNotes;

    @Column(length = 32)
    private String termSheetStatus = "NONE"; // NONE, SENT, SIGNED

    private LocalDateTime termSheetSentAt;

    @Column(length = 150)
    private String termSheetSignedBy;

    private LocalDateTime termSheetSignedAt;

    @Column(length = 2000)
    private String notes;

    @Column(name = "pas4_offer_letter_url", length = 500)
    private String pas4OfferLetterUrl;

    @Column(name = "allotment_deadline_date")
    private java.time.LocalDate allotmentDeadlineDate;

    @Column(name = "pas3_filing_url", length = 500)
    private String pas3FilingUrl;

    @Column(name = "share_certificate_url", length = 500)
    private String shareCertificateUrl;

    @Column(name = "proposed_meeting_date", length = 32)
    private String proposedMeetingDate;

    @Column(name = "proposed_meeting_time", length = 32)
    private String proposedMeetingTime;

    @Column(name = "proposed_meeting_link", length = 500)
    private String proposedMeetingLink;

    @Column(name = "proposed_meeting_status", length = 32)
    private String proposedMeetingStatus;

    @Column(name = "withdrawal_reason", length = 500)
    private String withdrawalReason;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public InvestmentDeal() {}

    public Long getId() { return id; }
    public String getDealCode() { return dealCode; }
    public void setDealCode(String dealCode) { this.dealCode = dealCode; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }
    public Long getInvestorUserId() { return investorUserId; }
    public void setInvestorUserId(Long investorUserId) { this.investorUserId = investorUserId; }
    public Long getInvestmentRequestId() { return investmentRequestId; }
    public void setInvestmentRequestId(Long investmentRequestId) { this.investmentRequestId = investmentRequestId; }
    public String getDealStage() { return dealStage; }
    public void setDealStage(String dealStage) { this.dealStage = dealStage; }
    public String getPriorityLevel() { return priorityLevel; }
    public void setPriorityLevel(String priorityLevel) { this.priorityLevel = priorityLevel; }
    public boolean isNdaSigned() { return ndaSigned; }
    public void setNdaSigned(boolean ndaSigned) { this.ndaSigned = ndaSigned; }
    public LocalDateTime getNdaSignedAt() { return ndaSignedAt; }
    public void setNdaSignedAt(LocalDateTime ndaSignedAt) { this.ndaSignedAt = ndaSignedAt; }
    public String getTranchesJson() { return tranchesJson; }
    public void setTranchesJson(String tranchesJson) { this.tranchesJson = tranchesJson; }
    public BigDecimal getProjectedRoiPercent() { return projectedRoiPercent; }
    public void setProjectedRoiPercent(BigDecimal projectedRoiPercent) { this.projectedRoiPercent = projectedRoiPercent; }
    public BigDecimal getCommittedAmount() { return committedAmount; }
    public void setCommittedAmount(BigDecimal committedAmount) { this.committedAmount = committedAmount; }
    public BigDecimal getActualReturnedAmount() { return actualReturnedAmount; }
    public void setActualReturnedAmount(BigDecimal actualReturnedAmount) { this.actualReturnedAmount = actualReturnedAmount; }
    public String getAgreedTerms() { return agreedTerms; }
    public void setAgreedTerms(String agreedTerms) { this.agreedTerms = agreedTerms; }
    public String getTermSheetTitle() { return termSheetTitle; }
    public void setTermSheetTitle(String termSheetTitle) { this.termSheetTitle = termSheetTitle; }
    public BigDecimal getEquityOrSharePercent() { return equityOrSharePercent; }
    public void setEquityOrSharePercent(BigDecimal equityOrSharePercent) { this.equityOrSharePercent = equityOrSharePercent; }
    public String getRecoupmentPriority() { return recoupmentPriority; }
    public void setRecoupmentPriority(String recoupmentPriority) { this.recoupmentPriority = recoupmentPriority; }
    public String getTermSheetNotes() { return termSheetNotes; }
    public void setTermSheetNotes(String termSheetNotes) { this.termSheetNotes = termSheetNotes; }
    public String getTermSheetStatus() { return termSheetStatus; }
    public void setTermSheetStatus(String termSheetStatus) { this.termSheetStatus = termSheetStatus; }
    public LocalDateTime getTermSheetSentAt() { return termSheetSentAt; }
    public void setTermSheetSentAt(LocalDateTime termSheetSentAt) { this.termSheetSentAt = termSheetSentAt; }
    public String getTermSheetSignedBy() { return termSheetSignedBy; }
    public void setTermSheetSignedBy(String termSheetSignedBy) { this.termSheetSignedBy = termSheetSignedBy; }
    public LocalDateTime getTermSheetSignedAt() { return termSheetSignedAt; }
    public void setTermSheetSignedAt(LocalDateTime termSheetSignedAt) { this.termSheetSignedAt = termSheetSignedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getPas4OfferLetterUrl() { return pas4OfferLetterUrl; }
    public void setPas4OfferLetterUrl(String pas4OfferLetterUrl) { this.pas4OfferLetterUrl = pas4OfferLetterUrl; }
    public java.time.LocalDate getAllotmentDeadlineDate() { return allotmentDeadlineDate; }
    public void setAllotmentDeadlineDate(java.time.LocalDate allotmentDeadlineDate) { this.allotmentDeadlineDate = allotmentDeadlineDate; }
    public String getPas3FilingUrl() { return pas3FilingUrl; }
    public void setPas3FilingUrl(String pas3FilingUrl) { this.pas3FilingUrl = pas3FilingUrl; }
    public String getShareCertificateUrl() { return shareCertificateUrl; }
    public void setShareCertificateUrl(String shareCertificateUrl) { this.shareCertificateUrl = shareCertificateUrl; }
    public String getProposedMeetingDate() { return proposedMeetingDate; }
    public void setProposedMeetingDate(String proposedMeetingDate) { this.proposedMeetingDate = proposedMeetingDate; }
    public String getProposedMeetingTime() { return proposedMeetingTime; }
    public void setProposedMeetingTime(String proposedMeetingTime) { this.proposedMeetingTime = proposedMeetingTime; }
    public String getProposedMeetingLink() { return proposedMeetingLink; }
    public void setProposedMeetingLink(String proposedMeetingLink) { this.proposedMeetingLink = proposedMeetingLink; }
    public String getProposedMeetingStatus() { return proposedMeetingStatus; }
    public void setProposedMeetingStatus(String proposedMeetingStatus) { this.proposedMeetingStatus = proposedMeetingStatus; }
    public String getWithdrawalReason() { return withdrawalReason; }
    public void setWithdrawalReason(String withdrawalReason) { this.withdrawalReason = withdrawalReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
