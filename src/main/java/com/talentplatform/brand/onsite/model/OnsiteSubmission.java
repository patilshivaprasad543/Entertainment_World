package com.talentplatform.brand.onsite.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "onsite_submissions", indexes = {
        @Index(name = "idx_os_proj", columnList = "project_id"),
        @Index(name = "idx_os_inv", columnList = "invitation_id")
})
public class OnsiteSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "invitation_id", nullable = false)
    private Long invitationId;

    @Column(nullable = false)
    private Long brandId;

    @Column(nullable = false)
    private Long talentId;

    @Column(length = 180)
    private String talentName;

    @Column(length = 180)
    private String talentEmail;

    @Column(length = 120)
    private String deliverableTitle;

    @Column(length = 600)
    private String fileUrl;

    @Column(length = 1000)
    private String notes;

    private Integer version = 1;
    private Integer revisionCount = 0;

    @Column(nullable = false, length = 35)
    private String status = "SUBMITTED"; // SUBMITTED | UNDER_REVIEW | CHANGES_REQUESTED | APPROVED

    @Column(length = 1000)
    private String brandFeedback;

    @Column(nullable = false)
    private boolean usageRightsConfirmed = false;

    @Column(nullable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    private LocalDateTime reviewedAt;

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getInvitationId() { return invitationId; }
    public void setInvitationId(Long invitationId) { this.invitationId = invitationId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public String getTalentName() { return talentName; }
    public void setTalentName(String talentName) { this.talentName = talentName; }
    public String getTalentEmail() { return talentEmail; }
    public void setTalentEmail(String talentEmail) { this.talentEmail = talentEmail; }
    public String getDeliverableTitle() { return deliverableTitle; }
    public void setDeliverableTitle(String deliverableTitle) { this.deliverableTitle = deliverableTitle; }
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getRevisionCount() { return revisionCount; }
    public void setRevisionCount(Integer revisionCount) { this.revisionCount = revisionCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBrandFeedback() { return brandFeedback; }
    public void setBrandFeedback(String brandFeedback) { this.brandFeedback = brandFeedback; }
    public boolean isUsageRightsConfirmed() { return usageRightsConfirmed; }
    public void setUsageRightsConfirmed(boolean usageRightsConfirmed) { this.usageRightsConfirmed = usageRightsConfirmed; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
}
