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
                .andExpect(content().string(containsString("/dashboards/unified.html")));

        mvc.perform(get("/dashboards/unified.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/users-dashboard.css")))
                .andExpect(content().string(containsString("users-dashboard.js?v=46")))
                .andExpect(content().string(containsString("ew-invoice-pdf.js?v=7")));

        mvc.perform(get("/js/users-dashboard.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("eventPriorityLabel")))
                .andExpect(content().string(containsString("priorityOnlyWindow")))
                .andExpect(content().string(containsString("Priority Book Event Pass")))
                .andExpect(content().string(containsString("Priority Window Only")));

        mvc.perform(get("/js/ew-invoice-pdf.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Priority Access Tier")))
                .andExpect(content().string(containsString("VIP Event Pass Priority")));

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        UserAccount org = new UserAccount("Priority Org " + suffix, "prio-org-" + suffix + "@example.org", "Secret123!", UserRole.EVENT_MANAGEMENT);
        org.setVerificationStatus(VerificationStatus.APPROVED);
        org = userRepo.save(org);

        Event event = new Event();
        event.setOrganizer(org);
        event.setEventName("Grand Gala " + suffix);
        event.setEventType("Premiere");
        event.setCity("Mumbai");
        event.setEventDate(LocalDate.now().plusDays(7));
        event.setStatus("PUBLISHED");
        event.setPassesPublished(true);
        event.setPassPrice(BigDecimal.ZERO);
        event.setMapLink("19.0760, 72.8777");
        event.setPassTotalQuantity(10); // 20% = 2 VIP/Premium priority reserve passes
        event.setBudget(BigDecimal.ZERO);
        event.setCreatedAt(LocalDateTime.now());
        event = eventRepo.save(event);

        // 1. FREE plan user has LOCKED priority and 0 pass quota -> blocked (403)
        MockHttpSession freeSession = createAndLoginAudience("free-" + suffix);
        mvc.perform(get("/api/users/dashboard/overview").session(freeSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventPassLimit").value(0))
                .andExpect(jsonPath("$.eventPriorityLevel").value("LOCKED"));

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(freeSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1}"))
                .andExpect(status().isForbidden());

        // 2. STANDARD user gets 5-pass quota and STANDARD access; fills 5 of 8 general passes, blocked on 6th
        MockHttpSession std1Session = createAndLoginAudience("std1-" + suffix);
        activatePlan(std1Session, "evt-prio-std1-" + suffix, "STANDARD");

        mvc.perform(get("/api/users/dashboard/overview").session(std1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventPassLimit").value(5))
                .andExpect(jsonPath("$.eventPriorityLevel").value("STANDARD"));

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(std1Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":5,\"notes\":\"Guests: 5 | Attendee: Std User\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priorityLevel").value("STANDARD"));

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(std1Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1}"))
                .andExpect(status().isForbidden());

        // 3. Second STANDARD user takes the remaining 3 general passes (total sold = 8 / 10), then blocked from the 2 VIP/Premium reserved passes
        MockHttpSession std2Session = createAndLoginAudience("std2-" + suffix);
        activatePlan(std2Session, "evt-prio-std2-" + suffix, "STANDARD");

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(std2Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":3,\"notes\":\"Guests: 3 | Attendee: Std Two\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priorityLevel").value("STANDARD"));

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(std2Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1}"))
                .andExpect(status().isForbidden());

        // 4. PREMIUM user sees EARLY_ACCESS (limit 10) and books 1 reserved pass
        MockHttpSession premiumSession = createAndLoginAudience("prem-" + suffix);
        activatePlan(premiumSession, "evt-prio-prem-" + suffix, "PREMIUM");

        mvc.perform(get("/api/users/dashboard/overview").session(premiumSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventPassLimit").value(10))
                .andExpect(jsonPath("$.eventPriorityLevel").value("EARLY_ACCESS"))
                .andExpect(jsonPath("$.events[?(@.id==" + event.getId() + ")].priorityOnlyWindow").value(hasItem(true)))
                .andExpect(jsonPath("$.events[?(@.id==" + event.getId() + ")].canBookWithPlan").value(hasItem(true)))
                .andExpect(jsonPath("$.events[?(@.id==" + event.getId() + ")].mapLink").value(hasItem("https://www.google.com/maps?q=19.0760,72.8777")));

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(premiumSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1,\"notes\":\"Guests: 1 | Attendee: Prem User\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priorityLevel").value("EARLY_ACCESS"))
                .andExpect(jsonPath("$.priorityLabel").value("Premium Early Access Priority"))
                .andExpect(jsonPath("$.mapLink").value("https://www.google.com/maps?q=19.0760,72.8777"));

        // 5. VIP Pro user sees VIP_PRIORITY (limit 15) and books the final reserved pass
        MockHttpSession vipSession = createAndLoginAudience("vip-" + suffix);
        activatePlan(vipSession, "evt-prio-vip-" + suffix, "VIP");

        mvc.perform(get("/api/users/dashboard/overview").session(vipSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventPassLimit").value(15))
                .andExpect(jsonPath("$.eventPriorityLevel").value("VIP_PRIORITY"))
                .andExpect(jsonPath("$.eventPriorityLabel").value("VIP Event Pass Priority"));

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(vipSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1,\"notes\":\"Guests: 1 | Attendee: VIP User\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priorityLevel").value("VIP_PRIORITY"))
                .andExpect(jsonPath("$.priorityLabel").value("VIP Event Pass Priority"));

        // 6. Event now sold out (10/10) -> booking fails with 400 BAD_REQUEST
        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(vipSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + event.getId() + ",\"title\":\"" + event.getEventName() + "\",\"amount\":0,\"guestCount\":1}"))
                .andExpect(status().isBadRequest());

        // 7. Paid event enforces server-side passPrice even when client sends amount=0 (402 Payment Required)
        Event paidEvent = new Event();
        paidEvent.setOrganizer(org);
        paidEvent.setEventName("VIP Concert " + suffix);
        paidEvent.setEventType("Concert");
        paidEvent.setCity("Mumbai");
        paidEvent.setEventDate(LocalDate.now().plusDays(12));
        paidEvent.setStatus("PUBLISHED");
        paidEvent.setPassesPublished(true);
        paidEvent.setPassPrice(new BigDecimal("499.00"));
        paidEvent.setPassTotalQuantity(20);
        paidEvent.setBudget(new BigDecimal("499.00"));
        paidEvent.setCreatedAt(LocalDateTime.now());
        paidEvent = eventRepo.save(paidEvent);

        mvc.perform(post("/api/users/dashboard/bookings")
                        .session(vipSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"EVENT_PASS\",\"targetId\":" + paidEvent.getId() + ",\"title\":\"" + paidEvent.getEventName() + "\",\"amount\":0,\"guestCount\":2}"))
                .andExpect(status().isPaymentRequired());
    }
}
