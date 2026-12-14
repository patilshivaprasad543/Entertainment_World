package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "influencer_social_handles", indexes = {
        @Index(name = "idx_ish_influencer", columnList = "influencer_id")
})
public class InfluencerSocialHandle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "influencer_id", nullable = false)
    private Long influencerId;

    @Column(nullable = false, length = 32)
    private String platform; // INSTAGRAM, YOUTUBE, FACEBOOK, LINKEDIN, OTHER

    @Column(nullable = false, length = 160)
    private String username;

    @Column(name = "profile_url", length = 500)
    private String profileUrl;

    @Column(name = "follower_count", nullable = false)
    private long followerCount = 0L;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus = "PENDING_VERIFICATION"; // PENDING_VERIFICATION, VERIFIED

    @Column(name = "oauth_provider", length = 40)
    private String oauthProvider;

    @Column(name = "oauth_connected", nullable = false)
    private boolean oauthConnected = false;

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
    public String getPlatform() { return platform; }
    public void setPlatform(String platform) { this.platform = platform; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getProfileUrl() { return profileUrl; }
    public void setProfileUrl(String profileUrl) { this.profileUrl = profileUrl; }
    public long getFollowerCount() { return followerCount; }
    public void setFollowerCount(long followerCount) { this.followerCount = followerCount; }
    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getOauthProvider() { return oauthProvider; }
    public void setOauthProvider(String oauthProvider) { this.oauthProvider = oauthProvider; }
    public boolean isOauthConnected() { return oauthConnected; }
    public void setOauthConnected(boolean oauthConnected) { this.oauthConnected = oauthConnected; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
