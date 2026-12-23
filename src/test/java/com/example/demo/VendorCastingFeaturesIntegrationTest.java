package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.CategoryVendorService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class VendorCastingFeaturesIntegrationTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private in.sp.main.repository.CastingProjectRepository castingProjectRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UserAccount ensureVendor(String name, String email) {
        return userAccountRepository.findByEmailAndRole(email, UserRole.VENDOR).orElseGet(() -> {
            UserAccount u = new UserAccount(name, email, "Pass@123", UserRole.VENDOR);
            u.setVerificationStatus(VerificationStatus.APPROVED);
            u.setOrganizationName(name + " Co");
            u.setCity("Mumbai");
            u.setPhone("+91 9820099999");
            return userAccountRepository.save(u);
        });
    }

    private UserAccount ensureOrganizer(String name, String email) {
        return userAccountRepository.findByEmailAndRole(email, UserRole.EVENT_MANAGEMENT).orElseGet(() -> {
            UserAccount u = new UserAccount(name, email, "Pass@123", UserRole.EVENT_MANAGEMENT);
            u.setVerificationStatus(VerificationStatus.APPROVED);
            u.setOrganizationName(name + " Events");
            u.setCity("Mumbai");
            u.setPhone("+91 9820088777");
            return userAccountRepository.save(u);
        });
    }

    private MockHttpSession loginAs(MockMvc mockMvc, String loginUrl, String email) throws Exception {
        MvcResult res = mockMvc.perform(post(loginUrl)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Pass@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void vendorMediaClientInfoTargetedSelectionAndMeetingLinksReflectAcrossDashboards() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        List<Path> cleanupFiles = new ArrayList<>();

        try {
            UserAccount venueVendor = ensureVendor("Studio Stage " + suffix, "vstage-" + suffix + "@ew.com");
            UserAccount svcVendor = ensureVendor("Lens Rig " + suffix, "vlens-" + suffix + "@ew.com");
            UserAccount organizer = ensureOrganizer("Event Planner " + suffix, "org-" + suffix + "@ew.com");

            CastingCompany studio = new CastingCompany();
            studio.setRepresentativeName("Prod Lead " + suffix);
            studio.setCompanyName("Moonlight Films " + suffix);
            studio.setCompanyLogoPath("/images/default-studio.png");
            studio.setCompanyEmail("cast-" + suffix + "@ew.com");
            studio.setContactNumber("+91 9820088888");
            studio.setPasswordHash("unused");
            studio.setCompanyAddress("Goregaon Film City");
            studio.setCity("Mumbai");
            studio.setState("Maharashtra");
            studio.setCountry("India");
            studio.setCompanyDescription("Feature film production studio");
            studio.setAccountStatus("Approved");
            studio.setAccountSuspension("Active");
            studio.setSubscriptionActive(true);
            studio.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
            studio = castingCompanyRepository.save(studio);

            MockHttpSession vvSession = loginAs(mockMvc, "/api/auth/vendors/login", venueVendor.getEmail());
            MockHttpSession svSession = loginAs(mockMvc, "/api/auth/vendors/login", svcVendor.getEmail());
            MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", organizer.getEmail());
            MockHttpSession castSession = new MockHttpSession();
            castSession.setAttribute(SessionAuthHelper.SESSION_ROLE, SessionAuthHelper.ROLE_COMPANY);
            castSession.setAttribute(SessionAuthHelper.SESSION_USER_ID, studio.getId());

            // Casting Project (CC creation endpoint blocked -> seed working project via repository)
            mockMvc.perform(multipart("/api/dashboard/projects")
                            .session(castSession)
                            .param("projectTitle", "Monsoon Action " + suffix)
                            .param("projectType", "Feature Film")
                            .param("productionHouseName", studio.getCompanyName())
                            .param("castingCompanyName", studio.getCompanyName())
                            .param("projectDetails", "Rain sequence + exterior shoot")
                            .param("projectLanguage", "Hindi")
                            .param("projectStage", "Pre-production")
                            .param("targetCategory", "Actor")
                            .param("status", "ACTIVE"))
                    .andExpect(status().isForbidden());

            in.sp.main.entity.CastingProject vp = new in.sp.main.entity.CastingProject();
            vp.setCompanyId(studio.getId());
            vp.setProjectTitle("Monsoon Action " + suffix);
            vp.setProjectType("Feature Film");
            vp.setProductionHouseName(studio.getCompanyName());
            vp.setCastingCompanyName(studio.getCompanyName());
            vp.setProjectDetails("Rain sequence + exterior shoot");
            vp.setProjectLanguage("Hindi");
            vp.setProjectStage("Pre-production");
            vp.setTargetCategory("Actor");
            vp.setProjectSource("LEGACY_CC");
            vp.setStatus("ACTIVE");
            long projectId = castingProjectRepository.save(vp).getId();

            // 1. Venue Vendor creates venue + updates facility client info -> reflects in Casting Coordination
            MvcResult venueRes = mockMvc.perform(post("/api/vendor/venues")
                            .session(vvSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"venueName\":\"Bayside Soundstage " + suffix + "\",\"venueType\":\"Shooting Location\",\"description\":\"Acoustic soundstage\",\"country\":\"India\",\"state\":\"Maharashtra\",\"city\":\"Mumbai\",\"areaLocality\":\"Goregaon\",\"address\":\"Plot 14 Film City Rd\",\"pincode\":\"400065\",\"mapLink\":\"https://maps.google.com/?q=FilmCity\",\"contactCountryCode\":\"+91\",\"contactNumber\":\"9820099999\",\"venueCategory\":\"Indoor\"}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            long venueId = objectMapper.readTree(venueRes.getResponse().getContentAsString()).get("id").asLong();

            mockMvc.perform(put("/api/vendor/venues/" + venueId + "/customer-info")
                            .session(vvSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"serviceOrVenueNameType\":\"Bayside Soundstage (Indoor Shoot)\",\"availabilityAndHours\":\"6:00 AM - 10:00 PM\",\"spaceAndSetupFacilities\":\"AC floor, 4 vanity green rooms\",\"technicalPowerAv\":\"125 kVA silent generator, 3-phase power\",\"cateringAndCrewSupport\":\"Pantry & RO water\",\"parkingAccessSecurity\":\"8 vanity bays + CCTV guards\",\"bookingTermsAndUpdates\":\"Deposit 30%, overtime 1500/hr\",\"coordinatorContact\":\"Ramesh +91 9820099999\",\"shareFormat\":\"WhatsApp Quote / Brief\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerUpdateInfo.hasInfo").value(true))
                    .andExpect(jsonPath("$.customerUpdateInfo.technicalPowerAv").value("125 kVA silent generator, 3-phase power"));

            mockMvc.perform(get("/api/dashboard/vendor-coordination/venues").session(castSession))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/organizer/venues/search").session(orgSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id==" + venueId + ")].customerUpdateInfo.hasInfo", hasItem(true)))
                    .andExpect(jsonPath("$[?(@.id==" + venueId + ")].customerUpdateInfo.parkingAccessSecurity", hasItem("8 vanity bays + CCTV guards")));

            // Venue enquiry with Recce date & Zoom link via Event Organizer reflects in Vendor Dashboard (Casting direct blocked 403)
            String shootDate = LocalDate.now().plusDays(12).toString();
            String endDate = LocalDate.now().plusDays(15).toString();
            mockMvc.perform(post("/api/dashboard/vendor-coordination/venues/" + venueId + "/enquiries")
                            .session(castSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"projectId\":" + projectId + ",\"eventDate\":\"" + shootDate + "\",\"message\":\"Blocked direct\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/organizer/venues/" + venueId + "/enquiries")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"eventDate\":\"" + shootDate + "\",\"eventEndDate\":\"" + endDate + "\",\"meetingScheduledAt\":\"2026-12-10T11:30\",\"meetingLinkOrPlace\":\"https://meet.google.com/recce-venue\",\"guestCount\":85,\"message\":\"Need 2 generators + night rigging\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.meetingLinkOrPlace").value("https://meet.google.com/recce-venue"));

            mockMvc.perform(get("/api/vendor/enquiries").session(vvSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.venueId==" + venueId + ")].meetingLinkOrPlace", hasItem("https://meet.google.com/recce-venue")))
                    .andExpect(jsonPath("$[?(@.venueId==" + venueId + ")].eventEndDate", hasItem(endDate)));

            // 2. Service Vendor configures category profile, creates service package, uploads photos/videos, updates client info
            mockMvc.perform(put("/api/vendor/category-profile")
                            .session(svSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"vendorCategory\":\"Production & Camera Services\",\"categoryDetailsJson\":\"{\\\"equipment\\\":\\\"ARRI Alexa Mini LF\\\"}\"}"))
                    .andExpect(status().isOk());

            MvcResult svcRes = mockMvc.perform(post("/api/category-vendors/services")
                            .session(svSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"serviceName\":\"ARRI Alexa Cinema Unit " + suffix + "\",\"subCategory\":\"Camera Rig\",\"description\":\"Complete Master Anamorphic package\",\"price\":45000,\"pricingUnit\":\"PER_DAY\",\"location\":\"Andheri West\"}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            long serviceId = objectMapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asLong();

            MockMultipartFile p1 = new MockMultipartFile("files", "camera-kit.jpg", "image/jpeg", "fake-cam-jpg".getBytes(StandardCharsets.UTF_8));
            MvcResult upRes = mockMvc.perform(multipart("/api/category-vendors/services/" + serviceId + "/photos")
                            .file(p1)
                            .session(svSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.photos", hasSize(1)))
                    .andReturn();
            String photoUrl = objectMapper.readTree(upRes.getResponse().getContentAsString()).get("imageUrl").asString();
            cleanupFiles.add(CategoryVendorService.CAT_SERVICE_MEDIA_DIR.resolve(photoUrl.substring("/api/category-vendors/media/".length())));

            mockMvc.perform(get(photoUrl)).andExpect(status().isOk());

            mockMvc.perform(multipart("/api/category-vendors/services/" + serviceId + "/videos")
                            .param("videoUrl", "https://www.youtube.com/watch?v=dQw4w9WgXcQ")
                            .session(svSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.videos", hasSize(1)));

            mockMvc.perform(put("/api/category-vendors/services/" + serviceId + "/customer-info")
                            .session(svSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"serviceOrVenueNameType\":\"ARRI Alexa Unit (Cinema Camera)\",\"availabilityAndHours\":\"12-hr Call Sheet | Overtime extra\",\"locationAndMapOrCoverage\":\"Mumbai + Pan-India outstation\",\"technicalPowerAv\":\"Dual V-Lock battery station + Teradek\",\"bookingTermsAndUpdates\":\"50% advance, focus puller included\",\"coordinatorContact\":\"Vikram +91 9820077777\",\"shareFormat\":\"Email Rate Card\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerUpdateInfo.hasInfo").value(true));

            // Direct Casting Vendor Services/Enquiries blocked (403); Organizer Search & Partner Works remain intact
            mockMvc.perform(get("/api/dashboard/vendor-coordination/services")
                            .param("companyUserId", String.valueOf(svcVendor.getId()))
                            .session(castSession))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/organizer/service-vendors/search")
                            .param("q", "ARRI Alexa Cinema Unit " + suffix)
                            .session(orgSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.vendorId==" + svcVendor.getId() + ")].services[?(@.id==" + serviceId + ")].imageUrl", hasItem(photoUrl)))
                    .andExpect(jsonPath("$[?(@.vendorId==" + svcVendor.getId() + ")].services[?(@.id==" + serviceId + ")].videos", not(empty())))
                    .andExpect(jsonPath("$[?(@.vendorId==" + svcVendor.getId() + ")].services[?(@.id==" + serviceId + ")].customerUpdateInfo.technicalPowerAv", hasItem("Dual V-Lock battery station + Teradek")));

            mockMvc.perform(get("/api/dashboard/partners/" + svcVendor.getId() + "/works")
                            .param("partnerType", "SERVICE_VENDOR")
                            .session(castSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.works[?(@.workId==" + serviceId + ")].customerUpdateInfo.hasInfo", hasItem(true)))
                    .andExpect(jsonPath("$.works[?(@.workId==" + serviceId + ")].imageUrl", hasItem(photoUrl)));

            // 3. Direct Casting -> Vendor enquiry blocked (403); Event Organizer targeted selection & Meeting Link succeeds
            mockMvc.perform(post("/api/dashboard/vendor-coordination/enquiries/" + svcVendor.getId())
                            .session(castSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"projectId\":" + projectId + ",\"serviceItemId\":" + serviceId + ",\"eventDate\":\"" + shootDate + "\",\"requirements\":\"Blocked direct\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/organizer/service-vendors/" + svcVendor.getId() + "/enquiries")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"eventDate\":\"" + shootDate + "\",\"requireServiceSelection\":true,\"requirements\":\"Need camera kit\"}"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(post("/api/organizer/service-vendors/" + svcVendor.getId() + "/enquiries")
                            .session(orgSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"serviceItemId\":" + serviceId + ",\"eventDate\":\"" + shootDate + "\",\"endDate\":\"" + endDate + "\",\"meetingScheduledAt\":\"2026-12-11T16:00\",\"meetingLinkOrPlace\":\"https://meet.google.com/cam-test\",\"expectedBudget\":45000,\"requireServiceSelection\":true,\"requirements\":\"Anamorphic prime test\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.serviceItemId").value(serviceId))
                    .andExpect(jsonPath("$.meetingLinkOrPlace").value("https://meet.google.com/cam-test"));

            mockMvc.perform(get("/api/vendor/multi/bookings").session(svSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.source=='CATEGORY_BOOKING')].meetingLinkOrPlace", hasItem("https://meet.google.com/cam-test")))
                    .andExpect(jsonPath("$[?(@.source=='CATEGORY_BOOKING')].serviceTitle", hasItem("ARRI Alexa Cinema Unit " + suffix)));
        } finally {
            for (Path p : cleanupFiles) {
                try { Files.deleteIfExists(p); } catch (Exception ignored) {}
            }
        }
    }
}
