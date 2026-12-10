package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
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
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class CastingPostsIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private CastingCompanyRepository castingCompanyRepository;
    @Autowired
    private CastingProjectRepository castingProjectRepository;
    @Autowired
    private VendorNotificationRepository notificationRepository;
    @Autowired
    private PasswordService passwordService;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void castingCompanyPostsCreateUploadBroadcastCrossDashboardEngageAndDelete() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Rohan Rao " + suffix);
        studio.setOrganizationType("Feature Film Studio");
        studio.setTalentSought("Lead Actor, Model");
        studio.setProjectTypesInterest("Feature Film, Web Series");
        studio.setCompanyName("Kaveri Pictures " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail("cast-post-" + suffix + "@example.org");
        studio.setContactNumber("+91 9845009911");
        studio.setWebsite("https://kaveripictures.example.org");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Indiranagar");
        studio.setCity("Bengaluru");
        studio.setState("Karnataka");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature film production and talent casting");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(45));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio.setActivePassName("Subscription Pass");
        studio = castingCompanyRepository.save(studio);

        CastingCompany otherStudio = new CastingCompany();
        otherStudio.setRepresentativeName("Other Rep " + suffix);
        otherStudio.setCompanyName("Other Studio " + suffix);
        otherStudio.setCompanyLogoPath("/uploads/logos/other.png");
        otherStudio.setCompanyEmail("other-post-" + suffix + "@example.org");
        otherStudio.setContactNumber("+91 9845009922");
        otherStudio.setPasswordHash(passwordService.hash("Secret123!"));
        otherStudio.setCompanyAddress("Andheri");
        otherStudio.setCity("Mumbai");
        otherStudio.setState("Maharashtra");
        otherStudio.setCountry("India");
        otherStudio.setCompanyDescription("Other casting house");
        otherStudio.setAccountStatus("Approved");
        otherStudio.setSubscriptionActive(true);
        otherStudio.setSubscriptionExpiry(LocalDate.now().plusDays(45));
        otherStudio.setActivePassCode("PASS_3_SUBSCRIPTION");
        otherStudio = castingCompanyRepository.save(otherStudio);

        CastingProject project = new CastingProject();
        project.setCompanyId(studio.getId());
        project.setProjectTitle("Monsoon Raga " + suffix);
        project.setProjectType("Feature Film");
        project.setProductionHouseName(studio.getCompanyName());
        project.setCastingCompanyName(studio.getCompanyName());
        project.setProjectDetails("Musical drama casting lead actors.");
        project.setProjectLanguage("Hindi");
        project.setProjectStage("Pre-production");
        project.setTargetCategory("Actor");
        project.setLocation("Bengaluru");
        project.setPostedDate(LocalDate.now());
        project = castingProjectRepository.save(project);

        UserAccount actor = new UserAccount("Actor Fan " + suffix, "act-cp-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        actor.setVerificationStatus(VerificationStatus.APPROVED);
        actor = userAccountRepository.save(actor);

        UserAccount investor = new UserAccount("Investor Fan " + suffix, "inv-cp-" + suffix + "@example.org", "Secret123!", UserRole.INVESTOR);
        investor.setVerificationStatus(VerificationStatus.APPROVED);
        investor = userAccountRepository.save(investor);

        UserAccount vendor = new UserAccount("Vendor User " + suffix, "vnd-cp-" + suffix + "@example.org", "Secret123!", UserRole.VENDOR);
        vendor.setVerificationStatus(VerificationStatus.APPROVED);
        vendor = userAccountRepository.save(vendor);

        MockHttpSession castSession = loginCompany(mockMvc, studio.getCompanyEmail());
        MockHttpSession otherSession = loginCompany(mockMvc, otherStudio.getCompanyEmail());
        MockHttpSession actorSession = loginPortal(mockMvc, "/api/auth/actors/login", actor.getEmail());
        MockHttpSession investorSession = loginPortal(mockMvc, "/api/auth/investors/login", investor.getEmail());
        MockHttpSession vendorSession = loginPortal(mockMvc, "/api/auth/vendors/login", vendor.getEmail());

        // 1. Create Casting Post referencing CastingCompany details + linked CastingProject
        String createPayload = objectMapper.writeValueAsString(java.util.Map.of(
                "title", "Lead Auditions Open — " + suffix,
                "category", "CASTING_CALL",
                "postType", "ANNOUNCEMENT",
                "projectId", project.getId(),
                "ctaLabel", "Apply Now",
                "targetDashboards", "ACTOR,INVESTOR",
                "broadcastToAll", true,
                "pinned", false,
                "tags", "#AuditionsOpen #MonsoonRaga",
                "description", "Auditions open in Bengaluru for Monsoon Raga lead roles."
        ));

        MvcResult createRes = mockMvc.perform(post("/api/dashboard/casting-posts")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyName").value(studio.getCompanyName()))
                .andExpect(jsonPath("$.organizationType").value("Feature Film Studio"))
                .andExpect(jsonPath("$.city").value("Bengaluru"))
                .andExpect(jsonPath("$.projectTitle").value(project.getProjectTitle()))
                .andExpect(jsonPath("$.ctaLink").value("https://kaveripictures.example.org"))
                .andExpect(jsonPath("$.broadcasted").value(true))
                .andExpect(jsonPath("$.notifiedCount").value(greaterThanOrEqualTo(2)))
                .andReturn();

        Long postId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Upload media photo and background poster
        MockMultipartFile mediaFile = new MockMultipartFile(
                "file", "audition-poster.png", "image/png", "fake-png-bytes".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/dashboard/casting-posts/" + postId + "/media")
                        .file(mediaFile)
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaUrl").value(containsString("/uploads/casting-posts/")))
                .andExpect(jsonPath("$.postType").value("PHOTO"));

        MockMultipartFile bgFile = new MockMultipartFile(
                "file", "backdrop.jpg", "image/jpeg", "fake-jpg-bytes".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/dashboard/casting-posts/" + postId + "/background")
                        .file(bgFile)
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backgroundImageUrl").value(containsString("/uploads/casting-posts/")));

        // 3. Notifications delivered to targeted roles only
        assertTrue(notificationRepository.findByRecipientOrderByCreatedAtDesc(actor).stream()
                .anyMatch(n -> "CASTING_PROMO_POST".equals(n.getType()) && postId.equals(n.getReferenceId())));
        assertTrue(notificationRepository.findByRecipientOrderByCreatedAtDesc(investor).stream()
                .anyMatch(n -> "CASTING_PROMO_POST".equals(n.getType()) && postId.equals(n.getReferenceId())));
        assertFalse(notificationRepository.findByRecipientOrderByCreatedAtDesc(vendor).stream()
                .anyMatch(n -> "CASTING_PROMO_POST".equals(n.getType()) && postId.equals(n.getReferenceId())));

        // 4. Target dashboards see post & increment views; non-target role does not see it
        mockMvc.perform(get("/api/platform/casting-posts").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + postId + ")].title").value(hasItem("Lead Auditions Open — " + suffix)));

        mockMvc.perform(get("/api/platform/casting-posts").session(investorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + postId + ")].id").value(hasItem(postId.intValue())));

        mockMvc.perform(get("/api/platform/casting-posts").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + postId + ")]").isEmpty());

        // 5. Like, comment, and 5-star review from target dashboards
        mockMvc.perform(post("/api/platform/casting-posts/" + postId + "/like").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likesCount").value(1));

        mockMvc.perform(post("/api/platform/casting-posts/" + postId + "/comment")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Interested in the lead role!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments", hasItem(containsString("Interested in the lead role!"))));

        mockMvc.perform(post("/api/platform/casting-posts/" + postId + "/review")
                        .session(investorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Strong studio slate!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ratingCount").value(1))
                .andExpect(jsonPath("$.avgRating").value(5.0));

        // 6. Edit post (PUT) + Pin toggle + verify analytics in Casting Dashboard list
        String updatePayload = objectMapper.writeValueAsString(java.util.Map.of(
                "title", "Updated Lead Auditions — " + suffix,
                "category", "PROJECT_LAUNCH",
                "postType", "PHOTO",
                "city", "Mumbai",
                "targetDashboards", "ACTOR,INVESTOR",
                "broadcastToAll", false,
                "pinned", true,
                "description", "Updated audition venue to Mumbai."
        ));
        mockMvc.perform(put("/api/dashboard/casting-posts/" + postId)
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/dashboard/casting-posts/" + postId)
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Lead Auditions — " + suffix))
                .andExpect(jsonPath("$.city").value("Mumbai"))
                .andExpect(jsonPath("$.category").value("PROJECT_LAUNCH"))
                .andExpect(jsonPath("$.description").value("Updated audition venue to Mumbai."));

        mockMvc.perform(patch("/api/dashboard/casting-posts/" + postId + "/pin").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(false));

        mockMvc.perform(patch("/api/dashboard/casting-posts/" + postId + "/pin").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(true));

        mockMvc.perform(get("/api/dashboard/casting-posts").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(postId))
                .andExpect(jsonPath("$[0].viewsCount").value(2))
                .andExpect(jsonPath("$[0].likesCount").value(1))
                .andExpect(jsonPath("$[0].ratingCount").value(1));

        // 7. Another studio cannot delete this studio's post; owner can
        mockMvc.perform(delete("/api/dashboard/casting-posts/" + postId).session(otherSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/dashboard/casting-posts/" + postId).session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));

        // 8. Studio profile picture/logo update & dashboard assets served cleanly
        MockMultipartFile logoFile = new MockMultipartFile(
                "file", "studio-avatar.png", "image/png", "fake-avatar-bytes".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/dashboard/profile/logo")
                        .file(logoFile)
                        .session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value(containsString("/uploads/logos/")))
                .andExpect(jsonPath("$.company.companyLogoPath").value(containsString("/uploads/logos/")));

        mockMvc.perform(get("/dashboard.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("casting-posts")))
                .andExpect(content().string(containsString("ep-logo-file")))
                .andExpect(content().string(containsString("ew-signout-btn")))
                .andExpect(content().string(containsString("ew-casting-posts.js")));

        mockMvc.perform(get("/js/ew-casting-posts.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EW_CASTING_POSTS")));
    }

    private MockHttpSession loginCompany(MockMvc mockMvc, String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    private MockHttpSession loginPortal(MockMvc mockMvc, String endpoint, String email) throws Exception {
        MvcResult res = mockMvc.perform(post(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }
}
