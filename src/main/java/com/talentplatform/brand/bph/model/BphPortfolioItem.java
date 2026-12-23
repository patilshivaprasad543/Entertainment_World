package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_portfolio_items", indexes = {
        @Index(name = "idx_bph_port_ph", columnList = "production_house_id")
})
public class BphPortfolioItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "request_id", nullable = false, unique = true)
    private Long requestId;

    @Column(length = 200)
    private String brandName;

    @Column(length = 220)
    private String productName;

    @Column(columnDefinition = "TEXT")
    private String platformsJson;

    @Column(columnDefinition = "TEXT")
    private String deliverablesJson;

    @Column(length = 600)
    private String finalFileUrl;

    @Column(nullable = false)
    private LocalDateTime completedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getPlatformsJson() { return platformsJson; }
    public void setPlatformsJson(String platformsJson) { this.platformsJson = platformsJson; }
    public String getDeliverablesJson() { return deliverablesJson; }
    public void setDeliverablesJson(String deliverablesJson) { this.deliverablesJson = deliverablesJson; }
    public String getFinalFileUrl() { return finalFileUrl; }
    public void setFinalFileUrl(String finalFileUrl) { this.finalFileUrl = finalFileUrl; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
}
