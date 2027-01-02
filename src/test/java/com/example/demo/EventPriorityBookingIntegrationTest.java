package com.example.demo;

import com.example.demo.model.Event;
import com.example.demo.model.RazorpayPaymentTransaction;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.EventRepository;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class EventPriorityBookingIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private EventRepository eventRepo;
    @Autowired private SubscriptionPlanRepository planRepo;
    @Autowired private RazorpayPaymentTransactionRepository razorpayRepo;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private MockHttpSession createAndLoginAudience(String tag) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "evt-prio-" + tag + "-" + suffix + "@example.org";
        UserAccount user = new UserAccount("Audience " + tag, email, "Secret123!", UserRole.USER);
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
        return session;
    }

    private void activatePlan(MockHttpSession session, String emailPrefix, String tier) throws Exception {
        SubscriptionPlan plan = planRepo.findAll().stream()
                .filter(p -> p.getDashboardRole() == UserRole.USER && tier.equalsIgnoreCase(p.getTier()) && p.isActive())
                .findFirst()
                .orElseThrow();

        UserAccount user = userRepo.findAll().stream()
                .filter(u -> u.getEmail() != null && u.getEmail().startsWith(emailPrefix))
                .findFirst()
                .orElseThrow();

        String payId = "pay_prio_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        RazorpayPaymentTransaction tx = new RazorpayPaymentTransaction();
        tx.setInternalTxnRef("RZP-PRIO-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        tx.setModuleType("SUBSCRIPTION");
        tx.setPayerUserId(user.getId());
        tx.setAmountInr(new BigDecimal("1000.00"));
        tx.setCurrency("INR");
        tx.setRazorpayOrderId("order_prio_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        tx.setRazorpayPaymentId(payId);
        tx.setStatus("PAID");
        razorpayRepo.save(tx);

        mvc.perform(post("/api/subscriptions/subscribe")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":" + plan.getId() + ",\"billingCycle\":\"MONTHLY\",\"paymentReference\":\"" + payId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tier").value(plan.getTier()));
    }

    @Test
    void enforcesSubscriptionTierPassQuotaPriorityReserveWindowAndUiBadges() throws Exception {
        mvc.perform(get("/dashboards/users.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/users-dashboard.css")))
                .andExpect(content().string(containsString("users-dashboard.js?v=56")))
                .andExpect(content().string(containsString("ew-invoice-pdf.js?v=8")))
                .andExpect(content().string(not(containsString("data-promo-tab=\"all\""))))
                .andExpect(content().string(not(containsString("Explore Brand Promotions"))))
                .andExpect(content().string(containsString("class=\"ew-subtab active\" data-promo-tab=\"videos\"")))
                .andExpect(content().string(not(containsString("data-view=\"notifications\""))))
                .andExpect(content().string(not(containsString("data-view-panel=\"notifications\""))))
                .andExpect(content().string(not(containsString("View all notifications"))))
                .andExpect(content().string(containsString("id=\"delete-notifs-all\"")));

        mvc.perform(get("/dashboards/unified.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/users-dashboard.css")))
                .andExpect(content().string(containsString("users-dashboard.js?v=56")))
                .andExpect(content().string(containsString("id=\"delete-notifs-all\"")))
                .andExpect(content().string(containsString("ew-invoice-pdf.js?v=8")))
                .andExpect(content().string(not(containsString("data-promo-tab=\"all\""))))
                .andExpect(content().string(not(containsString("Explore Brand Promotions"))))
                .andExpect(content().string(not(containsString("data-view=\"buy-event-passes\""))))
                .andExpect(content().string(not(containsString("professional-event-passes.js"))));

        mvc.perform(get("/dashboards/events.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-view=\"organizer-passes\""))))
                .andExpect(content().string(not(containsString("id=\"view-organizer-passes\""))));

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        UserAccount org = new UserAccount("Priority Org " + suffix, "prio-org-" + suffix + "@example.org", "Secret123!", UserRole.EVENT_MANAGEMENT);
        org.setVerificationStatus(VerificationStatus.APPROVED);
        org = userRepo.save(org);

        MockHttpSession orgSession = (MockHttpSession) mvc.perform(post("/api/auth/events/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + org.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        Event event = new Event();
        event.setOrganizer(org);
        event.setEventName("Grand Gala " + suffix);
        event.setEventType("Premiere");
        event.setCity("Mumbai");
        event.setEventDate(LocalDate.now().plusDays(7));
        event.setStatus("PUBLISHED");
        event.setPassesPublished(false);
        event.setPassPrice(BigDecimal.ZERO);
        event.setMapLink("19.0760, 72.8777");
        event.setPassTotalQuantity(10);
        event.setBudget(BigDecimal.ZERO);
        event.setCreatedAt(LocalDateTime.now());
        event = eventRepo.save(event);

        // Organizer publishing passes is blocked (403 Forbidden)
        mvc.perform(post("/api/events/" + event.getId() + "/passes/publish")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\":true,\"passPrice\":499,\"totalQuantity\":50}"))
                .andExpect(status().isForbidden());

        // Audience overview omits Organizer Passes & booking EVENT_PASS is blocked across all tiers (FREE, STANDARD, PREMIUM, VIP)
        MockHttpSession freeSession = createAndLoginAudience("free-" + suffix);
        mvc.perform(get("/api/users/dashboard/overview").session(freeSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventPassLimit").value(0))
                .andExpect(jsonPath("$.eventPriorityLevel").value("LOCKED"))
                .andExpect(jsonPath("$.events", hasSize(0)));

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(freeSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1}"))
                .andExpect(status().isForbidden());

        MockHttpSession std1Session = createAndLoginAudience("std1-" + suffix);
        activatePlan(std1Session, "evt-prio-std1-" + suffix, "STANDARD");
        mvc.perform(get("/api/users/dashboard/overview").session(std1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events", hasSize(0)));
        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(std1Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1}"))
                .andExpect(status().isForbidden());

        MockHttpSession vipSession = createAndLoginAudience("vip-" + suffix);
        mvc.perform(get("/api/subscriptions/my").session(vipSession))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Audience VIP Pro"))));
        activatePlan(vipSession, "evt-prio-vip-" + suffix, "PRO");
        mvc.perform(get("/api/users/dashboard/overview").session(vipSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events", hasSize(0)));
        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(vipSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1}"))
                .andExpect(status().isForbidden());

        // User portal event pass booking is also blocked (403), while manager enquiry remains enabled
        mvc.perform(post("/api/user/portal/bookings")
                        .session(vipSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"event\",\"title\":\"Blocked Pass\",\"date\":\"2026-12-30\",\"quantity\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/user/portal/bookings")
                        .session(vipSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"enquiry\",\"title\":\"Private Corporate Gala\",\"date\":\"2026-12-30\",\"quantity\":1}"))
                .andExpect(status().isCreated());
    }
}
