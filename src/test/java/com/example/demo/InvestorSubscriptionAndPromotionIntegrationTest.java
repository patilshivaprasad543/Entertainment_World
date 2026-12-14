package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.RazorpayGatewayClient;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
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
import java.util.List;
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
class InvestorSubscriptionAndPromotionIntegrationTest {

    private static final String TEST_SECRET = "Ltg6uo9vI8TiFMVfj2cGm4I8";

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private InvestorProfileRepository investorProfileRepository;
    @Autowired private SubscriptionPlanRepository subscriptionPlanRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private CastingProjectRepository castingProjectRepository;
    @Autowired private CastingPitchProfileRepository pitchProfileRepository;
    @Autowired private PasswordService passwordService;

    @MockitoBean
    private RazorpayGatewayClient razorpayGatewayClient;

    private static String hmacHex(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private CastingProject createOpenProject(CastingCompany studio, String title) {
        CastingProject p = new CastingProject();
        p.setCompanyId(studio.getId());
        p.setProjectTitle(title);
        p.setProjectType("Thriller");
        p.setGenre("Thriller");
        p.setProductionHouseName(studio.getCompanyName());
        p.setCastingCompanyName(studio.getCompanyName());
        p.setProjectDetails("Confidential synopsis & financial breakdown");
        p.setLogline("Public summary logline for " + title);
        p.setProjectLanguage("Hindi");
        p.setProductionStage("Pre-production");
        p.setProjectStage("Pre-production");
        p.setTargetCategory("Actor");
        p.setRequiresExternalInvestment(true);
        p.setOpenForInvestment(true);
        p.setFundraisingApprovalStatus("APPROVED");
        p.setInvestmentVisibility("PUBLIC");
        p.setTotalEstimatedBudget(new BigDecimal("10000000"));
        p.setFundingGoal(new BigDecimal("4000000"));
        p.setRequiredInvestmentAmount(new BigDecimal("4000000"));
        p.setExpectedReturns("22% IRR + Streaming Rev Share");
        p.setEquityOrRevShareTerms("22% Equity");
        p.setPitchDeckUrl("https://example.org/decks/" + title.replaceAll("\\s+", "_") + ".pdf");
        return castingProjectRepository.save(p);
    }

    @Test
    void subscriptionQuotaUpgradeNdaTranchesPriorityAndBrandPromotionWorkEndToEnd() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        when(razorpayGatewayClient.createOrder(anyString(), anyString(), anyLong(), anyString(), anyString(), anyMap()))
                .thenAnswer(inv -> {
                    long paise = inv.getArgument(2);
                    String oid = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
                    return new RazorpayGatewayClient.RazorpayOrderResult(oid, paise, inv.getArgument(3), inv.getArgument(4), "created");
                });

        // 1. Verify seeded 3-tier Investor plans (FREE=0/limit 3, PRO=3999, ENTERPRISE=14999)
        List<SubscriptionPlan> plans = subscriptionPlanRepository.findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(UserRole.INVESTOR);
        assertEquals(3, plans.size());
        assertEquals(0, plans.get(0).getMonthlyPrice().intValue());
        assertEquals(3, plans.get(0).getUsageLimit());
        assertEquals(3999, plans.get(1).getMonthlyPrice().intValue());
        assertEquals(14999, plans.get(2).getMonthlyPrice().intValue());

        // 2. Register + login FREE Investor (initially unapproved KYC to confirm Razorpay PRO sets isVerified=true)
        String invEmail = "inv-tier-" + suffix + "@example.org";
        UserAccount investor = new UserAccount("Aarav Mehta " + suffix, invEmail, "Secret123!", UserRole.INVESTOR);
        investor = userAccountRepository.save(investor);

        MvcResult invLogin = mockMvc.perform(post("/api/auth/investors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + invEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession invSession = (MockHttpSession) invLogin.getRequest().getSession(false);

        // Approved studio + 4 open projects
        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Studio Rep " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Nakshatra Studios " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail("cast-tier-" + suffix + "@example.org");
        studio.setContactNumber("+91 9845098450");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Mumbai");
        studio.setCity("Mumbai");
        studio.setState("Maharashtra");
        studio.setCountry("India");
        studio.setCompanyDescription("Film production studio");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio = castingCompanyRepository.save(studio);

        MvcResult castLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + studio.getCompanyEmail() + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession castSession = (MockHttpSession) castLogin.getRequest().getSession(false);

        CastingProject p1 = createOpenProject(studio, "Project One " + suffix);
        CastingProject p2 = createOpenProject(studio, "Project Two " + suffix);
        CastingProject p3 = createOpenProject(studio, "Project Three " + suffix);
        CastingProject p4 = createOpenProject(studio, "Project Four " + suffix);

        // Seed Admin-approved Section 42 Pitch Profile for the studio (required alongside project fundraising approval)
        CastingPitchProfile approvedPitchProfile = new CastingPitchProfile();
        approvedPitchProfile.setCastingCompanyId(studio.getId());
        approvedPitchProfile.setProjectId(p1.getId());
        approvedPitchProfile.setFinancialYear(com.example.demo.service.FundraisingComplianceService.currentFinancialYear());
        approvedPitchProfile.setIncorporationCertificateUrl("https://docs.example.org/incorp-" + suffix + ".pdf");
        approvedPitchProfile.setRegisteredValuerReportUrl("https://docs.example.org/valuer-" + suffix + ".pdf");
        approvedPitchProfile.setBoardResolutionUrl("https://docs.example.org/board-" + suffix + ".pdf");
        approvedPitchProfile.setAdminApprovalStatus("APPROVED");
        approvedPitchProfile.setMaxOffereesAllowed(200);
        approvedPitchProfile.setCurrentOffereesCount(0);
        approvedPitchProfile.setOffereeUserIdsJson("[]");
        pitchProfileRepository.save(approvedPitchProfile);

        // Marketplace redacts NDA pitch deck & financials for FREE user
        mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + p1.getId() + ")].pitchDeckUrl").value(""))
                .andExpect(jsonPath("$[?(@.projectId==" + p1.getId() + ")].financialsUnlocked").value(false));

        // 3. FREE quota allows 3 outgoing funding requests, blocks the 4th with 402
        mockMvc.perform(post("/api/investor/marketplace/" + p1.getId() + "/express-interest").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\":\"Req 1\"}")).andExpect(status().isOk());
        mockMvc.perform(post("/api/investor/marketplace/" + p2.getId() + "/express-interest").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\":\"Req 2\"}")).andExpect(status().isOk());
        mockMvc.perform(post("/api/investor/marketplace/" + p3.getId() + "/express-interest").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\":\"Req 3\"}")).andExpect(status().isOk());
        mockMvc.perform(post("/api/investor/marketplace/" + p4.getId() + "/express-interest").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\":\"Req 4 blocked\"}"))
                .andExpect(status().isPaymentRequired());

        // Direct messaging & NDA signing also blocked for FREE user
        mockMvc.perform(post("/api/investor/projects/" + p1.getId() + "/sign-nda").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accepted\":true}"))
                .andExpect(status().isPaymentRequired());

        // 4. Upgrade FREE -> PRO via Razorpay Checkout (authoritative ₹3,999)
        MvcResult proOrder = mockMvc.perform(post("/api/payments/create-order").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"INVESTOR_SUBSCRIPTION\",\"subscriptionTier\":\"PRO\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(3999.0))
                .andReturn();
        String proOrderId = objectMapper.readTree(proOrder.getResponse().getContentAsString()).get("orderId").asString();
        String proPayId = "pay_pro_" + suffix;
        mockMvc.perform(post("/api/payments/verify").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + proOrderId + "\",\"razorpay_payment_id\":\"" + proPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(proOrderId + "|" + proPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.subscriptionTier").value("PRO"))
                .andExpect(jsonPath("$.fulfillmentResult.isVerified").value(true));

        InvestorProfile updatedProf = investorProfileRepository.findByUserAccountId(investor.getId()).orElseThrow();
        assertEquals("PRO", updatedProf.getSubscriptionTier());
        assertEquals(proOrderId, updatedProf.getRazorpayOrderId());
        assertEquals(proPayId, updatedProf.getRazorpayPaymentId());
        assertNotNull(updatedProf.getPlanExpiryDate());
        assertTrue(updatedProf.isVerified());

        // 4th request now succeeds with HIGH priority & NDA signing reveals Pitch Deck + ROI filter works
        MvcResult p4DealRes = mockMvc.perform(post("/api/investor/marketplace/" + p4.getId() + "/express-interest").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\":\"PRO Priority Request\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priorityLevel").value("HIGH"))
                .andReturn();
        Long dealId = objectMapper.readTree(p4DealRes.getResponse().getContentAsString()).get("dealId").asLong();

        mockMvc.perform(post("/api/investor/projects/" + p4.getId() + "/sign-nda").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accepted\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ndaSigned").value(true))
                .andExpect(jsonPath("$.project.financialsUnlocked").value(true))
                .andExpect(jsonPath("$.project.totalEstimatedBudget").value(10000000));

        // Non-Enterprise blocked from Tranches & Team
        mockMvc.perform(patch("/api/investor/deals/" + dealId + "/tranches").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"trancheId\":\"TR-2\",\"status\":\"RELEASED\"}"))
                .andExpect(status().isPaymentRequired());

        // 5. Upgrade PRO -> ENTERPRISE via Razorpay (authoritative ₹14,999)
        MvcResult entOrder = mockMvc.perform(post("/api/payments/create-order").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"INVESTOR_SUBSCRIPTION\",\"subscriptionTier\":\"ENTERPRISE\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(14999.0))
                .andReturn();
        String entOrderId = objectMapper.readTree(entOrder.getResponse().getContentAsString()).get("orderId").asString();
        String entPayId = "pay_ent_" + suffix;
        mockMvc.perform(post("/api/payments/verify").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + entOrderId + "\",\"razorpay_payment_id\":\"" + entPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(entOrderId + "|" + entPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentResult.subscriptionTier").value("ENTERPRISE"));

        // ENTERPRISE unlocks Tranche Tracker, Team Access, and ROI Analytics
        mockMvc.perform(patch("/api/investor/deals/" + dealId + "/stage").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dealStage\":\"FUNDED\",\"committedAmount\":2000000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dealStage").value("FUNDED"));

        mockMvc.perform(patch("/api/investor/deals/" + dealId + "/tranches").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"trancheId\":\"TR-2\",\"status\":\"RELEASED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/investor/team").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Priya Nair\",\"email\":\"priya-" + suffix + "@capital.in\",\"role\":\"Partner\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/investor/dashboard").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscription.subscriptionTier").value("ENTERPRISE"))
                .andExpect(jsonPath("$.analytics.unlocked").value(true));

        // Casting Company requests list puts PRO/HIGH priority request at top before FREE/NORMAL requests & can accept/respond directly
        MvcResult castReqs = mockMvc.perform(get("/api/dashboard/investments/requests").session(castSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode reqList = objectMapper.readTree(castReqs.getResponse().getContentAsString());
        assertEquals("HIGH", reqList.get(0).get("priorityLevel").asString());
        long incomingReqId = reqList.get(0).get("requestId").asLong();
        mockMvc.perform(post("/api/dashboard/investments/requests/" + incomingReqId + "/respond").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\",\"note\":\"Proceeding with diligence\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request.status").value("ACCEPTED"));

        // 6. Brand Promotion / Spotlight Boost for Casting Project (7D ₹1,499) + Investor (30D ₹4,999)
        MvcResult projPromoOrder = mockMvc.perform(post("/api/payments/create-order").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"BRAND_PROMOTION\",\"targetType\":\"CASTING_PROJECT\",\"projectId\":" + p2.getId() + ",\"packageCode\":\"SPOTLIGHT_7D\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(1499.0))
                .andReturn();
        String pPromoOid = objectMapper.readTree(projPromoOrder.getResponse().getContentAsString()).get("orderId").asString();
        String pPromoPid = "pay_promo_proj_" + suffix;
        mockMvc.perform(post("/api/payments/verify").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + pPromoOid + "\",\"razorpay_payment_id\":\"" + pPromoPid
                                + "\",\"razorpay_signature\":\"" + hmacHex(pPromoOid + "|" + pPromoPid, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentResult.isPromoted").value(true));

        // Promoted project floats to top of marketplace!
        MvcResult mpSorted = mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode mpJson = objectMapper.readTree(mpSorted.getResponse().getContentAsString());
        assertEquals(p2.getId().longValue(), mpJson.get(0).get("projectId").asLong());
        assertTrue(mpJson.get(0).get("isPromoted").asBoolean());

        // Investor 30-Day Brand Promotion (₹4,999) floats investor to top of Casting Company directory
        MvcResult invPromoOrder = mockMvc.perform(post("/api/payments/create-order").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"BRAND_PROMOTION\",\"targetType\":\"INVESTOR\",\"packageCode\":\"PROMO_30D\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(4999.0))
                .andReturn();
        String iPromoOid = objectMapper.readTree(invPromoOrder.getResponse().getContentAsString()).get("orderId").asString();
        String iPromoPid = "pay_promo_inv_" + suffix;
        mockMvc.perform(post("/api/payments/verify").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + iPromoOid + "\",\"razorpay_payment_id\":\"" + iPromoPid
                                + "\",\"razorpay_signature\":\"" + hmacHex(iPromoOid + "|" + iPromoPid, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentResult.isPromoted").value(true));

        MvcResult dirRes = mockMvc.perform(get("/api/dashboard/investments/investors").session(castSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dirJson = objectMapper.readTree(dirRes.getResponse().getContentAsString());
        assertEquals(investor.getId().longValue(), dirJson.get(0).get("investorUserId").asLong());
        assertTrue(dirJson.get(0).get("isPromoted").asBoolean());

        // 7. Fundraising Request submission works even when project starts with requiresExternalInvestment=false & Admin queue receives it with requestCode + castingCompanyName
        CastingProject draftProj = new CastingProject();
        draftProj.setCompanyId(studio.getId());
        draftProj.setProjectTitle("Unflagged Project " + suffix);
        draftProj.setProjectType("Drama");
        draftProj.setProductionHouseName(studio.getCompanyName());
        draftProj.setCastingCompanyName(studio.getCompanyName());
        draftProj.setProjectDetails("Drama project");
        draftProj.setProjectLanguage("Hindi");
        draftProj.setProjectStage("Pre-production");
        draftProj.setTargetCategory("Actor");
        draftProj.setRequiresExternalInvestment(false);
        draftProj = castingProjectRepository.save(draftProj);

        MvcResult frSubmitRes = mockMvc.perform(post("/api/dashboard/investments/fundraising-requests").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + draftProj.getId()
                                + ",\"totalProjectBudget\":100000000,\"alreadyRaisedAmount\":10000,\"requiredInvestmentAmount\":50000000,"
                                + "\"investmentPurpose\":\"land\",\"fundingDeadline\":\"2026-12-11\",\"expectedReturns\":\"15%\","
                                + "\"pitchDeckUrl\":\"https://example.org/unflagged-deck.pdf\",\"investmentProposal\":\"15%equity\","
                                + "\"targetInvestorUserId\":" + investor.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.castingCompanyName").value(studio.getCompanyName()))
                .andExpect(jsonPath("$.pitchDeckUrl").value("https://example.org/unflagged-deck.pdf"))
                .andExpect(jsonPath("$.targetInvestorUserId").value(investor.getId()))
                .andExpect(jsonPath("$.requestCode").isNotEmpty())
                .andReturn();
        Long newFrId = objectMapper.readTree(frSubmitRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/dashboard/investments/projects/" + draftProj.getId() + "/budget-breakdown").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectTitle").value("Unflagged Project " + suffix))
                .andExpect(jsonPath("$.totalEstimatedBudget").value(100000000));

        UserAccount adminUser = new UserAccount("Admin " + suffix, "adm-fr-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        adminUser.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(adminUser);
        MvcResult admLogin = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + adminUser.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession admSession = (MockHttpSession) admLogin.getRequest().getSession(false);

        mockMvc.perform(get("/api/admin/fundraising-requests").session(admSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + newFrId + ")].requestCode").isNotEmpty())
                .andExpect(jsonPath("$[?(@.id==" + newFrId + ")].castingCompanyName").value(studio.getCompanyName()));

        // Direct investor pitch MUST be blocked (409 Conflict) while fundraising approval is PENDING_APPROVAL
        mockMvc.perform(post("/api/dashboard/investments/requests").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + draftProj.getId()
                                + ",\"investorUserId\":" + investor.getId()
                                + ",\"askAmount\":50000000"
                                + ",\"proposedTerms\":\"15% Equity\""
                                + ",\"pitchMessage\":\"Trying to pitch before admin approval\"}"))
                .andExpect(status().isConflict());

        // Approve the fundraising request as Admin -> project is published AND target investor automatically receives pitch
        mockMvc.perform(post("/api/admin/fundraising-requests/" + newFrId + "/approve").session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Approved for investor outreach\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(get("/api/investor/requests").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + draftProj.getId() + ")].pitchMessage").value("15%equity"));

        mockMvc.perform(post("/api/dashboard/investments/requests").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + draftProj.getId()
                                + ",\"investorUserId\":" + investor.getId()
                                + ",\"askAmount\":50000000"
                                + ",\"proposedTerms\":\"15% Equity\""
                                + ",\"pitchMessage\":\"Pitching after admin approval\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectId").value(draftProj.getId()));

        // 8. Term Sheet & E-Sign, Milestone Proof -> Razorpay Tranche Release, Syndicate Progress, Readiness, & ROI Payout Ledger
        mockMvc.perform(post("/api/dashboard/investments/deals/" + dealId + "/term-sheet").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termSheetTitle\":\"Senior Co-Production Term Sheet\",\"equityOrSharePercent\":15,\"recoupmentPriority\":\"1st Priority OTT Recoupment\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.termSheetStatus").value("SENT"));

        mockMvc.perform(post("/api/investor/deals/" + dealId + "/sign-term-sheet").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true,\"signatureName\":\"Rohan Kapoor\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.termSheetStatus").value("SIGNED"))
                .andExpect(jsonPath("$.termSheetSignedBy").value("Rohan Kapoor"));

        mockMvc.perform(post("/api/dashboard/investments/deals/" + dealId + "/tranches/TR-3/submit-proof").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proofTitle\":\"DI & Master Screener\",\"proofUrl\":\"https://example.org/master-cut.mp4\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tranches[2].status").value("PROOF_SUBMITTED"))
                .andExpect(jsonPath("$.tranches[2].proofTitle").value("DI & Master Screener"));

        MvcResult trOrder = mockMvc.perform(post("/api/payments/create-order").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"MOVIE_TRANCHE_RELEASE\",\"dealId\":" + dealId + ",\"trancheId\":\"TR-3\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(500000.0))
                .andReturn();
        String trOrderId = objectMapper.readTree(trOrder.getResponse().getContentAsString()).get("orderId").asString();
        String trPayId = "pay_tr_" + suffix;
        mockMvc.perform(post("/api/payments/verify").session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + trOrderId + "\",\"razorpay_payment_id\":\"" + trPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(trOrderId + "|" + trPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.tranches[2].status").value("RELEASED"))
                .andExpect(jsonPath("$.fulfillmentResult.tranches[2].razorpayPaymentId").value(trPayId));

        mockMvc.perform(post("/api/dashboard/investments/deals/" + dealId + "/payouts").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"revenueSource\":\"OTT_STREAMING\",\"grossCollectionInr\":2000000,\"investorPayoutInr\":400000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dealActualReturnedAmount").value(400000.0));

        mockMvc.perform(get("/api/investor/dashboard").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analytics.totalRealizedPayouts").value(400000.0))
                .andExpect(jsonPath("$.analytics.realizedRoiPercent").value(20.0))
                .andExpect(jsonPath("$.payouts.length()").value(1))
                .andExpect(jsonPath("$.marketplace[?(@.projectId==" + p4.getId() + ")].coInvestorsCount").value(1))
                .andExpect(jsonPath("$.marketplace[?(@.projectId==" + p4.getId() + ")].readiness.readinessLabel").isNotEmpty());
    }
}
