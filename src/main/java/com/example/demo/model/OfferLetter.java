package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_offer_letters", indexes = {
        @Index(name = "idx_frol_req", columnList = "face_request_id"),
        @Index(name = "idx_frol_sp", columnList = "shortlisted_profile_id"),
        @Index(name = "idx_frol_ph", columnList = "production_house_id"),
        @Index(name = "idx_frol_artist", columnList = "artist_id"),
        @Index(name = "idx_frol_status", columnList = "status")
})
public class OfferLetter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String offerNumber;

    @Column(nullable = false)
    private int version = 1;

    private Long parentOfferId;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "shortlisted_profile_id", nullable = false)
    private Long shortlistedProfileId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "casting_company_id", nullable = false)
    private Long castingCompanyId;

    @Column(name = "artist_id", nullable = false)
    private Long artistId;

    @Column(name = "character_id")
    private Long characterId;

    @Column(length = 220)
    private String projectName;

    @Column(length = 160)
    private String roleName;

    @Column(length = 160)
    private String actorName;

    @Column(nullable = false, length = 30)
    private String offerType = "PER_PROJECT"; // DAY_RATE, PER_PROJECT, PER_EPISODE

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal feeAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private int unitCount = 1;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal totalFeeAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 10)
    private String currency = "INR";

    @Column(precision = 14, scale = 2)
    private BigDecimal advanceAmount = BigDecimal.ZERO;

    @Column(precision = 6, scale = 2)
    private BigDecimal advancePercent = BigDecimal.ZERO;

    private LocalDate balanceDueDate;

    @Column(nullable = false)
    private boolean tdsApplicable = true;

    @Column(precision = 6, scale = 2)
    private BigDecimal tdsRatePercent = BigDecimal.ZERO;

    private LocalDate shootStartDate;
    private LocalDate shootEndDate;

    @Column(length = 220)
    private String shootLocation;

    @Column(length = 60)
    private String callTime;

    @Column(length = 80)
    private String workingHours;

    @Column(length = 1000)
    private String overtimeTravelStayFoodTerms;

    @Column(length = 1500)
    private String cancellationKillFeeTerms;

    @Column(length = 1500)
    private String usageRightsTerms;

    @Column(length = 1000)
    private String creditTerms;

    @Column(length = 1500)
    private String confidentialityTerms;

    @Column(length = 2000)
    private String notes;

    @Column(length = 300)
    private String attachmentPath;

    private LocalDate validUntil;

    @Column(nullable = false, length = 30)
    private String status = "DRAFT"; // DRAFT, SENT, ACCEPTED, DECLINED, CHANGE_REQUESTED, EXPIRED, SUPERSEDED

    @Column(length = 1500)
    private String actorComment;

    private LocalDateTime sentAt;
    private LocalDateTime expiryReminderSentAt;
    private LocalDateTime expiredAt;
    private LocalDateTime respondedAt;
    private LocalDateTime lockedAt;

    private Long generatedAgreementId;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getOfferNumber() { return offerNumber; }
    public void setOfferNumber(String offerNumber) { this.offerNumber = offerNumber; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public Long getParentOfferId() { return parentOfferId; }
    public void setParentOfferId(Long parentOfferId) { this.parentOfferId = parentOfferId; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getShortlistedProfileId() { return shortlistedProfileId; }
    public void setShortlistedProfileId(Long shortlistedProfileId) { this.shortlistedProfileId = shortlistedProfileId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }
    public Long getCharacterId() { return characterId; }
    public void setCharacterId(Long characterId) { this.characterId = characterId; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getOfferType() { return offerType; }
    public void setOfferType(String offerType) { this.offerType = offerType; }
    public BigDecimal getFeeAmount() { return feeAmount; }
    public void setFeeAmount(BigDecimal feeAmount) { this.feeAmount = feeAmount; }
    public int getUnitCount() { return unitCount; }
    public void setUnitCount(int unitCount) { this.unitCount = unitCount; }
    public BigDecimal getTotalFeeAmount() { return totalFeeAmount; }
    public void setTotalFeeAmount(BigDecimal totalFeeAmount) { this.totalFeeAmount = totalFeeAmount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getAdvanceAmount() { return advanceAmount; }
    public void setAdvanceAmount(BigDecimal advanceAmount) { this.advanceAmount = advanceAmount; }
    public BigDecimal getAdvancePercent() { return advancePercent; }
    public void setAdvancePercent(BigDecimal advancePercent) { this.advancePercent = advancePercent; }
    public LocalDate getBalanceDueDate() { return balanceDueDate; }
    public void setBalanceDueDate(LocalDate balanceDueDate) { this.balanceDueDate = balanceDueDate; }
    public boolean isTdsApplicable() { return tdsApplicable; }
    public void setTdsApplicable(boolean tdsApplicable) { this.tdsApplicable = tdsApplicable; }
    public BigDecimal getTdsRatePercent() { return tdsRatePercent; }
    public void setTdsRatePercent(BigDecimal tdsRatePercent) { this.tdsRatePercent = tdsRatePercent; }
    public LocalDate getShootStartDate() { return shootStartDate; }
    public void setShootStartDate(LocalDate shootStartDate) { this.shootStartDate = shootStartDate; }
    public LocalDate getShootEndDate() { return shootEndDate; }
    public void setShootEndDate(LocalDate shootEndDate) { this.shootEndDate = shootEndDate; }
    public String getShootLocation() { return shootLocation; }
    public void setShootLocation(String shootLocation) { this.shootLocation = shootLocation; }
    public String getCallTime() { return callTime; }
    public void setCallTime(String callTime) { this.callTime = callTime; }
    public String getWorkingHours() { return workingHours; }
    public void setWorkingHours(String workingHours) { this.workingHours = workingHours; }
    public String getOvertimeTravelStayFoodTerms() { return overtimeTravelStayFoodTerms; }
    public void setOvertimeTravelStayFoodTerms(String overtimeTravelStayFoodTerms) { this.overtimeTravelStayFoodTerms = overtimeTravelStayFoodTerms; }
    public String getCancellationKillFeeTerms() { return cancellationKillFeeTerms; }
    public void setCancellationKillFeeTerms(String cancellationKillFeeTerms) { this.cancellationKillFeeTerms = cancellationKillFeeTerms; }
    public String getUsageRightsTerms() { return usageRightsTerms; }
    public void setUsageRightsTerms(String usageRightsTerms) { this.usageRightsTerms = usageRightsTerms; }
    public String getCreditTerms() { return creditTerms; }
    public void setCreditTerms(String creditTerms) { this.creditTerms = creditTerms; }
    public String getConfidentialityTerms() { return confidentialityTerms; }
    public void setConfidentialityTerms(String confidentialityTerms) { this.confidentialityTerms = confidentialityTerms; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getAttachmentPath() { return attachmentPath; }
    public void setAttachmentPath(String attachmentPath) { this.attachmentPath = attachmentPath; }
    public LocalDate getValidUntil() { return validUntil; }
    public void setValidUntil(LocalDate validUntil) { this.validUntil = validUntil; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getActorComment() { return actorComment; }
    public void setActorComment(String actorComment) { this.actorComment = actorComment; }
    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    public LocalDateTime getExpiryReminderSentAt() { return expiryReminderSentAt; }
    public void setExpiryReminderSentAt(LocalDateTime expiryReminderSentAt) { this.expiryReminderSentAt = expiryReminderSentAt; }
    public LocalDateTime getExpiredAt() { return expiredAt; }
    public void setExpiredAt(LocalDateTime expiredAt) { this.expiredAt = expiredAt; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
    public LocalDateTime getLockedAt() { return lockedAt; }
    public void setLockedAt(LocalDateTime lockedAt) { this.lockedAt = lockedAt; }
    public Long getGeneratedAgreementId() { return generatedAgreementId; }
    public void setGeneratedAgreementId(Long generatedAgreementId) { this.generatedAgreementId = generatedAgreementId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
