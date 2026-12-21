package com.talentplatform.brand.config;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.UserAccountRepository;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class CreatorCampaignSeedInitializer implements ApplicationRunner {

    private final CreatorBrandCampaignRepository campaignRepo;
    private final CreatorCampaignApplicationRepository appRepo;
    private final NegotiationMessageRepository msgRepo;
    private final CampaignSubmissionRepository subRepo;
    private final CampaignPayoutRepository payoutRepo;
    private final BrandProfileRepository brandRepo;
    private final UserAccountRepository userRepo;

    public CreatorCampaignSeedInitializer(
            CreatorBrandCampaignRepository campaignRepo,
            CreatorCampaignApplicationRepository appRepo,
            NegotiationMessageRepository msgRepo,
            CampaignSubmissionRepository subRepo,
            CampaignPayoutRepository payoutRepo,
            BrandProfileRepository brandRepo,
            UserAccountRepository userRepo
    ) {
        this.campaignRepo = campaignRepo;
        this.appRepo = appRepo;
        this.msgRepo = msgRepo;
        this.subRepo = subRepo;
        this.payoutRepo = payoutRepo;
        this.brandRepo = brandRepo;
        this.userRepo = userRepo;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (campaignRepo.count() > 0) {
            return;
        }

        Long brandId = brandRepo.findAll().stream().findFirst().map(BrandProfile::getId).orElse(1L);
        String brandName = brandRepo.findById(brandId).map(BrandProfile::getBrandName).orElse("Nykaa & Lifestyle India");

        CreatorBrandCampaign c1 = saveCampaign(brandId, brandName, "Monsoon Glow Vitamin-C Serum Launch", "SKINCARE", "CREATOR_SENDS_VIDEO", "Mumbai", "Studio 4, Bandra West, Mumbai", "[\"1 Instagram Reel (30-45s)\",\"2 Story Frames with Swipe-Up\"]", "{\"talkingPoints\":\"Highlight 15% Vitamin-C formula and non-sticky finish\",\"dosAndDonts\":\"Shoot in natural daylight; avoid filters\",\"hashtags\":\"#MonsoonGlow #VitaminC #Ad\"}", "FIXED_FEE", "25000.00", true, 14);
        CreatorBrandCampaign c2 = saveCampaign(brandId, brandName, "Flagship Smartwatch Studio Commercial", "TECH", "ON_LOCATION_SHOOT", "Bengaluru", "100 Feet Road, Indiranagar, Bengaluru 560038", "[\"1 Hero Commercial Cut\",\"3 Product Close-Up Stills\"]", "{\"talkingPoints\":\"AMOLED display & 14-day battery\",\"dosAndDonts\":\"Arrive 30 mins early for wardrobe\",\"hashtags\":\"#SmartTech #WearableLaunch\"}", "FIXED_FEE", "45000.00", true, 10);
        CreatorBrandCampaign c3 = saveCampaign(brandId, brandName, "Festive Ethnic Couture Pop-Up", "FASHION", "LIVE_EVENT", "New Delhi", "DLF Emporio Atrium, Vasant Kunj, New Delhi", "[\"2-Hour Live Appearance\",\"1 Event Recap Reel\"]", "{\"talkingPoints\":\"Showcase Diwali capsule collection\",\"dosAndDonts\":\"Wear provided designer outfit\",\"hashtags\":\"#FestiveCouture #DelhiFashion\"}", "HYBRID", "35000.00", true, 20);
        CreatorBrandCampaign c4 = saveCampaign(brandId, brandName, "Cold-Brew Artisanal Coffee Unboxing", "FOOD_BEV", "CREATOR_SENDS_VIDEO", "Pune", "Koregaon Park Lane 7, Pune", "[\"1 Unboxing Reel\",\"1 Carousel Post\"]", "{\"talkingPoints\":\"Zero-sugar smooth roast taste\",\"dosAndDonts\":\"Show pour-over ice shot\",\"hashtags\":\"#ColdBrewIndia #MorningRitual\"}", "BARTER", "0.00", false, 18);
        CreatorBrandCampaign c5 = saveCampaign(brandId, brandName, "Activewear Marathon Training Series", "FITNESS", "HYBRID", "Hyderabad", "Gachibowli Athletics Complex, Hyderabad", "[\"1 Outdoor Track Shoot\",\"2 Home Workout Reels\"]", "{\"talkingPoints\":\"Breathable sweat-wicking fabric\",\"dosAndDonts\":\"Tag brand handle in first line\",\"hashtags\":\"#RunWithUs #FitIndia\"}", "FIXED_FEE", "30000.00", true, 25);
        CreatorBrandCampaign c6 = saveCampaign(brandId, brandName, "Minimalist Home Decor Festive Edit", "LIFESTYLE", "CREATOR_SENDS_VIDEO", "Jaipur", "C-Scheme Design Studio, Jaipur", "[\"1 Room Makeover Reel\",\"3 High-Res Photos\"]", "{\"talkingPoints\":\"Handcrafted brass & ceramic accents\",\"dosAndDonts\":\"Warm evening lighting preferred\",\"hashtags\":\"#HomeEdit #FestiveSpaces\"}", "FIXED_FEE", "18000.00", true, 16);

        Long creatorId = userRepo.findAll().stream()
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER)
                .map(UserAccount::getId)
                .findFirst()
                .orElse(null);
        if (creatorId == null) {
            return;
        }
        String creatorName = userRepo.findById(creatorId).map(u -> u.getFullName() != null ? u.getFullName() : u.getEmail()).orElse("Creator");

        // 1. APPLIED
        saveApp(c1.getId(), creatorId, creatorName, "Excited to create a sunlit skincare routine reel!", "25000.00", true, "APPLIED", null, null);

        // 2. NEGOTIATING with Brand counter-offer
        CreatorCampaignApplication negApp = saveApp(c2.getId(), creatorId, creatorName, "Available for the Indiranagar studio shoot with my lighting kit.", "48000.00", true, "NEGOTIATING", "Can we lock this at ₹42,000 + 18% GST?", null);
        NegotiationMessage m1 = new NegotiationMessage();
        m1.setApplicationId(negApp.getId());
        m1.setSenderRole("BRAND");
        m1.setSenderId(brandId);
        m1.setMessageText("Love your tech reels! Can we lock this at ₹42,000 + 18% GST?");
        m1.setCounterOfferAmount(new BigDecimal("42000.00"));
        m1.setOfferStatus("PENDING");
        msgRepo.save(m1);

        // 3. ACCEPTED with CHANGES_REQUESTED submission
        CreatorCampaignApplication chgApp = saveApp(c3.getId(), creatorId, creatorName, "Confirmed for the DLF Emporio festive pop-up.", "35000.00", true, "ACCEPTED", "Confirmed! Please sign agreement and upload preview.", LocalDateTime.now().minusDays(2));
        CampaignSubmission chgSub = new CampaignSubmission();
        chgSub.setApplicationId(chgApp.getId());
        chgSub.setCampaignId(c3.getId());
        chgSub.setCreatorId(creatorId);
        chgSub.setDraftMediaUrl("https://drive.google.com/file/d/demo-festive-reel-v1");
        chgSub.setCaptionText("Festive glow at DLF Emporio! #FestiveCouture");
        chgSub.setReviewStatus("CHANGES_REQUESTED");
        chgSub.setRevisionNotes("Please add #DelhiFashion in the first line of caption and brighten the intro clip.");
        chgSub.setRevisionCount(1);
        chgSub.setSubmittedAt(LocalDateTime.now().minusDays(1));
        subRepo.save(chgSub);

        // 4. ACCEPTED + APPROVED + PAID payout
        CreatorCampaignApplication paidApp = saveApp(c5.getId(), creatorId, creatorName, "Marathon runner & fitness creator ready for the series.", "30000.00", true, "ACCEPTED", "Great energy!", LocalDateTime.now().minusDays(10));
        CampaignSubmission paidSub = new CampaignSubmission();
        paidSub.setApplicationId(paidApp.getId());
        paidSub.setCampaignId(c5.getId());
        paidSub.setCreatorId(creatorId);
        paidSub.setDraftMediaUrl("https://drive.google.com/file/d/demo-marathon-final");
        paidSub.setCaptionText("Morning 10K prep! #RunWithUs #FitIndia");
        paidSub.setReviewStatus("APPROVED");
        paidSub.setLivePostUrl("https://instagram.com/reel/demo-marathon-live");
        paidSub.setSubmittedAt(LocalDateTime.now().minusDays(7));
        paidSub.setApprovedAt(LocalDateTime.now().minusDays(5));
        subRepo.save(paidSub);

        CampaignPayout payout = new CampaignPayout();
        payout.setApplicationId(paidApp.getId());
        payout.setCreatorId(creatorId);
        payout.setBrandId(brandId);
        payout.setBaseAmount(new BigDecimal("30000.00"));
        payout.setGstAmount(new BigDecimal("5400.00"));
        payout.setNetPayoutAmount(new BigDecimal("35400.00"));
        payout.setPaymentStatus("PAID");
        payout.setTransactionRefId("pay_demo_RZP_99812");
        payout.setInvoiceNumber("INV-CC-SEED-" + paidApp.getId());
        payout.setPaidAt(LocalDateTime.now().minusDays(3));
        payoutRepo.save(payout);

        // Keep c4 & c6 open for discovery
        List.of(c4, c6);
    }

    private CreatorBrandCampaign saveCampaign(Long brandId, String brandName, String title, String cat, String mode, String city, String addr, String delivJson, String guideJson, String compType, String budget, boolean neg, int daysOut) {
        CreatorBrandCampaign c = new CreatorBrandCampaign();
        c.setBrandId(brandId);
        c.setBrandName(brandName);
        c.setTitle(title);
        c.setDescription("Collaborate with " + brandName + " on " + title + ".");
        c.setCategory(cat);
        c.setExecutionMode(mode);
        c.setLocationCity(city);
        c.setExactVenueAddress(addr);
        c.setDeliverablesJson(delivJson);
        c.setGuidelinesJson(guideJson);
        c.setCompensationType(compType);
        c.setBudgetAmount(new BigDecimal(budget));
        c.setNegotiable(neg);
        c.setDeadline(LocalDateTime.now().plusDays(daysOut));
        c.setStatus("OPEN");
        return campaignRepo.save(c);
    }

    private CreatorCampaignApplication saveApp(Long campId, Long creatorId, String creatorName, String pitch, String rateStr, boolean gst, String status, String feedback, LocalDateTime signedAt) {
        BigDecimal rate = new BigDecimal(rateStr);
        BigDecimal gstAmt = gst ? rate.multiply(new BigDecimal("0.18")) : BigDecimal.ZERO;
        CreatorCampaignApplication a = new CreatorCampaignApplication();
        a.setCampaignId(campId);
        a.setCreatorId(creatorId);
        a.setCreatorName(creatorName);
        a.setPitchMessage(pitch);
        a.setProposedRate(rate);
        a.setGstApplicable(gst);
        a.setGstAmount(gstAmt);
        a.setTotalPayable(rate.add(gstAmt));
        a.setPortfolioLinksJson("[\"https://instagram.com/creator_demo\"]");
        a.setStatus(status);
        a.setBrandFeedbackNote(feedback);
        a.setAgreementSignedAt(signedAt);
        return appRepo.save(a);
    }
}
