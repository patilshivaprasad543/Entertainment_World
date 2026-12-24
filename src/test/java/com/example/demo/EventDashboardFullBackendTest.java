package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class EventDashboardFullBackendTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.talentplatform.brand.repository.BrandProfileRepository brandProfileRepository;

    @Autowired
    private com.talentplatform.brand.repository.CampaignRepository brandCampaignRepository;

    private UserAccount ensureApprovedUser(String name, String email, String password, UserRole role) {
        return userAccountRepository.findByEmailAndRole(email, role).orElseGet(() -> {
            UserAccount u = new UserAccount(name, email, password, role);
            u.setVerificationStatus(VerificationStatus.APPROVED);
            return userAccountRepository.save(u);
        });
    }

    private MockHttpSession loginAs(MockMvc mockMvc, String loginUrl, String email, String password, String expectedRole) throws Exception {
        MvcResult result = mockMvc.perform(post(loginUrl)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.role").value(expectedRole))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Map<String, Object> readMap(MvcResult res) throws Exception {
        return objectMapper.readValue(res.getResponse().getContentAsString(), new TypeReference<>() {});
    }

    private List<Map<String, Object>> readList(MvcResult res) throws Exception {
        return objectMapper.readValue(res.getResponse().getContentAsString(), new TypeReference<>() {});
    }

    private Long createDraftEvent(MockMvc mockMvc, MockHttpSession session, String name) throws Exception {
        String date = LocalDate.now().plusDays(30).toString();
        String body = objectMapper.writeValueAsString(Map.of(
                "eventName", name,
                "eventType", "Concert",
                "city", "Mumbai",
                "eventDate", date,
                "expectedGuests", 250,
                "budget", 100000,
                "status", "DRAFT"
        ));
        MvcResult res = mockMvc.perform(post("/api/events").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return Long.valueOf(String.valueOf(readMap(res).get("id")));
    }

    @Test
    void readOnlyEndpointsReturn200() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        MockHttpSession session = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        List<String> paths = List.of(
                "/api/organizer/dashboard",
                "/api/organizer/profile",
                "/api/organizer/posts",
                "/api/events",
                "/api/organizer/professionals",
                "/api/organizer/shortlist",
                "/api/organizer/bookings",
                "/api/organizer/venues/search",
                "/api/organizer/venues/enquiries",
                "/api/organizer/venues/quotations",
                "/api/organizer/venues/bookings",
                "/api/organizer/service-vendors/search",
                "/api/organizer/service-vendors/bookings",
                "/api/organizer/service-vendors/quotations",
                "/api/organizer/reviews",
                "/api/organizer/payments",
                "/api/organizer/reports",
                "/api/organizer/subscription",
                "/api/organizer/team-accounts",
                "/api/organizer/notifications",
                "/api/organizer/production-requests",
                "/api/organizer/client-enquiries",
                "/api/organizer/events/opportunities",
                "/api/organizer/events/professionals/discover",
                "/api/organizer/events/applications",
                "/api/organizer/events/payments"
        );
        for (String path : paths) {
            mockMvc.perform(get(path).session(session))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/organizer/casting-requests").session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/casting-studios").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void profileUpdatePersists() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        MockHttpSession session = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        String body = objectMapper.writeValueAsString(Map.of(
                "companyName", "Apex Event Studio",
                "city", "Hyderabad",
                "aboutUs", "Full-scale live event production",
                "country", "India",
                "budgetMin", 50000,
                "budgetMax", 500000
        ));
        mockMvc.perform(put("/api/organizer/profile").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Apex Event Studio"))
                .andExpect(jsonPath("$.city").value("Hyderabad"));

        mockMvc.perform(get("/api/organizer/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Apex Event Studio"))
                .andExpect(jsonPath("$.city").value("Hyderabad"));
    }

    @Test
    void eventLifecycleWorks() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        MockHttpSession session = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, session, "Lifecycle Fest");
        mockMvc.perform(get("/api/events/" + eventId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventName").value("Lifecycle Fest"));

        String updateBody = objectMapper.writeValueAsString(Map.of(
                "eventName", "Lifecycle Fest Updated",
                "eventType", "Concert",
                "city", "Pune",
                "eventDate", LocalDate.now().plusDays(35).toString(),
                "expectedGuests", 300,
                "budget", 150000,
                "status", "DRAFT"
        ));
        mockMvc.perform(put("/api/events/" + eventId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventName").value("Lifecycle Fest Updated"));

        mockMvc.perform(patch("/api/events/" + eventId + "/status").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        String infoBody = objectMapper.writeValueAsString(Map.of(
                "eventNameAndType", "Lifecycle Fest Updated (Concert)",
                "dateAndTimings", "2026-12-20 | 18:00 – 22:00",
                "venueOrLink", "Main Arena, Pune",
                "spaceFacilities", "AC Hall, Stage",
                "contactPerson", "Event Manager, +91 9000000000",
                "formatNeeded", "WhatsApp Message"
        ));
        mockMvc.perform(put("/api/events/" + eventId + "/customer-info").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(infoBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerUpdateInfo.hasInfo").value(true))
                .andExpect(jsonPath("$.customerUpdateInfo.spaceFacilities").value("AC Hall, Stage"));

        mockMvc.perform(get("/api/organizer/events/" + eventId + "/vendor-summary").session(session))
                .andExpect(status().isOk());

        Long event2Id = createDraftEvent(mockMvc, session, "Event To Delete");
        mockMvc.perform(delete("/api/events/" + event2Id).session(session))
                .andExpect(status().isOk());
    }

    @Test
    void postsLifecycleWorks() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession session = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        String body = objectMapper.writeValueAsString(Map.of(
                "title", "Stage Launch",
                "description", "Exciting new stage setup",
                "postType", "ANNOUNCEMENT",
                "category", "PROMOTIONAL",
                "city", "Mumbai",
                "tags", "#LiveEvent",
                "targetDashboards", "ALL",
                "broadcastToAll", true
        ));
        MvcResult created = mockMvc.perform(post("/api/organizer/posts").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.broadcasted").value(true))
                .andExpect(jsonPath("$.category").value("PROMOTIONAL"))
                .andReturn();
        Long postId = Long.valueOf(String.valueOf(readMap(created).get("id")));

        mockMvc.perform(post("/api/organizer/posts/" + postId + "/like").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/organizer/posts/" + postId + "/comment").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Looking great!\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/organizer/posts/" + postId + "/pin").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(true));

        MockMultipartFile bgImg = new MockMultipartFile("file", "poster-bg.png", "image/png", new byte[]{1, 2, 3, 4});
        mockMvc.perform(multipart("/api/organizer/posts/" + postId + "/background").file(bgImg).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backgroundImageUrl").isNotEmpty());

        MockHttpSession actorSession = loginAs(mockMvc, "/api/auth/actors/login", "test.actor@ew.com", "actor123", "ACTOR");
        mockMvc.perform(post("/api/platform/event-posts/" + postId + "/review").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Stunning promotional poster!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ratingCount").value(1))
                .andExpect(jsonPath("$.avgRating").value(5.0))
                .andExpect(jsonPath("$.ratedByMe").value(true));

        // Second rating by same user is blocked
        mockMvc.perform(post("/api/platform/event-posts/" + postId + "/review").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"comment\":\"Trying again\"}"))
                .andExpect(status().isBadRequest());

        // Like once & comment once by actor
        mockMvc.perform(post("/api/platform/event-posts/" + postId + "/like").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likedByMe").value(true));
        mockMvc.perform(post("/api/platform/event-posts/" + postId + "/like").session(actorSession))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/platform/event-posts/" + postId + "/comment").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Excited to join!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentedByMe").value(true));
        mockMvc.perform(post("/api/platform/event-posts/" + postId + "/comment").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Second comment\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/platform/event-posts").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + postId + ")].backgroundImageUrl").isNotEmpty())
                .andExpect(jsonPath("$[?(@.id == " + postId + ")].avgRating").value(5.0))
                .andExpect(jsonPath("$[?(@.id == " + postId + ")].viewsCount").value(1));

        mockMvc.perform(delete("/api/organizer/posts/" + postId).session(session))
                .andExpect(status().isOk());
    }

    @Test
    void teamBudgetScheduleCrudWorks() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        MockHttpSession session = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, session, "Planner Event");

        // Team builder (may be 403 on FREE plan or 201 on PREMIUM/PRO)
        String teamBody = objectMapper.writeValueAsString(Map.of(
                "memberType", "PROFESSIONAL",
                "memberName", "Stage Anchor",
                "assignedRole", "Anchor",
                "charges", 15000
        ));
        MvcResult teamRes = mockMvc.perform(post("/api/organizer/team/" + eventId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(teamBody))
                .andReturn();
        int teamStatus = teamRes.getResponse().getStatus();
        assertThat(teamStatus).isIn(201, 403);
        if (teamStatus == 201) {
            Long memberId = Long.valueOf(String.valueOf(readMap(teamRes).get("id")));
            mockMvc.perform(get("/api/organizer/team/" + eventId).session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(memberId));
            mockMvc.perform(delete("/api/organizer/team/member/" + memberId).session(session))
                    .andExpect(status().isOk());
        }

        // Budget
        String expBody = objectMapper.writeValueAsString(Map.of(
                "category", "Sound & Lighting",
                "title", "PA System",
                "estimatedAmount", 25000,
                "actualAmount", 22000
        ));
        MvcResult expRes = mockMvc.perform(post("/api/organizer/budget/" + eventId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expBody))
                .andExpect(status().isCreated())
                .andReturn();
        Long expId = Long.valueOf(String.valueOf(readMap(expRes).get("id")));
        mockMvc.perform(get("/api/organizer/budget/" + eventId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses[0].id").value(expId));
        mockMvc.perform(delete("/api/organizer/budget/expense/" + expId).session(session))
                .andExpect(status().isOk());

        // Schedule
        String schedBody = objectMapper.writeValueAsString(Map.of(
                "title", "Opening Act",
                "scheduleDate", LocalDate.now().plusDays(30).toString(),
                "startTime", "18:00",
                "endTime", "19:30"
        ));
        MvcResult schedRes = mockMvc.perform(post("/api/organizer/schedule/" + eventId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(schedBody))
                .andExpect(status().isCreated())
                .andReturn();
        Long schedId = Long.valueOf(String.valueOf(readMap(schedRes).get("id")));
        mockMvc.perform(get("/api/organizer/schedule/" + eventId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(schedId));
        mockMvc.perform(delete("/api/organizer/schedule/item/" + schedId).session(session))
                .andExpect(status().isOk());
    }

    @Test
    void shortlistAndAvailabilityWork() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        UserAccount actor = ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession session = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, session, "Shortlist Event");
        mockMvc.perform(get("/api/organizer/professionals/" + actor.getId() + "/availability")
                        .param("date", LocalDate.now().plusDays(30).toString())
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        String slBody = objectMapper.writeValueAsString(Map.of(
                "professionalId", actor.getId(),
                "eventId", eventId,
                "quotedCharge", 20000,
                "notes", "Great performer"
        ));
        MvcResult slRes = mockMvc.perform(post("/api/organizer/shortlist").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(slBody))
                .andExpect(status().isCreated())
                .andReturn();
        Long slId = Long.valueOf(String.valueOf(readMap(slRes).get("id")));

        mockMvc.perform(get("/api/organizer/shortlist").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/organizer/shortlist/" + slId).session(session))
                .andExpect(status().isOk());
    }

    @Test
    void bookingToPaymentAndProfessionalMyPaymentsEndToEnd() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        UserAccount actor = ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, orgSession, "PaySync Event");

        String bkBody = objectMapper.writeValueAsString(Map.of(
                "eventId", eventId,
                "professionalId", actor.getId(),
                "requiredCategory", "Actor",
                "offeredFee", 20000,
                "eventDate", LocalDate.now().plusDays(40).toString()
        ));
        MvcResult bkRes = mockMvc.perform(post("/api/organizer/bookings").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bkBody))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> bkMap = readMap(bkRes);
        Long bookingId = Long.valueOf(String.valueOf(bkMap.get("id")));
        String bookingCode = String.valueOf(bkMap.get("bookingCode"));

        mockMvc.perform(patch("/api/organizer/bookings/" + bookingId).session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        MvcResult payListRes = mockMvc.perform(get("/api/organizer/payments").session(orgSession))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> payList = readList(payListRes);
        Map<String, Object> matchingPay = payList.stream()
                .filter(p -> bookingCode.equals(String.valueOf(p.get("bookingReference"))))
                .findFirst()
                .orElse(null);
        assertThat(matchingPay).isNotNull();
        Long paymentId = Long.valueOf(String.valueOf(matchingPay.get("id")));

        String advPayBody = objectMapper.writeValueAsString(Map.of(
                "id", paymentId,
                "bookingAmount", 20000,
                "paidAmount", 10000,
                "paymentMode", "UPI",
                "paymentType", "ADVANCE"
        ));
        mockMvc.perform(post("/api/organizer/payments").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(advPayBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("ADVANCE_PAID"));

        // Verify in Professional Dashboard -> My Payments
        MockHttpSession proSession = loginAs(mockMvc, "/api/auth/actors/login", "test.actor@ew.com", "actor123", "ACTOR");
        MvcResult proPayRes = mockMvc.perform(get("/api/professional/payments").session(proSession))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> proPayMap = readMap(proPayRes);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> proPayments = (List<Map<String, Object>>) proPayMap.get("payments");
        boolean foundSynced = proPayments.stream().anyMatch(row ->
                "EVENTS".equals(String.valueOf(row.get("source")))
                        && Double.parseDouble(String.valueOf(row.get("paidAmount"))) > 0);
        assertThat(foundSynced).isTrue();

        // Missing ID returns 404 "Payment record not found."
        mockMvc.perform(post("/api/organizer/payments").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":999999,\"bookingAmount\":1000,\"paidAmount\":500}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void eventProfessionalIntegrationContractAndPaymentGuard() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        UserAccount actor = ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, orgSession, "Integration Event");

        String oppBody = objectMapper.writeValueAsString(Map.of(
                "eventId", eventId,
                "title", "Lead Host",
                "requiredCategory", "Anchor",
                "budgetMin", 10000,
                "budgetMax", 30000,
                "applicationDeadline", LocalDate.now().plusDays(10).toString()
        ));
        MvcResult oppRes = mockMvc.perform(post("/api/organizer/events/opportunities").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(oppBody))
                .andExpect(status().isOk())
                .andReturn();
        Long oppId = Long.valueOf(String.valueOf(readMap(oppRes).get("id")));

        mockMvc.perform(patch("/api/organizer/events/opportunities/" + oppId + "/status").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk());

        // Create booking, issue contract with pending payment record, and verify unsigned guard
        String bkBody = objectMapper.writeValueAsString(Map.of(
                "eventId", eventId,
                "professionalId", actor.getId(),
                "requiredCategory", "Anchor",
                "offeredFee", 25000,
                "eventDate", LocalDate.now().plusDays(45).toString()
        ));
        MvcResult bkRes = mockMvc.perform(post("/api/organizer/bookings").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bkBody))
                .andExpect(status().isCreated())
                .andReturn();
        Long bookingId = Long.valueOf(String.valueOf(readMap(bkRes).get("id")));

        mockMvc.perform(post("/api/organizer/events/bookings/" + bookingId + "/contract").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"createPaymentRecord\":true,\"agreedAmount\":35000}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/organizer/events/payments").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments[0].paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.payments[0].totalAmount").value(35000));

        // Paying before professional signs contract should be blocked (4xx)
        String payBody = objectMapper.writeValueAsString(Map.of(
                "bookingId", bookingId,
                "title", "Advance Fee",
                "amountInr", 10000,
                "paymentStatus", "PAID",
                "paymentMethod", "UPI"
        ));
        mockMvc.perform(post("/api/organizer/events/payments").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payBody))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void reviewsTeamAccountsAndNotificationsWork() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        UserAccount actor = ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession session = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, session, "Review Event");
        String bkBody = objectMapper.writeValueAsString(Map.of(
                "eventId", eventId,
                "professionalId", actor.getId(),
                "requiredCategory", "Actor",
                "offeredFee", 12000,
                "eventDate", LocalDate.now().plusDays(50).toString()
        ));
        MvcResult bkRes = mockMvc.perform(post("/api/organizer/bookings").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bkBody))
                .andExpect(status().isCreated())
                .andReturn();
        Long bookingId = Long.valueOf(String.valueOf(readMap(bkRes).get("id")));

        mockMvc.perform(patch("/api/organizer/bookings/" + bookingId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk());

        String revBody = objectMapper.writeValueAsString(Map.of(
                "targetType", "PROFESSIONAL",
                "targetId", actor.getId(),
                "bookingId", bookingId,
                "rating", 5,
                "title", "Fantastic performance",
                "description", "On time and engaging"
        ));
        mockMvc.perform(post("/api/organizer/reviews").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(revBody))
                .andExpect(status().isCreated());

        // Team accounts (may be 201 or 403 depending on plan limit)
        String tmBody = objectMapper.writeValueAsString(Map.of(
                "fullName", "Coord One",
                "email", "coord1@ew.com",
                "role", "COORDINATOR"
        ));
        MvcResult tmRes = mockMvc.perform(post("/api/organizer/team-accounts").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tmBody))
                .andReturn();
        int tmStatus = tmRes.getResponse().getStatus();
        assertThat(tmStatus).isIn(201, 403);
        if (tmStatus == 201) {
            Long tmId = Long.valueOf(String.valueOf(readMap(tmRes).get("id")));
            mockMvc.perform(get("/api/organizer/team-accounts").session(session))
                    .andExpect(status().isOk());
            mockMvc.perform(delete("/api/organizer/team-accounts/" + tmId).session(session))
                    .andExpect(status().isOk());
        }

        // Notifications
        MvcResult notifRes = mockMvc.perform(get("/api/organizer/notifications").session(session))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> notifs = readList(notifRes);
        if (!notifs.isEmpty()) {
            Long notifId = Long.valueOf(String.valueOf(notifs.get(0).get("id")));
            mockMvc.perform(post("/api/organizer/notifications/" + notifId + "/read").session(session))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void securityRejectsUnauthenticatedAndWrongRole() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession actorSession = loginAs(mockMvc, "/api/auth/actors/login", "test.actor@ew.com", "actor123", "ACTOR");

        List<String> protectedGets = List.of(
                "/api/organizer/dashboard",
                "/api/organizer/profile",
                "/api/events",
                "/api/organizer/bookings",
                "/api/organizer/payments",
                "/api/organizer/reports",
                "/api/organizer/events/opportunities"
        );
        for (String path : protectedGets) {
            mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(path).session(actorSession)).andExpect(status().isForbidden());
        }
    }

    @Test
    void eventCancellationNotifiesParticipantsAndUpdatesInfo() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        UserAccount actor = ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, orgSession, "Sudden Cancel Fest");
        String bkBody = objectMapper.writeValueAsString(Map.of(
                "eventId", eventId,
                "professionalId", actor.getId(),
                "requiredCategory", "Actor",
                "offeredFee", 15000,
                "eventDate", LocalDate.now().plusDays(55).toString()
        ));
        mockMvc.perform(post("/api/organizer/bookings").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bkBody))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/events/" + eventId + "/status").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\",\"reason\":\"Heavy rain\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.notifiedCount").value(1))
                .andExpect(jsonPath("$.customerUpdateInfo.extraServicesUpdates").value(org.hamcrest.Matchers.containsString("EVENT CANCELLED: Heavy rain")));

        MockHttpSession proSession = loginAs(mockMvc, "/api/auth/actors/login", "test.actor@ew.com", "actor123", "ACTOR");
        mockMvc.perform(get("/api/professional/notifications").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type", org.hamcrest.Matchers.hasItem("EVENT_CANCELLED")));
    }

    @Test
    void eventRescheduleNotifiesParticipantsAndUpdatesInfo() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        UserAccount actor = ensureApprovedUser("Test Actor", "test.actor@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");

        Long eventId = createDraftEvent(mockMvc, orgSession, "Reschedule Fest");
        String bkBody = objectMapper.writeValueAsString(Map.of(
                "eventId", eventId,
                "professionalId", actor.getId(),
                "requiredCategory", "Actor",
                "offeredFee", 18000,
                "eventDate", LocalDate.now().plusDays(30).toString()
        ));
        mockMvc.perform(post("/api/organizer/bookings").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bkBody))
                .andExpect(status().isCreated());

        String newDate = LocalDate.now().plusDays(42).toString();
        String updBody = objectMapper.writeValueAsString(Map.of(
                "eventName", "Reschedule Fest",
                "eventType", "Concert",
                "city", "Mumbai",
                "eventDate", newDate,
                "startTime", "19:00",
                "endTime", "22:00",
                "expectedGuests", 250,
                "budget", 100000,
                "status", "DRAFT"
        ));
        mockMvc.perform(put("/api/events/" + eventId).session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rescheduleNotifiedCount").value(1))
                .andExpect(jsonPath("$.customerUpdateInfo.extraServicesUpdates").value(org.hamcrest.Matchers.containsString("EVENT RESCHEDULED")));

        MockHttpSession proSession = loginAs(mockMvc, "/api/auth/actors/login", "test.actor@ew.com", "actor123", "ACTOR");
        mockMvc.perform(get("/api/professional/notifications").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type", org.hamcrest.Matchers.hasItem("EVENT_RESCHEDULED")));
    }

    @Test
    void brandCampaignSearchPitchAcceptContractAndPaymentWorkflow() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        ensureApprovedUser("Test Organizer", "test.events@ew.com", "events123", UserRole.EVENT_MANAGEMENT);
        UserAccount brandUser = ensureApprovedUser("Test Brand", "test.brand@ew.com", "brand123", UserRole.BRAND);

        com.talentplatform.brand.model.BrandProfile bp = brandProfileRepository.findAll().stream()
                .filter(b -> "test.brand@ew.com".equalsIgnoreCase(b.getAccountEmail()))
                .findFirst()
                .orElseGet(() -> {
                    com.talentplatform.brand.model.BrandProfile b = new com.talentplatform.brand.model.BrandProfile();
                    b.setBrandName("Aura Cola");
                    b.setAccountEmail("test.brand@ew.com");
                    b.setLegalEntityName("Aura Cola Pvt Ltd");
                    b.setIndustryCategory("Beverages");
                    b.setPlanType(com.talentplatform.brand.enums.PlanType.PREMIUM_1499);
                    return brandProfileRepository.save(b);
                });
        com.talentplatform.brand.model.Campaign camp = new com.talentplatform.brand.model.Campaign();
        camp.setBrandId(bp.getId());
        camp.setTitle("Summer Fizz Launch");
        camp.setShootType("Event Activation");
        camp.setLocation("Mumbai");
        camp.setBudgetPerTalent(new java.math.BigDecimal("45000"));
        camp.setStatus("ACTIVE");
        camp = brandCampaignRepository.save(camp);

        MockHttpSession orgSession = loginAs(mockMvc, "/api/auth/events/login", "test.events@ew.com", "events123", "EVENT_MANAGEMENT");
        // Brand Campaigns workflow is removed for Event Management (Sponsorship Opportunities remains active on /api/sponsorships)
        mockMvc.perform(get("/api/workflow/brand-campaigns")
                        .param("q", "Summer Fizz")
                        .param("location", "Mumbai")
                        .session(orgSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/workflow/brand-campaigns/" + camp.getId() + "/pitch").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"portfolioUrl\":\"https://ew.in/org\",\"quoteInr\":45000,\"pitchMessage\":\"Promote at our concert\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/brand-campaigns/my-pitches").session(orgSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/brand-companies").param("q", bp.getBrandName()).session(orgSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/workflow/brand-companies/" + bp.getId() + "/request").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"VIP Lounge Sponsorship\",\"quoteInr\":30000,\"pitchMessage\":\"Promote at VIP lounge\"}"))
                .andExpect(status().isForbidden());

        // Professionals / Actors remain able to browse & pitch Brand Campaigns
        ensureApprovedUser("Test Actor", "test.actor.bc@ew.com", "actor123", UserRole.ACTOR);
        MockHttpSession actorSession = loginAs(mockMvc, "/api/auth/actors/login", "test.actor.bc@ew.com", "actor123", "ACTOR");
        mockMvc.perform(get("/api/workflow/brand-campaigns")
                        .param("q", "Summer Fizz")
                        .param("location", "Mumbai")
                        .session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Summer Fizz Launch"));

        MvcResult pitchRes = mockMvc.perform(post("/api/workflow/brand-campaigns/" + camp.getId() + "/pitch").session(actorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"portfolioUrl\":\"https://ew.in/actor\",\"quoteInr\":45000,\"pitchMessage\":\"Promote on reels\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Long pitchId = Long.valueOf(String.valueOf(readMap(pitchRes).get("pitchId")));

        MockHttpSession brandSession = loginAs(mockMvc, "/api/auth/brands/login", "test.brand@ew.com", "brand123", "BRAND");
        mockMvc.perform(patch("/api/v1/brand/" + bp.getId() + "/pitches/" + pitchId + "/status").session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        MvcResult myPitchesRes = mockMvc.perform(get("/api/workflow/brand-campaigns/my-pitches").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$[0].contract.agreedAmount").value(45000))
                .andExpect(jsonPath("$[0].payment.totalAmount").value(45000))
                .andExpect(jsonPath("$[0].payment.paymentStatus").value("PENDING"))
                .andReturn();
        List<Map<String, Object>> myPitches = readList(myPitchesRes);
        @SuppressWarnings("unchecked")
        Map<String, Object> contractMap = (Map<String, Object>) myPitches.get(0).get("contract");
        Long contractId = Long.valueOf(String.valueOf(contractMap.get("id")));

        mockMvc.perform(post("/api/workflow/brand-campaigns/contracts/" + contractId + "/sign").session(actorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractStatus").value("ACCEPTED"));
    }
}
