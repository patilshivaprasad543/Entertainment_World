package com.example.demo;

import com.example.demo.model.ProductionCoordinationRequest;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.ProductionCoordinationRequestRepository;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.service.EventManagementService;
import com.example.demo.service.SubscriptionService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.SessionAuthHelper;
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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class EventPhotosPropagationIntegrationTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private CastingProjectRepository castingProjectRepository;

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private UserSubscriptionRepository userSubscriptionRepository;

    @Autowired
    private ProductionCoordinationRequestRepository coordRequestRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private record PhCtx(long companyId, MockHttpSession session, long projectId) {}

    private PhCtx provisionApprovedProductionHouseWithProject(
            MockMvc mockMvc,
            MockHttpSession adminSession,
            String suffix,
            String tag,
            String email,
            String projectTitle
    ) throws Exception {
        MockMultipartFile cert = new MockMultipartFile("companyRegCert", "coi.pdf", "application/pdf", "%PDF-1.4-COI".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile gst = new MockMultipartFile("gstOrPan", "gst.pdf", "application/pdf", "%PDF-1.4-GST".getBytes(StandardCharsets.UTF_8));
        String companyName = tag + " Pictures " + suffix;
        String proofs = "[{\"projectName\":\"" + tag + " Feature\",\"projectType\":\"Film\",\"releaseYear\":2024,\"roleDescription\":\"Producer\",\"projectLink\":\"https://youtube.com/watch?v=1\"},"
                + "{\"projectName\":\"" + tag + " Series\",\"projectType\":\"Web Series\",\"releaseYear\":2025,\"roleDescription\":\"Producer\",\"projectLink\":\"https://youtube.com/watch?v=2\"}]";

        mockMvc.perform(multipart("/api/auth/production-house/register")
                        .file(cert).file(gst)
                        .param("companyName", companyName)
                        .param("companyType", "Private Limited")
                        .param("yearEstablished", "2020")
                        .param("registeredOfficeAddress", "Bandra West")
                        .param("city", "Mumbai")
                        .param("state", "Maharashtra")
                        .param("officialEmail", email)
                        .param("phoneNumber", "+91 9820012349")
                        .param("contactPersonName", tag + " Lead")
                        .param("contactPersonDesignation", "Producer")
                        .param("contactPersonMobile", "+91 9820012349")
                        .param("contactPersonEmail", email)
                        .param("password", "Pass@123")
                        .param("termsAccepted", "true")
                        .param("noActorFeeDeclared", "true")
                        .param("projectProofsJson", proofs))
                .andExpect(status().isCreated());

        MvcResult listRes = mockMvc.perform(get("/api/admin/production-houses")
                        .session(adminSession)
                        .param("q", companyName))
                .andExpect(status().isOk())
                .andReturn();
        long phId = objectMapper.readTree(listRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        mockMvc.perform(post("/api/admin/production-houses/" + phId + "/decision")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"note\":\"Approved\"}"))
                .andExpect(status().isOk());

        MockHttpSession phSession = loginAs(mockMvc, "/api/auth/production-house/login", email, "Pass@123");
        UserAccount phUser = userAccountRepository.findByEmailAndRole(email.toLowerCase(java.util.Locale.ROOT), UserRole.PRODUCTION_HOUSE)
                .orElseThrow();
        ensureSubscribed(phUser);

        MvcResult projRes = mockMvc.perform(multipart("/api/production-house/projects")
                        .session(phSession)
                        .param("projectTitle", projectTitle)
                        .param("projectType", "Feature Film")
                        .param("genre", "Drama")
                        .param("directorName", "Director " + tag)
                        .param("producerName", tag + " Lead")
                        .param("projectLanguage", "Hindi")
                        .param("totalEstimatedBudget", "10000000"))
                .andExpect(status().isCreated())
                .andReturn();
        long projId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asLong();
        return new PhCtx(phId, phSession, projId);
    }

    private void createAndSignCoordinationContract(
            MockMvc mockMvc,
            long reqId,
            MockHttpSession orgSession,
            MockHttpSession phSession
    ) throws Exception {
        mockMvc.perform(post("/api/organizer/production-requests/" + reqId + "/contract")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractStatus").value("SENT"));

        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + reqId + "/contract/sign")
                        .session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractSigned").value(true));
    }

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

    private UserAccount ensureApprovedUser(String name, String email, String password, UserRole role) {
        return userAccountRepository.findByEmailAndRole(email, role).orElseGet(() -> {
            UserAccount u = new UserAccount(name, email, password, role);
            u.setVerificationStatus(VerificationStatus.APPROVED);
            u.setOrganizationName(name + " Org");
            u.setCity("Mumbai");
            return userAccountRepository.save(u);
        });
    }

    private MockHttpSession loginAs(MockMvc mockMvc, String loginUrl, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post(loginUrl)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void eventPhotosReflectAcrossRespectedModules() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        List<Path> createdMedia = new ArrayList<>();

        try {
            // 1. Provision Event Organizer, Professional (Actor), Influencer, User (Audience), Admin, and Casting Studio
            UserAccount org = ensureApprovedUser("Starlight Events " + suffix, "evorg-" + suffix + "@ew.com", "Pass@123", UserRole.EVENT_MANAGEMENT);
            UserAccount pro = ensureApprovedUser("Aarav Performer " + suffix, "evpro-" + suffix + "@ew.com", "Pass@123", UserRole.ACTOR);
            pro.setProfessionalCategory("Anchor");
            userAccountRepository.save(pro);
            UserAccount inf = ensureApprovedUser("Diya Creator " + suffix, "evinf-" + suffix + "@ew.com", "Pass@123", UserRole.INFLUENCER);
            UserAccount audienceUser = ensureApprovedUser("Audience Viewer " + suffix, "evusr-" + suffix + "@ew.com", "Pass@123", UserRole.USER);
            ensureSubscribed(audienceUser);

            CastingCompany studio = new CastingCompany();
            studio.setRepresentativeName("Casting Director " + suffix);
            studio.setCompanyName("Casting House " + suffix);
            studio.setCompanyLogoPath("/images/default-studio.png");
            studio.setCompanyEmail("evcast-" + suffix + "@ew.com");
            studio.setContactNumber("+91 9820012345");
            studio.setPasswordHash("unused");
            studio.setCompanyAddress("Andheri West");
            studio.setCity("Mumbai");
            studio.setState("Maharashtra");
            studio.setCountry("India");
            studio.setCompanyDescription("Film casting house");
            studio.setAccountStatus("Approved");
            studio.setAccountSuspension("Active");
            studio.setSubscriptionActive(true);
            studio.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
            studio = castingCompanyRepository.save(studio);

            MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", org.getEmail(), "Pass@123");
            MockHttpSession proSession = loginAs(mockMvc, "/api/auth/actors/login", pro.getEmail(), "Pass@123");
            MockHttpSession infSession = loginAs(mockMvc, "/api/auth/influencer/login", inf.getEmail(), "Pass@123");
            MockHttpSession userSession = loginAs(mockMvc, "/api/auth/users/login", audienceUser.getEmail(), "Pass@123");
            MockHttpSession adminSession = loginAs(mockMvc, "/api/auth/admin/login", "admin@entertainmentworld.com", "admin123");

            MockHttpSession castingSession = new MockHttpSession();
            castingSession.setAttribute(SessionAuthHelper.SESSION_ROLE, SessionAuthHelper.ROLE_COMPANY);
            castingSession.setAttribute(SessionAuthHelper.SESSION_USER_ID, studio.getId());

            PhCtx ph = provisionApprovedProductionHouseWithProject(
                    mockMvc, adminSession, suffix, "StarlightPH", "evph-" + suffix + "@ew.com", "Galaxy Saga " + suffix);

            // 2. Organizer creates Published Event
            String eventDate = LocalDate.now().plusDays(15).toString();
            String eventTitle = "Royal Film Gala " + suffix;
            MvcResult evRes = mockMvc.perform(post("/api/events")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"eventName\":\"" + eventTitle + "\",\"eventType\":\"Award Function\",\"city\":\"Mumbai\",\"eventDate\":\"" + eventDate + "\",\"startTime\":\"18:00\",\"endTime\":\"22:00\",\"expectedGuests\":500,\"budget\":250000,\"description\":\"Annual film awards gala\",\"status\":\"PUBLISHED\"}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            long eventId = objectMapper.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

            // Organizer Passes workflow is disabled (403 Forbidden)
            mockMvc.perform(post("/api/events/" + eventId + "/passes/publish")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"published\":true,\"passPrice\":499,\"totalQuantity\":100}"))
                    .andExpect(status().isForbidden());

            // 3. Organizer uploads 2 photos for the event
            MockMultipartFile photo1 = new MockMultipartFile("files", "stage-banner.jpg", "image/jpeg", "fake-jpg-1".getBytes(StandardCharsets.UTF_8));
            MockMultipartFile photo2 = new MockMultipartFile("files", "red-carpet.png", "image/png", "fake-png-2".getBytes(StandardCharsets.UTF_8));

            MvcResult uploadRes = mockMvc.perform(multipart("/api/events/" + eventId + "/photos")
                            .file(photo1)
                            .file(photo2)
                            .session(orgSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.photos", hasSize(2)))
                    .andExpect(jsonPath("$.imageUrl", startsWith("/api/organizer/media/")))
                    .andReturn();

            JsonNode uploadedNode = objectMapper.readTree(uploadRes.getResponse().getContentAsString());
            String coverUrl = uploadedNode.get("imageUrl").asString();
            String secondUrl = uploadedNode.get("photos").get(1).asString();
            createdMedia.add(EventManagementService.ORG_MEDIA_DIR.resolve(coverUrl.substring("/api/organizer/media/".length())));
            createdMedia.add(EventManagementService.ORG_MEDIA_DIR.resolve(secondUrl.substring("/api/organizer/media/".length())));

            // Media route serves uploaded image bytes cleanly
            mockMvc.perform(get(coverUrl))
                    .andExpect(status().isOk());

            // Organizer lists & fetches event details with photos
            mockMvc.perform(get("/api/events/" + eventId).session(orgSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.imageUrl").value(coverUrl))
                    .andExpect(jsonPath("$.photos", hasSize(2)));

            // 4. Organizer Passes disabled on Users/Audience Overview (empty events); hosted photos still propagate to Portal Feed
            mockMvc.perform(get("/api/users/dashboard/overview").session(userSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.events", hasSize(0)));

            mockMvc.perform(get("/api/user/portal/feed").session(userSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.events[?(@.dbId==" + eventId + ")].imageUrl", hasItem(coverUrl)));

            // 5. Reflected in Admin Monitoring Dashboard
            mockMvc.perform(get("/api/admin/monitoring/events").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id==" + eventId + ")].imageUrl", hasItem(coverUrl)));

            // 6. Reflected in Production House Event Coordination Partner Showcase (Casting -> Event Coordination is blocked 403)
            mockMvc.perform(get("/api/production-house/partners/" + org.getId() + "/works")
                            .param("roleType", "EVENT_MANAGER")
                            .session(ph.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.works[?(@.workId==" + eventId + ")].imageUrl", hasItem(coverUrl)));

            mockMvc.perform(get("/api/dashboard/event-coordination/hosted-events").session(castingSession))
                    .andExpect(status().isForbidden());

            // 7. Reflected in Professional Opportunities & Professional/Influencer Direct Event Invitations
            mockMvc.perform(post("/api/organizer/events/opportunities")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"eventId\":" + eventId + ",\"title\":\"Stage Host\",\"requiredCategory\":\"Anchor\",\"budgetMin\":15000,\"budgetMax\":30000,\"slotsAvailable\":2,\"status\":\"PUBLISHED\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.imageUrl").value(coverUrl));

            mockMvc.perform(get("/api/professional/events/opportunities").session(proSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.eventId==" + eventId + ")].imageUrl", hasItem(coverUrl)));

            mockMvc.perform(post("/api/organizer/bookings")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"eventId\":" + eventId + ",\"professionalId\":" + inf.getId() + ",\"requiredCategory\":\"Influencer\",\"offeredFee\":25000,\"message\":\"VIP coverage\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.imageUrl").value(coverUrl));

            mockMvc.perform(get("/api/professional/event-invitations").session(infSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.eventId==" + eventId + ")].imageUrl", hasItem(coverUrl)));

            // 8. Deleting cover photo promotes the second uploaded photo to cover cleanly
            String coverFileName = coverUrl.substring("/api/organizer/media/".length());
            mockMvc.perform(delete("/api/events/" + eventId + "/photos/" + coverFileName).session(orgSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.photos", hasSize(1)))
                    .andExpect(jsonPath("$.imageUrl").value(secondUrl));

            // 9. Event videos upload & Event Post video upload reflect across Hosted Events & Partner Showcase
            MockMultipartFile vid1 = new MockMultipartFile("files", "aftermovie.mp4", "video/mp4", "fake-mp4".getBytes(StandardCharsets.UTF_8));
            MvcResult vidUploadRes = mockMvc.perform(multipart("/api/events/" + eventId + "/videos")
                            .file(vid1)
                            .param("videoUrl", "https://youtu.be/dQw4w9WgXcQ")
                            .session(orgSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.videos", hasSize(2)))
                    .andReturn();
            String uploadedVidUrl = objectMapper.readTree(vidUploadRes.getResponse().getContentAsString()).get("videos").get(0).asString();
            createdMedia.add(EventManagementService.ORG_MEDIA_DIR.resolve(uploadedVidUrl.substring("/api/organizer/media/".length())));

            mockMvc.perform(get(uploadedVidUrl))
                    .andExpect(status().isOk());

            MvcResult postRes = mockMvc.perform(post("/api/organizer/posts")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Rehearsal Clip\",\"postType\":\"VIDEO\",\"description\":\"Behind the scenes\"}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            long postId = objectMapper.readTree(postRes.getResponse().getContentAsString()).get("id").asLong();

            MockMultipartFile postVid = new MockMultipartFile("file", "teaser.mp4", "video/mp4", "fake-post-mp4".getBytes(StandardCharsets.UTF_8));
            MvcResult postMediaRes = mockMvc.perform(multipart("/api/organizer/posts/" + postId + "/media")
                            .file(postVid)
                            .session(orgSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isVideo").value(true))
                    .andExpect(jsonPath("$.mediaUrl", startsWith("/api/organizer/media/")))
                    .andReturn();
            String postMediaUrl = objectMapper.readTree(postMediaRes.getResponse().getContentAsString()).get("mediaUrl").asString();
            createdMedia.add(EventManagementService.ORG_MEDIA_DIR.resolve(postMediaUrl.substring("/api/organizer/media/".length())));

            mockMvc.perform(get("/api/production-house/event-coordination/hosted-events").session(ph.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.eventId==" + eventId + ")].videos[0]", hasItem(uploadedVidUrl)));

            mockMvc.perform(get("/api/production-house/partners/" + org.getId() + "/works")
                            .param("roleType", "EVENT_MANAGER")
                            .session(ph.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.works[?(@.workType=='EVENT' && @.workId==" + eventId + ")].videos[0]", hasItem(uploadedVidUrl)))
                    .andExpect(jsonPath("$.works[?(@.workType=='POST' && @.workId==" + postId + ")].videoUrl", hasItem(postMediaUrl)));
        } finally {
            for (Path p : createdMedia) {
                try { Files.deleteIfExists(p); } catch (Exception ignored) {}
            }
        }
    }

    @Test
    void productionCoordinationFiltersCompaniesAndHostedEventsAndBlocksCastingEventCoordination() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        UserAccount org = ensureApprovedUser("Apex Events " + suffix, "evcoord-" + suffix + "@ew.com", "Pass@123", UserRole.EVENT_MANAGEMENT);
        MockHttpSession adminSession = loginAs(mockMvc, "/api/auth/admin/login", "admin@entertainmentworld.com", "admin123");

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Studio Lead " + suffix);
        studio.setCompanyName("Silver Screen " + suffix);
        studio.setCompanyLogoPath("/images/default-studio.png");
        studio.setCompanyEmail("castcoord-" + suffix + "@ew.com");
        studio.setContactNumber("+91 9820012349");
        studio.setPasswordHash("unused");
        studio.setCompanyAddress("Bandra");
        studio.setCity("Mumbai");
        studio.setState("Maharashtra");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature film production");
        studio.setAccountStatus("Approved");
        studio.setAccountSuspension("Active");
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
        studio = castingCompanyRepository.save(studio);

        MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", org.getEmail(), "Pass@123");
        MockHttpSession castSession = new MockHttpSession();
        castSession.setAttribute(SessionAuthHelper.SESSION_ROLE, SessionAuthHelper.ROLE_COMPANY);
        castSession.setAttribute(SessionAuthHelper.SESSION_USER_ID, studio.getId());

        CastingProject coordProj = new CastingProject();
        coordProj.setCompanyId(studio.getId());
        coordProj.setProjectTitle("Monsoon Chronicle " + suffix);
        coordProj.setProjectType("Feature Film");
        coordProj.setProductionHouseName(studio.getCompanyName());
        coordProj.setCastingCompanyName(studio.getCompanyName());
        coordProj.setProjectDetails("Outdoor concert & crowd shoot");
        coordProj.setProjectLanguage("Hindi");
        coordProj.setProjectStage("Pre-production");
        coordProj.setTargetCategory("Actor");
        coordProj.setProjectSource("FACE_REQUEST");
        coordProj.setStatus("ACTIVE");
        long castingProjectId = castingProjectRepository.save(coordProj).getId();

        PhCtx ph = provisionApprovedProductionHouseWithProject(
                mockMvc, adminSession, suffix, "HarbourPH", "phcoord-" + suffix + "@ew.com", "Monsoon Chronicle " + suffix);
        long projectId = ph.projectId();
        MockHttpSession phSession = ph.session();

        // Organizer creates 2 events (1 PUBLISHED hosted event, 1 DRAFT)
        String eventDate = LocalDate.now().plusDays(20).toString();
        String shootStart = LocalDate.now().plusDays(5).toString();
        String shootEnd = LocalDate.now().plusDays(7).toString();
        MvcResult evRes = mockMvc.perform(post("/api/events")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventName\":\"Harbour Music Fest " + suffix + "\",\"eventType\":\"Concert\",\"city\":\"Mumbai\",\"eventDate\":\"" + eventDate + "\",\"startTime\":\"17:00\",\"endTime\":\"22:00\",\"expectedGuests\":1000,\"budget\":400000,\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long hostedEventId = objectMapper.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/events")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventName\":\"Private Draft " + suffix + "\",\"eventType\":\"Concert\",\"city\":\"Mumbai\",\"eventDate\":\"" + eventDate + "\",\"expectedGuests\":100,\"budget\":50000,\"status\":\"DRAFT\"}"))
                .andExpect(status().isCreated());

        // 0. Casting Company -> Event Management coordination & Event -> Casting Studios showcase are blocked (403)
        mockMvc.perform(get("/api/dashboard/event-coordination/managers").param("q", "Harbour").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/dashboard/event-coordination/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + castingProjectId + ",\"eventManagerUserId\":" + org.getId() + ",\"eventId\":" + hostedEventId + ",\"requestType\":\"Shooting Arrangement\",\"requireHostedEvent\":true}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/organizer/casting-requests").session(orgSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/casting-studios/" + studio.getId()).session(orgSession))
                .andExpect(status().isForbidden());

        // 1. Sub-dashboard filter lists Event Companies (with hostedEvents nested) and Hosted Events separately/filtered for Production House
        mockMvc.perform(get("/api/production-house/event-coordination/managers")
                        .param("q", "Harbour")
                        .session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.userId==" + org.getId() + ")].hostedEventsCount", hasItem(1)));

        mockMvc.perform(get("/api/production-house/event-coordination/hosted-events")
                        .param("eventType", "Concert")
                        .param("city", "Mumbai")
                        .param("companyUserId", String.valueOf(org.getId()))
                        .session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eventId==" + hostedEventId + ")].eventName", hasItem("Harbour Music Fest " + suffix)));

        // 2. Sending request blindly to profile WITHOUT selecting hosted event is rejected (400 Bad Request)
        mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"eventManagerUserId\":" + org.getId() + ",\"requestType\":\"Venue Arrangement\",\"venueRequirements\":\"No event selected\"}"))
                .andExpect(status().isBadRequest());

        // 3. Sending request targeting the specific Hosted Event succeeds and reflects in both Production House & Event Manager dashboards
        MvcResult coordRes = mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"eventManagerUserId\":" + org.getId() + ",\"eventId\":" + hostedEventId + ",\"requestType\":\"Shooting Arrangement\",\"location\":\"Mumbai Film City\",\"shootingStartDate\":\"" + shootStart + "\",\"shootingEndDate\":\"" + shootEnd + "\",\"meetingScheduledAt\":\"2027-01-18T14:30\",\"meetingLinkOrPlace\":\"https://meet.google.com/abc-defg-hij\",\"venueRequirements\":\"Backstage unit permissions\",\"requirements\":\"50 crew members\",\"requireHostedEvent\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId").value(hostedEventId))
                .andExpect(jsonPath("$.hostedEventName").value("Harbour Music Fest " + suffix))
                .andExpect(jsonPath("$.requesterRole").value("PRODUCTION_HOUSE"))
                .andReturn();
        long reqId = objectMapper.readTree(coordRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/production-house/event-coordination/requests").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + reqId + ")].hostedEventName", hasItem("Harbour Music Fest " + suffix)));

        mockMvc.perform(get("/api/organizer/production-requests").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + reqId + ")].hostedEventName", hasItem("Harbour Music Fest " + suffix)))
                .andExpect(jsonPath("$[?(@.id==" + reqId + ")].meetingLinkOrPlace", hasItem("https://meet.google.com/abc-defg-hij")))
                .andExpect(jsonPath("$[?(@.id==" + reqId + ")].meetingScheduledAt", hasItem("2027-01-18T14:30")))
                .andExpect(jsonPath("$[?(@.id==" + reqId + ")].venueRequirements", hasItem("Backstage unit permissions")))
                .andExpect(jsonPath("$[?(@.id==" + reqId + ")].requirements", hasItem("50 crew members")));

        // 4. Event Manager can explore full details of the requesting Production Company
        mockMvc.perform(get("/api/workflow/production-companies/" + ph.companyId()).session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("HarbourPH Pictures " + suffix))
                .andExpect(jsonPath("$.companyAddress").value("Bandra West"));

        // 5. Event Manager updates customer & facility info; reflects in Event Details, PH Hosted Events & Partner Works
        String infoJson = "{\"eventNameAndType\":\"Harbour Music Fest / Live Shoot\","
                + "\"dateAndTimings\":\"Dec 15, 2026 | 10:00 AM - 5:00 PM\","
                + "\"venueOrLink\":\"Bandra Kurla Complex https://maps.google.com/?q=BKC\","
                + "\"spaceFacilities\":\"AC hall, 500 seating, green room\","
                + "\"technicalAvFacilities\":\"High-speed Wi-Fi, LED wall, power backup\","
                + "\"foodHospitality\":\"Welcome drink, tea/coffee, lunch included\","
                + "\"parkingSecurity\":\"Free 2W & 4W parking, CCTV, security staff\","
                + "\"extraServicesUpdates\":\"QR check-in at Gate 2\","
                + "\"contactPerson\":\"Ravi +91 9876500001\","
                + "\"formatNeeded\":\"WhatsApp Message\"}";
        mockMvc.perform(put("/api/events/" + hostedEventId + "/customer-info")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(infoJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerUpdateInfo.hasInfo").value(true))
                .andExpect(jsonPath("$.customerUpdateInfo.spaceFacilities").value("AC hall, 500 seating, green room"))
                .andExpect(jsonPath("$.customerUpdateInfo.technicalAvFacilities").value("High-speed Wi-Fi, LED wall, power backup"));

        mockMvc.perform(get("/api/production-house/event-coordination/hosted-events")
                        .param("companyUserId", String.valueOf(org.getId()))
                        .session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eventId==" + hostedEventId + ")].customerUpdateInfo.hasInfo", hasItem(true)))
                .andExpect(jsonPath("$[?(@.eventId==" + hostedEventId + ")].customerUpdateInfo.parkingSecurity", hasItem("Free 2W & 4W parking, CCTV, security staff")));

        mockMvc.perform(get("/api/production-house/partners/" + org.getId() + "/works")
                        .param("partnerType", "EVENT_MANAGER")
                        .session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.works[?(@.workId==" + hostedEventId + ")].customerUpdateInfo.foodHospitality", hasItem("Welcome drink, tea/coffee, lunch included")));

        // 6. Custom Request Type, Location Type (EVENT_OWN_LOCATION & OUR_LAND), 12-hr cancel restriction & delete
        mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"eventManagerUserId\":" + org.getId() + ",\"eventId\":" + hostedEventId + ",\"requestType\":\"Drone Aerial Unit\",\"locationType\":\"OUR_LAND\",\"location\":\"\",\"venueRequirements\":\"Open ground\",\"requireHostedEvent\":true}"))
                .andExpect(status().isBadRequest());

        MvcResult customReqRes = mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"eventManagerUserId\":" + org.getId() + ",\"eventId\":" + hostedEventId + ",\"requestType\":\"Drone Aerial Unit\",\"locationType\":\"EVENT_OWN_LOCATION\",\"venueRequirements\":\"Need hosted venue location\",\"requireHostedEvent\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestType").value("Drone Aerial Unit"))
                .andExpect(jsonPath("$.locationType").value("EVENT_OWN_LOCATION"))
                .andExpect(jsonPath("$.canCancel").value(true))
                .andReturn();
        long customReqId = objectMapper.readTree(customReqRes.getResponse().getContentAsString()).get("id").asLong();

        // Direct accept without quote & advance payment is blocked; send quote then pay advance to auto-accept, then cancel within 12 hours
        mockMvc.perform(post("/api/organizer/production-requests/" + customReqId + "/respond")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPTED\",\"responseNote\":\"Accepted\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/organizer/production-requests/" + customReqId + "/quote")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotedAmount\":40000,\"taxAmount\":0,\"advanceAmount\":10000,\"notes\":\"Advance before accept\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUOTED"));

        createAndSignCoordinationContract(mockMvc, customReqId, orgSession, phSession);

        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + customReqId + "/pay-advance")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advancePaidAmount\":10000,\"paymentMethod\":\"RAZORPAY\",\"razorpayPaymentId\":\"pay_custom_adv_1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.canCancel").value(true));

        mockMvc.perform(post("/api/organizer/production-requests/" + customReqId + "/cancel")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responseNote\":\"Schedule clash\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.canCancel").value(false));

        // Original request aged > 12 hours -> cannot cancel
        ProductionCoordinationRequest agedReq = coordRequestRepository.findById(reqId).orElseThrow();
        agedReq.setCreatedAt(LocalDateTime.now().minusHours(13));
        agedReq.setUpdatedAt(LocalDateTime.now().minusHours(13));
        coordRequestRepository.saveAndFlush(agedReq);

        mockMvc.perform(get("/api/organizer/production-requests").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + reqId + ")].canCancel", hasItem(false)));

        mockMvc.perform(post("/api/organizer/production-requests/" + reqId + "/cancel")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responseNote\":\"Too late\"}"))
                .andExpect(status().isBadRequest());

        // Post a coordination message then delete request -> cleans up messages and deletes request
        mockMvc.perform(post("/api/organizer/production-requests/" + customReqId + "/messages")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageText\":\"Please check updated schedule\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/organizer/production-requests/" + customReqId).session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));

        mockMvc.perform(get("/api/organizer/production-requests").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + customReqId + ")]", empty()));
    }

    @Test
    void productionCoordinationSlotCompletionAndAutoExpiryLifecycle() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        UserAccount org = ensureApprovedUser("Slot Events " + suffix, "slotev-" + suffix + "@ew.com", "Pass@123", UserRole.EVENT_MANAGEMENT);
        MockHttpSession adminSession = loginAs(mockMvc, "/api/auth/admin/login", "admin@entertainmentworld.com", "admin123");
        MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", org.getEmail(), "Pass@123");

        PhCtx phA = provisionApprovedProductionHouseWithProject(
                mockMvc, adminSession, suffix, "SlotPHA", "pha-" + suffix + "@ew.com", "Slot Movie A " + suffix);
        PhCtx phB = provisionApprovedProductionHouseWithProject(
                mockMvc, adminSession, suffix, "SlotPHB", "phb-" + suffix + "@ew.com", "Slot Movie B " + suffix);
        MockHttpSession phASession = phA.session();
        MockHttpSession phBSession = phB.session();
        long projectAId = phA.projectId();
        long projectBId = phB.projectId();

        LocalDate slotStart = LocalDate.now().plusDays(10);
        LocalDate slotEnd = LocalDate.now().plusDays(15);
        MvcResult evRes = mockMvc.perform(post("/api/events")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventName\":\"Open Land " + suffix + "\",\"eventType\":\"land\",\"city\":\"Hyderabad\",\"eventDate\":\"" + slotStart + "\",\"expectedGuests\":200,\"budget\":100000,\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long hostedEventId = objectMapper.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

        // 1. Production House A books 10th to 15th and Event Manager accepts it
        MvcResult reqARes = mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phASession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectAId + ",\"eventManagerUserId\":" + org.getId() + ",\"eventId\":" + hostedEventId + ",\"requestType\":\"Shooting Arrangement\",\"locationType\":\"EVENT_OWN_LOCATION\",\"shootingStartDate\":\"" + slotStart + "\",\"shootingEndDate\":\"" + slotEnd + "\",\"venueRequirements\":\"Plain land\",\"requireHostedEvent\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        long reqAId = objectMapper.readTree(reqARes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/organizer/production-requests/" + reqAId + "/quote")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotedAmount\":100000,\"taxAmount\":0,\"advanceAmount\":25000,\"notes\":\"Slot A advance\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUOTED"));

        createAndSignCoordinationContract(mockMvc, reqAId, orgSession, phASession);

        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + reqAId + "/pay-advance")
                        .session(phASession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advancePaidAmount\":25000,\"paymentMethod\":\"RAZORPAY\",\"razorpayPaymentId\":\"pay_slot_a_1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // Hosted events shows active booked slot and availability calendar endpoint returns BOOKED dates
        mockMvc.perform(get("/api/production-house/event-coordination/hosted-events")
                        .param("companyUserId", String.valueOf(org.getId()))
                        .session(phBSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eventId==" + hostedEventId + ")].hasActiveBookings", hasItem(true)))
                .andExpect(jsonPath("$[?(@.eventId==" + hostedEventId + ")].bookedSlots[0].startDate", hasItem(slotStart.toString())))
                .andExpect(jsonPath("$[?(@.eventId==" + hostedEventId + ")].bookedSlots[0].endDate", hasItem(slotEnd.toString())));

        mockMvc.perform(get("/api/production-house/event-coordination/hosted-events/" + hostedEventId + "/availability")
                        .param("start", slotStart.minusDays(2).toString())
                        .param("end", slotEnd.plusDays(2).toString())
                        .session(phBSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.date=='" + slotStart + "')].status", hasItem("BOOKED")))
                .andExpect(jsonPath("$[?(@.date=='" + slotEnd + "')].status", hasItem("BOOKED")));

        // 2. Production House B cannot book overlapping dates (13th to 14th) while PH A's booking is ACCEPTED
        LocalDate midStart = LocalDate.now().plusDays(13);
        LocalDate midEnd = LocalDate.now().plusDays(14);
        mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phBSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectBId + ",\"eventManagerUserId\":" + org.getId() + ",\"eventId\":" + hostedEventId + ",\"requestType\":\"Shooting Arrangement\",\"locationType\":\"EVENT_OWN_LOCATION\",\"shootingStartDate\":\"" + midStart + "\",\"shootingEndDate\":\"" + midEnd + "\",\"venueRequirements\":\"Need same venue\",\"requireHostedEvent\":true}"))
                .andExpect(status().isConflict());

        // 3. Event Manager presses Completed early -> status becomes COMPLETED and slot opens up
        mockMvc.perform(post("/api/organizer/production-requests/" + reqAId + "/complete")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.autoCompleted").value(false))
                .andExpect(jsonPath("$.slotReleased").value(true));

        // 4. Now Production House B CAN book that same slot (13th to 15th) and Event Manager can accept it
        MvcResult reqBRes = mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phBSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectBId + ",\"eventManagerUserId\":" + org.getId() + ",\"eventId\":" + hostedEventId + ",\"requestType\":\"Shooting Arrangement\",\"locationType\":\"EVENT_OWN_LOCATION\",\"shootingStartDate\":\"" + midStart + "\",\"shootingEndDate\":\"" + slotEnd + "\",\"venueRequirements\":\"Now available\",\"requireHostedEvent\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        long reqBId = objectMapper.readTree(reqBRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/organizer/production-requests/" + reqBId + "/quote")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotedAmount\":80000,\"taxAmount\":0,\"advanceAmount\":20000,\"notes\":\"Slot B advance\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUOTED"));

        createAndSignCoordinationContract(mockMvc, reqBId, orgSession, phBSession);

        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + reqBId + "/pay-advance")
                        .session(phBSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advancePaidAmount\":80000,\"paymentMethod\":\"RAZORPAY\",\"razorpayPaymentId\":\"pay_slot_b_1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        // 5. If owner does NOT press Completed and end date expires -> auto-completes to COMPLETED
        ProductionCoordinationRequest expiredReq = coordRequestRepository.findById(reqBId).orElseThrow();
        expiredReq.setShootingStartDate(LocalDate.now().minusDays(4));
        expiredReq.setShootingEndDate(LocalDate.now().minusDays(1));
        coordRequestRepository.saveAndFlush(expiredReq);

        mockMvc.perform(get("/api/organizer/production-requests").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + reqBId + ")].status", hasItem("COMPLETED")))
                .andExpect(jsonPath("$[?(@.id==" + reqBId + ")].autoCompleted", hasItem(true)))
                .andExpect(jsonPath("$[?(@.id==" + reqBId + ")].slotReleased", hasItem(true)));

        // Slot is once again free for anyone to book
        mockMvc.perform(get("/api/production-house/event-coordination/hosted-events")
                        .param("companyUserId", String.valueOf(org.getId()))
                        .session(phASession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eventId==" + hostedEventId + ")].hasActiveBookings", hasItem(false)));

        // 6. Multi-range selection (two separate ranges: +20..+21 and +30..+31) keeps gap (+25..+26) open
        LocalDate r1Start = LocalDate.now().plusDays(20);
        LocalDate r1End = LocalDate.now().plusDays(21);
        LocalDate r2Start = LocalDate.now().plusDays(30);
        LocalDate r2End = LocalDate.now().plusDays(31);
        LocalDate gapStart = LocalDate.now().plusDays(25);
        LocalDate gapEnd = LocalDate.now().plusDays(26);

        MvcResult multiRes = mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phASession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectAId + ",\"eventManagerUserId\":" + org.getId()
                                + ",\"eventId\":" + hostedEventId
                                + ",\"requestType\":\"Shooting Arrangement\",\"locationType\":\"EVENT_OWN_LOCATION\""
                                + ",\"dateRanges\":[{\"startDate\":\"" + r1Start + "\",\"endDate\":\"" + r1End + "\"},{\"startDate\":\"" + r2Start + "\",\"endDate\":\"" + r2End + "\"}]"
                                + ",\"venueRequirements\":\"Two separate shoot blocks\",\"requireHostedEvent\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dateRanges", hasSize(2)))
                .andReturn();
        long multiReqId = objectMapper.readTree(multiRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/organizer/production-requests/" + multiReqId + "/quote")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotedAmount\":50000,\"taxAmount\":0,\"advanceAmount\":15000,\"notes\":\"Multi-range quote\"}"))
                .andExpect(status().isOk());

        createAndSignCoordinationContract(mockMvc, multiReqId, orgSession, phASession);

        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + multiReqId + "/pay-advance")
                        .session(phASession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advancePaidAmount\":15000,\"paymentMethod\":\"RAZORPAY\",\"razorpayPaymentId\":\"pay_multi_1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(get("/api/production-house/event-coordination/hosted-events/" + hostedEventId + "/availability")
                        .param("start", r1Start.minusDays(1).toString())
                        .param("end", r2End.plusDays(1).toString())
                        .session(phBSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.date=='" + r1Start + "')].status", hasItem("BOOKED")))
                .andExpect(jsonPath("$[?(@.date=='" + r2End + "')].status", hasItem("BOOKED")))
                .andExpect(jsonPath("$[?(@.date=='" + gapStart + "')]", empty()));

        // Overlapping range 1 -> 409 Conflict
        mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phBSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectBId + ",\"eventManagerUserId\":" + org.getId()
                                + ",\"eventId\":" + hostedEventId
                                + ",\"requestType\":\"Shooting Arrangement\",\"locationType\":\"EVENT_OWN_LOCATION\""
                                + ",\"shootingStartDate\":\"" + r1End + "\",\"shootingEndDate\":\"" + r1End.plusDays(1) + "\""
                                + ",\"venueRequirements\":\"Overlaps R1\",\"requireHostedEvent\":true}"))
                .andExpect(status().isConflict());

        // Booking the open gap (+25..+26) -> 201 Created
        mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phBSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectBId + ",\"eventManagerUserId\":" + org.getId()
                                + ",\"eventId\":" + hostedEventId
                                + ",\"requestType\":\"Shooting Arrangement\",\"locationType\":\"EVENT_OWN_LOCATION\""
                                + ",\"shootingStartDate\":\"" + gapStart + "\",\"shootingEndDate\":\"" + gapEnd + "\""
                                + ",\"venueRequirements\":\"Open gap slot\",\"requireHostedEvent\":true}"))
                .andExpect(status().isCreated());
    }
}
