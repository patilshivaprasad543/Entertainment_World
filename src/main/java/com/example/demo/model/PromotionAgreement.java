package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_promo_agreements", uniqueConstraints = {
        @UniqueConstraint(name = "uk_epagr_app", columnNames = {"applicationId"})
})
public class PromotionAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long applicationId;

    @Column(nullable = false)
    private Long promotionPostId;

    @Column(columnDefinition = "TEXT")
    private String summaryText;

    @Column(columnDefinition = "TEXT")
    private String deliverables;

    @Column(length = 80)
    private String promotionStage;

    @Column(length = 40)
    private String eventDate;

    @Column(length = 40)
    private String eventTime;

    @Column(length = 250)
    private String venue;

    @Column(nullable = false)
    private boolean phSigned = false;

    @Column(length = 160)
    private String phSignedByName;

    private LocalDateTime phSignedAt;

    @Column(nullable = false)
    private boolean professionalSigned = false;

    @Column(length = 160)
    private String professionalSignedByName;

    private LocalDateTime professionalSignedAt;

    @Column(nullable = false, length = 24)
    private String status = "PENDING"; // PENDING, PARTIALLY_SIGNED, SIGNED

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getPromotionPostId() { return promotionPostId; }
    public void setPromotionPostId(Long promotionPostId) { this.promotionPostId = promotionPostId; }
    public String getSummaryText() { return summaryText; }
    public void setSummaryText(String summaryText) { this.summaryText = summaryText; }
    public String getDeliverables() { return deliverables; }
    public void setDeliverables(String deliverables) { this.deliverables = deliverables; }
    public String getPromotionStage() { return promotionStage; }
    public void setPromotionStage(String promotionStage) { this.promotionStage = promotionStage; }
    public String getEventDate() { return eventDate; }
    public void setEventDate(String eventDate) { this.eventDate = eventDate; }
    public String getEventTime() { return eventTime; }
    public void setEventTime(String eventTime) { this.eventTime = eventTime; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public boolean isPhSigned() { return phSigned; }
    public void setPhSigned(boolean phSigned) { this.phSigned = phSigned; }
    public String getPhSignedByName() { return phSignedByName; }
    public void setPhSignedByName(String phSignedByName) { this.phSignedByName = phSignedByName; }
    public LocalDateTime getPhSignedAt() { return phSignedAt; }
    public void setPhSignedAt(LocalDateTime phSignedAt) { this.phSignedAt = phSignedAt; }
    public boolean isProfessionalSigned() { return professionalSigned; }
    public void setProfessionalSigned(boolean professionalSigned) { this.professionalSigned = professionalSigned; }
    public String getProfessionalSignedByName() { return professionalSignedByName; }
    public void setProfessionalSignedByName(String professionalSignedByName) { this.professionalSignedByName = professionalSignedByName; }
    public LocalDateTime getProfessionalSignedAt() { return professionalSignedAt; }
    public void setProfessionalSignedAt(LocalDateTime professionalSignedAt) { this.professionalSignedAt = professionalSignedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
