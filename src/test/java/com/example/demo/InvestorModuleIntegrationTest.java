package com.example.demo;

import com.example.demo.model.InvestorProfile;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.InvestorProfileRepository;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.service.SubscriptionService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class InvestorModuleIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private CastingProjectRepository castingProjectRepository;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private InvestorProfileRepository investorProfileRepository;

    @Autowired
    private UserSubscriptionRepository userSubscriptionRepository;

    private void ensureSubscribed(UserAccount u) {
        if (subscriptionService.ensureActiveOrDefaultFree(u) != null) return;
        SubscriptionPlan plan = subscriptionPlanRepository
                .findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(u.getRole())
                .stream().findFirst()
                .orElseGet(() -> subscriptionPlanRepository.findAll().stream().findFirst().orElseGet(() -> {
                    SubscriptionPlan np = new SubscriptionPlan();
                    np.setDashboardRole(u.getRole());
                    np.setTier("STANDARD");
                    np.setPlanName("Test Plan");
                    np.setMonthlyPrice(BigDecimal.ZERO);
                    np.setAnnualPrice(BigDecimal.ZERO);
                    return subscriptionPlanRepository.save(np);
                }));
        UserSubscription sub = new UserSubscription();
        sub.setUser(u);
        sub.setPlan(plan);
        sub.setBillingCycle("MONTHLY");
        sub.setStatus("ACTIVE");
        sub.setStartDate(LocalDate.now());
        sub.setEndDate(LocalDate.now().plusDays(30));
        sub.setAmountPaid(BigDecimal.ZERO);
        sub.setTaxAmount(BigDecimal.ZERO);
        sub.setTotalPaid(BigDecimal.ZERO);
        sub.setPaymentReference("TEST_SUB");
        sub.setInvoiceNumber("TEST-SUB-" + u.getId());
        sub.setCreatedAt(LocalDateTime.now());
        userSubscriptionRepository.save(sub);
    }

    @Test
    void fullInvestorAndCastingIntegrationWorkflowAndUserDashboardPersistence() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Unauthenticated guards
        mockMvc.perform(get("/api/investor/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dashboard/investments/investors")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/dashboard/overview")).andExpect(status().isUnauthorized());

        // 2. Register and log in Investor
        String invEmail = "inv-" + suffix + "@example.org";
        MockMultipartFile doc = new MockMultipartFile("documentFile", "kyc.pdf", "application/pdf", "PDF".getBytes());
        mockMvc.perform(multipart("/api/auth/investors/register")
                        .file(doc)
                        .param("fullName", "Vikramaditya Rao " + suffix)
                        .param("email", invEmail)
                        .param("password", "Secret123!")
                        .param("firmName", "Deccan Film Capital " + suffix)
                        .param("minTicketSize", "500000")
                        .param("maxTicketSize", "5000000")
                        .param("preferredGenres", "Thriller, Feature Film")
                        .param("investmentModel", "Co-Production")
                        .param("bio", "Backing regional & Hindi theatrical + OTT slate.")
                        .param("city", "Bengaluru")
                        .param("documentType", "PAN / Entity Registration")
                        .param("documentNumber", "INV-" + suffix))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("INVESTOR"));

        UserAccount investorAccount = userAccountRepository.findByEmailAndRole(invEmail, UserRole.INVESTOR).orElseThrow();
        investorAccount.setVerificationStatus(com.example.demo.model.VerificationStatus.APPROVED);
        userAccountRepository.save(investorAccount);

        MvcResult invLogin = mockMvc.perform(post("/api/auth/investors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + invEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirectUrl").value("/dashboards/investor.html"))
                .andReturn();
        MockHttpSession invSession = (MockHttpSession) invLogin.getRequest().getSession(false);
        assertNotNull(invSession);

        // Update Investor profile
        mockMvc.perform(put("/api/investor/profile")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investorName\":\"Vikramaditya Rao\",\"firmName\":\"Deccan Film Capital " + suffix + "\",\"minTicketSize\":400000,\"maxTicketSize\":6000000,\"preferredGenres\":[\"Thriller\",\"Drama\"],\"investmentModel\":\"Equity\",\"bio\":\"Updated bio\",\"city\":\"Bengaluru\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.investmentModel").value("Equity"))
                .andExpect(jsonPath("$.verified").value(true));

        // Admin approves Investor KYC -> verified badge becomes true
        UserAccount admin = new UserAccount("Super Admin " + suffix, "adm-inv-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(admin);

        MvcResult admLogin = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + admin.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession admSession = (MockHttpSession) admLogin.getRequest().getSession(false);
        mockMvc.perform(post("/api/admin/verifications/" + investorAccount.getId() + "/approve").session(admSession))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/investor/profile").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        // 3. Approved Casting Studio with active subscription posts an Open-for-Investment project
        String castEmail = "cast-inv-" + suffix + "@example.org";
        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Studio Head " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Kaveri Pictures " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail(castEmail);
        studio.setContactNumber("+91 9845000001");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Indiranagar");
        studio.setCity("Bengaluru");
        studio.setState("Karnataka");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature productions");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio.setActivePassName("Subscription Pass");
        studio = castingCompanyRepository.save(studio);

        MvcResult castLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + castEmail + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession castSession = (MockHttpSession) castLogin.getRequest().getSession(false);
        assertNotNull(castSession);

        MvcResult postProj = mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(castSession)
                        .param("projectTitle", "Bengaluru Nocturne " + suffix)
                        .param("projectType", "Thriller")
                        .param("productionHouseName", studio.getCompanyName())
                        .param("castingCompanyName", studio.getCompanyName())
                        .param("projectDetails", "Neo-noir thriller shooting across Bengaluru.")
                        .param("projectLanguage", "Kannada")
                        .param("projectStage", "Pre-production")
                        .param("targetCategory", "Actor")
                        .param("requiresExternalInvestment", "true")
                        .param("openForInvestment", "true")
                        .param("fundingGoal", "5000000")
                        .param("equityOrRevShareTerms", "18% Equity + Streaming Rev Share")
                        .param("productionStage", "Pre-production")
                        .param("expectedTimeline", "Q1 2027")
                        .param("logline", "One night in Bengaluru unlocks a generational conspiracy."))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.openForInvestment").value(false))
                .andExpect(jsonPath("$.fundingGoal").value(5000000))
                .andReturn();
        Long projectId = objectMapper.readTree(postProj.getResponse().getContentAsString()).get("id").asLong();

        // Must NOT auto-appear in Investor Marketplace prior to FundraisingRequest + Admin approval
        mockMvc.perform(get("/api/investor/marketplace").session(invSession).param("genre", "Thriller"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + projectId + ")]").isEmpty());

        // Casting submits Section 42 Certificates + Fundraising Request -> Admin approves BOTH -> Project becomes live in Investor Marketplace
        MvcResult cppRes = mockMvc.perform(post("/api/dashboard/investments/pitch-profile")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId
                                + ",\"incorporationCertificateUrl\":\"https://docs.example.org/incorp-" + suffix + ".pdf\""
                                + ",\"registeredValuerReportUrl\":\"https://docs.example.org/valuer-" + suffix + ".pdf\""
                                + ",\"boardResolutionUrl\":\"https://docs.example.org/board-" + suffix + ".pdf\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminApprovalStatus").value("PENDING_REVIEW"))
                .andReturn();
        Long pitchProfileId = objectMapper.readTree(cppRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult frRes = mockMvc.perform(post("/api/dashboard/investments/fundraising-requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"requiredInvestmentAmount\":5000000,\"investmentPurpose\":\"Production\",\"expectedReturns\":\"18% Equity\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andReturn();
        Long frId = objectMapper.readTree(frRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/fundraising-requests/" + frId + "/approve")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Approved after due diligence\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Direct pitch must still be blocked until Admin approves Section 42 Pitch Profile certificates!
        mockMvc.perform(post("/api/dashboard/investments/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"investorUserId\":" + investorAccount.getId()
                                + ",\"askAmount\":1500000,\"proposedTerms\":\"12% Equity\",\"pitchMessage\":\"Blocked before Sec 42.\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/admin/compliance/pitch-profiles/" + pitchProfileId + "/approve")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Section 42 certificates verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminApprovalStatus").value("APPROVED"));

        // Before taking a pass (FREE tier), Marketplace redacts project titles & blocks request responses (402)
        mockMvc.perform(get("/api/investor/marketplace").session(invSession).param("genre", "Thriller"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + projectId + ")].requiresPass").value(true))
                .andExpect(jsonPath("$[?(@.projectId==" + projectId + ")].projectTitle").value("Locked Project #" + projectId));

        // Casting Company browses registered Investors & sends direct InvestmentRequest
        mockMvc.perform(get("/api/dashboard/investments/investors").session(castSession).param("genre", "Thriller"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.investorUserId==" + investorAccount.getId() + ")].firmName")
                        .value("Deccan Film Capital " + suffix));

        MvcResult pitchRes = mockMvc.perform(post("/api/dashboard/investments/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"investorUserId\":" + investorAccount.getId()
                                + ",\"askAmount\":1500000,\"proposedTerms\":\"12% Equity\",\"pitchMessage\":\"Lead cast attached.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        Long requestId = objectMapper.readTree(pitchRes.getResponse().getContentAsString()).get("requestId").asLong();

        // FREE Investor cannot respond to request until taking a subscription pass -> 402
        mockMvc.perform(post("/api/investor/requests/" + requestId + "/respond")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\",\"note\":\"Blocked before pass\"}"))
                .andExpect(status().isPaymentRequired());

        // Investor takes PRO pass inside dashboard -> projects unredact & request actions succeed
        InvestorProfile invProfile = investorProfileRepository.findByUserAccountId(investorAccount.getId()).orElseThrow();
        invProfile.setSubscriptionTier("PRO");
        invProfile.setPlanExpiryDate(LocalDateTime.now().plusDays(30));
        investorProfileRepository.save(invProfile);

        mockMvc.perform(get("/api/investor/marketplace").session(invSession).param("genre", "Thriller"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + projectId + ")].projectTitle").value("Bengaluru Nocturne " + suffix));

        // 5. Investor accepts request -> Deal Room opened & outgoing status synced
        MvcResult accRes = mockMvc.perform(post("/api/investor/requests/" + requestId + "/respond")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\",\"note\":\"Strong logline, opening diligence.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.deal.dealStage").value("DUE_DILIGENCE"))
                .andReturn();
        Long dealId = objectMapper.readTree(accRes.getResponse().getContentAsString()).get("deal").get("dealId").asLong();

        mockMvc.perform(get("/api/dashboard/investments/requests").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACCEPTED"));

        // Shared Deal Room thread: Investor -> Casting Company -> Investor
        mockMvc.perform(post("/api/dashboard/investments/deals/" + dealId + "/messages")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageText\":\"Budget sheet uploaded for review.\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/investor/deals/" + dealId + "/messages").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // 6. Investor advances stage to COMMITTED (1,500,000 / 5,000,000 = 30%)
        mockMvc.perform(patch("/api/investor/deals/" + dealId + "/stage")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dealStage\":\"COMMITTED\",\"committedAmount\":1500000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dealStage").value("COMMITTED"))
                .andExpect(jsonPath("$.committedAmount").value(1500000));

        CastingProject updatedProj = castingProjectRepository.findById(projectId).orElseThrow();
        assertEquals(0, updatedProj.getAmountRaised().compareTo(new java.math.BigDecimal("1500000")));

        MvcResult invDash = mockMvc.perform(get("/api/investor/dashboard").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.directRequestsReceived").value(1))
                .andExpect(jsonPath("$.kpis.activeDeals").value(1))
                .andExpect(jsonPath("$.kpis.totalCommittedCapital").value(1500000))
                .andReturn();
        JsonNode dashJson = objectMapper.readTree(invDash.getResponse().getContentAsString());
        assertTrue(dashJson.get("notifications").size() >= 1);

        // 7. Audience User Dashboard loads real empty/DB state with zero hardcoded demo records
        String audienceEmail = "aud-" + suffix + "@example.org";
        mockMvc.perform(post("/api/auth/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Audience Member " + suffix + "\",\"email\":\"" + audienceEmail + "\",\"password\":\"Secret123!\",\"city\":\"Mumbai\"}"))
                .andExpect(status().isCreated());
        UserAccount audienceAcc = userAccountRepository.findByEmailAndRole(audienceEmail, UserRole.USER).orElseThrow();
        ensureSubscribed(audienceAcc);

        MvcResult usrLogin = mockMvc.perform(post("/api/auth/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + audienceEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession usrSession = (MockHttpSession) usrLogin.getRequest().getSession(false);

        mockMvc.perform(get("/api/users/dashboard/overview").session(usrSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.email").value(audienceEmail))
                .andExpect(jsonPath("$.bookings.length()").value(0));
    }
}
