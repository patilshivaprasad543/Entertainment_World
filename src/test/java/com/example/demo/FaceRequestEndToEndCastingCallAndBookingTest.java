package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.RazorpayGatewayClient;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@TestPropertySource(properties = {
        "razorpay.key.id=rzp_test_RILD5bEKRjyn3h",
        "razorpay.key.secret=Ltg6uo9vI8TiFMVfj2cGm4I8",
        "razorpay.webhook.secret=whsec_test_rzp_e2e_cc"
})
@Transactional
class FaceRequestEndToEndCastingCallAndBookingTest {

    private static final String TEST_SECRET = "Ltg6uo9vI8TiFMVfj2cGm4I8";

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private ProductionHouseRepository productionHouseRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private FaceRequestRepository faceRequestRepository;
    @Autowired private CastingProjectRepository castingProjectRepository;
    @Autowired private ArtistProfileRepository artistProfileRepository;
    @Autowired private ProfessionalVideoRepository professionalVideoRepository;
    @Autowired private ProjectApplicationRepository projectApplicationRepository;
    @Autowired private PasswordService passwordService;

    @MockitoBean
    private RazorpayGatewayClient razorpayGatewayClient;

    private static String hmacHex(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void endToEndCastingCallApplicationsAuditionsConfirmationsBookingsMessagesAndPayments() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String sfx = UUID.randomUUID().toString().substring(0, 8);

        when(razorpayGatewayClient.createOrder(anyString(), anyString(), anyLong(), anyString(), anyString(), anyMap()))
                .thenAnswer(inv -> new RazorpayGatewayClient.RazorpayOrderResult(
                        "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14),
                        inv.getArgument(2), inv.getArgument(3), inv.getArgument(4), "created"));

        // Seed Admin, 1 Production Company, 1 Casting Company, 3 Professionals (2 Approved, 1 Pending)
        UserAccount admin = new UserAccount("Admin " + sfx, "adm-e2e-" + sfx + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(admin);

        UserAccount phUser = new UserAccount("SilverScreen PC " + sfx, "pc-e2e-" + sfx + "@example.org", "Secret123!", UserRole.PRODUCTION_HOUSE);
        phUser.setVerificationStatus(VerificationStatus.APPROVED);
        phUser = userAccountRepository.save(phUser);
        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(phUser);
        ph.setCompanyName("SilverScreen Studios " + sfx);
        ph.setCompanyType("Private Limited");
        ph.setYearEstablished(2020);
        ph.setRegisteredOfficeAddress("Bandra West");
        ph.setCity("Mumbai");
        ph.setState("Maharashtra");
        ph.setOfficialEmail(phUser.getEmail());
        ph.setPhoneNumber("+919820012345");
        ph.setWhatsappNumber("+919820012345");
        ph.setContactPersonName("Aarav Mehta");
        ph.setContactPersonDesignation("Producer");
        ph.setContactPersonMobile("+919820012345");
        ph.setContactPersonEmail(phUser.getEmail());
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph.setVerificationStatus("APPROVED");
        ph.setVerifiedBadge(true);
        ph = productionHouseRepository.save(ph);

        CastingCompany cc = new CastingCompany();
        cc.setRepresentativeName("Kavya Rao");
        cc.setOrganizationType("Casting Agency");
        cc.setCompanyName("Apex Casting " + sfx);
        cc.setCompanyLogoPath("/images/ew-logo.png");
        cc.setCompanyEmail("cc-e2e-" + sfx + "@example.org");
        cc.setContactNumber("+919880012345");
        cc.setPasswordHash(passwordService.hash("Secret123!"));
        cc.setCompanyAddress("Indiranagar");
        cc.setCity("Bengaluru");
        cc.setState("Karnataka");
        cc.setCountry("India");
        cc.setYearEstablished(2017);
        cc.setProjectTypesInterest("Film, Web Series, Ad");
        cc.setTalentSought("Actors, Models, Action Talent");
        cc.setCompanyDescription("Full-service Bengaluru casting bureau.");
        cc.setAccountStatus("Approved");
        cc.setVerifiedBadge(true);
        cc.setSubscriptionActive(true);
        cc.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        cc.setActivePassCode("PASS_3_SUBSCRIPTION");
        cc = castingCompanyRepository.save(cc);

        ArtistProfile actor1 = seedActor("Pro One " + sfx, "pro1-" + sfx + "@example.org", VerificationStatus.APPROVED, true);
        ArtistProfile actor2 = seedActor("Pro Two " + sfx, "pro2-" + sfx + "@example.org", VerificationStatus.APPROVED, true);
        ArtistProfile actor3Pending = seedActor("Pro Pending " + sfx, "pro3-" + sfx + "@example.org", VerificationStatus.APPROVED, false);
        UserAccount u3 = userAccountRepository.findByEmailIgnoreCase("pro3-" + sfx + "@example.org").orElseThrow();

        MockHttpSession admSession = loginSession(mockMvc, "/api/auth/admin/login", "{\"email\":\"" + admin.getEmail() + "\",\"password\":\"Secret123!\"}");
        MockHttpSession phSession = loginSession(mockMvc, "/api/auth/production-house/login", "{\"email\":\"" + phUser.getEmail() + "\",\"password\":\"Secret123!\"}");
        MockHttpSession ccSession = loginSession(mockMvc, "/api/auth/login", "{\"email\":\"" + cc.getCompanyEmail() + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}");
        MockHttpSession pro1Session = loginSession(mockMvc, "/api/auth/actors/login", "{\"email\":\"pro1-" + sfx + "@example.org\",\"password\":\"Secret123!\"}");
        MockHttpSession pro2Session = loginSession(mockMvc, "/api/auth/actors/login", "{\"email\":\"pro2-" + sfx + "@example.org\",\"password\":\"Secret123!\"}");
        MockHttpSession pro3PendingSession = loginSession(mockMvc, "/api/auth/actors/login", "{\"email\":\"pro3-" + sfx + "@example.org\",\"password\":\"Secret123!\"}");
        // Revert actor3 verification status to PENDING so session checks unapproved server gate on apply!
        u3.setVerificationStatus(VerificationStatus.PENDING);
        userAccountRepository.save(u3);
        actor3Pending.setProfileVerified(false);
        actor3Pending.setVerificationStatus("Pending");
        artistProfileRepository.save(actor3Pending);

        // Seed a Legacy CC project (pre-refactor) to verify it stays visible with LEGACY_CC tag
        // while Audition Request dropdowns ONLY show accepted Face Request projects!
        CastingProject legacyProj = new CastingProject();
        legacyProj.setCompanyId(cc.getId());
        legacyProj.setProjectTitle("Legacy Studio Film " + sfx);
        legacyProj.setProjectType("Film");
        legacyProj.setProjectDetails("Old CC-created project before refactor.");
        legacyProj.setTargetCategory("Actor");
        legacyProj.setProjectSource("LEGACY_CC");
        legacyProj.setStatus("ACTIVE");
        legacyProj = castingProjectRepository.save(legacyProj);

        // Seed 1 portfolio post + 1 internal promo clip (must be filtered) + 1 prior credit for actor1
        UserAccount actor1User = userAccountRepository.findFirstByEmailIgnoreCase(actor1.getEmail()).orElseThrow();
        ProfessionalVideo actorPost = new ProfessionalVideo();
        actorPost.setUser(actor1User);
        actorPost.setTitle("Action Monologue Reel " + sfx);
        actorPost.setCategory("Drama");
        actorPost.setVideoType("PORTFOLIO");
        actorPost.setFileName("action-reel.mp4");
        actorPost.setVideoUrl("/uploads/videos/action-reel.mp4");
        actorPost.setDurationLabel("01:20");
        actorPost.setDescription("Climactic interrogation scene reel.");
        professionalVideoRepository.save(actorPost);

        ProfessionalVideo promoVideo = new ProfessionalVideo();
        promoVideo.setUser(actor1User);
        promoVideo.setTitle("Internal Promo Clip " + sfx);
        promoVideo.setCategory("Promo");
        promoVideo.setVideoType("COMPANY_PROMO");
        promoVideo.setFileName("promo.mp4");
        promoVideo.setVideoUrl("/uploads/videos/promo.mp4");
        professionalVideoRepository.save(promoVideo);

        ProjectApplication prevCredit = new ProjectApplication();
        prevCredit.setProjectId(legacyProj.getId());
        prevCredit.setArtistId(actor1.getId());
        prevCredit.setRoleName("Detective Kabir");
        prevCredit.setAssignedRole("Detective Kabir");
        prevCredit.setStatus("SELECTED");
        projectApplicationRepository.save(prevCredit);

        // Verify CC project creation is blocked on server (both routes -> 403) & UI has no Create Project buttons
        mockMvc.perform(post("/api/dashboard/projects")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON).content("{\"projectTitle\":\"Blocked\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/casting/portal/projects")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON).content("{\"projectTitle\":\"Blocked\"}"))
                .andExpect(status().isForbidden());

        MvcResult dashJsRes = mockMvc.perform(get("/js/ew-dashboard.js")).andExpect(status().isOk()).andReturn();
        String dashJs = dashJsRes.getResponse().getContentAsString();
        assertFalse(dashJs.contains("Publish Movie Project"));
        assertFalse(dashJs.contains("+ Post Casting Call"));
        MvcResult boardJsRes = mockMvc.perform(get("/js/ew-cast-board.js")).andExpect(status().isOk()).andReturn();
        assertFalse(boardJsRes.getResponse().getContentAsString().contains("+ Create Movie Project"));

        // 1. PC creates Face Request with synopsis, language, location & PRIVATE confidential script
        MockMultipartFile confidentialScript = new MockMultipartFile("referenceFiles", "secret_script_" + sfx + ".pdf", "application/pdf", "%PDF-TOP-SECRET".getBytes());
        String charsJson = "[{\"name\":\"Inspector Vikram\",\"roleDescription\":\"Lead investigator\",\"gender\":\"Male\",\"ageMin\":25,\"ageMax\":35,\"language\":\"Hindi\",\"lookOrSkills\":\"Action\",\"actorsNeeded\":1,\"budgetPerActor\":75000}]";
        MvcResult createRes = mockMvc.perform(multipart("/api/production-house/face-requests")
                        .file(confidentialScript)
                        .session(phSession)
                        .param("projectName", "Silent Harbor " + sfx)
                        .param("projectType", "Film")
                        .param("synopsis", "Mystery thriller across coastal ports.")
                        .param("language", "Hindi")
                        .param("shootLocation", "Kochi")
                        .param("referenceVisibility", "PRIVATE_SELECTED_ONLY")
                        .param("auditionStartDate", LocalDate.now().plusDays(1).toString())
                        .param("auditionEndDate", LocalDate.now().plusDays(4).toString())
                        .param("shootStartDate", LocalDate.now().plusDays(15).toString())
                        .param("shootEndDate", LocalDate.now().plusDays(25).toString())
                        .param("castingCompanyIds", "[" + cc.getId() + "]")
                        .param("charactersJson", charsJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].synopsis").value("Mystery thriller across coastal ports."))
                .andExpect(jsonPath("$[0].language").value("Hindi"))
                .andReturn();
        JsonNode frNode = objectMapper.readTree(createRes.getResponse().getContentAsString()).get(0);
        Long frId = frNode.get("id").asLong();
        Long charId = frNode.get("characters").get(0).get("id").asLong();
        FaceRequest frEntity = faceRequestRepository.findById(frId).orElseThrow();
        frEntity.setPaymentModel("LEGACY_ESCROW");
        faceRequestRepository.save(frEntity);

        // Before Accepting (SENT): no linked CastingProject created yet; auditionRequestProjects is empty!
        mockMvc.perform(get("/api/dashboard/projects").session(ccSession).param("filter", "FACE_REQUEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/dashboard/ops/auditions").session(ccSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditionRequestProjects", hasSize(0)));

        // 2. CC views full About Project & About Company details on incoming request; rejects without reason -> 400; accepts -> auto-creates linked CastingProject!
        mockMvc.perform(get("/api/dashboard/face-requests").session(ccSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].aboutProject.projectName").value("Silent Harbor " + sfx))
                .andExpect(jsonPath("$[0].aboutProject.synopsis").value("Mystery thriller across coastal ports."))
                .andExpect(jsonPath("$[0].aboutCompany.companyName").value("SilverScreen Studios " + sfx))
                .andExpect(jsonPath("$[0].aboutCompany.companyType").value("Private Limited"))
                .andExpect(jsonPath("$[0].aboutCompany.verifiedBadge").value(true));

        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/respond")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"REJECT\"}"))
                .andExpect(status().isBadRequest());

        MvcResult acceptRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/respond")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CASTING_CALL_LIVE"))
                .andExpect(jsonPath("$.castingCallPost.status").value("LIVE"))
                .andExpect(jsonPath("$.linkedProjectId", notNullValue()))
                .andReturn();
        Long linkedProjId = objectMapper.readTree(acceptRes.getResponse().getContentAsString()).get("linkedProjectId").asLong();

        // Confirm project appears in Casting Projects alongside preserved Legacy project
        mockMvc.perform(get("/api/dashboard/projects").session(ccSession).param("filter", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + linkedProjId + ")].projectSource").value("FACE_REQUEST"))
                .andExpect(jsonPath("$[?(@.id==" + linkedProjId + ")].workflowStatus").value("CASTING_CALL_PUBLISHED"))
                .andExpect(jsonPath("$[?(@.id==" + legacyProj.getId() + ")].projectSource").value("LEGACY_CC"));

        // CC cannot edit PC movie details (403), only update Studio Casting Notes (200)
        mockMvc.perform(put("/api/dashboard/projects/" + linkedProjId)
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectTitle\":\"Hijacked Title\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/dashboard/projects/" + linkedProjId + "/casting-notes")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"castingNotes\":\"Look for martial arts stunt background.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.castingNotes").value("Look for martial arts stunt background."));

        MvcResult postRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/casting-call")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publishNow\":true,\"auditionLocation\":\"Bengaluru / Self-Tape\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVE"))
                .andExpect(jsonPath("$.productionHouseVerified").value(true))
                .andReturn();
        Long postId = objectMapper.readTree(postRes.getResponse().getContentAsString()).get("id").asLong();

        // Publishing Casting Call updates project status & makes ONLY accepted FR project appear in auditionRequestProjects dropdown with characters!
        mockMvc.perform(get("/api/dashboard/projects").session(ccSession).param("filter", "FACE_REQUEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(linkedProjId))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].workflowStatus").value("CASTING_CALL_PUBLISHED"));

        MvcResult audDropRes = mockMvc.perform(get("/api/dashboard/ops/auditions").session(ccSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditionRequestProjects", hasSize(1)))
                .andExpect(jsonPath("$.auditionRequestProjects[0].id").value(linkedProjId))
                .andExpect(jsonPath("$.auditionRequestProjects[0].characters[0].characterName").value("Inspector Vikram"))
                .andReturn();
        assertFalse(audDropRes.getResponse().getContentAsString().contains("Legacy Studio Film " + sfx)
                && objectMapper.readTree(audDropRes.getResponse().getContentAsString()).get("auditionRequestProjects").toString().contains("Legacy Studio Film " + sfx));

        // PC updates request -> linked CC project reflects 'Updated by Production Company' notice
        mockMvc.perform(put("/api/production-house/face-requests/" + frId)
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Updated schedule priority from PC\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/projects").session(ccSession).param("filter", "FACE_REQUEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].updatedByProductionNotice").value(true));

        MvcResult publicRes = mockMvc.perform(get("/api/public/casting-calls").param("companyId", String.valueOf(cc.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + postId + ")].title").value("Silent Harbor " + sfx))
                .andExpect(jsonPath("$[?(@.id==" + postId + ")].productionHouseId").value(ph.getId().intValue()))
                .andExpect(jsonPath("$[?(@.id==" + postId + ")].castingCompanyId").value(cc.getId().intValue()))
                .andReturn();
        String pubBody = publicRes.getResponse().getContentAsString();
        assertFalse(pubBody.contains("secret_script_"));
        assertFalse(pubBody.contains("75000"));
        assertFalse(pubBody.contains("budgetPerActor"));

        // Pro1 can also save Face Request Casting Call to Wishlist via /api/platform/wishlist
        mockMvc.perform(post("/api/platform/wishlist")
                        .session(pro1Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemType\":\"FACE_CALL\",\"targetId\":" + postId + ",\"title\":\"Silent Harbor\",\"subtitle\":\"Apex Casting\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemType").value("FACE_CALL"));

        // 3. Unapproved Professional blocked (403); Closed post blocked (409); Approved Pro1 applies; CC shortlists applicant; CC batch-invites Pro2
        mockMvc.perform(post("/api/professionals/workspace/casting-calls/" + postId + "/apply")
                        .session(pro3PendingSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + ",\"coverMessage\":\"Please consider me\"}"))
                .andExpect(status().isForbidden());

        MvcResult appRes = mockMvc.perform(post("/api/professionals/workspace/casting-calls/" + postId + "/apply")
                        .session(pro1Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + ",\"coverMessage\":\"Trained action lead\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long appId = objectMapper.readTree(appRes.getResponse().getContentAsString()).get("id").asLong();

        // Pause -> blocks apply with 409 -> re-LIVE
        mockMvc.perform(patch("/api/dashboard/face-requests/" + frId + "/casting-call/status")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/professionals/workspace/casting-calls/" + postId + "/apply")
                        .session(pro2Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + "}"))
                .andExpect(status().isConflict());

        // CC shortlists Pro1's application for audition
        MvcResult revRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/applications/" + appId + "/review")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"SHORTLIST_FOR_AUDITION\",\"notes\":\"Great match\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED_FOR_AUDITION"))
                .andReturn();
        Long pro1AuditionId = objectMapper.readTree(revRes.getResponse().getContentAsString()).get("linkedAuditionId").asLong();

        // CC also batch-invites Pro2 -> Pro2 responds ACCEPT with self-tape
        MvcResult batchInvRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/auditions/invite-batch")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + ",\"artistIds\":[" + actor2.getId() + "],\"auditionMode\":\"SELF_TAPE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long inv2Id = objectMapper.readTree(batchInvRes.getResponse().getContentAsString()).get(0).get("id").asLong();
        mockMvc.perform(post("/api/professionals/workspace/audition-invites/" + inv2Id + "/respond")
                        .session(pro2Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\",\"selfTapeVideoUrl\":\"https://video.example.org/tape2.mp4\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // 4. Server Guard: block Send to Production BEFORE >=1 audition completed -> 409 CONFLICT!
        MvcResult sl1Res = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/shortlist")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + ",\"artistId\":" + actor1.getId() + ",\"auditionId\":" + pro1AuditionId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long sp1Id = objectMapper.readTree(sl1Res.getResponse().getContentAsString()).get("id").asLong();
        MvcResult sl2Res = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/shortlist")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + charId + ",\"artistId\":" + actor2.getId() + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long sp2Id = objectMapper.readTree(sl2Res.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/share")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shortlistIds\":[" + sp1Id + "," + sp2Id + "]}"))
                .andExpect(status().isConflict());

        // Record COMPLETED audition for Pro1 -> Share now succeeds!
        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/auditions/" + pro1AuditionId + "/result")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"notes\":\"Natural performance\",\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/share")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shortlistIds\":[" + sp1Id + "," + sp2Id + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROFILES_SHARED"));

        // Verify enriched non-contact artist profile, posts, and previous works while redacting contact info
        MvcResult sharedListRes = mockMvc.perform(get("/api/production-house/shortlisted-profiles")
                        .session(phSession).param("faceRequestId", frId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].artistProfile.bio").value("Theatre & feature film performer."))
                .andExpect(jsonPath("$[0].artistProfile.height").value("5'11\""))
                .andExpect(jsonPath("$[?(@.id == " + sp1Id + ")].artistProfile.auditionRating").value(hasItem(5)))
                .andExpect(jsonPath("$[?(@.id == " + sp1Id + ")].artistPosts[0].title").value(hasItem("Action Monologue Reel " + sfx)))
                .andExpect(jsonPath("$[?(@.id == " + sp1Id + ")].previousWorks[0].title").value(hasItem("Legacy Studio Film " + sfx)))
                .andExpect(jsonPath("$[?(@.id == " + sp1Id + ")].previousWorks[0].roleName").value(hasItem("Detective Kabir")))
                .andReturn();
        String sharedJson = sharedListRes.getResponse().getContentAsString();
        assertFalse(sharedJson.contains(actor1.getEmail()), "Direct actor email must never leak to Production House");
        assertFalse(sharedJson.contains("+919820000111"), "Direct actor phone must never leak to Production House");
        assertFalse(sharedJson.contains("Internal Promo Clip " + sfx), "Company promos must not appear in artistPosts");

        // 5. PC confirms ONLY sp1 (keeps sp2 on HOLD) -> Send Confirmed List to CC
        mockMvc.perform(post("/api/production-house/shortlisted-profiles/" + sp1Id + "/decision")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"SELECT\",\"note\":\"Locked for Vikram\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/confirmed-list")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Proceed with Inspector Vikram booking\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMATION_SENT"));

        // 6. Server Guard: Booking Offer for unconfirmed sp2 BLOCKED (409); Booking Offer for confirmed sp1 SUCCEEDS -> Pro1 Accepts!
        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/booking-offers")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shortlistedProfileId\":" + sp2Id + ",\"totalFeeAmount\":80000,\"advanceAmount\":20000}"))
                .andExpect(status().isConflict());

        MvcResult boRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/booking-offers")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shortlistedProfileId\":" + sp1Id + ",\"roleName\":\"Inspector Vikram\",\"totalFeeAmount\":100000,\"advanceAmount\":40000,\"termsNote\":\"Escrow backed\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OFFER_SENT"))
                .andReturn();
        Long offerId = objectMapper.readTree(boRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/professionals/workspace/booking-offers/" + offerId + "/respond")
                        .session(pro1Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\",\"note\":\"Shoot dates locked!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // 7. Agreement + Payment Request + Razorpay Order & Verify + Confirm Receipt + Pay Advance -> Offer status becomes CONFIRMED!
        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/agreement/accept").session(phSession)).andExpect(status().isOk());
        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/agreement/accept").session(ccSession)).andExpect(status().isOk());
        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/final-select").session(phSession).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
        MvcResult prRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/payment-request").session(ccSession).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isCreated()).andReturn();
        Long prId = objectMapper.readTree(prRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult orderRes = mockMvc.perform(post("/api/payments/create-order").session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"FACE_REQUEST_PAYMENT\",\"paymentRequestId\":" + prId + ",\"faceRequestId\":" + frId + ",\"paymentMethod\":\"UPI\"}}"))
                .andExpect(status().isCreated()).andReturn();
        String orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString()).get("orderId").asString();
        String payId = "pay_e2e_" + sfx;
        mockMvc.perform(post("/api/payments/verify").session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + orderId + "\",\"razorpay_payment_id\":\"" + payId + "\",\"razorpay_signature\":\"" + hmacHex(orderId + "|" + payId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.verified").value(true));

        mockMvc.perform(post("/api/dashboard/face-requests/payment-requests/" + prId + "/confirm-receipt").session(ccSession))
                .andExpect(status().isOk());

        MvcResult ccFinRes = mockMvc.perform(get("/api/dashboard/face-requests/" + frId + "/finance").session(ccSession)).andExpect(status().isOk()).andReturn();
        Long apId = objectMapper.readTree(ccFinRes.getResponse().getContentAsString()).get("actorPayments").get(0).get("id").asLong();
        mockMvc.perform(post("/api/dashboard/face-requests/actor-payments/" + apId + "/pay")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"NEFT\",\"referenceId\":\"UTR-" + sfx + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/professionals/workspace/face-requests").session(pro1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingOffers[0].status").value("CONFIRMED"));

        // 8. Messaging Isolation + Read Receipts + Admin Dispute View + Read-Only on COMPLETE
        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/messages")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"PC to CC only message\",\"characterId\":" + charId + "}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/professionals/workspace/face-requests/" + frId + "/messages")
                        .session(pro1Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Pro1 private message to CC\"}"))
                .andExpect(status().isCreated());

        // Pro1 NEVER sees PC's messages; PC NEVER sees Pro1's messages!
        MvcResult pro1Msgs = mockMvc.perform(get("/api/professionals/workspace/face-requests/" + frId + "/messages").session(pro1Session))
                .andExpect(status().isOk()).andReturn();
        assertFalse(pro1Msgs.getResponse().getContentAsString().contains("PC to CC only message"));

        MvcResult pcMsgs = mockMvc.perform(get("/api/production-house/face-requests/" + frId + "/messages").session(phSession))
                .andExpect(status().isOk()).andReturn();
        assertFalse(pcMsgs.getResponse().getContentAsString().contains("Pro1 private message to CC"));

        // Admin inspects full request threads for disputes
        MvcResult admMsgs = mockMvc.perform(get("/api/admin/face-request-finance/face-requests/" + frId + "/messages").session(admSession))
                .andExpect(status().isOk()).andReturn();
        assertTrue(admMsgs.getResponse().getContentAsString().contains("PC to CC only message"));
        assertTrue(admMsgs.getResponse().getContentAsString().contains("Pro1 private message to CC"));

        // Mark COMPLETED -> messaging becomes Read-Only (409 CONFLICT)!
        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/complete").session(ccSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/messages")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Should fail after completion\"}"))
                .andExpect(status().isConflict());
    }

    private ArtistProfile seedActor(String name, String email, VerificationStatus status, boolean verified) {
        UserAccount u = new UserAccount(name, email, "Secret123!", UserRole.ACTOR);
        u.setPhone("+919820000111");
        u.setVerificationStatus(status);
        userAccountRepository.save(u);

        ArtistProfile a = new ArtistProfile();
        a.setFullName(name);
        a.setEmail(email);
        a.setPhone("+919820000111");
        a.setCategory("Actor");
        a.setGender("Male");
        a.setAge(29);
        a.setCity("Mumbai");
        a.setAgencyName("Independent");
        a.setExpertise("Experienced");
        a.setLanguages("Hindi, English");
        a.setSkills("Action, Drama");
        a.setBio("Theatre & feature film performer.");
        a.setHeight("5'11\"");
        a.setShowcaseBadge(verified);
        a.setAvatarUrl("/images/talent-actor.jpg");
        a.setProfileVerified(verified);
        a.setVerificationStatus(verified ? "Verified" : "Pending");
        return artistProfileRepository.save(a);
    }

    private MockHttpSession loginSession(MockMvc mockMvc, String uri, String jsonBody) throws Exception {
        return (MockHttpSession) mockMvc.perform(post(uri).contentType(MediaType.APPLICATION_JSON).content(jsonBody))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }
}
