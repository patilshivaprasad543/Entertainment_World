package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_promo_posts", indexes = {
        @Index(name = "idx_eppost_ph", columnList = "productionHouseId"),
        @Index(name = "idx_eppost_status", columnList = "status")
})
public class PromotionPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String postCode;

    @Column(nullable = false)
    private Long productionHouseId;

    @Column(nullable = false, length = 160)
    private String productionHouseName;

    @Column(nullable = false, length = 200)
    private String movieTitle;

    @Column(nullable = false, length = 80)
    private String promotionStage;

    @Column(length = 500)
    private String posterUrl;

    @Column(columnDefinition = "TEXT")
    private String eventPhotosJson;

    @Column(length = 40)
    private String eventDate;

    @Column(length = 40)
    private String eventTime;

    @Column(length = 250)
    private String venue;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private int minFollowers = 0;

    @Column(nullable = false)
    private int minAvgLikes = 0;

    @Column(nullable = false)
    private int minPosts = 0;

    @Column(length = 120)
    private String targetLanguage;

    @Column(nullable = false, length = 24)
    private String targetRole = "ALL"; // ALL, ACTOR, INFLUENCER

    @Column(nullable = false, length = 24)
    private String status = "PUBLISHED"; // PUBLISHED, PAUSED, CLOSED

    @Column(nullable = false)
    private int matchedCount = 0;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPostCode() { return postCode; }
    public void setPostCode(String postCode) { this.postCode = postCode; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public String getProductionHouseName() { return productionHouseName; }
    public void setProductionHouseName(String productionHouseName) { this.productionHouseName = productionHouseName; }
    public String getMovieTitle() { return movieTitle; }
    public void setMovieTitle(String movieTitle) { this.movieTitle = movieTitle; }
    public String getPromotionStage() { return promotionStage; }
    public void setPromotionStage(String promotionStage) { this.promotionStage = promotionStage; }
    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
    public String getEventPhotosJson() { return eventPhotosJson; }
    public void setEventPhotosJson(String eventPhotosJson) { this.eventPhotosJson = eventPhotosJson; }
    public String getEventDate() { return eventDate; }
    public void setEventDate(String eventDate) { this.eventDate = eventDate; }
    public String getEventTime() { return eventTime; }
    public void setEventTime(String eventTime) { this.eventTime = eventTime; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getMinFollowers() { return minFollowers; }
    public void setMinFollowers(int minFollowers) { this.minFollowers = minFollowers; }
    public int getMinAvgLikes() { return minAvgLikes; }
    public void setMinAvgLikes(int minAvgLikes) { this.minAvgLikes = minAvgLikes; }
    public int getMinPosts() { return minPosts; }
    public void setMinPosts(int minPosts) { this.minPosts = minPosts; }
    public String getTargetLanguage() { return targetLanguage; }
    public void setTargetLanguage(String targetLanguage) { this.targetLanguage = targetLanguage; }
    public String getTargetRole() { return targetRole; }
    public void setTargetRole(String targetRole) { this.targetRole = targetRole; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getMatchedCount() { return matchedCount; }
    public void setMatchedCount(int matchedCount) { this.matchedCount = matchedCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
