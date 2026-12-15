package com.example.demo.testcontainers;

import com.example.demo.EntertainmentWorldApplication;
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
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = EntertainmentWorldApplication.class,
        properties = {
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.sql.init.mode=never",
                "app.mail.enabled=false"
        }
)
@Testcontainers(disabledWithoutDocker = true)
@Transactional
class MySqlContainerIntegrationTest {

    @Container
    @ServiceConnection
    static final MySQLContainer mysql = new MySQLContainer("mysql:8.4")
            .withDatabaseName("entertainment_world_test")
            .withUsername("ew_test")
            .withPassword("ew_test_pw");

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
    void persistsSubscriptionAndDownloadQuotaInRealMySqlContainer() throws Exception {
        assertTrue(mysql.isRunning(), "MySQL Testcontainer must be running");
        assertTrue(mysql.getJdbcUrl().startsWith("jdbc:mysql://"));

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "tc-user-" + suffix + "@example.org";
        UserAccount user = new UserAccount("Container User", email, "Secret123!", UserRole.USER);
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

        SubscriptionPlan standardPlan = planRepo.findAll().stream()
                .filter(p -> p.getDashboardRole() == UserRole.USER && "STANDARD".equalsIgnoreCase(p.getTier()) && p.isActive())
                .findFirst()
                .orElseThrow();

        String payId = "pay_tc_" + suffix;
        RazorpayPaymentTransaction tx = new RazorpayPaymentTransaction();
        tx.setInternalTxnRef("RZP-TC-" + suffix);
        tx.setModuleType("SUBSCRIPTION");
        tx.setPayerUserId(user.getId());
        tx.setAmountInr(new BigDecimal("1000.00"));
        tx.setCurrency("INR");
        tx.setRazorpayOrderId("order_tc_" + suffix);
        tx.setRazorpayPaymentId(payId);
        tx.setStatus("PAID");
        razorpayRepo.save(tx);

        mvc.perform(post("/api/subscriptions/subscribe")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":" + standardPlan.getId() + ",\"billingCycle\":\"MONTHLY\",\"paymentReference\":\"" + payId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value("STANDARD"));

        mvc.perform(post("/api/users/dashboard/downloads/record")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieId\":777,\"title\":\"MySQL Container Feature\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadsUsed").value(1));

        mvc.perform(post("/api/users/dashboard/downloads/777/remove").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadsUsed").value(1));

        mvc.perform(get("/api/users/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadsUsed").value(1))
                .andExpect(jsonPath("$.downloadLimit").value(10));

        for (int i = 2; i <= 10; i++) {
            mvc.perform(post("/api/users/dashboard/downloads/record")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"movieId\":" + (800 + i) + ",\"title\":\"Film " + i + "\"}"))
                    .andExpect(status().isOk());
        }

        mvc.perform(post("/api/users/dashboard/downloads/record")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieId\":999,\"title\":\"Blocked Film\"}"))
                .andExpect(status().isForbidden())
                .andExpect(status().reason(containsString("Download limit reached (10/10)")));
    }
}
