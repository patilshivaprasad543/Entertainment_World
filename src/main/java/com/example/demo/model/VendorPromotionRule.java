package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "vendor_promotion_rules", indexes = {
        @Index(name = "idx_vpr_vendor", columnList = "vendor_account_id")
})
public class VendorPromotionRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vendor_account_id", nullable = false)
    private UserAccount vendor;

    @Column(nullable = false, length = 30)
    private String ruleType = "COUPON"; // COUPON or SEASONAL

    @Column(length = 40)
    private String code; // e.g., FESTIVAL10

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 60)
    private String categoryKey = "ALL";

    private Integer discountPercent = 0;

    @Column(precision = 12, scale = 2)
    private BigDecimal flatDiscountAmount = BigDecimal.ZERO;

    private Integer priceAdjustmentPercent = 0; // +20 for peak seasonal markup, -15 for off-season

    private LocalDate startDate;
    private LocalDate endDate;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private int usageCount = 0;

    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public UserAccount getVendor() { return vendor; }
    public void setVendor(UserAccount vendor) { this.vendor = vendor; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategoryKey() { return categoryKey; }
    public void setCategoryKey(String categoryKey) { this.categoryKey = categoryKey; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
    public BigDecimal getFlatDiscountAmount() { return flatDiscountAmount; }
    public void setFlatDiscountAmount(BigDecimal flatDiscountAmount) { this.flatDiscountAmount = flatDiscountAmount; }
    public Integer getPriceAdjustmentPercent() { return priceAdjustmentPercent; }
    public void setPriceAdjustmentPercent(Integer priceAdjustmentPercent) { this.priceAdjustmentPercent = priceAdjustmentPercent; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getUsageCount() { return usageCount; }
    public void setUsageCount(int usageCount) { this.usageCount = usageCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
