package com.example.demo;

import com.example.demo.model.PlatformPaymentRecord;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.PlatformPaymentRecordRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.PortalBridgeService;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import in.sp.main.entity.ActorOffer;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.AuditionSchedule;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ActorOfferRepository;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.AuditionScheduleRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import org.junit.jupiter.api.BeforeEach;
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
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class ThreeSummaryFixesIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private NotificationRepository brandNotificationRepo;
    @Autowired private VendorNotificationRepository proNotificationRepo;
    @Autowired private PlatformPaymentRecordRepository paymentRecordRepo;
    @Autowired private PortalBridgeService portalBridgeService;
    @Autowired private CastingCompanyRepository castingCompanyRepo;
    @Autowired private CastingProjectRepository castingProjectRepo;
    @Autowired private ArtistProfileRepository artistRepo;
    @Autowired private ProjectApplicationRepository applicationRepo;
    @Autowired private AuditionScheduleRepository auditionScheduleRepo;
    @Autowired private ActorOfferRepository actorOfferRepo;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private MockHttpSession login(String endpoint, String email, String password) throws Exception {
        MvcResult res = mvc.perform(post(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session, "Expected authenticated session for " + email);
        return session;
    }

    @Test
    void verifySummaryFix1StaticSlotsAndInfluencerRouting() throws Exception {
        assertEquals("/dashboards/unified.html", UserRole.ACTOR.getDashboardUrl());
        assertEquals("/dashboards/unified.html", UserRole.INFLUENCER.getDashboardUrl());
        assertEquals("/dashboards/users.html", UserRole.USER.getDashboardUrl());

        mvc.perform(get("/dashboards/influencer.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/dashboards/unified.html")));

        mvc.perform(get("/dashboards/actors.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/dashboards/unified.html")));

        mvc.perform(get("/dashboards/users.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-role=\"USER\"")))
                .andExpect(content().string(containsString("data-login=\"/users-login.html\"")))
                .andExpect(content().string(containsString("users-dashboard.js")));

        mvc.perform(get("/dashboards/unified.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/users-dashboard.css")))
                .andExpect(content().string(containsString("id=\"pro-role-offers-panel\"")))
                .andExpect(content().string(containsString("id=\"pro-live-events-panel\"")))
                .andExpect(content().string(containsString("professional-brands-bridge.js")));

        mvc.perform(get("/dashboards/brands.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-page=\"brand-promotions\"")))
                .andExpect(content().string(containsString("id=\"page-brand-promotions\"")))
                .andExpect(content().string(containsString("ew-brand-promotions.js")));

        mvc.perform(get("/js/professional-brands-bridge.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/professional/brand-promotions")))
                .andExpect(content().string(containsString("/api/v1/brand/direct-hire/professional")));

        mvc.perform(get("/dashboard.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ew-dashboard-ops.js")));

        mvc.perform(get("/js/ew-dashboard-ops.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<option value=\"SENT\" selected>SENT</option>")));
    }

    @Test
    void verifySummaryFix2BrandDirectHireAndCreatorWorkflowEndToEnd() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String brandEmail = ("brand-dh-" + suffix + "@brand.test").toLowerCase();
        String infEmail = ("inf-dh-" + suffix + "@pro.test").toLowerCase();
        String infDeclineEmail = ("inf-dec-" + suffix + "@pro.test").toLowerCase();

        UserAccount brandUser = new UserAccount("Brand Owner", brandEmail, "Pass@123", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser.setEmailVerified(true);
        brandUser = userRepo.save(brandUser);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Nova Skin " + suffix);
        brand.setAccountEmail(brandEmail);
        brand.setPlanType(PlanType.BRAND_AGENCY);
        brand.setSubscriptionTier(PlanType.BRAND_AGENCY);
        brand = brandRepo.save(brand);
        long brandId = brand.getId();

        UserAccount influencer = new UserAccount("Aarav Creator", infEmail, "Pass@123", UserRole.INFLUENCER);
        influencer.setVerificationStatus(VerificationStatus.APPROVED);
        influencer.setEmailVerified(true);
        influencer = userRepo.save(influencer);

        UserAccount otherCreator = new UserAccount("Meera Creator", infDeclineEmail, "Pass@123", UserRole.INFLUENCER);
        otherCreator.setVerificationStatus(VerificationStatus.APPROVED);
        otherCreator.setEmailVerified(true);
        otherCreator = userRepo.save(otherCreator);

        MockHttpSession brandSession = login("/api/v1/brand/auth/sign-in", brandEmail, "Pass@123");
        MockHttpSession infSession = login("/api/auth/influencer/login", infEmail, "Pass@123");
        MockHttpSession otherSession = login("/api/auth/influencer/login", infDeclineEmail, "Pass@123");

        // Brand creates a Direct Hire campaign with 1 slot for full escrow/payout flow + 2nd campaign for decline flow
        MvcResult campRes = mvc.perform(post("/api/v1/brand/direct-hire/brands/" + brandId + "/campaigns")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Monsoon Creator Sprint",
                                  "description":"Direct hire test campaign",
                                  "shootType":"Digital Reel",
                                  "location":"Mumbai",
                                  "deliverables":"2 Instagram Reels",
                                  "slots":[
                                    {"roleTitle":"Lead Creator","skillCategory":"INFLUENCER","headcountNeeded":1,"rateInr":25000,"rateType":"FIXED","usageRights":"Digital 6M"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long campaignId = objectMapper.readTree(campRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult slotsRes = mvc.perform(get("/api/v1/brand/direct-hire/campaigns/" + campaignId + "/slots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn();
        long slot1Id = objectMapper.readTree(slotsRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        MvcResult camp2Res = mvc.perform(post("/api/v1/brand/direct-hire/brands/" + brandId + "/campaigns")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Decline Flow Sprint",
                                  "description":"Second campaign for decline offer verification",
                                  "shootType":"Static Ad",
                                  "location":"Delhi",
                                  "slots":[
                                    {"roleTitle":"Co-Creator","skillCategory":"INFLUENCER","headcountNeeded":1,"rateInr":15000,"rateType":"FIXED","usageRights":"Digital 6M"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long campaign2Id = objectMapper.readTree(camp2Res.getResponse().getContentAsString()).get("id").asLong();
        long slot2Id = objectMapper.readTree(
                mvc.perform(get("/api/v1/brand/direct-hire/campaigns/" + campaign2Id + "/slots"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString())
                .get(0).get("id").asLong();

        // Influencer can express interest via /api/workflow/brand-campaigns/{id}/interest (previously blocked for INFLUENCER)
        mvc.perform(post("/api/workflow/brand-campaigns/" + campaignId + "/interest")
                        .session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.message").value("Interest sent to brand!"));

        // Influencer sees campaign slots in Direct Hire opportunities and applies (session sets professionalId)
        mvc.perform(get("/api/v1/brand/direct-hire/professional/opportunities").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.campaignId == " + campaignId + ")].title", hasItem("Monsoon Creator Sprint")));

        MvcResult app1Res = mvc.perform(post("/api/v1/brand/direct-hire/slots/" + slot1Id + "/apply")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proposedQuoteInr\":24000,\"auditionSubmission\":\"Reel showcase link\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.professionalId").value(influencer.getId()))
                .andReturn();
        long app1Id = objectMapper.readTree(app1Res.getResponse().getContentAsString()).get("id").asLong();

        MvcResult app2Res = mvc.perform(post("/api/v1/brand/direct-hire/slots/" + slot2Id + "/apply")
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proposedQuoteInr\":14000,\"auditionSubmission\":\"Co-creator pitch\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long app2Id = objectMapper.readTree(app2Res.getResponse().getContentAsString()).get("id").asLong();

        // Brand shortlists and sends offers to both
        mvc.perform(put("/api/v1/brand/direct-hire/applications/" + app1Id + "/status?status=SHORTLISTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));

        mvc.perform(post("/api/v1/brand/direct-hire/applications/" + app1Id + "/send-offer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractStatus").value("OFFER_GENERATED"));

        mvc.perform(post("/api/v1/brand/direct-hire/applications/" + app2Id + "/send-offer"))
                .andExpect(status().isOk());

        // Influencer cannot accept otherCreator's offer (403 ownership enforcement)
        mvc.perform(post("/api/v1/brand/direct-hire/applications/" + app2Id + "/accept-offer").session(infSession))
                .andExpect(status().isForbidden());

        // Other creator declines offer
        mvc.perform(post("/api/v1/brand/direct-hire/applications/" + app2Id + "/decline-offer").session(otherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.contractStatus").value("CANCELLED"));

        // Primary influencer views /professional/applications & accepts offer
        MvcResult myAppsRes = mvc.perform(get("/api/v1/brand/direct-hire/professional/applications").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].applicationId").value(app1Id))
                .andExpect(jsonPath("$[0].status").value("OFFER_SENT"))
                .andExpect(jsonPath("$[0].contract.contractStatus").value("OFFER_GENERATED"))
                .andReturn();
        long contractId = objectMapper.readTree(myAppsRes.getResponse().getContentAsString())
                .get(0).get("contract").get("id").asLong();

        mvc.perform(post("/api/v1/brand/direct-hire/applications/" + app1Id + "/accept-offer").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractStatus").value("SIGNED_BY_PROFESSIONAL"));

        // Brand funds escrow, influencer submits deliverable, brand approves payout
        mvc.perform(post("/api/v1/brand/direct-hire/campaigns/" + campaignId + "/fund-escrow")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"DEMO_ESCROW\"}"))
                .andExpect(status().isOk());

        MvcResult delivRes = mvc.perform(post("/api/v1/brand/direct-hire/deliverables")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"directContractId\":" + contractId + ",\"campaignId\":" + campaignId
                                + ",\"milestoneTitle\":\"Final Cut\",\"fileUrl\":\"https://cdn.test/reel.mp4\",\"submissionNotes\":\"Uploaded\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long delivId = objectMapper.readTree(delivRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/v1/brand/direct-hire/deliverables/" + delivId + "/approve-payout")
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payoutReleased").value(true));

        List<PlatformPaymentRecord> payments = paymentRecordRepo.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc(
                "BRAND_DIRECT_HIRE", delivId);
        assertEquals(1, payments.size());
        assertEquals(brandUser.getId(), payments.get(0).getPayer().getId());
        assertEquals(influencer.getId(), payments.get(0).getReceiver().getId());
        assertEquals("PAID", payments.get(0).getPaymentStatus());

        List<Notification> brandNotes = brandNotificationRepo.findAll().stream()
                .filter(n -> Long.valueOf(brandId).equals(n.getBrandId()))
                .toList();
        assertFalse(brandNotes.isEmpty(), "Expected brand notifications for direct hire actions");

        List<VendorNotification> infNotes = proNotificationRepo.findByRecipientOrderByCreatedAtDesc(influencer);
        assertFalse(infNotes.isEmpty(), "Expected professional notifications for direct hire actions");
    }

    @Test
    void verifySummaryFix3BulkAuditionInfluencerBridgeAndMultiProfileMatching() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String studioEmail = ("studio-fix3-" + suffix + "@cast.test").toLowerCase();
        String infEmail = ("inf-fix3-" + suffix + "@pro.test").toLowerCase();

        UserAccount studioUser = new UserAccount("Horizon Studio", studioEmail, "Pass@123", UserRole.CASTING);
        studioUser.setOrganizationName("Horizon Studio " + suffix);
        studioUser.setVerificationStatus(VerificationStatus.APPROVED);
        studioUser.setEmailVerified(true);
        studioUser = userRepo.save(studioUser);
        CastingCompany company = portalBridgeService.ensureCastingCompanyForUser(studioUser, "Pass@123");
        company.setActivePassCode("PASS_3_SUBSCRIPTION");
        company.setActivePassName("Subscription Pass");
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
        company.setAuditionInvitesTotal(100);
        company = castingCompanyRepo.save(company);

        UserAccount infUser = new UserAccount("Kabir Influencer", infEmail, "Pass@123", UserRole.INFLUENCER);
        infUser.setProfessionalCategory("Influencer");
        infUser.setVerificationStatus(VerificationStatus.APPROVED);
        infUser.setEmailVerified(true);
        infUser = userRepo.save(infUser);

        // Two distinct ArtistProfile rows sharing the same influencer email
        ArtistProfile profile1 = new ArtistProfile();
        profile1.setFullName("Kabir Influencer");
        profile1.setCategory("Influencer");
        profile1.setGender("Male");
        profile1.setAge(25);
        profile1.setCity("Mumbai");
        profile1.setAgencyName("Independent");
        profile1.setExpertise("Professional");
        profile1.setLanguages("Hindi, English");
        profile1.setEmail(infEmail);
        profile1.setPhone("+91 9800001111");
        profile1.setAvatarUrl("");
        final Long profile1Id = artistRepo.save(profile1).getId();

        ArtistProfile profile2 = new ArtistProfile();
        profile2.setFullName("Kabir Actor Secondary");
        profile2.setCategory("Actor");
        profile2.setGender("Male");
        profile2.setAge(25);
        profile2.setCity("Mumbai");
        profile2.setAgencyName("Independent");
        profile2.setExpertise("Professional");
        profile2.setLanguages("Hindi, English");
        profile2.setEmail(infEmail);
        profile2.setPhone("+91 9800001112");
        profile2.setAvatarUrl("");
        final Long profile2Id = artistRepo.save(profile2).getId();

        MockHttpSession studioSession = login("/api/auth/casting/login", studioEmail, "Pass@123");
        MockHttpSession infSession = login("/api/auth/influencer/login", infEmail, "Pass@123");

        // 1. bulkAction("INVITE_AUDITION") rejects when company has 0 CastingProjects
        mvc.perform(post("/api/dashboard/artists/bulk-action")
                        .session(studioSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"INVITE_AUDITION\",\"artistIds\":[" + profile1Id + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Create at least one Casting Project")));

        // 2. Create project, then bulkAction("INVITE_AUDITION") creates both ProjectApplication + AuditionSchedule
        CastingProject project = new CastingProject();
        project.setCompanyId(company.getId());
        project.setProjectTitle("Metro Chronicles " + suffix);
        project.setProjectType("Web Series");
        project.setProductionHouseName(company.getCompanyName());
        project.setCastingCompanyName(company.getCompanyName());
        project.setProjectDetails("Audition requirement");
        project.setProjectLanguage("Hindi");
        project.setProjectStage("Casting Open");
        project.setTargetCategory("Influencer");
        project.setStatus("ACTIVE");
        project = castingProjectRepo.save(project);
        long projectId = project.getId();

        mvc.perform(post("/api/dashboard/artists/bulk-action")
                        .session(studioSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"INVITE_AUDITION\",\"artistIds\":[" + profile1Id + "],\"projectId\":" + projectId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", containsString("Invited 1 artist(s)")));

        CastingCompany updatedCompany = castingCompanyRepo.findById(company.getId()).orElseThrow();
        assertEquals(1, updatedCompany.getAuditionInvitesUsed());

        List<ProjectApplication> apps = applicationRepo.findAll().stream()
                .filter(a -> projectId == a.getProjectId() && profile1Id.equals(a.getArtistId()))
                .toList();
        assertEquals(1, apps.size());
        assertEquals("INVITED", apps.get(0).getStatus());

        List<AuditionSchedule> schedules = auditionScheduleRepo.findAll().stream()
                .filter(s -> projectId == s.getProjectId() && profile1Id.equals(s.getArtistId()))
                .toList();
        assertEquals(1, schedules.size());
        assertEquals("SCHEDULED", schedules.get(0).getStatus());

        // 3. Role offer attached to secondary ArtistProfile (profile2) is visible & actionable by influencer
        ProjectApplication secondaryApp = new ProjectApplication();
        secondaryApp.setProjectId(projectId);
        secondaryApp.setArtistId(profile2Id);
        secondaryApp.setRoleName("Special Cameo");
        secondaryApp.setStatus("OFFER_SENT");
        secondaryApp = applicationRepo.save(secondaryApp);

        ActorOffer offer = new ActorOffer();
        offer.setCompanyId(company.getId());
        offer.setProjectId(projectId);
        offer.setApplicationId(secondaryApp.getId());
        offer.setArtistId(profile2Id);
        offer.setRoleName("Special Cameo");
        offer.setRemuneration(new BigDecimal("45000"));
        offer.setStatus("OFFER_SENT");
        offer.setCreatedAt(LocalDateTime.now());
        offer = actorOfferRepo.save(offer);

        mvc.perform(get("/api/professional/audition-invitations").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectId == " + projectId + ")]", hasSize(greaterThanOrEqualTo(1))));

        mvc.perform(get("/api/professional/casting/offers").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + offer.getId() + ")].roleName", hasItem("Special Cameo")));

        // 4. Unified platform chat contacts connect Casting <-> Influencer
        mvc.perform(get("/api/platform/messages/contacts").session(studioSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(infUser.getId().intValue())));

        final Long studioUserId = studioUser.getId();
        mvc.perform(get("/api/platform/messages/contacts").session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(studioUserId.intValue())));
    }
}
