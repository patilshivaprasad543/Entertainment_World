package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.PortalBridgeService;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class BookingAvailabilitySyncIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private PortalBridgeService portalBridgeService;
    @Autowired private CastingCompanyRepository castingCompanyRepo;
    @Autowired private CastingProjectRepository castingProjectRepo;
    @Autowired private ArtistProfileRepository artistRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private TalentProfileRepository talentRepo;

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
        assertNotNull(session);
        return session;
    }

    @Test
    void movieShootBookingShowsUnavailableAcrossBrandAndEventAndSupportsOverrideAndSystemCancel() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String actorEmail = ("actor-sync-" + suffix + "@pro.test").toLowerCase();
        String studioEmail = ("studio-sync-" + suffix + "@cast.test").toLowerCase();
        String brandEmail = ("brand-sync-" + suffix + "@brand.test").toLowerCase();
        String eventEmail = ("event-sync-" + suffix + "@evt.test").toLowerCase();

        UserAccount actorUser = new UserAccount("Rohan Verma", actorEmail, "Pass@123", UserRole.ACTOR);
        actorUser.setProfessionalCategory("Actor");
        actorUser.setCity("Mumbai");
        actorUser.setVerificationStatus(VerificationStatus.APPROVED);
        actorUser.setEmailVerified(true);
        actorUser = userRepo.save(actorUser);

        ArtistProfile artist = new ArtistProfile();
        artist.setFullName("Rohan Verma");
        artist.setCategory("Actor");
        artist.setGender("Male");
        artist.setAge(28);
        artist.setCity("Mumbai");
        artist.setAgencyName("Independent");
        artist.setExpertise("Lead");
        artist.setLanguages("Hindi, English");
        artist.setEmail(actorEmail);
        artist.setPhone("+91 9811111111");
        artist.setAvatarUrl("");
        artist = artistRepo.save(artist);

        TalentProfile talent = new TalentProfile();
        talent.setFullName("Rohan Verma");
        talent.setCategory("Actor");
        talent.setCity("Mumbai");
        talent.setAccountEmail(actorEmail);
        talent.setBaseRate(new BigDecimal("50000"));
        talent = talentRepo.save(talent);

        UserAccount studioUser = new UserAccount("Starlight Studios", studioEmail, "Pass@123", UserRole.CASTING);
        studioUser.setOrganizationName("Starlight Studios " + suffix);
        studioUser.setVerificationStatus(VerificationStatus.APPROVED);
        studioUser.setEmailVerified(true);
        studioUser = userRepo.save(studioUser);
        CastingCompany company = portalBridgeService.ensureCastingCompanyForUser(studioUser, "Pass@123");
        company.setActivePassCode("PASS_3_SUBSCRIPTION");
        company.setActivePassName("Subscription Pass");
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
        company = castingCompanyRepo.save(company);

        CastingProject project = new CastingProject();
        project.setCompanyId(company.getId());
        project.setProjectTitle("Sunset Chronicles " + suffix);
        project.setProjectType("Feature Film");
        project.setProductionHouseName(company.getCompanyName());
        project.setCastingCompanyName(company.getCompanyName());
        project.setProjectDetails("Main schedule");
        project.setProjectLanguage("Hindi");
        project.setProjectStage("Shooting");
        project.setTargetCategory("Actor");
        project.setStatus("ACTIVE");
        project = castingProjectRepo.save(project);

        UserAccount brandUser = new UserAccount("Brand Manager", brandEmail, "Pass@123", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser.setEmailVerified(true);
        brandUser = userRepo.save(brandUser);
        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Luxe Brand " + suffix);
        brand.setAccountEmail(brandEmail);
        brand.setPlanType(PlanType.BRAND_GROWTH);
        brand.setSubscriptionTier(PlanType.BRAND_GROWTH);
        brand = brandRepo.save(brand);

        UserAccount orgUser = new UserAccount("Event Planner", eventEmail, "Pass@123", UserRole.EVENT_MANAGEMENT);
        orgUser.setVerificationStatus(VerificationStatus.APPROVED);
        orgUser.setEmailVerified(true);
        orgUser = userRepo.save(orgUser);

        MockHttpSession actorSession = login("/api/auth/actors/login", actorEmail, "Pass@123");
        MockHttpSession studioSession = login("/api/auth/casting/login", studioEmail, "Pass@123");
        MockHttpSession brandSession = login("/api/v1/brand/auth/sign-in", brandEmail, "Pass@123");
        MockHttpSession orgSession = login("/api/auth/events/login", eventEmail, "Pass@123");

        String shootDate1 = LocalDate.now().plusDays(15).toString();
        String shootDate2 = LocalDate.now().plusDays(18).toString();

        // 0. Before booking: both Brand & Event dashboards see Actor available
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/talents/" + talent.getId() + "/availability")
                        .param("date", shootDate1)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        mvc.perform(get("/api/organizer/professionals/" + actorUser.getId() + "/availability")
                        .param("date", shootDate1)
                        .session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        // 1. Casting Studio books Actor for movie shooting on shootDate1 and shootDate2
        MvcResult s1Res = mvc.perform(post("/api/dashboard/production/schedule")
                        .session(studioSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectId", project.getId(),
                                "scheduleDate", shootDate1,
                                "sceneTitle", "Climax Stunt Sequence",
                                "locationName", "Film City Stage 4",
                                "artistIds", List.of(artist.getId())
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        assertNotNull(objectMapper.readTree(s1Res.getResponse().getContentAsString()).get("id"));

        MvcResult s2Res = mvc.perform(post("/api/dashboard/production/schedule")
                        .session(studioSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectId", project.getId(),
                                "scheduleDate", shootDate2,
                                "sceneTitle", "Studio Patch Shoot",
                                "locationName", "Mehboob Studio",
                                "artistIds", List.of(artist.getId())
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long sched2Id = objectMapper.readTree(s2Res.getResponse().getContentAsString()).get("id").asLong();

        // 2. Professional availability calendar automatically reflects Movie Shoot booking on both dates
        mvc.perform(get("/api/professional/availability").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.date=='" + shootDate1 + "')].booked", hasItem(true)))
                .andExpect(jsonPath("$[?(@.date=='" + shootDate1 + "')].bookingSource", hasItem("MOVIE")))
                .andExpect(jsonPath("$[?(@.date=='" + shootDate1 + "')].note", hasItem(containsString("Sunset Chronicles"))));

        // 3. Brand & Event dashboards both show Actor is NOT available on shootDate1
        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/talents/" + talent.getId() + "/availability")
                        .param("date", shootDate1)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.reason", containsString("Sunset Chronicles")));

        mvc.perform(get("/api/organizer/professionals/" + actorUser.getId() + "/availability")
                        .param("date", shootDate1)
                        .session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.reason", containsString("Sunset Chronicles")));

        // 4. Sudden real-world cancellation -> Actor updates shootDate1 to AVAILABLE manually
        mvc.perform(put("/api/professional/availability")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + shootDate1 + "\",\"status\":\"AVAILABLE\",\"note\":\"Shoot suddenly cancelled by director\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.manualOverride").value(true));

        // Ensure reload keeps AVAILABLE override and Brand + Event dashboards immediately show Available!
        mvc.perform(get("/api/professional/availability").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.date=='" + shootDate1 + "')].status", hasItem("AVAILABLE")))
                .andExpect(jsonPath("$[?(@.date=='" + shootDate2 + "')].status", hasItem("BLOCKED")));

        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/talents/" + talent.getId() + "/availability")
                        .param("date", shootDate1)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        mvc.perform(get("/api/organizer/professionals/" + actorUser.getId() + "/availability")
                        .param("date", shootDate1)
                        .session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        // 5. System cancellation of shootDate2 automatically frees shootDate2 across Brand & Event dashboards
        mvc.perform(delete("/api/dashboard/production/schedule/" + sched2Id).session(studioSession))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/talents/" + talent.getId() + "/availability")
                        .param("date", shootDate2)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        mvc.perform(get("/api/organizer/professionals/" + actorUser.getId() + "/availability")
                        .param("date", shootDate2)
                        .session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void eventAndBrandBookingsSyncAndReleaseAcrossDashboards() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String actorEmail = ("actor-cross-" + suffix + "@pro.test").toLowerCase();
        String brandEmail = ("brand-cross-" + suffix + "@brand.test").toLowerCase();
        String eventEmail = ("event-cross-" + suffix + "@evt.test").toLowerCase();

        UserAccount actorUser = new UserAccount("Meera Kapoor", actorEmail, "Pass@123", UserRole.ACTOR);
        actorUser.setProfessionalCategory("Actor");
        actorUser.setCity("Mumbai");
        actorUser.setVerificationStatus(VerificationStatus.APPROVED);
        actorUser.setEmailVerified(true);
        actorUser = userRepo.save(actorUser);

        TalentProfile talent = new TalentProfile();
        talent.setFullName("Meera Kapoor");
        talent.setCategory("Actor");
        talent.setCity("Mumbai");
        talent.setAccountEmail(actorEmail);
        talent.setBaseRate(new BigDecimal("40000"));
        talent = talentRepo.save(talent);

        UserAccount brandUser = new UserAccount("Nova Brand", brandEmail, "Pass@123", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser.setEmailVerified(true);
        brandUser = userRepo.save(brandUser);
        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Nova Brand " + suffix);
        brand.setAccountEmail(brandEmail);
        brand.setPlanType(PlanType.BRAND_GROWTH);
        brand.setSubscriptionTier(PlanType.BRAND_GROWTH);
        brand = brandRepo.save(brand);

        UserAccount orgUser = new UserAccount("Star Events", eventEmail, "Pass@123", UserRole.EVENT_MANAGEMENT);
        orgUser.setVerificationStatus(VerificationStatus.APPROVED);
        orgUser.setEmailVerified(true);
        orgUser = userRepo.save(orgUser);

        MockHttpSession actorSession = login("/api/auth/actors/login", actorEmail, "Pass@123");
        MockHttpSession brandSession = login("/api/v1/brand/auth/sign-in", brandEmail, "Pass@123");
        MockHttpSession orgSession = login("/api/auth/events/login", eventEmail, "Pass@123");

        String eventDate = LocalDate.now().plusDays(22).toString();
        String brandDate = LocalDate.now().plusDays(26).toString();

        // A. Event Booking confirmed -> Brand dashboard sees Professional Unavailable on eventDate
        MvcResult evRes = mvc.perform(post("/api/events").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventName", "Gala Night " + suffix,
                                "eventType", "Awards",
                                "city", "Mumbai",
                                "eventDate", eventDate,
                                "expectedGuests", 200,
                                "budget", 150000,
                                "status", "PUBLISHED"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long eventId = objectMapper.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult bkRes = mvc.perform(post("/api/organizer/bookings").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", eventId,
                                "professionalId", actorUser.getId(),
                                "requiredCategory", "Actor",
                                "offeredFee", 35000,
                                "eventDate", eventDate
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long bookingId = objectMapper.readTree(bkRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(patch("/api/organizer/bookings/" + bookingId).session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/talents/" + talent.getId() + "/availability")
                        .param("date", eventDate)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.bookingSource").value("EVENT"))
                .andExpect(jsonPath("$.reason", containsString("Gala Night")));

        // Cancel Event -> frees eventDate in Professional & Brand dashboards automatically
        mvc.perform(patch("/api/events/" + eventId + "/status").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\",\"reason\":\"Venue unavailable\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/brand/" + brand.getId() + "/talents/" + talent.getId() + "/availability")
                        .param("date", eventDate)
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        // B. Brand Contract signed -> Event dashboard sees Professional Unavailable on brandDate
        MvcResult ctRes = mvc.perform(post("/api/v1/brand/" + brand.getId() + "/contracts").session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "partyType", "PROFESSIONAL",
                                "talentId", talent.getId(),
                                "title", "Festive Shoot Contract " + suffix,
                                "templateType", "PROMOTIONAL_CAMPAIGN",
                                "startDate", brandDate,
                                "endDate", brandDate,
                                "paymentAmount", 45000,
                                "sendNow", true
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long contractId = objectMapper.readTree(ctRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/professional/brand-contracts/" + contractId + "/sign").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureType\":\"TYPED\",\"signatureData\":\"Meera Kapoor\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/organizer/professionals/" + actorUser.getId() + "/availability")
                        .param("date", brandDate)
                        .session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.bookingSource").value("BRAND"))
                .andExpect(jsonPath("$.reason", containsString("Festive Shoot Contract")));

        // Cancel Brand Contract -> frees brandDate in Event & Professional dashboards automatically
        mvc.perform(post("/api/v1/brand/" + brand.getId() + "/contracts/" + contractId + "/cancel")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/organizer/professionals/" + actorUser.getId() + "/availability")
                        .param("date", brandDate)
                        .session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }
}
