package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_reviews", indexes = {
        @Index(name = "idx_bph_rev_req", columnList = "request_id")
})
public class BphReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(nullable = false, length = 30)
    private String reviewerRole; // BRAND | PRODUCTION_HOUSE

    @Column(nullable = false)
    private Long reviewerId;

    @Column(nullable = false, length = 30)
    private String revieweeRole; // BRAND | PRODUCTION_HOUSE

    @Column(nullable = false)
    private Long revieweeId;

    @Column(nullable = false)
    private Integer rating; // 1..5

    @Column(length = 1200)
    private String comment;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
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
