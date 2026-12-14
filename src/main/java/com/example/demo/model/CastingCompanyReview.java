package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Review posted by an existing Casting Company about the Entertainment World website/platform,
 * showcased on the public Casting registration/landing page for prospective customers.
 */
@Entity
@Table(name = "casting_website_reviews", indexes = {
        @Index(name = "idx_cwr_company", columnList = "casting_company_id")
})
public class CastingCompanyReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "casting_company_id", nullable = false)
    private Long castingCompanyId;

    @Column(length = 120)
    private String authorName;

    @Column(length = 80)
    private String highlightCategory = "Overall Platform";

    @Column(nullable = false)
    private int rating = 5;

    @Column(length = 160)
    private String headline;

    @Column(nullable = false, length = 2000)
    private String reviewText;

    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean featured = false;

    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT TRUE")
    private boolean published = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public CastingCompanyReview() {}

    public Long getId() { return id; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
    public String getHighlightCategory() { return highlightCategory; }
    public void setHighlightCategory(String highlightCategory) { this.highlightCategory = highlightCategory; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }
    public String getReviewText() { return reviewText; }
    public void setReviewText(String reviewText) { this.reviewText = reviewText; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean featured) { this.featured = featured; }
    public boolean isPublished() { return published; }
    public void setPublished(boolean published) { this.published = published; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
