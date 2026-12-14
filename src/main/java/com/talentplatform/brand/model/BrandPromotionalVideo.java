package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_promotional_videos")
public class BrandPromotionalVideo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long brandId;

    @Column(nullable = false, length = 160)
    private String brandName;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(length = 1200)
    private String description;

    @Column(nullable = false, length = 1000)
    private String videoUrl;

    @Column(length = 80)
    private String category = "Brand Promo";

    @Column(length = 20)
    private String availabilityType = "NONE";

    @Column(length = 1000)
    private String onlineProductUrl;

    @Column(length = 1000)
    private String offlineLocationUrl;

    @Column(length = 300)
    private String offlineStoreAddress;

    private Integer downloadCount = 0;

    private LocalDateTime createdAt;

    public BrandPromotionalVideo() {
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getAvailabilityType() { return availabilityType; }
    public void setAvailabilityType(String availabilityType) { this.availabilityType = availabilityType; }
    public String getOnlineProductUrl() { return onlineProductUrl; }
    public void setOnlineProductUrl(String onlineProductUrl) { this.onlineProductUrl = onlineProductUrl; }
    public String getOfflineLocationUrl() { return offlineLocationUrl; }
    public void setOfflineLocationUrl(String offlineLocationUrl) { this.offlineLocationUrl = offlineLocationUrl; }
    public String getOfflineStoreAddress() { return offlineStoreAddress; }
    public void setOfflineStoreAddress(String offlineStoreAddress) { this.offlineStoreAddress = offlineStoreAddress; }
    public Integer getDownloadCount() { return downloadCount; }
    public void setDownloadCount(Integer downloadCount) { this.downloadCount = downloadCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
