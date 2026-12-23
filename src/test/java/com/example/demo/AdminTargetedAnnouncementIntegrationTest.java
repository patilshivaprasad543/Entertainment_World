package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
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

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class AdminTargetedAnnouncementIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private MockHttpSession createAndLogin(String loginPath, UserRole role, String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.org";
        UserAccount u = new UserAccount("Test " + role.name(), email, "Secret123!", role);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        u.setEmailVerified(true);
        userRepo.save(u);

        MvcResult res = mvc.perform(post(loginPath)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }

    @Test
    void adminDropdownCoversAllPortalsAndAnnouncementsRenderOnlyInTargetedDashboards() throws Exception {
        mvc.perform(get("/dashboards/admin.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"ALL\"")))
                .andExpect(content().string(containsString("value=\"ACTOR,USER\"")))
                .andExpect(content().string(containsString("value=\"ACTOR\"")))
                .andExpect(content().string(containsString("value=\"INFLUENCER\"")))
                .andExpect(content().string(containsString("value=\"CASTING\"")))
                .andExpect(content().string(containsString("value=\"BRAND\"")))
                .andExpect(content().string(containsString("value=\"EVENT_MANAGEMENT\"")))
                .andExpect(content().string(containsString("value=\"VENDOR\"")))
                .andExpect(content().string(containsString("value=\"INVESTOR\"")))
                .andExpect(content().string(containsString("shared-platform-hub.js?v=41")));

        mvc.perform(get("/js/shared-platform-hub.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("mountDashboardAdminAnnouncementsBanner")))
                .andExpect(content().string(containsString("ew-admin-announcements-strip")))
                .andExpect(content().string(containsString("ensureAnnouncementThemeStyles")))
                .andExpect(content().string(containsString("data-ew-ann-theme=\"ACTOR\"")))
                .andExpect(content().string(containsString("data-ew-ann-theme=\"USER\"")))
                .andExpect(content().string(not(containsString("Targeted updates for your portal"))));

        MockHttpSession adminSession = createAndLogin("/api/auth/admin/login", UserRole.ADMIN, "ann-admin");
        MockHttpSession vendorSession = createAndLogin("/api/auth/vendors/login", UserRole.VENDOR, "ann-vendor");
        MockHttpSession brandSession = createAndLogin("/api/auth/brands/login", UserRole.BRAND, "ann-brand");
        MockHttpSession actorSession = createAndLogin("/api/auth/actors/login", UserRole.ACTOR, "ann-actor");
        MockHttpSession influencerSession = createAndLogin("/api/auth/influencer/login", UserRole.INFLUENCER, "ann-inf");
        MockHttpSession userSession = createAndLogin("/api/auth/users/login", UserRole.USER, "ann-user");

        String tag = UUID.randomUUID().toString().substring(0, 6);
        String vendorTitle = "Vendor Only " + tag;
        String brandTitle = "Brand Only " + tag;
        String actorTitle = "Actor Only " + tag;
        String influencerTitle = "Influencer Only " + tag;
        String userTitle = "Audience Only " + tag;
        String allTitle = "Global Notice " + tag;

        // Non-admin blocked from creating announcements
        mvc.perform(post("/api/admin/announcements")
                        .session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Illegal\",\"targetRole\":\"VENDOR\",\"message\":\"No access\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/admin/announcements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + vendorTitle + "\",\"targetRole\":\"VENDOR\",\"message\":\"Vendor update\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("VENDOR"));

        mvc.perform(post("/api/admin/announcements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + brandTitle + "\",\"targetRole\":\"BRAND\",\"message\":\"Brand update\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("BRAND"));

        mvc.perform(post("/api/admin/announcements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + actorTitle + "\",\"targetRole\":\"ACTOR\",\"message\":\"Actor update\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("ACTOR"));

        mvc.perform(post("/api/admin/announcements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + influencerTitle + "\",\"targetRole\":\"INFLUENCER\",\"message\":\"Influencer update\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("INFLUENCER"));

        mvc.perform(post("/api/admin/announcements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + userTitle + "\",\"targetRole\":\"USER\",\"message\":\"User update\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("USER"));

        mvc.perform(post("/api/admin/announcements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + allTitle + "\",\"targetRole\":\"ALL\",\"message\":\"Everyone update\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("ALL"));

        // Vendor sees VENDOR + ALL, never BRAND, ACTOR, INFLUENCER, or USER
        mvc.perform(get("/api/platform/announcements").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(vendorTitle)))
                .andExpect(jsonPath("$[*].title", hasItem(allTitle)))
                .andExpect(jsonPath("$[*].title", not(hasItem(brandTitle))))
                .andExpect(jsonPath("$[*].title", not(hasItem(actorTitle))))
                .andExpect(jsonPath("$[*].title", not(hasItem(userTitle))));

        // Brand sees BRAND + ALL, never VENDOR or USER
        mvc.perform(get("/api/platform/announcements").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(brandTitle)))
                .andExpect(jsonPath("$[*].title", hasItem(allTitle)))
                .andExpect(jsonPath("$[*].title", not(hasItem(vendorTitle))))
                .andExpect(jsonPath("$[*].title", not(hasItem(userTitle))));

        // Actor sees ACTOR + ALL, never INFLUENCER, VENDOR, BRAND, or USER
        mvc.perform(get("/api/platform/announcements").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(actorTitle)))
                .andExpect(jsonPath("$[*].title", hasItem(allTitle)))
                .andExpect(jsonPath("$[*].title", not(hasItem(influencerTitle))))
                .andExpect(jsonPath("$[*].title", not(hasItem(vendorTitle))));

        // Influencer sees INFLUENCER + ALL, never ACTOR
        mvc.perform(get("/api/platform/announcements").session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(influencerTitle)))
                .andExpect(jsonPath("$[*].title", hasItem(allTitle)))
                .andExpect(jsonPath("$[*].title", not(hasItem(actorTitle))));

        // User sees USER + ALL, never VENDOR or BRAND (in both /api/platform/announcements & /api/user/portal/feed)
        mvc.perform(get("/api/platform/announcements").session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(userTitle)))
                .andExpect(jsonPath("$[*].title", hasItem(allTitle)))
                .andExpect(jsonPath("$[*].title", not(hasItem(vendorTitle))))
                .andExpect(jsonPath("$[*].title", not(hasItem(brandTitle))));

        mvc.perform(get("/api/user/portal/feed").session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.announcements[*].title", hasItem(userTitle)))
                .andExpect(jsonPath("$.announcements[*].title", hasItem(allTitle)))
                .andExpect(jsonPath("$.announcements[*].title", not(hasItem(vendorTitle))))
                .andExpect(jsonPath("$.announcements[*].title", not(hasItem(brandTitle))));
    }

    @Test
    void adminOverviewContainsAllEightNonAdminPortalsAndExcludesAdminAccounts() throws Exception {
        MockHttpSession adminSession = createAndLogin("/api/auth/admin/login", UserRole.ADMIN, "ov-admin");

        mvc.perform(get("/dashboards/admin.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("admin-dashboard.js?v=16")))
                .andExpect(content().string(containsString("admin-monitoring.js?v=16")))
                .andExpect(content().string(not(containsString("<option value=\"ADMIN\">Admin</option>"))));

        mvc.perform(get("/js/admin-monitoring.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("adm-portals-grid")))
                .andExpect(content().string(containsString("All Portal Modules &amp; Details")));

        mvc.perform(get("/api/admin/monitoring/overview").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portalsCount").value(8))
                .andExpect(jsonPath("$.portals[*].role", hasItem("USER")))
                .andExpect(jsonPath("$.portals[*].role", hasItem("ACTOR")))
                .andExpect(jsonPath("$.portals[*].role", hasItem("INFLUENCER")))
                .andExpect(jsonPath("$.portals[*].role", hasItem("CASTING")))
                .andExpect(jsonPath("$.portals[*].role", hasItem("BRAND")))
                .andExpect(jsonPath("$.portals[*].role", hasItem("EVENT_MANAGEMENT")))
                .andExpect(jsonPath("$.portals[*].role", hasItem("VENDOR")))
                .andExpect(jsonPath("$.portals[*].role", hasItem("INVESTOR")))
                .andExpect(jsonPath("$.portals[*].role", not(hasItem("ADMIN"))));

        mvc.perform(get("/api/admin/monitoring/users").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].role", not(hasItem("ADMIN"))));
    }
}
