package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.FundraisingComplianceService;
import com.example.demo.service.RazorpayGatewayClient;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@TestPropertySource(properties = {
        "razorpay.key.id=rzp_test_RILD5bEKRjyn3h",
        "razorpay.key.secret=Ltg6uo9vI8TiFMVfj2cGm4I8",
        "razorpay.webhook.secret=whsec_test_rzp_unit"
})
@Transactional
class RazorpayIntegrationTest {

    private static final String TEST_SECRET = "Ltg6uo9vI8TiFMVfj2cGm4I8";
    private static final String WEBHOOK_SECRET = "whsec_test_rzp_unit";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private UserSubscriptionRepository userSubscriptionRepository;

    @Autowired
    private RazorpayPaymentTransactionRepository razorpayTxRepository;

    @Autowired
    private CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private CastingProjectRepository castingProjectRepository;

    @Autowired
    private CastingPitchProfileRepository castingPitchProfileRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private in.sp.main.repository.ProductionExpenseRepository productionExpenseRepository;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private InvestorProfileRepository investorProfileRepository;

    @Autowired
    private ProductionHouseRepository productionHouseRepository;

    @Autowired
    private ProductionProjectRepository productionProjectRepository;

    @MockitoBean
    private RazorpayGatewayClient razorpayGatewayClient;

    private static String hmacHex(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void razorpayCreateOrderVerifyHmacRejectInvalidAndFulfillAcrossModules() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Config endpoint exposes keyId only and never keySecret
        mockMvc.perform(get("/api/payments/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.keyId").value("rzp_test_RILD5bEKRjyn3h"))
                .andExpect(jsonPath("$.keySecret").doesNotExist());

        // 2. Unauthenticated order creation is rejected
        mockMvc.perform(post("/api/payments/create-order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":199,\"currency\":\"INR\"}"))
                .andExpect(status().isUnauthorized());

        // Stub Razorpay Orders API response
        when(razorpayGatewayClient.createOrder(anyString(), anyString(), anyLong(), anyString(), anyString(), anyMap()))
                .thenAnswer(inv -> new RazorpayGatewayClient.RazorpayOrderResult(
                        "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14),
                        inv.getArgument(2),
                        inv.getArgument(3),
                        inv.getArgument(4),
                        "created"
                ));

        // 3. Authenticate Actor & verify direct paid subscription bypass is blocked (402 PAYMENT_REQUIRED)
        UserAccount actor = new UserAccount("Riya Sharma " + suffix, "actor-rzp-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        actor.setPhone("+91 9811100001");
        actor.setVerificationStatus(VerificationStatus.APPROVED);
        actor = userAccountRepository.save(actor);

        MvcResult actorLogin = mockMvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + actor.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession actorSession = (MockHttpSession) actorLogin.getRequest().getSession(false);

        List<SubscriptionPlan> actorPlans = subscriptionPlanRepository
                .findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(UserRole.ACTOR);
        SubscriptionPlan paidPlan = actorPlans.stream()
                .filter(p -> p.getMonthlyPrice() != null && p.getMonthlyPrice().compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(post("/api/subscriptions/subscribe")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":" + paidPlan.getId() + ",\"billingCycle\":\"MONTHLY\"}"))
                .andExpect(status().isPaymentRequired());

        // 4. Create Razorpay order -> reject invalid signature -> accept valid HMAC-SHA256 signature & activate subscription
        MvcResult orderRes = mockMvc.perform(post("/api/payments/create-order")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"receipt\":\"sub_test_" + suffix + "\",\"metadata\":{\"moduleType\":\"SUBSCRIPTION\",\"planId\":" + paidPlan.getId() + ",\"billingCycle\":\"MONTHLY\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.keyId").value("rzp_test_RILD5bEKRjyn3h"))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.prefill.email").value(actor.getEmail()))
                .andReturn();
        JsonNode orderJson = objectMapper.readTree(orderRes.getResponse().getContentAsString());
        String orderId = orderJson.get("orderId").asString();
        long expectedPaise = paidPlan.getMonthlyPrice()
                .add(paidPlan.getMonthlyPrice().multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP))
                .multiply(BigDecimal.valueOf(100))
                .longValue();
        assertEquals(expectedPaise, orderJson.get("amount").asLong());

        // Invalid signature must fail with 400 and NOT activate subscription
        mockMvc.perform(post("/api/payments/verify")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + orderId + "\",\"razorpay_payment_id\":\"pay_fake_123\",\"razorpay_signature\":\"tampered_sig\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.verified").value(false))
                .andExpect(jsonPath("$.status").value("SIGNATURE_MISMATCH"));

        assertTrue(userSubscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(actor, "ACTIVE").isEmpty());

        // Valid signature must succeed and activate subscription
        String paymentId = "pay_valid_" + suffix;
        String validSig = hmacHex(orderId + "|" + paymentId, TEST_SECRET);
        mockMvc.perform(post("/api/payments/verify")
                        .session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + orderId + "\",\"razorpay_payment_id\":\"" + paymentId + "\",\"razorpay_signature\":\"" + validSig + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paymentId").value(paymentId));

        UserSubscription activeSub = userSubscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(actor, "ACTIVE").orElseThrow();
        assertEquals(paidPlan.getId(), activeSub.getPlan().getId());
        assertEquals(paymentId, activeSub.getPaymentReference());

        // 5. Casting Company pass purchase via Razorpay unlocks dashboard & entitlements
        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Studio Exec " + suffix);
        studio.setCompanyName("Narmada Films " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/test.png");
        studio.setCompanyEmail("cast-rzp-" + suffix + "@example.org");
        studio.setContactNumber("+91 9822200001");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Bandra");
        studio.setCity("Mumbai");
        studio.setState("Maharashtra");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature film casting");
        studio.setAccountStatus("Approved");
        studio.setSubscriptionActive(false);
        studio = castingCompanyRepository.save(studio);

        MvcResult castLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + studio.getCompanyEmail() + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession castSession = (MockHttpSession) castLogin.getRequest().getSession(false);

        MvcResult passOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":3538.82,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"CASTING_PASS\",\"passCode\":\"PASS_1_CONTACT\",\"durationMonths\":3}}"))
                .andExpect(status().isCreated())
                .andReturn();
        String passOrderId = objectMapper.readTree(passOrder.getResponse().getContentAsString()).get("orderId").asString();
        String passPayId = "pay_cast_" + suffix;
        String passSig = hmacHex(passOrderId + "|" + passPayId, TEST_SECRET);

        mockMvc.perform(post("/api/payments/verify")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + passOrderId + "\",\"razorpay_payment_id\":\"" + passPayId + "\",\"razorpay_signature\":\"" + passSig + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        CastingCompany updatedStudio = castingCompanyRepository.findById(studio.getId()).orElseThrow();
        assertTrue(updatedStudio.isSubscriptionActive());
        assertEquals("PASS_1_CONTACT", updatedStudio.getActivePassCode());

        // 6. Investor commitment via Razorpay updates CastingProject.amountRaised
        UserAccount investor = new UserAccount("Angel Backer " + suffix, "inv-rzp-" + suffix + "@example.org", "Secret123!", UserRole.INVESTOR);
        investor.setVerificationStatus(VerificationStatus.APPROVED);
        investor = userAccountRepository.save(investor);

        MvcResult invLogin = mockMvc.perform(post("/api/auth/investors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + investor.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession invSession = (MockHttpSession) invLogin.getRequest().getSession(false);

        InvestorProfile invProfile = investorProfileRepository.findByUserAccountId(investor.getId()).orElseThrow();
        invProfile.setSubscriptionTier("PRO");
        invProfile.setPlanExpiryDate(LocalDateTime.now().plusDays(30));
        investorProfileRepository.save(invProfile);

        CastingProject proj = new CastingProject();
        proj.setCompanyId(updatedStudio.getId());
        proj.setProjectTitle("Malabar Horizon " + suffix);
        proj.setProjectType("Feature Film");
        proj.setProductionHouseName(updatedStudio.getCompanyName());
        proj.setCastingCompanyName(updatedStudio.getCompanyName());
        proj.setProjectDetails("Open for verified capital escrow.");
        proj.setProjectLanguage("Hindi");
        proj.setProjectStage("Pre-production");
        proj.setTargetCategory("Actor");
        proj.setPostedDate(LocalDate.now());
        proj.setOpenForInvestment(true);
        proj.setFundraisingApprovalStatus("APPROVED");
        proj.setFundingGoal(new BigDecimal("1000000"));
        proj = castingProjectRepository.save(proj);

        UserAccount phUser = new UserAccount("PH Producer " + suffix, "ph-rzp-" + suffix + "@example.org", passwordService.hash("Secret123!"), UserRole.PRODUCTION_HOUSE);
        phUser.setVerificationStatus(VerificationStatus.APPROVED);
        phUser.setOrganizationName("Malabar Production House " + suffix);
        phUser = userAccountRepository.save(phUser);

        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(phUser);
        ph.setCompanyName("Malabar Production House " + suffix);
        ph.setCompanyType("Private Limited");
        ph.setYearEstablished(2020);
        ph.setRegisteredOfficeAddress("Andheri West");
        ph.setCity("Mumbai");
        ph.setState("Maharashtra");
        ph.setOfficialEmail(phUser.getEmail());
        ph.setPhoneNumber("+91 9820000111");
        ph.setWhatsappNumber("+91 9820000111");
        ph.setContactPersonName(phUser.getFullName());
        ph.setContactPersonDesignation("Producer");
        ph.setContactPersonMobile("+91 9820000111");
        ph.setContactPersonEmail(phUser.getEmail());
        ph.setVerificationStatus("APPROVED");
        ph.setVerifiedBadge(true);
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph = productionHouseRepository.save(ph);

        ProductionProject prodProj = new ProductionProject();
        prodProj.setProductionHouse(ph);
        prodProj.setProjectTitle("Malabar Horizon " + suffix);
        prodProj.setProjectType("Feature Film");
        prodProj.setProjectDetails("Open for verified capital escrow.");
        prodProj.setProjectLanguage("Hindi");
        prodProj.setProductionStage("Pre-production");
        prodProj.setOpenForInvestment(true);
        prodProj.setFundraisingApprovalStatus("APPROVED");
        prodProj.setFundingGoal(new BigDecimal("1000000"));
        prodProj = productionProjectRepository.save(prodProj);

        CastingPitchProfile pitchProfile = new CastingPitchProfile();
        pitchProfile.setCastingCompanyId(updatedStudio.getId());
        pitchProfile.setProductionHouseId(ph.getId());
        pitchProfile.setProjectId(prodProj.getId());
        pitchProfile.setFinancialYear(FundraisingComplianceService.currentFinancialYear());
        pitchProfile.setIncorporationCertificateUrl("https://docs.example.org/incorp-" + suffix + ".pdf");
        pitchProfile.setRegisteredValuerReportUrl("https://docs.example.org/valuer-" + suffix + ".pdf");
        pitchProfile.setBoardResolutionUrl("https://docs.example.org/board-" + suffix + ".pdf");
        pitchProfile.setAdminApprovalStatus("APPROVED");
        pitchProfile.setCreatedAt(LocalDateTime.now());
        pitchProfile.setUpdatedAt(LocalDateTime.now());
        castingPitchProfileRepository.save(pitchProfile);

        MvcResult invOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":25000,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"INVESTOR_COMMITMENT\",\"projectId\":" + prodProj.getId() + ",\"notes\":\"Tranche 1\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(2500000L))
                .andReturn();
        String invOrderId = objectMapper.readTree(invOrder.getResponse().getContentAsString()).get("orderId").asString();
        String invPayId = "pay_inv_" + suffix;
        String invSig = hmacHex(invOrderId + "|" + invPayId, TEST_SECRET);

        mockMvc.perform(post("/api/payments/verify")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + invOrderId + "\",\"razorpay_payment_id\":\"" + invPayId + "\",\"razorpay_signature\":\"" + invSig + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        ProductionProject fundedProj = productionProjectRepository.findById(prodProj.getId()).orElseThrow();
        assertEquals(0, fundedProj.getAlreadyRaisedAmount().compareTo(new BigDecimal("25000")));

        // 6b. Casting Company actor/production expense payment via Razorpay (CASTING_EXPENSE)
        MvcResult expCreate = mockMvc.perform(post("/api/dashboard/ops/expenses")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Artist Fee - Sam\",\"category\":\"ARTIST_FEE\",\"amountInr\":25000,\"paymentMethod\":\"RAZORPAY\",\"paymentStatus\":\"PENDING\",\"projectId\":" + proj.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andReturn();
        Long expenseId = objectMapper.readTree(expCreate.getResponse().getContentAsString()).get("id").asLong();

        MvcResult expOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"receipt\":\"cast_exp_" + expenseId + "\",\"metadata\":{\"moduleType\":\"CASTING_EXPENSE\",\"expenseId\":" + expenseId + "}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(2500000L))
                .andExpect(jsonPath("$.referenceId").doesNotExist())
                .andReturn();
        String expOrderId = objectMapper.readTree(expOrder.getResponse().getContentAsString()).get("orderId").asString();
        String expPayId = "pay_exp_" + suffix;
        mockMvc.perform(post("/api/payments/verify")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + expOrderId + "\",\"razorpay_payment_id\":\"" + expPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(expOrderId + "|" + expPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.paymentStatus").value("PAID"));

        in.sp.main.entity.ProductionExpense paidExp = productionExpenseRepository.findById(expenseId).orElseThrow();
        assertEquals("PAID", paidExp.getPaymentStatus());
        assertEquals("RAZORPAY", paidExp.getPaymentMethod());

        // 7. Audience paid Event Pass requires Razorpay verification (402 if bypassed) & confirms via /verify
        UserAccount org = new UserAccount("Org Host " + suffix, "org-rzp-" + suffix + "@example.org", "Secret123!", UserRole.EVENT_MANAGEMENT);
        org.setVerificationStatus(VerificationStatus.APPROVED);
        org = userAccountRepository.save(org);

        Event paidEvent = new Event();
        paidEvent.setOrganizer(org);
        paidEvent.setEventName("Premiere Night " + suffix);
        paidEvent.setEventType("Premiere");
        paidEvent.setCity("Mumbai");
        paidEvent.setEventDate(LocalDate.now().plusDays(10));
        paidEvent.setStatus("PUBLISHED");
        paidEvent.setPassesPublished(true);
        paidEvent.setPassPrice(new BigDecimal("499.00"));
        paidEvent.setBudget(new BigDecimal("499.00"));
        paidEvent.setCreatedAt(LocalDateTime.now());
        paidEvent = eventRepository.save(paidEvent);

        UserAccount audience = new UserAccount("Audience Fan " + suffix, "aud-rzp-" + suffix + "@example.org", "Secret123!", UserRole.USER);
        audience.setVerificationStatus(VerificationStatus.APPROVED);
        audience = userAccountRepository.save(audience);

        SubscriptionPlan stdUserPlan = subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.USER, "STANDARD")
                .orElseThrow();
        UserSubscription stdSub = new UserSubscription();
        stdSub.setUser(audience);
        stdSub.setPlan(stdUserPlan);
        stdSub.setBillingCycle("MONTHLY");
        stdSub.setStatus("ACTIVE");
        stdSub.setStartDate(LocalDate.now());
        stdSub.setEndDate(LocalDate.now().plusDays(30));
        stdSub.setAmountPaid(new BigDecimal("99.00"));
        stdSub.setTaxAmount(BigDecimal.ZERO);
        stdSub.setTotalPaid(new BigDecimal("99.00"));
        stdSub.setPaymentReference("TEST_STD_" + suffix);
        stdSub.setInvoiceNumber("SUB-TEST-" + suffix);
        stdSub.setCreatedAt(LocalDateTime.now());
        userSubscriptionRepository.save(stdSub);

        MvcResult audLogin = mockMvc.perform(post("/api/auth/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + audience.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession audSession = (MockHttpSession) audLogin.getRequest().getSession(false);

        mockMvc.perform(post("/api/users/dashboard/bookings")
                        .session(audSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + paidEvent.getId() + ",\"title\":\"Premiere Pass\",\"amount\":499}"))
                .andExpect(status().isPaymentRequired());

        MvcResult evtOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(audSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":499,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"EVENT_PASS\",\"targetId\":" + paidEvent.getId() + ",\"title\":\"Premiere Night " + suffix + "\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(49900L))
                .andReturn();
        String evtOrderId = objectMapper.readTree(evtOrder.getResponse().getContentAsString()).get("orderId").asString();
        String evtPayId = "pay_evt_" + suffix;
        String evtSig = hmacHex(evtOrderId + "|" + evtPayId, TEST_SECRET);

        mockMvc.perform(post("/api/payments/verify")
                        .session(audSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + evtOrderId + "\",\"razorpay_payment_id\":\"" + evtPayId + "\",\"razorpay_signature\":\"" + evtSig + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.ticketCode").exists());

        // Webhook HMAC-SHA256 verification test
        String webhookBody = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_wh_" + suffix + "\",\"order_id\":\"" + orderId + "\"}}}}";
        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "invalid_wh_sig")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", hmacHex(webhookBody, WEBHOOK_SECRET))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.received").value(true));

        assertTrue(razorpayTxRepository.findByRazorpayOrderId(orderId).isPresent());

        // 8. Brand Promotion Subscription (BRAND_SUBSCRIPTION) & Brand Invoice (BRAND_INVOICE) via Razorpay
        UserAccount brandUser = new UserAccount("Brand Admin " + suffix, "brand-rzp-" + suffix + "@example.org", "Secret123!", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userAccountRepository.save(brandUser);

        MvcResult brandSignIn = mockMvc.perform(post("/api/v1/brand/auth/sign-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + brandUser.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession brandSession = (MockHttpSession) brandSignIn.getRequest().getSession(false);
        Long brandId = objectMapper.readTree(brandSignIn.getResponse().getContentAsString()).get("brandId").asLong();

        // Direct unpaid paid-plan switch is blocked (402 Payment Required)
        mockMvc.perform(put("/api/v1/brand/" + brandId + "/subscription")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planType\":\"BRAND_GROWTH\",\"billingCycle\":\"MONTHLY\"}"))
                .andExpect(status().isPaymentRequired());

        // Authoritative BRAND_SUBSCRIPTION order (4999 + 18% GST = 5898.82)
        MvcResult brandSubOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"BRAND_SUBSCRIPTION\",\"brandId\":" + brandId + ",\"planType\":\"BRAND_GROWTH\",\"billingCycle\":\"MONTHLY\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(5898.82))
                .andReturn();
        String bSubOrderId = objectMapper.readTree(brandSubOrder.getResponse().getContentAsString()).get("orderId").asString();
        String bSubPayId = "pay_bsub_" + suffix;
        mockMvc.perform(post("/api/payments/verify")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + bSubOrderId + "\",\"razorpay_payment_id\":\"" + bSubPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(bSubOrderId + "|" + bSubPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.subscriptionTier").value("BRAND_GROWTH"))
                .andExpect(jsonPath("$.fulfillmentResult.subscriptionSelected").value(true));

        // Brand Invoice settlement via Razorpay (10000 + 1800 GST - 1000 TDS = 10800)
        MvcResult invCreate = mockMvc.perform(post("/api/v1/brand/" + brandId + "/invoices")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subtotal\":10000}"))
                .andExpect(status().isOk())
                .andReturn();
        Long invoiceId = objectMapper.readTree(invCreate.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/v1/brand/" + brandId + "/invoices/" + invoiceId + "/paid")
                        .session(brandSession))
                .andExpect(status().isPaymentRequired());

        MvcResult bInvOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"BRAND_INVOICE\",\"brandId\":" + brandId + ",\"invoiceId\":" + invoiceId + "}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInr").value(10800.0))
                .andReturn();
        String bInvOrderId = objectMapper.readTree(bInvOrder.getResponse().getContentAsString()).get("orderId").asString();
        String bInvPayId = "pay_binv_" + suffix;
        mockMvc.perform(post("/api/payments/verify")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + bInvOrderId + "\",\"razorpay_payment_id\":\"" + bInvPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(bInvOrderId + "|" + bInvPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.status").value("PAID"));
    }

    @Test
    void professionalUpgradesSubscriptionBlocksCrossRoleOrdersAndBooksPublishedEventPasses() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        when(razorpayGatewayClient.createOrder(anyString(), anyString(), anyLong(), anyString(), anyString(), anyMap()))
                .thenAnswer(inv -> new RazorpayGatewayClient.RazorpayOrderResult(
                        "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14),
                        inv.getArgument(2),
                        inv.getArgument(3),
                        inv.getArgument(4),
                        "created"
                ));

        // 1. Event Organizer creates an event and publishes paid passes
        UserAccount organizer = new UserAccount("Org Owner " + suffix, "org-ep-" + suffix + "@example.org", "Secret123!", UserRole.EVENT_MANAGEMENT);
        organizer.setOrganizationName("Starlight Events " + suffix);
        organizer.setVerificationStatus(VerificationStatus.APPROVED);
        organizer.setEmailVerified(true);
        organizer = userAccountRepository.save(organizer);

        MvcResult orgLogin = mockMvc.perform(post("/api/auth/events/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + organizer.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession orgSession = (MockHttpSession) orgLogin.getRequest().getSession(false);

        MvcResult createEv = mockMvc.perform(post("/api/events")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventName\":\"Film Premiere " + suffix + "\",\"eventType\":\"Movie Pre-Release\",\"city\":\"Hyderabad\",\"eventDate\":\"" + LocalDate.now().plusDays(10) + "\",\"expectedGuests\":120,\"budget\":50000,\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long eventId = objectMapper.readTree(createEv.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/events/" + eventId + "/passes/publish")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\":true,\"passPrice\":500,\"totalQuantity\":50,\"mapLink\":\"17.3850,78.4867\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passesPublished").value(true));

        // 2. Organizer session trying to buy ACTOR plan or EVENT_PASS fails BEFORE Razorpay order creation
        SubscriptionPlan proPremium = subscriptionPlanRepository
                .findByDashboardRoleAndTier(UserRole.ACTOR, "PREMIUM")
                .orElseThrow();

        mockMvc.perform(post("/api/payments/create-order")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":234.82,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"SUBSCRIPTION\",\"planId\":" + proPremium.getId() + ",\"billingCycle\":\"MONTHLY\"}}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/payments/create-order")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":500,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"EVENT_PASS\",\"targetId\":" + eventId + ",\"guestCount\":1}}"))
                .andExpect(status().isForbidden());

        verify(razorpayGatewayClient, never())
                .createOrder(anyString(), anyString(), anyLong(), anyString(), anyString(), anyMap());

        // 3. Professional (ACTOR) logs in on FREE plan -> sees event but locked from booking
        UserAccount pro = new UserAccount("Pro Talent " + suffix, "pro-ep-" + suffix + "@example.org", "Secret123!", UserRole.ACTOR);
        pro.setVerificationStatus(VerificationStatus.APPROVED);
        pro.setEmailVerified(true);
        pro = userAccountRepository.save(pro);

        MvcResult proLogin = mockMvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + pro.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession proSession = (MockHttpSession) proLogin.getRequest().getSession(false);

        mockMvc.perform(get("/api/users/dashboard/overview").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventPassLimit").value(0))
                .andExpect(jsonPath("$.eventPriorityLevel").value("LOCKED"))
                .andExpect(jsonPath("$.events[?(@.id==" + eventId + ")].title").value(org.hamcrest.Matchers.hasItem("Film Premiere " + suffix)));

        mockMvc.perform(post("/api/payments/create-order")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":500,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"EVENT_PASS\",\"targetId\":" + eventId + ",\"guestCount\":1}}"))
                .andExpect(status().isForbidden());

        // 4. Professional upgrades via Razorpay SUBSCRIPTION -> unlocks Event Passes -> books 2 paid passes
        MvcResult subOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":234.82,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"SUBSCRIPTION\",\"planId\":" + proPremium.getId() + ",\"billingCycle\":\"QUARTERLY\"}}"))
                .andExpect(status().isCreated())
                .andReturn();
        String subOrderId = objectMapper.readTree(subOrder.getResponse().getContentAsString()).get("orderId").asString();
        String subPayId = "pay_prosub_" + suffix;
        mockMvc.perform(post("/api/payments/verify")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + subOrderId + "\",\"razorpay_payment_id\":\"" + subPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(subOrderId + "|" + subPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.tier").value("PREMIUM"));

        mockMvc.perform(get("/api/users/dashboard/overview").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventPassLimit").value(10))
                .andExpect(jsonPath("$.eventPriorityLevel").value("EARLY_ACCESS"))
                .andExpect(jsonPath("$.events[?(@.id==" + eventId + ")].canBookWithPlan").value(org.hamcrest.Matchers.hasItem(true)));

        MvcResult passOrder = mockMvc.perform(post("/api/payments/create-order")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1000,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"EVENT_PASS\",\"targetId\":" + eventId + ",\"title\":\"Film Premiere " + suffix + "\",\"guestCount\":2,\"notes\":\"Guests: 2 | Attendee: Pro Talent\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(100000L))
                .andReturn();
        String passOrderId = objectMapper.readTree(passOrder.getResponse().getContentAsString()).get("orderId").asString();
        String passPayId = "pay_propass_" + suffix;
        mockMvc.perform(post("/api/payments/verify")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + passOrderId + "\",\"razorpay_payment_id\":\"" + passPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(passOrderId + "|" + passPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.fulfillmentResult.priorityLevel").value("EARLY_ACCESS"))
                .andExpect(jsonPath("$.fulfillmentResult.ticketCode").exists());

        mockMvc.perform(get("/api/events/" + eventId).session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passesSold").value(2));

        // 5. Coexisting Organizer + Actor tabs in one shared HttpSession still resolve separately via X-EW-Portal-Role
        mockMvc.perform(post("/api/auth/events/login")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + organizer.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk());

        MvcResult sharedActorPass = mockMvc.perform(post("/api/payments/create-order")
                        .session(proSession)
                        .header("X-EW-Portal-Role", "ACTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":500,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"EVENT_PASS\",\"targetId\":" + eventId + ",\"title\":\"Film Premiere " + suffix + "\",\"guestCount\":1,\"notes\":\"Guests: 1 | Attendee: Pro Shared Tab\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.prefill.email").value(pro.getEmail()))
                .andReturn();
        assertNotNull(objectMapper.readTree(sharedActorPass.getResponse().getContentAsString()).get("orderId").asString());
    }
}
