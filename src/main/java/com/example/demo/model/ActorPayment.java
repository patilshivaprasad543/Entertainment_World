package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_actor_payments", indexes = {
        @Index(name = "idx_frap_req", columnList = "face_request_id"),
        @Index(name = "idx_frap_pr", columnList = "payment_request_id"),
        @Index(name = "idx_frap_artist", columnList = "artist_id"),
        @Index(name = "idx_frap_status", columnList = "status"),
        @Index(name = "idx_frap_sp", columnList = "shortlisted_profile_id")
})
public class ActorPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String paymentCode;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(name = "payment_request_id", nullable = true)
    private Long paymentRequestId;

    @Column(name = "shortlisted_profile_id", nullable = false)
    private Long shortlistedProfileId;

    @Column(name = "artist_id", nullable = false)
    private Long artistId;

    @Column(nullable = false)
    private Long characterId;

    @Column(nullable = false)
    private Long productionHouseId;

    @Column(nullable = false)
    private Long castingCompanyId;

    @Column(nullable = false, length = 160)
    private String actorName;

    @Column(nullable = false, length = 160)
    private String characterName;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal grossAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean tdsApplicable = false;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal tdsRatePercent = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal tdsAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal netPayableAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Column(length = 40)
    private String paymentMethod; // NEFT, IMPS, RTGS, UPI, CHEQUE, MANUAL

    private LocalDate paymentDate;

    @Column(length = 120)
    private String referenceId;

    @Column(length = 260)
    private String encryptedReceiptPath;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false, length = 40)
    private String status = "PENDING"; // PENDING, OVERDUE, PAID, RECEIVED_BY_ACTOR, NOT_RECEIVED_DISPUTED, CANCELLED, REFUNDED, REPLACED

    private LocalDateTime dueAt;

    private LocalDateTime overdueMarkedAt;

    private LocalDateTime lastReminderAt;

    @Column(nullable = false)
    private int reminderCount = 0;

    private LocalDateTime paidAt;

    @Column(length = 160)
    private String paidByName;

    @Column(nullable = false, length = 30)
    private String actorConfirmationStatus = "PENDING"; // PENDING, RECEIVED, NOT_RECEIVED

    private LocalDateTime actorConfirmedAt;

    @Column(length = 1000)
    private String actorFeedbackNote;

    @Column(nullable = false, length = 30)
    private String payerRole = "PRODUCTION_HOUSE"; // PRODUCTION_HOUSE or CASTING_COMPANY

    private Long offerLetterId;

    @Column(nullable = false, length = 20)
    private String paymentStage = "ADVANCE"; // ADVANCE or BALANCE

    private LocalDate balanceDueDate;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getPaymentCode() { return paymentCode; }
    public void setPaymentCode(String paymentCode) { this.paymentCode = paymentCode; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getPaymentRequestId() { return paymentRequestId; }
    public void setPaymentRequestId(Long paymentRequestId) { this.paymentRequestId = paymentRequestId; }
    public Long getShortlistedProfileId() { return shortlistedProfileId; }
    public void setShortlistedProfileId(Long shortlistedProfileId) { this.shortlistedProfileId = shortlistedProfileId; }
    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }
    public Long getCharacterId() { return characterId; }
    public void setCharacterId(Long characterId) { this.characterId = characterId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getCharacterName() { return characterName; }
    public void setCharacterName(String characterName) { this.characterName = characterName; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public boolean isTdsApplicable() { return tdsApplicable; }
    public void setTdsApplicable(boolean tdsApplicable) { this.tdsApplicable = tdsApplicable; }
    public BigDecimal getTdsRatePercent() { return tdsRatePercent; }
    public void setTdsRatePercent(BigDecimal tdsRatePercent) { this.tdsRatePercent = tdsRatePercent; }
    public BigDecimal getTdsAmount() { return tdsAmount; }
    public void setTdsAmount(BigDecimal tdsAmount) { this.tdsAmount = tdsAmount; }
    public BigDecimal getNetPayableAmount() { return netPayableAmount; }
    public void setNetPayableAmount(BigDecimal netPayableAmount) { this.netPayableAmount = netPayableAmount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    public String getEncryptedReceiptPath() { return encryptedReceiptPath; }
    public void setEncryptedReceiptPath(String encryptedReceiptPath) { this.encryptedReceiptPath = encryptedReceiptPath; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getDueAt() { return dueAt; }
    public void setDueAt(LocalDateTime dueAt) { this.dueAt = dueAt; }
    public LocalDateTime getOverdueMarkedAt() { return overdueMarkedAt; }
    public void setOverdueMarkedAt(LocalDateTime overdueMarkedAt) { this.overdueMarkedAt = overdueMarkedAt; }
    public LocalDateTime getLastReminderAt() { return lastReminderAt; }
    public void setLastReminderAt(LocalDateTime lastReminderAt) { this.lastReminderAt = lastReminderAt; }
    public int getReminderCount() { return reminderCount; }
    public void setReminderCount(int reminderCount) { this.reminderCount = reminderCount; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public String getPaidByName() { return paidByName; }
    public void setPaidByName(String paidByName) { this.paidByName = paidByName; }
    public String getActorConfirmationStatus() { return actorConfirmationStatus; }
    public void setActorConfirmationStatus(String actorConfirmationStatus) { this.actorConfirmationStatus = actorConfirmationStatus; }
    public LocalDateTime getActorConfirmedAt() { return actorConfirmedAt; }
    public void setActorConfirmedAt(LocalDateTime actorConfirmedAt) { this.actorConfirmedAt = actorConfirmedAt; }
    public String getActorFeedbackNote() { return actorFeedbackNote; }
    public void setActorFeedbackNote(String actorFeedbackNote) { this.actorFeedbackNote = actorFeedbackNote; }
    public String getPayerRole() { return payerRole == null ? "PRODUCTION_HOUSE" : payerRole; }
    public void setPayerRole(String payerRole) { this.payerRole = payerRole; }
    public Long getOfferLetterId() { return offerLetterId; }
    public void setOfferLetterId(Long offerLetterId) { this.offerLetterId = offerLetterId; }
    public String getPaymentStage() { return paymentStage == null ? "ADVANCE" : paymentStage; }
    public void setPaymentStage(String paymentStage) { this.paymentStage = paymentStage; }
    public LocalDate getBalanceDueDate() { return balanceDueDate; }
    public void setBalanceDueDate(LocalDate balanceDueDate) { this.balanceDueDate = balanceDueDate; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
