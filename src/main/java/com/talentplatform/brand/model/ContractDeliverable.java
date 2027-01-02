package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Deliverable item attached to a Brand-Professional contract for content approval.
 */
@Entity
@Table(name = "brand_contract_deliverables")
public class ContractDeliverable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long contractId;

    @Column(nullable = false)
    private Long brandId;

    private Long talentId;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 40)
    private String deliverableType = "REEL";

    private LocalDate dueDate;

    @Column(nullable = false, length = 40)
    private String status = "PENDING_UPLOAD";

    @Column(name = "required_count", nullable = false)
    private int requiredCount = 1;

    @Column(name = "submitted_items_json", columnDefinition = "TEXT")
    private String submittedItemsJson = "[]";

    private int revisionCount = 0;
    private int maxRevisions = 2;

    @Column(length = 1000)
    private String draftMediaUrl;

    @Column(columnDefinition = "TEXT")
    private String captionText;

    @Column(columnDefinition = "TEXT")
    private String creatorNotes;

    @Column(columnDefinition = "TEXT")
    private String feedbackCommentsJson = "[]";

    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    @Column(length = 180)
    private String firstApprovedBy;
    @Column(length = 40)
    private String firstApprovedRole;
    private LocalDateTime firstApprovedAt;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDeliverableType() { return deliverableType; }
    public void setDeliverableType(String deliverableType) { this.deliverableType = deliverableType; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getRequiredCount() { return requiredCount; }
    public void setRequiredCount(int requiredCount) { this.requiredCount = requiredCount; }
    public String getSubmittedItemsJson() { return submittedItemsJson; }
    public void setSubmittedItemsJson(String submittedItemsJson) { this.submittedItemsJson = submittedItemsJson; }
    public int getRevisionCount() { return revisionCount; }
    public void setRevisionCount(int revisionCount) { this.revisionCount = revisionCount; }
    public int getMaxRevisions() { return maxRevisions; }
    public void setMaxRevisions(int maxRevisions) { this.maxRevisions = maxRevisions; }
    public String getDraftMediaUrl() { return draftMediaUrl; }
    public void setDraftMediaUrl(String draftMediaUrl) { this.draftMediaUrl = draftMediaUrl; }
    public String getCaptionText() { return captionText; }
    public void setCaptionText(String captionText) { this.captionText = captionText; }
    public String getCreatorNotes() { return creatorNotes; }
    public void setCreatorNotes(String creatorNotes) { this.creatorNotes = creatorNotes; }
    public String getFeedbackCommentsJson() { return feedbackCommentsJson; }
    public void setFeedbackCommentsJson(String feedbackCommentsJson) { this.feedbackCommentsJson = feedbackCommentsJson; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public String getFirstApprovedBy() { return firstApprovedBy; }
    public void setFirstApprovedBy(String firstApprovedBy) { this.firstApprovedBy = firstApprovedBy; }
    public String getFirstApprovedRole() { return firstApprovedRole; }
    public void setFirstApprovedRole(String firstApprovedRole) { this.firstApprovedRole = firstApprovedRole; }
    public LocalDateTime getFirstApprovedAt() { return firstApprovedAt; }
    public void setFirstApprovedAt(LocalDateTime firstApprovedAt) { this.firstApprovedAt = firstApprovedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
