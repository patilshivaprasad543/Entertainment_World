package com.example.demo.ui;

import com.example.demo.EntertainmentWorldApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
class UiDashboardsAndResponsiveIntegrationTest {

    @Autowired private WebApplicationContext wac;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    @Test
    void allWorkspaceDashboardsServeFormsNavigationResponsiveControlsAndLogoLightbox() throws Exception {
        List<String> dashboards = List.of(
                "/dashboards/unified.html",
                "/dashboards/actors.html",
                "/dashboards/users.html",
                "/dashboards/admin.html",
                "/dashboards/brands.html",
                "/dashboards/casting.html",
                "/dashboards/events.html",
                "/dashboards/investor.html",
                "/dashboards/vendors.html"
        );
        for (String path : dashboards) {
            mvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("ew-logo-lightbox.js")))
                    .andExpect(content().string(containsString("ew-logo.png")));
        }

        // Logged-in workspace dashboards must not embed the public index footer/chrome script
        List<String> loggedInWorkspaces = List.of(
                "/dashboards/actors.html",
                "/dashboards/users.html",
                "/dashboards/admin.html",
                "/dashboards/brands.html",
                "/dashboards/events.html",
                "/dashboards/investor.html",
                "/dashboards/vendors.html",
                "/dashboard.html"
        );
        for (String workspace : loggedInWorkspaces) {
            mvc.perform(get(workspace))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("ew-site-chrome.js"))))
                    .andExpect(content().string(not(containsString("ew-site-chrome.css"))));
        }

        // Responsive viewport & hamburger drawer toggles on separate primary portal dashboards
        mvc.perform(get("/dashboards/actors.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/actors-special.css")))
                .andExpect(content().string(containsString("name=\"viewport\"")))
                .andExpect(content().string(containsString("id=\"ew-menu-toggle\"")))
                .andExpect(content().string(containsString("id=\"ew-sidebar-backdrop\"")))
                .andExpect(content().string(containsString("id=\"complaint-form\"")))
                .andExpect(content().string(containsString("data-view=\"support\"")));

        mvc.perform(get("/dashboards/users.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/users-dashboard.css")))
                .andExpect(content().string(containsString("name=\"viewport\"")))
                .andExpect(content().string(containsString("id=\"ew-menu-toggle\"")))
                .andExpect(content().string(containsString("id=\"ew-sidebar-backdrop\"")))
                .andExpect(content().string(containsString("id=\"complaint-form\"")))
                .andExpect(content().string(containsString("data-view=\"support\"")))
                .andExpect(content().string(containsString("id=\"user-profile-form\"")))
                .andExpect(content().string(containsString("id=\"user-support-root\"")))
                .andExpect(content().string(containsString("data-view=\"downloaded-movies\"")));
    }

    @Test
    void allLoginPortalsAndResponsiveCssMediaQueriesExist() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/WEB-INF/jsp/index.jsp"));

        List<String> loginPages = List.of(
                "/unified-login.html",
                "/actors-login.html",
                "/admin-login.html",
                "/investor-login.html",
                "/login.html",
                "/users-login.html",
                "/vendors-login.html"
        );
        for (String login : loginPages) {
            mvc.perform(get(login))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("ew-logo-lightbox.js")))
                    .andExpect(content().string(containsString("<form")));
        }

        String actorsCss = Files.readString(Path.of("src/main/resources/static/css/actors-special.css"));
        String usersCss = Files.readString(Path.of("src/main/resources/static/css/users-dashboard.css"));
        String proCss = Files.readString(Path.of("src/main/resources/static/css/professional-dashboard.css"));

        assertTrue(actorsCss.contains("@media"), "actors-special.css must include responsive breakpoints");
        assertTrue(usersCss.contains("@media"), "users-dashboard.css must include responsive breakpoints");
        assertTrue(proCss.contains("@media"), "professional-dashboard.css must include responsive breakpoints");
    }
}
