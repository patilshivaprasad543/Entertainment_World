package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "creator_campaign_submissions", indexes = {
        @Index(name = "idx_ccs_app", columnList = "application_id"),
        @Index(name = "idx_ccs_creator", columnList = "creator_id")
})
public class CampaignSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    @Column(name = "draft_media_url", length = 600)
    private String draftMediaUrl;

    @Column(name = "caption_text", columnDefinition = "TEXT")
    private String captionText;

    @Column(name = "review_status", nullable = false, length = 24)
    private String reviewStatus = "PENDING_REVIEW"; // PENDING_REVIEW, CHANGES_REQUESTED, APPROVED

    @Column(name = "revision_notes", columnDefinition = "TEXT")
    private String revisionNotes;

    @Column(name = "revision_count", nullable = false)
    private int revisionCount = 0;

    @Column(name = "live_post_url", length = 600)
    private String livePostUrl;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getCampaignId() { return campaignId; }
    public void setCampaignId(Long campaignId) { this.campaignId = campaignId; }
    public Long getCreatorId() { return creatorId; }
    public void setCreatorId(Long creatorId) { this.creatorId = creatorId; }
    public String getDraftMediaUrl() { return draftMediaUrl; }
    public void setDraftMediaUrl(String draftMediaUrl) { this.draftMediaUrl = draftMediaUrl; }
    public String getCaptionText() { return captionText; }
    public void setCaptionText(String captionText) { this.captionText = captionText; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getRevisionNotes() { return revisionNotes; }
    public void setRevisionNotes(String revisionNotes) { this.revisionNotes = revisionNotes; }
    public int getRevisionCount() { return revisionCount; }
    public void setRevisionCount(int revisionCount) { this.revisionCount = revisionCount; }
    public String getLivePostUrl() { return livePostUrl; }
    public void setLivePostUrl(String livePostUrl) { this.livePostUrl = livePostUrl; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
}
