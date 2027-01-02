package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "production_houses", indexes = {
        @Index(name = "idx_ph_user_account", columnList = "user_account_id"),
        @Index(name = "idx_ph_status", columnList = "verification_status"),
        @Index(name = "idx_ph_city", columnList = "city")
})
public class ProductionHouse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_account_id", nullable = false, unique = true)
    private UserAccount userAccount;

    // Company details
    @Column(nullable = false, length = 200)
    private String companyName;

    @Column(nullable = false, length = 60)
    private String companyType; // Private Limited, LLP, Partnership, Proprietorship

    private Integer yearEstablished;

    @Column(nullable = false, length = 600)
    private String registeredOfficeAddress;

    @Column(nullable = false, length = 120)
    private String city;

    @Column(nullable = false, length = 120)
    private String state;

    @Column(nullable = false, length = 180)
    private String officialEmail;

    @Column(nullable = false, length = 40)
    private String phoneNumber;

    @Column(length = 40)
    private String whatsappNumber;

    @Column(length = 300)
    private String websiteUrl;

    @Column(length = 300)
    private String instagramUrl;

    @Column(length = 300)
    private String youtubeUrl;

    @Column(length = 300)
    private String linkedinUrl;

    @Column(length = 2000)
    private String description;

    @Column(length = 400)
    private String logoUrl;

    @Column(length = 40)
    private String gstin;

    @Column(length = 30)
    private String panNumber;

    @Column(columnDefinition = "TEXT")
    private String showreelVideosJson;

    // Contact person
    @Column(nullable = false, length = 160)
    private String contactPersonName;

    @Column(nullable = false, length = 120)
    private String contactPersonDesignation;

    @Column(nullable = false, length = 40)
    private String contactPersonMobile;

    @Column(nullable = false, length = 180)
    private String contactPersonEmail;

    // Proof of work (newcomer support)
    @Column(nullable = false)
    private boolean newcomerWithoutPastProjects = false;

    @Column(length = 2000)
    private String sampleWorkNote;

    @Column(length = 1000)
    private String sampleWorkLinks;

    // Account declarations
    @Column(nullable = false)
    private boolean termsAccepted = false;

    @Column(nullable = false)
    private boolean noActorFeeDeclared = false;

    // Verification & governance workflow
    @Column(name = "verification_status", nullable = false, length = 30)
    private String verificationStatus = "PENDING"; // PENDING, UNDER_REVIEW, APPROVED, REJECTED, NEED_MORE_INFO

    @Column(nullable = false)
    private boolean verifiedBadge = false;

    @Column(nullable = false)
    private boolean suspended = false;

    @Column(name = "is_main_production_house", nullable = false)
    private boolean mainProductionHouse = false;

    @Column(name = "main_ph_singleton_key", unique = true)
    private Integer mainPhSingletonKey;

    @Column(length = 1500)
    private String adminNote;

    @Column(length = 1500)
    private String rejectionReason;

    @Column(length = 160)
    private String reviewedBy;

    private LocalDateTime reviewedAt;
    private LocalDateTime submittedAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public UserAccount getUserAccount() { return userAccount; }
    public void setUserAccount(UserAccount userAccount) { this.userAccount = userAccount; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getCompanyType() { return companyType; }
    public void setCompanyType(String companyType) { this.companyType = companyType; }

    public Integer getYearEstablished() { return yearEstablished; }
    public void setYearEstablished(Integer yearEstablished) { this.yearEstablished = yearEstablished; }

    public String getRegisteredOfficeAddress() { return registeredOfficeAddress; }
    public void setRegisteredOfficeAddress(String registeredOfficeAddress) { this.registeredOfficeAddress = registeredOfficeAddress; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getOfficialEmail() { return officialEmail; }
    public void setOfficialEmail(String officialEmail) { this.officialEmail = officialEmail; }

    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }

    public String getWhatsappNumber() { return whatsappNumber; }
    public void setWhatsappNumber(String whatsappNumber) { this.whatsappNumber = whatsappNumber; }

    public String getWebsiteUrl() { return websiteUrl; }
    public void setWebsiteUrl(String websiteUrl) { this.websiteUrl = websiteUrl; }

    public String getInstagramUrl() { return instagramUrl; }
    public void setInstagramUrl(String instagramUrl) { this.instagramUrl = instagramUrl; }

    public String getYoutubeUrl() { return youtubeUrl; }
    public void setYoutubeUrl(String youtubeUrl) { this.youtubeUrl = youtubeUrl; }

    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }

    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }

    public String getPanNumber() { return panNumber; }
    public void setPanNumber(String panNumber) { this.panNumber = panNumber; }

    public String getShowreelVideosJson() { return showreelVideosJson; }
    public void setShowreelVideosJson(String showreelVideosJson) { this.showreelVideosJson = showreelVideosJson; }

    public String getContactPersonName() { return contactPersonName; }
    public void setContactPersonName(String contactPersonName) { this.contactPersonName = contactPersonName; }

    public String getContactPersonDesignation() { return contactPersonDesignation; }
    public void setContactPersonDesignation(String contactPersonDesignation) { this.contactPersonDesignation = contactPersonDesignation; }

    public String getContactPersonMobile() { return contactPersonMobile; }
    public void setContactPersonMobile(String contactPersonMobile) { this.contactPersonMobile = contactPersonMobile; }

    public String getContactPersonEmail() { return contactPersonEmail; }
    public void setContactPersonEmail(String contactPersonEmail) { this.contactPersonEmail = contactPersonEmail; }

    public boolean isNewcomerWithoutPastProjects() { return newcomerWithoutPastProjects; }
    public void setNewcomerWithoutPastProjects(boolean newcomerWithoutPastProjects) { this.newcomerWithoutPastProjects = newcomerWithoutPastProjects; }

    public String getSampleWorkNote() { return sampleWorkNote; }
    public void setSampleWorkNote(String sampleWorkNote) { this.sampleWorkNote = sampleWorkNote; }

    public String getSampleWorkLinks() { return sampleWorkLinks; }
    public void setSampleWorkLinks(String sampleWorkLinks) { this.sampleWorkLinks = sampleWorkLinks; }

    public boolean isTermsAccepted() { return termsAccepted; }
    public void setTermsAccepted(boolean termsAccepted) { this.termsAccepted = termsAccepted; }

    public boolean isNoActorFeeDeclared() { return noActorFeeDeclared; }
    public void setNoActorFeeDeclared(boolean noActorFeeDeclared) { this.noActorFeeDeclared = noActorFeeDeclared; }

    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }

    public boolean isVerifiedBadge() { return verifiedBadge; }
    public void setVerifiedBadge(boolean verifiedBadge) { this.verifiedBadge = verifiedBadge; }

    public boolean isSuspended() { return suspended; }
    public void setSuspended(boolean suspended) { this.suspended = suspended; }

    public boolean isMainProductionHouse() { return mainProductionHouse; }
    public void setMainProductionHouse(boolean mainProductionHouse) {
        this.mainProductionHouse = mainProductionHouse;
        this.mainPhSingletonKey = mainProductionHouse ? 1 : null;
    }

    public Integer getMainPhSingletonKey() { return mainPhSingletonKey; }
    public void setMainPhSingletonKey(Integer mainPhSingletonKey) { this.mainPhSingletonKey = mainPhSingletonKey; }

    public String getAdminNote() { return adminNote; }
    public void setAdminNote(String adminNote) { this.adminNote = adminNote; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
