package com.talentplatform.brand.service;

import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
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
    public SubscriptionGuardService(BrandProfileRepository brands, CampaignRepository campaigns,
            TeamMemberRepository members, HireRequestRepository requests) {
        this.brands = brands; this.campaigns = campaigns; this.members = members;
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
        if (!plan(brandId).canBuildTeams()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team Builder is unlocked on the Pro plan.");
    }
    public void requireCampaignSlot(Long brandId) {
        BrandProfile profile = profile(brandId);
        long active = campaigns.findByBrandId(brandId).stream()
                .filter(c -> "LIVE".equalsIgnoreCase(c.getStatus())
                        || "ACTIVE".equalsIgnoreCase(c.getStatus())
                        || "ACCEPTING_APPLICATIONS".equalsIgnoreCase(c.getStatus()))
                .count();
        if (active >= profile.getActiveCampaignLimit())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Your plan's active campaign limit has been reached.");
    }
    public void requireTeamSeat(Long brandId) {
        BrandProfile profile = profile(brandId);
        long usedSeats = members.findByBrandId(brandId).stream()
                .filter(m -> !"REVOKED".equalsIgnoreCase(m.getStatus()) && !"CANCELLED".equalsIgnoreCase(m.getStatus()))
                .count();
        if (usedSeats >= profile.getTeamSeatsLimit())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your plan's team seat limit (" + profile.getTeamSeatsLimit() + ") has been reached.");
    }
    public int aiMatchLimit(Long brandId) { return plan(brandId).getAiMatchesPerCampaign(); }
}
