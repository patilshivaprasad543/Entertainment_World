package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_agreements", indexes = {
        @Index(name = "idx_bph_agr_req", columnList = "request_id")
})
public class BphAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(nullable = false)
    private Integer version = 1;

    @Column(nullable = false)
    private boolean currentVersion = true;

    @Column(nullable = false, length = 40)
    private String status = "PENDING_ACCEPTANCE"; // PENDING_ACCEPTANCE | PARTIALLY_ACCEPTED | SIGNED | SUPERSEDED

    @Column(precision = 14, scale = 2)
    private BigDecimal totalPrice;

    @Column(nullable = false)
    private Integer revisionsIncluded = 2;

    // 8 required agreement sections (auto-generated)
    @Column(columnDefinition = "TEXT")
    private String brandAndPhDetails;

    @Column(columnDefinition = "TEXT")
    private String deliverablesAndSpecs;

    @Column(columnDefinition = "TEXT")
    private String timelineAndMilestones;

    @Column(columnDefinition = "TEXT")
    private String priceAndPaymentSchedule;

    @Column(columnDefinition = "TEXT")
    private String revisionTerms;

    @Column(columnDefinition = "TEXT")
    private String usageRightsOwnershipTerritory;

    @Column(columnDefinition = "TEXT")
    private String cancellationDelayRefundTerms;

    @Column(columnDefinition = "TEXT")
    private String disputeHandlingTerms;

    @Column(length = 600)
    private String changeSummary;

    @Column(nullable = false)
    private boolean brandAccepted = false;

    private LocalDateTime brandAcceptedAt;

    @Column(length = 180)
    private String brandAcceptedBy;

    @Column(length = 180)
    private String brandSignatureName;

    @Column(columnDefinition = "LONGTEXT")
    private String brandSignatureData;

    @Column(nullable = false)
    private boolean phAccepted = false;

    private LocalDateTime phAcceptedAt;

    @Column(length = 180)
    private String phAcceptedBy;

    @Column(length = 180)
    private String phSignatureName;

    @Column(columnDefinition = "LONGTEXT")
    private String phSignatureData;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public boolean isCurrentVersion() { return currentVersion; }
    public void setCurrentVersion(boolean currentVersion) { this.currentVersion = currentVersion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public void setTotalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; }
    public Integer getRevisionsIncluded() { return revisionsIncluded; }
    public void setRevisionsIncluded(Integer revisionsIncluded) { this.revisionsIncluded = revisionsIncluded; }
    public String getBrandAndPhDetails() { return brandAndPhDetails; }
    public void setBrandAndPhDetails(String brandAndPhDetails) { this.brandAndPhDetails = brandAndPhDetails; }
    public String getDeliverablesAndSpecs() { return deliverablesAndSpecs; }
    public void setDeliverablesAndSpecs(String deliverablesAndSpecs) { this.deliverablesAndSpecs = deliverablesAndSpecs; }
    public String getTimelineAndMilestones() { return timelineAndMilestones; }
    public void setTimelineAndMilestones(String timelineAndMilestones) { this.timelineAndMilestones = timelineAndMilestones; }
    public String getPriceAndPaymentSchedule() { return priceAndPaymentSchedule; }
    public void setPriceAndPaymentSchedule(String priceAndPaymentSchedule) { this.priceAndPaymentSchedule = priceAndPaymentSchedule; }
    public String getRevisionTerms() { return revisionTerms; }
    public void setRevisionTerms(String revisionTerms) { this.revisionTerms = revisionTerms; }
    public String getUsageRightsOwnershipTerritory() { return usageRightsOwnershipTerritory; }
    public void setUsageRightsOwnershipTerritory(String usageRightsOwnershipTerritory) { this.usageRightsOwnershipTerritory = usageRightsOwnershipTerritory; }
    public String getCancellationDelayRefundTerms() { return cancellationDelayRefundTerms; }
    public void setCancellationDelayRefundTerms(String cancellationDelayRefundTerms) { this.cancellationDelayRefundTerms = cancellationDelayRefundTerms; }
    public String getDisputeHandlingTerms() { return disputeHandlingTerms; }
    public void setDisputeHandlingTerms(String disputeHandlingTerms) { this.disputeHandlingTerms = disputeHandlingTerms; }
    public String getChangeSummary() { return changeSummary; }
    public void setChangeSummary(String changeSummary) { this.changeSummary = changeSummary; }
    public boolean isBrandAccepted() { return brandAccepted; }
    public void setBrandAccepted(boolean brandAccepted) { this.brandAccepted = brandAccepted; }
    public LocalDateTime getBrandAcceptedAt() { return brandAcceptedAt; }
    public void setBrandAcceptedAt(LocalDateTime brandAcceptedAt) { this.brandAcceptedAt = brandAcceptedAt; }
    public String getBrandAcceptedBy() { return brandAcceptedBy; }
    public void setBrandAcceptedBy(String brandAcceptedBy) { this.brandAcceptedBy = brandAcceptedBy; }
    public String getBrandSignatureName() { return brandSignatureName; }
    public void setBrandSignatureName(String brandSignatureName) { this.brandSignatureName = brandSignatureName; }
    public String getBrandSignatureData() { return brandSignatureData; }
    public void setBrandSignatureData(String brandSignatureData) { this.brandSignatureData = brandSignatureData; }
    public boolean isPhAccepted() { return phAccepted; }
    public void setPhAccepted(boolean phAccepted) { this.phAccepted = phAccepted; }
    public LocalDateTime getPhAcceptedAt() { return phAcceptedAt; }
    public void setPhAcceptedAt(LocalDateTime phAcceptedAt) { this.phAcceptedAt = phAcceptedAt; }
    public String getPhAcceptedBy() { return phAcceptedBy; }
    public void setPhAcceptedBy(String phAcceptedBy) { this.phAcceptedBy = phAcceptedBy; }
    public String getPhSignatureName() { return phSignatureName; }
    public void setPhSignatureName(String phSignatureName) { this.phSignatureName = phSignatureName; }
    public String getPhSignatureData() { return phSignatureData; }
    public void setPhSignatureData(String phSignatureData) { this.phSignatureData = phSignatureData; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
