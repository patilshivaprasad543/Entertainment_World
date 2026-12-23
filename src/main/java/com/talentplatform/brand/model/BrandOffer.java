package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_offers")
public class BrandOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long brandId;

    @Column(length = 180)
    private String brandName;

    @Column(length = 1000)
    private String brandLogoUrl;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 40)
    private String offerType = "DISCOUNT_PCT"; // DISCOUNT_PCT, FLAT_OFF, CASHBACK, FREE_TRIAL, BUNDLE, REFERRAL, FREE_CONSULTATION

    @Column(length = 1200)
    private String shortDescription;

    @Column(columnDefinition = "TEXT")
    private String termsAndConditions;

    private BigDecimal discountValue = BigDecimal.ZERO;

    @Column(length = 16)
    private String discountUnit = "PCT"; // PCT or INR

    private BigDecimal maxDiscountCap;
    private BigDecimal minOrderValue;

    @Column(length = 80)
    private String couponCode;

    private boolean autoApply = false;

    @Column(length = 600)
    private String whatUserGets;

    private LocalDate startDate;
    private LocalDate endDate;

    private Integer totalUsesAllowed;
    private Integer perUserLimit = 1;
    private Integer totalClaims = 0;

    @Column(length = 120)
    private String category = "All Categories";

    @Column(length = 80)
    private String offerCategoryLabel = "Discount / Sale";

    @Column(length = 24)
    private String availabilityChannel = "ONLINE"; // ONLINE, OFFLINE, BOTH

    @Column(length = 30)
    private String availabilityScope = "PAN_INDIA"; // PAN_INDIA, SELECTED_CITIES, SPECIFIC_STORES

    @Column(length = 1000)
    private String selectedCities;

    @Column(columnDefinition = "TEXT")
    private String storeLocationsJson;

    @Column(length = 1000)
    private String websiteUrl;

    @Column(length = 1000)
    private String mobileAppUrl;

    @Column(length = 120)
    private String city = "Pan-India";

    @Column(length = 120)
    private String minProfileType = "ALL";

    private boolean verifiedOnly = false;

    @Column(length = 60)
    private String audienceType = "ALL"; // ALL, PROFESSIONALS, EVENTS, VENDORS, PUBLIC

    @Column(length = 1000)
    private String bannerImageUrl;

    @Column(length = 1000)
    private String videoUrl;

    @Column(length = 60)
    private String ctaLabel = "Claim Offer"; // Claim Offer, Get Offer, Apply, Book Now, Contact Brand

    @Column(length = 40)
    private String redemptionMethod = "COUPON_CODE"; // COUPON_CODE, LINK, IN_STORE, AUTO_APPLIED

    @Column(length = 1000)
    private String redemptionUrl;

    @Column(nullable = false, length = 24)
    private String status = "DRAFT"; // DRAFT, ACTIVE, PAUSED, EXPIRED

    private Integer viewCount = 0;
    private Integer clickCount = 0;
    private Integer claimCount = 0;
    private Integer conversionCount = 0;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }

    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }

    public String getBrandLogoUrl() { return brandLogoUrl; }
    public void setBrandLogoUrl(String brandLogoUrl) { this.brandLogoUrl = brandLogoUrl; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getOfferType() { return offerType; }
    public void setOfferType(String offerType) { this.offerType = offerType; }

    public String getShortDescription() { return shortDescription; }
    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }

    public String getTermsAndConditions() { return termsAndConditions; }
    public void setTermsAndConditions(String termsAndConditions) { this.termsAndConditions = termsAndConditions; }

    public BigDecimal getDiscountValue() { return discountValue; }
    public void setDiscountValue(BigDecimal discountValue) { this.discountValue = discountValue; }

    public String getDiscountUnit() { return discountUnit; }
    public void setDiscountUnit(String discountUnit) { this.discountUnit = discountUnit; }

    public BigDecimal getMaxDiscountCap() { return maxDiscountCap; }
    public void setMaxDiscountCap(BigDecimal maxDiscountCap) { this.maxDiscountCap = maxDiscountCap; }

    public BigDecimal getMinOrderValue() { return minOrderValue; }
    public void setMinOrderValue(BigDecimal minOrderValue) { this.minOrderValue = minOrderValue; }

    public String getCouponCode() { return couponCode; }
    public void setCouponCode(String couponCode) { this.couponCode = couponCode; }

    public boolean isAutoApply() { return autoApply; }
    public void setAutoApply(boolean autoApply) { this.autoApply = autoApply; }

    public String getWhatUserGets() { return whatUserGets; }
    public void setWhatUserGets(String whatUserGets) { this.whatUserGets = whatUserGets; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public Integer getTotalUsesAllowed() { return totalUsesAllowed; }
    public void setTotalUsesAllowed(Integer totalUsesAllowed) { this.totalUsesAllowed = totalUsesAllowed; }

    public Integer getPerUserLimit() { return perUserLimit; }
    public void setPerUserLimit(Integer perUserLimit) { this.perUserLimit = perUserLimit; }

    public Integer getTotalClaims() { return totalClaims; }
    public void setTotalClaims(Integer totalClaims) { this.totalClaims = totalClaims; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getOfferCategoryLabel() { return offerCategoryLabel; }
    public void setOfferCategoryLabel(String offerCategoryLabel) { this.offerCategoryLabel = offerCategoryLabel; }

    public String getAvailabilityChannel() { return availabilityChannel; }
    public void setAvailabilityChannel(String availabilityChannel) { this.availabilityChannel = availabilityChannel; }

    public String getAvailabilityScope() { return availabilityScope; }
    public void setAvailabilityScope(String availabilityScope) { this.availabilityScope = availabilityScope; }

    public String getSelectedCities() { return selectedCities; }
    public void setSelectedCities(String selectedCities) { this.selectedCities = selectedCities; }

    public String getStoreLocationsJson() { return storeLocationsJson; }
    public void setStoreLocationsJson(String storeLocationsJson) { this.storeLocationsJson = storeLocationsJson; }

    public String getWebsiteUrl() { return websiteUrl; }
    public void setWebsiteUrl(String websiteUrl) { this.websiteUrl = websiteUrl; }

    public String getMobileAppUrl() { return mobileAppUrl; }
    public void setMobileAppUrl(String mobileAppUrl) { this.mobileAppUrl = mobileAppUrl; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getMinProfileType() { return minProfileType; }
    public void setMinProfileType(String minProfileType) { this.minProfileType = minProfileType; }

    public boolean isVerifiedOnly() { return verifiedOnly; }
    public void setVerifiedOnly(boolean verifiedOnly) { this.verifiedOnly = verifiedOnly; }

    public String getAudienceType() { return audienceType; }
    public void setAudienceType(String audienceType) { this.audienceType = audienceType; }

    public String getBannerImageUrl() { return bannerImageUrl; }
    public void setBannerImageUrl(String bannerImageUrl) { this.bannerImageUrl = bannerImageUrl; }

    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }

    public String getCtaLabel() { return ctaLabel; }
    public void setCtaLabel(String ctaLabel) { this.ctaLabel = ctaLabel; }

    public String getRedemptionMethod() { return redemptionMethod; }
    public void setRedemptionMethod(String redemptionMethod) { this.redemptionMethod = redemptionMethod; }

    public String getRedemptionUrl() { return redemptionUrl; }
    public void setRedemptionUrl(String redemptionUrl) { this.redemptionUrl = redemptionUrl; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }

    public Integer getClickCount() { return clickCount; }
    public void setClickCount(Integer clickCount) { this.clickCount = clickCount; }

    public Integer getClaimCount() { return claimCount; }
    public void setClaimCount(Integer claimCount) { this.claimCount = claimCount; }

    public Integer getConversionCount() { return conversionCount; }
    public void setConversionCount(Integer conversionCount) { this.conversionCount = conversionCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
