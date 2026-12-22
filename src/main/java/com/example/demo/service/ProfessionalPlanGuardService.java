package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.enums.SlotApplicationStatus;
import com.talentplatform.brand.model.BrandCampaignPitch;
import com.talentplatform.brand.model.SlotApplication;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandCampaignPitchRepository;
import com.talentplatform.brand.repository.SlotApplicationRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Central subscription plan entitlements and usage guard for Professionals (ACTOR & INFLUENCER).
 * Enforces project application limits, promotion quotas, portfolio video limits, and wishlist limits.
 */
@Service
public class ProfessionalPlanGuardService {

    private final SubscriptionService subscriptionService;
    private final ArtistProfileRepository artistRepo;
    private final ProjectApplicationRepository projectApplicationRepo;
    private final EventOpportunityApplicationRepository eventAppRepo;
    private final CampaignApplicationRepository campaignAppRepo;
    private final SlotApplicationRepository slotAppRepo;
    private final BrandCampaignPitchRepository brandPitchRepo;
    private final InfluencerBrandPromotionRepository influencerPromoRepo;
    private final BrandPromotionRequestRepository brandPromoReqRepo;
    private final InfluencerPromotionRequestRepository moviePromoReqRepo;
    private final ProfessionalVideoRepository videoRepo;
    private final SavedWishlistItemRepository wishlistRepo;

    @Autowired(required = false)
    private TalentProfileRepository talentRepo;

    public ProfessionalPlanGuardService(
            SubscriptionService subscriptionService,
            ArtistProfileRepository artistRepo,
            ProjectApplicationRepository projectApplicationRepo,
            EventOpportunityApplicationRepository eventAppRepo,
            CampaignApplicationRepository campaignAppRepo,
            SlotApplicationRepository slotAppRepo,
            BrandCampaignPitchRepository brandPitchRepo,
            InfluencerBrandPromotionRepository influencerPromoRepo,
            BrandPromotionRequestRepository brandPromoReqRepo,
            InfluencerPromotionRequestRepository moviePromoReqRepo,
            ProfessionalVideoRepository videoRepo,
            SavedWishlistItemRepository wishlistRepo
    ) {
        this.subscriptionService = subscriptionService;
        this.artistRepo = artistRepo;
        this.projectApplicationRepo = projectApplicationRepo;
        this.eventAppRepo = eventAppRepo;
        this.campaignAppRepo = campaignAppRepo;
        this.slotAppRepo = slotAppRepo;
        this.brandPitchRepo = brandPitchRepo;
        this.influencerPromoRepo = influencerPromoRepo;
        this.brandPromoReqRepo = brandPromoReqRepo;
        this.moviePromoReqRepo = moviePromoReqRepo;
        this.videoRepo = videoRepo;
        this.wishlistRepo = wishlistRepo;
    }

    public record PlanLimits(
            String tier,
            String planName,
            int videoLimit,
            int projectApplicationsLimit,
            int promotionsLimit,
            int wishlistLimit,
            int aiPracticeLimit,
            boolean advancedFilters,
            boolean aiPortfolioBuilder,
            boolean portfolioAnalytics,
            boolean digitalPassport,
            boolean priorityBoost,
            boolean prioritySupport,
            String supportSla
    ) {}

    public PlanLimits resolveLimits(UserAccount user) {
        String tier = "FREE";
        String planName = "Professional Basic";
        SubscriptionPlan plan = null;
        if (user != null) {
            UserSubscription active = subscriptionService.ensureActiveOrDefaultFree(user);
            if (active != null && active.getPlan() != null) {
                plan = active.getPlan();
                if (plan.getTier() != null && !plan.getTier().isBlank()) {
                    tier = plan.getTier().trim().toUpperCase(Locale.ROOT);
                }
                if (plan.getPlanName() != null && !plan.getPlanName().isBlank()) {
                    planName = plan.getPlanName();
                }
            }
        }
        boolean isPro = "PRO".equals(tier);
        boolean isPremiumOrPro = isPro || "PREMIUM".equals(tier);

        int videoLimit = plan != null && plan.getUsageLimit() != null
                ? plan.getUsageLimit()
                : (isPro ? 50 : (isPremiumOrPro ? 20 : 5));
        int projectLimit = plan != null && plan.getProjectApplicationsLimit() != null
                ? plan.getProjectApplicationsLimit()
                : (isPro ? -1 : (isPremiumOrPro ? 25 : 5));
        int promoLimit = plan != null && plan.getPromotionsLimit() != null
                ? plan.getPromotionsLimit()
                : (isPro ? -1 : (isPremiumOrPro ? 10 : 2));
        int wishLimit = plan != null && plan.getWishlistLimit() != null
                ? plan.getWishlistLimit()
                : (isPro ? 500 : (isPremiumOrPro ? 100 : 10));
        int aiPracticeLimit = plan != null && plan.getAiPracticeLimit() != null
                ? plan.getAiPracticeLimit()
                : (isPro ? 20 : (isPremiumOrPro ? 5 : 0));

        String featLow = plan != null && plan.getFeaturesSummary() != null
                ? plan.getFeaturesSummary().toLowerCase(Locale.ROOT)
                : "";
        boolean hasCustomFeats = !featLow.isBlank();
        boolean advFilters = hasCustomFeats ? (featLow.contains("advanced") && featLow.contains("filter")) || featLow.contains("all premium features") : isPremiumOrPro;
        boolean aiBuilder = hasCustomFeats ? featLow.contains("ai portfolio builder") || featLow.contains("all premium features") : isPremiumOrPro;
        boolean portAnalytics = hasCustomFeats ? featLow.contains("analytics") || featLow.contains("all premium features") : isPremiumOrPro;
        boolean digPassport = hasCustomFeats ? featLow.contains("digital passport") || featLow.contains("resume") || featLow.contains("all premium features") : isPremiumOrPro;
        boolean prioBoost = hasCustomFeats ? featLow.contains("priority") && (featLow.contains("boost") || featLow.contains("placement")) || featLow.contains("all premium features") : isPremiumOrPro;
        boolean prioSupport = hasCustomFeats ? featLow.contains("priority support") : isPro;

        String sla = prioSupport
                ? "Priority Support (2h VIP SLA)"
                : (isPremiumOrPro ? "Fast-Track Support (12h SLA)" : "Standard Support (24h SLA)");

        return new PlanLimits(
                tier,
                planName,
                videoLimit,
                projectLimit,
                promoLimit,
                wishLimit,
                aiPracticeLimit,
                advFilters,
                aiBuilder,
                portAnalytics,
                digPassport,
                prioBoost,
                prioSupport,
                sla
        );
    }

    public long countMonthlyProjectApplications(UserAccount user) {
        if (user == null) return 0L;
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long count = 0L;

        String email = user.getEmail() == null ? "" : user.getEmail().trim();
        if (!email.isEmpty()) {
            List<Long> artistIds = artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream()
                    .map(ArtistProfile::getId)
                    .toList();
            for (Long aid : artistIds) {
                for (ProjectApplication app : projectApplicationRepo.findByArtistIdOrderByAppliedAtDesc(aid)) {
                    if (app.getAppliedAt() != null && !app.getAppliedAt().isBefore(startOfMonth)
                            && !"WITHDRAWN".equalsIgnoreCase(app.getStatus())) {
                        count++;
                    }
                }
            }
        }

        for (EventOpportunityApplication ea : eventAppRepo.findByProfessionalOrderByIdDesc(user)) {
            LocalDateTime ts = ea.getCreatedAt();
            if (ts != null && !ts.isBefore(startOfMonth) && !"WITHDRAWN".equalsIgnoreCase(ea.getStatus())) {
                count++;
            }
        }

        for (CampaignApplication ca : campaignAppRepo.findByProfessionalOrderByIdDesc(user)) {
            LocalDateTime ts = ca.getCreatedAt();
            if (ts != null && !ts.isBefore(startOfMonth) && !"WITHDRAWN".equalsIgnoreCase(ca.getStatus())) {
                count++;
            }
        }

        for (SlotApplication sa : slotAppRepo.findByProfessionalIdOrderByIdDesc(user.getId())) {
            LocalDateTime ts = sa.getAppliedAt();
            if (ts != null && !ts.isBefore(startOfMonth)
                    && sa.getStatus() != SlotApplicationStatus.DECLINED
                    && sa.getStatus() != SlotApplicationStatus.REJECTED) {
                count++;
            }
        }

        for (BrandCampaignPitch pitch : brandPitchRepo.findByApplicantUserIdOrderByCreatedAtDesc(user.getId())) {
            LocalDateTime ts = pitch.getCreatedAt();
            if (pitch.getCampaignId() != null && ts != null && !ts.isBefore(startOfMonth)
                    && !"WITHDRAWN".equalsIgnoreCase(pitch.getStatus())) {
                count++;
            }
        }

        return count;
    }

    public long countMonthlyPromotions(UserAccount user) {
        if (user == null) return 0L;
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long count = 0L;

        for (InfluencerBrandPromotion promo : influencerPromoRepo.findByInfluencerIdOrderByUpdatedAtDesc(user.getId())) {
            LocalDateTime ts = promo.getCreatedAt();
            if (ts != null && !ts.isBefore(startOfMonth)) {
                count++;
            }
        }

        for (ProfessionalVideo v : videoRepo.findByUserAndVideoTypeOrderByUploadedAtDescIdDesc(user, "COMPANY_PROMO")) {
            if (v.getUploadedAt() != null && !v.getUploadedAt().isBefore(startOfMonth)) {
                count++;
            }
        }

        Long talentProfileId = (talentRepo != null && user.getEmail() != null && !user.getEmail().isBlank())
                ? talentRepo.findByAccountEmailIgnoreCase(user.getEmail()).map(TalentProfile::getId).orElse(null)
                : null;

        Set<Long> seenBrandPromoIds = new HashSet<>();
        List<BrandPromotionRequest> brandReqs = new ArrayList<>(brandPromoReqRepo.findByInfluencerIdOrderByIsBoostedDescIdDesc(user.getId()));
        if (talentProfileId != null) {
            brandReqs.addAll(brandPromoReqRepo.findByTalentProfileIdOrderByIsBoostedDescIdDesc(talentProfileId));
        }
        for (BrandPromotionRequest r : brandReqs) {
            if (!seenBrandPromoIds.add(r.getId())) continue;
            String st = r.getStatus() == null ? "" : r.getStatus().trim().toUpperCase(Locale.ROOT);
            if ("REQUEST_SENT".equals(st) || "DECLINED".equals(st)) continue;
            LocalDateTime ts = r.getUpdatedAt() != null ? r.getUpdatedAt() : r.getCreatedAt();
            if (ts != null && !ts.isBefore(startOfMonth)) {
                count++;
            }
        }

        Set<Long> seenMoviePromoIds = new HashSet<>();
        List<InfluencerPromotionRequest> movieReqs = new ArrayList<>(moviePromoReqRepo.findByInfluencerIdOrderByIsBoostedDescIdDesc(user.getId()));
        if (talentProfileId != null) {
            for (InfluencerPromotionRequest mr : moviePromoReqRepo.findAll()) {
                if (Objects.equals(mr.getTalentProfileId(), talentProfileId)) {
                    movieReqs.add(mr);
                }
            }
        }
        for (InfluencerPromotionRequest r : movieReqs) {
            if (!seenMoviePromoIds.add(r.getId())) continue;
            String st = r.getStatus() == null ? "" : r.getStatus().trim().toUpperCase(Locale.ROOT);
            if ("REQUEST_SENT".equals(st) || "DECLINED".equals(st)) continue;
            LocalDateTime ts = r.getUpdatedAt() != null ? r.getUpdatedAt() : r.getCreatedAt();
            if (ts != null && !ts.isBefore(startOfMonth)) {
                count++;
            }
        }

        return count;
    }

    public long countPortfolioVideos(UserAccount user) {
        if (user == null) return 0L;
        return videoRepo.findByUserOrderByUploadedAtDescIdDesc(user).stream()
                .filter(v -> !"COMPANY_PROMO".equalsIgnoreCase(v.getVideoType()))
                .count();
    }

    public long countWishlistItems(UserAccount user) {
        if (user == null) return 0L;
        return wishlistRepo.findByUserOrderByCreatedAtDesc(user).size();
    }

    public void requireVideoUploadSlot(UserAccount user) {
        PlanLimits lim = resolveLimits(user);
        if (lim.videoLimit() < 0) return;
        long used = countPortfolioVideos(user);
        if (used >= lim.videoLimit()) {
            throw new ResponseStatusException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Portfolio video limit reached (" + used + "/" + lim.videoLimit() + ") on your "
                            + lim.planName() + " plan. Upgrade in Plans & Billing to upload more showreels."
            );
        }
    }

    public void requireProjectApplicationSlot(UserAccount user) {
        PlanLimits lim = resolveLimits(user);
        if (lim.projectApplicationsLimit() < 0) return;
        long used = countMonthlyProjectApplications(user);
        if (used >= lim.projectApplicationsLimit()) {
            throw new ResponseStatusException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Monthly project application limit reached (" + used + "/" + lim.projectApplicationsLimit() + ") on your "
                            + lim.planName() + " plan. Upgrade to Premium or Pro in Plans & Billing to apply to more projects."
            );
        }
    }

    public void requirePromotionSlot(UserAccount user) {
        PlanLimits lim = resolveLimits(user);
        if (lim.promotionsLimit() < 0) return;
        long used = countMonthlyPromotions(user);
        if (used >= lim.promotionsLimit()) {
            throw new ResponseStatusException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Monthly promotions limit reached (" + used + "/" + lim.promotionsLimit() + ") on your "
                            + lim.planName() + " plan. Upgrade to Premium or Pro in Plans & Billing for higher promotion limits."
            );
        }
    }

    public void requireWishlistSlot(UserAccount user) {
        PlanLimits lim = resolveLimits(user);
        if (lim.wishlistLimit() < 0) return;
        long used = countWishlistItems(user);
        if (used >= lim.wishlistLimit()) {
            throw new ResponseStatusException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Wishlist limit reached (" + used + "/" + lim.wishlistLimit() + ") on your "
                            + lim.planName() + " plan. Upgrade in Plans & Billing to save more opportunities."
            );
        }
    }

    public Map<String, Object> getPlanStatus(UserAccount user) {
        PlanLimits lim = resolveLimits(user);
        long videosUsed = countPortfolioVideos(user);
        long projectsUsed = countMonthlyProjectApplications(user);
        long promotionsUsed = countMonthlyPromotions(user);
        long wishlistUsed = countWishlistItems(user);

        Map<String, Object> features = new LinkedHashMap<>();
        features.put("advancedFilters", lim.advancedFilters());
        features.put("aiPortfolioBuilder", lim.aiPortfolioBuilder());
        features.put("portfolioAnalytics", lim.portfolioAnalytics());
        features.put("digitalPassport", lim.digitalPassport());
        features.put("printableResume", lim.digitalPassport());
        features.put("priorityBoost", lim.priorityBoost());
        features.put("prioritySupport", lim.prioritySupport());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tier", lim.tier());
        out.put("planName", lim.planName());
        out.put("supportSla", lim.supportSla());
        out.put("videosUsed", videosUsed);
        out.put("videoLimit", lim.videoLimit());
        out.put("projectApplicationsUsed", projectsUsed);
        out.put("projectApplicationsLimit", lim.projectApplicationsLimit());
        out.put("promotionsUsed", promotionsUsed);
        out.put("promotionsLimit", lim.promotionsLimit());
        out.put("wishlistUsed", wishlistUsed);
        out.put("wishlistLimit", lim.wishlistLimit());
        out.put("aiPracticeLimit", lim.aiPracticeLimit());
        out.put("features", features);
        return out;
    }
}
