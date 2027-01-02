package com.talentplatform.brand.config;

import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Legacy dummy creator campaign seeding is disabled.
 * On startup, removes any previously seeded dummy CreatorBrandCampaign records
 * and leftover test/demo Brand campaigns (@example.com / brand@entertainmentworld.com)
 * so only real Brand-published campaign posts appear on Professional dashboards.
 */
@Component
public class CreatorCampaignSeedInitializer implements ApplicationRunner {

    public static final Set<String> DUMMY_SEEDED_TITLES = Set.of(
            "monsoon glow vitamin-c serum launch",
            "flagship smartwatch studio commercial",
            "festive ethnic couture pop-up",
            "cold-brew artisanal coffee unboxing",
            "activewear marathon training series",
            "minimalist home decor festive edit"
    );

    public static boolean isDemoOrTestBrandEmail(String email) {
        if (email == null || email.isBlank()) return false;
        String lower = email.trim().toLowerCase(Locale.ROOT);
        return lower.equals("brand@entertainmentworld.com")
                || lower.endsWith("@example.com")
                || lower.endsWith("@demo.local");
    }

    private final CreatorBrandCampaignRepository campaignRepo;
    private final CreatorCampaignApplicationRepository appRepo;
    private final NegotiationMessageRepository msgRepo;
    private final CampaignSubmissionRepository subRepo;
    private final CampaignPayoutRepository payoutRepo;

    @Autowired(required = false)
    private BrandPromoPostRequestRepository promoPostRequestRepo;

    @Autowired(required = false)
    private BrandProfileRepository brandProfileRepo;

    @Autowired(required = false)
    private CampaignRepository brandCampaignPostRepo;

    @Autowired(required = false)
    private BrandCampaignPitchRepository pitchRepo;

    public CreatorCampaignSeedInitializer(
            CreatorBrandCampaignRepository campaignRepo,
            CreatorCampaignApplicationRepository appRepo,
            NegotiationMessageRepository msgRepo,
            CampaignSubmissionRepository subRepo,
            CampaignPayoutRepository payoutRepo
    ) {
        this.campaignRepo = campaignRepo;
        this.appRepo = appRepo;
        this.msgRepo = msgRepo;
        this.subRepo = subRepo;
        this.payoutRepo = payoutRepo;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Set<Long> demoBrandIds = new HashSet<>();
        if (brandProfileRepo != null) {
            for (BrandProfile bp : brandProfileRepo.findAll()) {
                if (isDemoOrTestBrandEmail(bp.getAccountEmail())) {
                    demoBrandIds.add(bp.getId());
                }
            }
        }

        // 1. Purge seeded dummy CreatorBrandCampaign records
        List<CreatorBrandCampaign> dummyCreatorCampaigns = campaignRepo.findAll().stream()
                .filter(c -> (c.getTitle() != null
                        && DUMMY_SEEDED_TITLES.contains(c.getTitle().trim().toLowerCase(Locale.ROOT)))
                        || (c.getBrandId() != null && demoBrandIds.contains(c.getBrandId())))
                .toList();
        for (CreatorBrandCampaign c : dummyCreatorCampaigns) {
            Long cid = c.getId();
            List<CreatorCampaignApplication> apps = appRepo.findByCampaignIdOrderByCreatedAtDesc(cid);
            for (CreatorCampaignApplication app : apps) {
                List<NegotiationMessage> msgs = msgRepo.findByApplicationIdOrderByCreatedAtAsc(app.getId());
                if (!msgs.isEmpty()) msgRepo.deleteAll(msgs);
                List<CampaignSubmission> subs = subRepo.findByApplicationIdOrderByIdDesc(app.getId());
                if (!subs.isEmpty()) subRepo.deleteAll(subs);
                payoutRepo.findByApplicationId(app.getId()).ifPresent(payoutRepo::delete);
            }
            if (!apps.isEmpty()) appRepo.deleteAll(apps);
            if (promoPostRequestRepo != null) {
                List<BrandPromoPostRequest> reqs = promoPostRequestRepo.findAll().stream()
                        .filter(r -> "CREATOR_CAMPAIGN".equalsIgnoreCase(r.getPostSource())
                                && cid.equals(r.getPromoPostId()))
                        .toList();
                if (!reqs.isEmpty()) promoPostRequestRepo.deleteAll(reqs);
            }
            campaignRepo.delete(c);
        }

        // 2. Purge leftover test/demo Campaign posts (e.g. Brand Launch 4bbca28a from @example.com)
        if (brandCampaignPostRepo != null && !demoBrandIds.isEmpty()) {
            List<Campaign> demoCampaigns = brandCampaignPostRepo.findAll().stream()
                    .filter(c -> c.getBrandId() != null && demoBrandIds.contains(c.getBrandId()))
                    .toList();
            for (Campaign c : demoCampaigns) {
                if (pitchRepo != null) {
                    List<BrandCampaignPitch> pitches = pitchRepo.findAll().stream()
                            .filter(p -> c.getId().equals(p.getCampaignId()))
                            .toList();
                    if (!pitches.isEmpty()) pitchRepo.deleteAll(pitches);
                }
                if (promoPostRequestRepo != null) {
                    List<BrandPromoPostRequest> reqs = promoPostRequestRepo.findAll().stream()
                            .filter(r -> "CAMPAIGN".equalsIgnoreCase(r.getPostSource())
                                    && c.getId().equals(r.getPromoPostId()))
                            .toList();
                    if (!reqs.isEmpty()) promoPostRequestRepo.deleteAll(reqs);
                }
                brandCampaignPostRepo.delete(c);
            }
        }
    }
}
