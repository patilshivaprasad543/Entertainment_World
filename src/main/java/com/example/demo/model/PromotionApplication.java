package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_promo_applications", uniqueConstraints = {
        @UniqueConstraint(name = "uk_epapp_post_user", columnNames = {"promotionPostId", "professionalUserId"})
}, indexes = {
        @Index(name = "idx_epapp_ph", columnList = "productionHouseId"),
        @Index(name = "idx_epapp_user", columnList = "professionalUserId"),
        @Index(name = "idx_epapp_post", columnList = "promotionPostId")
})
public class PromotionApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long promotionPostId;

    private Long autoMatchRequestId;

    @Column(nullable = false)
    private Long productionHouseId;

    @Column(nullable = false)
    private Long professionalUserId;

    @Column(nullable = false, length = 160)
    private String professionalEmail;

    @Column(nullable = false, length = 160)
    private String professionalName;

    @Column(nullable = false, length = 30)
    private String professionalRole;

    @Column(length = 120)
    private String professionalCity;

    @Column(length = 500)
    private String professionalPhotoUrl;

    @Column(nullable = false)
    private int followersCount = 0;

    @Column(nullable = false)
    private int avgLikes = 0;

    @Column(nullable = false)
    private int postsCount = 0;

    @Column(length = 200)
    private String languages;

    @Column(columnDefinition = "TEXT")
    private String pitchNote;

    @Column(nullable = false, length = 24)
    private String status = "APPLIED"; // APPLIED, CONFIRMED, DECLINED

    private LocalDateTime confirmedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPromotionPostId() { return promotionPostId; }
    public void setPromotionPostId(Long promotionPostId) { this.promotionPostId = promotionPostId; }
    public Long getAutoMatchRequestId() { return autoMatchRequestId; }
    public void setAutoMatchRequestId(Long autoMatchRequestId) { this.autoMatchRequestId = autoMatchRequestId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getProfessionalUserId() { return professionalUserId; }
    public void setProfessionalUserId(Long professionalUserId) { this.professionalUserId = professionalUserId; }
    public String getProfessionalEmail() { return professionalEmail; }
    public void setProfessionalEmail(String professionalEmail) { this.professionalEmail = professionalEmail; }
    public String getProfessionalName() { return professionalName; }
    public void setProfessionalName(String professionalName) { this.professionalName = professionalName; }
    public String getProfessionalRole() { return professionalRole; }
    public void setProfessionalRole(String professionalRole) { this.professionalRole = professionalRole; }
    public String getProfessionalCity() { return professionalCity; }
    public void setProfessionalCity(String professionalCity) { this.professionalCity = professionalCity; }
    public String getProfessionalPhotoUrl() { return professionalPhotoUrl; }
    public void setProfessionalPhotoUrl(String professionalPhotoUrl) { this.professionalPhotoUrl = professionalPhotoUrl; }
    public int getFollowersCount() { return followersCount; }
    public void setFollowersCount(int followersCount) { this.followersCount = followersCount; }
    public int getAvgLikes() { return avgLikes; }
    public void setAvgLikes(int avgLikes) { this.avgLikes = avgLikes; }
    public int getPostsCount() { return postsCount; }
    public void setPostsCount(int postsCount) { this.postsCount = postsCount; }
    public String getLanguages() { return languages; }
    public void setLanguages(String languages) { this.languages = languages; }
    public String getPitchNote() { return pitchNote; }
    public void setPitchNote(String pitchNote) { this.pitchNote = pitchNote; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
