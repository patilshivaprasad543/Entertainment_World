package com.example.demo.security;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class SecurityAuditIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private MockHttpSession loginAs(String endpoint, String email, String pw) throws Exception {
        MvcResult res = mvc.perform(post(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + pw + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }

    @Test
    void rejectsUnauthenticatedAndForgedIdentityHeaders() throws Exception {
        mvc.perform(get("/api/users/dashboard/overview")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/overview-metrics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/platform/support/tickets")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/platform/profile")).andExpect(status().isUnauthorized());

        // Spoofed identity headers/params without valid HttpSession must still fail closed
        mvc.perform(get("/api/admin/users")
                        .header("X-User-Id", "1")
                        .header("X-Role", "ADMIN")
                        .param("userId", "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesVerticalAndHorizontalRoleIsolationAndBlocksSuspendedPendingUsers() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);

        UserAccount userA = new UserAccount("User A", "sec-ua-" + sfx + "@test.org", "Secret123!", UserRole.USER);
        userA.setVerificationStatus(VerificationStatus.APPROVED);
        userA.setEmailVerified(true);
        userRepo.save(userA);

        UserAccount userB = new UserAccount("User B", "sec-ub-" + sfx + "@test.org", "Secret123!", UserRole.USER);
        userB.setVerificationStatus(VerificationStatus.APPROVED);
        userB.setEmailVerified(true);
        userRepo.save(userB);

        UserAccount actor = new UserAccount("Actor Sec", "sec-act-" + sfx + "@test.org", "Secret123!", UserRole.ACTOR);
        actor.setVerificationStatus(VerificationStatus.APPROVED);
        actor.setEmailVerified(true);
        userRepo.save(actor);

        UserAccount vendor = new UserAccount("Vendor", "sec-vendor-" + sfx + "@test.org", "Secret123!", UserRole.VENDOR);
        vendor.setVerificationStatus(VerificationStatus.APPROVED);
        vendor.setEmailVerified(true);
        userRepo.save(vendor);

        UserAccount suspendedUser = new UserAccount("Suspended", "sec-susp-" + sfx + "@test.org", "Secret123!", UserRole.USER);
        suspendedUser.setVerificationStatus(VerificationStatus.APPROVED);
        suspendedUser.setEmailVerified(true);
        suspendedUser.setSuspended(true);
        userRepo.save(suspendedUser);

        MockHttpSession sessionA = loginAs("/api/auth/users/login", userA.getEmail(), "Secret123!");
        MockHttpSession sessionB = loginAs("/api/auth/users/login", userB.getEmail(), "Secret123!");
        MockHttpSession actorSession = loginAs("/api/auth/actors/login", actor.getEmail(), "Secret123!");
        MockHttpSession vendorSession = loginAs("/api/auth/vendors/login", vendor.getEmail(), "Secret123!");

        // Vertical privilege escalation blocked (USER -> ADMIN, ACTOR -> ADMIN, VENDOR -> USER)
        mvc.perform(get("/api/admin/users").session(sessionA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/overview-metrics").session(sessionA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payments").session(sessionA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").session(actorSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users/dashboard/overview").session(vendorSession)).andExpect(status().isForbidden());
        mvc.perform(post("/api/users/dashboard/downloads/record")
                        .session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieId\":1,\"title\":\"Hack\"}"))
                .andExpect(status().isForbidden());

        // Horizontal IDOR protection on Support Tickets (User A's ticket inaccessible to User B)
        MvcResult ticketRes = mvc.perform(post("/api/platform/support/tickets")
                        .session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Private Issue\",\"category\":\"GENERAL\",\"priority\":\"MEDIUM\",\"description\":\"My private order info\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ticketJson = objectMapper.readTree(ticketRes.getResponse().getContentAsString());
        long ticketId = ticketJson.get("id").asLong();

        mvc.perform(get("/api/platform/support/tickets/" + ticketId).session(sessionB))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/platform/support/tickets/" + ticketId + "/reply")
                        .session(sessionB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Unauthorized reply\"}"))
                .andExpect(status().isForbidden());

        // Suspended account cannot log in
        mvc.perform(post("/api/auth/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + suspendedUser.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void preventsSqlInjectionPathTraversalAndCredentialExposure() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        UserAccount user = new UserAccount("Sec Check", "sec-cred-" + sfx + "@test.org", "Secret123!", UserRole.USER);
        user.setVerificationStatus(VerificationStatus.APPROVED);
        user.setEmailVerified(true);
        userRepo.save(user);

        // SQL Injection attempts in login fail cleanly with 401 (never 200 or 500)
        mvc.perform(post("/api/auth/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"' OR '1'='1\",\"password\":\"' OR '1'='1\"}"))
                .andExpect(status().is4xxClientError())
                .andExpect(content().string(not(containsString("SQL"))));

        // Path traversal on photo serve endpoint never leaks server files
        mvc.perform(get("/api/auth/actors/photo/..%2f..%2fapplication.properties"))
                .andExpect(status().is4xxClientError());
        mvc.perform(get("/api/auth/actors/photo/../../build.gradle"))
                .andExpect(status().is4xxClientError());

        // Verify sensitive secrets/hashes never exposed in authenticated API responses
        MockHttpSession session = loginAs("/api/auth/users/login", user.getEmail(), "Secret123!");
        mvc.perform(get("/api/platform/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Secret123!"))))
                .andExpect(content().string(not(containsString("passwordHash"))));

        mvc.perform(get("/api/users/dashboard/overview").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Secret123!"))))
                .andExpect(content().string(not(containsString("razorpay.key.secret"))));
    }

    @Test
    void isolatesCoexistingPortalTabsInSameSessionSafelyWithoutPrivilegeBypass() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);

        UserAccount actor = new UserAccount("Pro Tab", "mt-act-" + sfx + "@test.org", "Secret123!", UserRole.ACTOR);
        actor.setVerificationStatus(VerificationStatus.APPROVED);
        actor.setEmailVerified(true);
        userRepo.save(actor);

        UserAccount organizer = new UserAccount("Org Tab", "mt-org-" + sfx + "@test.org", "Secret123!", UserRole.EVENT_MANAGEMENT);
        organizer.setVerificationStatus(VerificationStatus.APPROVED);
        organizer.setEmailVerified(true);
        userRepo.save(organizer);

        // Log into Professional first, then log into Event Management using the SAME browser HttpSession
        MvcResult actLogin = mvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + actor.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession sharedSession = (MockHttpSession) actLogin.getRequest().getSession(false);
        assertNotNull(sharedSession);

        mvc.perform(post("/api/auth/events/login")
                        .session(sharedSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + organizer.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk());

        // Each tab resolves its own authenticated identity cleanly without redirecting to the other portal
        mvc.perform(get("/api/auth/session")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "ACTOR,INFLUENCER,USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ACTOR"))
                .andExpect(jsonPath("$.dashboardUrl").value("/dashboards/unified.html"));

        mvc.perform(get("/api/auth/session")
                        .session(sharedSession)
                        .header("Referer", "http://localhost:8008/dashboards/events.html"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("EVENT_MANAGEMENT"))
                .andExpect(jsonPath("$.dashboardUrl").value("/dashboards/events.html"));

        mvc.perform(get("/api/subscriptions/my")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "ACTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ACTOR"));

        mvc.perform(get("/api/subscriptions/my")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "EVENT_MANAGEMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("EVENT_MANAGEMENT"));

        // Unauthenticated portal hint in shared session must FAIL CLOSED (never escalate or leak another role)
        mvc.perform(get("/api/admin/users")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "ADMIN"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/auth/session")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "VENDOR"))
                .andExpect(status().isUnauthorized());

        // Tab-scoped logout signs out ONLY ACTOR while leaving EVENT_MANAGEMENT active
        mvc.perform(post("/api/auth/logout")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "ACTOR"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/auth/session")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "ACTOR"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/auth/session")
                        .session(sharedSession)
                        .header("X-EW-Portal-Role", "EVENT_MANAGEMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("EVENT_MANAGEMENT"));
    }
}
