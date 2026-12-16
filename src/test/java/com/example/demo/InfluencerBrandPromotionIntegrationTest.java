package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class InfluencerBrandPromotionIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private ObjectMapper objectMapper;

    private MockHttpSession sessionFor(UserAccount user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthService.SESSION_USER_ID, user.getId());
        session.setAttribute(SessionAuthService.SESSION_USER_ROLE, user.getRole().name());
        session.setAttribute(SessionAuthService.SESSION_ROLE_PREFIX + user.getRole().name(), user.getId());
        return session;
    }

    private UserAccount createInfluencer(String email) {
        UserAccount u = new UserAccount("Test Influencer", email, "pass123", UserRole.INFLUENCER);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        u.setEmailVerified(true);
        return userRepo.save(u);
    }

    @Test
    void fullInfluencerPromotionWorkflowAndOwnership() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        UserAccount inf1 = createInfluencer("inf1_" + System.nanoTime() + "@test.com");
        UserAccount inf2 = createInfluencer("inf2_" + System.nanoTime() + "@test.com");
        MockHttpSession s1 = sessionFor(inf1);
        MockHttpSession s2 = sessionFor(inf2);

        // 1. Upload media
        MockMultipartFile file = new MockMultipartFile("file", "reel.mp4", "video/mp4", new byte[]{1, 2, 3, 4});
        MvcResult uploadRes = mvc.perform(multipart("/api/influencer/promotions/upload").file(file).param("kind", "media").session(s1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaType", is("VIDEO")))
                .andExpect(jsonPath("$.url", containsString("/uploads/influencer-promotions/")))
                .andReturn();
        String mediaUrl = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("url").asText();

        // 2. Create draft promotion with multi-platform JSON
        String createBody = """
                {
                  "linkedType": "INDEPENDENT",
                  "brandName": "GlowCo",
                  "campaignName": "Summer Serum",
                  "title": "GlowCo Serum Reel",
                  "category": "Brand Reel",
                  "mediaUrl": "%s",
                  "mediaType": "VIDEO",
                  "caption": "Summer glow!",
                  "hashtags": "#GlowCo #Ad",
                  "platforms": {
                    "instagram": { "enabled": true, "handle": "@inf1", "postType": "Reel" },
                    "youtube": { "enabled": true, "channelName": "Inf1 TV", "videoTitle": "GlowCo Review" }
                  }
                }
                """.formatted(mediaUrl);

        MvcResult createRes = mvc.perform(post("/api/influencer/promotions")
                        .session(s1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DRAFT")))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andReturn();
        Long promoId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Ownership check: inf2 cannot edit or delete inf1's promotion
        mvc.perform(put("/api/influencer/promotions/" + promoId)
                        .session(s2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hacked\"}"))
                .andExpect(status().isNotFound());

        // 4. Submit for approval -> Schedule -> Publish -> Update Metrics
        mvc.perform(post("/api/influencer/promotions/" + promoId + "/submit").session(s1).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PENDING_APPROVAL")));

        mvc.perform(post("/api/influencer/promotions/" + promoId + "/schedule")
                        .session(s1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledAt\":\"2026-12-20T18:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SCHEDULED")));

        mvc.perform(post("/api/influencer/promotions/" + promoId + "/publish")
                        .session(s1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"livePostUrl\":\"https://instagram.com/reel/abc123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PUBLISHED")));

        mvc.perform(put("/api/influencer/promotions/" + promoId + "/metrics")
                        .session(s1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"viewsCount\":1000,\"likesCount\":120,\"commentsCount\":15,\"sharesCount\":10,\"reachCount\":800}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metricsSource", is("SELF_REPORTED")))
                .andExpect(jsonPath("$.viewsCount", is(1000)));

        // 5. Summary, Analytics, Social Handles, OAuth Hook, Earnings
        mvc.perform(get("/api/influencer/promotions/summary").session(s1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPromotions", is(1)))
                .andExpect(jsonPath("$.publishedPromotions", is(1)));

        mvc.perform(get("/api/influencer/promotions/analytics").session(s1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPublishedPosts", is(1)))
                .andExpect(jsonPath("$.views", is(1000)))
                .andExpect(jsonPath("$.metricsBadge", is("SELF_REPORTED")));

        mvc.perform(post("/api/influencer/promotions/handles")
                        .session(s1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"platform\":\"INSTAGRAM\",\"username\":\"@inf1\",\"followerCount\":25000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus", is("PENDING_VERIFICATION")))
                .andExpect(jsonPath("$.oauthConnected", is(false)));

        mvc.perform(get("/api/influencer/promotions/handles/oauth-status").param("platform", "INSTAGRAM").session(s1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oauthConfigured", is(false)));

        mvc.perform(get("/api/influencer/promotions/earnings").session(s1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEarnings", notNullValue()));
    }

    @Test
    void brandToInfluencerContentReviewAndPayoutEndToEnd() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();

        String brandEmail = "brand_e2e_" + System.nanoTime() + "@test.com";
        UserAccount brandUser = new UserAccount("Brand Owner", brandEmail, "pass123", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser.setEmailVerified(true);
        brandUser = userRepo.save(brandUser);

        BrandProfile brand = new BrandProfile();
        brand.setAccountEmail(brandEmail);
        brand.setBrandName("LuxeGlow Studio");
        brand.setPlanType(PlanType.PRO);
        brand = brandRepo.save(brand);

        UserAccount inf = createInfluencer("inf_e2e_" + System.nanoTime() + "@test.com");
        MockHttpSession brandSession = sessionFor(brandUser);
        MockHttpSession infSession = sessionFor(inf);

        // 1. Brand creator search endpoint works without parameter-name reflection error
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/creators")
                        .param("q", "")
                        .param("followerTier", "ALL")
                        .session(brandSession))
                .andExpect(status().isOk());

        // 2. Influencer creates & submits a promotion linked to the Brand
        String createBody = """
                {
                  "linkedType": "CAMPAIGN",
                  "brandId": %d,
                  "brandName": "LuxeGlow Studio",
                  "campaignName": "Winter Serum",
                  "title": "Winter Serum Reel",
                  "category": "Brand Reel",
                  "mediaUrl": "/uploads/influencer-promotions/sample.mp4",
                  "mediaType": "VIDEO",
                  "caption": "Winter glow",
                  "hashtags": "#LuxeGlow",
                  "status": "PENDING_APPROVAL",
                  "platforms": { "instagram": { "enabled": true, "handle": "@inf_e2e", "postType": "Reel" } }
                }
                """.formatted(brand.getId());

        MvcResult createRes = mvc.perform(post("/api/influencer/promotions")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PENDING_APPROVAL")))
                .andReturn();
        Long promoId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Brand summary & content list reflect the pending draft
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/content/summary").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingDraftReview", is(1)));

        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/content").param("status", "PENDING_APPROVAL").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Winter Serum Reel")));

        // 4. Brand requests changes -> Influencer resubmits -> Brand approves
        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/promotions/content/" + promoId + "/request-changes")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Please add #Sponsored\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CHANGES_REQUESTED")))
                .andExpect(jsonPath("$.reviewFeedback", is("Please add #Sponsored")));

        mvc.perform(get("/api/influencer/promotions").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reviewFeedback", is("Please add #Sponsored")))
                .andExpect(jsonPath("$[0].latestComment", is("Please add #Sponsored")));

        mvc.perform(post("/api/influencer/promotions/" + promoId + "/submit")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Added #Sponsored\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PENDING_APPROVAL")));

        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/promotions/content/" + promoId + "/approve")
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("APPROVED")));

        // 5. Influencer publishes & logs metrics -> Brand releases payout -> Influencer earnings updated
        mvc.perform(post("/api/influencer/promotions/" + promoId + "/publish")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"livePostUrl\":\"https://instagram.com/reel/xyz\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PUBLISHED")));

        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/promotions/content/" + promoId + "/release-payout")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":15000,\"razorpayPaymentId\":\"pay_test_123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("COMPLETED")))
                .andExpect(jsonPath("$.paymentReference", is("pay_test_123")));

        mvc.perform(get("/api/influencer/promotions/earnings").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedPayments", is(15000)))
                .andExpect(jsonPath("$.transactions[0].reference", is("pay_test_123")));

        // 6. Past Collaborators includes unreviewed creator with completed/paid Brand Promotion
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/past-collaborators").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalCollaborations", is(1)))
                .andExpect(jsonPath("$[0].promotionCount", is(1)))
                .andExpect(jsonPath("$[0].totalPaidAmount", is(15000)))
                .andExpect(jsonPath("$[0].reviewed", is(false)))
                .andExpect(jsonPath("$[0].lastCollaborationDate", notNullValue()));

        // 7. Creator Review eligible list includes completed Brand Promotion & submitting review syncs to Past Collaborators
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/reviews/eligible").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].brandPromotionId", is(promoId.intValue())))
                .andExpect(jsonPath("$[0].collaborationType", is("BRAND_PROMOTION")))
                .andExpect(jsonPath("$[0].reviewed", is(false)));

        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/reviews")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brandPromotionId\":" + promoId + ",\"overallRating\":5,\"reviewComment\":\"Great reel!\",\"wouldHireAgain\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collaborationType", is("BRAND_PROMOTION")))
                .andExpect(jsonPath("$.collaborationTitle", is("Winter Serum Reel")));

        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/past-collaborators").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reviewed", is(true)))
                .andExpect(jsonPath("$[0].averageRating", is(5.0)));

        // 8. Brand Promotion Invoices & Analytics reflect the completed/paid promotion
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/invoices").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].invoiceNumber", containsString("INV-BP-")))
                .andExpect(jsonPath("$[0].razorpayPaymentId", is("pay_test_123")))
                .andExpect(jsonPath("$[0].status", is("PAID")));

        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/promotions/analytics").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpend", is(15000)))
                .andExpect(jsonPath("$.totalPromotions", is(1)))
                .andExpect(jsonPath("$.activeCreators", is(1)))
                .andExpect(jsonPath("$.items", hasSize(1)));
    }
}
