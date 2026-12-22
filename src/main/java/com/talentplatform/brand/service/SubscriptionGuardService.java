package com.talentplatform.brand.service;

import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserRole;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.HireRequestRepository;
import com.talentplatform.brand.repository.TeamMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Service
public class SubscriptionGuardService {
    private final BrandProfileRepository brands;
    private final CampaignRepository campaigns;
    private final TeamMemberRepository members;
    private final BrandPromotionalVideoRepository videos;

    @Autowired(required = false)
    private SubscriptionPlanRepository subscriptionPlanRepository;
    public SubscriptionGuardService(BrandProfileRepository brands, CampaignRepository campaigns,
            TeamMemberRepository members, HireRequestRepository requests,
            BrandPromotionalVideoRepository videos) {
        this.brands = brands; this.campaigns = campaigns; this.members = members; this.videos = videos;
    }
    public BrandProfile profile(Long brandId) {
        return brands.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand profile not found."));
    }
    public PlanType plan(Long brandId) { return profile(brandId).getSubscriptionTier(); }

    public Optional<SubscriptionPlan> resolveDbPlan(PlanType planType) {
        if (subscriptionPlanRepository == null || planType == null) {
            return Optional.empty();
        }
        return subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.BRAND, planType.name());
    }

    public Optional<SubscriptionPlan> resolveDbPlan(BrandProfile profile) {
        if (profile == null) return Optional.empty();
        Optional<SubscriptionPlan> byPlanType = resolveDbPlan(profile.getPlanType());
        if (byPlanType.isPresent()) return byPlanType;
        return resolveDbPlan(profile.getSubscriptionTier());
    }

    public int resolveCampaignLimit(BrandProfile profile) {
        if (profile == null) return 1;
        Optional<SubscriptionPlan> dbPlan = resolveDbPlan(profile);
        if (dbPlan.isPresent() && dbPlan.get().getUsageLimit() != null) {
            int val = dbPlan.get().getUsageLimit();
            return (val < 0 || val >= 999999) ? Integer.MAX_VALUE : val;
        }
        return profile.getActiveCampaignLimit();
    }

    public int resolveTeamSeatsLimit(BrandProfile profile) {
        if (profile == null) return 1;
        Optional<SubscriptionPlan> dbPlan = resolveDbPlan(profile);
        if (dbPlan.isPresent() && dbPlan.get().getTeamAccountsLimit() != null) {
            int val = dbPlan.get().getTeamAccountsLimit();
            return (val < 0 || val >= 999999) ? Integer.MAX_VALUE : val;
        }
        return profile.getTeamSeatsLimit();
    }

    public boolean allowsTeams(BrandProfile profile) {
        if (profile == null) return false;
        Optional<SubscriptionPlan> dbPlan = resolveDbPlan(profile);
        if (dbPlan.isPresent() && dbPlan.get().getTeamAccountsLimit() != null) {
            int val = dbPlan.get().getTeamAccountsLimit();
            return val < 0 || val > 1;
        }
        PlanType pt = profile.getSubscriptionTier();
        return pt != null && pt.allowsFeature("TEAMS");
    }

    public boolean allowsFeature(BrandProfile profile, String featureKey) {
        if (profile == null) return false;
        if ("TEAMS".equalsIgnoreCase(featureKey)) {
            return allowsTeams(profile);
        }
        PlanType pt = profile.getSubscriptionTier();
        return pt != null && pt.allowsFeature(featureKey);
    }

    public void requireFeature(Long brandId, String featureKey) {
        if (!allowsFeature(profile(brandId), featureKey))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, featureKey.replace('_', ' ') + " is locked on your current plan. Upgrade or contact Admin.");
    }
    public void checkSubscriptionFeature(Long brandId, String featureKey) { requireFeature(brandId, featureKey); }
    public void requireAdvancedSearch(Long brandId) {
        if (!plan(brandId).hasAdvancedSearch()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Advanced search is available on Starter, Pro and Enterprise.");
    }
    public void requireTeamBuilder(Long brandId) {
        BrandProfile p = profile(brandId);
        if (!plan(brandId).canBuildTeams() && !allowsTeams(p)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team Builder is locked on your current plan.");
        }
    }
    public void requireCampaignSlot(Long brandId) {
        BrandProfile profile = profile(brandId);
        int limit = resolveCampaignLimit(profile);
        long active = campaigns.findByBrandId(brandId).stream()
                .filter(c -> {
                    String st = c.getStatus() == null ? "ACTIVE" : c.getStatus().trim().toUpperCase();
                    return !"CANCELLED".equals(st) && !"COMPLETED".equals(st) && !"COMPLETED_PAID".equals(st);
                })
                .count();
        if (limit < Integer.MAX_VALUE && active >= limit)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your plan's active campaign limit (" + limit + ") has been reached.");
    }
    public void requirePromoVideoSlot(Long brandId) {
        BrandProfile profile = profile(brandId);
        PlanType effective = profile.getPlanType() != null ? profile.getPlanType() : PlanType.FREE;
        int limit = effective.getEffectivePromoVideoLimit(profile.getBillingCycle());
        long used = videos.findByBrandIdOrderByCreatedAtDescIdDesc(brandId).size();
        if (limit < Integer.MAX_VALUE && used >= limit)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your plan's promotional video limit (" + limit + ") has been reached. Upgrade your plan or billing cycle to upload more.");
    }
    public void requireTeamSeat(Long brandId) {
        BrandProfile profile = profile(brandId);
        int limit = resolveTeamSeatsLimit(profile);
        long usedSeats = members.findByBrandId(brandId).stream()
                .filter(m -> !"REVOKED".equalsIgnoreCase(m.getStatus()) && !"CANCELLED".equalsIgnoreCase(m.getStatus()))
                .count();
        if (limit < Integer.MAX_VALUE && usedSeats >= limit)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your plan's team seat limit (" + limit + ") has been reached.");
    }
    public int aiMatchLimit(Long brandId) { return plan(brandId).getAiMatchesPerCampaign(); }
}
