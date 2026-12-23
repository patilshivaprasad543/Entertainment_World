package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_invitations", indexes = {
        @Index(name = "idx_bph_inv_req", columnList = "request_id"),
        @Index(name = "idx_bph_inv_ph", columnList = "production_house_id")
})
public class BphInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(length = 200)
    private String productionHouseName;

    @Column(length = 1000)
    private String message;

    @Column(nullable = false, length = 30)
    private String status = "INVITED"; // INVITED | RESPONDED | DECLINED

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public String getProductionHouseName() { return productionHouseName; }
    public void setProductionHouseName(String productionHouseName) { this.productionHouseName = productionHouseName; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
