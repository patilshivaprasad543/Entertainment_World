package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.service.CategoryVendorService;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class ProductionHouseCoordinationAndSeparationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private SubscriptionPlanRepository subscriptionPlanRepository;
    @Autowired private UserSubscriptionRepository userSubscriptionRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private CastingProjectRepository castingProjectRepository;
    @Autowired private PasswordService passwordService;

    private void registerProductionHouse(MockMvc mockMvc, String suffix, String tag, String email) throws Exception {
        MockMultipartFile cert = new MockMultipartFile("companyRegCert", "coi.pdf", "application/pdf", "%PDF-1.4-COI".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile gst = new MockMultipartFile("gstOrPan", "gst.pdf", "application/pdf", "%PDF-1.4-GST".getBytes(StandardCharsets.UTF_8));
        String proofs = "[{\"projectName\":\"" + tag + " Film\",\"projectType\":\"Film\",\"releaseYear\":2024,\"roleDescription\":\"Producer\",\"projectLink\":\"https://youtube.com/watch?v=1\"},"
                + "{\"projectName\":\"" + tag + " Series\",\"projectType\":\"Web Series\",\"releaseYear\":2025,\"roleDescription\":\"Producer\",\"projectLink\":\"https://youtube.com/watch?v=2\"}]";

        mockMvc.perform(multipart("/api/auth/production-house/register")
                        .file(cert).file(gst)
                        .param("companyName", tag + " Pictures " + suffix)
                        .param("companyType", "Private Limited")
                        .param("yearEstablished", "2021")
                        .param("registeredOfficeAddress", "Andheri West")
                        .param("city", "Mumbai")
                        .param("state", "Maharashtra")
                        .param("officialEmail", email)
                        .param("phoneNumber", "+91 9820010101")
                        .param("contactPersonName", tag + " Lead")
                        .param("contactPersonDesignation", "Executive Producer")
                        .param("contactPersonMobile", "+91 9820010101")
                        .param("contactPersonEmail", email)
                        .param("password", "Secret123!")
                        .param("termsAccepted", "true")
                        .param("noActorFeeDeclared", "true")
                        .param("projectProofsJson", proofs))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productionHouse.verificationStatus").value("PENDING"));
    }

    @Test
    void productionAndCastingRequestsRemainStrictlySeparatedAcrossAllDashboardsAndEnforceApproval() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Admin setup
        UserAccount admin = new UserAccount("Admin " + suffix, "adm-coord-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        admin = userAccountRepository.save(admin);
        MvcResult admLogin = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + admin.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession admSession = (MockHttpSession) admLogin.getRequest().getSession(false);

        // 2. Two Production Houses: one PENDING (must be blocked 403), one APPROVED
        String pendingPhEmail = "ph-pend-" + suffix + "@example.org";
        registerProductionHouse(mockMvc, suffix, "PendingPH", pendingPhEmail);
        MockHttpSession pendingPhSession = (MockHttpSession) mockMvc.perform(post("/api/auth/production-house/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + pendingPhEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        String approvedPhEmail = "ph-appr-" + suffix + "@example.org";
        registerProductionHouse(mockMvc, suffix, "ApexPH", approvedPhEmail);
        MvcResult apprPhList = mockMvc.perform(get("/api/admin/production-houses").session(admSession).param("q", "ApexPH Pictures " + suffix))
                .andExpect(status().isOk()).andReturn();
        long approvedPhId = objectMapper.readTree(apprPhList.getResponse().getContentAsString()).get(0).get("id").asLong();
        mockMvc.perform(post("/api/admin/production-houses/" + approvedPhId + "/decision")
                        .session(admSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"note\":\"Approved for production workflows\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));

        MockHttpSession phSession = (MockHttpSession) mockMvc.perform(post("/api/auth/production-house/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + approvedPhEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        UserAccount phUser = userAccountRepository.findByEmailAndRole(approvedPhEmail, UserRole.PRODUCTION_HOUSE).orElseThrow();
        SubscriptionPlan phPlan = subscriptionPlanRepository
                .findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(UserRole.PRODUCTION_HOUSE)
                .stream().findFirst().orElseThrow();
        UserSubscription phSub = new UserSubscription();
        phSub.setUser(phUser);
        phSub.setPlan(phPlan);
        phSub.setBillingCycle("MONTHLY");
        phSub.setStatus("ACTIVE");
        phSub.setStartDate(LocalDate.now());
        phSub.setEndDate(LocalDate.now().plusDays(30));
        phSub.setAmountPaid(BigDecimal.ZERO);
        phSub.setTaxAmount(BigDecimal.ZERO);
        phSub.setTotalPaid(BigDecimal.ZERO);
        phSub.setPaymentReference("TEST-PH-SUB");
        phSub.setInvoiceNumber("TEST-PH-SUB-" + phUser.getId());
        phSub.setCreatedAt(LocalDateTime.now());
        userSubscriptionRepository.save(phSub);

        // Create Production Project
        MvcResult phProjRes = mockMvc.perform(multipart("/api/production-house/projects")
                        .session(phSession)
                        .param("projectTitle", "Solaris Horizon " + suffix)
                        .param("projectType", "Feature Film")
                        .param("genre", "Thriller")
                        .param("directorName", "Vikramaditya")
                        .param("producerName", "Apex Lead")
                        .param("projectLanguage", "Hindi")
                        .param("totalEstimatedBudget", "15000000"))
                .andExpect(status().isCreated())
                .andReturn();
        long phProjId = objectMapper.readTree(phProjRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Approved Casting Company + CastingProject
        String castEmail = "cast-coord-" + suffix + "@example.org";
        CastingCompany cc = new CastingCompany();
        cc.setRepresentativeName("Casting Lead " + suffix);
        cc.setOrganizationType("Casting Studio");
        cc.setCompanyName("SilverFrame Casting " + suffix);
        cc.setCompanyLogoPath("/uploads/logos/sf.png");
        cc.setCompanyEmail(castEmail);
        cc.setContactNumber("+91 9820020202");
        cc.setPasswordHash(passwordService.hash("Secret123!"));
        cc.setCompanyAddress("Lokhandwala");
        cc.setCity("Mumbai");
        cc.setState("Maharashtra");
        cc.setCountry("India");
        cc.setYearEstablished(2017);
        cc.setProjectTypesInterest("Film, Web Series");
        cc.setTalentSought("Actors");
        cc.setCompanyDescription("Leading Casting Studio " + suffix);
        cc.setAccountStatus("Approved");
        cc.setVerifiedBadge(true);
        cc.setSubscriptionActive(true);
        cc.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        cc.setActivePassCode("PASS_3_SUBSCRIPTION");
        cc = castingCompanyRepository.save(cc);

        MockHttpSession castSession = (MockHttpSession) mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + castEmail + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        CastingProject cp = new CastingProject();
        cp.setCompanyId(cc.getId());
        cp.setProjectTitle("Casting Echo " + suffix);
        cp.setProjectType("Web Series");
        cp.setProductionHouseName("SilverFrame");
        cp.setCastingCompanyName(cc.getCompanyName());
        cp.setProjectDetails("Casting project details");
        cp.setTargetCategory("Actor");
        cp.setStatus("ACTIVE");
        cp = castingProjectRepository.save(cp);

        // 4. Approved Event Manager + Event
        UserAccount organizer = new UserAccount("Grand Events " + suffix, "org-coord-" + suffix + "@example.org", "Secret123!", UserRole.EVENT_MANAGEMENT);
        organizer.setOrganizationName("Grand Cinema Events " + suffix);
        organizer.setCity("Mumbai");
        organizer.setVerificationStatus(VerificationStatus.APPROVED);
        organizer = userAccountRepository.save(organizer);
        MockHttpSession orgSession = (MockHttpSession) mockMvc.perform(post("/api/auth/events/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + organizer.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        String shootDate1 = LocalDate.now().plusDays(14).toString();
        String shootDate2 = LocalDate.now().plusDays(16).toString();
        String orgEventBody = objectMapper.writeValueAsString(Map.of(
                "eventName", "Gala Launch " + suffix,
                "eventType", "Film Premiere",
                "city", "Mumbai",
                "eventDate", shootDate1,
                "expectedGuests", 200,
                "budget", 120000,
                "status", "PUBLISHED"
        ));
        MvcResult evtRes = mockMvc.perform(post("/api/events").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON).content(orgEventBody))
                .andExpect(status().isCreated()).andReturn();
        long orgEventId = objectMapper.readTree(evtRes.getResponse().getContentAsString()).get("id").asLong();

        // 5. Approved Vendor (both Venue + Category Service)
        UserAccount vendor = new UserAccount("CineGear Vendor " + suffix, "vnd-coord-" + suffix + "@example.org", "Secret123!", UserRole.VENDOR);
        vendor.setOrganizationName("CineGear Solutions " + suffix);
        vendor.setCity("Mumbai");
        vendor.setPhone("+91 9820030303");
        vendor.setVerificationStatus(VerificationStatus.APPROVED);
        vendor = userAccountRepository.save(vendor);
        MockHttpSession vndSession = (MockHttpSession) mockMvc.perform(post("/api/auth/vendors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + vendor.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(put("/api/vendor/category-profile").session(vndSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vendorCategory\":\"Production & Camera Services\",\"categoryDetailsJson\":\"{\\\"rig\\\":\\\"RED V-Raptor\\\"}\"}"))
                .andExpect(status().isOk());

        MvcResult svcRes = mockMvc.perform(post("/api/category-vendors/services").session(vndSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceName\":\"RED Cinema Unit " + suffix + "\",\"subCategory\":\"Camera Rig\",\"description\":\"8K cinema camera kit\",\"price\":50000,\"pricingUnit\":\"PER_DAY\",\"location\":\"Andheri\"}"))
                .andExpect(status().isCreated()).andReturn();
        long serviceId = objectMapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult venRes = mockMvc.perform(post("/api/vendor/venues").session(vndSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"venueName\":\"Stage 9 Mumbai " + suffix + "\",\"venueType\":\"Soundstage\",\"description\":\"Soundstage floor\",\"country\":\"India\",\"state\":\"Maharashtra\",\"city\":\"Mumbai\",\"areaLocality\":\"Goregaon\",\"address\":\"Film City\",\"pincode\":\"400065\",\"mapLink\":\"https://maps.google.com/?q=FilmCity\",\"contactCountryCode\":\"+91\",\"contactNumber\":\"9820030303\",\"venueCategory\":\"Indoor\"}"))
                .andExpect(status().isCreated()).andReturn();
        long venueId = objectMapper.readTree(venRes.getResponse().getContentAsString()).get("id").asLong();

        // 6. Server-side block: unapproved PH cannot send Event requests (403), and direct PH/Casting -> Vendor endpoints are blocked (403)
        mockMvc.perform(post("/api/production-house/event-coordination/requests").session(pendingPhSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + phProjId + ",\"eventManagerUserId\":" + organizer.getId() + ",\"eventId\":" + orgEventId + ",\"requestType\":\"VENUE_ARRANGEMENT\",\"title\":\"Blocked\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/vendor-coordination/enquiries/" + vendor.getId()).session(pendingPhSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + phProjId + ",\"serviceItemId\":" + serviceId + ",\"eventDate\":\"" + shootDate1 + "\",\"requirements\":\"Blocked\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/vendor-coordination/venues/" + venueId + "/enquiries").session(pendingPhSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + phProjId + ",\"eventDate\":\"" + shootDate1 + "\",\"message\":\"Blocked\"}"))
                .andExpect(status().isForbidden());

        // Vendor access to Casting Studio & Production Company showcases is blocked (403); Event Organizer retains showcase directory
        mockMvc.perform(get("/api/workflow/production-companies").session(vndSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/production-companies/" + approvedPhId).session(vndSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/casting-studios").session(vndSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/casting-studios/" + cc.getId()).session(vndSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/workflow/production-companies").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + approvedPhId + ")].verifiedBadgeText").value("Verified Production Company"))
                .andExpect(jsonPath("$[?(@.companyName=='PendingPH Pictures " + suffix + "')]").isEmpty());
        mockMvc.perform(get("/api/workflow/casting-studios").session(orgSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/casting-studios/" + cc.getId()).session(orgSession))
                .andExpect(status().isForbidden());

        // Direct Vendor & Venue coordination endpoints remain blocked (403) even for approved PH & Casting; Event Organizer retains Venue search
        mockMvc.perform(get("/api/production-house/vendor-coordination/venues").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/vendor-coordination/venues").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/organizer/venues/search").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + venueId + ")]").isNotEmpty());

        // 7. Event Coordination: PH sends Production Request; Casting -> Event Management requests are strictly blocked (403)
        String phEvtReqJson = objectMapper.writeValueAsString(Map.of(
                "projectId", phProjId,
                "eventManagerUserId", organizer.getId(),
                "eventId", orgEventId,
                "requestType", "VENUE_ARRANGEMENT",
                "title", "PH Premiere Shoot Setup " + suffix,
                "venueRequirements", "VIP seating + stage lights",
                "shootingStartDate", shootDate1,
                "shootingEndDate", shootDate2,
                "location", "Film City Stage 1"
        ));
        MvcResult phCoordCreated = mockMvc.perform(post("/api/production-house/event-coordination/requests")
                        .session(phSession).contentType(MediaType.APPLICATION_JSON).content(phEvtReqJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requesterRole").value("PRODUCTION_HOUSE"))
                .andExpect(jsonPath("$.requesterTypeLabel").value("Production Company"))
                .andExpect(jsonPath("$.requesterVerifiedBadge").value("Verified Production Company"))
                .andReturn();
        long phCoordReqId = objectMapper.readTree(phCoordCreated.getResponse().getContentAsString()).get("id").asLong();

        String castEvtReqJson = objectMapper.writeValueAsString(Map.of(
                "projectId", cp.getId(),
                "eventManagerUserId", organizer.getId(),
                "eventId", orgEventId,
                "requestType", "VENUE_ARRANGEMENT",
                "title", "Casting Showcase Night " + suffix,
                "venueRequirements", "Audition hall setup",
                "shootingStartDate", LocalDate.now().plusDays(21).toString(),
                "shootingEndDate", LocalDate.now().plusDays(22).toString(),
                "location", "Bandra"
        ));
        mockMvc.perform(post("/api/dashboard/event-coordination/requests")
                        .session(castSession).contentType(MediaType.APPLICATION_JSON).content(castEvtReqJson))
                .andExpect(status().isForbidden());

        // Production House sees ONLY phCoordReqId; Casting Event Coordination is blocked (403)
        mockMvc.perform(get("/api/production-house/event-coordination/requests").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + phCoordReqId + ")]").isNotEmpty());
        mockMvc.perform(get("/api/dashboard/event-coordination/requests").session(castSession))
                .andExpect(status().isForbidden());

        // Event Manager sees Production Requests ONLY; Casting Requests endpoint & count are disabled
        mockMvc.perform(get("/api/organizer/dashboard").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.castingRequestsCount").value(0))
                .andExpect(jsonPath("$.productionRequestsCount").value(1));
        mockMvc.perform(get("/api/organizer/casting-requests").session(orgSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/organizer/production-requests").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(phCoordReqId))
                .andExpect(jsonPath("$[0].requesterRole").value("PRODUCTION_HOUSE"));

        // Disabled casting quote endpoint returns 403
        mockMvc.perform(post("/api/organizer/casting-requests/" + phCoordReqId + "/quote").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quotedAmount\":30000,\"advanceAmount\":10000}"))
                .andExpect(status().isForbidden());

        // Full Event Manager <-> Production Company workflow: Quote -> Contract -> Both Sign -> Advance Pay -> Messages -> Complete
        mockMvc.perform(post("/api/organizer/production-requests/" + phCoordReqId + "/quote").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotedAmount\":50000,\"taxAmount\":1500,\"advanceAmount\":15000,\"validUntil\":\"" + LocalDate.now().plusDays(10) + "\",\"quoteNotes\":\"Full lighting included\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUOTED"));
        mockMvc.perform(post("/api/organizer/production-requests/" + phCoordReqId + "/contract").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractId").isNumber());
        mockMvc.perform(post("/api/organizer/production-requests/" + phCoordReqId + "/contract/sign").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractSigned").value(true));
        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + phCoordReqId + "/contract/sign").session(phSession))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + phCoordReqId + "/pay-advance").session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advancePaidAmount\":15000,\"paymentMethod\":\"UPI\",\"razorpayPaymentId\":\"pay_evt_ph_" + suffix + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.paymentStatus").value("PARTIALLY_PAID"));
        mockMvc.perform(post("/api/production-house/event-coordination/requests/" + phCoordReqId + "/messages").session(phSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"messageText\":\"Stage plan confirmed\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/organizer/production-requests/" + phCoordReqId + "/messages").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].messageText").value("Stage plan confirmed"));
        mockMvc.perform(post("/api/organizer/production-requests/" + phCoordReqId + "/complete").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Verify Event payment appears in Production House Transaction History and exports PDF receipt
        MvcResult evtTxRes = mockMvc.perform(get("/api/production-house/transactions").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.requestCode=='EVENT-COORD')]").isNotEmpty())
                .andReturn();
        String evtTxKey = objectMapper.readTree(evtTxRes.getResponse().getContentAsString())
                .get("items").get(0).get("txKey").asString();
        assertTrue(evtTxKey.startsWith("PP-"));
        MvcResult evtReceiptRes = mockMvc.perform(get("/api/production-house/transactions/" + evtTxKey + "/receipt-pdf").session(phSession))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertTrue(new String(evtReceiptRes.getResponse().getContentAsByteArray(), StandardCharsets.US_ASCII).startsWith("%PDF"));

        // 8. Direct PH & Casting <-> Vendor coordination blocked (403); Event Organizer <-> Vendor coordination works cleanly
        mockMvc.perform(get("/api/production-house/vendor-coordination/vendors"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dashboard/vendor-coordination/vendors"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/production-house/vendor-coordination/vendors").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/vendor-coordination/services").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/vendor-coordination/bookings").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/vendor-coordination/quotations").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/vendor-coordination/payments").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/vendor-coordination/enquiries/" + vendor.getId()).session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + phProjId + ",\"serviceItemId\":" + serviceId + ",\"eventDate\":\"" + shootDate1 + "\",\"requirements\":\"Blocked direct PH enquiry\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/vendor-coordination/venues/" + venueId + "/enquiries").session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + phProjId + ",\"eventDate\":\"" + shootDate1 + "\",\"message\":\"Blocked direct PH venue enquiry\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/vendor-coordination/quotations/1/respond").session(phSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/production-house/vendor-coordination/payments/1/pay").session(phSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paidAmount\":100}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard/vendor-coordination/vendors").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/vendor-coordination/services").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/vendor-coordination/bookings").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/vendor-coordination/quotations").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/vendor-coordination/payments").session(castSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/dashboard/vendor-coordination/enquiries/" + vendor.getId()).session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + cp.getId() + ",\"serviceItemId\":" + serviceId + ",\"eventDate\":\"" + LocalDate.now().plusDays(25) + "\",\"requirements\":\"Blocked direct Casting enquiry\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/dashboard/vendor-coordination/venues/" + venueId + "/enquiries").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + cp.getId() + ",\"eventDate\":\"" + LocalDate.now().plusDays(27) + "\",\"message\":\"Blocked direct Casting venue enquiry\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/dashboard/vendor-coordination/quotations/1/respond").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/dashboard/vendor-coordination/payments/1/pay").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paidAmount\":100}"))
                .andExpect(status().isForbidden());

        // Event Organizer acts as bridge to Vendor & Venue (201 Created)
        MvcResult orgSvcBkRes = mockMvc.perform(post("/api/organizer/service-vendors/" + vendor.getId() + "/enquiries").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + orgEventId + ",\"serviceItemId\":" + serviceId + ",\"eventDate\":\"" + shootDate1 + "\",\"endDate\":\"" + shootDate2 + "\",\"expectedBudget\":50000,\"requirements\":\"Organizer camera rig for PH Gala\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestingModule").value("EVENT_MANAGEMENT"))
                .andReturn();
        long orgSvcBkId = objectMapper.readTree(orgSvcBkRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult orgVenueEnqRes = mockMvc.perform(post("/api/organizer/venues/" + venueId + "/enquiries").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + orgEventId + ",\"eventDate\":\"" + shootDate1 + "\",\"message\":\"Organizer soundstage booking\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestingModule").value("EVENT_MANAGEMENT"))
                .andReturn();
        long orgVenueEnqId = objectMapper.readTree(orgVenueEnqRes.getResponse().getContentAsString()).get("id").asLong();

        // Vendor Dashboard home counts show zero direct Casting/Production requests; Event Organizer requests appear under GENERAL
        mockMvc.perform(get("/api/vendor/dashboard").session(vndSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.castingRequestsCount").value(0))
                .andExpect(jsonPath("$.productionRequestsCount").value(0));
        mockMvc.perform(get("/api/vendor/multi/overview").session(vndSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.castingRequestsCount").value(0))
                .andExpect(jsonPath("$.productionRequestsCount").value(0));

        mockMvc.perform(get("/api/vendor/enquiries").param("requesterRole", "CASTING").session(vndSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/vendor/enquiries").param("requesterRole", "PRODUCTION_HOUSE").session(vndSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/vendor/enquiries").param("requesterRole", "GENERAL").session(vndSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + orgVenueEnqId + ")]").isNotEmpty());

        mockMvc.perform(get("/api/vendor/multi/bookings").param("requesterRole", "GENERAL").session(vndSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + orgSvcBkId + ")]").isNotEmpty());

        // Full Vendor Quote -> Event Organizer Accept & Pay -> Status COMPLETED -> Invoice PDF
        MvcResult svcQuoteRes = mockMvc.perform(post("/api/category-vendors/quotations").session(vndSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingId\":" + orgSvcBkId + ",\"customerName\":\"Grand Cinema Events " + suffix + "\",\"customerEmail\":\"" + organizer.getEmail() + "\",\"serviceName\":\"RED Cinema Unit\",\"quantity\":1,\"unitPrice\":50000,\"taxAmount\":1500,\"advanceAmount\":15000,\"validUntil\":\"" + LocalDate.now().plusDays(7) + "\",\"status\":\"SENT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long svcQuoteId = objectMapper.readTree(svcQuoteRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/organizer/service-vendors/quotations/" + svcQuoteId + "/respond").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"CONFIRM_AND_PAY\",\"advancePaidAmount\":51500,\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        mockMvc.perform(patch("/api/vendor/multi/bookings/CATEGORY_BOOKING/" + orgSvcBkId + "/status").session(vndSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        MvcResult invCreateRes = mockMvc.perform(post("/api/category-vendors/invoices").session(vndSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingId\":" + orgSvcBkId + ",\"customerName\":\"Grand Cinema Events " + suffix + "\",\"customerEmail\":\"" + organizer.getEmail() + "\",\"serviceName\":\"RED Cinema Unit\",\"subtotal\":50000,\"taxAmount\":1500,\"discount\":0,\"paidAmount\":51500}"))
                .andExpect(status().isCreated())
                .andReturn();
        long invId = objectMapper.readTree(invCreateRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult invPdfRes = mockMvc.perform(get("/api/category-vendors/invoices/" + invId + "/pdf").session(vndSession))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertTrue(new String(invPdfRes.getResponse().getContentAsByteArray(), StandardCharsets.US_ASCII).startsWith("%PDF"));

        // 9. Verify Dashboard HTML pages enforce no direct PH/Casting <-> Vendor tabs while keeping Event Coordination intact
        mockMvc.perform(get("/dashboards/production-house.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-sec=\"event-coordination\"")))
                .andExpect(content().string(not(containsString("data-sec=\"vendor-coordination\""))))
                .andExpect(content().string(containsString("ew-casting-modules.js")));
        mockMvc.perform(get("/dashboard.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-sec=\"event-coordination\""))))
                .andExpect(content().string(not(containsString("data-sec=\"vendor-coordination\""))));
        mockMvc.perform(get("/dashboards/events.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-view=\"casting-studios\""))))
                .andExpect(content().string(not(containsString("id=\"view-casting-studios\""))))
                .andExpect(content().string(not(containsString("id=\"k-casting-reqs\""))))
                .andExpect(content().string(not(containsString("id=\"ov-casting-studios\""))))
                .andExpect(content().string(containsString("data-view=\"production-requests\"")))
                .andExpect(content().string(containsString("id=\"view-production-requests\"")))
                .andExpect(content().string(containsString("id=\"ov-prod-companies\"")))
                .andExpect(content().string(containsString("id=\"k-prod-reqs\"")));
        mockMvc.perform(get("/dashboards/vendors.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-view=\"casting-studios\""))))
                .andExpect(content().string(not(containsString("id=\"view-casting-studios\""))))
                .andExpect(content().string(not(containsString("casting-showcase-widget.js"))))
                .andExpect(content().string(not(containsString("data-view=\"casting-requests\""))))
                .andExpect(content().string(not(containsString("data-view=\"production-requests\""))))
                .andExpect(content().string(not(containsString("id=\"view-casting-requests\""))))
                .andExpect(content().string(not(containsString("id=\"view-production-requests\""))))
                .andExpect(content().string(not(containsString("id=\"kpi-casting-requests\""))))
                .andExpect(content().string(not(containsString("id=\"kpi-production-requests\""))));
    }
}
