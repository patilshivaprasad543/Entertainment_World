package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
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

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class UnifiedPortalIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private BrandProfileRepository brandProfileRepository;

    @Autowired
    private TalentProfileRepository talentProfileRepository;

    @Autowired
    private ArtistProfileRepository artistProfileRepository;

    @Autowired
    private CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private PortalBridgeService portalBridgeService;

    @Test
    void unauthenticatedRequestsToProtectedPortalsAreRejected() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        mockMvc.perform(get("/api/admin/verifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/brand/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/brand/1/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/professional/overview")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/workflow/professional/applications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/session")).andExpect(status().isUnauthorized());
    }

    @Test
    void crossModuleSessionIsolationAndBrandProfessionalAdminWorkflow() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Admin login bridges BOTH SessionAuthService and SessionAuthHelper without ID collision
        UserAccount admin = new UserAccount("Test Admin", "adm-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        admin = userAccountRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + admin.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);
        assertNotNull(adminSession);
        assertEquals(admin.getId(), adminSession.getAttribute(SessionAuthService.SESSION_USER_ID));
        assertNotEquals(SessionAuthService.SESSION_USER_ID, SessionAuthHelper.SESSION_USER_ID);
        assertNotNull(adminSession.getAttribute(SessionAuthHelper.SESSION_USER_ID));

        mockMvc.perform(get("/api/admin/verifications").session(adminSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/stats").session(adminSession)).andExpect(status().isOk());

        // 2. Register pending Casting Company and approve via Admin Verification
        UserAccount castingUser = new UserAccount("Studio Lead", "cast-" + suffix + "@example.org", "Secret123!", UserRole.CASTING);
        castingUser.setOrganizationName("Horizon Pictures " + suffix);
        castingUser.setVerificationStatus(VerificationStatus.PENDING);
        castingUser = userAccountRepository.save(castingUser);
        portalBridgeService.ensureCastingCompanyForUser(castingUser, "Secret123!");

        mockMvc.perform(post("/api/admin/verifications/" + castingUser.getId() + "/approve").session(adminSession))
                .andExpect(status().isOk());

        CastingCompany syncedCompany = castingCompanyRepository.findByCompanyEmailIgnoreCase(castingUser.getEmail()).orElseThrow();
        assertEquals("Approved", syncedCompany.getAccountStatus());

        // 3. Professional creation syncs into both ArtistProfile and TalentProfile
        UserAccount pro = new UserAccount("Priya Nair", "pro-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        pro.setProfessionalCategory("Actor");
        pro.setCity("Mumbai");
        pro.setPhone("+91 9811122233");
        pro.setVerificationStatus(VerificationStatus.APPROVED);
        pro = userAccountRepository.save(pro);
        portalBridgeService.syncProfessionalProfiles(pro);

        ArtistProfile artist = artistProfileRepository.findByEmailIgnoreCase(pro.getEmail()).orElseThrow();
        TalentProfile talent = talentProfileRepository.findByAccountEmailIgnoreCase(pro.getEmail()).orElseThrow();
        assertEquals("Priya Nair", artist.getFullName());
        assertEquals("Priya Nair", talent.getFullName());

        // 4. Approved Brand signs in, gets own BrandProfile (never demo Atelier North), creates campaign & invites talent
        UserAccount brandUser = new UserAccount("Brand Lead", "brand-" + suffix + "@example.org", "Secret123!", UserRole.BRAND);
        brandUser.setOrganizationName("Lumen Consumer " + suffix);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(brandUser);

        MvcResult brandLogin = mockMvc.perform(post("/api/auth/brands/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + brandUser.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession brandSession = (MockHttpSession) brandLogin.getRequest().getSession(false);
        assertNotNull(brandSession);

        mockMvc.perform(get("/api/v1/brand/me").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brandName").value("Lumen Consumer " + suffix))
                .andExpect(jsonPath("$.subscriptionTier").value("FREE"))
                .andExpect(jsonPath("$.isProfileComplete").value(false));

        BrandProfile brandProfile = brandProfileRepository.findByAccountEmailIgnoreCase(brandUser.getEmail()).orElseThrow();

        mockMvc.perform(put("/api/v1/brand/" + brandProfile.getId() + "/profile")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brandName\":\"Lumen Consumer " + suffix + "\",\"contactPerson\":\"Brand Lead\",\"companyType\":\"Private Limited\",\"industryCategory\":\"Entertainment & Media\",\"gstin\":\"27AABCU9603R1ZM\",\"logoUrl\":\"https://lumen.example.com/logo.png\",\"permanentAddress\":\"42 Studio Road, Mumbai\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileComplete").value(true))
                .andExpect(jsonPath("$.contactPerson").value("Brand Lead"));

        mockMvc.perform(get("/api/v1/brand/" + brandProfile.getId() + "/overview").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscriptionTier").value("FREE"))
                .andExpect(jsonPath("$.isProfileComplete").value(true))
                .andExpect(jsonPath("$.featureFlags.PROJECT_POST").value(true));

        mockMvc.perform(get("/brand/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/brand/onboarding")).andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/brand/" + brandProfile.getId() + "/subscription")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planType\":\"FREE\"}"))
                .andExpect(status().isOk());

        MvcResult hireRes = mockMvc.perform(post("/api/v1/brand/" + brandProfile.getId() + "/requests")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"talentId\":" + talent.getId() + ",\"campaignTitle\":\"Launch Campaign\",\"message\":\"Interested in collaboration\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String hireJson = hireRes.getResponse().getContentAsString();
        assertTrue(hireJson.contains("Launch Campaign"));

        // 5. Professional signs in and sees the real Brand invitation
        MvcResult proLogin = mockMvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + pro.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession proSession = (MockHttpSession) proLogin.getRequest().getSession(false);
        assertNotNull(proSession);

        mockMvc.perform(get("/api/professional/brand-invitations").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].campaignTitle").value("Launch Campaign"));
    }
}
