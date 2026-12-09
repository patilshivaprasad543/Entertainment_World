package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.RazorpayGatewayClient;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@TestPropertySource(properties = {
        "razorpay.key.id=rzp_test_RILD5bEKRjyn3h",
        "razorpay.key.secret=Ltg6uo9vI8TiFMVfj2cGm4I8"
})
@Transactional
class MoviePromotionIntegrationTest {

    private static final String TEST_SECRET = "Ltg6uo9vI8TiFMVfj2cGm4I8";

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private TalentProfileRepository talentProfileRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private InfluencerPromotionRequestRepository promoRequestRepository;
    @Autowired private PasswordService passwordService;

    @MockitoBean
    private RazorpayGatewayClient razorpayGatewayClient;

    private static String hmacHex(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void fullMoviePromotionPipelineWithDirectoryFiltersRazorpayEscrowBoostAndReview() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        when(razorpayGatewayClient.createOrder(anyString(), anyString(), anyLong(), anyString(), anyString(), anyMap()))
                .thenAnswer(inv -> {
                    long paise = inv.getArgument(2);
                    String oid = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
                    return new RazorpayGatewayClient.RazorpayOrderResult(oid, paise, inv.getArgument(3), inv.getArgument(4), "created");
                });

        // 1. Casting Studio Setup & Login
        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Casting Head " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Prism Pictures " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail("cast-mp-" + suffix + "@example.org");
        studio.setContactNumber("+91 9845001122");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Indiranagar");
        studio.setCity("Bengaluru");
        studio.setState("Karnataka");
        studio.setCountry("India");
        studio.setCompanyDescription("Cinema studio");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        studio = castingCompanyRepository.save(studio);

        MvcResult castLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + studio.getCompanyEmail() + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession castSession = (MockHttpSession) castLogin.getRequest().getSession(false);

        // 2. Registered Influencer + TalentProfile Setup & Login
        String infEmail = "inf-mp-" + suffix + "@example.org";
        UserAccount influencer = new UserAccount("Riya Verma " + suffix, infEmail, "Secret123!", UserRole.INFLUENCER);
        influencer.setVerificationStatus(VerificationStatus.APPROVED);
        influencer = userAccountRepository.save(influencer);

        TalentProfile tp = new TalentProfile();
        tp.setAccountEmail(infEmail);
        tp.setFullName(influencer.getFullName());
        tp.setCategory("Influencer");
        tp.setSpecialty("Cinema & Trailer Reactions");
        tp.setCity("Mumbai");
        tp.setLanguages("Hindi, English");
        tp.setFollowerCount(65000L); // MICRO
        tp.setEngagementRate(new BigDecimal("5.8"));
        tp.setBaseRate(new BigDecimal("25000"));
        tp.setVerified(true);
        tp = talentProfileRepository.save(tp);

        MvcResult infLogin = mockMvc.perform(post("/api/auth/influencer/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + infEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession infSession = (MockHttpSession) infLogin.getRequest().getSession(false);

        // 3. Create Movie Promotion Campaign Brief
        MvcResult campRes = mockMvc.perform(post("/api/dashboard/movie-promotions/campaigns")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieTitle\":\"Midnight Signal " + suffix + "\",\"deliverableType\":\"Instagram Reel\",\"targetLanguage\":\"Hindi\",\"targetRegion\":\"Mumbai\",\"offerType\":\"FIXED_PAID\",\"budgetPerInfluencer\":25000,\"mandatoryHashtags\":\"#MidnightSignal\",\"talkingPoints\":\"React to teaser hook\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movieTitle").value("Midnight Signal " + suffix))
                .andReturn();
        Long campaignId = objectMapper.readTree(campRes.getResponse().getContentAsString()).get("id").asLong();

        // 4. Filter Influencer Directory (Niche + Follower Tier + Engagement + Language + Actor/Influencer role)
        String actEmail = "act-mp-" + suffix + "@example.org";
        UserAccount actorUser = new UserAccount("Actor Promo " + suffix, actEmail, "Secret123!", UserRole.ACTOR);
        actorUser.setVerificationStatus(VerificationStatus.APPROVED);
        actorUser = userAccountRepository.save(actorUser);
        TalentProfile actTp = new TalentProfile();
        actTp.setAccountEmail(actEmail);
        actTp.setFullName(actorUser.getFullName());
        actTp.setCategory("Actor");
        actTp.setSpecialty("Cinema");
        actTp.setCity("Mumbai");
        actTp.setLanguages("Hindi, English");
        actTp.setFollowerCount(65000L);
        actTp.setEngagementRate(new BigDecimal("5.5"));
        actTp.setVerified(true);
        talentProfileRepository.save(actTp);

        mockMvc.perform(get("/api/dashboard/movie-promotions/influencers")
                        .session(castSession)
                        .param("niche", "Cinema")
                        .param("followerTier", "MICRO")
                        .param("minEngagement", "4.0")
                        .param("language", "Hindi")
                        .param("professionalType", "INFLUENCER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.influencerId==" + influencer.getId() + ")].professionalType").value("INFLUENCER"))
                .andExpect(jsonPath("$[?(@.influencerId==" + actorUser.getId() + ")]").isEmpty());

        mockMvc.perform(get("/api/dashboard/movie-promotions/influencers")
                        .session(castSession)
                        .param("professionalType", "ACTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.influencerId==" + actorUser.getId() + ")].professionalType").value("ACTOR"))
                .andExpect(jsonPath("$[?(@.influencerId==" + influencer.getId() + ")]").isEmpty());

        // 5. Send Promotion Request -> Verify unpaid approval blocked (402)
        MvcResult reqRes = mockMvc.perform(post("/api/dashboard/movie-promotions/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"campaignId\":" + campaignId + ",\"influencerId\":" + influencer.getId() + ",\"offerAmount\":25000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUEST_SENT"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andReturn();
        Long reqId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dashboard/movie-promotions/requests/" + reqId + "/approve-release")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isPaymentRequired());

        // 6. Fund Escrow (₹25,000) & Urgent Boost (₹999) via Razorpay Checkout + HMAC Verify
        MvcResult escOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"MOVIE_PROMO_ESCROW\",\"requestId\":" + reqId + "}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(25000.0))
                .andReturn();
        String escOrderId = objectMapper.readTree(escOrder.getResponse().getContentAsString()).get("orderId").asString();
        String escPayId = "pay_mpe_" + suffix;
        mockMvc.perform(post("/api/payments/verify")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + escOrderId + "\",\"razorpay_payment_id\":\"" + escPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(escOrderId + "|" + escPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentResult.paymentStatus").value("ESCROW_FUNDED"));

        MvcResult boostOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"MOVIE_PROMO_BOOST\",\"requestId\":" + reqId + "}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(999.0))
                .andReturn();
        String boostOrderId = objectMapper.readTree(boostOrder.getResponse().getContentAsString()).get("orderId").asString();
        String boostPayId = "pay_mpb_" + suffix;
        mockMvc.perform(post("/api/payments/verify")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + boostOrderId + "\",\"razorpay_payment_id\":\"" + boostPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(boostOrderId + "|" + boostPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentResult.isBoosted").value(true));

        // 7. Influencer sees boosted request, accepts, submits draft, handles revision & final live link
        MvcResult infReqs = mockMvc.perform(get("/api/influencer/movie-promotions").session(infSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode infArr = objectMapper.readTree(infReqs.getResponse().getContentAsString());
        assertEquals(reqId.longValue(), infArr.get(0).get("id").asLong());
        assertTrue(infArr.get(0).get("isBoosted").asBoolean());

        mockMvc.perform(post("/api/influencer/movie-promotions/" + reqId + "/respond")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(post("/api/influencer/movie-promotions/" + reqId + "/submit-deliverable")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftUrl\":\"https://drive.google.com/draft-reel-" + suffix + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT_SUBMITTED"));

        mockMvc.perform(post("/api/dashboard/movie-promotions/requests/" + reqId + "/request-revision")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"revisionNotes\":\"Add release date slate at end\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHANGES_REQUESTED"));

        mockMvc.perform(post("/api/dashboard/movie-promotions/requests/" + reqId + "/approve-release")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"livePostUrl\":\"https://instagram.com/reel/final-" + suffix + "\",\"postReachViews\":125000,\"complete\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.paymentStatus").value("RELEASED"))
                .andExpect(jsonPath("$.postReachViews").value(125000));

        InfluencerPromotionRequest persisted = promoRequestRepository.findById(reqId).orElseThrow();
        assertEquals("RELEASED", persisted.getPaymentStatus());
        assertTrue(persisted.isBoosted());

        // 8. Create a fresh campaign and directly invite influencer without re-submitting campaign form fields
        MvcResult camp2Res = mockMvc.perform(post("/api/dashboard/movie-promotions/campaigns")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieTitle\":\"Direct Invite Film " + suffix + "\",\"deliverableType\":\"YouTube Short\",\"offerType\":\"FIXED_PAID\",\"budgetPerInfluencer\":18000,\"mandatoryHashtags\":\"#DirectInvite\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long camp2Id = objectMapper.readTree(camp2Res.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dashboard/movie-promotions/campaigns/" + camp2Id + "/invite")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targets\":[{\"influencerId\":" + influencer.getId() + "}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invitedCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(0))
                .andExpect(jsonPath("$.requests[0].movieTitle").value("Direct Invite Film " + suffix))
                .andExpect(jsonPath("$.requests[0].offerAmount").value(18000.0))
                .andExpect(jsonPath("$.requests[0].deliverables").value("YouTube Short"));

        // Re-inviting same influencer for the same campaign skips duplicates cleanly
        mockMvc.perform(post("/api/dashboard/movie-promotions/campaigns/" + camp2Id + "/invite")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targets\":[{\"influencerId\":" + influencer.getId() + "}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invitedCount").value(0))
                .andExpect(jsonPath("$.skippedCount").value(1));
    }
}
