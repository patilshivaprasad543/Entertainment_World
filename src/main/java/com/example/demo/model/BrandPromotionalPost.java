package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_promotional_posts", indexes = {
        @Index(name = "idx_bpp_brand", columnList = "brand_account_id"),
        @Index(name = "idx_bpp_status", columnList = "status")
})
public class BrandPromotionalPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "brand_account_id", nullable = false)
    private UserAccount brand;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(length = 2500)
    private String description;

    @Column(length = 1000)
    private String videoUrl;

    @Column(length = 1000)
    private String thumbUrl;

    @Column(length = 80)
    private String offerCode;

    @Column(length = 100)
    private String productCategory;

    private LocalDate offerStartDate;

    private LocalDate offerEndDate;

    @Column(length = 300)
    private String targetLocations;

    @Column(length = 300)
    private String platforms;

    @Column(length = 20)
    private String availabilityType = "NONE";

    @Column(length = 1000)
    private String onlineProductUrl;

    @Column(length = 1000)
    private String offlineLocationUrl;

    @Column(length = 300)
    private String offlineStoreAddress;

    @Column(nullable = false, length = 24)
    private String status = "ACTIVE";

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public BrandPromotionalPost() {}

    public Long getId() { return id; }
    public UserAccount getBrand() { return brand; }
    public void setBrand(UserAccount brand) { this.brand = brand; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public String getThumbUrl() { return thumbUrl; }
    public void setThumbUrl(String thumbUrl) { this.thumbUrl = thumbUrl; }
    public String getOfferCode() { return offerCode; }
    public void setOfferCode(String offerCode) { this.offerCode = offerCode; }
    public String getProductCategory() { return productCategory; }
    public void setProductCategory(String productCategory) { this.productCategory = productCategory; }
    public LocalDate getOfferStartDate() { return offerStartDate; }
    public void setOfferStartDate(LocalDate offerStartDate) { this.offerStartDate = offerStartDate; }
    public LocalDate getOfferEndDate() { return offerEndDate; }
    public void setOfferEndDate(LocalDate offerEndDate) { this.offerEndDate = offerEndDate; }
    public String getTargetLocations() { return targetLocations; }
    public void setTargetLocations(String targetLocations) { this.targetLocations = targetLocations; }
    public String getPlatforms() { return platforms; }
    public void setPlatforms(String platforms) { this.platforms = platforms; }
    public String getAvailabilityType() { return availabilityType; }
    public void setAvailabilityType(String availabilityType) { this.availabilityType = availabilityType; }
    public String getOnlineProductUrl() { return onlineProductUrl; }
    public void setOnlineProductUrl(String onlineProductUrl) { this.onlineProductUrl = onlineProductUrl; }
    public String getOfflineLocationUrl() { return offlineLocationUrl; }
    public void setOfflineLocationUrl(String offlineLocationUrl) { this.offlineLocationUrl = offlineLocationUrl; }
    public String getOfflineStoreAddress() { return offlineStoreAddress; }
    public void setOfflineStoreAddress(String offlineStoreAddress) { this.offlineStoreAddress = offlineStoreAddress; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
