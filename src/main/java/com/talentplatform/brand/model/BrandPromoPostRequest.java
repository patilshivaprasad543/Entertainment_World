package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_promo_post_requests", indexes = {
        @Index(name = "idx_bppr_brand", columnList = "brand_id"),
        @Index(name = "idx_bppr_pro", columnList = "professional_user_id"),
        @Index(name = "idx_bppr_post", columnList = "post_source,promo_post_id")
})
public class BrandPromoPostRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_source", nullable = false, length = 32)
    private String postSource = "PROMOTIONAL_POST"; // PROMOTIONAL_POST or PROMO_POST

    @Column(name = "promo_post_id", nullable = false)
    private Long promoPostId;

    @Column(name = "post_title", nullable = false, length = 240)
    private String postTitle;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(name = "brand_user_id")
    private Long brandUserId;

    @Column(name = "brand_name", length = 180)
    private String brandName;

    @Column(name = "professional_user_id", nullable = false)
    private Long professionalUserId;

    @Column(name = "professional_name", length = 180)
    private String professionalName;

    @Column(name = "professional_email", length = 180)
    private String professionalEmail;

    @Column(name = "professional_role", length = 40)
    private String professionalRole;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(precision = 12, scale = 2)
    private BigDecimal proposedAmount = BigDecimal.ZERO;

    @Column(length = 240)
    private String deliverables;

    @Column(length = 500)
    private String portfolioUrl;

    @Column(nullable = false, length = 24)
    private String status = "PENDING"; // PENDING, ACCEPTED, DECLINED, STARTED

    @Column(columnDefinition = "TEXT")
    private String brandNote;

    @Column(name = "promotion_request_id")
    private Long promotionRequestId;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();
    private LocalDateTime respondedAt;
    private LocalDateTime startedAt;

    public BrandPromoPostRequest() {}

    public Long getId() { return id; }
    public String getPostSource() { return postSource; }
    public void setPostSource(String postSource) { this.postSource = postSource; }
    public Long getPromoPostId() { return promoPostId; }
    public void setPromoPostId(Long promoPostId) { this.promoPostId = promoPostId; }
    public String getPostTitle() { return postTitle; }
    public void setPostTitle(String postTitle) { this.postTitle = postTitle; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getBrandUserId() { return brandUserId; }
    public void setBrandUserId(Long brandUserId) { this.brandUserId = brandUserId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public Long getProfessionalUserId() { return professionalUserId; }
    public void setProfessionalUserId(Long professionalUserId) { this.professionalUserId = professionalUserId; }
    public String getProfessionalName() { return professionalName; }
    public void setProfessionalName(String professionalName) { this.professionalName = professionalName; }
    public String getProfessionalEmail() { return professionalEmail; }
    public void setProfessionalEmail(String professionalEmail) { this.professionalEmail = professionalEmail; }
    public String getProfessionalRole() { return professionalRole; }
    public void setProfessionalRole(String professionalRole) { this.professionalRole = professionalRole; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public BigDecimal getProposedAmount() { return proposedAmount; }
    public void setProposedAmount(BigDecimal proposedAmount) { this.proposedAmount = proposedAmount; }
    public String getDeliverables() { return deliverables; }
    public void setDeliverables(String deliverables) { this.deliverables = deliverables; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBrandNote() { return brandNote; }
    public void setBrandNote(String brandNote) { this.brandNote = brandNote; }
    public Long getPromotionRequestId() { return promotionRequestId; }
    public void setPromotionRequestId(Long promotionRequestId) { this.promotionRequestId = promotionRequestId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
}
