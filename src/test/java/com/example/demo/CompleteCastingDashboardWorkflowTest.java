package com.example.demo;

import com.example.demo.model.CategoryVendorProfile;
import com.example.demo.model.InvestorProfile;
import com.example.demo.model.ProductionHouse;
import com.example.demo.model.ProductionProject;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.model.Venue;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.CategoryVendorProfileRepository;
import com.example.demo.repository.InvestorProfileRepository;
import com.example.demo.repository.ProductionHouseRepository;
import com.example.demo.repository.ProductionProjectRepository;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.repository.VenueRepository;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SubscriptionService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.PasswordService;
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
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class CompleteCastingDashboardWorkflowTest {

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private CastingCompanyRepository castingCompanyRepository;
    @Autowired
    private ArtistProfileRepository artistProfileRepository;
    @Autowired
    private CategoryVendorProfileRepository categoryVendorProfileRepository;
    @Autowired
    private VenueRepository venueRepository;
    @Autowired
    private PortalBridgeService portalBridgeService;
    @Autowired
    private SubscriptionService subscriptionService;
    @Autowired
    private InvestorProfileRepository investorProfileRepository;
    @Autowired
    private ProductionHouseRepository productionHouseRepository;
    @Autowired
    private ProductionProjectRepository productionProjectRepository;
    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;
    @Autowired
    private UserSubscriptionRepository userSubscriptionRepository;
    @Autowired
    private PasswordService passwordService;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void completeCastingDashboardConnectedWorkflow() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Seed Admin, Casting Studio, Artist, Event Manager, Vendor, and Investor
        UserAccount admin = new UserAccount("Admin " + suffix, "adm-cc-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        admin = userAccountRepository.save(admin);

        MockHttpSession admSession = loginJson(mockMvc, "/api/auth/admin/login", admin.getEmail());

        UserAccount castUser = new UserAccount("Director Studio " + suffix, "cast-cc-" + suffix + "@example.org", "Secret123!", UserRole.CASTING);
        castUser.setOrganizationName("Sahyadri Studios " + suffix);
        castUser.setVerificationStatus(VerificationStatus.APPROVED);
        castUser.setCity("Bengaluru");
        castUser = userAccountRepository.save(castUser);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Rohan Rao " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Sahyadri Studios " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail(castUser.getEmail());
        studio.setContactNumber("+91 9845001122");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("MG Road");
        studio.setCity("Bengaluru");
        studio.setState("Karnataka");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature films");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(60));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio.setActivePassName("Subscription Pass");
        studio.setFollowersCount(46); // Simulate stale static count; overview must use live UserFollow rows
        studio = castingCompanyRepository.save(studio);

        MockHttpSession castSession = loginCompany(mockMvc, castUser.getEmail());

        UserAccount artistUser = new UserAccount("Aarav Shetty " + suffix, "art-cc-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        artistUser.setProfessionalCategory("Actor");
        artistUser.setCity("Bengaluru");
        artistUser.setPhone("+91 9900011223");
        artistUser.setVerificationStatus(VerificationStatus.APPROVED);
        artistUser = userAccountRepository.save(artistUser);
        portalBridgeService.syncProfessionalProfiles(artistUser);
        ArtistProfile artistProfile = artistProfileRepository.findByEmailIgnoreCase(artistUser.getEmail()).orElseThrow();
        MockHttpSession artistSession = loginJson(mockMvc, "/api/auth/actors/login", artistUser.getEmail());

        // Live Followers verification: stale 46 is replaced with live 0, then 1 when followed, and listed in /api/dashboard/followers
        mockMvc.perform(get("/api/dashboard/overview").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.followersCount").value(0));

        mockMvc.perform(get("/api/dashboard/followers").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followersCount").value(0))
                .andExpect(jsonPath("$.followers").isEmpty());

        mockMvc.perform(post("/api/platform/follow/" + castUser.getId()).session(artistSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true))
                .andExpect(jsonPath("$.followersCount").value(1));

        mockMvc.perform(get("/api/dashboard/overview").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.followersCount").value(1));

        mockMvc.perform(get("/api/dashboard/followers").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followersCount").value(1))
                .andExpect(jsonPath("$.followers[0].userId").value(artistUser.getId()))
                .andExpect(jsonPath("$.followers[0].fullName").value(artistUser.getFullName()));

        mockMvc.perform(delete("/api/platform/follow/" + castUser.getId()).session(artistSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false))
                .andExpect(jsonPath("$.followersCount").value(0));

        UserAccount eventMgr = new UserAccount("Events Lead " + suffix, "evt-cc-" + suffix + "@example.org", "Secret123!", UserRole.EVENT_MANAGEMENT);
        eventMgr.setOrganizationName("Metro Shoot Events " + suffix);
        eventMgr.setCity("Bengaluru");
        eventMgr.setVerificationStatus(VerificationStatus.APPROVED);
        eventMgr = userAccountRepository.save(eventMgr);
        MockHttpSession evtSession = loginJson(mockMvc, "/api/auth/events/login", eventMgr.getEmail());

        UserAccount vendorOwner = new UserAccount("Camera House " + suffix, "ven-cc-" + suffix + "@example.org", "Secret123!", UserRole.VENDOR);
        vendorOwner.setOrganizationName("CineGrip Lights " + suffix);
        vendorOwner.setCity("Bengaluru");
        vendorOwner.setVerificationStatus(VerificationStatus.APPROVED);
        vendorOwner = userAccountRepository.save(vendorOwner);

        CategoryVendorProfile vp = new CategoryVendorProfile();
        vp.setUserAccount(vendorOwner);
        vp.setVendorCategory("Lighting & Equipment Rental");
        vp.setBusinessName("CineGrip Lights " + suffix);
        vp.setContactPerson("Camera House " + suffix);
        vp.setEmail(vendorOwner.getEmail());
        vp.setCity("Bengaluru");
        vp.setProfileVisible(true);
        categoryVendorProfileRepository.save(vp);

        UserAccount invUser = new UserAccount("Investor " + suffix, "inv-cc-" + suffix + "@example.org", "Secret123!", UserRole.INVESTOR);
        invUser.setOrganizationName("Kaveri Capital " + suffix);
        invUser.setVerificationStatus(VerificationStatus.APPROVED);
        invUser = userAccountRepository.save(invUser);
        MockHttpSession invSession = loginJson(mockMvc, "/api/auth/investors/login", invUser.getEmail());
        InvestorProfile invProfile = investorProfileRepository.findByUserAccountId(invUser.getId()).orElseThrow();
        invProfile.setSubscriptionTier("PRO");
        invProfile.setPlanExpiryDate(LocalDateTime.now().plusDays(30));
        investorProfileRepository.save(invProfile);

        // 2A. Create Self-Funded Movie Project -> No investor listing & NOT_REQUIRED
        MvcResult selfRes = mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(castSession)
                        .param("projectTitle", "Monsoon Echoes " + suffix)
                        .param("projectType", "Movie")
                        .param("productionHouseName", studio.getCompanyName())
                        .param("castingCompanyName", studio.getCompanyName())
                        .param("projectDetails", "Intimate coastal drama.")
                        .param("storyline", "Two fishermen reunite after twenty years.")
                        .param("genre", "Drama")
                        .param("directorName", "K. Menon")
                        .param("producerName", "S. Rao")
                        .param("totalEstimatedBudget", "12000000")
                        .param("projectLanguage", "Kannada")
                        .param("projectStage", "Pre-production")
                        .param("targetCategory", "Actor")
                        .param("requiresExternalInvestment", "false"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requiresExternalInvestment").value(false))
                .andExpect(jsonPath("$.openForInvestment").value(false))
                .andExpect(jsonPath("$.fundraisingApprovalStatus").value("NOT_REQUIRED"))
                .andReturn();
        Long selfProjId = objectMapper.readTree(selfRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + selfProjId + ")]").isEmpty());

        // 2B. Create External-Investment Movie Project -> must NOT auto-publish to Investor Marketplace until Admin approves
        MvcResult extRes = mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(castSession)
                        .param("projectTitle", "Vanguard Horizon " + suffix)
                        .param("projectType", "Movie")
                        .param("productionHouseName", studio.getCompanyName())
                        .param("castingCompanyName", studio.getCompanyName())
                        .param("projectDetails", "High-scale sci-fi thriller.")
                        .param("genre", "Sci-Fi")
                        .param("totalEstimatedBudget", "50000000")
                        .param("projectLanguage", "Kannada")
                        .param("projectStage", "Casting Open")
                        .param("targetCategory", "Actor")
                        .param("requiresExternalInvestment", "true")
                        .param("requiredInvestmentAmount", "20000000")
                        .param("investmentPurpose", "Principal photography & VFX")
                        .param("expectedReturns", "20% Equity + OTT First Recoup")
                        .param("investmentProposal", "Pan-India theatrical release slate")
                        .param("openForInvestment", "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requiresExternalInvestment").value(true))
                .andExpect(jsonPath("$.openForInvestment").value(false))
                .andExpect(jsonPath("$.fundraisingApprovalStatus").value("DRAFT"))
                .andReturn();
        Long movieId = objectMapper.readTree(extRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + movieId + ")]").isEmpty());

        // 3. Fundraising moved to Approved Production House: Casting gets 403; PH submits Section 42 + Fundraising Request -> Admin Approves BOTH -> Investor Marketplace
        mockMvc.perform(get("/api/dashboard/investments/investors").session(castSession))
                .andExpect(status().isForbidden());

        String phEmail = "ph-cc-" + suffix + "@example.org";
        UserAccount phUser = new UserAccount("PH Exec " + suffix, phEmail, passwordService.hash("Secret123!"), UserRole.PRODUCTION_HOUSE);
        phUser.setVerificationStatus(VerificationStatus.APPROVED);
        phUser.setOrganizationName("Vanguard Pictures " + suffix);
        phUser = userAccountRepository.save(phUser);
        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(phUser);
        ph.setCompanyName("Vanguard Pictures " + suffix);
        ph.setCompanyType("Private Limited");
        ph.setYearEstablished(2021);
        ph.setRegisteredOfficeAddress("Indiranagar");
        ph.setCity("Bengaluru");
        ph.setState("Karnataka");
        ph.setOfficialEmail(phEmail);
        ph.setPhoneNumber("+91 9845001122");
        ph.setWhatsappNumber("+91 9845001122");
        ph.setContactPersonName("PH Exec " + suffix);
        ph.setContactPersonDesignation("Producer");
        ph.setContactPersonMobile("+91 9845001122");
        ph.setContactPersonEmail(phEmail);
        ph.setVerificationStatus("APPROVED");
        ph.setVerifiedBadge(true);
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph = productionHouseRepository.save(ph);
        MockHttpSession phSession = loginJson(mockMvc, "/api/auth/production-house/login", phEmail);

        MvcResult phProjRes = mockMvc.perform(post("/api/production-house/investments/projects")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectTitle\":\"Vanguard Slate " + suffix + "\",\"projectType\":\"Feature Film\",\"genre\":\"Sci-Fi\",\"projectLanguage\":\"Kannada\",\"totalEstimatedBudget\":50000000,\"fundingGoal\":20000000,\"expectedReturns\":\"20% Equity + OTT First Recoup\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long phProjectId = objectMapper.readTree(phProjRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult cppRes = mockMvc.perform(post("/api/production-house/investments/pitch-profile")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + phProjectId
                                + ",\"incorporationCertificateUrl\":\"https://docs.example.org/incorp-" + suffix + ".pdf\""
                                + ",\"registeredValuerReportUrl\":\"https://docs.example.org/valuer-" + suffix + ".pdf\""
                                + ",\"boardResolutionUrl\":\"https://docs.example.org/board-" + suffix + ".pdf\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminApprovalStatus").value("PENDING_REVIEW"))
                .andReturn();
        Long pitchProfileId = objectMapper.readTree(cppRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult frRes = mockMvc.perform(post("/api/production-house/investments/fundraising-requests")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + phProjectId + ",\"requiredInvestmentAmount\":20000000,\"investmentPurpose\":\"Shoot & VFX\",\"expectedReturns\":\"20% Equity\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andReturn();
        Long frId = objectMapper.readTree(frRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/fundraising-requests/" + frId + "/approve")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Approved for Investor Dashboard\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Still hidden until Admin also approves Section 42 Pitch Profile certificates!
        mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + phProjectId + ")]").isEmpty());

        mockMvc.perform(post("/api/admin/compliance/pitch-profiles/" + pitchProfileId + "/approve")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"All 3 Section 42 certificates verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminApprovalStatus").value("APPROVED"));

        mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + phProjectId + ")].projectTitle").value("Vanguard Slate " + suffix));

        // 4. Create multiple Acting Requirements -> Reflect in Artist Opportunities -> Apply -> Portfolio PDF Download
        MvcResult req1 = mockMvc.perform(post("/api/dashboard/projects/" + movieId + "/requirements")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Inspector Vikram\",\"genderPreference\":\"Male\",\"ageRange\":\"25-35\",\"language\":\"Kannada\",\"experienceRequired\":\"Experienced\",\"requiredSkills\":\"Action, Stunts\",\"location\":\"Bengaluru\",\"salaryRemuneration\":\"INR 3,50,000\",\"artistsRequired\":1,\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.characterName").value("Inspector Vikram"))
                .andReturn();
        Long actingReqId = objectMapper.readTree(req1.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dashboard/projects/" + movieId + "/requirements")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Dr. Meera\",\"genderPreference\":\"Female\",\"ageRange\":\"24-32\",\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/workflow/opportunities").session(artistSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.actingRequirementId==" + actingReqId + ")].roleName").value("Inspector Vikram"));

        mockMvc.perform(post("/api/workflow/professional/apply")
                        .session(artistSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"actingRequirementId\":" + actingReqId + ",\"roleName\":\"Inspector Vikram\"}"))
                .andExpect(status().isOk());

        MvcResult pdfRes = mockMvc.perform(get("/api/dashboard/artists/" + artistProfile.getId() + "/portfolio-download")
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/pdf")))
                .andReturn();
        assertTrue(pdfRes.getResponse().getContentAsByteArray().length > 100);

        // 5. Event Manager Coordination -> Event Manager Accepts & Messages -> Vendor Search & Enquiry
        mockMvc.perform(get("/api/dashboard/event-coordination/managers").session(castSession).param("city", "Bengaluru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.userId==" + eventMgr.getId() + ")].fullName").value("Events Lead " + suffix));

        MvcResult coordRes = mockMvc.perform(post("/api/dashboard/event-coordination/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"eventManagerUserId\":" + eventMgr.getId() + ",\"serviceCategory\":\"SHOOTING_ARRANGEMENT\",\"requestDetails\":\"Arrange 10-day Bengaluru metro shoot permissions\",\"shootingDates\":\"2026-12-10 to 2026-12-20\",\"proposedBudget\":250000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        Long coordReqId = objectMapper.readTree(coordRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/organizer/casting-requests").session(evtSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + coordReqId + ")].status").value("PENDING"));

        // Direct accept before quote & advance payment must be rejected
        mockMvc.perform(post("/api/organizer/casting-requests/" + coordReqId + "/respond")
                        .session(evtSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPTED\",\"responseNote\":\"Dates locked\"}"))
                .andExpect(status().isBadRequest());

        // Event Manager sends quote with required advance payment
        mockMvc.perform(post("/api/organizer/casting-requests/" + coordReqId + "/quote")
                        .session(evtSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotedAmount\":200000,\"taxAmount\":36000,\"advanceAmount\":50000,\"notes\":\"50k advance required to lock dates\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUOTED"))
                .andExpect(jsonPath("$.quoteStatus").value("SENT"))
                .andExpect(jsonPath("$.grandTotal").value(236000))
                .andExpect(jsonPath("$.advanceAmount").value(50000));

        // Casting Company creates & signs contract, then pays advance -> automatically accepts the request
        mockMvc.perform(post("/api/dashboard/event-coordination/requests/" + coordReqId + "/contract")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/dashboard/event-coordination/requests/" + coordReqId + "/contract/sign")
                        .session(castSession))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/dashboard/event-coordination/requests/" + coordReqId + "/pay-advance")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advancePaidAmount\":50000,\"paymentMethod\":\"RAZORPAY\",\"razorpayPaymentId\":\"pay_test_evt_01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.quoteStatus").value("ACCEPTED"))
                .andExpect(jsonPath("$.paymentStatus").value("PARTIALLY_PAID"))
                .andExpect(jsonPath("$.paidAmount").value(50000));

        // Casting Company cannot mark COMPLETED before paying full balance
        mockMvc.perform(patch("/api/dashboard/event-coordination/requests/" + coordReqId + "/status")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isBadRequest());

        // Pay remaining balance -> PAID, then Casting Company can mark COMPLETED
        mockMvc.perform(post("/api/dashboard/event-coordination/requests/" + coordReqId + "/pay-advance")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advancePaidAmount\":186000,\"paymentMethod\":\"RAZORPAY\",\"razorpayPaymentId\":\"pay_test_evt_02\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.balanceAmount").value(0));

        mockMvc.perform(patch("/api/dashboard/event-coordination/requests/" + coordReqId + "/status")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(post("/api/organizer/casting-requests/" + coordReqId + "/messages")
                        .session(evtSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageText\":\"Call sheet draft shared.\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/vendor-coordination/vendors").session(castSession).param("category", "Lighting"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.vendorId==" + vendorOwner.getId() + ")].businessName").value("CineGrip Lights " + suffix));

        mockMvc.perform(get("/api/dashboard/vendor-coordination/vendors/" + vendorOwner.getId() + "/availability").session(castSession))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/organizer/service-vendors/" + vendorOwner.getId() + "/availability").session(evtSession))
                .andExpect(status().isOk());

        String futureDate = LocalDate.now().plusDays(12).toString();
        mockMvc.perform(post("/api/dashboard/vendor-coordination/enquiries/" + vendorOwner.getId())
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"eventDate\":\"" + futureDate + "\",\"eventLocation\":\"Bengaluru\",\"budget\":150000,\"requirementsNote\":\"Night exterior rig\"}"))
                .andExpect(status().isCreated());

        // 5B. Venue Vendors discovery & shooting venue enquiry from Casting Dashboard
        Venue shootVenue = new Venue();
        shootVenue.setVendor(vendorOwner);
        shootVenue.setVenueName("Prestige Film Stage " + suffix);
        shootVenue.setVenueType("Shooting Location");
        shootVenue.setCity("Bengaluru");
        shootVenue.setPricePerDay(new java.math.BigDecimal("85000"));
        shootVenue.setActive(true);
        shootVenue.setFlagged(false);
        shootVenue = venueRepository.save(shootVenue);

        mockMvc.perform(get("/api/dashboard/vendor-coordination/venues").session(castSession).param("city", "Bengaluru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + shootVenue.getId() + ")].venueName").value("Prestige Film Stage " + suffix));

        mockMvc.perform(post("/api/dashboard/vendor-coordination/venues/" + shootVenue.getId() + "/enquiries")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"eventDate\":\"" + futureDate + "\",\"guestCount\":75,\"requirementsNote\":\"Main climax studio floor\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/dashboard/vendor-coordination/venues/enquiries").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.venueName=='Prestige Film Stage " + suffix + "')]").isNotEmpty());

        // 6. Production Schedule, Daily Updates, Budget Breakdown, Unified Comms, and 12 Overview KPIs
        mockMvc.perform(post("/api/dashboard/production/schedule")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"scheduleDate\":\"" + futureDate + "\",\"locationName\":\"KR Market\",\"sceneTitle\":\"Metro Chase\",\"completionPercentage\":40,\"artistIds\":[" + artistProfile.getId() + "]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sceneTitle").value("Metro Chase"));

        mockMvc.perform(post("/api/dashboard/production/budget")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"category\":\"Camera & Lighting\",\"lineItemTitle\":\"ARRI Alexa + Grip\",\"allocatedAmount\":1200000,\"spentAmount\":300000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("Camera & Lighting"));

        // Verify GET endpoints initialize lazy CastingProject associations cleanly under open-in-view=false
        mockMvc.perform(get("/api/dashboard/event-coordination/requests").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + coordReqId + ")].projectId").value(movieId.intValue()));

        mockMvc.perform(get("/api/dashboard/production/schedule").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduleItems[?(@.sceneTitle=='Metro Chase')].projectId").value(movieId.intValue()));

        mockMvc.perform(get("/api/dashboard/production/budget").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.lineItemTitle=='ARRI Alexa + Grip')].projectId").value(movieId.intValue()));

        mockMvc.perform(get("/api/dashboard/requirements").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + actingReqId + ")].projectId").value(movieId.intValue()));

        mockMvc.perform(post("/api/dashboard/investments/fundraising-requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"requiredInvestmentAmount\":5000000}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/investments/requests").session(castSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/investments/deals").session(castSession)).andExpect(status().isForbidden());

        mockMvc.perform(post("/api/dashboard/comms/threads/" + eventMgr.getId())
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movieId + ",\"messageText\":\"Please confirm generator backup.\"}"))
                .andExpect(status().isOk());

        MvcResult ovRes = mockMvc.perform(get("/api/dashboard/overview").session(castSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ov = objectMapper.readTree(ovRes.getResponse().getContentAsString());
        assertTrue(ov.get("totalProjectsCount").asLong() >= 2);
        assertTrue(ov.get("publishedRequirementsCount").asLong() >= 2);
        assertTrue(ov.get("totalApplicationsCount").asLong() >= 1);
        assertTrue(ov.has("pendingEventRequestsCount"));
        assertTrue(ov.has("pendingVendorRequestsCount"));
        assertTrue(ov.has("totalProjectBudget"));
        assertTrue(ov.has("totalInvestmentRequired"));
        assertTrue(ov.has("totalAmountRaised"));
        assertTrue(ov.has("pendingFundraisingApprovalsCount"));

        // 7. Movies & Reels Movie Category/Genre + Audience User Rating & Comments
        MvcResult reelRes = mockMvc.perform(multipart("/api/dashboard/profile/movies-reels")
                        .session(castSession)
                        .param("title", "Rolex Teaser " + suffix)
                        .param("category", "Movie")
                        .param("genre", "Action Drama")
                        .param("releaseYear", "2026 · Kannada")
                        .param("description", "High-octane action drama teaser.")
                        .param("videoUrl", "https://example.com/rolex-" + suffix + ".mp4"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movieReel.genre").value("Action Drama"))
                .andReturn();
        String uploadedMovieId = objectMapper.readTree(reelRes.getResponse().getContentAsString())
                .get("movieReel").get("id").asString();

        UserAccount audienceUser = new UserAccount("Viewer " + suffix, "usr-cc-" + suffix + "@example.org", "Secret123!", UserRole.USER);
        audienceUser.setVerificationStatus(VerificationStatus.APPROVED);
        audienceUser = userAccountRepository.save(audienceUser);
        if (subscriptionService.ensureActiveOrDefaultFree(audienceUser) == null) {
            SubscriptionPlan uPlan = subscriptionPlanRepository
                    .findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(UserRole.USER)
                    .stream().findFirst()
                    .orElseGet(() -> subscriptionPlanRepository.findAll().stream().findFirst().orElseGet(() -> {
                        SubscriptionPlan np = new SubscriptionPlan();
                        np.setDashboardRole(UserRole.USER);
                        np.setTier("STANDARD");
                        np.setPlanName("Test Plan");
                        np.setMonthlyPrice(BigDecimal.ZERO);
                        np.setAnnualPrice(BigDecimal.ZERO);
                        return subscriptionPlanRepository.save(np);
                    }));
            UserSubscription uSub = new UserSubscription();
            uSub.setUser(audienceUser);
            uSub.setPlan(uPlan);
            uSub.setBillingCycle("MONTHLY");
            uSub.setStatus("ACTIVE");
            uSub.setStartDate(LocalDate.now());
            uSub.setEndDate(LocalDate.now().plusDays(30));
            uSub.setAmountPaid(BigDecimal.ZERO);
            uSub.setTaxAmount(BigDecimal.ZERO);
            uSub.setTotalPaid(BigDecimal.ZERO);
            uSub.setPaymentReference("TEST_SUB");
            uSub.setInvoiceNumber("TEST-SUB-" + audienceUser.getId());
            uSub.setCreatedAt(LocalDateTime.now());
            userSubscriptionRepository.save(uSub);
        }
        MockHttpSession userSession = loginJson(mockMvc, "/api/auth/users/login", audienceUser.getEmail());

        mockMvc.perform(get("/api/users/dashboard/overview").session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movies[?(@.movieId=='" + uploadedMovieId + "')].genre").value("Action Drama"));

        mockMvc.perform(post("/api/movies/" + studio.getId() + "/" + uploadedMovieId + "/reviews")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"commentText\":\"Mind-blowing action sequences!\",\"movieTitle\":\"Rolex Teaser " + suffix + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.avgRating").value(5.0))
                .andExpect(jsonPath("$.ratingCount").value(1))
                .andExpect(jsonPath("$.commentCount").value(1));

        mockMvc.perform(get("/api/dashboard/movies-reels/reviews").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byMovieId." + uploadedMovieId + ".avgRating").value(5.0))
                .andExpect(jsonPath("$.byMovieId." + uploadedMovieId + ".reviews[0].commentText").value("Mind-blowing action sequences!"));

        // 8. Casting explores Partner Companies' Works & submits ratings/reviews
        mockMvc.perform(get("/api/dashboard/partners/" + vendorOwner.getId() + "/works")
                        .session(castSession)
                        .param("partnerType", "VENUE_VENDOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.works[?(@.workId==" + shootVenue.getId() + ")].title").value("Prestige Film Stage " + suffix));

        mockMvc.perform(post("/api/dashboard/partners/" + vendorOwner.getId() + "/works/reviews")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partnerType\":\"VENUE_VENDOR\",\"workType\":\"VENUE\",\"workId\":" + shootVenue.getId()
                                + ",\"workTitle\":\"Prestige Film Stage " + suffix + "\",\"rating\":5,\"commentText\":\"Top-notch soundproof floor and power backup!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.avgRating").value(5.0))
                .andExpect(jsonPath("$.reviews[0].commentText").value("Top-notch soundproof floor and power backup!"));

        mockMvc.perform(get("/api/dashboard/vendor-coordination/venues").session(castSession).param("city", "Bengaluru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + shootVenue.getId() + ")].avgRating").value(5.0));

        mockMvc.perform(post("/api/dashboard/partners/" + eventMgr.getId() + "/works/reviews")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partnerType\":\"EVENT_MANAGER\",\"workType\":\"OVERALL\",\"workTitle\":\"Metro Shoot Events " + suffix + "\",\"rating\":4,\"commentText\":\"Smooth permit coordination\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.avgRating").value(4.0));
    }

    @Test
    void completeCastingToActorIntegrationFlow() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        UserAccount castUser = new UserAccount("Casting Director " + suffix, "cast-int-" + suffix + "@example.org", "Secret123!", UserRole.CASTING);
        castUser.setOrganizationName("Lotus Motion Pictures " + suffix);
        castUser.setVerificationStatus(VerificationStatus.APPROVED);
        castUser.setCity("Mumbai");
        castUser = userAccountRepository.save(castUser);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Meera Nair " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Lotus Motion Pictures " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyDescription("Feature films & series");
        studio.setCompanyEmail(castUser.getEmail());
        studio.setContactNumber("+91 9820011223");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Andheri West");
        studio.setCity("Mumbai");
        studio.setState("Maharashtra");
        studio.setCountry("India");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(45));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio.setActivePassName("Subscription Pass");
        studio = castingCompanyRepository.save(studio);
        MockHttpSession castSession = loginCompany(mockMvc, castUser.getEmail());

        UserAccount actorUser = new UserAccount("Kabir Verma " + suffix, "actor-int-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        actorUser.setProfessionalCategory("Actor");
        actorUser.setCity("Mumbai");
        actorUser.setPhone("+91 9911223344");
        actorUser.setActingStartAge(27);
        actorUser.setVerificationStatus(VerificationStatus.APPROVED);
        actorUser = userAccountRepository.save(actorUser);
        portalBridgeService.syncProfessionalProfiles(actorUser);
        ArtistProfile artist = artistProfileRepository.findByEmailIgnoreCase(actorUser.getEmail()).orElseThrow();
        artist.setAge(27);
        artist.setLanguages("Hindi, English");
        artist.setExpertise("Experienced");
        artist = artistProfileRepository.save(artist);
        MockHttpSession actorSession = loginJson(mockMvc, "/api/auth/actors/login", actorUser.getEmail());

        // 1. Casting creates Movie Project & publishes an Acting Requirement
        MvcResult projRes = mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(castSession)
                        .param("projectTitle", "Midnight Express " + suffix)
                        .param("projectType", "Movie")
                        .param("productionHouseName", studio.getCompanyName())
                        .param("castingCompanyName", studio.getCompanyName())
                        .param("projectDetails", "Neo-noir thriller feature film.")
                        .param("genre", "Thriller")
                        .param("projectLanguage", "Hindi")
                        .param("projectStage", "Casting Open")
                        .param("targetCategory", "Actor")
                        .param("requiresExternalInvestment", "false"))
                .andExpect(status().isCreated())
                .andReturn();
        Long projectId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult reqRes = mockMvc.perform(post("/api/dashboard/projects/" + projectId + "/requirements")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Detective Arjun\",\"genderPreference\":\"Male\",\"ageRange\":\"24-32\",\"language\":\"Hindi\",\"actingExperience\":\"Experienced\",\"remuneration\":\"90000\",\"location\":\"Mumbai\",\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long actingReqId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Actor explores published opportunity & submits rich application; duplicate is blocked
        mockMvc.perform(get("/api/workflow/opportunities").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.actingRequirementId==" + actingReqId + ")].roleName").value("Detective Arjun"));

        MvcResult applyRes = mockMvc.perform(post("/api/workflow/professional/apply")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"actingRequirementId\":" + actingReqId + ",\"roleName\":\"Detective Arjun\",\"coverMessage\":\"5 years theatre & Hindi crime drama lead\",\"portfolioUrl\":\"https://portfolio.example.org/" + suffix + "\",\"additionalPhotos\":[\"/uploads/p1.jpg\"]}"))
                .andExpect(status().isOk())
                .andReturn();
        Long applicationId = objectMapper.readTree(applyRes.getResponse().getContentAsString()).get("applicationId").asLong();

        mockMvc.perform(post("/api/workflow/professional/apply")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"actingRequirementId\":" + actingReqId + ",\"roleName\":\"Detective Arjun\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Already applied to this casting call."))
                .andExpect(jsonPath("$.applicationId").value(applicationId));

        // 3. Casting filters applications & shortlists candidate -> Actor gets notified
        mockMvc.perform(get("/api/dashboard/applications")
                        .session(castSession)
                        .param("projectId", String.valueOf(projectId))
                        .param("actingRequirementId", String.valueOf(actingReqId))
                        .param("language", "Hindi")
                        .param("ageMin", "24")
                        .param("ageMax", "32"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applications[?(@.applicationId==" + applicationId + ")].coverMessage").value("5 years theatre & Hindi crime drama lead"));

        mockMvc.perform(post("/api/dashboard/applications/" + applicationId + "/review")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHORTLISTED\",\"rating\":5,\"internalComment\":\"Strong intensity\"}"))
                .andExpect(status().isOk());

        // 4. Casting schedules audition -> Actor requests reschedule -> submits self-tape -> Casting evaluates
        MvcResult audRes = mockMvc.perform(post("/api/dashboard/ops/auditions")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"artistId\":" + artist.getId() + ",\"applicationId\":" + applicationId + ",\"roleName\":\"Detective Arjun\",\"auditionMode\":\"Online\",\"auditionTime\":\"11:00 AM\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long auditionId = objectMapper.readTree(audRes.getResponse().getContentAsString()).get("id").asLong();

        // Artist availability calendar endpoint shows the scheduled audition date as BOOKED and artist-blocked dates as BLOCKED
        LocalDate blockedDate = LocalDate.now().plusDays(6);
        mockMvc.perform(put("/api/professional/availability")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + blockedDate + "\",\"status\":\"BLOCKED\",\"note\":\"Brand shoot\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/ops/artists/" + artist.getId() + "/availability")
                        .param("start", LocalDate.now().toString())
                        .param("end", LocalDate.now().plusDays(15).toString())
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.date=='" + LocalDate.now().plusDays(2) + "')].status").value("BOOKED"))
                .andExpect(jsonPath("$[?(@.date=='" + blockedDate + "')].status").value("BLOCKED"));

        mockMvc.perform(post("/api/professional/audition-invitations/" + auditionId + "/respond")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESCHEDULE_REQUESTED\",\"requestedDate\":\"" + LocalDate.now().plusDays(4) + "\",\"requestedTime\":\"04:00 PM\",\"reason\":\"Morning flight\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESCHEDULED"));

        mockMvc.perform(get("/api/professional/audition-invitations").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + auditionId + ")].rescheduleReason").value("Morning flight"));

        mockMvc.perform(multipart("/api/professional/audition-invitations/" + auditionId + "/self-tape")
                        .session(actorSession)
                        .param("videoUrl", "https://cdn.example.org/selftape-" + suffix + ".mp4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(put("/api/dashboard/ops/auditions/" + auditionId)
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\",\"rating\":5,\"feedback\":\"Commanding screen presence!\",\"shareEvaluationWithActor\":true,\"candidateDecision\":\"SELECTED\",\"assignedRole\":\"Detective Arjun\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("SELECTED"));

        mockMvc.perform(get("/api/dashboard/ops/selection/summary")
                        .session(castSession)
                        .param("projectId", String.valueOf(projectId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selected[?(@.applicationId==" + applicationId + ")].artistName").value(actorUser.getFullName()));

        // 5. Offer -> Accept Offer -> Sign Contract -> Confirmed Gate
        MvcResult offerRes = mockMvc.perform(post("/api/dashboard/ops/offers")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + applicationId + ",\"roleName\":\"Detective Arjun\",\"remuneration\":90000,\"shootingDates\":\"2026-08-01 to 2026-08-20\",\"workingConditions\":\"12-hour call sheet, travel covered\",\"createContract\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OFFER_SENT"))
                .andReturn();
        Long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("id").asLong();
        Long contractId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("contractId").asLong();

        mockMvc.perform(post("/api/professional/casting/offers/" + offerId + "/respond")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\",\"note\":\"Excited to join!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFER_ACCEPTED"));

        mockMvc.perform(post("/api/professional/casting/artist-contracts/" + contractId + "/sign")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureName\":\"" + actorUser.getFullName() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractStatus").value("SIGNED"))
                .andExpect(jsonPath("$.applicationStatus").value("CONFIRMED"));

        mockMvc.perform(get("/api/dashboard/ops/selection/summary")
                        .session(castSession)
                        .param("projectId", String.valueOf(projectId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmed[?(@.applicationId==" + applicationId + ")].offerStatus").value("CONFIRMED"));

        // 6. Bidirectional Studio Messages & Assigned Shooting Schedule Sync
        mockMvc.perform(post("/api/dashboard/ops/messages")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"artistId\":" + artist.getId() + ",\"projectId\":" + projectId + ",\"subject\":\"Script Packet\",\"messageBody\":\"Table read tomorrow\",\"attachmentUrl\":\"/uploads/script.pdf\",\"attachmentName\":\"script.pdf\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/professional/casting/studio-messages")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyId\":" + studio.getId() + ",\"projectId\":" + projectId + ",\"subject\":\"Re: Script Packet\",\"messageBody\":\"Received script, will be there!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderRole").value("ACTOR"));

        mockMvc.perform(post("/api/dashboard/production/schedule")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"sceneTitle\":\"Interrogation Scene 4\",\"scheduleDate\":\"" + LocalDate.now().plusDays(10) + "\",\"callTime\":\"06:30 AM\",\"wrapTime\":\"06:30 PM\",\"locationName\":\"Film City Stage 2\",\"artistIds\":[" + artist.getId() + "]}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/professional/casting/shoot-schedules").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId==" + projectId + ")].sceneTitle").value("Interrogation Scene 4"));

        // 7. Log Actor Fee Payment & verify dedicated Casting-side My Actors Hub sub-dashboard
        mockMvc.perform(post("/api/dashboard/ops/expenses")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"artistId\":" + artist.getId() + ",\"category\":\"ARTIST_FEE\",\"title\":\"50% Signing Advance\",\"amountInr\":45000,\"paymentStatus\":\"PAID\",\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/dashboard/ops/cast-actors-hub")
                        .session(castSession)
                        .param("projectId", String.valueOf(projectId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.confirmedCount").value(1))
                .andExpect(jsonPath("$.summary.totalPaidInr").value(45000.0))
                .andExpect(jsonPath("$.summary.totalPendingInr").value(45000.0))
                .andExpect(jsonPath("$.actors[?(@.artistId==" + artist.getId() + ")].actorSignatureName").value(actorUser.getFullName()))
                .andExpect(jsonPath("$.actors[?(@.artistId==" + artist.getId() + ")].payments[0].title").value("50% Signing Advance"));
    }

    @Test
    void castingTeamMemberCanConfigureCredentialsAndLogin() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Manager " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Moonlight Cinema " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail("studio-tm-" + suffix + "@example.org");
        studio.setContactNumber("+91 9845009988");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Indiranagar");
        studio.setCity("Bengaluru");
        studio.setState("Karnataka");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature films");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(60));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio.setActivePassName("Subscription Pass");
        studio = castingCompanyRepository.save(studio);

        MockHttpSession companySession = loginCompany(mockMvc, studio.getCompanyEmail());

        // Seed two projects under this studio; assign ONLY Project 1 ("hongkong") to the team member
        MvcResult p1Res = mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(companySession)
                        .param("projectTitle", "hongkong " + suffix)
                        .param("projectType", "Movie")
                        .param("productionHouseName", studio.getCompanyName())
                        .param("castingCompanyName", studio.getCompanyName())
                        .param("projectDetails", "Action thriller in HK")
                        .param("projectLanguage", "Hindi")
                        .param("projectStage", "Pre-production")
                        .param("targetCategory", "Actor"))
                .andExpect(status().isCreated())
                .andReturn();
        long assignedProjId = objectMapper.readTree(p1Res.getResponse().getContentAsString()).get("id").asLong();

        MvcResult p2Res = mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(companySession)
                        .param("projectTitle", "Coastal Mystery " + suffix)
                        .param("projectType", "Web Series")
                        .param("productionHouseName", studio.getCompanyName())
                        .param("castingCompanyName", studio.getCompanyName())
                        .param("projectDetails", "Restricted unassigned project")
                        .param("projectLanguage", "English")
                        .param("projectStage", "Pre-production")
                        .param("targetCategory", "Actor"))
                .andExpect(status().isCreated())
                .andReturn();
        long unassignedProjId = objectMapper.readTree(p2Res.getResponse().getContentAsString()).get("id").asLong();

        String memberLoginId = "deekshith." + suffix;
        MvcResult createRes = mockMvc.perform(post("/api/dashboard/ops/team")
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Deekshith K R\",\"email\":\"deekshith-" + suffix + "@example.org\",\"loginId\":\"" + memberLoginId + "\",\"password\":\"TeamPass123!\",\"roleTitle\":\"Talent Scout\",\"assignedProjectIds\":\"" + assignedProjId + "\",\"permissionsJson\":\"VIEW_APPLICATIONS,SHORTLIST_ARTISTS\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loginId").value(memberLoginId.toLowerCase()))
                .andExpect(jsonPath("$.hasCredentials").value(true))
                .andReturn();
        String createBody = createRes.getResponse().getContentAsString();
        assertFalse(createBody.contains("passwordHash"));
        long memberId = objectMapper.readTree(createBody).get("id").asLong();

        // Team member logs in via /api/auth/login with custom loginId
        MvcResult memberLoginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + memberLoginId + "\",\"password\":\"TeamPass123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CASTING_COMPANY"))
                .andExpect(jsonPath("$.redirectTarget").value("/dashboard.html"))
                .andExpect(jsonPath("$.teamMember.fullName").value("Deekshith K R"))
                .andExpect(jsonPath("$.teamMember.loginId").value(memberLoginId.toLowerCase()))
                .andReturn();
        MockHttpSession memberSession = (MockHttpSession) memberLoginRes.getRequest().getSession(false);

        mockMvc.perform(get("/api/auth/me").session(memberSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.teamMember.roleTitle").value("Talent Scout"));

        mockMvc.perform(get("/api/dashboard/overview").session(memberSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamMember.fullName").value("Deekshith K R"))
                .andExpect(jsonPath("$.totalProjectsCount").value(1));

        // Verify project list is scoped strictly to assignedProjId ("hongkong")
        mockMvc.perform(get("/api/dashboard/projects").session(memberSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(assignedProjId));

        // Allowed project applications succeed; unassigned project is blocked (403)
        mockMvc.perform(get("/api/dashboard/applications").session(memberSession).param("projectId", String.valueOf(assignedProjId)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/applications").session(memberSession).param("projectId", String.valueOf(unassignedProjId)))
                .andExpect(status().isForbidden());

        // Owner-only & unpermitted modules return 403 Forbidden
        mockMvc.perform(get("/api/dashboard/ops/team").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/ops/contracts").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/transactions").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/production/budget").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(memberSession)
                        .param("projectTitle", "Unauthorized Project")
                        .param("projectType", "Movie")
                        .param("productionHouseName", "Test")
                        .param("castingCompanyName", "Test")
                        .param("projectDetails", "Blocked without MANAGE_PROJECTS")
                        .param("projectLanguage", "Hindi")
                        .param("projectStage", "Pre-production")
                        .param("targetCategory", "Actor"))
                .andExpect(status().isForbidden());

        // Vendor / Event / Investor modules are blocked until explicitly granted
        mockMvc.perform(get("/api/dashboard/vendor-coordination/vendors").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/event-coordination/requests").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/investments/investors").session(memberSession))
                .andExpect(status().isForbidden());

        // Grant VENDOR_MODULE only -> Vendor Coordination opens while Event & Investor remain 403
        mockMvc.perform(put("/api/dashboard/ops/team/" + memberId)
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionsJson\":\"VIEW_APPLICATIONS,SHORTLIST_ARTISTS,VENDOR_MODULE\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/vendor-coordination/vendors").session(memberSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/event-coordination/requests").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/investments/investors").session(memberSession))
                .andExpect(status().isForbidden());

        // Grant EVENT_MODULE and INVESTOR_MODULE -> Event opens while Casting Company Investor routes remain 403 Forbidden (moved to Production House)
        mockMvc.perform(put("/api/dashboard/ops/team/" + memberId)
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionsJson\":\"VIEW_APPLICATIONS,VENDOR_MODULE,EVENT_MODULE,INVESTOR_MODULE\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/event-coordination/requests").session(memberSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/investments/investors").session(memberSession))
                .andExpect(status().isForbidden());

        // Disable team member -> active session & login are both blocked (403 Forbidden)
        mockMvc.perform(put("/api/dashboard/ops/team/" + memberId)
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/dashboard/projects").session(memberSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + memberLoginId + "\",\"password\":\"TeamPass123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void castingQuotationHoldAndAdvancePaymentSyncsToVendorDashboard() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Producer " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Luna Studio " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail("luna-" + suffix + "@example.org");
        studio.setContactNumber("+91 9845007766");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("MG Road");
        studio.setCity("Bengaluru");
        studio.setState("Karnataka");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature films");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(60));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio.setActivePassName("Subscription Pass");
        studio = castingCompanyRepository.save(studio);
        MockHttpSession companySession = loginCompany(mockMvc, studio.getCompanyEmail());

        UserAccount vendorOwner = new UserAccount("Rob Gear " + suffix, "rob-" + suffix + "@example.org", "Secret123!", UserRole.VENDOR);
        vendorOwner.setOrganizationName("Rob Camera Rentals " + suffix);
        vendorOwner.setVerificationStatus(VerificationStatus.APPROVED);
        vendorOwner.setCity("Bengaluru");
        vendorOwner = userAccountRepository.save(vendorOwner);

        CategoryVendorProfile vProf = new CategoryVendorProfile();
        vProf.setUserAccount(vendorOwner);
        vProf.setBusinessName("Rob Camera Rentals " + suffix);
        vProf.setContactPerson("Rob Gear " + suffix);
        vProf.setEmail(vendorOwner.getEmail());
        vProf.setVendorCategory("Photography & Videography");
        vProf.setCity("Bengaluru");
        vProf.setProfileVisible(true);
        categoryVendorProfileRepository.save(vProf);

        MockHttpSession vendorSession = loginJson(mockMvc, "/api/auth/vendors/login", vendorOwner.getEmail());

        // Casting sends enquiry to service vendor
        MvcResult enqRes = mockMvc.perform(post("/api/dashboard/vendor-coordination/enquiries/" + vendorOwner.getId())
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventName\":\"Feature Shoot " + suffix + "\",\"eventDate\":\"" + LocalDate.now().plusDays(14) + "\",\"requirements\":\"ARRI Alexa + lenses\",\"expectedBudget\":20000}"))
                .andExpect(status().isCreated())
                .andReturn();
        long bookingId = objectMapper.readTree(enqRes.getResponse().getContentAsString()).get("id").asLong();

        // Vendor sends quotation with ₹5,000 advance required out of ₹20,000
        MvcResult qRes = mockMvc.perform(post("/api/category-vendors/quotations")
                        .session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingId\":" + bookingId + ",\"customerName\":\"" + studio.getCompanyName() + "\",\"customerEmail\":\"" + studio.getCompanyEmail() + "\",\"serviceName\":\"MM camera\",\"quantity\":1,\"unitPrice\":20000,\"taxAmount\":0,\"advanceAmount\":5000,\"validUntil\":\"" + LocalDate.now().plusDays(7) + "\",\"notes\":\"25% advance required\",\"status\":\"SENT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.advanceRequired").value(5000))
                .andReturn();
        long quotationId = objectMapper.readTree(qRes.getResponse().getContentAsString()).get("id").asLong();

        // 1. Casting places quotation on HOLD
        mockMvc.perform(post("/api/dashboard/vendor-coordination/quotations/" + quotationId + "/respond")
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"HOLD\",\"note\":\"Holding dates until schedule lock\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ON_HOLD"));

        // Verify Vendor Dashboard reflects ON_HOLD
        mockMvc.perform(get("/api/vendor/multi/quotations").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + quotationId + ")].status").value("ON_HOLD"));
        mockMvc.perform(get("/api/vendor/multi/bookings").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + bookingId + " && @.source=='CATEGORY_BOOKING')].status").value("ON_HOLD"));

        // 2. Casting confirms & pays ₹5,000 advance
        mockMvc.perform(post("/api/dashboard/vendor-coordination/quotations/" + quotationId + "/respond")
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"CONFIRM_AND_PAY\",\"advancePaidAmount\":5000,\"paymentMethod\":\"UPI\",\"note\":\"Advance released\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.paidAmount").value(5000))
                .andExpect(jsonPath("$.paymentStatus").value("PARTIALLY_PAID"));

        // Verify Vendor Dashboard reflects CONFIRMED + PARTIALLY_PAID + advancePaid=5000
        mockMvc.perform(get("/api/vendor/multi/bookings").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + bookingId + " && @.source=='CATEGORY_BOOKING')].status").value("CONFIRMED"))
                .andExpect(jsonPath("$[?(@.id==" + bookingId + " && @.source=='CATEGORY_BOOKING')].paymentStatus").value("PARTIALLY_PAID"));
        mockMvc.perform(get("/api/vendor/multi/quotations").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + quotationId + ")].paymentStatus").value("PARTIALLY_PAID"));

        // 3. Verify Razorpay public config & Casting Company transaction endpoint
        mockMvc.perform(get("/api/payments/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true));
        mockMvc.perform(get("/api/payments/my").session(companySession))
                .andExpect(status().isOk());

        // 4. Casting pays remaining ₹15,000 balance via Razorpay reference
        mockMvc.perform(post("/api/dashboard/vendor-coordination/quotations/" + quotationId + "/respond")
                        .session(companySession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"CONFIRM_AND_PAY\",\"advancePaidAmount\":15000,\"paymentMethod\":\"RAZORPAY\",\"razorpayPaymentId\":\"pay_test_999111\",\"note\":\"Final balance settled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidAmount").value(20000))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        mockMvc.perform(get("/api/dashboard/vendor-coordination/payments").session(companySession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.relatedRecordId==" + bookingId + ")].paymentMethod").value("RAZORPAY"));
    }

    @Test
    void managedContractUpdatedToSentAppearsInProfessionalMovieContracts() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        UserAccount castUser = new UserAccount("Contract Studio " + suffix, "cast-con-" + suffix + "@example.org", "Secret123!", UserRole.CASTING);
        castUser.setOrganizationName("Starlight Films " + suffix);
        castUser.setVerificationStatus(VerificationStatus.APPROVED);
        castUser.setCity("Mumbai");
        castUser = userAccountRepository.save(castUser);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Rhea Kapoor " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Starlight Films " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyDescription("Feature films");
        studio.setCompanyEmail(castUser.getEmail());
        studio.setContactNumber("+91 9820055443");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Bandra West");
        studio.setCity("Mumbai");
        studio.setState("Maharashtra");
        studio.setCountry("India");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(45));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio.setActivePassName("Subscription Pass");
        studio = castingCompanyRepository.save(studio);
        MockHttpSession castSession = loginCompany(mockMvc, castUser.getEmail());

        UserAccount actorUser = new UserAccount("Aarav Sen " + suffix, "actor-con-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        actorUser.setProfessionalCategory("Actor");
        actorUser.setCity("Mumbai");
        actorUser.setPhone("+91 9988776655");
        actorUser.setVerificationStatus(VerificationStatus.APPROVED);
        actorUser = userAccountRepository.save(actorUser);
        portalBridgeService.syncProfessionalProfiles(actorUser);
        ArtistProfile artist = artistProfileRepository.findByEmailIgnoreCase(actorUser.getEmail()).orElseThrow();
        MockHttpSession actorSession = loginJson(mockMvc, "/api/auth/actors/login", actorUser.getEmail());

        MvcResult projRes = mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(castSession)
                        .param("projectTitle", "Silver Horizon " + suffix)
                        .param("projectType", "Movie")
                        .param("productionHouseName", studio.getCompanyName())
                        .param("castingCompanyName", studio.getCompanyName())
                        .param("projectDetails", "Feature drama")
                        .param("projectLanguage", "Hindi")
                        .param("projectStage", "Pre-production")
                        .param("targetCategory", "Actor"))
                .andExpect(status().isCreated())
                .andReturn();
        long projectId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asLong();

        // 0. Professional blocks 2026-09-02 on calendar; Studio checks artist calendar before issuing agreement
        mockMvc.perform(put("/api/professional/availability")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"2026-09-02\",\"status\":\"BLOCKED\",\"note\":\"Prior ad shoot\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/ops/artists/" + artist.getId() + "/availability")
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availability[?(@.date=='2026-09-02')].status").value("BLOCKED"));

        // 1. Studio creates a DRAFT contract in Artist Agreements with available calendar dates
        MvcResult createRes = mockMvc.perform(multipart("/api/dashboard/ops/contracts")
                        .session(castSession)
                        .param("projectId", String.valueOf(projectId))
                        .param("artistId", String.valueOf(artist.getId()))
                        .param("contractTitle", "Lead Role Agreement " + suffix)
                        .param("compensationAmount", "125000")
                        .param("paymentTerms", "50% advance, 50% on wrap")
                        .param("selectedShootingDates", "2026-09-01,2026-09-03")
                        .param("shootingDates", "2026-09-01, 2026-09-03")
                        .param("workingConditions", "10-hour call sheet, travel covered")
                        .param("contractStatus", "DRAFT"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contractStatus").value("DRAFT"))
                .andExpect(jsonPath("$.selectedShootingDates").value("2026-09-01,2026-09-03"))
                .andExpect(jsonPath("$.shootingDates").value("2026-09-01, 2026-09-03"))
                .andExpect(jsonPath("$.workingConditions").value("10-hour call sheet, travel covered"))
                .andReturn();
        long contractId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. DRAFT contract must not appear in Professional's Movie Contracts yet
        mockMvc.perform(get("/api/professional/casting/artist-contracts").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + contractId + ")]").isEmpty());

        // 3. Studio updates Managed Contract status to SENT
        mockMvc.perform(put("/api/dashboard/ops/contracts/" + contractId)
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contractStatus\":\"SENT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractStatus").value("SENT"));

        // 4. Contract now appears in Professional's Movie Contracts and triggers notification
        mockMvc.perform(get("/api/professional/casting/artist-contracts").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + contractId + ")].contractStatus").value("SENT"))
                .andExpect(jsonPath("$[?(@.id==" + contractId + ")].contractTitle").value("Lead Role Agreement " + suffix))
                .andExpect(jsonPath("$[?(@.id==" + contractId + ")].shootingDates").value("2026-09-01, 2026-09-03"))
                .andExpect(jsonPath("$[?(@.id==" + contractId + ")].workingConditions").value("10-hour call sheet, travel covered"));

        mockMvc.perform(get("/api/professional/casting/notifications").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.type=='CONTRACT_SENT' && @.referenceId==" + contractId + ")]").isNotEmpty());

        // 5. Professional digitally signs the contract -> selected shooting dates auto-block on calendar
        mockMvc.perform(post("/api/professional/casting/artist-contracts/" + contractId + "/sign")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureName\":\"" + actorUser.getFullName() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractStatus").value("SIGNED"))
                .andExpect(jsonPath("$.blockedDates[0]").value("2026-09-01"))
                .andExpect(jsonPath("$.blockedDates[1]").value("2026-09-03"));

        mockMvc.perform(get("/api/dashboard/ops/artists/" + artist.getId() + "/availability")
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availability[?(@.date=='2026-09-01')].status").value("BLOCKED"))
                .andExpect(jsonPath("$.availability[?(@.date=='2026-09-03')].status").value("BLOCKED"));

        // 6. Studio logs a pending actor fee and then marks it PAID -> reflects in Professional's payments, notifications & earnings
        MvcResult expRes = mockMvc.perform(post("/api/dashboard/ops/expenses")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"artistId\":" + artist.getId() + ",\"category\":\"ARTIST_FEE\",\"title\":\"Lead Fee Advance " + suffix + "\",\"amountInr\":50000,\"paymentMethod\":\"UPI\",\"paymentStatus\":\"PENDING\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expenseId = objectMapper.readTree(expRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/professional/casting/payments").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + expenseId + ")].paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$[?(@.id==" + expenseId + ")].amountInr").value(50000));

        mockMvc.perform(put("/api/dashboard/ops/expenses/" + expenseId)
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentStatus\":\"PAID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        mockMvc.perform(get("/api/professional/casting/payments").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + expenseId + ")].paymentStatus").value("PAID"));

        mockMvc.perform(get("/api/professional/overview").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.castingPaidInr").value(50000))
                .andExpect(jsonPath("$.earningsInr").value(50000));

        mockMvc.perform(get("/api/professional/casting/notifications").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.type=='ACTOR_PAYMENT_PAID' && @.referenceId==" + expenseId + ")]").isNotEmpty());

        // 7. Studio clicks View Portfolio -> returns artist portfolio payload and availabilityDates
        mockMvc.perform(post("/api/dashboard/artists/" + artist.getId() + "/view-portfolio")
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artist.id").value(artist.getId().intValue()))
                .andExpect(jsonPath("$.artist.fullName").value(artist.getFullName()))
                .andExpect(jsonPath("$.artist.availabilityDates").isArray());

        // 8. Unified My Payments endpoint aggregates Movies, Events, and Brands payments
        mockMvc.perform(get("/api/professional/payments").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalPaidInr").value(50000))
                .andExpect(jsonPath("$.summary.bySource.MOVIES.paidInr").value(50000))
                .andExpect(jsonPath("$.summary.bySource.EVENTS").exists())
                .andExpect(jsonPath("$.summary.bySource.BRANDS").exists())
                .andExpect(jsonPath("$.payments[?(@.source=='MOVIES')].paidAmount").value(50000));
    }

    private MockHttpSession loginJson(MockMvc mockMvc, String url, String email) throws Exception {
        MvcResult res = mockMvc.perform(post(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    private MockHttpSession loginCompany(MockMvc mockMvc, String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }
}
