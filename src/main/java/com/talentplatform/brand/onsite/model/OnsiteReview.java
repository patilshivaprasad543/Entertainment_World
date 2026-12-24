package com.talentplatform.brand.onsite.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "onsite_reviews", indexes = {
        @Index(name = "idx_or_proj", columnList = "project_id")
})
public class OnsiteReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    private Long invitationId;

    @Column(nullable = false, length = 30)
    private String reviewerRole; // BRAND | INFLUENCER

    @Column(nullable = false)
    private Long reviewerId;

    @Column(nullable = false, length = 30)
    private String revieweeRole; // BRAND | INFLUENCER

    @Column(nullable = false)
    private Long revieweeId;

    @Column(nullable = false)
    private Integer rating; // 1..5

    @Column(length = 1200)
    private String comment;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getInvitationId() { return invitationId; }
    public void setInvitationId(Long invitationId) { this.invitationId = invitationId; }
    public String getReviewerRole() { return reviewerRole; }
    public void setReviewerRole(String reviewerRole) { this.reviewerRole = reviewerRole; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public String getRevieweeRole() { return revieweeRole; }
    public void setRevieweeRole(String revieweeRole) { this.revieweeRole = revieweeRole; }
    public Long getRevieweeId() { return revieweeId; }
    public void setRevieweeId(Long revieweeId) { this.revieweeId = revieweeId; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
