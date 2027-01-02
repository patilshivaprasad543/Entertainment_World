package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "investor_profiles", indexes = {
        @Index(name = "idx_inv_user", columnList = "user_account_id", unique = true)
})
public class InvestorProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_account_id", nullable = false, unique = true)
    private UserAccount userAccount;

    @Column(nullable = false, length = 150)
    private String investorName;

    @Column(length = 150)
    private String firmName;

    @Column(precision = 15, scale = 2)
    private BigDecimal minTicketSize = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    private BigDecimal maxTicketSize = BigDecimal.ZERO;

    @Column(length = 600)
    private String preferredGenres = "";

    @Column(length = 60)
    private String investmentModel = "Equity"; // Equity, Revenue Share, Co-Production, Debt

    @Column(length = 2000)
    private String bio;

    @Column(length = 80)
    private String city;

    @Column(length = 255)
    private String websiteUrl;

    @Column(nullable = false)
    private boolean verified = false;

    @Column(name = "is_verified", nullable = false)
    private boolean isVerified = false;

    @Column(nullable = false, length = 24)
    private String subscriptionTier = "FREE"; // FREE, PRO, ENTERPRISE

    @Column(nullable = false, length = 24)
    private String subscriptionStatus = "ACTIVE"; // ACTIVE, INACTIVE, EXPIRED

    @Column(length = 120)
    private String razorpayOrderId;

    @Column(length = 120)
    private String razorpayPaymentId;

    private LocalDateTime planExpiryDate;

    @Column(nullable = false)
    private int monthlyRequestsUsed = 0;

    private LocalDateTime monthlyQuotaResetAt;

    @Column(nullable = false)
    private boolean isPromoted = false;

    private LocalDateTime promotionExpiryDate;

    @Column(length = 64)
    private String promotionPackageCode;

    @Column(length = 120)
    private String promotionRazorpayOrderId;

    @Column(length = 120)
    private String promotionRazorpayPaymentId;

    @Column(columnDefinition = "TEXT")
    private String ndaSignedProjects;

    @Column(columnDefinition = "TEXT")
    private String teamMembersJson;

    @Column(name = "pan_or_cin", length = 40)
    private String panOrCin;

    @Column(name = "company_name", length = 200)
    private String companyName;

    @Column(name = "company_reg_number", length = 80)
    private String companyRegNumber;

    @Column(name = "company_pan", length = 20)
    private String companyPan;

    @Column(name = "company_gst_number", length = 24)
    private String companyGstNumber;

    @Column(name = "investor_type", length = 60)
    private String investorType;

    @Column(name = "registered_bank_name", length = 150)
    private String registeredBankName;

    @Column(name = "registered_bank_account_last4", length = 8)
    private String registeredBankAccountLast4;

    @Column(name = "registered_bank_ifsc", length = 20)
    private String registeredBankIfsc;

    @Column(name = "kyc_status", length = 32)
    private String kycStatus = "PENDING_REVIEW";

    @Column(name = "kyc_remarks", length = 500)
    private String kycRemarks;

    @Column(name = "kyc_reviewed_by", length = 150)
    private String kycReviewedBy;

    @Column(name = "kyc_reviewed_by_admin_at")
    private LocalDateTime kycReviewedByAdminAt;

    private LocalDateTime updatedAt;

    public InvestorProfile() {}

    public List<String> getPreferredGenresList() {
        if (preferredGenres == null || preferredGenres.isBlank()) {
            return List.of();
        }
        return Arrays.stream(preferredGenres.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    public Long getId() { return id; }
    public UserAccount getUserAccount() { return userAccount; }
    public void setUserAccount(UserAccount userAccount) { this.userAccount = userAccount; }
    public String getInvestorName() { return investorName; }
    public void setInvestorName(String investorName) { this.investorName = investorName; }
    public String getFirmName() { return firmName; }
    public void setFirmName(String firmName) { this.firmName = firmName; }
    public BigDecimal getMinTicketSize() { return minTicketSize; }
    public void setMinTicketSize(BigDecimal minTicketSize) { this.minTicketSize = minTicketSize; }
    public BigDecimal getMaxTicketSize() { return maxTicketSize; }
    public void setMaxTicketSize(BigDecimal maxTicketSize) { this.maxTicketSize = maxTicketSize; }
    public String getPreferredGenres() { return preferredGenres; }
    public void setPreferredGenres(String preferredGenres) { this.preferredGenres = preferredGenres; }
    public String getInvestmentModel() { return investmentModel; }
    public void setInvestmentModel(String investmentModel) { this.investmentModel = investmentModel; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getWebsiteUrl() { return websiteUrl; }
    public void setWebsiteUrl(String websiteUrl) { this.websiteUrl = websiteUrl; }
    public boolean isVerified() { return verified || isVerified; }
    public void setVerified(boolean verified) { this.verified = verified; this.isVerified = verified; }
    public boolean isIsVerified() { return verified || isVerified; }
    public void setIsVerified(boolean isVerified) { this.isVerified = isVerified; this.verified = isVerified; }
    public String getSubscriptionTier() { return subscriptionTier; }
    public void setSubscriptionTier(String subscriptionTier) { this.subscriptionTier = subscriptionTier; }
    public String getSubscriptionStatus() { return subscriptionStatus; }
    public void setSubscriptionStatus(String subscriptionStatus) { this.subscriptionStatus = subscriptionStatus; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public LocalDateTime getPlanExpiryDate() { return planExpiryDate; }
    public void setPlanExpiryDate(LocalDateTime planExpiryDate) { this.planExpiryDate = planExpiryDate; }
    public int getMonthlyRequestsUsed() { return monthlyRequestsUsed; }
    public void setMonthlyRequestsUsed(int monthlyRequestsUsed) { this.monthlyRequestsUsed = monthlyRequestsUsed; }
    public LocalDateTime getMonthlyQuotaResetAt() { return monthlyQuotaResetAt; }
    public void setMonthlyQuotaResetAt(LocalDateTime monthlyQuotaResetAt) { this.monthlyQuotaResetAt = monthlyQuotaResetAt; }
    public boolean isPromoted() { return isPromoted; }
    public void setPromoted(boolean promoted) { isPromoted = promoted; }
    public boolean isIsPromoted() { return isPromoted; }
    public void setIsPromoted(boolean isPromoted) { this.isPromoted = isPromoted; }
    public LocalDateTime getPromotionExpiryDate() { return promotionExpiryDate; }
    public void setPromotionExpiryDate(LocalDateTime promotionExpiryDate) { this.promotionExpiryDate = promotionExpiryDate; }
    public String getPromotionPackageCode() { return promotionPackageCode; }
    public void setPromotionPackageCode(String promotionPackageCode) { this.promotionPackageCode = promotionPackageCode; }
    public String getPromotionRazorpayOrderId() { return promotionRazorpayOrderId; }
    public void setPromotionRazorpayOrderId(String promotionRazorpayOrderId) { this.promotionRazorpayOrderId = promotionRazorpayOrderId; }
    public String getPromotionRazorpayPaymentId() { return promotionRazorpayPaymentId; }
    public void setPromotionRazorpayPaymentId(String promotionRazorpayPaymentId) { this.promotionRazorpayPaymentId = promotionRazorpayPaymentId; }
    public String getNdaSignedProjects() { return ndaSignedProjects; }
    public void setNdaSignedProjects(String ndaSignedProjects) { this.ndaSignedProjects = ndaSignedProjects; }
    public String getTeamMembersJson() { return teamMembersJson; }
    public void setTeamMembersJson(String teamMembersJson) { this.teamMembersJson = teamMembersJson; }
    public String getPanOrCin() { return panOrCin; }
    public void setPanOrCin(String panOrCin) { this.panOrCin = panOrCin; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getCompanyRegNumber() { return companyRegNumber; }
    public void setCompanyRegNumber(String companyRegNumber) { this.companyRegNumber = companyRegNumber; }
    public String getCompanyPan() { return companyPan; }
    public void setCompanyPan(String companyPan) { this.companyPan = companyPan; }
    public String getCompanyGstNumber() { return companyGstNumber; }
    public void setCompanyGstNumber(String companyGstNumber) { this.companyGstNumber = companyGstNumber; }
    public String getInvestorType() { return investorType; }
    public void setInvestorType(String investorType) { this.investorType = investorType; }
    public String getRegisteredBankName() { return registeredBankName; }
    public void setRegisteredBankName(String registeredBankName) { this.registeredBankName = registeredBankName; }
    public String getRegisteredBankAccountLast4() { return registeredBankAccountLast4; }
    public void setRegisteredBankAccountLast4(String registeredBankAccountLast4) { this.registeredBankAccountLast4 = registeredBankAccountLast4; }
    public String getRegisteredBankIfsc() { return registeredBankIfsc; }
    public void setRegisteredBankIfsc(String registeredBankIfsc) { this.registeredBankIfsc = registeredBankIfsc; }
    public String getKycStatus() { return kycStatus; }
    public void setKycStatus(String kycStatus) { this.kycStatus = kycStatus; }
    public String getKycRemarks() { return kycRemarks; }
    public void setKycRemarks(String kycRemarks) { this.kycRemarks = kycRemarks; }
    public String getKycReviewedBy() { return kycReviewedBy; }
    public void setKycReviewedBy(String kycReviewedBy) { this.kycReviewedBy = kycReviewedBy; }
    public LocalDateTime getKycReviewedByAdminAt() { return kycReviewedByAdminAt; }
    public void setKycReviewedByAdminAt(LocalDateTime kycReviewedByAdminAt) { this.kycReviewedByAdminAt = kycReviewedByAdminAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
