package com.talentplatform.brand.service;

import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.HireRequestRepository;
import com.talentplatform.brand.repository.TeamMemberRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SubscriptionGuardService {
    private final BrandProfileRepository brands;
    private final CampaignRepository campaigns;
    private final TeamMemberRepository members;
    private final BrandPromotionalVideoRepository videos;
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
    public void requireFeature(Long brandId, String featureKey) {
        if (!plan(brandId).allowsFeature(featureKey))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, featureKey.replace('_', ' ') + " is available on Pro and Enterprise plans.");
    }
    public void checkSubscriptionFeature(Long brandId, String featureKey) { requireFeature(brandId, featureKey); }
    public void requireAdvancedSearch(Long brandId) {
        if (!plan(brandId).hasAdvancedSearch()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Advanced search is available on Starter, Pro and Enterprise.");
    }
    public void requireTeamBuilder(Long brandId) {
        if (!plan(brandId).canBuildTeams()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team Builder is unlocked on Premium and Pro plans.");
    }
    public void requireCampaignSlot(Long brandId) {
        BrandProfile profile = profile(brandId);
        PlanType effective = profile.getPlanType() != null ? profile.getPlanType() : PlanType.FREE;
        int limit = effective.getEffectiveActiveCampaignLimit(profile.getBillingCycle());
        long active = campaigns.findByBrandId(brandId).stream()
                .filter(c -> {
                    String st = c.getStatus() == null ? "ACTIVE" : c.getStatus().trim().toUpperCase();
                    return !"CANCELLED".equals(st) && !"COMPLETED".equals(st) && !"COMPLETED_PAID".equals(st);
                })
                .count();
        if (limit < Integer.MAX_VALUE && active >= limit)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your plan's active project limit (" + limit + ") has been reached. Upgrade your plan or billing cycle to post more.");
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
        PlanType effective = profile.getPlanType() != null ? profile.getPlanType() : PlanType.FREE;
        int seatLimit = effective.getTeamSeatsLimit() > 0 ? effective.getTeamSeatsLimit()
                : (profile.getTeamSeatsLimit() != null ? profile.getTeamSeatsLimit() : 1);
        long usedSeats = members.findByBrandId(brandId).stream()
                .filter(m -> !"REVOKED".equalsIgnoreCase(m.getStatus()) && !"CANCELLED".equalsIgnoreCase(m.getStatus()))
                .count();
        if (seatLimit < Integer.MAX_VALUE && usedSeats >= seatLimit)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your plan's team seat limit (" + seatLimit + ") has been reached. Upgrade to Premium (5 seats) or Pro (10 seats).");
    }
    public int aiMatchLimit(Long brandId) { return plan(brandId).getAiMatchesPerCampaign(); }
}
