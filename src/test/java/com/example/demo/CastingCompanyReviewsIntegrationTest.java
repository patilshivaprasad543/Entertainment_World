package com.example.demo;

import in.sp.main.entity.CastingCompany;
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
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class CastingCompanyReviewsIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private CastingCompanyRepository castingCompanyRepository;
    @Autowired
    private PasswordService passwordService;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void existingCastingCompanyPostsWebsiteReviewAndNewRegisteringVisitorsSeeItOnLandingPage() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Rohan " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Narmada Casting " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail("rev-studio-" + suffix + "@example.org");
        studio.setContactNumber("+91 9845007711");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Koramangala");
        studio.setCity("Bengaluru");
        studio.setState("Karnataka");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature film casting studio");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(45));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio = castingCompanyRepository.save(studio);

        CastingCompany otherStudio = new CastingCompany();
        otherStudio.setRepresentativeName("Other " + suffix);
        otherStudio.setCompanyName("Other Casting " + suffix);
        otherStudio.setCompanyLogoPath("/uploads/logos/other.png");
        otherStudio.setCompanyEmail("rev-other-" + suffix + "@example.org");
        otherStudio.setContactNumber("+91 9845007722");
        otherStudio.setPasswordHash(passwordService.hash("Secret123!"));
        otherStudio.setCompanyAddress("Bandra");
        otherStudio.setCity("Mumbai");
        otherStudio.setState("Maharashtra");
        otherStudio.setCountry("India");
        otherStudio.setCompanyDescription("Other casting house");
        otherStudio.setAccountStatus("Approved");
        otherStudio.setSubscriptionActive(true);
        otherStudio.setSubscriptionExpiry(LocalDate.now().plusDays(45));
        otherStudio.setActivePassCode("PASS_3_SUBSCRIPTION");
        otherStudio = castingCompanyRepository.save(otherStudio);

        MockHttpSession castSession = loginCompany(mockMvc, studio.getCompanyEmail());
        MockHttpSession otherSession = loginCompany(mockMvc, otherStudio.getCompanyEmail());

        // 1. Existing Casting Company posts a review about the Entertainment World website from its dashboard
        String createPayload = objectMapper.writeValueAsString(Map.of(
                "rating", 5,
                "highlightCategory", "Talent Discovery",
                "headline", "Fastest pan-India casting workflow " + suffix,
                "reviewText", "Entertainment World helped our studio shortlist verified actors in 48 hours.",
                "published", true
        ));
        MvcResult createRes = mockMvc.perform(post("/api/dashboard/company-reviews")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyName").value(studio.getCompanyName()))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.published").value(true))
                .andReturn();
        Long reviewId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Any new visitor coming to register on /dashboards/casting.html sees the studio's website review
        mockMvc.perform(get("/api/public/casting-reviews").param("q", suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalReviews").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.reviews[?(@.id==" + reviewId + ")].companyName").value(hasItem(studio.getCompanyName())))
                .andExpect(jsonPath("$.reviews[?(@.id==" + reviewId + ")].headline").value(hasItem("Fastest pan-India casting workflow " + suffix)));

        // 3. Studio dashboard workspace lists its own review
        mockMvc.perform(get("/api/dashboard/company-reviews").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myReviewsCount").value(1))
                .andExpect(jsonPath("$.myReviews[0].id").value(reviewId));

        // 4. Another studio cannot edit or delete this studio's review
        String updatePayload = objectMapper.writeValueAsString(Map.of(
                "rating", 4,
                "highlightCategory", "Audition Workflow",
                "headline", "Updated headline " + suffix,
                "reviewText", "Updated review text about the website.",
                "published", true
        ));
        mockMvc.perform(put("/api/dashboard/company-reviews/" + reviewId)
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isNotFound());

        // Owner edits review -> reflects live on public landing reviews
        mockMvc.perform(put("/api/dashboard/company-reviews/" + reviewId)
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headline").value("Updated headline " + suffix))
                .andExpect(jsonPath("$.rating").value(4));

        mockMvc.perform(get("/api/public/casting-reviews").param("q", suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviews[?(@.id==" + reviewId + ")].headline").value(hasItem("Updated headline " + suffix)));

        // 5. Hiding removes it from registration page; re-publishing brings it back
        mockMvc.perform(patch("/api/dashboard/company-reviews/" + reviewId + "/publish").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false));

        mockMvc.perform(get("/api/public/casting-reviews").param("q", suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviews[?(@.id==" + reviewId + ")]").isEmpty());

        mockMvc.perform(patch("/api/dashboard/company-reviews/" + reviewId + "/publish").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true));

        // 6. Delete works for owner only
        mockMvc.perform(delete("/api/dashboard/company-reviews/" + reviewId).session(otherSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/dashboard/company-reviews/" + reviewId).session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));

        // 7. Public landing page, dashboard, and JS submodule are served cleanly
        mockMvc.perform(get("/dashboards/casting.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("casting-company-reviews")))
                .andExpect(content().string(containsString("Casting Companies Reviews")))
                .andExpect(content().string(not(containsString("public-casting-review-form"))));

        mockMvc.perform(get("/dashboard.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("company-reviews")))
                .andExpect(content().string(containsString("ew-casting-reviews.js")));

        mockMvc.perform(get("/js/ew-casting-reviews.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EW_CASTING_REVIEWS")));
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
