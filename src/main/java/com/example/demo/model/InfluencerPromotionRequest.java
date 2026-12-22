package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "influencer_promotion_requests")
public class InfluencerPromotionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String requestCode;

    private Long campaignId;

    @Column(nullable = false)
    private Long castingCompanyId;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    @Column(nullable = false)
    private Long influencerId;

    private Long talentProfileId;

    @Column(nullable = false, length = 200)
    private String movieTitle;

    @Column(length = 500)
    private String posterOrMediaKitUrl;

    private LocalDate releaseOrAuditionDate;

    private LocalDate contractExpiryDate;

    @Column(nullable = false, length = 200)
    private String deliverables = "Instagram Reel";

    @Column(length = 80)
    private String targetLanguage;

    @Column(length = 120)
    private String targetRegion;

    @Column(nullable = false, length = 40)
    private String offerType = "FIXED_PAID"; // FIXED_PAID, BARTER_PREMIERE, PAID_AFFILIATE

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal offerAmount = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String customBrief;

    @Column(length = 500)
    private String mandatoryHashtags;

    @Column(nullable = false, length = 32)
    private String status = "REQUEST_SENT"; // REQUEST_SENT, ACCEPTED, DECLINED, DRAFT_SUBMITTED, CHANGES_REQUESTED, APPROVED_LIVE, COMPLETED

    @Column(length = 500)
    private String draftUrl;

    @Column(length = 500)
    private String livePostUrl;

    @Column(nullable = false)
    private Long postReachViews = 0L;

    @Column(length = 1500)
    private String revisionNotes;

    @Column(nullable = false, length = 32)
    private String paymentStatus = "UNPAID"; // UNPAID, ESCROW_FUNDED, RELEASED, BARTER_CONFIRMED

    @Column(length = 120)
    private String razorpayOrderId;

    @Column(length = 120)
    private String razorpayPaymentId;

    @Column(length = 120)
    private String boostRazorpayOrderId;

    @Column(length = 120)
    private String boostRazorpayPaymentId;

    @Column(nullable = false)
    private boolean isBoosted = false;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public InfluencerPromotionRequest() {}

    public Long getId() { return id; }
    public String getRequestCode() { return requestCode; }
    public void setRequestCode(String requestCode) { this.requestCode = requestCode; }
    public Long getCampaignId() { return campaignId; }
    public void setCampaignId(Long campaignId) { this.campaignId = campaignId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getInfluencerId() { return influencerId; }
    public void setInfluencerId(Long influencerId) { this.influencerId = influencerId; }
    public Long getTalentProfileId() { return talentProfileId; }
    public void setTalentProfileId(Long talentProfileId) { this.talentProfileId = talentProfileId; }
    public String getMovieTitle() { return movieTitle; }
    public void setMovieTitle(String movieTitle) { this.movieTitle = movieTitle; }
    public String getPosterOrMediaKitUrl() { return posterOrMediaKitUrl; }
    public void setPosterOrMediaKitUrl(String posterOrMediaKitUrl) { this.posterOrMediaKitUrl = posterOrMediaKitUrl; }
    public LocalDate getReleaseOrAuditionDate() { return releaseOrAuditionDate; }
    public void setReleaseOrAuditionDate(LocalDate releaseOrAuditionDate) { this.releaseOrAuditionDate = releaseOrAuditionDate; }
    public String getDeliverables() { return deliverables; }
    public void setDeliverables(String deliverables) { this.deliverables = deliverables; }
    public String getTargetLanguage() { return targetLanguage; }
    public void setTargetLanguage(String targetLanguage) { this.targetLanguage = targetLanguage; }
    public String getTargetRegion() { return targetRegion; }
    public void setTargetRegion(String targetRegion) { this.targetRegion = targetRegion; }
    public String getOfferType() { return offerType; }
    public void setOfferType(String offerType) { this.offerType = offerType; }
    public BigDecimal getOfferAmount() { return offerAmount; }
    public void setOfferAmount(BigDecimal offerAmount) { this.offerAmount = offerAmount; }
    public String getCustomBrief() { return customBrief; }
    public void setCustomBrief(String customBrief) { this.customBrief = customBrief; }
    public String getMandatoryHashtags() { return mandatoryHashtags; }
    public void setMandatoryHashtags(String mandatoryHashtags) { this.mandatoryHashtags = mandatoryHashtags; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDraftUrl() { return draftUrl; }
    public void setDraftUrl(String draftUrl) { this.draftUrl = draftUrl; }
    public String getLivePostUrl() { return livePostUrl; }
    public void setLivePostUrl(String livePostUrl) { this.livePostUrl = livePostUrl; }
    public Long getPostReachViews() { return postReachViews; }
    public void setPostReachViews(Long postReachViews) { this.postReachViews = postReachViews; }
    public String getRevisionNotes() { return revisionNotes; }
    public void setRevisionNotes(String revisionNotes) { this.revisionNotes = revisionNotes; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public String getBoostRazorpayOrderId() { return boostRazorpayOrderId; }
    public void setBoostRazorpayOrderId(String boostRazorpayOrderId) { this.boostRazorpayOrderId = boostRazorpayOrderId; }
    public String getBoostRazorpayPaymentId() { return boostRazorpayPaymentId; }
    public void setBoostRazorpayPaymentId(String boostRazorpayPaymentId) { this.boostRazorpayPaymentId = boostRazorpayPaymentId; }
    public boolean isBoosted() { return isBoosted; }
    public void setBoosted(boolean boosted) { isBoosted = boosted; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDate getContractExpiryDate() { return contractExpiryDate; }
    public void setContractExpiryDate(LocalDate contractExpiryDate) { this.contractExpiryDate = contractExpiryDate; }
}
