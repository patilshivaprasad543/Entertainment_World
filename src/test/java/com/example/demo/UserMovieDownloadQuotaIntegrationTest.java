package com.example.demo;

import com.example.demo.model.RazorpayPaymentTransaction;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.RazorpayPaymentTransactionRepository;
import com.example.demo.repository.SubscriptionPlanRepository;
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

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class UserMovieDownloadQuotaIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private SubscriptionPlanRepository planRepo;
    @Autowired private RazorpayPaymentTransactionRepository razorpayRepo;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    @Test
    void usersDashboardDownloadRequiresConfirmationAndCountsRemovedDownloadsAgainstQuota() throws Exception {
        mvc.perform(get("/js/users-dashboard.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("confirmMovieDownload")))
                .andExpect(content().string(containsString("ew-dl-confirm-card")))
                .andExpect(content().string(containsString("After This Download")))
                .andExpect(content().string(containsString("confirm-dl-yes-btn")))
                .andExpect(content().string(containsString("Yes, Download")))
                .andExpect(content().string(containsString("/api/users/dashboard/downloads/record")))
                .andExpect(content().string(containsString("/api/users/dashboard/downloads/${movieId}/remove")))
                .andExpect(content().string(containsString("getDownloadsUsedCount")));

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "audience-dl-" + suffix + "@example.org";
        UserAccount user = new UserAccount("Riya Audience", email, "Secret123!", UserRole.USER);
        user.setVerificationStatus(VerificationStatus.APPROVED);
        user.setEmailVerified(true);
        user = userRepo.save(user);

        MvcResult loginRes = mvc.perform(post("/api/auth/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertNotNull(session);

        // Free tier cannot download (limit = 0)
        mvc.perform(post("/api/users/dashboard/downloads/record")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieId\":501,\"title\":\"Feature Film One\"}"))
                .andExpect(status().isForbidden());

        // Upgrade to Audience Standard (usageLimit = 10)
        SubscriptionPlan standardPlan = planRepo.findAll().stream()
                .filter(p -> p.getDashboardRole() == UserRole.USER && "STANDARD".equalsIgnoreCase(p.getTier()) && p.isActive())
                .findFirst()
                .orElseThrow();

        String payId = "pay_usr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        RazorpayPaymentTransaction tx = new RazorpayPaymentTransaction();
        tx.setInternalTxnRef("RZP-USR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        tx.setModuleType("SUBSCRIPTION");
        tx.setPayerUserId(user.getId());
        tx.setAmountInr(new BigDecimal("1000.00"));
        tx.setCurrency("INR");
        tx.setRazorpayOrderId("order_usr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        tx.setRazorpayPaymentId(payId);
        tx.setStatus("PAID");
        razorpayRepo.save(tx);

        mvc.perform(post("/api/subscriptions/subscribe")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":" + standardPlan.getId() + ",\"billingCycle\":\"MONTHLY\",\"paymentReference\":\"" + payId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value("STANDARD"));

        // Download movie #501 -> counts as 1
        mvc.perform(post("/api/users/dashboard/downloads/record")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieId\":501,\"title\":\"Feature Film One\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadsUsed").value(1))
                .andExpect(jsonPath("$.downloadLimit").value(10))
                .andExpect(jsonPath("$.remaining").value(9));

        // Remove movie #501 from offline list -> MUST stay counted as 1
        mvc.perform(post("/api/users/dashboard/downloads/501/remove")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.removed").value(true))
                .andExpect(jsonPath("$.downloadsUsed").value(1));

        mvc.perform(get("/api/users/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadsUsed").value(1))
                .andExpect(jsonPath("$.downloadLimit").value(10));

        // Consume remaining 9 slots; 11th download must be blocked even though #501 was removed
        for (int i = 2; i <= 10; i++) {
            mvc.perform(post("/api/users/dashboard/downloads/record")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"movieId\":" + (500 + i) + ",\"title\":\"Film " + i + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.downloadsUsed").value(i));
        }

        mvc.perform(post("/api/users/dashboard/downloads/record")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieId\":599,\"title\":\"Film 11\"}"))
                .andExpect(status().isForbidden())
                .andExpect(status().reason(containsString("Download limit reached (10/10)")));
    }
}
