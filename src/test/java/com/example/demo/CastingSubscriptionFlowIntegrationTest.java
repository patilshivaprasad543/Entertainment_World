package com.example.demo;

import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.service.RazorpayGatewayClient;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.SubscriptionPaymentRepository;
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
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@TestPropertySource(properties = {
        "razorpay.key.id=rzp_test_RILD5bEKRjyn3h",
        "razorpay.key.secret=Ltg6uo9vI8TiFMVfj2cGm4I8",
        "razorpay.webhook.secret=whsec_test_rzp_unit"
})
@Transactional
class CastingSubscriptionFlowIntegrationTest {

    private static final String TEST_SECRET = "Ltg6uo9vI8TiFMVfj2cGm4I8";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private UserSubscriptionRepository userSubscriptionRepository;

    @Autowired
    private SubscriptionPaymentRepository subscriptionPaymentRepository;

    @Autowired
    private PasswordService passwordService;

    @MockitoBean
    private RazorpayGatewayClient razorpayGatewayClient;

    private static String hmacHex(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void multiPortalSessionSupportsCastingPassAndSyncsUserSubscription() throws Exception {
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

        // Seed approved Casting User + CastingCompany (initially no pass)
        UserAccount castUser = new UserAccount("Cast Owner " + suffix, "cast-multi-" + suffix + "@example.org", "Secret123!", UserRole.CASTING);
        castUser.setOrganizationName("Lotus Casting " + suffix);
        castUser.setPhone("+91 9811100111");
        castUser.setVerificationStatus(VerificationStatus.APPROVED);
        castUser = userAccountRepository.save(castUser);

        CastingCompany company = new CastingCompany();
        company.setRepresentativeName(castUser.getFullName());
        company.setCompanyName("Lotus Casting " + suffix);
        company.setCompanyLogoPath("");
        company.setCompanyEmail(castUser.getEmail());
        company.setContactNumber("+91 9811100111");
        company.setPasswordHash(passwordService.hash("Secret123!"));
        company.setCompanyAddress("Mumbai");
        company.setCity("Mumbai");
        company.setState("Maharashtra");
        company.setCountry("India");
        company.setCompanyDescription("Casting studio");
        company.setAccountStatus("Approved");
        company.setAccountSuspension("Active");
        company.setVerifiedBadge(true);
        company.setSubscriptionActive(false);
        company = castingCompanyRepository.save(company);

        // Also seed an approved Vendor User in the exact same browser session
        UserAccount vendorUser = new UserAccount("Vendor Tab " + suffix, "vendor-multi-" + suffix + "@example.org", "Secret123!", UserRole.VENDOR);
        vendorUser.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(vendorUser);

        MvcResult castLogin = mockMvc.perform(post("/api/auth/casting/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + castUser.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession sharedSession = (MockHttpSession) castLogin.getRequest().getSession(false);

        // Simulate user logging into Vendor portal in another tab of the same browser
        mockMvc.perform(post("/api/auth/vendors/login")
                        .session(sharedSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + vendorUser.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk());

        // /api/subscription/passes works with X-EW-Portal-Role: CASTING even after Vendor login
        mockMvc.perform(get("/api/subscription/passes")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "CASTING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.companyEmail").value(castUser.getEmail()))
                .andExpect(jsonPath("$.passes[0].passCode").value("PASS_1_CONTACT"));

        // Razorpay CASTING_PASS order & verify still resolves Casting Company rather than Vendor
        MvcResult orderRes = mockMvc.perform(post("/api/payments/create-order")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "CASTING")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"CASTING_PASS\",\"passCode\":\"PASS_3_SUBSCRIPTION\",\"durationMonths\":3}}"))
                .andExpect(status().isCreated())
                .andReturn();
        String orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString()).get("orderId").asString();
        String payId = "pay_cast_multi_" + suffix;
        String sig = hmacHex(orderId + "|" + payId, TEST_SECRET);

        mockMvc.perform(post("/api/payments/verify")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "CASTING")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + orderId + "\",\"razorpay_payment_id\":\"" + payId + "\",\"razorpay_signature\":\"" + sig + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        CastingCompany updated = castingCompanyRepository.findById(company.getId()).orElseThrow();
        assertTrue(updated.isSubscriptionActive());
        assertEquals("PASS_3_SUBSCRIPTION", updated.getActivePassCode());

        UserSubscription syncedSub = userSubscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(castUser, "ACTIVE").orElseThrow();
        assertEquals("PRO", syncedSub.getPlan().getTier());
        assertEquals(payId, syncedSub.getPaymentReference());
    }

    @Test
    void pricingPlanSubscribeAndRazorpaySyncCastingCompanyAndEnforceApproval() throws Exception {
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

        SubscriptionPlan freePlan = subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.CASTING, "FREE").orElseThrow();
        SubscriptionPlan proPlan = subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.CASTING, "PRO").orElseThrow();

        // Two approved casting companies activating FREE plan must not collide on transaction_ref
        for (int i = 1; i <= 2; i++) {
            UserAccount cu = new UserAccount("Free Cast " + i + " " + suffix, "freecast" + i + "-" + suffix + "@example.org", "Secret123!", UserRole.CASTING);
            cu.setVerificationStatus(VerificationStatus.APPROVED);
            cu = userAccountRepository.save(cu);

            CastingCompany cc = new CastingCompany();
            cc.setRepresentativeName(cu.getFullName());
            cc.setCompanyName("Free Studio " + i + " " + suffix);
            cc.setCompanyLogoPath("");
            cc.setCompanyEmail(cu.getEmail());
            cc.setContactNumber("+91 982220000" + i);
            cc.setPasswordHash(passwordService.hash("Secret123!"));
            cc.setCompanyAddress("Hyderabad");
            cc.setCity("Hyderabad");
            cc.setState("Telangana");
            cc.setCountry("India");
            cc.setCompanyDescription("Studio");
            cc.setAccountStatus("Approved");
            cc.setAccountSuspension("Active");
            cc.setVerifiedBadge(true);
            cc.setSubscriptionActive(false);
            cc = castingCompanyRepository.save(cc);

            MvcResult login = mockMvc.perform(post("/api/auth/casting/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + cu.getEmail() + "\",\"password\":\"Secret123!\"}"))
                    .andExpect(status().isOk())
                    .andReturn();
            MockHttpSession sess = (MockHttpSession) login.getRequest().getSession(false);

            mockMvc.perform(post("/api/subscriptions/subscribe")
                            .session(sess)
                            .header("X-EW-Portal-Role", "CASTING")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"planId\":" + freePlan.getId() + ",\"billingCycle\":\"MONTHLY\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tier").value("FREE"));

            CastingCompany unlocked = castingCompanyRepository.findById(cc.getId()).orElseThrow();
            assertTrue(unlocked.isSubscriptionActive());
            assertEquals("PASS_1_CONTACT", unlocked.getActivePassCode());
            assertFalse(subscriptionPaymentRepository.findByCompanyIdOrderByPaidAtDesc(cc.getId()).isEmpty());
        }

        // Upgrade via /pricing.html SUBSCRIPTION Razorpay checkout must upgrade CastingCompany to PASS_3_SUBSCRIPTION
        UserAccount paidUser = userAccountRepository.findByEmailAndRole("freecast1-" + suffix + "@example.org", UserRole.CASTING).orElseThrow();
        CastingCompany paidComp = castingCompanyRepository.findByCompanyEmailIgnoreCase(paidUser.getEmail()).orElseThrow();
        MvcResult paidLogin = mockMvc.perform(post("/api/auth/casting/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + paidUser.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession paidSess = (MockHttpSession) paidLogin.getRequest().getSession(false);

        MvcResult ord = mockMvc.perform(post("/api/payments/create-order")
                        .session(paidSess)
                        .header("X-EW-Portal-Role", "CASTING")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"SUBSCRIPTION\",\"planId\":" + proPlan.getId() + ",\"billingCycle\":\"MONTHLY\"}}"))
                .andExpect(status().isCreated())
                .andReturn();
        String ordId = objectMapper.readTree(ord.getResponse().getContentAsString()).get("orderId").asString();
        String payRef = "pay_price_pro_" + suffix;
        String sig = hmacHex(ordId + "|" + payRef, TEST_SECRET);

        mockMvc.perform(post("/api/payments/verify")
                        .session(paidSess)
                        .header("X-EW-Portal-Role", "CASTING")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + ordId + "\",\"razorpay_payment_id\":\"" + payRef + "\",\"razorpay_signature\":\"" + sig + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        CastingCompany upgraded = castingCompanyRepository.findById(paidComp.getId()).orElseThrow();
        assertTrue(upgraded.isSubscriptionActive());
        assertEquals("PASS_3_SUBSCRIPTION", upgraded.getActivePassCode());

        mockMvc.perform(get("/api/dashboard/overview").session(paidSess))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.hasActivePass").value(true))
                .andExpect(jsonPath("$.company.planCapabilities.tierLevel").value(3));

        // Verify updated static pages load properly with fixes
        mockMvc.perform(get("/passes.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ew-portal-session.js")))
                .andExpect(content().string(containsString("portalRole: 'CASTING'")));

        mockMvc.perform(get("/js/ew-portal-session.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/passes.html")));

        mockMvc.perform(get("/js/ew-dashboard.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tier 0 (Preview)")))
                .andExpect(content().string(containsString("ew-dash-passes-grid")));
    }
}
