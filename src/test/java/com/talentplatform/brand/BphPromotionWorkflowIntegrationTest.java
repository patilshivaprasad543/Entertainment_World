package com.talentplatform.brand;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.ProductionHouseRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class BphPromotionWorkflowIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private ProductionHouseRepository phRepo;
    @Autowired private ObjectMapper objectMapper;

    private MockHttpSession sessionFor(UserAccount user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthService.SESSION_USER_ID, user.getId());
        session.setAttribute(SessionAuthService.SESSION_USER_ROLE, user.getRole().name());
        session.setAttribute(SessionAuthService.SESSION_ROLE_PREFIX + user.getRole().name(), user.getId());
        return session;
    }

    private UserAccount createUser(String name, String email, UserRole role) {
        UserAccount u = new UserAccount(name, email, "Pass@123", role);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        return userRepo.save(u);
    }

    private BrandProfile createBrand(UserAccount user, String name) {
        BrandProfile b = new BrandProfile();
        b.setAccountEmail(user.getEmail());
        b.setBrandName(name);
        b.setCompanyType("Private Limited");
        b.setIndustryCategory("Beauty");
        b.setPlanType(PlanType.PRO_3999);
        b.setSubscriptionSelected(true);
        b.setProfileComplete(true);
        return brandRepo.save(b);
    }

    private ProductionHouse createPh(UserAccount user, String name) {
        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(user);
        ph.setCompanyName(name);
        ph.setCompanyType("Private Limited");
        ph.setRegisteredOfficeAddress("123 Studio Road");
        ph.setCity("Mumbai");
        ph.setState("Maharashtra");
        ph.setOfficialEmail(user.getEmail());
        ph.setPhoneNumber("9876543210");
        ph.setContactPersonName("Studio Lead");
        ph.setContactPersonDesignation("Producer");
        ph.setContactPersonMobile("9876543210");
        ph.setContactPersonEmail(user.getEmail());
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph.setVerificationStatus("APPROVED");
        ph.setVerifiedBadge(true);
        return phRepo.save(ph);
    }

    @Test
    void fullBrandInitiatedWorkflowWithRequiredAgreementAndPortfolio() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        String suffix = String.valueOf(System.nanoTime());

        UserAccount brandUser = createUser("Glow Owner", "bph-brand-" + suffix + "@test.com", UserRole.BRAND);
        BrandProfile brand = createBrand(brandUser, "GlowCo");
        MockHttpSession brandSession = sessionFor(brandUser);

        UserAccount phUser = createUser("Cine Owner", "bph-ph-" + suffix + "@test.com", UserRole.PRODUCTION_HOUSE);
        ProductionHouse ph = createPh(phUser, "CineCraft Studios");
        MockHttpSession phSession = sessionFor(phUser);

        java.util.Map<String, Object> reqBody = new java.util.LinkedHashMap<>();
        reqBody.put("productName", "GlowSerum Vitamin C");
        reqBody.put("brandName", "GlowCo");
        reqBody.put("keyMessage", "Radiant skin in 14 days");
        reqBody.put("targetAudience", "Urban women 20-35");
        reqBody.put("platforms", List.of("Instagram", "YouTube"));
        reqBody.put("deliverables", List.of("Video Ad", "Reel"));
        reqBody.put("budgetMin", 50000);
        reqBody.put("budgetMax", 150000);
        reqBody.put("deadline", LocalDate.now().plusDays(20).toString());
        reqBody.put("city", "Mumbai");
        reqBody.put("publish", true);

        // 1. Brand creates and publishes Promotion Request
        MvcResult createRes = mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/requests")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andReturn();
        long reqId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Production House submits Proposal
        MvcResult propRes = mvc.perform(post("/api/production-house/bph/requests/" + reqId + "/proposals")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conceptDescription", "Bright morning routine film + 2 reels",
                                "quotation", 100000,
                                "timeline", "3 weeks",
                                "teamDetails", "Director, DoP, Editor",
                                "revisionsIncluded", 2
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long propId = objectMapper.readTree(propRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Brand accepts proposal -> auto-generates agreement v1 + 3 milestones
        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/proposals/" + propId + "/ACCEPT")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agreement.version").value(1))
                .andExpect(jsonPath("$.agreement.status").value("PENDING_ACCEPTANCE"));

        // 4. Advance payment MUST be blocked before both parties accept the agreement
        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/requests/" + reqId + "/advance/pay")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        // 5. Both parties accept agreement -> status transitions to AGREEMENT_SIGNED
        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/requests/" + reqId + "/agreement/accept")
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIALLY_ACCEPTED"));

        mvc.perform(post("/api/production-house/bph/requests/" + reqId + "/agreement/accept")
                        .session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SIGNED"))
                .andExpect(jsonPath("$.requestStatus").value("AGREEMENT_SIGNED"));

        // 6. Brand pays advance -> ADVANCE_PAID, PH starts production -> IN_PRODUCTION
        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/requests/" + reqId + "/advance/pay")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"));

        mvc.perform(post("/api/production-house/bph/requests/" + reqId + "/start-production")
                        .session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PRODUCTION"));

        // 7. Fetch milestones and complete draft + final delivery approvals
        MvcResult detRes = mvc.perform(get("/api/v1/brand/" + brand.getId() + "/bph/requests/" + reqId)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode milestones = objectMapper.readTree(detRes.getResponse().getContentAsString()).get("milestones");
        assertEquals(3, milestones.size());
        long ms2 = milestones.get(1).get("id").asLong();
        long ms3 = milestones.get(2).get("id").asLong();

        mvc.perform(post("/api/production-house/bph/milestones/" + ms2 + "/upload")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("fileUrl", "https://example.com/draft1.mp4", "isFinal", false))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/milestones/" + ms2 + "/REQUEST_CHANGES")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("feedback", "Make intro faster"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHANGES_REQUESTED"));

        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/milestones/" + ms2 + "/APPROVE")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"));

        mvc.perform(post("/api/production-house/bph/milestones/" + ms3 + "/upload")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("fileUrl", "https://example.com/final.mp4", "isFinal", true))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/milestones/" + ms3 + "/APPROVE")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"));

        // 8. Verify request COMPLETED and saved to PH portfolio
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/bph/requests/" + reqId)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mvc.perform(get("/api/production-house/bph/portfolio").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productName").value("GlowSerum Vitamin C"));
    }

    @Test
    void productionHousePitchConvertsIntoSamePromotionRequestFlow() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        String suffix = String.valueOf(System.nanoTime());

        UserAccount brandUser = createUser("Apex Owner", "bph-pitch-b-" + suffix + "@test.com", UserRole.BRAND);
        BrandProfile brand = createBrand(brandUser, "Apex Beverages");
        MockHttpSession brandSession = sessionFor(brandUser);

        UserAccount phUser = createUser("Frame Owner", "bph-pitch-p-" + suffix + "@test.com", UserRole.PRODUCTION_HOUSE);
        createPh(phUser, "FrameWorks Media");
        MockHttpSession phSession = sessionFor(phUser);

        // PH sends pitch
        MvcResult pitchRes = mvc.perform(post("/api/production-house/bph/pitches")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "brandId", brand.getId(),
                                "productName", "Apex Sparkling Citrus",
                                "conceptDescription", "High-energy rooftop product shoot",
                                "proposedBudget", 80000,
                                "platforms", List.of("Instagram"),
                                "deliverables", List.of("Reel", "Photoshoot"),
                                "city", "Bengaluru"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long pitchId = objectMapper.readTree(pitchRes.getResponse().getContentAsString()).get("id").asLong();

        // Brand accepts pitch -> converts to Promotion Request + auto-generated agreement
        MvcResult accRes = mvc.perform(post("/api/v1/brand/" + brand.getId() + "/bph/pitches/" + pitchId + "/ACCEPT")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andReturn();

        JsonNode accJson = objectMapper.readTree(accRes.getResponse().getContentAsString());
        long convertedReqId = accJson.get("convertedRequestId").asLong();
        assertTrue(convertedReqId > 0);
        assertEquals("IN_NEGOTIATION", accJson.get("request").get("status").asText());
        assertEquals("PRODUCTION_HOUSE", accJson.get("request").get("initiatedBy").asText());

        // Agreement exists for the converted request
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/bph/requests/" + convertedReqId)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agreementVersions[0].version").value(1));
    }
}
