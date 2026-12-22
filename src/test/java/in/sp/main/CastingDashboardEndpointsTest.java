package in.sp.main;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.Event;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.EventRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import in.sp.main.controller.SubscriptionController;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.entity.SubscriptionPass;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.repository.SubscriptionPassRepository;
import in.sp.main.service.DataSeedService;
import in.sp.main.service.PasswordService;
import in.sp.main.service.SessionAuthHelper;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
class CastingDashboardEndpointsTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private CastingCompanyRepository companyRepo;

    @Autowired
    private ArtistProfileRepository artistRepo;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private DataSeedService seedService;

    @Autowired
    private UserAccountRepository userAccountRepo;

    @Autowired
    private VendorNotificationRepository vendorNotificationRepo;

    @Autowired
    private CastingProjectRepository projectRepo;

    @Autowired
    private ProjectApplicationRepository appRepo;

    @Autowired
    private EventRepository eventRepo;

    @Autowired
    private SubscriptionController subscriptionController;

    @Autowired
    private SubscriptionPassRepository subscriptionPassRepo;

    @Test
    @Transactional
    void verifyStaticAssetsAndDashboardEndpoints() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Static dashboard resources resolve cleanly
        mockMvc.perform(get("/dashboard.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ew-dashboard-ops.js")));
        mockMvc.perform(get("/js/ew-dashboard-ops.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/ew-cast-board.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/ew-dashboard.js")).andExpect(status().isOk());

        // 2. Create isolated transactional Casting Company & Artist fixtures and authenticate
        CastingCompany company = new CastingCompany();
        company.setRepresentativeName("Test Casting Director " + suffix);
        company.setCompanyName("Test Casting Studio " + suffix);
        company.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
        company.setCompanyEmail("casting-" + suffix + "@example.org");
        company.setContactNumber("+91 9820000001");
        company.setPasswordHash(passwordService.hash("Test@1234"));
        company.setCompanyAddress("Plot 10, Test Road");
        company.setCity("Mumbai");
        company.setState("Maharashtra");
        company.setCountry("India");
        company.setCompanyDescription("Isolated test casting studio");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company.setVerifiedBadge(true);
        company.setActivePassCode("PASS_3_SUBSCRIPTION");
        company.setActivePassName("Subscription Pass");
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
        company.setContactViewsTotal(500);
        company.setPortfolioViewsTotal(1000);
        company.setAuditionInvitesTotal(500);
        company = companyRepo.save(company);
        seedService.createDefaultFolders(company.getId());

        ArtistProfile testArtist = new ArtistProfile();
        testArtist.setFullName("Test Performer " + suffix);
        testArtist.setCategory("Actor");
        testArtist.setGender("Any");
        testArtist.setAge(25);
        testArtist.setCity("Mumbai");
        testArtist.setAgencyName("Independent");
        testArtist.setExpertise("Professional");
        testArtist.setLanguages("Hindi, English");
        testArtist.setBio("Transactional test performer");
        testArtist.setEmail("artist-" + suffix + "@example.org");
        testArtist.setPhone("+91 9820000002");
        testArtist.setAvatarUrl("");
        testArtist.setSkills("Acting, Screen Test");
        testArtist.setHasVideo(false);
        testArtist = artistRepo.save(testArtist);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + company.getCompanyEmail() + "\",\"password\":\"Test@1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(SessionAuthHelper.ROLE_COMPANY))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertNotNull(session);

        // 3. Verify RecruiterDashboardController endpoints
        mockMvc.perform(get("/api/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActorsCount").isNumber())
                .andExpect(jsonPath("$.activeProjectsCount").isNumber())
                .andExpect(jsonPath("$.totalApplicationsCount").isNumber())
                .andExpect(jsonPath("$.upcomingAuditionsCount").isNumber())
                .andExpect(jsonPath("$.shortlistedCount").isNumber())
                .andExpect(jsonPath("$.selectedCount").isNumber())
                .andExpect(jsonPath("$.recentActivities").isArray())
                .andExpect(jsonPath("$.chartData.monthlyActivity").isArray())
                .andExpect(jsonPath("$.chartData.applicationsByStatus").exists());

        mockMvc.perform(get("/api/dashboard/projects").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/dashboard/applications").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applications").isArray())
                .andExpect(jsonPath("$.statusCounts").exists());

        mockMvc.perform(post("/api/dashboard/artists/search")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skills\":\"Acting\",\"verifiedOnly\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artists").isArray());

        mockMvc.perform(get("/api/dashboard/artists/recommended").param("type", "AI_MATCH").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artists").isArray())
                .andExpect(jsonPath("$.projects").isArray());

        // 4. Verify CastingOperationsController endpoints
        mockMvc.perform(get("/api/dashboard/ops/auditions").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditions").isArray())
                .andExpect(jsonPath("$.stats").exists());

        mockMvc.perform(get("/api/dashboard/ops/compare").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compared").isArray())
                .andExpect(jsonPath("$.availableArtists").isArray());

        mockMvc.perform(get("/api/dashboard/ops/selection/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortlisted").isArray())
                .andExpect(jsonPath("$.selected").isArray())
                .andExpect(jsonPath("$.backups").isArray());

        mockMvc.perform(get("/api/dashboard/ops/messages").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isArray());

        mockMvc.perform(get("/api/dashboard/ops/reports").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actorReport").exists())
                .andExpect(jsonPath("$.projectReport").isArray())
                .andExpect(jsonPath("$.auditionReport").exists())
                .andExpect(jsonPath("$.selectionReport").isArray())
                .andExpect(jsonPath("$.financialSummary").exists());

        mockMvc.perform(get("/api/dashboard/ops/reports/export-excel").session(session))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".xls")));

        MvcResult pdfRes = mockMvc.perform(get("/api/dashboard/ops/reports/export-pdf").session(session))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        String pdfHeader = new String(pdfRes.getResponse().getContentAsByteArray(), 0,
                Math.min(5, pdfRes.getResponse().getContentAsByteArray().length), StandardCharsets.US_ASCII);
        assertTrue(pdfHeader.startsWith("%PDF"), "Expected valid PDF binary header");

        mockMvc.perform(get("/api/dashboard/ops/team").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members").isArray());

        mockMvc.perform(get("/api/dashboard/ops/contracts").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contracts").isArray());

        mockMvc.perform(get("/api/dashboard/ops/expenses").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses").isArray())
                .andExpect(jsonPath("$.summary").exists());

        // 5. Verify CC cannot create projects on server (403), then verify legacy Project update/status/ops lifecycle (rolled back cleanly by @Transactional)
        mockMvc.perform(multipart("/api/dashboard/projects")
                        .session(session)
                        .param("projectTitle", "Integration Verification Call")
                        .param("projectType", "Feature Film")
                        .param("productionHouseName", "Test Banner Productions")
                        .param("castingCompanyName", company.getCompanyName())
                        .param("projectDetails", "Automated endpoint verification call")
                        .param("projectLanguage", "Hindi")
                        .param("projectStage", "Casting Open")
                        .param("targetCategory", "Actor"))
                .andExpect(status().isForbidden());

        CastingProject legacyProj = new CastingProject();
        legacyProj.setCompanyId(company.getId());
        legacyProj.setProjectTitle("Integration Verification Call");
        legacyProj.setProjectType("Feature Film");
        legacyProj.setProductionHouseName("Test Banner Productions");
        legacyProj.setCastingCompanyName(company.getCompanyName());
        legacyProj.setProjectDetails("Automated endpoint verification call");
        legacyProj.setProjectLanguage("Hindi");
        legacyProj.setProjectStage("Casting Open");
        legacyProj.setTargetCategory("Actor");
        legacyProj.setProjectSource("LEGACY_CC");
        legacyProj.setStatus("ACTIVE");
        long createdProjectId = projectRepo.save(legacyProj).getId();

        mockMvc.perform(put("/api/dashboard/projects/" + createdProjectId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectTitle\":\"Updated Verification Call\",\"budget\":\"Rs. 25,000/day\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.projectTitle").value("Updated Verification Call"));

        mockMvc.perform(patch("/api/dashboard/projects/" + createdProjectId + "/status")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.status").value("PAUSED"));

        // Verify audition schedule + team CRUD + expense + verification roundtrips against temporary project
        long sampleArtistId = testArtist.getId();

        MvcResult audCreateRes = mockMvc.perform(post("/api/dashboard/ops/auditions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + createdProjectId + ",\"artistId\":" + sampleArtistId
                                + ",\"auditionMode\":\"Online\",\"auditionTime\":\"02:30 PM\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long audId = extractFirstId(audCreateRes.getResponse().getContentAsString());

        mockMvc.perform(delete("/api/dashboard/ops/auditions/" + audId).session(session))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/dashboard/projects/" + createdProjectId).session(session))
                .andExpect(status().isOk());

        MvcResult teamCreateRes = mockMvc.perform(post("/api/dashboard/ops/team")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Test Coordinator\",\"email\":\"coord-test@example.in\",\"password\":\"TeamPass123!\",\"roleTitle\":\"Casting Coordinator\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long teamId = extractFirstId(teamCreateRes.getResponse().getContentAsString());

        mockMvc.perform(put("/api/dashboard/ops/team/" + teamId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(delete("/api/dashboard/ops/team/" + teamId).session(session))
                .andExpect(status().isOk());
    }

    @Test
    @Transactional
    void verifyActorAndInfluencerFiltersAcrossCastingDashboard() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany company = new CastingCompany();
        company.setRepresentativeName("Dir " + suffix);
        company.setCompanyName("Filter Studio " + suffix);
        company.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
        company.setCompanyEmail("filter-cast-" + suffix + "@example.org");
        company.setContactNumber("+91 9820001111");
        company.setPasswordHash(passwordService.hash("Test@1234"));
        company.setCompanyAddress("Mumbai");
        company.setCity("Mumbai");
        company.setState("Maharashtra");
        company.setCountry("India");
        company.setCompanyDescription("Filter test studio");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company.setVerifiedBadge(true);
        company.setActivePassCode("PASS_3_SUBSCRIPTION");
        company.setActivePassName("Subscription Pass");
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
        company.setContactViewsTotal(500);
        company.setPortfolioViewsTotal(1000);
        company.setAuditionInvitesTotal(500);
        company = companyRepo.save(company);
        seedService.createDefaultFolders(company.getId());

        UserAccount actorAcc = new UserAccount("Actor Filter " + suffix, "act-f-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        userAccountRepo.save(actorAcc);
        UserAccount infAcc = new UserAccount("Inf Filter " + suffix, "inf-f-" + suffix + "@example.org", "Secret123!", UserRole.INFLUENCER);
        userAccountRepo.save(infAcc);

        ArtistProfile actorProf = new ArtistProfile();
        actorProf.setFullName("Actor Filter " + suffix);
        actorProf.setCategory("Actor");
        actorProf.setGender("Male");
        actorProf.setAge(27);
        actorProf.setCity("Mumbai");
        actorProf.setAgencyName("Independent");
        actorProf.setExpertise("Professional");
        actorProf.setLanguages("Hindi, English");
        actorProf.setEmail(actorAcc.getEmail());
        actorProf.setPhone("+91 9820002221");
        actorProf.setAvatarUrl("");
        actorProf.setPlatinumTier(true);
        actorProf = artistRepo.save(actorProf);

        ArtistProfile infProf = new ArtistProfile();
        infProf.setFullName("Inf Filter " + suffix);
        infProf.setCategory("Influencer");
        infProf.setGender("Female");
        infProf.setAge(24);
        infProf.setCity("Mumbai");
        infProf.setAgencyName("Independent");
        infProf.setExpertise("Professional");
        infProf.setLanguages("Hindi, English");
        infProf.setEmail(infAcc.getEmail());
        infProf.setPhone("+91 9820002222");
        infProf.setAvatarUrl("");
        infProf.setPlatinumTier(true);
        infProf = artistRepo.save(infProf);

        CastingProject proj = new CastingProject();
        proj.setCompanyId(company.getId());
        proj.setProjectTitle("Filter Movie " + suffix);
        proj.setProjectType("Feature Film");
        proj.setProductionHouseName(company.getCompanyName());
        proj.setCastingCompanyName(company.getCompanyName());
        proj.setProjectDetails("Details");
        proj.setProjectLanguage("Hindi");
        proj.setProjectStage("Casting Open");
        proj.setTargetCategory("Actor");
        proj.setStatus("ACTIVE");
        proj = projectRepo.save(proj);

        ProjectApplication actorApp = new ProjectApplication();
        actorApp.setProjectId(proj.getId());
        actorApp.setArtistId(actorProf.getId());
        actorApp.setRoleName("Lead");
        actorApp.setStatus("SHORTLISTED");
        appRepo.save(actorApp);

        ProjectApplication infApp = new ProjectApplication();
        infApp.setProjectId(proj.getId());
        infApp.setArtistId(infProf.getId());
        infApp.setRoleName("Promo Face");
        infApp.setStatus("SHORTLISTED");
        appRepo.save(infApp);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + company.getCompanyEmail() + "\",\"password\":\"Test@1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);

        // Save both into folders
        mockMvc.perform(post("/api/dashboard/folders/toggle/" + actorProf.getId()).session(session)).andExpect(status().isOk());
        mockMvc.perform(post("/api/dashboard/folders/toggle/" + infProf.getId()).session(session)).andExpect(status().isOk());

        // Search Artists filter
        mockMvc.perform(post("/api/dashboard/artists/search").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"professionalType\":\"INFLUENCER\",\"keyword\":\"" + suffix + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artists.length()").value(1))
                .andExpect(jsonPath("$.artists[0].id").value(infProf.getId()))
                .andExpect(jsonPath("$.artists[0].professionalType").value("INFLUENCER"));

        mockMvc.perform(post("/api/dashboard/artists/search").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"professionalType\":\"ACTOR\",\"keyword\":\"" + suffix + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artists.length()").value(1))
                .andExpect(jsonPath("$.artists[0].id").value(actorProf.getId()))
                .andExpect(jsonPath("$.artists[0].professionalType").value("ACTOR"));

        // Applications filter
        mockMvc.perform(get("/api/dashboard/applications").session(session)
                        .param("projectId", String.valueOf(proj.getId()))
                        .param("professionalType", "INFLUENCER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applications.length()").value(1))
                .andExpect(jsonPath("$.applications[0].artist.id").value(infProf.getId()));

        // Folders (Saved Artists) filter
        mockMvc.perform(get("/api/dashboard/folders").session(session)
                        .param("professionalType", "ACTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artists[?(@.id==" + actorProf.getId() + ")]").isNotEmpty())
                .andExpect(jsonPath("$.artists[?(@.id==" + infProf.getId() + ")]").isEmpty());

        // Recommended filter
        mockMvc.perform(get("/api/dashboard/artists/recommended").session(session)
                        .param("tier", "PLATINUM")
                        .param("professionalType", "INFLUENCER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artists[?(@.id==" + infProf.getId() + ")]").isNotEmpty())
                .andExpect(jsonPath("$.artists[?(@.id==" + actorProf.getId() + ")]").isEmpty());

        // Selection / Shortlisted summary filter
        mockMvc.perform(get("/api/dashboard/ops/selection/summary").session(session)
                        .param("projectId", String.valueOf(proj.getId()))
                        .param("professionalType", "INFLUENCER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortlisted.length()").value(1))
                .andExpect(jsonPath("$.shortlisted[0].artistId").value(infProf.getId()));

        // Cast Actors Hub filter
        mockMvc.perform(get("/api/dashboard/ops/cast-actors-hub").session(session)
                        .param("projectId", String.valueOf(proj.getId()))
                        .param("professionalType", "ACTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actors.length()").value(1))
                .andExpect(jsonPath("$.actors[0].artistId").value(actorProf.getId()));

        // Auditions filter
        mockMvc.perform(post("/api/dashboard/ops/auditions").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + proj.getId() + ",\"artistId\":" + infProf.getId() + ",\"auditionMode\":\"Online\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/dashboard/ops/auditions").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + proj.getId() + ",\"artistId\":" + actorProf.getId() + ",\"auditionMode\":\"Online\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/dashboard/ops/auditions").session(session)
                        .param("projectId", String.valueOf(proj.getId()))
                        .param("professionalType", "INFLUENCER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditions.length()").value(1))
                .andExpect(jsonPath("$.auditions[0].artistId").value(infProf.getId()));

        // History endpoint: Portfolio view + Contact unlock logged cleanly with viewCounts & searchHistory
        mockMvc.perform(post("/api/dashboard/artists/" + infProf.getId() + "/view-portfolio").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/dashboard/artists/" + actorProf.getId() + "/unlock-contact").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/transactions").session(session)
                        .param("viewType", "ALL")
                        .param("tier", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewCounts.portfolioViews").value(1))
                .andExpect(jsonPath("$.viewCounts.contactViews").value(1))
                .andExpect(jsonPath("$.viewedItems.length()").value(2))
                .andExpect(jsonPath("$.searchHistory").isArray())
                .andExpect(jsonPath("$.expensePayments").isArray());

        // Specialized actor role types filter (Fresh Face, Senior Artist, Model, Villain, Comedian, Supporting Actor)
        String specTag = "RoleSpec" + suffix;
        java.util.Map<String, ArtistProfile> specProfiles = new java.util.LinkedHashMap<>();
        Object[][] specRows = new Object[][]{
                {"FRESH_FACE", "Fresh Face " + specTag, "Actor", "Fresh Face, Romantic", "Fresher (0-1 years)", 21},
                {"SENIOR_ARTIST", "Senior Veteran " + specTag, "Actor", "Senior Artist, Character", "Professional", 52},
                {"VILLAIN", "Villain Star " + specTag, "Actor", "Villain, Action", "Professional", 35},
                {"COMEDIAN", "Comedy King " + specTag, "Actor", "Comedian", "Intermediate (1-3 years)", 29},
                {"SUPPORTING_ACTOR", "Side Actor " + specTag, "Actor", "Side Actor, Supporting", "Intermediate (1-3 years)", 31},
                {"MODEL", "Runway Model " + specTag, "Model", "Commercial Model", "Professional", 23}
        };
        for (int idx = 0; idx < specRows.length; idx++) {
            Object[] row = specRows[idx];
            ArtistProfile p = new ArtistProfile();
            p.setFullName((String) row[1]);
            p.setCategory((String) row[2]);
            p.setSecondaryRoles((String) row[3]);
            p.setExpertise((String) row[4]);
            p.setAge((Integer) row[5]);
            p.setGender("Male");
            p.setCity("Mumbai");
            p.setAgencyName("Independent");
            p.setLanguages("Hindi, English");
            p.setAvatarUrl("");
            p.setEmail("spec-" + idx + "-" + suffix + "@example.org");
            p.setPhone("+91 98200033" + idx + "0");
            specProfiles.put((String) row[0], artistRepo.save(p));
        }

        for (java.util.Map.Entry<String, ArtistProfile> entry : specProfiles.entrySet()) {
            mockMvc.perform(post("/api/dashboard/artists/search").session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"professionalType\":\"" + entry.getKey() + "\",\"keyword\":\"" + specTag + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.artists.length()").value(1))
                    .andExpect(jsonPath("$.artists[0].id").value(entry.getValue().getId()));
        }

        // Expertise partial matching ("Fresher" matches "Fresher (0-1 years)")
        mockMvc.perform(post("/api/dashboard/artists/search").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"professionalType\":\"FRESH_FACE\",\"expertise\":\"Fresher\",\"keyword\":\"" + specTag + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artists.length()").value(1))
                .andExpect(jsonPath("$.artists[0].id").value(specProfiles.get("FRESH_FACE").getId()));
    }

    @Test
    @Transactional
    void verifyMarketDiscountedPassesAndTierGating() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany company = new CastingCompany();
        company.setRepresentativeName("Tier Guard " + suffix);
        company.setCompanyName("Tier Studio " + suffix);
        company.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
        company.setCompanyEmail("tier-" + suffix + "@example.org");
        company.setContactNumber("+91 9820000011");
        company.setPasswordHash(passwordService.hash("Test@1234"));
        company.setCompanyAddress("Bandra");
        company.setCity("Mumbai");
        company.setState("Maharashtra");
        company.setCountry("India");
        company.setCompanyDescription("Subscription tier test studio");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company.setVerifiedBadge(true);
        company.setActivePassCode("PASS_1_CONTACT");
        company.setActivePassName("Contact View Pass");
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(LocalDate.now().plusMonths(1));
        company.setContactViewsTotal(65);
        company.setPortfolioViewsTotal(200);
        company.setAuditionInvitesTotal(75);
        company.setProjectPromotionsRemaining(0);
        company = companyRepo.save(company);

        CastingProject proj = new CastingProject();
        proj.setCompanyId(company.getId());
        proj.setProjectTitle("Tier Gate Feature " + suffix);
        proj.setProjectType("Feature Film");
        proj.setProductionHouseName(company.getCompanyName());
        proj.setCastingCompanyName(company.getCompanyName());
        proj.setProjectDetails("Subscription gating test project");
        proj.setProjectLanguage("Hindi");
        proj.setProjectStage("Pre-production");
        proj.setTargetCategory("Actor");
        proj.setPostedDate(LocalDate.now());
        proj.setStatus("ACTIVE");
        proj = projectRepo.save(proj);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthHelper.SESSION_ROLE, SessionAuthHelper.ROLE_COMPANY);
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, company.getId());

        // 1. Verify market-benchmarked (-10% reduced) pricing & quotas
        mockMvc.perform(get("/api/subscription/passes").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passes[0].passCode").value("PASS_1_CONTACT"))
                .andExpect(jsonPath("$.passes[0].basePriceInr").value(3150))
                .andExpect(jsonPath("$.passes[0].contactViewsLimit").value(65))
                .andExpect(jsonPath("$.passes[1].passCode").value("PASS_2_PROMOTION"))
                .andExpect(jsonPath("$.passes[1].basePriceInr").value(4050))
                .andExpect(jsonPath("$.passes[1].projectPromotionQuota").value(1))
                .andExpect(jsonPath("$.passes[2].passCode").value("PASS_3_SUBSCRIPTION"))
                .andExpect(jsonPath("$.passes[2].basePriceInr").value(13500))
                .andExpect(jsonPath("$.passes[2].projectPromotionQuota").value(2));

        // 2. Pass 1 capabilities & 402 gating on Pass 2/3 features
        mockMvc.perform(get("/api/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.planCapabilities.tierLevel").value(1))
                .andExpect(jsonPath("$.company.planCapabilities.canPromoteProject").value(false))
                .andExpect(jsonPath("$.company.planCapabilities.canExportExcel").value(false))
                .andExpect(jsonPath("$.company.planCapabilities.canUseRecommended").value(false));

        mockMvc.perform(get("/api/dashboard/artists/recommended").session(session))
                .andExpect(status().isPaymentRequired());
        mockMvc.perform(get("/api/dashboard/artists/export-excel").session(session))
                .andExpect(status().isPaymentRequired());
        mockMvc.perform(post("/api/dashboard/projects/" + proj.getId() + "/promote").session(session))
                .andExpect(status().isPaymentRequired());

        // 3. Upgrade to Pass 2 unlocks Recommended (Featured), Excel & Project Promotion, but keeps AI_MATCH gated to Pass 3
        company.setActivePassCode("PASS_2_PROMOTION");
        company.setActivePassName("Project Promotion Pass");
        company.setProjectPromotionsRemaining(1);
        companyRepo.save(company);

        mockMvc.perform(get("/api/dashboard/artists/recommended").param("tier", "FEATURED").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/artists/export-excel").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/dashboard/projects/" + proj.getId() + "/promote").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.promoted").value(true));
        mockMvc.perform(get("/api/dashboard/artists/recommended").param("tier", "AI_MATCH").session(session))
                .andExpect(status().isPaymentRequired());

        // 4. Expired subscription flips pass to inactive on overview and returns 402 Payment Required on actions
        company.setSubscriptionExpiry(LocalDate.now().minusDays(1));
        companyRepo.save(company);
        mockMvc.perform(get("/api/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.hasActivePass").value(false))
                .andExpect(jsonPath("$.company.subscriptionActive").value(false));
        mockMvc.perform(get("/api/dashboard/artists/export-excel").session(session))
                .andExpect(status().isPaymentRequired());
        mockMvc.perform(post("/api/dashboard/projects/" + proj.getId() + "/promote").session(session))
                .andExpect(status().isPaymentRequired());
    }

    @Test
    @Transactional
    void castingSubscriptionAndLandingExposeLivePlatformStats() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // Create approved Actor, Vendor, Investor, Organizer + Event, and Casting Company
        UserAccount actor = new UserAccount("Live Actor " + suffix, "live-act-" + suffix + "@example.org", "Test@1234", UserRole.ACTOR);
        actor.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepo.save(actor);

        UserAccount vendor = new UserAccount("Live Vendor " + suffix, "live-vnd-" + suffix + "@example.org", "Test@1234", UserRole.VENDOR);
        vendor.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepo.save(vendor);

        UserAccount investor = new UserAccount("Live Investor " + suffix, "live-inv-" + suffix + "@example.org", "Test@1234", UserRole.INVESTOR);
        investor.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepo.save(investor);

        UserAccount organizer = new UserAccount("Live Organizer " + suffix, "live-org-" + suffix + "@example.org", "Test@1234", UserRole.EVENT_MANAGEMENT);
        organizer.setVerificationStatus(VerificationStatus.APPROVED);
        organizer = userAccountRepo.save(organizer);

        Event ev = new Event();
        ev.setOrganizer(organizer);
        ev.setEventName("Live Casting Expo " + suffix);
        ev.setEventType("Film Festival");
        ev.setCity("Mumbai");
        ev.setEventDate(LocalDate.now().plusDays(14));
        ev.setStatus("PUBLISHED");
        eventRepo.save(ev);

        CastingCompany company = new CastingCompany();
        company.setRepresentativeName("Rep " + suffix);
        company.setCompanyName("Live Pass Studio " + suffix);
        company.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
        company.setCompanyEmail("live-cast-" + suffix + "@example.org");
        company.setContactNumber("+91 9820000088");
        company.setPasswordHash(passwordService.hash("Test@1234"));
        company.setCompanyAddress("Mumbai");
        company.setCity("Mumbai");
        company.setState("Maharashtra");
        company.setCountry("India");
        company.setCompanyDescription("Live stats verification studio");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company.setVerifiedBadge(true);
        company = companyRepo.save(company);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + company.getCompanyEmail() + "\",\"password\":\"Test@1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertNotNull(session);

        mockMvc.perform(get("/api/public/casting-live-stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actorsRegisteredCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.actorsAvailableCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.eventsAvailableCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.vendorsAvailableCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.investorsAvailableCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());

        mockMvc.perform(get("/api/public/landing-data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveStats.actorsRegisteredCount").isNumber())
                .andExpect(jsonPath("$.liveStats.eventsAvailableCount").isNumber())
                .andExpect(jsonPath("$.liveStats.vendorsAvailableCount").isNumber())
                .andExpect(jsonPath("$.liveStats.investorsAvailableCount").isNumber());

        mockMvc.perform(get("/api/subscription/passes").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveStats.actorsRegisteredCount").isNumber())
                .andExpect(jsonPath("$.liveStats.actorsAvailableCount").isNumber())
                .andExpect(jsonPath("$.liveStats.eventsAvailableCount").isNumber())
                .andExpect(jsonPath("$.liveStats.vendorsAvailableCount").isNumber())
                .andExpect(jsonPath("$.liveStats.investorsAvailableCount").isNumber());

        mockMvc.perform(get("/passes.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ls-actors-reg")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ls-investors-avail")));

        mockMvc.perform(get("/dashboards/casting.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("cl-actors-reg")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("cl-investors-avail")));
    }

    @Test
    @Transactional
    void verifyRoleBreakdownAndCastBoardKanbanWorkflow() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany company = new CastingCompany();
        company.setRepresentativeName("Board Director " + suffix);
        company.setCompanyName("Cast Board Studio " + suffix);
        company.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
        company.setCompanyEmail("board-" + suffix + "@example.org");
        company.setContactNumber("+91 9820004400");
        company.setPasswordHash(passwordService.hash("Test@1234"));
        company.setCompanyAddress("Film City");
        company.setCity("Mumbai");
        company.setState("Maharashtra");
        company.setCountry("India");
        company.setCompanyDescription("Cast board verification studio");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company.setVerifiedBadge(true);
        company.setActivePassCode("PASS_3_SUBSCRIPTION");
        company.setActivePassName("Subscription Pass");
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
        company.setContactViewsTotal(500);
        company.setPortfolioViewsTotal(1000);
        company.setAuditionInvitesTotal(500);
        company = companyRepo.save(company);
        seedService.createDefaultFolders(company.getId());

        CastingProject project = new CastingProject();
        project.setCompanyId(company.getId());
        project.setProjectTitle("Action Feature " + suffix);
        project.setProjectType("Feature Film");
        project.setProductionHouseName(company.getCompanyName());
        project.setCastingCompanyName(company.getCompanyName());
        project.setProjectDetails("Multi-role casting breakdown");
        project.setProjectLanguage("Hindi");
        project.setTargetCategory("Actor");
        project.setStatus("ACTIVE");
        project = projectRepo.save(project);

        ArtistProfile leadCandidate = new ArtistProfile();
        leadCandidate.setFullName("Lead Applicant " + suffix);
        leadCandidate.setCategory("Actor");
        leadCandidate.setGender("Male");
        leadCandidate.setAge(27);
        leadCandidate.setCity("Mumbai");
        leadCandidate.setAgencyName("Independent");
        leadCandidate.setExpertise("Professional");
        leadCandidate.setLanguages("Hindi, English");
        leadCandidate.setAvatarUrl("");
        leadCandidate.setEmail("lead-cb-" + suffix + "@example.org");
        leadCandidate.setPhone("+91 9820004401");
        leadCandidate = artistRepo.save(leadCandidate);

        UserAccount leadActorUser = new UserAccount("Lead Applicant " + suffix, "lead-cb-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        leadActorUser = userAccountRepo.save(leadActorUser);

        ArtistProfile villainCandidate = new ArtistProfile();
        villainCandidate.setFullName("Senior Villain " + suffix);
        villainCandidate.setCategory("Actor");
        villainCandidate.setGender("Male");
        villainCandidate.setAge(50);
        villainCandidate.setCity("Delhi");
        villainCandidate.setAgencyName("Independent");
        villainCandidate.setExpertise("Senior Artist");
        villainCandidate.setLanguages("Hindi");
        villainCandidate.setAvatarUrl("");
        villainCandidate.setEmail("villain-cb-" + suffix + "@example.org");
        villainCandidate.setPhone("+91 9820004402");
        villainCandidate = artistRepo.save(villainCandidate);

        ProjectApplication app = new ProjectApplication();
        app.setProjectId(project.getId());
        app.setArtistId(leadCandidate.getId());
        app.setRoleName("Actor");
        app.setStatus("SHORTLISTED");
        app = appRepo.save(app);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + company.getCompanyEmail() + "\",\"password\":\"Test@1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);

        // Save villainCandidate into folders so they show up in SAVED talent pool
        mockMvc.perform(post("/api/dashboard/folders/toggle/" + villainCandidate.getId()).session(session))
                .andExpect(status().isOk());

        // 1. Create named character roles with budget ranges & required counts
        MvcResult leadRoleRes = mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/requirements").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Vikram - Lead Hero\",\"actorType\":\"Lead Actor / Hero\",\"ageMin\":25,\"ageMax\":30,\"artistsRequiredCount\":1,\"remuneration\":50000,\"remunerationMax\":120000,\"remunerationBasis\":\"Per project\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.boardStage").value("OPEN"))
                .andExpect(jsonPath("$.remunerationMax").value(120000))
                .andReturn();
        long leadRoleId = extractFirstId(leadRoleRes.getResponse().getContentAsString());

        MvcResult villainRoleRes = mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/requirements").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Kaala - Villain\",\"actorType\":\"Villain / Antagonist\",\"ageMin\":40,\"ageMax\":60,\"artistsRequiredCount\":1,\"remuneration\":40000,\"remunerationMax\":90000}"))
                .andExpect(status().isCreated())
                .andReturn();
        long villainRoleId = extractFirstId(villainRoleRes.getResponse().getContentAsString());

        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/requirements").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Comic Sidekick\",\"actorType\":\"Comedian / Comedy Artist\",\"artistsRequiredCount\":2,\"remuneration\":15000,\"remunerationMax\":30000}"))
                .andExpect(status().isCreated());

        // 2. Load Cast Board: 3 OPEN roles, unassigned applicant + saved artist in talentPool
        mockMvc.perform(get("/api/dashboard/projects/" + project.getId() + "/cast-board").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalRoles").value(3))
                .andExpect(jsonPath("$.summary.openRoles").value(3))
                .andExpect(jsonPath("$.summary.totalSlotsRequired").value(4))
                .andExpect(jsonPath("$.talentPool[?(@.artistId==" + leadCandidate.getId() + ")]").isNotEmpty())
                .andExpect(jsonPath("$.talentPool[?(@.artistId==" + villainCandidate.getId() + ")]").isNotEmpty());

        // 3. Assign shortlisted applicant to Lead Hero -> moves role to IN_AUDITION
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + app.getId() + ",\"actingRequirementId\":" + leadRoleId + ",\"slotStatus\":\"INVITED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boardStage").value("IN_AUDITION"))
                .andExpect(jsonPath("$.slotStatus").value("INVITED"));

        // 4. Lock Lead Hero cast -> moves role to LOCKED and notifies actor
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + app.getId() + ",\"actingRequirementId\":" + leadRoleId + ",\"slotStatus\":\"SELECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boardStage").value("LOCKED"))
                .andExpect(jsonPath("$.slotStatus").value("SELECTED"))
                .andExpect(jsonPath("$.notified").value(true));

        assertTrue(vendorNotificationRepo.findByRecipientOrderByCreatedAtDesc(leadActorUser).stream()
                .anyMatch(n -> "CASTING_ROLE_LOCKED".equals(n.getType()) && n.getMessage().contains("Vikram - Lead Hero")));

        // 5. Assign saved artist (without prior applicationId) onto Villain role
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"artistId\":" + villainCandidate.getId() + ",\"actingRequirementId\":" + villainRoleId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actingRequirementId").value(villainRoleId))
                .andExpect(jsonPath("$.boardStage").value("IN_AUDITION"));

        // 6. Verify board KPIs reflect 1 OPEN, 1 IN_AUDITION, 1 LOCKED & 1 slot filled
        mockMvc.perform(get("/api/dashboard/projects/" + project.getId() + "/cast-board").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.openRoles").value(1))
                .andExpect(jsonPath("$.summary.inAuditionRoles").value(1))
                .andExpect(jsonPath("$.summary.lockedRoles").value(1))
                .andExpect(jsonPath("$.summary.totalSlotsCast").value(1));

        // 7. Manual Kanban stage move + unassign back to talentPool
        mockMvc.perform(patch("/api/dashboard/requirements/" + villainRoleId + "/board-stage").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"boardStage\":\"LOCKED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boardStage").value("LOCKED"));

        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + app.getId() + ",\"actingRequirementId\":null,\"slotStatus\":\"SHORTLISTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actingRequirementId").doesNotExist());

        // 8. Reject candidate -> moves out of active talentPool into rejectedPool; assigning restores them
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + app.getId() + ",\"actingRequirementId\":null,\"slotStatus\":\"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotStatus").value("REJECTED"));

        mockMvc.perform(get("/api/dashboard/projects/" + project.getId() + "/cast-board").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.talentPool[?(@.artistId==" + leadCandidate.getId() + ")]").isEmpty())
                .andExpect(jsonPath("$.rejectedPool[?(@.artistId==" + leadCandidate.getId() + ")]").isNotEmpty())
                .andExpect(jsonPath("$.summary.rejectedCount").value(1));

        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + app.getId() + ",\"actingRequirementId\":" + leadRoleId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotStatus").value("SHORTLISTED"));
    }

    @Test
    @Transactional
    void verifyLockedCandidateNeverRevertsToShortlistWhenShortlistingOther() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany company = new CastingCompany();
        company.setRepresentativeName("Lock Guard Director " + suffix);
        company.setCompanyName("Lock Guard Studio " + suffix);
        company.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
        company.setCompanyEmail("lockguard-" + suffix + "@example.org");
        company.setContactNumber("+91 9820005500");
        company.setPasswordHash(passwordService.hash("Test@1234"));
        company.setCompanyAddress("Film City");
        company.setCity("Mumbai");
        company.setState("Maharashtra");
        company.setCountry("India");
        company.setCompanyDescription("Lock guard test studio");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company.setVerifiedBadge(true);
        company.setActivePassCode("PASS_3_SUBSCRIPTION");
        company.setActivePassName("Subscription Pass");
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
        company.setContactViewsTotal(500);
        company.setPortfolioViewsTotal(1000);
        company.setAuditionInvitesTotal(500);
        company = companyRepo.save(company);
        seedService.createDefaultFolders(company.getId());

        CastingProject project = new CastingProject();
        project.setCompanyId(company.getId());
        project.setProjectTitle("Lock Guard Film " + suffix);
        project.setProjectType("Feature Film");
        project.setProductionHouseName(company.getCompanyName());
        project.setCastingCompanyName(company.getCompanyName());
        project.setProjectDetails("Verify locked actor stays locked");
        project.setProjectLanguage("Hindi");
        project.setTargetCategory("Actor");
        project.setStatus("ACTIVE");
        project = projectRepo.save(project);

        ArtistProfile lockedActor = new ArtistProfile();
        lockedActor.setFullName("Locked Hero " + suffix);
        lockedActor.setCategory("Actor");
        lockedActor.setGender("Male");
        lockedActor.setAge(26);
        lockedActor.setCity("Bengaluru");
        lockedActor.setAgencyName("Independent");
        lockedActor.setExpertise("Professional");
        lockedActor.setLanguages("Hindi, Kannada");
        lockedActor.setAvatarUrl("");
        lockedActor.setEmail("locked-hero-" + suffix + "@example.org");
        lockedActor.setPhone("+91 9820005501");
        lockedActor = artistRepo.save(lockedActor);
        userAccountRepo.save(new UserAccount(lockedActor.getFullName(), lockedActor.getEmail(), "Secret123!", UserRole.ACTOR));

        ArtistProfile otherActor = new ArtistProfile();
        otherActor.setFullName("Shortlisted Side " + suffix);
        otherActor.setCategory("Actor");
        otherActor.setGender("Male");
        otherActor.setAge(29);
        otherActor.setCity("Mysuru");
        otherActor.setAgencyName("Independent");
        otherActor.setExpertise("Intermediate");
        otherActor.setLanguages("Hindi, Kannada");
        otherActor.setAvatarUrl("");
        otherActor.setEmail("other-side-" + suffix + "@example.org");
        otherActor.setPhone("+91 9820005502");
        otherActor = artistRepo.save(otherActor);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + company.getCompanyEmail() + "\",\"password\":\"Test@1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);

        MvcResult role1Res = mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/requirements").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Hero\",\"actorType\":\"Lead Actor / Hero\",\"artistsRequiredCount\":1}"))
                .andExpect(status().isCreated())
                .andReturn();
        long role1Id = extractFirstId(role1Res.getResponse().getContentAsString());

        MvcResult role2Res = mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/requirements").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterName\":\"Doon\",\"actorType\":\"Villain / Antagonist\",\"artistsRequiredCount\":2}"))
                .andExpect(status().isCreated())
                .andReturn();
        long role2Id = extractFirstId(role2Res.getResponse().getContentAsString());

        // Lock first actor on Role 1
        MvcResult lockRes = mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"artistId\":" + lockedActor.getId() + ",\"actingRequirementId\":" + role1Id + ",\"slotStatus\":\"SELECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotStatus").value("SELECTED"))
                .andReturn();
        Matcher appMatcher = Pattern.compile("\"applicationId\"\\s*:\\s*(\\d+)").matcher(lockRes.getResponse().getContentAsString());
        assertTrue(appMatcher.find(), "Expected numeric applicationId in response JSON: " + lockRes.getResponse().getContentAsString());
        long lockedAppId = Long.parseLong(appMatcher.group(1));

        // Add a stale unassigned duplicate SHORTLISTED row to verify filters suppress it cleanly
        ProjectApplication staleRow = new ProjectApplication();
        staleRow.setProjectId(project.getId());
        staleRow.setArtistId(lockedActor.getId());
        staleRow.setRoleName("Actor");
        staleRow.setStatus("SHORTLISTED");
        appRepo.save(staleRow);

        // Assign & shortlist second actor onto Role 2 + bulk invite both -> locked actor MUST remain locked
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"artistId\":" + otherActor.getId() + ",\"actingRequirementId\":" + role2Id + ",\"slotStatus\":\"SHORTLISTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotStatus").value("SHORTLISTED"));

        mockMvc.perform(post("/api/dashboard/artists/bulk-action").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"INVITE_AUDITION\",\"artistIds\":[" + lockedActor.getId() + "," + otherActor.getId() + "],\"projectId\":" + project.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitedCount").value(1))
                .andExpect(jsonPath("$.skippedLocked").value(1));

        // Direct downgrade attempt back to SHORTLISTED on Role 1 without allowUnlock must be rejected (409)
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + lockedAppId + ",\"actingRequirementId\":" + role1Id + ",\"slotStatus\":\"SHORTLISTED\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/dashboard/applications/" + lockedAppId + "/review").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHORTLISTED\"}"))
                .andExpect(status().isConflict());

        // Locked actor must not reappear in Cast Board talentPool, Selection shortlisted, or Applications SHORTLISTED list
        mockMvc.perform(get("/api/dashboard/projects/" + project.getId() + "/cast-board").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.talentPool[?(@.artistId==" + lockedActor.getId() + ")]").isEmpty())
                .andExpect(jsonPath("$.roles[?(@.id==" + role1Id + ")].assignedCandidates[?(@.artistId==" + lockedActor.getId() + " && @.status=='SELECTED')]").isNotEmpty());

        mockMvc.perform(get("/api/dashboard/ops/selection/summary?projectId=" + project.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortlisted[?(@.artistId==" + lockedActor.getId() + ")]").isEmpty())
                .andExpect(jsonPath("$.selected[?(@.applicationId==" + lockedAppId + ")]").isNotEmpty());

        mockMvc.perform(get("/api/dashboard/applications?projectId=" + project.getId() + "&tab=SHORTLISTED").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applications[?(@.artistId==" + lockedActor.getId() + ")]").isEmpty());

        // Assigning lockedActor to Role 2 by artistId must NOT hijack Role 1's locked row
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"artistId\":" + lockedActor.getId() + ",\"actingRequirementId\":" + role2Id + ",\"slotStatus\":\"SHORTLISTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actingRequirementId").value(role2Id));

        assertEquals("SELECTED", appRepo.findById(lockedAppId).orElseThrow().getStatus());
        assertEquals(role1Id, appRepo.findById(lockedAppId).orElseThrow().getActingRequirementId());

        // Explicit unlock succeeds when user confirms
        mockMvc.perform(post("/api/dashboard/projects/" + project.getId() + "/cast-board/assign").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + lockedAppId + ",\"actingRequirementId\":" + role1Id + ",\"slotStatus\":\"SHORTLISTED\",\"allowUnlock\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotStatus").value("SHORTLISTED"));
    }

    @Test
    @Transactional
    void approvedUnpaidCastingEntersDashboardDirectlyWithBlurredActorsAndBlockedRequestsUntilPassTaken() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        ArtistProfile actor = new ArtistProfile();
        actor.setFullName("Aryan Kapoor " + suffix);
        actor.setCategory("Actor");
        actor.setGender("Male");
        actor.setAge(27);
        actor.setCity("Mumbai");
        actor.setAgencyName("Independent");
        actor.setExpertise("Professional");
        actor.setLanguages("Hindi, English");
        actor.setBio("Theatre and cinema actor");
        actor.setSkills("Acting, Improvisation");
        actor.setEmail("aryan-" + suffix + "@actor.example");
        actor.setPhone("+91 9820011223");
        actor.setAvatarUrl("/assets/images/cat-actor.jpg");
        actor.setHasVideo(true);
        actor.setVideoUrl("/uploads/videos/showreel-" + suffix + ".mp4");
        actor.setPortfolioUrl("https://portfolio.example.org/" + suffix);
        actor.setProfileVerified(true);
        actor = artistRepo.save(actor);

        CastingCompany unpaidCompany = new CastingCompany();
        unpaidCompany.setRepresentativeName("Rhea Sen " + suffix);
        unpaidCompany.setCompanyName("Prism Pictures " + suffix);
        unpaidCompany.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
        unpaidCompany.setCompanyEmail("unpaid-" + suffix + "@studio.example");
        unpaidCompany.setContactNumber("+91 9820099887");
        unpaidCompany.setPasswordHash(passwordService.hash("Test@1234"));
        unpaidCompany.setCompanyAddress("Andheri West");
        unpaidCompany.setCity("Mumbai");
        unpaidCompany.setState("Maharashtra");
        unpaidCompany.setCountry("India");
        unpaidCompany.setCompanyDescription("Approved company without pass yet");
        unpaidCompany.setAccountStatus("Approved");
        unpaidCompany.setAccountSuspension("Active");
        unpaidCompany.setVerifiedBadge(true);
        unpaidCompany.setSubscriptionActive(false);
        unpaidCompany = companyRepo.save(unpaidCompany);
        seedService.createDefaultFolders(unpaidCompany.getId());

        // 1. Login after approval -> enters /dashboard.html directly (NOT /passes.html)
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + unpaidCompany.getCompanyEmail() + "\",\"password\":\"Test@1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirectTarget").value("/dashboard.html"))
                .andExpect(jsonPath("$.company.hasActivePass").value(false))
                .andExpect(jsonPath("$.company.planCapabilities.tierLevel").value(0))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertNotNull(session);

        // 2. Dashboard overview & browse endpoints succeed (200 OK) with actor PII/media redacted
        mockMvc.perform(get("/api/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.hasActivePass").value(false));

        mockMvc.perform(post("/api/dashboard/artists/search").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"city\":\"Mumbai\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasActivePass").value(false))
                .andExpect(jsonPath("$.artists[?(@.id==" + actor.getId() + ")].requiresPass").value(true))
                .andExpect(jsonPath("$.artists[?(@.id==" + actor.getId() + ")].email").value("****@locked"))
                .andExpect(jsonPath("$.artists[?(@.id==" + actor.getId() + ")].avatarUrl").value(""))
                .andExpect(jsonPath("$.artists[?(@.id==" + actor.getId() + ")].hasVideo").value(false));

        mockMvc.perform(get("/api/dashboard/ops/auditions").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasActivePass").value(false));

        // 3. Watching actors & sending requests are blocked with 402 Payment Required before taking a pass
        mockMvc.perform(post("/api/dashboard/artists/" + actor.getId() + "/view-portfolio").session(session))
                .andExpect(status().isPaymentRequired());

        mockMvc.perform(post("/api/dashboard/artists/" + actor.getId() + "/unlock-contact").session(session))
                .andExpect(status().isPaymentRequired());

        mockMvc.perform(get("/api/dashboard/artists/" + actor.getId() + "/portfolio-download").session(session))
                .andExpect(status().isPaymentRequired());

        mockMvc.perform(post("/api/dashboard/artists/bulk-action").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"INVITE\",\"artistIds\":[" + actor.getId() + "]}"))
                .andExpect(status().isPaymentRequired());

        mockMvc.perform(post("/api/dashboard/ops/auditions").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"artistId\":" + actor.getId() + ",\"auditionMode\":\"Online\"}"))
                .andExpect(status().isPaymentRequired());

        // Casting Company fundraising endpoints moved to Production House -> 403 Forbidden even with or without pass
        mockMvc.perform(post("/api/dashboard/investments/requests").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":1,\"investorUserId\":1,\"askAmount\":100000}"))
                .andExpect(status().isForbidden());

        // 4. Take a pass from inside the dashboard -> actors unredact & actions unlock
        SubscriptionPass pass3 = subscriptionPassRepo.findByPassCode("PASS_3_SUBSCRIPTION").orElseThrow();
        subscriptionController.activatePassForCompany(unpaidCompany, pass3, 1, "RAZORPAY", "pay_test_" + suffix);

        mockMvc.perform(get("/api/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.hasActivePass").value(true));

        mockMvc.perform(post("/api/dashboard/artists/" + actor.getId() + "/view-portfolio").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artist.fullName").value("Aryan Kapoor " + suffix));

        mockMvc.perform(post("/api/dashboard/artists/search").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"city\":\"Mumbai\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasActivePass").value(true))
                .andExpect(jsonPath("$.artists[?(@.id==" + actor.getId() + ")].fullName").value("Aryan Kapoor " + suffix));
    }

    private long extractFirstId(String json) {
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(json);
        assertTrue(m.find(), "Expected numeric id in response JSON: " + json);
        return Long.parseLong(m.group(1));
    }
}
