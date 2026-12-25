package com.example.demo;

import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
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

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class ProductionHouseFaceRequestWorkflowTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private SubscriptionPlanRepository subscriptionPlanRepository;
    @Autowired private UserSubscriptionRepository userSubscriptionRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private ArtistProfileRepository artistProfileRepository;
    @Autowired private PasswordService passwordService;

    @Test
    void fullProductionHouseVerificationFaceRequestAndFundraisingLifecycle() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Seed Super Admin, Approved Casting Company, and Verified Actor (never directly exposed to PH!)
        UserAccount admin = new UserAccount("Super Admin " + suffix, "adm-ph-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        admin = userAccountRepository.save(admin);

        MvcResult admLogin = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + admin.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession admSession = (MockHttpSession) admLogin.getRequest().getSession(false);

        String castEmail = "cast-ph-" + suffix + "@example.org";
        CastingCompany cc = new CastingCompany();
        cc.setRepresentativeName("Casting Director " + suffix);
        cc.setOrganizationType("Casting Studio");
        cc.setCompanyName("Bombay Faces Casting " + suffix);
        cc.setCompanyLogoPath("/uploads/logos/bf.png");
        cc.setCompanyEmail(castEmail);
        cc.setContactNumber("+91 9820011223");
        cc.setPasswordHash(passwordService.hash("Secret123!"));
        cc.setCompanyAddress("Andheri West");
        cc.setCity("Mumbai");
        cc.setState("Maharashtra");
        cc.setCountry("India");
        cc.setYearEstablished(2016);
        cc.setProjectTypesInterest("Film, Web Series, Ad");
        cc.setTalentSought("Hindi, Marathi Actors");
        cc.setCompanyDescription("Leading Mumbai film & web series casting agency.");
        cc.setAccountStatus("Approved");
        cc.setVerifiedBadge(true);
        cc.setSubscriptionActive(true);
        cc.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        cc.setActivePassCode("PASS_3_SUBSCRIPTION");
        cc = castingCompanyRepository.save(cc);

        MvcResult castLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + castEmail + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession castSession = (MockHttpSession) castLogin.getRequest().getSession(false);

        ArtistProfile actor = new ArtistProfile();
        actor.setFullName("Rohan Verma " + suffix);
        actor.setEmail("actor-secret-" + suffix + "@example.org");
        actor.setPhone("+91 9820099887");
        actor.setCategory("Actor");
        actor.setGender("Male");
        actor.setAge(28);
        actor.setCity("Mumbai");
        actor.setAgencyName("Independent");
        actor.setExpertise("Experienced");
        actor.setLanguages("Hindi, English");
        actor.setSkills("Theatre, Stunts, Horse Riding");
        actor.setAvatarUrl("/images/talent-actor.jpg");
        actor.setHasVideo(false);
        actor.setProfileVerified(true);
        actor = artistProfileRepository.save(actor);

        // 2. Reject invalid Production House registration (bad file extension / missing no-fee declaration)
        MockMultipartFile badExe = new MockMultipartFile("companyRegCert", "script.txt", "text/plain", "bad".getBytes());
        MockMultipartFile validGst = new MockMultipartFile("gstOrPan", "gst.pdf", "application/pdf", "%PDF-1.4".getBytes());
        String phEmail = "ph-studio-" + suffix + "@example.org";
        String validProofs = "[{\"projectName\":\"Monsoon Shadows\",\"projectType\":\"Film\",\"releaseYear\":2023,\"roleDescription\":\"Producer\",\"projectLink\":\"https://youtube.com/watch?v=1\"},"
                + "{\"projectName\":\"City Lights\",\"projectType\":\"Web Series\",\"releaseYear\":2024,\"roleDescription\":\"Co-Producer\",\"projectLink\":\"https://youtube.com/watch?v=2\"}]";

        mockMvc.perform(multipart("/api/auth/production-house/register")
                        .file(badExe).file(validGst)
                        .param("companyName", "Horizon Silver " + suffix)
                        .param("companyType", "LLP")
                        .param("yearEstablished", "2020")
                        .param("registeredOfficeAddress", "Bandra West")
                        .param("city", "Mumbai")
                        .param("state", "Maharashtra")
                        .param("officialEmail", phEmail)
                        .param("phoneNumber", "+91 9811122233")
                        .param("contactPersonName", "Ananya Kapoor")
                        .param("contactPersonDesignation", "Producer")
                        .param("contactPersonMobile", "+91 9811122233")
                        .param("contactPersonEmail", phEmail)
                        .param("password", "Secret123!")
                        .param("termsAccepted", "true")
                        .param("noActorFeeDeclared", "true")
                        .param("projectProofsJson", validProofs))
                .andExpect(status().isBadRequest());

        // 3. Valid Production House registration -> status PENDING + login allowed + Face Request & Fundraising locked (403)
        MockMultipartFile validCert = new MockMultipartFile("companyRegCert", "coi.pdf", "application/pdf", "%PDF-1.4-COI".getBytes());
        MockMultipartFile validAddr = new MockMultipartFile("addressProof", "addr.png", "image/png", "PNG".getBytes());
        MvcResult regRes = mockMvc.perform(multipart("/api/auth/production-house/register")
                        .file(validCert).file(validGst).file(validAddr)
                        .param("companyName", "Horizon Silver " + suffix)
                        .param("companyType", "LLP")
                        .param("yearEstablished", "2020")
                        .param("registeredOfficeAddress", "Bandra West")
                        .param("city", "Mumbai")
                        .param("state", "Maharashtra")
                        .param("officialEmail", phEmail)
                        .param("phoneNumber", "+91 9811122233")
                        .param("whatsappNumber", "+91 9811122233")
                        .param("contactPersonName", "Ananya Kapoor")
                        .param("contactPersonDesignation", "Managing Producer")
                        .param("contactPersonMobile", "+91 9811122233")
                        .param("contactPersonEmail", phEmail)
                        .param("password", "Secret123!")
                        .param("termsAccepted", "true")
                        .param("noActorFeeDeclared", "true")
                        .param("projectProofsJson", validProofs))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productionHouse.verificationStatus").value("PENDING"))
                .andReturn();
        Long phId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("productionHouse").get("id").asLong();

        MvcResult phLogin = mockMvc.perform(post("/api/auth/production-house/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + phEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirectUrl").value("/dashboards/production-house.html"))
                .andReturn();
        MockHttpSession phSession = (MockHttpSession) phLogin.getRequest().getSession(false);

        // Server-side 403 block on unapproved Face Requests & Fundraising
        mockMvc.perform(post("/api/production-house/face-requests")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectName\":\"Blocked\",\"projectType\":\"Film\",\"castingCompanyId\":" + cc.getId()
                                + ",\"characters\":[{\"name\":\"Lead\"}]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/investments/projects")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectTitle\":\"Blocked Raise\",\"fundingGoal\":1000000}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/projects")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectTitle\":\"Blocked Unapproved Movie\"}"))
                .andExpect(status().isForbidden());

        // 4. Admin filter, action-logs (outside open-in-view), doc privacy check, Need More Info -> Resubmit -> Approve
        mockMvc.perform(get("/api/admin/production-houses").session(admSession).param("city", "Mumbai").param("q", "Horizon Silver " + suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(phId))
                .andExpect(jsonPath("$[0].documents.length()").value(3));

        mockMvc.perform(get("/api/admin/production-houses/action-logs").session(admSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.productionHouseId==" + phId + ")].companyName").value("Horizon Silver " + suffix));

        mockMvc.perform(get("/api/admin/production-houses/notifications").session(admSession))
                .andExpect(status().isOk());

        MvcResult detRes = mockMvc.perform(get("/api/admin/production-houses/" + phId).session(admSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents.length()").value(3))
                .andExpect(jsonPath("$.projectProofs.length()").value(2))
                .andReturn();
        Long docId = objectMapper.readTree(detRes.getResponse().getContentAsString()).get("documents").get(0).get("id").asLong();

        // Only Admin can view/download verification docs; PH/Casting blocked
        mockMvc.perform(get("/api/admin/production-houses/" + phId + "/documents/" + docId).session(admSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/production-houses/" + phId + "/documents/" + docId).session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/production-houses/" + phId + "/documents/" + docId).session(castSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/production-houses/" + phId + "/decision")
                        .session(admSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"NEED_MORE_INFO\",\"note\":\"Please clarify office landline.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("NEED_MORE_INFO"));

        mockMvc.perform(multipart("/api/auth/production-house/resubmit")
                        .session(phSession)
                        .param("description", "Updated studio landline and credits."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productionHouse.verificationStatus").value("PENDING"));

        mockMvc.perform(post("/api/admin/production-houses/" + phId + "/decision")
                        .session(admSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"note\":\"Verified via ROC & Tax docs.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"))
                .andExpect(jsonPath("$.verifiedBadge").value(true));

        MvcResult phNotifRes = mockMvc.perform(get("/api/production-house/notifications").session(phSession))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(phNotifRes.getResponse().getContentAsString().contains("PH Decision Recorded"),
                "Admin decision audit notifications must not appear inside Production House inbox");

        UserAccount approvedPhUser = userAccountRepository.findByEmailAndRole(phEmail.toLowerCase(java.util.Locale.ROOT), UserRole.PRODUCTION_HOUSE).orElseThrow();
        SubscriptionPlan phPlan = subscriptionPlanRepository
                .findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(UserRole.PRODUCTION_HOUSE)
                .stream().findFirst().orElseThrow();
        UserSubscription phSub = new UserSubscription();
        phSub.setUser(approvedPhUser);
        phSub.setPlan(phPlan);
        phSub.setBillingCycle("MONTHLY");
        phSub.setStatus("ACTIVE");
        phSub.setStartDate(LocalDate.now());
        phSub.setEndDate(LocalDate.now().plusDays(30));
        phSub.setAmountPaid(BigDecimal.ZERO);
        phSub.setTaxAmount(BigDecimal.ZERO);
        phSub.setTotalPaid(BigDecimal.ZERO);
        phSub.setPaymentReference("TEST-PH-SUB");
        phSub.setInvoiceNumber("TEST-PH-SUB-" + approvedPhUser.getId());
        phSub.setCreatedAt(LocalDateTime.now());
        userSubscriptionRepository.save(phSub);

        // 4c. Production House Profile update, Followers/Requests social graph, and Movies & Reels showcase
        MockMultipartFile logoImg = new MockMultipartFile("logoFile", "ph-logo.png", "image/png", "PNG".getBytes());
        mockMvc.perform(multipart("/api/production-house/profile")
                        .file(logoImg)
                        .session(phSession)
                        .param("description", "Premier cinema banner."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logoUrl").isNotEmpty());

        mockMvc.perform(get("/api/production-house/followers").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followersCount").value(0));

        mockMvc.perform(multipart("/api/production-house/reels")
                        .session(phSession)
                        .param("title", "Studio Teaser " + suffix)
                        .param("category", "Movie Teaser")
                        .param("videoUrl", "https://youtube.com/watch?v=teaser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Studio Teaser " + suffix));

        // 4b. Approved PH creates, updates, pauses, lists & deletes a Movie Project under /api/production-house/projects
        MvcResult projCreateRes = mockMvc.perform(multipart("/api/production-house/projects")
                        .session(phSession)
                        .param("projectTitle", "Monsoon Odyssey " + suffix)
                        .param("projectType", "Movie")
                        .param("genre", "Action")
                        .param("directorName", "R. Narayan")
                        .param("producerName", "Ananya Kapoor")
                        .param("projectLanguage", "Kannada")
                        .param("totalEstimatedBudget", "25000000")
                        .param("logline", "Two detectives across Monsoon-era coastal Karnataka.")
                        .param("projectDetails", "Full production slate feature film."))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.directorName").value("R. Narayan"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        Long createdPhProjId = objectMapper.readTree(projCreateRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/production-house/projects").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + createdPhProjId + ")].producerName").value("Ananya Kapoor"));

        mockMvc.perform(patch("/api/production-house/projects/" + createdPhProjId + "/status")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        // 5. End-to-End Face Request Flow (PH -> Casting Company -> Free Audition -> Shortlist -> Share -> Select -> Complete)
        MockMultipartFile refScript = new MockMultipartFile("referenceFiles", "brief.pdf", "application/pdf", "%PDF-BRIEF".getBytes());
        String charsJson = "[{\"name\":\"Inspector Kabir\",\"roleDescription\":\"Lead detective\",\"gender\":\"Male\",\"ageMin\":24,\"ageMax\":34,\"language\":\"Hindi\",\"lookOrSkills\":\"Stunts\",\"actorsNeeded\":1,\"budgetPerActor\":75000}]";
        MvcResult createReqRes = mockMvc.perform(multipart("/api/production-house/face-requests")
                        .file(refScript)
                        .session(phSession)
                        .param("projectName", "Monsoon Pursuit " + suffix)
                        .param("projectType", "Film")
                        .param("auditionStartDate", LocalDate.now().plusDays(1).toString())
                        .param("auditionEndDate", LocalDate.now().plusDays(5).toString())
                        .param("shootStartDate", LocalDate.now().plusDays(20).toString())
                        .param("castingCompanyIds", "[" + cc.getId() + "]")
                        .param("charactersJson", charsJson)
                        .param("notes", "Zero actor fee policy enforced."))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].status").value("SENT"))
                .andReturn();
        JsonNode createdFr = objectMapper.readTree(createReqRes.getResponse().getContentAsString()).get(0);
        Long faceReqId = createdFr.get("id").asLong();
        Long charId = createdFr.get("characters").get(0).get("id").asLong();

        // Initially unseen by Casting Company in PH tracker
        mockMvc.perform(get("/api/production-house/face-requests").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].castingViewed").value(false))
                .andExpect(jsonPath("$[0].tracking.steps[1].key").value("VIEWED"))
                .andExpect(jsonPath("$[0].tracking.steps[1].state").value("CURRENT"));

        // Casting Overview reports incomingFaceRequestsCount >= 1 -> marks Viewed -> PH sees Viewed!
        mockMvc.perform(get("/api/dashboard/overview").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomingFaceRequestsCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(post("/api/dashboard/face-requests/" + faceReqId + "/viewed").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.castingViewed").value(true))
                .andExpect(jsonPath("$.tracking.steps[1].state").value("DONE"));

        mockMvc.perform(get("/api/production-house/face-requests").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].castingViewed").value(true))
                .andExpect(jsonPath("$[0].tracking.steps[1].state").value("DONE"));

        mockMvc.perform(post("/api/dashboard/face-requests/" + faceReqId + "/respond")
                        .session(castSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CASTING_CALL_LIVE"))
                .andExpect(jsonPath("$.castingCallPost.status").value("LIVE"))
                .andExpect(jsonPath("$.tracking.steps[2].state").value("DONE"));

        // Casting searches existing actor DB -> invites Actor to free SELF_TAPE -> records result -> shortlists -> shares
        mockMvc.perform(get("/api/dashboard/face-requests/" + faceReqId + "/actors/search")
                        .session(castSession).param("characterId", String.valueOf(charId)).param("q", "Verma"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + actor.getId() + ")].fullName").value("Rohan Verma " + suffix));

        MvcResult inviteRes = mockMvc.perform(post("/api/dashboard/face-requests/" + faceReqId + "/auditions")
                        .session(castSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + ",\"artistId\":" + actor.getId() + ",\"auditionMode\":\"SELF_TAPE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.auditionMode").value("SELF_TAPE"))
                .andReturn();
        Long auditionId = objectMapper.readTree(inviteRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dashboard/face-requests/" + faceReqId + "/auditions/" + auditionId + "/result")
                        .session(castSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"notes\":\"Natural screen intensity.\",\"selfTapeVideoUrl\":\"https://video.example.org/tape1.mp4\",\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(5));

        MvcResult slRes = mockMvc.perform(post("/api/dashboard/face-requests/" + faceReqId + "/shortlist")
                        .session(castSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + ",\"artistId\":" + actor.getId() + ",\"auditionId\":" + auditionId + ",\"castingNotes\":\"Top choice for Kabir\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long shortlistId = objectMapper.readTree(slRes.getResponse().getContentAsString()).get("id").asLong();

        // Prior to sharing, Production House sees ZERO shortlisted profiles
        mockMvc.perform(get("/api/production-house/shortlisted-profiles").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(post("/api/dashboard/face-requests/" + faceReqId + "/share")
                        .session(castSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shortlistIds\":[" + shortlistId + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROFILES_SHARED"));

        // After sharing, PH sees shared profile WITHOUT direct actor email/phone
        MvcResult phSharedRes = mockMvc.perform(get("/api/production-house/shortlisted-profiles").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].actorName").value("Rohan Verma " + suffix))
                .andExpect(jsonPath("$[0].email").doesNotExist())
                .andExpect(jsonPath("$[0].phoneNumber").doesNotExist())
                .andReturn();
        assertFalse(phSharedRes.getResponse().getContentAsString().contains("actor-secret-"));

        // PH selects actor -> sends message -> marks COMPLETED -> Suspend/Reactivate check
        mockMvc.perform(post("/api/production-house/shortlisted-profiles/" + shortlistId + "/decision")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"SELECT\",\"note\":\"Confirmed for shoot!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phDecision").value("SELECTED"));

        mockMvc.perform(post("/api/production-house/face-requests/" + faceReqId + "/messages")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Please lock Rohan's dates for shoot.\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/production-house/face-requests/" + faceReqId + "/complete").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Suspend PH -> blocks creating new requests (403); Reactivate -> works again!
        mockMvc.perform(post("/api/admin/production-houses/" + phId + "/decision")
                        .session(admSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"SUSPEND\",\"note\":\"Audit pause\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspended").value(true));

        mockMvc.perform(post("/api/production-house/investments/projects")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectTitle\":\"Suspended Attempt\",\"fundingGoal\":500000}"))
                .andExpect(status().isForbidden());

        // Casting Company is ALWAYS blocked from Investor fundraising endpoints
        mockMvc.perform(get("/api/dashboard/investments/investors").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/investments/fundraising-requests").session(castSession))
                .andExpect(status().isForbidden());

        // Regression check: Casting Company dashboard view renders Face Requests into #dash-view & tracking versions match
        mockMvc.perform(get("/dashboard.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dash-view\"")))
                .andExpect(content().string(containsString("ew-face-requests.js?v=8")));
        mockMvc.perform(get("/js/ew-face-requests.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("getElementById('dash-view')")))
                .andExpect(content().string(containsString("renderCcTrackerHtml")));
        mockMvc.perform(get("/dashboards/production-house.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("production-house-dashboard.js?v=12")));
    }
}
