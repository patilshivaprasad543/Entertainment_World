package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "influencer_brand_promotions", indexes = {
        @Index(name = "idx_ibp_influencer", columnList = "influencer_id"),
        @Index(name = "idx_ibp_status", columnList = "influencer_id,status")
})
public class InfluencerBrandPromotion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "influencer_id", nullable = false)
    private Long influencerId;

    @Column(name = "linked_type", length = 32)
    private String linkedType = "INDEPENDENT"; // CAMPAIGN, PROMOTION_REQUEST, INDEPENDENT

    @Column(name = "linked_campaign_id")
    private Long linkedCampaignId;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(name = "brand_name", length = 200)
    private String brandName;

    @Column(name = "campaign_name", length = 240)
    private String campaignName;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(length = 80)
    private String category = "Brand Reel";

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "media_url", length = 600)
    private String mediaUrl;

    @Column(name = "media_type", length = 20)
    private String mediaType = "VIDEO"; // VIDEO, IMAGE

    @Column(name = "thumbnail_url", length = 600)
    private String thumbnailUrl;

    @Column(columnDefinition = "TEXT")
    private String caption;

    @Column(length = 500)
    private String hashtags;

    @Column(name = "platforms_json", columnDefinition = "TEXT")
    private String platformsJson;

    @Column(nullable = false, length = 32)
    private String status = "DRAFT"; // DRAFT, PENDING_APPROVAL, CHANGES_REQUESTED, APPROVED, SCHEDULED, PUBLISHED, REJECTED, COMPLETED

    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "live_post_url", length = 600)
    private String livePostUrl;

    @Column(name = "brand_feedback", length = 1200)
    private String brandFeedback;

    @Column(name = "history_json", columnDefinition = "TEXT")
    private String historyJson;

    @Column(name = "views_count", nullable = false)
    private long viewsCount = 0L;

    @Column(name = "likes_count", nullable = false)
    private long likesCount = 0L;

    @Column(name = "comments_count", nullable = false)
    private long commentsCount = 0L;

    @Column(name = "shares_count", nullable = false)
    private long sharesCount = 0L;

    @Column(name = "reach_count", nullable = false)
    private long reachCount = 0L;

    @Column(name = "metrics_source", length = 32)
    private String metricsSource = "SELF_REPORTED";

    @Column(name = "metrics_updated_at")
    private LocalDateTime metricsUpdatedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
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
    public Long getInfluencerId() { return influencerId; }
    public void setInfluencerId(Long influencerId) { this.influencerId = influencerId; }
    public String getLinkedType() { return linkedType; }
    public void setLinkedType(String linkedType) { this.linkedType = linkedType; }
    public Long getLinkedCampaignId() { return linkedCampaignId; }
    public void setLinkedCampaignId(Long linkedCampaignId) { this.linkedCampaignId = linkedCampaignId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getCampaignName() { return campaignName; }
    public void setCampaignName(String campaignName) { this.campaignName = campaignName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getMediaUrl() { return mediaUrl; }
    public void setMediaUrl(String mediaUrl) { this.mediaUrl = mediaUrl; }
    public String getMediaType() { return mediaType; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }
    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }
    public String getHashtags() { return hashtags; }
    public void setHashtags(String hashtags) { this.hashtags = hashtags; }
    public String getPlatformsJson() { return platformsJson; }
    public void setPlatformsJson(String platformsJson) { this.platformsJson = platformsJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(LocalDateTime scheduledAt) { this.scheduledAt = scheduledAt; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public String getLivePostUrl() { return livePostUrl; }
    public void setLivePostUrl(String livePostUrl) { this.livePostUrl = livePostUrl; }
    public String getBrandFeedback() { return brandFeedback; }
    public void setBrandFeedback(String brandFeedback) { this.brandFeedback = brandFeedback; }
    public String getHistoryJson() { return historyJson; }
    public void setHistoryJson(String historyJson) { this.historyJson = historyJson; }
    public long getViewsCount() { return viewsCount; }
    public void setViewsCount(long viewsCount) { this.viewsCount = viewsCount; }
    public long getLikesCount() { return likesCount; }
    public void setLikesCount(long likesCount) { this.likesCount = likesCount; }
    public long getCommentsCount() { return commentsCount; }
    public void setCommentsCount(long commentsCount) { this.commentsCount = commentsCount; }
    public long getSharesCount() { return sharesCount; }
    public void setSharesCount(long sharesCount) { this.sharesCount = sharesCount; }
    public long getReachCount() { return reachCount; }
    public void setReachCount(long reachCount) { this.reachCount = reachCount; }
    public String getMetricsSource() { return metricsSource; }
    public void setMetricsSource(String metricsSource) { this.metricsSource = metricsSource; }
    public LocalDateTime getMetricsUpdatedAt() { return metricsUpdatedAt; }
    public void setMetricsUpdatedAt(LocalDateTime metricsUpdatedAt) { this.metricsUpdatedAt = metricsUpdatedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
