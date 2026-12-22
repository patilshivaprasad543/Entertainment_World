package com.example.demo.model;

import in.sp.main.entity.CastingCompany;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_requests", indexes = {
        @Index(name = "idx_fr_ph", columnList = "production_house_id"),
        @Index(name = "idx_fr_cc", columnList = "casting_company_id"),
        @Index(name = "idx_fr_status", columnList = "status")
})
public class FaceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String requestCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_house_id", nullable = false)
    private ProductionHouse productionHouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "casting_company_id", nullable = false)
    private CastingCompany castingCompany;

    @Column(nullable = false, length = 220)
    private String projectName;

    @Column(nullable = false, length = 60)
    private String projectType; // Film, Web Series, Ad

    @Column(columnDefinition = "TEXT")
    private String synopsis;

    @Column(length = 180)
    private String language;

    @Column(length = 220)
    private String shootLocation;

    private LocalDate auditionStartDate;
    private LocalDate auditionEndDate;
    private LocalDate shootStartDate;
    private LocalDate shootEndDate;

    @Column(columnDefinition = "TEXT")
    private String referenceFilesJson; // Optional reference images or script pages (with visibility metadata)

    @Column(length = 2000)
    private String notes;

    @Column(nullable = false, length = 40)
    private String status = "SENT"; // SENT, ACCEPTED, REJECTED, CASTING_CALL_LIVE, AUDITIONS_IN_PROGRESS, PROFILES_SHARED, CONFIRMATION_SENT, BOOKING_IN_PROGRESS, COMPLETED, CANCELLED

    @Column(length = 1000)
    private String rejectionReason;

    private Boolean selectedListSubmitted = false;
    private LocalDateTime selectedListSubmittedAt;

    private LocalDateTime castingViewedAt;
    @Column(length = 160)
    private String castingViewedBy;
    private LocalDateTime castingRespondedAt;
    private LocalDateTime castingCallPublishedAt;
    private LocalDateTime auditionsStartedAt;
    private LocalDateTime profilesSharedAt;
    private LocalDateTime confirmationSentAt;
    private LocalDateTime bookingStartedAt;
    private LocalDateTime completedAt;

    private LocalDateTime cancelledAt;

    @Column(length = 1000)
    private String cancellationReason;

    @Column(length = 40)
    private String cancelledByRole;

    @Column(precision = 14, scale = 2)
    private java.math.BigDecimal cancellationRefundAmount;

    @Column(nullable = false, length = 30)
    private String paymentModel = "CONTACT_RELEASE"; // CONTACT_RELEASE or LEGACY_ESCROW

    @Column(nullable = false)
    private boolean antiBypassAccepted = false;

    private LocalDateTime antiBypassAcceptedAt;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRequestCode() { return requestCode; }
    public void setRequestCode(String requestCode) { this.requestCode = requestCode; }

    public ProductionHouse getProductionHouse() { return productionHouse; }
    public void setProductionHouse(ProductionHouse productionHouse) { this.productionHouse = productionHouse; }

    public CastingCompany getCastingCompany() { return castingCompany; }
    public void setCastingCompany(CastingCompany castingCompany) { this.castingCompany = castingCompany; }

    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }

    public String getProjectType() { return projectType; }
    public void setProjectType(String projectType) { this.projectType = projectType; }

    public String getSynopsis() { return synopsis; }
    public void setSynopsis(String synopsis) { this.synopsis = synopsis; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getShootLocation() { return shootLocation; }
    public void setShootLocation(String shootLocation) { this.shootLocation = shootLocation; }

    public LocalDate getAuditionStartDate() { return auditionStartDate; }
    public void setAuditionStartDate(LocalDate auditionStartDate) { this.auditionStartDate = auditionStartDate; }

    public LocalDate getAuditionEndDate() { return auditionEndDate; }
    public void setAuditionEndDate(LocalDate auditionEndDate) { this.auditionEndDate = auditionEndDate; }

    public LocalDate getShootStartDate() { return shootStartDate; }
    public void setShootStartDate(LocalDate shootStartDate) { this.shootStartDate = shootStartDate; }

    public LocalDate getShootEndDate() { return shootEndDate; }
    public void setShootEndDate(LocalDate shootEndDate) { this.shootEndDate = shootEndDate; }

    public String getReferenceFilesJson() { return referenceFilesJson; }
    public void setReferenceFilesJson(String referenceFilesJson) { this.referenceFilesJson = referenceFilesJson; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public boolean isSelectedListSubmitted() { return Boolean.TRUE.equals(selectedListSubmitted); }
    public void setSelectedListSubmitted(Boolean selectedListSubmitted) { this.selectedListSubmitted = Boolean.TRUE.equals(selectedListSubmitted); }

    public LocalDateTime getSelectedListSubmittedAt() { return selectedListSubmittedAt; }
    public void setSelectedListSubmittedAt(LocalDateTime selectedListSubmittedAt) { this.selectedListSubmittedAt = selectedListSubmittedAt; }

    public LocalDateTime getCastingViewedAt() { return castingViewedAt; }
    public void setCastingViewedAt(LocalDateTime castingViewedAt) { this.castingViewedAt = castingViewedAt; }

    public String getCastingViewedBy() { return castingViewedBy; }
    public void setCastingViewedBy(String castingViewedBy) { this.castingViewedBy = castingViewedBy; }

    public LocalDateTime getCastingRespondedAt() { return castingRespondedAt; }
    public void setCastingRespondedAt(LocalDateTime castingRespondedAt) { this.castingRespondedAt = castingRespondedAt; }

    public LocalDateTime getCastingCallPublishedAt() { return castingCallPublishedAt; }
    public void setCastingCallPublishedAt(LocalDateTime castingCallPublishedAt) { this.castingCallPublishedAt = castingCallPublishedAt; }

    public LocalDateTime getAuditionsStartedAt() { return auditionsStartedAt; }
    public void setAuditionsStartedAt(LocalDateTime auditionsStartedAt) { this.auditionsStartedAt = auditionsStartedAt; }

    public LocalDateTime getProfilesSharedAt() { return profilesSharedAt; }
    public void setProfilesSharedAt(LocalDateTime profilesSharedAt) { this.profilesSharedAt = profilesSharedAt; }

    public LocalDateTime getConfirmationSentAt() { return confirmationSentAt; }
    public void setConfirmationSentAt(LocalDateTime confirmationSentAt) { this.confirmationSentAt = confirmationSentAt; }

    public LocalDateTime getBookingStartedAt() { return bookingStartedAt; }
    public void setBookingStartedAt(LocalDateTime bookingStartedAt) { this.bookingStartedAt = bookingStartedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }

    public String getCancellationReason() { return cancellationReason; }
    public void setCancellationReason(String cancellationReason) { this.cancellationReason = cancellationReason; }

    public String getCancelledByRole() { return cancelledByRole; }
    public void setCancelledByRole(String cancelledByRole) { this.cancelledByRole = cancelledByRole; }

    public java.math.BigDecimal getCancellationRefundAmount() { return cancellationRefundAmount; }
    public void setCancellationRefundAmount(java.math.BigDecimal cancellationRefundAmount) { this.cancellationRefundAmount = cancellationRefundAmount; }

    public String getPaymentModel() { return paymentModel == null ? "CONTACT_RELEASE" : paymentModel; }
    public void setPaymentModel(String paymentModel) { this.paymentModel = paymentModel; }

    public boolean isAntiBypassAccepted() { return antiBypassAccepted; }
    public void setAntiBypassAccepted(boolean antiBypassAccepted) { this.antiBypassAccepted = antiBypassAccepted; }

    public LocalDateTime getAntiBypassAcceptedAt() { return antiBypassAcceptedAt; }
    public void setAntiBypassAcceptedAt(LocalDateTime antiBypassAcceptedAt) { this.antiBypassAcceptedAt = antiBypassAcceptedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
