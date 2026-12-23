package com.example.demo;

import com.example.demo.model.EmailOtpVerification;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.repository.EmailOtpVerificationRepository;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.service.SubscriptionService;
import com.jayway.jsonpath.JsonPath;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class RealTimeWorkflowEndToEndTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EmailOtpVerificationRepository emailOtpVerificationRepository;

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private UserSubscriptionRepository userSubscriptionRepository;

    @Autowired
    private in.sp.main.repository.CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private in.sp.main.repository.CastingProjectRepository castingProjectRepository;

    private void ensureSubscribed(UserAccount u) {
        if (subscriptionService.ensureActiveOrDefaultFree(u) != null) return;
        SubscriptionPlan plan = subscriptionPlanRepository
                .findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(u.getRole())
                .stream().findFirst()
                .orElseGet(() -> subscriptionPlanRepository.findAll().stream().findFirst().orElseGet(() -> {
                    SubscriptionPlan np = new SubscriptionPlan();
                    np.setDashboardRole(u.getRole());
                    np.setTier("STANDARD");
                    np.setPlanName("Test Plan");
                    np.setMonthlyPrice(BigDecimal.ZERO);
                    np.setAnnualPrice(BigDecimal.ZERO);
                    return subscriptionPlanRepository.save(np);
                }));
        UserSubscription sub = new UserSubscription();
        sub.setUser(u);
        sub.setPlan(plan);
        sub.setBillingCycle("MONTHLY");
        sub.setStatus("ACTIVE");
        sub.setStartDate(LocalDate.now());
        sub.setEndDate(LocalDate.now().plusDays(30));
        sub.setAmountPaid(BigDecimal.ZERO);
        sub.setTaxAmount(BigDecimal.ZERO);
        sub.setTotalPaid(BigDecimal.ZERO);
        sub.setPaymentReference("TEST_SUB");
        sub.setInvoiceNumber("TEST-SUB-" + u.getId());
        sub.setCreatedAt(LocalDateTime.now());
        userSubscriptionRepository.save(sub);
    }

    private void markOtpVerified(String email, UserRole role) {
        EmailOtpVerification otp = new EmailOtpVerification();
        otp.setEmail(email.toLowerCase());
        otp.setRole(role);
        otp.setOtpHash("test-hash");
        otp.setExpiresAt(java.time.LocalDateTime.now().plusMinutes(5));
        otp.setResendAvailableAt(java.time.LocalDateTime.now().plusSeconds(60));
        otp.setVerified(true);
        otp.setVerifiedAt(java.time.LocalDateTime.now());
        otp.setCreatedAt(java.time.LocalDateTime.now());
        emailOtpVerificationRepository.save(otp);
    }

    private Long readLong(MvcResult res, String path) throws Exception {
        Number n = JsonPath.read(res.getResponse().getContentAsString(), path);
        return n.longValue();
    }

    private MockHttpSession loginAs(MockMvc mockMvc, String loginUrl, String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post(loginUrl)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    private MockMultipartFile pdfDoc(String name) {
        return new MockMultipartFile("documentFile", name, MediaType.APPLICATION_PDF_VALUE, "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void fullRealTimeCrossModuleWorkflow() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        String suffix = String.valueOf(System.currentTimeMillis());

        String castingEmail = "rt-casting-" + suffix + "@ew-test.com";
        String eventEmail = "rt-events-" + suffix + "@ew-test.com";
        String brandEmail = "rt-brand-" + suffix + "@ew-test.com";
        String investorEmail = "rt-investor-" + suffix + "@ew-test.com";
        String actorEmail = "rt-actor-" + suffix + "@ew-test.com";
        String influencerEmail = "rt-influencer-" + suffix + "@ew-test.com";
        String userEmail = "rt-user-" + suffix + "@ew-test.com";

        markOtpVerified(castingEmail, UserRole.CASTING);
        markOtpVerified(eventEmail, UserRole.EVENT_MANAGEMENT);
        markOtpVerified(brandEmail, UserRole.BRAND);
        markOtpVerified(investorEmail, UserRole.INVESTOR);
        markOtpVerified(actorEmail, UserRole.ACTOR);
        markOtpVerified(influencerEmail, UserRole.INFLUENCER);
        markOtpVerified(userEmail, UserRole.USER);

        // 1. Register Partners (all start PENDING and cannot log in before Admin approval)
        markOtpVerified(castingEmail, UserRole.CASTING);
        markOtpVerified(eventEmail, UserRole.EVENT_MANAGEMENT);
        markOtpVerified(brandEmail, UserRole.BRAND);
        markOtpVerified(investorEmail, UserRole.INVESTOR);
        markOtpVerified(actorEmail, UserRole.ACTOR);
        mockMvc.perform(multipart("/api/auth/casting/register").file(pdfDoc("cast.pdf"))
                        .param("fullName", "RT Casting Lead").param("email", castingEmail).param("password", "pass123")
                        .param("organizationName", "RT Casting Studio " + suffix).param("documentType", "License")
                        .param("documentNumber", "CAST-" + suffix).param("acceptedTerms", "true").param("acceptedPrivacyPolicy", "true"))
                .andExpect(status().isCreated());

        mockMvc.perform(multipart("/api/auth/events/register").file(pdfDoc("evt.pdf"))
                        .param("fullName", "RT Event Lead").param("email", eventEmail).param("password", "pass123")
                        .param("organizationName", "RT Events Org " + suffix).param("documentType", "License")
                        .param("documentNumber", "EVT-" + suffix).param("acceptedTerms", "true").param("acceptedPrivacyPolicy", "true"))
                .andExpect(status().isCreated());

        mockMvc.perform(multipart("/api/auth/brands/register").file(pdfDoc("brd.pdf"))
                        .param("fullName", "RT Brand Lead").param("email", brandEmail).param("password", "pass123")
                        .param("organizationName", "RT Brand House " + suffix).param("documentType", "GST")
                        .param("documentNumber", "BRD-" + suffix).param("acceptedTerms", "true").param("acceptedPrivacyPolicy", "true"))
                .andExpect(status().isCreated());

        mockMvc.perform(multipart("/api/auth/investors/register").file(pdfDoc("inv.pdf"))
                        .param("fullName", "RT Investor").param("email", investorEmail).param("password", "pass123")
                        .param("organizationName", "RT Capital " + suffix).param("documentType", "PAN")
                        .param("documentNumber", "INV-" + suffix).param("acceptedTerms", "true").param("acceptedPrivacyPolicy", "true"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/casting/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + castingEmail + "\",\"password\":\"pass123\"}"))
                .andExpect(status().isForbidden());

        // 2. Admin approves all four partners
        MockHttpSession adminSession = loginAs(mockMvc, "/api/auth/admin/login", "admin@entertainmentworld.com", "admin123");
        for (UserAccount partner : new UserAccount[]{
                userAccountRepository.findByEmailAndRole(castingEmail, UserRole.CASTING).orElseThrow(),
                userAccountRepository.findByEmailAndRole(eventEmail, UserRole.EVENT_MANAGEMENT).orElseThrow(),
                userAccountRepository.findByEmailAndRole(brandEmail, UserRole.BRAND).orElseThrow(),
                userAccountRepository.findByEmailAndRole(investorEmail, UserRole.INVESTOR).orElseThrow()
        }) {
            mockMvc.perform(post("/api/admin/verifications/" + partner.getId() + "/approve").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("APPROVED"));
        }

        // 3. Register Actor & Influencer
        MockMultipartFile photo = new MockMultipartFile("photoFile", "headshot.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1, 2, 3, 4});
        mockMvc.perform(multipart("/api/auth/actors/register").file(photo)
                        .param("fullName", "RT Actor " + suffix).param("email", actorEmail).param("password", "pass123")
                        .param("professionalCategory", "Actor").param("actingStartAge", "19")
                        .param("phone", "+91 98000 11111").param("city", "Mumbai").param("portfolioOrBio", "Film & stage actor"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/influencer/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"RT Influencer " + suffix + "\",\"email\":\"" + influencerEmail + "\",\"password\":\"pass123\",\"phone\":\"+91 98000 22222\",\"city\":\"Delhi\",\"portfolioOrBio\":\"Lifestyle creator\"}"))
                .andExpect(status().isCreated());

        UserAccount actorUser = userAccountRepository.findByEmailAndRole(actorEmail, UserRole.ACTOR).orElseThrow();
        UserAccount influencerUser = userAccountRepository.findByEmailAndRole(influencerEmail, UserRole.INFLUENCER).orElseThrow();
        for (UserAccount talent : new UserAccount[]{actorUser, influencerUser}) {
            mockMvc.perform(post("/api/admin/verifications/" + talent.getId() + "/approve").session(adminSession))
                    .andExpect(status().isOk());
        }

        MockHttpSession actorSession = loginAs(mockMvc, "/api/auth/actors/login", actorEmail, "pass123");
        MockHttpSession influencerSession = loginAs(mockMvc, "/api/auth/influencer/login", influencerEmail, "pass123");

        // 4. CC project creation is blocked on server (403); seed a legacy/accepted CastingProject -> Actor & Influencer see it -> Actor applies -> Audition scheduled & confirmed
        MockHttpSession castingSession = loginAs(mockMvc, "/api/auth/casting/login", castingEmail, "pass123");
        String projectTitle = "Monsoon Horizon " + suffix;
        mockMvc.perform(post("/api/casting/portal/projects").session(castingSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectTitle\":\"" + projectTitle + "\",\"projectType\":\"Feature Film\",\"targetCategory\":\"Actor\",\"characterName\":\"Lead\",\"budget\":\"₹75,000\"}"))
                .andExpect(status().isForbidden());

        in.sp.main.entity.CastingCompany ccEntity = castingCompanyRepository.findByCompanyEmailIgnoreCase(castingEmail).orElseThrow();
        ccEntity.setAccountStatus("Approved");
        ccEntity.setAccountSuspension("Active");
        ccEntity.setVerifiedBadge(true);
        ccEntity.setSubscriptionActive(true);
        ccEntity.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        ccEntity = castingCompanyRepository.save(ccEntity);

        in.sp.main.entity.CastingProject projEntity = new in.sp.main.entity.CastingProject();
        projEntity.setCompanyId(ccEntity.getId());
        projEntity.setProjectTitle(projectTitle);
        projEntity.setProjectType("Feature Film");
        projEntity.setProductionHouseName(ccEntity.getCompanyName());
        projEntity.setCastingCompanyName(ccEntity.getCompanyName());
        projEntity.setProjectDetails("Real-time E2E casting call");
        projEntity.setTargetCategory("Actor");
        projEntity.setCharacterName("Lead");
        projEntity.setBudget("₹75,000");
        projEntity.setProjectSource("LEGACY_CC");
        projEntity.setStatus("ACTIVE");
        Long projectId = castingProjectRepository.save(projEntity).getId();

        mockMvc.perform(get("/api/workflow/opportunities").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(projectTitle)));

        mockMvc.perform(get("/api/professional/casting/opportunities").session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].projectTitle", hasItem(projectTitle)));

        mockMvc.perform(post("/api/workflow/professional/apply").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"roleName\":\"Lead\"}"))
                .andExpect(status().isOk());

        MvcResult appsRes = mockMvc.perform(get("/api/casting/portal/applications").session(castingSession))
                .andExpect(status().isOk())
                .andReturn();
        Long applicationId = readLong(appsRes, "$[0].id");

        String audDate = LocalDate.now().plusDays(5).toString();
        MvcResult audRes = mockMvc.perform(post("/api/casting/portal/auditions").session(castingSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + applicationId + ",\"auditionDate\":\"" + audDate + "\",\"auditionTime\":\"11:00 AM\",\"auditionMode\":\"In-Person\",\"locationOrLink\":\"Mumbai Studio 4\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long auditionId = readLong(audRes, "$.id");

        mockMvc.perform(get("/api/professional/audition-invitations").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(projectTitle)));

        mockMvc.perform(post("/api/professional/audition-invitations/" + auditionId + "/respond").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(get("/api/professional/audition-invitations").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + auditionId + ")].attended").value(hasItem(true)));

        // Influencer also applies -> Casting Studio schedules audition -> Influencer declines (CANCELLED)
        mockMvc.perform(post("/api/workflow/professional/apply").session(influencerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectId + ",\"roleName\":\"Lead\"}"))
                .andExpect(status().isOk());

        MvcResult appsRes2 = mockMvc.perform(get("/api/casting/portal/applications").session(castingSession))
                .andExpect(status().isOk())
                .andReturn();
        Long infAppId = readLong(appsRes2, "$[0].id");
        if (infAppId.equals(applicationId)) {
            infAppId = readLong(appsRes2, "$[1].id");
        }
        MvcResult infAudRes = mockMvc.perform(post("/api/casting/portal/auditions").session(castingSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + infAppId + ",\"auditionDate\":\"" + LocalDate.now().plusDays(6) + "\",\"auditionTime\":\"03:00 PM\",\"auditionMode\":\"Self-Tape\",\"locationOrLink\":\"Online\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long infAuditionId = readLong(infAudRes, "$.id");
        mockMvc.perform(post("/api/professional/audition-invitations/" + infAuditionId + "/respond").session(influencerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // 5. Event Organizer creates event -> shortlists & publishes opportunity -> sends booking invitations -> Actor ACCEPTS & Influencer REJECTS
        MockHttpSession eventSession = loginAs(mockMvc, "/api/auth/events/login", eventEmail, "pass123");
        String eventName = "Grand Gala " + suffix;
        MvcResult evRes = mockMvc.perform(post("/api/events").session(eventSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventName\":\"" + eventName + "\",\"eventType\":\"Award Show\",\"eventDate\":\"" + LocalDate.now().plusDays(14) + "\",\"city\":\"Mumbai\",\"venue\":\"Royal Hall\",\"expectedGuests\":200,\"budget\":250000}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long eventId = readLong(evRes, "$.id");

        mockMvc.perform(post("/api/organizer/events/opportunities").session(eventSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + eventId + ",\"title\":\"Stage Host Needed\",\"requiredCategory\":\"Actor\",\"city\":\"Mumbai\",\"offeredFee\":25000,\"description\":\"Host main ceremony\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/organizer/shortlist").session(eventSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"professionalId\":" + actorUser.getId() + ",\"eventId\":" + eventId + ",\"quotedCharge\":30000}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/organizer/professionals").session(eventSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(actorUser.getId().intValue())))
                .andExpect(jsonPath("$[*].id", hasItem(influencerUser.getId().intValue())));

        MvcResult bookActorRes = mockMvc.perform(post("/api/organizer/bookings").session(eventSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + eventId + ",\"professionalId\":" + actorUser.getId() + ",\"requiredCategory\":\"Actor\",\"offeredFee\":30000,\"message\":\"Guest appearance\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long actorBookingId = readLong(bookActorRes, "$.id");

        MvcResult bookInfRes = mockMvc.perform(post("/api/organizer/bookings").session(eventSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + eventId + ",\"professionalId\":" + influencerUser.getId() + ",\"requiredCategory\":\"Influencer\",\"offeredFee\":20000,\"message\":\"Social coverage\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long infBookingId = readLong(bookInfRes, "$.id");

        mockMvc.perform(get("/api/professional/event-invitations").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].eventName", hasItem(eventName)));

        mockMvc.perform(get("/api/professional/events/invitations").session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].eventName", hasItem(eventName)));

        mockMvc.perform(post("/api/professional/event-invitations/" + actorBookingId + "/respond").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(post("/api/professional/events/invitations/" + infBookingId + "/respond").session(influencerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"DECLINE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(get("/api/organizer/bookings").session(eventSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status", hasItem("ACCEPTED")))
                .andExpect(jsonPath("$[*].status", hasItem("REJECTED")));

        mockMvc.perform(get("/api/organizer/venues/search").session(eventSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/organizer/service-vendors/search").session(eventSession)).andExpect(status().isOk());

        // 6. Brand Promotions session, campaign, talent discovery & SPA route forwarding
        MockHttpSession brandSession = loginAs(mockMvc, "/api/auth/brands/login", brandEmail, "pass123");
        MvcResult brandMeRes = mockMvc.perform(get("/api/v1/brand/me").session(brandSession))
                .andExpect(status().isOk())
                .andReturn();
        Long brandId = readLong(brandMeRes, "$.brandId");

        mockMvc.perform(put("/api/v1/brand/" + brandId + "/profile").session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brandName\":\"RT Brand House " + suffix + "\",\"legalEntityName\":\"RT Brand Pvt Ltd\",\"companyType\":\"Pvt Ltd\",\"industryCategory\":\"Fashion & Lifestyle\",\"establishedYear\":2018,\"aboutCompany\":\"Leading creator brand partner\",\"websiteUrl\":\"https://rtbrand.example.com\",\"instagramHandle\":\"@rtbrand\",\"contactDesignation\":\"Brand Lead\",\"billingState\":\"Maharashtra\",\"logoUrl\":\"https://rtbrand.example.com/logo.png\",\"permanentAddress\":\"12 Brand Avenue, Mumbai\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/brand/" + brandId + "/subscription").session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planType\":\"FREE\"}"))
                .andExpect(status().isOk());

        MvcResult campRes = mockMvc.perform(post("/api/v1/brand/" + brandId + "/campaigns").session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Festive Launch " + suffix + "\",\"brief\":\"Creator campaign\",\"deliverables\":\"2 Reels\",\"budgetPerTalent\":15000,\"shootCity\":\"Mumbai\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Long campaignId = readLong(campRes, "$.id");

        MvcResult talentsRes = mockMvc.perform(get("/api/v1/brand/" + brandId + "/talents").session(brandSession))
                .andExpect(status().isOk())
                .andReturn();
        java.util.List<Number> infTalentIds = JsonPath.read(talentsRes.getResponse().getContentAsString(), "$[?(@.accountEmail=='" + influencerEmail + "')].id");
        long infTalentId = infTalentIds.get(0).longValue();

        mockMvc.perform(post("/api/v1/brand/" + brandId + "/requests").session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"talentId\":" + infTalentId + ",\"campaignId\":" + campaignId + ",\"campaignTitle\":\"Festive Launch " + suffix + "\",\"message\":\"Would love to collaborate\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/brand/" + brandId + "/overview").session(brandSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/professional/brand-invitations").session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].brandId").value(brandId.intValue()))
                .andExpect(jsonPath("$[0].company.brandName").value("RT Brand House " + suffix))
                .andExpect(jsonPath("$[0].company.industryCategory").value("Fashion & Lifestyle"))
                .andExpect(jsonPath("$[0].company.aboutCompany").value("Leading creator brand partner"))
                .andExpect(jsonPath("$[0].company.websiteUrl").value("https://rtbrand.example.com"));
        mockMvc.perform(get("/api/professional/brands/" + brandId).session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brandName").value("RT Brand House " + suffix))
                .andExpect(jsonPath("$.legalEntityName").value("RT Brand Pvt Ltd"))
                .andExpect(jsonPath("$.verified").value(true));
        mockMvc.perform(get("/brand/onboarding")).andExpect(status().isOk());
        mockMvc.perform(get("/brand/dashboard")).andExpect(status().isOk());

        // 7. Vendor Dashboard
        String vendorEmail = "rt-vendor-" + suffix + "@ew-test.com";
        markOtpVerified(vendorEmail, UserRole.VENDOR);
        mockMvc.perform(multipart("/api/auth/vendors/register")
                        .file(pdfDoc("vdoc.pdf"))
                        .param("fullName", "RT Vendor")
                        .param("email", vendorEmail)
                        .param("password", "pass123")
                        .param("organizationName", "RT Studio Venue " + suffix)
                        .param("city", "Mumbai")
                        .param("documentType", "Business License")
                        .param("documentNumber", "VEN-" + suffix)
                        .param("acceptedTerms", "true")
                        .param("acceptedPrivacyPolicy", "true"))
                .andExpect(status().isCreated());
        UserAccount vendorAcc = userAccountRepository.findByEmailAndRole(vendorEmail, UserRole.VENDOR).orElseThrow();
        mockMvc.perform(post("/api/admin/verifications/" + vendorAcc.getId() + "/approve").session(adminSession))
                .andExpect(status().isOk());
        MockHttpSession vendorSession = loginAs(mockMvc, "/api/auth/vendors/login", vendorEmail, "pass123");
        mockMvc.perform(get("/api/vendor/dashboard").session(vendorSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/vendors/services").session(vendorSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/vendors/bookings").session(vendorSession)).andExpect(status().isOk());

        // 8. Investor & Public User workflows (profile, wishlist, follow, public venues)
        MockHttpSession investorSession = loginAs(mockMvc, "/api/auth/investors/login", investorEmail, "pass123");
        mockMvc.perform(get("/api/investor/dashboard").session(investorSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/investor/requests").session(investorSession)).andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/users/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"RT User\",\"email\":\"" + userEmail + "\",\"password\":\"pass123\",\"phone\":\"+91 90000 00000\",\"city\":\"Mumbai\"}"))
                .andExpect(status().isCreated());
        UserAccount userAcc = userAccountRepository.findByEmailAndRole(userEmail, UserRole.USER).orElseThrow();
        ensureSubscribed(userAcc);
        mockMvc.perform(post("/api/admin/verifications/" + userAcc.getId() + "/approve").session(adminSession))
                .andExpect(status().isOk());
        MockHttpSession userSession = loginAs(mockMvc, "/api/auth/users/login", userEmail, "pass123");
        mockMvc.perform(get("/api/users/dashboard/overview").session(userSession)).andExpect(status().isOk());
        mockMvc.perform(post("/api/users/dashboard/wishlist/toggle").session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemType\":\"EVENT\",\"targetId\":" + eventId + ",\"title\":\"" + eventName + "\",\"subtitle\":\"Mumbai\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/platform/follow/" + actorUser.getId()).session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true));
        mockMvc.perform(post("/api/platform/like/" + actorUser.getId()).session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(true));
        mockMvc.perform(get("/api/users/dashboard/overview").session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.talent[?(@.id==" + actorUser.getId() + ")].following").value(hasItem(true)))
                .andExpect(jsonPath("$.talent[?(@.id==" + actorUser.getId() + ")].liked").value(hasItem(true)))
                .andExpect(jsonPath("$.talent[?(@.id==" + actorUser.getId() + ")].followersCount").value(hasItem(1)))
                .andExpect(jsonPath("$.talent[?(@.id==" + actorUser.getId() + ")].likesCount").value(hasItem(1)));
        MvcResult actorRefRes = mockMvc.perform(get("/api/platform/referral").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referralCode").isNotEmpty())
                .andReturn();
        String actorRefCode = JsonPath.read(actorRefRes.getResponse().getContentAsString(), "$.referralCode");
        mockMvc.perform(post("/api/platform/referral/apply").session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"referralCode\":\"" + actorRefCode + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.referredByCode").value(actorRefCode));
        mockMvc.perform(get("/api/platform/referral").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referralCount").value(1));

        // Verify optional referralCode during sign-up (valid & invalid)
        mockMvc.perform(post("/api/auth/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Invalid Ref User\",\"email\":\"bad-ref-" + suffix + "@ew-test.com\",\"password\":\"pass123\",\"referralCode\":\"EW-NOTREAL\"}"))
                .andExpect(status().isBadRequest());

        String refSignupEmail = "ref-signup-" + suffix + "@ew-test.com";
        mockMvc.perform(post("/api/auth/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ref Signup User\",\"email\":\"" + refSignupEmail + "\",\"password\":\"pass123\",\"phone\":\"+91 90000 12345\",\"city\":\"Mumbai\",\"referralCode\":\"" + actorRefCode + "\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/platform/referral").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referralCount").value(2));

        // Verify Search for Actors directory: upload reel, like, follow, and view reels
        MockMultipartFile reelFile = new MockMultipartFile(
                "file", "monologue.mp4", "video/mp4", new byte[]{0, 0, 0, 24, 102, 116, 121, 112});
        mockMvc.perform(multipart("/api/professional/videos")
                        .file(reelFile)
                        .param("title", "Audition Reel " + suffix)
                        .param("category", "Monologue")
                        .session(actorSession))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/platform/like/" + actorUser.getId()).session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(true))
                .andExpect(jsonPath("$.likesCount").value(2));
        mockMvc.perform(post("/api/platform/follow/" + actorUser.getId()).session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true));
        mockMvc.perform(get("/api/platform/directory").session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + actorUser.getId() + ")].liked").value(hasItem(true)))
                .andExpect(jsonPath("$[?(@.id==" + actorUser.getId() + ")].likesCount").value(hasItem(2)))
                .andExpect(jsonPath("$[?(@.id==" + actorUser.getId() + ")].following").value(hasItem(true)))
                .andExpect(jsonPath("$[?(@.id==" + actorUser.getId() + ")].videos[0].title").value(hasItem("Audition Reel " + suffix)));
        mockMvc.perform(delete("/api/platform/like/" + actorUser.getId()).session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.likesCount").value(1));

        // Verify My Network mutual connection gate before chat
        mockMvc.perform(get("/api/platform/chat/" + actorUser.getId()).session(influencerSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/platform/chat").session(influencerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientId\":" + actorUser.getId() + ",\"messageText\":\"Hello before connect\"}"))
                .andExpect(status().isForbidden());

        MvcResult reqConnRes = mockMvc.perform(post("/api/platform/network/connect/" + actorUser.getId()).session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.mutual").value(false))
                .andReturn();
        Long connReqId = readLong(reqConnRes, "$.requestId");

        // Still blocked while only requested (not yet mutually accepted)
        mockMvc.perform(post("/api/platform/chat").session(influencerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientId\":" + actorUser.getId() + ",\"messageText\":\"Still pending\"}"))
                .andExpect(status().isForbidden());

        // Recipient views incoming request and mutually accepts -> chat unlocks
        mockMvc.perform(get("/api/platform/network").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomingRequests[*].requestId", hasItem(connReqId.intValue())));

        mockMvc.perform(post("/api/platform/network/requests/" + connReqId + "/accept").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.mutual").value(true));

        mockMvc.perform(get("/api/platform/network").session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connections[*].id", hasItem(actorUser.getId().intValue())))
                .andExpect(jsonPath("$.connections[?(@.id==" + actorUser.getId() + ")].canChat").value(hasItem(true)));

        mockMvc.perform(post("/api/platform/chat").session(influencerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientId\":" + actorUser.getId() + ",\"messageText\":\"Mutual hello!\",\"contextType\":\"General Networking\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageText").value("Mutual hello!"));
        mockMvc.perform(get("/api/platform/chat/" + actorUser.getId()).session(influencerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].messageText").value("Mutual hello!"));

        // Casting Company network excludes BRAND and USER accounts & blocks mutual connect requests with them
        UserAccount brandAccount = userAccountRepository.findByEmailAndRole(brandEmail, UserRole.BRAND).orElseThrow();
        UserAccount audienceAccount = userAccountRepository.findByEmailAndRole(userEmail, UserRole.USER).orElseThrow();
        mockMvc.perform(get("/api/platform/network").session(castingSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discover[?(@.role=='BRAND')]").isEmpty())
                .andExpect(jsonPath("$.discover[?(@.role=='USER')]").isEmpty())
                .andExpect(jsonPath("$.connections[?(@.role=='BRAND')]").isEmpty())
                .andExpect(jsonPath("$.connections[?(@.role=='USER')]").isEmpty());
        mockMvc.perform(post("/api/platform/network/connect/" + brandAccount.getId()).session(castingSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/platform/network/connect/" + audienceAccount.getId()).session(castingSession))
                .andExpect(status().isForbidden());

        // Verify Ratings & Feedback after completion of Event and Movie
        mockMvc.perform(post("/api/platform/reviews").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"EVENT\",\"bookingId\":" + actorBookingId + ",\"rating\":5,\"title\":\"Too early\",\"description\":\"Should fail before completion\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/events/" + eventId + "/status").session(eventSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/api/professional/event-invitations").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + actorBookingId + ")].attended").value(hasItem(true)))
                .andExpect(jsonPath("$[?(@.id==" + actorBookingId + ")].reviewEligible").value(hasItem(true)));

        mockMvc.perform(post("/api/platform/reviews").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"EVENT\",\"bookingId\":" + actorBookingId + ",\"rating\":5,\"title\":\"Wonderful Event\",\"description\":\"Seamless backstage coordination\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetType").value("EVENT"))
                .andExpect(jsonPath("$.rating").value(5));

        mockMvc.perform(get("/api/platform/reviews").session(actorSession)
                        .param("targetType", "EVENT")
                        .param("targetId", String.valueOf(eventId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.averageRating").value(5.0));

        // Movie completion -> Actor selected -> cannot rate before project completion -> Studio marks COMPLETED -> Actor rates Movie
        mockMvc.perform(patch("/api/casting/portal/applications/" + applicationId + "/status").session(castingSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SELECTED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/platform/reviews").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"MOVIE\",\"bookingId\":" + applicationId + ",\"rating\":4,\"title\":\"Too early\",\"description\":\"Before shoot finishes\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/casting/portal/projects/" + projectId + "/status").session(castingSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/api/workflow/professional/applications").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.applicationId==" + applicationId + ")].completed").value(hasItem(true)))
                .andExpect(jsonPath("$[?(@.applicationId==" + applicationId + ")].reviewEligible").value(hasItem(true)));

        mockMvc.perform(post("/api/platform/reviews").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"MOVIE\",\"bookingId\":" + applicationId + ",\"rating\":4,\"title\":\"Great Film Production\",\"description\":\"Supportive director and crew\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetType").value("MOVIE"))
                .andExpect(jsonPath("$.rating").value(4));

        mockMvc.perform(get("/api/platform/reviews").session(actorSession)
                        .param("targetType", "MOVIE")
                        .param("targetId", String.valueOf(projectId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.averageRating").value(4.0));

        mockMvc.perform(get("/api/platform/reviews/my").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].targetType", hasItem("EVENT")))
                .andExpect(jsonPath("$[*].targetType", hasItem("MOVIE")));

        // Verify referralCode is exposed on every role's profile & session endpoint
        for (MockHttpSession roleSession : java.util.List.of(
                adminSession, castingSession, eventSession, brandSession,
                actorSession, influencerSession, vendorSession, investorSession, userSession)) {
            mockMvc.perform(get("/api/platform/profile").session(roleSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.referralCode").isNotEmpty());
            mockMvc.perform(get("/api/auth/session").session(roleSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.referralCode").isNotEmpty());
        }
        mockMvc.perform(get("/api/professional/profile").session(actorSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referralCode").isNotEmpty());
        mockMvc.perform(get("/api/professional/profile").session(influencerSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referralCode").isNotEmpty());
        mockMvc.perform(get("/api/vendors/profile").session(vendorSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referralCode").isNotEmpty());
        mockMvc.perform(get("/api/organizer/profile").session(eventSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referralCode").isNotEmpty());
        mockMvc.perform(get("/api/v1/brand/profile").session(brandSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referralCode").isNotEmpty());
        mockMvc.perform(get("/api/v1/brand/me").session(brandSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referralCode").isNotEmpty());
        mockMvc.perform(get("/api/investor/profile").session(investorSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referralCode").isNotEmpty());

        mockMvc.perform(get("/api/public/venues")).andExpect(status().isOk());

        // 9. Admin Monitoring & Governance: metrics, monitoring, suspend & reactivate user
        mockMvc.perform(get("/api/admin/overview-metrics").session(adminSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/monitoring/overview").session(adminSession)).andExpect(status().isOk());
        UserAccount createdUser = userAccountRepository.findByEmailAndRole(userEmail, UserRole.USER).orElseThrow();
        mockMvc.perform(post("/api/admin/users/" + createdUser.getId() + "/suspend").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspended").value(true));
        mockMvc.perform(post("/api/auth/users/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + userEmail + "\",\"password\":\"pass123\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/users/" + createdUser.getId() + "/reactivate").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspended").value(false));
    }
}
