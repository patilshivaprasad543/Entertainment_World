package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "investment_requests", indexes = {
        @Index(name = "idx_ir_investor", columnList = "investor_user_id"),
        @Index(name = "idx_ir_company", columnList = "casting_company_id"),
        @Index(name = "idx_ir_project", columnList = "project_id")
})
public class InvestmentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String requestCode;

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

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal askAmount = BigDecimal.ZERO;

    @Column(length = 1500)
    private String proposedTerms;

    @Column(length = 3000)
    private String pitchMessage;

    @Column(nullable = false, length = 40)
    private String status = "PENDING"; // REQUEST_SENT, VIEWED, NDA_SIGNED, DEAL_ROOM_UNLOCKED, MEETING_SCHEDULED, TERM_SHEET_ISSUED, TERM_SHEET_ACCEPTED, PAYMENT_SUBMITTED, PAYMENT_CONFIRMED, SHARES_ALLOTTED, WITHDRAWN, REFUNDED, REJECTED, plus legacy PENDING/MORE_INFO_REQUESTED/ACCEPTED/DECLINED

    @Column(nullable = false, length = 24)
    private String priorityLevel = "NORMAL"; // NORMAL, HIGH (PRO), VIP (ENTERPRISE)

    @Column(nullable = false, length = 32)
    private String direction = "COMPANY_TO_INVESTOR"; // COMPANY_TO_INVESTOR, INVESTOR_TO_COMPANY

    @Column(length = 1500)
    private String investorResponseNote;

    @Column(name = "pas4_offer_letter_url", length = 500)
    private String pas4OfferLetterUrl;

    @Column(name = "allotment_deadline_date")
    private LocalDate allotmentDeadlineDate;

    @Column(name = "pas3_filing_url", length = 500)
    private String pas3FilingUrl;

    @Column(name = "share_certificate_url", length = 500)
    private String shareCertificateUrl;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public InvestmentRequest() {}

    public Long getId() { return id; }
    public String getRequestCode() { return requestCode; }
    public void setRequestCode(String requestCode) { this.requestCode = requestCode; }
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
    public BigDecimal getAskAmount() { return askAmount; }
    public void setAskAmount(BigDecimal askAmount) { this.askAmount = askAmount; }
    public String getProposedTerms() { return proposedTerms; }
    public void setProposedTerms(String proposedTerms) { this.proposedTerms = proposedTerms; }
    public String getPitchMessage() { return pitchMessage; }
    public void setPitchMessage(String pitchMessage) { this.pitchMessage = pitchMessage; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPriorityLevel() { return priorityLevel; }
    public void setPriorityLevel(String priorityLevel) { this.priorityLevel = priorityLevel; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getInvestorResponseNote() { return investorResponseNote; }
    public void setInvestorResponseNote(String investorResponseNote) { this.investorResponseNote = investorResponseNote; }
    public String getPas4OfferLetterUrl() { return pas4OfferLetterUrl; }
    public void setPas4OfferLetterUrl(String pas4OfferLetterUrl) { this.pas4OfferLetterUrl = pas4OfferLetterUrl; }
    public LocalDate getAllotmentDeadlineDate() { return allotmentDeadlineDate; }
    public void setAllotmentDeadlineDate(LocalDate allotmentDeadlineDate) { this.allotmentDeadlineDate = allotmentDeadlineDate; }
    public String getPas3FilingUrl() { return pas3FilingUrl; }
    public void setPas3FilingUrl(String pas3FilingUrl) { this.pas3FilingUrl = pas3FilingUrl; }
    public String getShareCertificateUrl() { return shareCertificateUrl; }
    public void setShareCertificateUrl(String shareCertificateUrl) { this.shareCertificateUrl = shareCertificateUrl; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
