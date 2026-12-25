package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_promo_auto_matches", uniqueConstraints = {
        @UniqueConstraint(name = "uk_epmatch_post_user", columnNames = {"promotionPostId", "professionalUserId"})
}, indexes = {
        @Index(name = "idx_epmatch_user", columnList = "professionalUserId"),
        @Index(name = "idx_epmatch_post", columnList = "promotionPostId")
})
public class AutoMatchRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long promotionPostId;

    @Column(nullable = false)
    private Long professionalUserId;

    @Column(nullable = false, length = 160)
    private String professionalEmail;

    @Column(nullable = false, length = 30)
    private String professionalRole;

    @Column(nullable = false)
    private int followersSnapshot = 0;

    @Column(nullable = false)
    private int avgLikesSnapshot = 0;

    @Column(nullable = false)
    private int postsSnapshot = 0;

    @Column(nullable = false, length = 24)
    private String status = "MATCHED"; // MATCHED, APPLIED, IGNORED

    @Column(nullable = false)
    private LocalDateTime matchedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPromotionPostId() { return promotionPostId; }
    public void setPromotionPostId(Long promotionPostId) { this.promotionPostId = promotionPostId; }
    public Long getProfessionalUserId() { return professionalUserId; }
    public void setProfessionalUserId(Long professionalUserId) { this.professionalUserId = professionalUserId; }
    public String getProfessionalEmail() { return professionalEmail; }
    public void setProfessionalEmail(String professionalEmail) { this.professionalEmail = professionalEmail; }
    public String getProfessionalRole() { return professionalRole; }
    public void setProfessionalRole(String professionalRole) { this.professionalRole = professionalRole; }
    public int getFollowersSnapshot() { return followersSnapshot; }
    public void setFollowersSnapshot(int followersSnapshot) { this.followersSnapshot = followersSnapshot; }
    public int getAvgLikesSnapshot() { return avgLikesSnapshot; }
    public void setAvgLikesSnapshot(int avgLikesSnapshot) { this.avgLikesSnapshot = avgLikesSnapshot; }
    public int getPostsSnapshot() { return postsSnapshot; }
    public void setPostsSnapshot(int postsSnapshot) { this.postsSnapshot = postsSnapshot; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getMatchedAt() { return matchedAt; }
    public void setMatchedAt(LocalDateTime matchedAt) { this.matchedAt = matchedAt; }
}
