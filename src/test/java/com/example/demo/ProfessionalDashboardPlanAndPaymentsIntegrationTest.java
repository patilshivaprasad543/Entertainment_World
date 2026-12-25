package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.PortalBridgeService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class ProfessionalDashboardPlanAndPaymentsIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private SubscriptionPlanRepository planRepo;
    @Autowired private RazorpayPaymentTransactionRepository razorpayRepo;
    @Autowired private PortalBridgeService portalBridgeService;
    @Autowired private CastingCompanyRepository castingCompanyRepo;
    @Autowired private CastingProjectRepository castingProjectRepo;
    @Autowired private InfluencerPromotionRequestRepository moviePromoReqRepo;
    @Autowired private PlatformPaymentRecordRepository paymentRecordRepo;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private MockHttpSession loginActor(String email, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session, "Expected actor session");
        return session;
    }

    private String seedPaidPaymentRef(UserAccount payer, BigDecimal amount) {
        String payId = "pay_pro_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        RazorpayPaymentTransaction tx = new RazorpayPaymentTransaction();
        tx.setInternalTxnRef("RZP-PRO-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        tx.setModuleType("SUBSCRIPTION");
        tx.setPayerUserId(payer.getId());
        tx.setAmountInr(amount);
        tx.setCurrency("INR");
        tx.setRazorpayOrderId("order_pro_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        tx.setRazorpayPaymentId(payId);
        tx.setStatus("PAID");
        razorpayRepo.save(tx);
        return payId;
    }

    @Test
    void subscriptionPlansIncludeProjectAndPromotionQuotasAndEnforceAcrossTiers() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String actorEmail = "pro-plan-" + suffix + "@example.org";
        UserAccount actor = new UserAccount("Ananya Artist", actorEmail, "Secret123!", UserRole.ACTOR);
        actor.setProfessionalCategory("Actor");
        actor.setCity("Mumbai");
        actor.setVerificationStatus(VerificationStatus.APPROVED);
        actor.setEmailVerified(true);
        actor = userRepo.save(actor);

        UserAccount studioUser = new UserAccount("Starlight Studios", "studio-" + suffix + "@cast.test", "Secret123!", UserRole.CASTING);
        studioUser.setOrganizationName("Starlight Studios " + suffix);
        studioUser.setVerificationStatus(VerificationStatus.APPROVED);
        studioUser.setEmailVerified(true);
        studioUser = userRepo.save(studioUser);
        CastingCompany company = portalBridgeService.ensureCastingCompanyForUser(studioUser, "Secret123!");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company = castingCompanyRepo.save(company);

        // Verify seeded /api/subscriptions/plans?role=ACTOR carries project & promotion quotas
        MvcResult plansRes = mvc.perform(get("/api/subscriptions/plans").param("role", "ACTOR"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode plansJson = objectMapper.readTree(plansRes.getResponse().getContentAsString());
        JsonNode freeJson = null, premiumJson = null, proJson = null;
        for (JsonNode n : plansJson) {
            String tier = n.get("tier").asText();
            if ("FREE".equalsIgnoreCase(tier)) freeJson = n;
            if ("PREMIUM".equalsIgnoreCase(tier)) premiumJson = n;
            if ("PRO".equalsIgnoreCase(tier)) proJson = n;
        }
        assertNotNull(freeJson);
        assertNotNull(premiumJson);
        assertNotNull(proJson);
        assertEquals(5, freeJson.get("projectApplicationsLimit").asInt());
        assertEquals(2, freeJson.get("promotionsLimit").asInt());
        assertEquals(5, freeJson.get("usageLimit").asInt());
        assertEquals(10, freeJson.get("wishlistLimit").asInt());
        assertEquals(25, premiumJson.get("projectApplicationsLimit").asInt());
        assertEquals(10, premiumJson.get("promotionsLimit").asInt());
        assertEquals(20, premiumJson.get("usageLimit").asInt());
        assertEquals(5, premiumJson.get("aiPracticeLimit").asInt());
        assertEquals(-1, proJson.get("projectApplicationsLimit").asInt());
        assertEquals(-1, proJson.get("promotionsLimit").asInt());
        assertEquals(50, proJson.get("usageLimit").asInt());
        assertEquals(20, proJson.get("aiPracticeLimit").asInt());

        MockHttpSession session = loginActor(actorEmail, "Secret123!");

        // Check FREE plan status & overview planUsage
        mvc.perform(get("/api/professional/plan-status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value("FREE"))
                .andExpect(jsonPath("$.projectApplicationsLimit").value(5))
                .andExpect(jsonPath("$.promotionsLimit").value(2))
                .andExpect(jsonPath("$.features.advancedFilters").value(false))
                .andExpect(jsonPath("$.features.aiPortfolioBuilder").value(false))
                .andExpect(jsonPath("$.features.digitalPassport").value(false));

        mvc.perform(get("/api/professional/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planUsage.tier").value("FREE"))
                .andExpect(jsonPath("$.planUsage.projectApplicationsLimit").value(5))
                .andExpect(jsonPath("$.planUsage.promotionsLimit").value(2));

        // 1. Project Applications quota on FREE (5/mo)
        long[] projectIds = new long[6];
        for (int i = 0; i < 6; i++) {
            CastingProject p = new CastingProject();
            p.setCompanyId(company.getId());
            p.setProjectTitle("Feature Film " + (i + 1) + " " + suffix);
            p.setProjectType("Feature Film");
            p.setProductionHouseName(company.getCompanyName());
            p.setCastingCompanyName(company.getCompanyName());
            p.setProjectDetails("Audition role");
            p.setProjectLanguage("Hindi");
            p.setProjectStage("Casting Open");
            p.setTargetCategory("Actor");
            p.setStatus("ACTIVE");
            projectIds[i] = castingProjectRepo.save(p).getId();
        }
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/workflow/professional/apply")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"projectId\":" + projectIds[i] + ",\"roleName\":\"Lead\"}"))
                    .andExpect(status().isOk());
        }
        // 6th project blocked on FREE (402 Payment Required)
        mvc.perform(post("/api/workflow/professional/apply")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectIds[5] + ",\"roleName\":\"Lead\"}"))
                .andExpect(status().isPaymentRequired());

        // 2. Promotions quota on FREE (2/mo): 2 succeed, 3rd create AND movie-promo accept blocked (402)
        for (int i = 1; i <= 2; i++) {
            mvc.perform(post("/api/influencer/promotions")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Brand Reel " + i + "\",\"category\":\"Brand Reel\",\"brandName\":\"Acme\",\"status\":\"DRAFT\"}"))
                    .andExpect(status().is2xxSuccessful());
        }
        mvc.perform(post("/api/influencer/promotions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Brand Reel 3\",\"category\":\"Brand Reel\",\"brandName\":\"Acme\",\"status\":\"DRAFT\"}"))
                .andExpect(status().isPaymentRequired());

        InfluencerPromotionRequest moviePromo = new InfluencerPromotionRequest();
        moviePromo.setRequestCode("MPR-" + suffix.toUpperCase());
        moviePromo.setCastingCompanyId(company.getId());
        moviePromo.setInfluencerId(actor.getId());
        moviePromo.setMovieTitle("Summer Blockbuster " + suffix);
        moviePromo.setDeliverables("Instagram Reel");
        moviePromo.setOfferType("FIXED_PAID");
        moviePromo.setOfferAmount(new BigDecimal("15000"));
        moviePromo.setStatus("REQUEST_SENT");
        moviePromo.setCreatedAt(LocalDateTime.now());
        moviePromo.setUpdatedAt(LocalDateTime.now());
        moviePromo = moviePromoReqRepo.save(moviePromo);

        mvc.perform(post("/api/professional/movie-promotions/" + moviePromo.getId() + "/respond")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isPaymentRequired());

        // 3. Portfolio video quota on FREE (5 videos): 5 succeed, 6th blocked (402)
        MockMultipartFile reel = new MockMultipartFile("file", "reel.mp4", "video/mp4", "VIDEO".getBytes(StandardCharsets.UTF_8));
        for (int i = 1; i <= 5; i++) {
            mvc.perform(multipart("/api/professional/videos")
                            .file(reel)
                            .session(session)
                            .param("title", "Reel " + i)
                            .param("category", "Showreel"))
                    .andExpect(status().isCreated());
        }
        mvc.perform(multipart("/api/professional/videos")
                        .file(reel)
                        .session(session)
                        .param("title", "Reel 6")
                        .param("category", "Showreel"))
                .andExpect(status().isPaymentRequired());

        // 4. Wishlist quota on FREE (10 saves): 10 succeed, 11th blocked (402)
        for (int i = 1; i <= 10; i++) {
            mvc.perform(post("/api/platform/wishlist")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"itemType\":\"CASTING_PROJECT\",\"targetId\":" + (9000L + i) + ",\"title\":\"Save " + i + "\"}"))
                    .andExpect(status().isOk());
        }
        mvc.perform(post("/api/platform/wishlist")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemType\":\"CASTING_PROJECT\",\"targetId\":9999,\"title\":\"Save 11\"}"))
                .andExpect(status().isPaymentRequired());

        // 5. Upgrade to PREMIUM (25 projects/mo, 10 promotions/mo, 20 videos, unlocked AI tools & filters)
        SubscriptionPlan premiumPlan = planRepo.findAll().stream()
                .filter(p -> p.getDashboardRole() == UserRole.ACTOR && "PREMIUM".equalsIgnoreCase(p.getTier()) && p.isActive())
                .findFirst().orElseThrow();
        String premPayRef = seedPaidPaymentRef(actor, new BigDecimal("234.82"));
        mvc.perform(post("/api/subscriptions/subscribe")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":" + premiumPlan.getId() + ",\"billingCycle\":\"MONTHLY\",\"paymentReference\":\"" + premPayRef + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value("PREMIUM"))
                .andExpect(jsonPath("$.projectApplicationsLimit").value(25))
                .andExpect(jsonPath("$.promotionsLimit").value(10));

        mvc.perform(get("/api/professional/plan-status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value("PREMIUM"))
                .andExpect(jsonPath("$.aiPracticeLimit").value(5))
                .andExpect(jsonPath("$.features.advancedFilters").value(true))
                .andExpect(jsonPath("$.features.aiPortfolioBuilder").value(true))
                .andExpect(jsonPath("$.supportSla", containsString("12h")));

        // Unlocked 6th project application & 3rd promotion & 6th video & 11th wishlist
        mvc.perform(post("/api/workflow/professional/apply")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + projectIds[5] + ",\"roleName\":\"Lead\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/influencer/promotions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Brand Reel 3\",\"category\":\"Brand Reel\",\"brandName\":\"Acme\",\"status\":\"DRAFT\"}"))
                .andExpect(status().is2xxSuccessful());

        mvc.perform(post("/api/professional/movie-promotions/" + moviePromo.getId() + "/respond")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mvc.perform(multipart("/api/professional/videos")
                        .file(reel)
                        .session(session)
                        .param("title", "Reel 6")
                        .param("category", "Showreel"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/platform/wishlist")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemType\":\"CASTING_PROJECT\",\"targetId\":9999,\"title\":\"Save 11\"}"))
                .andExpect(status().isOk());

        // 6. Upgrade to PRO (Unlimited projects & promotions, 50 videos, 20 AI sims, 2h VIP support)
        SubscriptionPlan proPlan = planRepo.findAll().stream()
                .filter(p -> p.getDashboardRole() == UserRole.ACTOR && "PRO".equalsIgnoreCase(p.getTier()) && p.isActive())
                .findFirst().orElseThrow();
        String proPayRef = seedPaidPaymentRef(actor, new BigDecimal("470.82"));
        mvc.perform(post("/api/subscriptions/subscribe")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":" + proPlan.getId() + ",\"billingCycle\":\"MONTHLY\",\"paymentReference\":\"" + proPayRef + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value("PRO"))
                .andExpect(jsonPath("$.projectApplicationsLimit").value(-1))
                .andExpect(jsonPath("$.promotionsLimit").value(-1));

        mvc.perform(get("/api/professional/plan-status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value("PRO"))
                .andExpect(jsonPath("$.features.prioritySupport").value(true))
                .andExpect(jsonPath("$.supportSla", containsString("2h VIP")));
    }

    @Test
    void myPaymentsExposesInvoiceIndicatorsAcrossAllSourcesAndDashboardMarkupIsServed() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String actorEmail = "pay-inv-" + suffix + "@example.org";
        UserAccount actor = new UserAccount("Riya Performer", actorEmail, "Secret123!", UserRole.ACTOR);
        actor.setVerificationStatus(VerificationStatus.APPROVED);
        actor.setEmailVerified(true);
        actor = userRepo.save(actor);

        UserAccount payer = new UserAccount("Client Studio", "client-" + suffix + "@example.org", "Secret123!", UserRole.CASTING);
        payer.setVerificationStatus(VerificationStatus.APPROVED);
        payer.setEmailVerified(true);
        payer = userRepo.save(payer);

        LocalDateTime now = LocalDateTime.now();

        PlatformPaymentRecord evPay = new PlatformPaymentRecord();
        evPay.setTransactionReference("TXN-EV-" + suffix.toUpperCase());
        evPay.setRelatedModule("EVENT_BOOKING");
        evPay.setRelatedRecordId(101L);
        evPay.setPayer(payer);
        evPay.setReceiver(actor);
        evPay.setTotalAmount(new BigDecimal("25000"));
        evPay.setAdvanceAmount(new BigDecimal("5000"));
        evPay.setPaidAmount(new BigDecimal("25000"));
        evPay.setPendingAmount(BigDecimal.ZERO);
        evPay.setPaymentMethod("UPI");
        evPay.setPaymentDate(LocalDate.now());
        evPay.setPaymentStatus("PAID");
        evPay.setDescription("Live Award Show Performance");
        evPay.setCreatedAt(now);
        evPay.setUpdatedAt(now);
        paymentRecordRepo.save(evPay);

        PlatformPaymentRecord brPay = new PlatformPaymentRecord();
        brPay.setTransactionReference("TXN-BR-" + suffix.toUpperCase());
        brPay.setRelatedModule("BRAND_COLLABORATION");
        brPay.setRelatedRecordId(202L);
        brPay.setPayer(payer);
        brPay.setReceiver(actor);
        brPay.setTotalAmount(new BigDecimal("40000"));
        brPay.setAdvanceAmount(new BigDecimal("10000"));
        brPay.setPaidAmount(new BigDecimal("10000"));
        brPay.setPendingAmount(new BigDecimal("30000"));
        brPay.setPaymentMethod("BANK_TRANSFER");
        brPay.setPaymentDate(LocalDate.now());
        brPay.setPaymentStatus("ADVANCE_PAID");
        brPay.setDescription("Brand Skincare Shoot Advance");
        brPay.setCreatedAt(now);
        brPay.setUpdatedAt(now);
        paymentRecordRepo.save(brPay);

        PlatformPaymentRecord mvPay = new PlatformPaymentRecord();
        mvPay.setTransactionReference("TXN-MV-" + suffix.toUpperCase());
        mvPay.setRelatedModule("CASTING_CONTRACT");
        mvPay.setRelatedRecordId(303L);
        mvPay.setPayer(payer);
        mvPay.setReceiver(actor);
        mvPay.setTotalAmount(new BigDecimal("60000"));
        mvPay.setAdvanceAmount(BigDecimal.ZERO);
        mvPay.setPaidAmount(BigDecimal.ZERO);
        mvPay.setPendingAmount(new BigDecimal("60000"));
        mvPay.setPaymentMethod("MANUAL_RECORD");
        mvPay.setPaymentDate(LocalDate.now());
        mvPay.setPaymentStatus("PENDING");
        mvPay.setDescription("Feature Film Shooting Milestone");
        mvPay.setCreatedAt(now);
        mvPay.setUpdatedAt(now);
        paymentRecordRepo.save(mvPay);

        PlatformPaymentRecord mvPaidPay = new PlatformPaymentRecord();
        mvPaidPay.setTransactionReference("TXN-MV-PAID-" + suffix.toUpperCase());
        mvPaidPay.setRelatedModule("CASTING_CONTRACT");
        mvPaidPay.setRelatedRecordId(304L);
        mvPaidPay.setPayer(payer);
        mvPaidPay.setReceiver(actor);
        mvPaidPay.setTotalAmount(new BigDecimal("15000"));
        mvPaidPay.setAdvanceAmount(new BigDecimal("15000"));
        mvPaidPay.setPaidAmount(new BigDecimal("15000"));
        mvPaidPay.setPendingAmount(BigDecimal.ZERO);
        mvPaidPay.setPaymentMethod("UPI");
        mvPaidPay.setPaymentDate(LocalDate.now());
        mvPaidPay.setPaymentStatus("PAID");
        mvPaidPay.setDescription("Feature Film Signing Advance");
        mvPaidPay.setCreatedAt(now);
        mvPaidPay.setUpdatedAt(now);
        paymentRecordRepo.save(mvPaidPay);

        MockHttpSession session = loginActor(actorEmail, "Secret123!");

        mvc.perform(get("/api/professional/payments").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.invoicesReadyCount", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.summary.bySource.EVENTS.invoicesCount", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.summary.bySource.BRANDS.invoicesCount", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.summary.bySource.MOVIES.invoicesCount", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.payments[*].invoiceNumber", hasItem(containsString("TXN-EV-"))))
                .andExpect(jsonPath("$.payments[*].invoiceType", hasItems("TAX_INVOICE", "PROFORMA")))
                .andExpect(jsonPath("$.payments[*].invoiceLabel", hasItems("Tax Invoice Ready", "Proforma / Pending")))
                .andExpect(jsonPath("$.payments[*].invoiceAvailable", hasItems(true, false)));

        // Ensure Unified Professional + Users Dashboard UI markup & scripts preserve compatibility and render new modules
        mvc.perform(get("/dashboards/actors.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/dashboards/unified.html")));

        mvc.perform(get("/dashboards/unified.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/users-dashboard.css")))
                .andExpect(content().string(not(containsString("actors-special.css"))))
                .andExpect(content().string(containsString("id=\"apps-command-deck\"")))
                .andExpect(content().string(containsString("id=\"apps-funnel-strip\"")))
                .andExpect(content().string(containsString("id=\"apps-scope-tabs\"")))
                .andExpect(content().string(containsString("id=\"apps-advanced-stage\"")))
                .andExpect(content().string(containsString("data-apps-view=\"board\"")))
                .andExpect(content().string(containsString("data-apps-view=\"table\"")))
                .andExpect(content().string(containsString("id=\"apps-export-csv\"")))
                .andExpect(content().string(containsString("id=\"brand-applications-list\"")))
                .andExpect(content().string(containsString("id=\"ew-app-detail-modal\"")))
                .andExpect(content().string(containsString("id=\"my-payments-invoice-banner\"")))
                .andExpect(content().string(containsString("id=\"my-payments-invoices-only\"")))
                .andExpect(content().string(containsString("id=\"ew-pay-detail-see-btn\"")))
                .andExpect(content().string(containsString("id=\"avail-calendar-grid\"")))
                .andExpect(content().string(containsString("id=\"avail-day-inspector\"")))
                .andExpect(content().string(containsString("ew-cal-legend-pill is-available")))
                .andExpect(content().string(containsString("ew-cal-legend-pill is-booked")))
                .andExpect(content().string(containsString("ew-cal-legend-pill is-blocked")))
                .andExpect(content().string(not(containsString("id=\"avail-dates-list\""))))
                .andExpect(content().string(not(containsString("id=\"blocked-dates-list\""))))
                .andExpect(content().string(containsString("id=\"pro-role-offers-panel\"")))
                .andExpect(content().string(containsString("id=\"pro-live-events-panel\"")))
                .andExpect(content().string(containsString("id=\"career-plan-tools\"")))
                .andExpect(content().string(containsString("id=\"career-pro-workspace\"")))
                .andExpect(content().string(containsString("Executive Industry Resume")))
                .andExpect(content().string(containsString("/images/ew-logo.png")))
                .andExpect(content().string(containsString("/js/ew-logo-lightbox.js")))
                .andExpect(content().string(containsString("data-view=\"support\"")))
                .andExpect(content().string(not(containsString("data-view=\"comms\""))))
                .andExpect(content().string(not(containsString("pro-comms-root"))))
                .andExpect(content().string(containsString("professional-brands-bridge.js")));

        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/WEB-INF/jsp/index.jsp"));

        assertTrue(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/webapp/WEB-INF/jsp/index.jsp"))
                .contains("/js/ew-logo-lightbox.js"));
        assertTrue(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/webapp/WEB-INF/jsp/includes/navbar.jsp"))
                .contains("/images/ew-logo.png"));
        assertTrue(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/webapp/WEB-INF/jsp/includes/footer-modals.jsp"))
                .contains("/images/ew-logo.png"));

        mvc.perform(get("/dashboards/users.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/ew-logo.png")))
                .andExpect(content().string(containsString("/js/ew-logo-lightbox.js")))
                .andExpect(content().string(containsString("data-role=\"USER\"")))
                .andExpect(content().string(containsString("id=\"user-support-root\"")));

        mvc.perform(get("/dashboards/unified.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/ew-logo.png")))
                .andExpect(content().string(containsString("/js/ew-logo-lightbox.js")))
                .andExpect(content().string(containsString("data-view=\"support\"")))
                .andExpect(content().string(containsString("id=\"user-support-root\"")))
                .andExpect(content().string(not(containsString("data-view=\"comms\""))))
                .andExpect(content().string(not(containsString("user-comms-subtabs"))));

        mvc.perform(get("/unified-login.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/ew-logo.png")))
                .andExpect(content().string(containsString("/js/ew-logo-lightbox.js")))
                .andExpect(content().string(containsString("Sign In to Professional Dashboard")));

        mvc.perform(get("/actors-login.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/ew-logo.png")))
                .andExpect(content().string(containsString("/js/ew-logo-lightbox.js")));

        mvc.perform(get("/images/ew-logo.png"))
                .andExpect(status().isOk());

        mvc.perform(get("/js/ew-logo-lightbox.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ew-logo-lightbox-overlay")))
                .andExpect(content().string(containsString("ewOpenLogoLightbox")))
                .andExpect(content().string(not(containsString("Download PNG"))))
                .andExpect(content().string(not(containsString("ew-lb-download-link"))))
                .andExpect(content().string(not(containsString("data-ew-lb-close"))));
    }
}
