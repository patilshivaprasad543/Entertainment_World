package com.talentplatform.brand.service;

import com.example.demo.model.BrandPromotionRequest;
import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.BrandPromotionRequestRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.ProfessionalAvailabilitySyncService;
import com.talentplatform.brand.model.BrandCampaignPitch;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromoPostRequest;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandCampaignPitchRepository;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromoPostRequestRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Keeps the Brand Campaigns module (campaigns, brand_campaign_pitches) and
 * the Brand Promotions module (brand_promo_post_requests, brand_promotion_requests)
 * synchronized bi-directionally without creating premature payment records.
 */
@Service
public class CampaignPromotionSyncService {

    public static final String SRC_CAMPAIGN = "CAMPAIGN";

    private final BrandPromoPostRequestRepository promoPostRequestRepo;
    private final BrandCampaignPitchRepository pitchRepo;
    private final BrandPromotionRequestRepository brandPromotionRequestRepo;
    private final BrandProfileRepository brandProfileRepo;
    private final CampaignRepository campaignRepo;
    private final UserAccountRepository userAccountRepo;
    private final TalentProfileRepository talentProfileRepo;
    private final VendorNotificationRepository vendorNotificationRepo;
    private final NotificationRepository brandNotificationRepo;

    @Autowired(required = false)
    private ProfessionalAvailabilitySyncService availabilitySyncService;

    @Autowired(required = false)
    private BrandProfessionalContractRepository brandContractRepo;

    public CampaignPromotionSyncService(
            BrandPromoPostRequestRepository promoPostRequestRepo,
            BrandCampaignPitchRepository pitchRepo,
            BrandPromotionRequestRepository brandPromotionRequestRepo,
            BrandProfileRepository brandProfileRepo,
            CampaignRepository campaignRepo,
            UserAccountRepository userAccountRepo,
            TalentProfileRepository talentProfileRepo,
            VendorNotificationRepository vendorNotificationRepo,
            NotificationRepository brandNotificationRepo
    ) {
        this.promoPostRequestRepo = promoPostRequestRepo;
        this.pitchRepo = pitchRepo;
        this.brandPromotionRequestRepo = brandPromotionRequestRepo;
        this.brandProfileRepo = brandProfileRepo;
        this.campaignRepo = campaignRepo;
        this.userAccountRepo = userAccountRepo;
        this.talentProfileRepo = talentProfileRepo;
        this.vendorNotificationRepo = vendorNotificationRepo;
        this.brandNotificationRepo = brandNotificationRepo;
    }

    @Transactional
    public BrandCampaignPitch syncPitchFromPromoPostRequest(BrandPromoPostRequest req) {
        if (req == null || !SRC_CAMPAIGN.equalsIgnoreCase(str(req.getPostSource()))) {
            return null;
        }
        if (req.getPromoPostId() == null || req.getProfessionalUserId() == null) {
            return null;
        }
        Campaign campaign = campaignRepo.findById(req.getPromoPostId()).orElse(null);
        Long brandId = req.getBrandId() != null ? req.getBrandId() : (campaign != null ? campaign.getBrandId() : null);
        String mappedStatus = mapPromoStatusToPitch(req.getStatus());
        BigDecimal effectiveQuote = firstPositive(req.getProposedAmount(), campaign != null ? campaign.getBudgetPerTalent() : null);

        Optional<BrandCampaignPitch> existingOpt = pitchRepo
                .findFirstByCampaignIdAndApplicantUserIdOrderByIdDesc(req.getPromoPostId(), req.getProfessionalUserId());
        if (existingOpt.isPresent()) {
            BrandCampaignPitch existing = existingOpt.get();
            String currentStatus = str(existing.getStatus()).toUpperCase(Locale.ROOT);
            if ("HIRED".equals(currentStatus) && !"HIRED".equals(mappedStatus)) {
                return existing;
            }
            if ("DECLINED".equals(currentStatus) && "APPLIED".equals(mappedStatus)) {
                existing.setStatus("APPLIED");
                existing.setPitchMessage(firstNonBlank(req.getMessage(), existing.getPitchMessage()));
                if (req.getPortfolioUrl() != null && !req.getPortfolioUrl().isBlank()) {
                    existing.setPortfolioUrl(req.getPortfolioUrl());
                }
                existing.setQuoteInr(effectiveQuote);
                existing.setCreatedAt(LocalDateTime.now());
            } else {
                existing.setStatus(mappedStatus);
                if (existing.getQuoteInr() == null || existing.getQuoteInr().compareTo(BigDecimal.ZERO) <= 0) {
                    existing.setQuoteInr(effectiveQuote);
                }
                if (isBlank(existing.getPitchMessage()) && !isBlank(req.getMessage())) {
                    existing.setPitchMessage(req.getMessage());
                }
                if (isBlank(existing.getPortfolioUrl()) && !isBlank(req.getPortfolioUrl())) {
                    existing.setPortfolioUrl(req.getPortfolioUrl());
                }
            }
            if (isBlank(existing.getApplicantEmail()) && !isBlank(req.getProfessionalEmail())) {
                existing.setApplicantEmail(req.getProfessionalEmail());
            }
            if (existing.getBrandId() == null && brandId != null) {
                existing.setBrandId(brandId);
            }
            BrandCampaignPitch saved = pitchRepo.save(existing);
            syncAvailability(saved.getApplicantUserId());
            return saved;
        }

        BrandCampaignPitch pitch = new BrandCampaignPitch();
        pitch.setBrandId(brandId);
        pitch.setCampaignId(req.getPromoPostId());
        pitch.setCampaignTitle(firstNonBlank(req.getPostTitle(), campaign != null ? campaign.getTitle() : null, "Brand Campaign"));
        pitch.setApplicantUserId(req.getProfessionalUserId());
        pitch.setApplicantName(firstNonBlank(req.getProfessionalName(), req.getProfessionalEmail(), "Creator"));
        pitch.setApplicantEmail(req.getProfessionalEmail());
        pitch.setApplicantRole(firstNonBlank(req.getProfessionalRole(), "ACTOR"));
        pitch.setPortfolioUrl(req.getPortfolioUrl());
        pitch.setPitchMessage(firstNonBlank(req.getMessage(), "Interested in collaborating on this campaign."));
        pitch.setQuoteInr(effectiveQuote);
        pitch.setStatus(mappedStatus);
        pitch.setCreatedAt(req.getCreatedAt() != null ? req.getCreatedAt() : LocalDateTime.now());
        BrandCampaignPitch saved = pitchRepo.save(pitch);

        if (brandId != null && "APPLIED".equals(mappedStatus)) {
            Notification note = new Notification();
            note.setBrandId(brandId);
            note.setType("APPLICANT_PITCH");
            note.setMessage(saved.getApplicantName() + " (" + saved.getApplicantRole() + ") applied to \""
                    + saved.getCampaignTitle() + "\" with quote ₹" + effectiveQuote.toPlainString() + ".");
            note.setRead(false);
            brandNotificationRepo.save(note);
        }
        return saved;
    }

    @Transactional
    public BrandPromoPostRequest syncPromoPostRequestFromPitch(
            BrandCampaignPitch pitch,
            Campaign campaign,
            UserAccount brandUser
    ) {
        if (pitch == null || pitch.getCampaignId() == null || pitch.getApplicantUserId() == null) {
            return null;
        }
        Campaign resolvedCampaign = campaign != null ? campaign : campaignRepo.findById(pitch.getCampaignId()).orElse(null);
        Long brandId = pitch.getBrandId() != null ? pitch.getBrandId() : (resolvedCampaign != null ? resolvedCampaign.getBrandId() : null);
        BrandProfile brand = brandId != null ? brandProfileRepo.findById(brandId).orElse(null) : null;
        UserAccount resolvedBrandUser = brandUser;
        if (resolvedBrandUser == null && brand != null && !isBlank(brand.getAccountEmail())) {
            resolvedBrandUser = userAccountRepo.findFirstByEmailIgnoreCase(brand.getAccountEmail()).orElse(null);
        }
        UserAccount pro = userAccountRepo.findById(pitch.getApplicantUserId()).orElse(null);
        String mappedStatus = mapPitchStatusToPromo(pitch.getStatus());
        BigDecimal effectiveAmount = firstPositive(pitch.getQuoteInr(), resolvedCampaign != null ? resolvedCampaign.getBudgetPerTalent() : null);
        String postTitle = firstNonBlank(pitch.getCampaignTitle(), resolvedCampaign != null ? resolvedCampaign.getTitle() : null, "Brand Campaign");
        String deliverables = firstNonBlank(resolvedCampaign != null ? resolvedCampaign.getDeliverables() : null, "Instagram Reel & Story");

        Optional<BrandPromoPostRequest> existingOpt = promoPostRequestRepo
                .findFirstByPostSourceAndPromoPostIdAndProfessionalUserIdOrderByIdDesc(
                        SRC_CAMPAIGN, pitch.getCampaignId(), pitch.getApplicantUserId());
        if (existingOpt.isPresent()) {
            BrandPromoPostRequest existing = existingOpt.get();
            String currentStatus = str(existing.getStatus()).toUpperCase(Locale.ROOT);
            if ("COMPLETED".equals(currentStatus) && !"COMPLETED".equals(mappedStatus)) {
                return existing;
            }
            if ("STARTED".equals(currentStatus) && !"COMPLETED".equals(mappedStatus) && !"CANCELLED".equals(mappedStatus)) {
                return existing;
            }
            if ("HIRED".equals(currentStatus) && !Set.of("HIRED", "STARTED", "COMPLETED", "CANCELLED").contains(mappedStatus)) {
                return existing;
            }
            if ("DECLINED".equals(currentStatus) && "PENDING".equals(mappedStatus)) {
                existing.setStatus("PENDING");
                existing.setMessage(firstNonBlank(pitch.getPitchMessage(), existing.getMessage()));
                existing.setProposedAmount(effectiveAmount);
                if (!isBlank(pitch.getPortfolioUrl())) existing.setPortfolioUrl(pitch.getPortfolioUrl());
                existing.setBrandNote(null);
                existing.setRespondedAt(null);
            } else if (!mappedStatus.equals(currentStatus)) {
                existing.setStatus(mappedStatus);
                if (Set.of("SHORTLISTED", "ACCEPTED", "HIRED", "COMPLETED", "DECLINED", "CANCELLED").contains(mappedStatus)) {
                    existing.setRespondedAt(LocalDateTime.now());
                }
            }
            if (existing.getBrandId() == null && brandId != null) existing.setBrandId(brandId);
            if (existing.getBrandUserId() == null && resolvedBrandUser != null) existing.setBrandUserId(resolvedBrandUser.getId());
            if (isBlank(existing.getBrandName()) && brand != null) existing.setBrandName(firstNonBlank(brand.getBrandName(), "Brand Partner"));
            if (isBlank(existing.getProfessionalEmail()) && (pro != null || !isBlank(pitch.getApplicantEmail()))) {
                existing.setProfessionalEmail(firstNonBlank(pitch.getApplicantEmail(), pro != null ? pro.getEmail() : null));
            }
            if ((existing.getProposedAmount() == null || existing.getProposedAmount().compareTo(BigDecimal.ZERO) <= 0)
                    && effectiveAmount.compareTo(BigDecimal.ZERO) > 0) {
                existing.setProposedAmount(effectiveAmount);
            }
            existing.setUpdatedAt(LocalDateTime.now());
            return promoPostRequestRepo.save(existing);
        }

        BrandPromoPostRequest req = new BrandPromoPostRequest();
        req.setPostSource(SRC_CAMPAIGN);
        req.setPromoPostId(pitch.getCampaignId());
        req.setPostTitle(postTitle);
        req.setBrandId(brandId);
        req.setBrandUserId(resolvedBrandUser != null ? resolvedBrandUser.getId() : null);
        req.setBrandName(firstNonBlank(
                brand != null ? brand.getBrandName() : null,
                resolvedBrandUser != null ? resolvedBrandUser.getOrganizationName() : null,
                resolvedBrandUser != null ? resolvedBrandUser.getFullName() : null,
                "Brand Partner"
        ));
        req.setProfessionalUserId(pitch.getApplicantUserId());
        req.setProfessionalName(firstNonBlank(pitch.getApplicantName(), pro != null ? pro.getFullName() : null, pro != null ? pro.getEmail() : null, "Creator"));
        req.setProfessionalEmail(firstNonBlank(pitch.getApplicantEmail(), pro != null ? pro.getEmail() : null));
        req.setProfessionalRole(firstNonBlank(pitch.getApplicantRole(), pro != null && pro.getRole() != null ? pro.getRole().name() : null, "ACTOR"));
        req.setMessage(firstNonBlank(pitch.getPitchMessage(), "Applied to brand campaign."));
        req.setProposedAmount(effectiveAmount);
        req.setDeliverables(deliverables);
        req.setPortfolioUrl(trimToNull(pitch.getPortfolioUrl()));
        req.setStatus(mappedStatus);
        req.setCreatedAt(pitch.getCreatedAt() != null ? pitch.getCreatedAt() : LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        if (Set.of("SHORTLISTED", "ACCEPTED", "DECLINED").contains(mappedStatus)) {
            req.setRespondedAt(LocalDateTime.now());
        }
        return promoPostRequestRepo.save(req);
    }

    @Transactional
    public Map<String, Object> ensurePromotionRequestForHiredPitch(
            BrandCampaignPitch pitch,
            Campaign campaign,
            BrandProfile brand,
            UserAccount brandUser
    ) {
        if (pitch == null || pitch.getApplicantUserId() == null) {
            return Collections.emptyMap();
        }
        Campaign resolvedCampaign = campaign != null ? campaign
                : (pitch.getCampaignId() != null ? campaignRepo.findById(pitch.getCampaignId()).orElse(null) : null);
        Long brandId = brand != null ? brand.getId()
                : (pitch.getBrandId() != null ? pitch.getBrandId() : (resolvedCampaign != null ? resolvedCampaign.getBrandId() : null));
        BrandProfile resolvedBrand = brand != null ? brand : (brandId != null ? brandProfileRepo.findById(brandId).orElse(null) : null);

        BrandPromoPostRequest req = syncPromoPostRequestFromPitch(pitch, resolvedCampaign, brandUser);
        if (brandId == null) {
            return Collections.emptyMap();
        }

        BrandPromotionRequest existingPromo = null;
        if (req != null && req.getPromotionRequestId() != null) {
            existingPromo = brandPromotionRequestRepo.findById(req.getPromotionRequestId()).orElse(null);
        }
        String campTitle = firstNonBlank(
                resolvedCampaign != null ? resolvedCampaign.getTitle() : null,
                pitch.getCampaignTitle(),
                req != null ? req.getPostTitle() : null,
                "Brand Campaign"
        );
        if (existingPromo == null) {
            existingPromo = brandPromotionRequestRepo.findByBrandIdOrderByIsBoostedDescIdDesc(brandId).stream()
                    .filter(bpr -> Objects.equals(bpr.getInfluencerId(), pitch.getApplicantUserId())
                            && campTitle.equalsIgnoreCase(str(bpr.getCampaignTitle()))
                            && !"DECLINED".equalsIgnoreCase(str(bpr.getStatus())))
                    .findFirst()
                    .orElse(null);
        }

        boolean createdNew = false;
        BrandPromotionRequest bpr = existingPromo;
        if (bpr == null) {
            BigDecimal agreed = firstPositive(
                    pitch.getQuoteInr(),
                    req != null ? req.getProposedAmount() : null,
                    resolvedCampaign != null ? resolvedCampaign.getBudgetPerTalent() : null
            );
            String proEmail = firstNonBlank(
                    pitch.getApplicantEmail(),
                    req != null ? req.getProfessionalEmail() : null,
                    userAccountRepo.findById(pitch.getApplicantUserId()).map(UserAccount::getEmail).orElse(null)
            );
            TalentProfile tp = !isBlank(proEmail) ? talentProfileRepo.findByAccountEmailIgnoreCase(proEmail).orElse(null) : null;

            bpr = new BrandPromotionRequest();
            bpr.setRequestCode("BPR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
            bpr.setBrandId(brandId);
            bpr.setInfluencerId(pitch.getApplicantUserId());
            if (tp != null) bpr.setTalentProfileId(tp.getId());
            bpr.setCampaignTitle(campTitle);
            bpr.setDeliverables(firstNonBlank(
                    resolvedCampaign != null ? resolvedCampaign.getDeliverables() : null,
                    req != null ? req.getDeliverables() : null,
                    "Instagram Reel"
            ));
            bpr.setOfferType(agreed.compareTo(BigDecimal.ZERO) > 0 ? "FIXED_PAID" : "BARTER_PREMIERE");
            bpr.setOfferAmount(agreed);
            bpr.setCustomBrief(firstNonBlank(
                    pitch.getPitchMessage(),
                    resolvedCampaign != null ? resolvedCampaign.getBrief() : null,
                    req != null ? req.getMessage() : null,
                    "Brand promotion created from campaign: " + campTitle
            ));
            bpr.setStatus("ACCEPTED");
            bpr.setPaymentStatus(agreed.compareTo(BigDecimal.ZERO) > 0 ? "UNPAID" : "BARTER_CONFIRMED");
            bpr.setContractExpiryDate(LocalDate.now().plusDays(30));
            bpr.setCreatedAt(LocalDateTime.now());
            bpr.setUpdatedAt(LocalDateTime.now());
            bpr = brandPromotionRequestRepo.save(bpr);
            createdNew = true;
        }

        if (req != null) {
            req.setStatus("STARTED");
            req.setPromotionRequestId(bpr.getId());
            if (req.getStartedAt() == null) req.setStartedAt(LocalDateTime.now());
            if (req.getRespondedAt() == null) req.setRespondedAt(LocalDateTime.now());
            req.setUpdatedAt(LocalDateTime.now());
            promoPostRequestRepo.save(req);
        }

        if (createdNew) {
            String brandLabel = firstNonBlank(resolvedBrand != null ? resolvedBrand.getBrandName() : null, "Brand Partner");
            Long promoId = bpr.getId();
            String code = bpr.getRequestCode();
            userAccountRepo.findById(pitch.getApplicantUserId()).ifPresent(pro -> {
                vendorNotificationRepo.save(new VendorNotification(
                        pro,
                        "Hired & Brand Promotion Started!",
                        brandLabel + " hired you for \"" + campTitle + "\" (" + code
                                + "). Open Contracts to sign the agreement and Brand Promotions to manage deliverables.",
                        "BRAND_PROMOTION_STARTED",
                        promoId
                ));
            });
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("promotionRequestId", bpr.getId());
        out.put("promotionRequestCode", bpr.getRequestCode());
        if (req != null) out.put("promoPostRequestId", req.getId());
        out.put("alreadyStarted", !createdNew);
        return out;
    }

    @Transactional
    public void backfillMissingPitchesForCampaign(Long campaignId, Long brandId) {
        if (campaignId == null) return;
        for (BrandPromoPostRequest req : promoPostRequestRepo
                .findByPostSourceAndPromoPostIdOrderByCreatedAtDesc(SRC_CAMPAIGN, campaignId)) {
            if (brandId != null && req.getBrandId() != null && !Objects.equals(req.getBrandId(), brandId)) {
                continue;
            }
            if (req.getProfessionalUserId() == null) continue;
            if (pitchRepo.findFirstByCampaignIdAndApplicantUserIdOrderByIdDesc(campaignId, req.getProfessionalUserId()).isEmpty()) {
                syncPitchFromPromoPostRequest(req);
            }
        }
    }

    @Transactional
    public void closePendingForCancelledCampaign(Long campaignId, Long brandId) {
        if (campaignId == null) return;
        Set<String> openReqStatuses = Set.of("PENDING", "SHORTLISTED", "ACCEPTED", "HIRED", "STARTED");
        for (BrandPromoPostRequest req : promoPostRequestRepo
                .findByPostSourceAndPromoPostIdOrderByCreatedAtDesc(SRC_CAMPAIGN, campaignId)) {
            if (brandId != null && req.getBrandId() != null && !Objects.equals(req.getBrandId(), brandId)) {
                continue;
            }
            if (!openReqStatuses.contains(str(req.getStatus()).toUpperCase(Locale.ROOT))) {
                continue;
            }
            req.setStatus("CANCELLED");
            req.setBrandNote("Campaign cancelled by brand.");
            req.setRespondedAt(LocalDateTime.now());
            req.setUpdatedAt(LocalDateTime.now());
            promoPostRequestRepo.save(req);
            userAccountRepo.findById(req.getProfessionalUserId()).ifPresent(pro -> {
                vendorNotificationRepo.save(new VendorNotification(
                        pro,
                        "Campaign Cancelled",
                        "The campaign \"" + req.getPostTitle() + "\" was cancelled by " + firstNonBlank(req.getBrandName(), "the brand") + ".",
                        "BRAND_PROMO_POST_CANCELLED",
                        req.getId()
                ));
            });
        }

        Set<String> openPitchStatuses = Set.of("PENDING", "APPLIED", "SUBMITTED", "SHORTLISTED", "ACCEPTED", "HIRED");
        for (BrandCampaignPitch p : pitchRepo.findByCampaignIdOrderByCreatedAtDesc(campaignId)) {
            if (brandId != null && p.getBrandId() != null && !Objects.equals(p.getBrandId(), brandId)) {
                continue;
            }
            if (!openPitchStatuses.contains(str(p.getStatus()).toUpperCase(Locale.ROOT))) {
                continue;
            }
            p.setStatus("CANCELLED");
            pitchRepo.save(p);
            syncAvailability(p.getApplicantUserId());
        }
    }

    @Transactional
    public void reconcileAllForProfessional(UserAccount pro) {
        if (pro == null || pro.getId() == null) return;
        for (BrandPromoPostRequest req : promoPostRequestRepo.findByProfessionalUserIdOrderByCreatedAtDesc(pro.getId())) {
            reconcileRequestStatus(req);
        }
    }

    @Transactional
    public void reconcileAllForBrand(Long brandId, UserAccount brandUser) {
        Map<Long, BrandPromoPostRequest> byId = new LinkedHashMap<>();
        if (brandId != null) {
            promoPostRequestRepo.findByBrandIdOrderByCreatedAtDesc(brandId).forEach(r -> byId.put(r.getId(), r));
        }
        if (brandUser != null && brandUser.getId() != null) {
            promoPostRequestRepo.findByBrandUserIdOrderByCreatedAtDesc(brandUser.getId()).forEach(r -> byId.putIfAbsent(r.getId(), r));
        }
        for (BrandPromoPostRequest req : byId.values()) {
            reconcileRequestStatus(req);
        }
    }

    @Transactional
    public BrandPromoPostRequest reconcileRequestStatus(BrandPromoPostRequest req) {
        if (req == null) return null;
        String current = str(req.getStatus()).toUpperCase(Locale.ROOT);
        if ("COMPLETED".equals(current)) {
            syncPitchCompletedIfCampaign(req);
            return req;
        }

        BrandPromotionRequest linkedBpr = req.getPromotionRequestId() != null
                ? brandPromotionRequestRepo.findById(req.getPromotionRequestId()).orElse(null)
                : null;
        BrandProfessionalContract linkedContract = findLinkedContract(req);
        boolean isCampaignSrc = SRC_CAMPAIGN.equalsIgnoreCase(str(req.getPostSource()));
        Campaign camp = (isCampaignSrc && req.getPromoPostId() != null)
                ? campaignRepo.findById(req.getPromoPostId()).orElse(null)
                : null;
        BrandCampaignPitch pitch = (isCampaignSrc && req.getPromoPostId() != null && req.getProfessionalUserId() != null)
                ? pitchRepo.findFirstByCampaignIdAndApplicantUserIdOrderByIdDesc(req.getPromoPostId(), req.getProfessionalUserId()).orElse(null)
                : null;

        boolean contractPaid = linkedContract != null
                && "PAID".equalsIgnoreCase(str(linkedContract.getPaymentSettlementStatus()));
        boolean bprCompleted = linkedBpr != null
                && "COMPLETED".equalsIgnoreCase(str(linkedBpr.getStatus()));
        String pitchSt = pitch != null ? str(pitch.getStatus()).toUpperCase(Locale.ROOT) : "";
        String campSt = camp != null ? str(camp.getStatus()).toUpperCase(Locale.ROOT) : "";

        String next = current;
        if (contractPaid || bprCompleted || "COMPLETED".equals(pitchSt)) {
            next = "COMPLETED";
        } else if (isCampaignSrc && "CANCELLED".equals(campSt)) {
            next = "CANCELLED";
        } else if ("DECLINED".equals(pitchSt)) {
            next = "DECLINED";
        } else if ("CANCELLED".equals(pitchSt)) {
            next = "CANCELLED";
        } else if ("STARTED".equals(current) || linkedBpr != null) {
            next = "STARTED";
        } else if ("HIRED".equals(pitchSt) || (linkedContract != null && !"CANCELLED".equalsIgnoreCase(str(linkedContract.getStatus())))) {
            next = "HIRED";
        } else if ("ACCEPTED".equals(pitchSt)) {
            next = "ACCEPTED";
        } else if ("SHORTLISTED".equals(pitchSt)) {
            next = "SHORTLISTED";
        }

        if (!next.equals(current)) {
            req.setStatus(next);
            if (req.getRespondedAt() == null && !Set.of("PENDING").contains(next)) {
                req.setRespondedAt(LocalDateTime.now());
            }
            req.setUpdatedAt(LocalDateTime.now());
            req = promoPostRequestRepo.save(req);
        }
        if ("COMPLETED".equals(next) && pitch != null && !"COMPLETED".equalsIgnoreCase(str(pitch.getStatus()))) {
            pitch.setStatus("COMPLETED");
            pitchRepo.save(pitch);
        }
        return req;
    }

    @Transactional
    public void markCompletedForContract(BrandProfessionalContract c) {
        if (c == null) return;
        List<BrandPromoPostRequest> candidates = new ArrayList<>();
        if (c.getProfessionalUserId() != null) {
            candidates.addAll(promoPostRequestRepo.findByProfessionalUserIdOrderByCreatedAtDesc(c.getProfessionalUserId()));
        } else if (c.getBrandId() != null) {
            candidates.addAll(promoPostRequestRepo.findByBrandIdOrderByCreatedAtDesc(c.getBrandId()));
        }
        for (BrandPromoPostRequest req : candidates) {
            if (!matchesContract(req, c)) continue;
            if (!"COMPLETED".equalsIgnoreCase(str(req.getStatus()))) {
                req.setStatus("COMPLETED");
                if (req.getRespondedAt() == null) req.setRespondedAt(LocalDateTime.now());
                req.setUpdatedAt(LocalDateTime.now());
                promoPostRequestRepo.save(req);
            }
            syncPitchCompletedIfCampaign(req);
        }
    }

    public BrandProfessionalContract findLinkedContract(BrandPromoPostRequest req) {
        if (req == null || brandContractRepo == null) return null;
        List<BrandProfessionalContract> contracts = new ArrayList<>();
        if (req.getProfessionalUserId() != null) {
            contracts.addAll(brandContractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(req.getProfessionalUserId()));
        }
        if (contracts.isEmpty() && !isBlank(req.getProfessionalEmail())) {
            contracts.addAll(brandContractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(req.getProfessionalEmail().trim()));
        }
        for (BrandProfessionalContract c : contracts) {
            if ("CANCELLED".equalsIgnoreCase(str(c.getStatus()))) continue;
            if (matchesContract(req, c)) return c;
        }
        return null;
    }

    private boolean matchesContract(BrandPromoPostRequest req, BrandProfessionalContract c) {
        if (req == null || c == null) return false;
        if (req.getBrandId() != null && c.getBrandId() != null && !Objects.equals(req.getBrandId(), c.getBrandId())) {
            return false;
        }
        boolean proMatches = (req.getProfessionalUserId() != null && Objects.equals(req.getProfessionalUserId(), c.getProfessionalUserId()))
                || (!isBlank(req.getProfessionalEmail()) && req.getProfessionalEmail().trim().equalsIgnoreCase(str(c.getProfessionalEmail())));
        if (!proMatches) return false;

        String scope = str(c.getScopeOfWork()).toLowerCase(Locale.ROOT);
        if (SRC_CAMPAIGN.equalsIgnoreCase(str(req.getPostSource())) && req.getPromoPostId() != null) {
            String marker = "campaign #" + req.getPromoPostId();
            if (scope.contains(marker + " ") || scope.contains(marker + "—") || scope.contains(marker + "-") || scope.endsWith(marker)) {
                return true;
            }
        }
        if (req.getPromotionRequestId() != null) {
            BrandPromotionRequest bpr = brandPromotionRequestRepo.findById(req.getPromotionRequestId()).orElse(null);
            if (bpr != null && !isBlank(bpr.getRequestCode()) && scope.contains(bpr.getRequestCode().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        String postTitle = str(req.getPostTitle()).trim().toLowerCase(Locale.ROOT);
        String contractTitle = str(c.getTitle()).trim().toLowerCase(Locale.ROOT);
        if (postTitle.length() >= 3 && !contractTitle.isEmpty()) {
            return contractTitle.startsWith(postTitle) || contractTitle.contains(postTitle);
        }
        return false;
    }

    private void syncPitchCompletedIfCampaign(BrandPromoPostRequest req) {
        if (!SRC_CAMPAIGN.equalsIgnoreCase(str(req.getPostSource()))
                || req.getPromoPostId() == null || req.getProfessionalUserId() == null) {
            return;
        }
        pitchRepo.findFirstByCampaignIdAndApplicantUserIdOrderByIdDesc(req.getPromoPostId(), req.getProfessionalUserId())
                .ifPresent(p -> {
                    if (!"COMPLETED".equalsIgnoreCase(str(p.getStatus()))) {
                        p.setStatus("COMPLETED");
                        pitchRepo.save(p);
                    }
                });
    }

    public void notifyApplicantStatusChange(BrandCampaignPitch pitch, String title, String message, String type) {
        if (pitch == null || pitch.getApplicantUserId() == null) return;
        userAccountRepo.findById(pitch.getApplicantUserId()).ifPresent(pro -> {
            vendorNotificationRepo.save(new VendorNotification(pro, title, message, type, pitch.getId()));
        });
        syncAvailability(pitch.getApplicantUserId());
    }

    public void notifyBrandNewApplication(BrandCampaignPitch pitch, Campaign campaign) {
        if (pitch == null) return;
        Long brandId = pitch.getBrandId() != null ? pitch.getBrandId() : (campaign != null ? campaign.getBrandId() : null);
        if (brandId == null) return;
        String title = firstNonBlank(pitch.getCampaignTitle(), campaign != null ? campaign.getTitle() : null, "Brand Campaign");
        BigDecimal quote = firstPositive(pitch.getQuoteInr(), campaign != null ? campaign.getBudgetPerTalent() : null);
        Notification note = new Notification();
        note.setBrandId(brandId);
        note.setType("APPLICANT_PITCH");
        note.setMessage(firstNonBlank(pitch.getApplicantName(), "Creator") + " applied to \"" + title
                + "\" with quote ₹" + quote.toPlainString() + ".");
        note.setRead(false);
        brandNotificationRepo.save(note);
        brandProfileRepo.findById(brandId)
                .map(BrandProfile::getAccountEmail)
                .filter(e -> !isBlank(e))
                .flatMap(userAccountRepo::findFirstByEmailIgnoreCase)
                .ifPresent(brandUser -> vendorNotificationRepo.save(new VendorNotification(
                        brandUser,
                        "New Campaign Application",
                        firstNonBlank(pitch.getApplicantName(), "A creator") + " applied to \"" + title + "\".",
                        "BRAND_PROMO_POST_REQUEST",
                        pitch.getId()
                )));
    }

    private void syncAvailability(Long userId) {
        if (availabilitySyncService != null && userId != null) {
            availabilitySyncService.syncForUserId(userId);
        }
    }

    public static String mapPromoStatusToPitch(String promoStatus) {
        String s = str(promoStatus).toUpperCase(Locale.ROOT);
        return switch (s) {
            case "COMPLETED" -> "COMPLETED";
            case "STARTED", "HIRED" -> "HIRED";
            case "ACCEPTED", "SHORTLISTED" -> "SHORTLISTED";
            case "DECLINED" -> "DECLINED";
            case "CANCELLED" -> "CANCELLED";
            default -> "APPLIED";
        };
    }

    public static String mapPitchStatusToPromo(String pitchStatus) {
        String s = str(pitchStatus).toUpperCase(Locale.ROOT);
        return switch (s) {
            case "COMPLETED" -> "COMPLETED";
            case "HIRED" -> "HIRED";
            case "ACCEPTED" -> "ACCEPTED";
            case "SHORTLISTED" -> "SHORTLISTED";
            case "DECLINED" -> "DECLINED";
            case "CANCELLED" -> "CANCELLED";
            default -> "PENDING";
        };
    }

    private static BigDecimal firstPositive(BigDecimal... vals) {
        for (BigDecimal v : vals) {
            if (v != null && v.compareTo(BigDecimal.ZERO) > 0) return v;
        }
        return BigDecimal.ZERO;
    }

    private static boolean isBlank(String v) { return v == null || v.isBlank(); }
    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String trimToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
}
