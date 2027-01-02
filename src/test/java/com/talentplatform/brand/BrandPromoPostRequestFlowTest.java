package com.talentplatform.brand;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.BrandPromotionalPost;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.BrandPromotionalPostRepository;
import com.example.demo.repository.BrandPromotionRequestRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.SessionAuthService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromoPost;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.CreatorBrandCampaign;
import com.talentplatform.brand.repository.BrandCampaignPitchRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromoPostRepository;
import com.talentplatform.brand.repository.BrandPromoPostRequestRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.CreatorBrandCampaignRepository;
import com.example.demo.repository.PlatformPaymentRecordRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class BrandPromoPostRequestFlowTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private BrandProfileRepository brandProfileRepo;
    @Autowired private BrandPromotionalPostRepository promotionalPostRepo;
    @Autowired private BrandPromoPostRepository promoPostRepo;
    @Autowired private CampaignRepository campaignRepo;
    @Autowired private CreatorBrandCampaignRepository creatorCampaignRepo;
    @Autowired private BrandPromotionRequestRepository brandPromotionRequestRepo;
    @Autowired private BrandCampaignPitchRepository pitchRepo;
    @Autowired private BrandPromoPostRequestRepository promoPostRequestRepo;
    @Autowired private PlatformPaymentRecordRepository paymentRecordRepo;
    @Autowired private SessionAuthService sessionAuthService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void fullPromoPostBrowseRequestProfileAcceptStartFlow() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String sfx = UUID.randomUUID().toString().substring(0, 6);

        UserAccount brandUser = new UserAccount(
                "Glow Brand Owner",
                "glow-" + sfx + "@glowbeauty.test",
                "secret123",
                UserRole.BRAND
        );
        brandUser.setOrganizationName("Glow Beauty " + sfx);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile bp = new BrandProfile();
        bp.setAccountEmail(brandUser.getEmail());
        bp.setBrandName("Glow Beauty " + sfx);
        bp = brandProfileRepo.save(bp);

        UserAccount proUser = new UserAccount(
                "Aanya Creator " + sfx,
                "aanya-" + sfx + "@creator.test",
                "secret123",
                UserRole.ACTOR
        );
        proUser.setCity("Mumbai");
        proUser.setPhone("9876543210");
        proUser.setPortfolioOrBio("Lifestyle creator with 80k reach.");
        proUser.setVerificationStatus(VerificationStatus.APPROVED);
        proUser = userRepo.save(proUser);

        BrandPromotionalPost activePost = new BrandPromotionalPost();
        activePost.setBrand(brandUser);
        activePost.setTitle("Diwali Skincare Launch " + sfx);
        activePost.setDescription("Promote our festive glow kit.");
        activePost.setProductCategory("Beauty");
        activePost.setOfferCode("GLOW20");
        activePost.setStatus("ACTIVE");
        activePost = promotionalPostRepo.save(activePost);

        BrandPromoPost pubPost = new BrandPromoPost();
        pubPost.setBrandId(bp.getId());
        pubPost.setBrandName(bp.getBrandName());
        pubPost.setTitle("Winter Serum Reel " + sfx);
        pubPost.setCategory("Beauty");
        pubPost.setStatus("PUBLISHED");
        pubPost.setPublishAt(LocalDateTime.now());
        pubPost = promoPostRepo.save(pubPost);

        Campaign campPost = new Campaign();
        campPost.setBrandId(bp.getId());
        campPost.setTitle("Festive Lookbook Campaign " + sfx);
        campPost.setBrief("Create lookbook reels for our new collection.");
        campPost.setProfessionalTypes("Influencer");
        campPost.setDeliverables("2 Reels");
        campPost.setBudgetPerTalent(java.math.BigDecimal.valueOf(25000));
        campPost.setStatus("ACTIVE");
        campPost = campaignRepo.save(campPost);

        CreatorBrandCampaign creatorCamp = new CreatorBrandCampaign();
        creatorCamp.setBrandId(bp.getId());
        creatorCamp.setBrandName(bp.getBrandName());
        creatorCamp.setTitle("UGC Video Challenge " + sfx);
        creatorCamp.setDescription("Share your honest skincare routine.");
        creatorCamp.setCategory("Beauty");
        creatorCamp.setStatus("OPEN");
        creatorCamp = creatorCampaignRepo.save(creatorCamp);

        MockHttpSession proSession = new MockHttpSession();
        proSession.setAttribute(SessionAuthService.SESSION_USER_ID, proUser.getId());
        MockHttpSession brandSession = new MockHttpSession();
        brandSession.setAttribute(SessionAuthService.SESSION_USER_ID, brandUser.getId());

        // 1. Professional sees ALL 4 posts (Promotional, Promo, Campaign, Creator Campaign)
        mvc.perform(get("/api/professional/brand-promo-posts").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItems(
                        activePost.getTitle(),
                        pubPost.getTitle(),
                        campPost.getTitle(),
                        creatorCamp.getTitle()
                )));

        // Sending a request directly to a CAMPAIGN post works too
        mvc.perform(post("/api/professional/brand-promo-posts/request")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postSource\":\"CAMPAIGN\",\"promoPostId\":" + campPost.getId()
                                + ",\"message\":\"Excited for the lookbook campaign!\",\"deliverables\":\"2 Reels\",\"proposedAmount\":25000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.postSource").value("CAMPAIGN"));

        // 2. Professional sends a request to the active promotional post
        MvcResult reqRes = mvc.perform(post("/api/professional/brand-promo-posts/request")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postSource\":\"PROMOTIONAL_POST\",\"promoPostId\":" + activePost.getId()
                                + ",\"message\":\"Would love to make 1 Reel + 2 Stories!\",\"deliverables\":\"1 Reel + 2 Stories\",\"proposedAmount\":15000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        Long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate active request is rejected
        mvc.perform(post("/api/professional/brand-promo-posts/request")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postSource\":\"PROMOTIONAL_POST\",\"promoPostId\":" + activePost.getId() + ",\"message\":\"Dup\"}"))
                .andExpect(status().isConflict());

        // 3. Brand sees incoming request & inspects profile (contact locked while PENDING)
        mvc.perform(get("/api/v1/brand/" + bp.getId() + "/promo-post-requests").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.pending").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.items[0].professionalName").value(proUser.getFullName()));

        mvc.perform(get("/api/v1/brand/" + bp.getId() + "/promo-post-requests/" + requestId + "/profile").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value(proUser.getFullName()))
                .andExpect(jsonPath("$.city").value("Mumbai"))
                .andExpect(jsonPath("$.contactUnlocked").value(false));

        // 4. Brand accepts request -> contact unlocked
        mvc.perform(post("/api/v1/brand/" + bp.getId() + "/promo-post-requests/" + requestId + "/respond")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\",\"brandNote\":\"Excited to collaborate!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mvc.perform(get("/api/v1/brand/" + bp.getId() + "/promo-post-requests/" + requestId + "/profile").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactUnlocked").value(true))
                .andExpect(jsonPath("$.phone").value("9876543210"));

        // 5. Brand starts the Brand Promotion workflow -> creates real BrandPromotionRequest!
        MvcResult startRes = mvc.perform(post("/api/v1/brand/" + bp.getId() + "/promo-post-requests/" + requestId + "/start-promotion")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"offerAmount\":18000,\"deliverables\":\"1 Reel + 3 Stories\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("STARTED"))
                .andExpect(jsonPath("$.promotionRequestId").isNumber())
                .andReturn();
        JsonNode started = objectMapper.readTree(startRes.getResponse().getContentAsString());
        Long promoReqId = started.get("promotionRequestId").asLong();
        assertTrue(brandPromotionRequestRepo.findById(promoReqId).isPresent());
        assertEquals("ACCEPTED", brandPromotionRequestRepo.findById(promoReqId).get().getStatus());
    }

    @Test
    void bidirectionalSyncBetweenCampaignsAndBrandPromotionsWorks() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String sfx = UUID.randomUUID().toString().substring(0, 6);

        UserAccount brandUser = new UserAccount(
                "Sync Brand Owner",
                "syncbrand-" + sfx + "@syncbrand.test",
                "secret123",
                UserRole.BRAND
        );
        brandUser.setOrganizationName("Sync Brand " + sfx);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile bp = new BrandProfile();
        bp.setAccountEmail(brandUser.getEmail());
        bp.setBrandName("Sync Brand " + sfx);
        bp = brandProfileRepo.save(bp);

        UserAccount proA = new UserAccount("Creator A " + sfx, "proa-" + sfx + "@creator.test", "secret123", UserRole.INFLUENCER);
        proA.setVerificationStatus(VerificationStatus.APPROVED);
        proA = userRepo.save(proA);

        UserAccount proB = new UserAccount("Creator B " + sfx, "prob-" + sfx + "@creator.test", "secret123", UserRole.INFLUENCER);
        proB.setVerificationStatus(VerificationStatus.APPROVED);
        proB = userRepo.save(proB);

        Campaign camp = new Campaign();
        camp.setBrandId(bp.getId());
        camp.setTitle("Sync Campaign " + sfx);
        camp.setDeliverables("1 Reel");
        camp.setBudgetPerTalent(java.math.BigDecimal.valueOf(20000));
        camp.setStatus("ACTIVE");
        camp = campaignRepo.save(camp);

        MockHttpSession brandSession = new MockHttpSession();
        brandSession.setAttribute(SessionAuthService.SESSION_USER_ID, brandUser.getId());
        MockHttpSession proASession = new MockHttpSession();
        proASession.setAttribute(SessionAuthService.SESSION_USER_ID, proA.getId());
        MockHttpSession proBSession = new MockHttpSession();
        proBSession.setAttribute(SessionAuthService.SESSION_USER_ID, proB.getId());

        // Direction 1: Pro A applies via Brand Promotions (brand-promo-posts/request)
        MvcResult reqARes = mvc.perform(post("/api/professional/brand-promo-posts/request")
                        .session(proASession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postSource\":\"CAMPAIGN\",\"promoPostId\":" + camp.getId()
                                + ",\"message\":\"Applying from Brand Promotions\",\"deliverables\":\"1 Reel\",\"proposedAmount\":20000}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long reqAId = objectMapper.readTree(reqARes.getResponse().getContentAsString()).get("id").asLong();

        // Appears in Campaigns -> View Applicants
        MvcResult applicantsRes = mvc.perform(get("/api/v1/brand/campaigns/" + camp.getId() + "/applicants").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].applicantName").value(proA.getFullName()))
                .andReturn();
        Long pitchAId = objectMapper.readTree(applicantsRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        // Shortlist in Campaigns -> syncs to Promo Post Requests as SHORTLISTED
        mvc.perform(post("/api/v1/brand/campaigns/pitches/" + pitchAId + "/shortlist").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));
        assertEquals("SHORTLISTED", promoPostRequestRepo.findById(reqAId).orElseThrow().getStatus());

        // Hire in Campaigns -> creates BrandPromotionRequest + sets Promo Post Request to STARTED + NO premature payment record
        long payCountBefore = paymentRecordRepo.count();
        MvcResult hireRes = mvc.perform(post("/api/v1/brand/campaigns/pitches/" + pitchAId + "/hire").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HIRED"))
                .andExpect(jsonPath("$.promotionRequestId").isNumber())
                .andReturn();
        Long bprId = objectMapper.readTree(hireRes.getResponse().getContentAsString()).get("promotionRequestId").asLong();
        assertEquals("STARTED", promoPostRequestRepo.findById(reqAId).orElseThrow().getStatus());
        assertEquals(bprId, promoPostRequestRepo.findById(reqAId).orElseThrow().getPromotionRequestId());
        assertTrue(brandPromotionRequestRepo.findById(bprId).isPresent());
        assertEquals(payCountBefore, paymentRecordRepo.count());

        // Direction 2: Pro B applies via Campaigns apply endpoint -> mirrors to Promo Post Requests
        MvcResult applyBRes = mvc.perform(post("/api/brand-campaigns/" + camp.getId() + "/apply")
                        .session(proBSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conceptPitch\":\"Pitch B\",\"quoteAmount\":18000}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long pitchBId = objectMapper.readTree(applyBRes.getResponse().getContentAsString()).get("id").asLong();

        Long reqBId = promoPostRequestRepo
                .findFirstByPostSourceAndPromoPostIdAndProfessionalUserIdOrderByIdDesc("CAMPAIGN", camp.getId(), proB.getId())
                .orElseThrow().getId();

        // Brand declines Pro B in Promo Post Requests -> mirrors to Campaigns pitch as DECLINED
        mvc.perform(post("/api/v1/brand/" + bp.getId() + "/promo-post-requests/" + reqBId + "/respond")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"DECLINE\",\"brandNote\":\"Slot filled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));
        assertEquals("DECLINED", pitchRepo.findById(pitchBId).orElseThrow().getStatus());
    }

    @Test
    void femaleTargetedCampaignsOnlyPublishAndAllowApplicationsForFemaleAccounts() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String sfx = UUID.randomUUID().toString().substring(0, 6);

        UserAccount brandUser = new UserAccount("Glow Fem Brand", "fembrand-" + sfx + "@glowfem.test", "secret123", UserRole.BRAND);
        brandUser.setOrganizationName("Glow Fem " + sfx);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile bp = new BrandProfile();
        bp.setAccountEmail(brandUser.getEmail());
        bp.setBrandName("Glow Fem " + sfx);
        bp = brandProfileRepo.save(bp);

        UserAccount femalePro = new UserAccount("Priya Female " + sfx, "priya-" + sfx + "@creator.test", "secret123", UserRole.INFLUENCER);
        femalePro.setGender("Female");
        femalePro.setVerificationStatus(VerificationStatus.APPROVED);
        femalePro = userRepo.save(femalePro);

        UserAccount malePro = new UserAccount("Rahul Male " + sfx, "rahul-" + sfx + "@creator.test", "secret123", UserRole.ACTOR);
        malePro.setGender("Male");
        malePro.setVerificationStatus(VerificationStatus.APPROVED);
        malePro = userRepo.save(malePro);

        UserAccount unsetPro = new UserAccount("NoGender " + sfx, "nogender-" + sfx + "@creator.test", "secret123", UserRole.ACTOR);
        unsetPro.setVerificationStatus(VerificationStatus.APPROVED);
        unsetPro = userRepo.save(unsetPro);

        Campaign explicitFemale = new Campaign();
        explicitFemale.setBrandId(bp.getId());
        explicitFemale.setTitle("Lipstick Launch " + sfx);
        explicitFemale.setBrief("Beauty shoot");
        explicitFemale.setTargetGender("FEMALE");
        explicitFemale.setStatus("ACTIVE");
        explicitFemale = campaignRepo.save(explicitFemale);

        Campaign inferredFemale = new Campaign();
        inferredFemale.setBrandId(bp.getId());
        inferredFemale.setTitle("Cosmetics Reel " + sfx);
        inferredFemale.setBrief("target females for skincare");
        inferredFemale.setTargetGender(null);
        inferredFemale.setStatus("LIVE");
        inferredFemale = campaignRepo.save(inferredFemale);

        Campaign openAll = new Campaign();
        openAll.setBrandId(bp.getId());
        openAll.setTitle("Sneakers Drop " + sfx);
        openAll.setBrief("target audience");
        openAll.setTargetGender("ALL");
        openAll.setStatus("ACTIVE");
        openAll = campaignRepo.save(openAll);

        MockHttpSession femSession = new MockHttpSession();
        femSession.setAttribute(SessionAuthService.SESSION_USER_ID, femalePro.getId());
        MockHttpSession maleSession = new MockHttpSession();
        maleSession.setAttribute(SessionAuthService.SESSION_USER_ID, malePro.getId());
        MockHttpSession unsetSession = new MockHttpSession();
        unsetSession.setAttribute(SessionAuthService.SESSION_USER_ID, unsetPro.getId());

        // Female account sees ALL 3 campaigns (explicit female, inferred female, and open)
        mvc.perform(get("/api/professional/brand-promo-posts").session(femSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItems(explicitFemale.getTitle(), inferredFemale.getTitle(), openAll.getTitle())));

        // Male account sees open campaign, NOT either female-only campaign
        mvc.perform(get("/api/professional/brand-promo-posts").session(maleSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(openAll.getTitle())))
                .andExpect(jsonPath("$[*].title", not(hasItem(explicitFemale.getTitle()))))
                .andExpect(jsonPath("$[*].title", not(hasItem(inferredFemale.getTitle()))));

        mvc.perform(get("/api/public/brand-campaigns/feed").session(maleSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(openAll.getTitle())))
                .andExpect(jsonPath("$[*].title", not(hasItem(explicitFemale.getTitle()))))
                .andExpect(jsonPath("$[*].title", not(hasItem(inferredFemale.getTitle()))));

        // Unset gender also cannot see female-only campaigns
        mvc.perform(get("/api/professional/brand-promo-posts").session(unsetSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", not(hasItem(explicitFemale.getTitle()))))
                .andExpect(jsonPath("$[*].title", not(hasItem(inferredFemale.getTitle()))));

        // Male direct apply blocked with 403 on BOTH endpoints
        mvc.perform(post("/api/professional/brand-promo-posts/request")
                        .session(maleSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postSource\":\"CAMPAIGN\",\"promoPostId\":" + explicitFemale.getId() + ",\"message\":\"Hi\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/brand-campaigns/" + inferredFemale.getId() + "/apply")
                        .session(maleSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conceptPitch\":\"Hi\"}"))
                .andExpect(status().isForbidden());

        // Female account can apply successfully
        mvc.perform(post("/api/professional/brand-promo-posts/request")
                        .session(femSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postSource\":\"CAMPAIGN\",\"promoPostId\":" + explicitFemale.getId() + ",\"message\":\"Would love to join!\"}"))
                .andExpect(status().isCreated());
    }
}
