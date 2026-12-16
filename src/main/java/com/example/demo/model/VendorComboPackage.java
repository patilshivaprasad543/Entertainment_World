package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "vendor_combo_packages", indexes = {
        @Index(name = "idx_vcp_vendor", columnList = "vendor_account_id")
})
public class VendorComboPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vendor_account_id", nullable = false)
    private UserAccount vendor;

    @Column(nullable = false, length = 150)
    private String packageName;

    @Column(length = 1200)
    private String description;

    @Column(columnDefinition = "TEXT")
    private String includedCategoriesJson;

    @Column(columnDefinition = "TEXT")
    private String includedListingTitlesJson;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal regularTotalPrice = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal comboPrice = BigDecimal.ZERO;

    @Column(nullable = false)
    private Integer discountPercent = 0;

    private LocalDate validUntil;

    @Column(nullable = false)
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public UserAccount getVendor() { return vendor; }
    public void setVendor(UserAccount vendor) { this.vendor = vendor; }
    public String getPackageName() { return packageName; }
    public void setPackageName(String packageName) { this.packageName = packageName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getIncludedCategoriesJson() { return includedCategoriesJson; }
    public void setIncludedCategoriesJson(String includedCategoriesJson) { this.includedCategoriesJson = includedCategoriesJson; }
    public String getIncludedListingTitlesJson() { return includedListingTitlesJson; }
    public void setIncludedListingTitlesJson(String includedListingTitlesJson) { this.includedListingTitlesJson = includedListingTitlesJson; }
    public BigDecimal getRegularTotalPrice() { return regularTotalPrice; }
    public void setRegularTotalPrice(BigDecimal regularTotalPrice) { this.regularTotalPrice = regularTotalPrice; }
    public BigDecimal getComboPrice() { return comboPrice; }
    public void setComboPrice(BigDecimal comboPrice) { this.comboPrice = comboPrice; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
    public LocalDate getValidUntil() { return validUntil; }
    public void setValidUntil(LocalDate validUntil) { this.validUntil = validUntil; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
