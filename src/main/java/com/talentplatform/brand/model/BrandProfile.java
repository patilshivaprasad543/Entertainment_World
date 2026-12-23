package com.talentplatform.brand.model;

import com.talentplatform.brand.enums.PlanType;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_profiles")
public class BrandProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true) private String accountEmail;
    private String brandName;
    private String contactPerson;
    private String legalEntityName;
    private String logoUrl;
    private String companyType;
    private Integer establishedYear;
    private String industryCategory;
    @Column(length = 2000) private String aboutCompany;
    private String websiteUrl;
    private String contactDesignation;
    private String instagramHandle;
    private String gstin;
    private String billingCountry;
    @Column(length = 1000) private String billingAddress;
    @Column(length = 1000) private String permanentAddress;
    private boolean isProfileComplete = false;
    private Long subscriptionPlanId = 1L;
    private boolean subscriptionSelected = false;
    @Enumerated(EnumType.STRING) @Column(length = 40, columnDefinition = "VARCHAR(40)") private PlanType subscriptionTier = PlanType.FREE;
    private String billingState;
    @Enumerated(EnumType.STRING) @Column(length = 40, columnDefinition = "VARCHAR(40)") private PlanType planType = PlanType.FREE;
    @Column(length = 16) private String billingCycle = "MONTHLY";
    private Integer teamSeatsLimit = 1;
    private Integer activeCampaignLimit = 1;
    private LocalDateTime subscriptionLockedUntil;

    public Long getId() { return id; }
    public String getAccountEmail() { return accountEmail; }
    public void setAccountEmail(String accountEmail) { this.accountEmail = accountEmail; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getLegalEntityName() { return legalEntityName; }
    public void setLegalEntityName(String legalEntityName) { this.legalEntityName = legalEntityName; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getCompanyType() { return companyType; }
    public void setCompanyType(String companyType) { this.companyType = companyType; }
    public Integer getEstablishedYear() { return establishedYear; }
    public void setEstablishedYear(Integer establishedYear) { this.establishedYear = establishedYear; }
    public String getIndustryCategory() { return industryCategory; }
    public void setIndustryCategory(String industryCategory) { this.industryCategory = industryCategory; }
    public String getAboutCompany() { return aboutCompany; }
    public void setAboutCompany(String aboutCompany) { this.aboutCompany = aboutCompany; }
    public String getWebsiteUrl() { return websiteUrl; }
    public void setWebsiteUrl(String websiteUrl) { this.websiteUrl = websiteUrl; }
    public String getContactDesignation() { return contactDesignation; }
    public void setContactDesignation(String contactDesignation) { this.contactDesignation = contactDesignation; }
    public String getInstagramHandle() { return instagramHandle; }
    public void setInstagramHandle(String instagramHandle) { this.instagramHandle = instagramHandle; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getBillingCountry() { return billingCountry; }
    public void setBillingCountry(String billingCountry) { this.billingCountry = billingCountry; }
    public String getPermanentAddress() { return permanentAddress; }
    public void setPermanentAddress(String permanentAddress) { this.permanentAddress = permanentAddress; }
    public String getBillingAddress() { return billingAddress; }
    public void setBillingAddress(String billingAddress) { this.billingAddress = billingAddress; }
    @JsonProperty("isProfileComplete")
    public boolean isProfileComplete() {
        return isProfileComplete || (brandName != null && !brandName.isBlank()
                && companyType != null && !companyType.isBlank()
                && industryCategory != null && !industryCategory.isBlank());
    }
    @JsonProperty("isProfileComplete")
    public void setProfileComplete(boolean profileComplete) { isProfileComplete = profileComplete; }
    @Transient
    @JsonProperty("profileComplete")
    public boolean getProfileCompletedFlag() {
        return isProfileComplete();
    }
    public boolean isSubscriptionSelected() { return subscriptionSelected; }
    public void setSubscriptionSelected(boolean subscriptionSelected) { this.subscriptionSelected = subscriptionSelected; }
    public Long getSubscriptionPlanId() { return subscriptionPlanId; }
    public PlanType getSubscriptionTier() {
        PlanType value = subscriptionTier == null ? getPlanType() : subscriptionTier;
        if (value == PlanType.PRO_3999 && Long.valueOf(4L).equals(subscriptionPlanId)) return PlanType.ENTERPRISE;
        return value == null ? PlanType.FREE : value;
    }
    public void setSubscriptionPlanId(Long subscriptionPlanId) { this.subscriptionPlanId = subscriptionPlanId; }
    public void setSubscriptionTier(PlanType subscriptionTier) {
        PlanType target = subscriptionTier == null ? PlanType.FREE : subscriptionTier;
        setPlanType(target);
        this.subscriptionPlanId = switch (target) {
            case FREE -> 1L;
            case BASIC -> 2L;
            case PREMIUM_1499 -> 3L;
            case PRO_3999 -> 4L;
            default -> (long) (target.ordinal() + 1);
        };
        if (target == PlanType.ENTERPRISE) {
            this.activeCampaignLimit = Integer.MAX_VALUE;
            this.teamSeatsLimit = Integer.MAX_VALUE;
        }
    }
    public String getBillingState() { return billingState; }
    public void setBillingState(String billingState) { this.billingState = billingState; }
    public PlanType getPlanType() { return planType; }
    public void setPlanType(PlanType planType) { this.planType = planType; this.subscriptionTier = planType; this.subscriptionPlanId = (long) (planType.ordinal() + 1); this.activeCampaignLimit = planType.getActiveCampaignLimit(); this.teamSeatsLimit = planType.getTeamSeatsLimit(); }
    public String getBillingCycle() { return billingCycle == null ? "MONTHLY" : billingCycle; }
    public void setBillingCycle(String billingCycle) { this.billingCycle = billingCycle; }
    public Integer getTeamSeatsLimit() { return teamSeatsLimit; }
    public Integer getActiveCampaignLimit() { return activeCampaignLimit; }
    public LocalDateTime getSubscriptionLockedUntil() { return subscriptionLockedUntil; }
    public void setSubscriptionLockedUntil(LocalDateTime subscriptionLockedUntil) { this.subscriptionLockedUntil = subscriptionLockedUntil; }
}
