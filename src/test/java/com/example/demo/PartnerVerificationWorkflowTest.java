package com.example.demo;

import com.example.demo.model.EmailOtpVerification;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.EmailOtpVerificationRepository;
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

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class PartnerVerificationWorkflowTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EmailOtpVerificationRepository emailOtpVerificationRepository;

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

    private MockHttpSession loginAdmin(MockMvc mockMvc) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@entertainmentworld.com\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void allFourPartnerPortalsRequireAdminApprovalBeforeLogin() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        MockHttpSession adminSession = loginAdmin(mockMvc);
        String suffix = String.valueOf(System.currentTimeMillis());

        record PartnerCase(String registerUrl, String loginUrl, UserRole role, String expectedRedirect) {}
        List<PartnerCase> cases = List.of(
                new PartnerCase("/api/auth/events/register", "/api/auth/events/login", UserRole.EVENT_MANAGEMENT, "/dashboards/events.html"),
                new PartnerCase("/api/auth/casting/register", "/api/auth/casting/login", UserRole.CASTING, "/dashboard.html"),
                new PartnerCase("/api/auth/brands/register", "/api/auth/brands/login", UserRole.BRAND, "/dashboards/brands.html")
        );

        for (PartnerCase tc : cases) {
            String email = "wf-" + tc.role().name().toLowerCase() + "-" + suffix + "@test-ew.com";
            markOtpVerified(email, tc.role());
            MockMultipartFile doc = new MockMultipartFile(
                    "documentFile",
                    "kyc-doc.pdf",
                    MediaType.APPLICATION_PDF_VALUE,
                    "%PDF-1.4 test document".getBytes(StandardCharsets.UTF_8)
            );

            // 1. Register with document upload -> PENDING
            mockMvc.perform(multipart(tc.registerUrl())
                            .file(doc)
                            .param("fullName", "Test Partner")
                            .param("email", email)
                            .param("password", "secret123")
                            .param("organizationName", "Test Org " + tc.role().name())
                            .param("documentType", "Business License")
                            .param("documentNumber", "DOC-2026-99")
                            .param("acceptedTerms", "true")
                            .param("acceptedPrivacyPolicy", "true"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message", containsString("waiting for Admin approval")));

            // 2. Login before Admin approval -> 403 Forbidden
            String loginJson = "{\"email\":\"" + email + "\",\"password\":\"secret123\"}";
            mockMvc.perform(post(tc.loginUrl())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginJson))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message", containsString("waiting for Admin approval")));

            UserAccount saved = userAccountRepository.findByEmailAndRole(email, tc.role()).orElseThrow();

            // 3. Admin lists verifications & views uploaded document
            mockMvc.perform(get("/api/admin/verifications").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].email", hasItem(email)));

            mockMvc.perform(get("/api/admin/verifications/" + saved.getId() + "/document").session(adminSession))
                    .andExpect(status().isOk());

            // 4. Admin approves account
            mockMvc.perform(post("/api/admin/verifications/" + saved.getId() + "/approve").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("APPROVED"));

            // 5. Partner logs in after approval -> 200 OK & dashboard redirect
            mockMvc.perform(post(tc.loginUrl())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginJson))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.redirectUrl").value(tc.expectedRedirect()));
        }
    }

    @Test
    void rejectedPartnerCannotLogin() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        MockHttpSession adminSession = loginAdmin(mockMvc);
        String email = "rejected-casting-" + System.currentTimeMillis() + "@test-ew.com";
        markOtpVerified(email, UserRole.CASTING);
        MockMultipartFile doc = new MockMultipartFile(
                "documentFile", "license.png", MediaType.IMAGE_PNG_VALUE, new byte[]{1, 2, 3, 4});

        mockMvc.perform(multipart("/api/auth/casting/register")
                        .file(doc)
                        .param("fullName", "Rejected Casting")
                        .param("email", email)
                        .param("password", "secret123")
                        .param("organizationName", "Rejected Org")
                        .param("documentType", "Business License")
                        .param("documentNumber", "REJ-001")
                        .param("acceptedTerms", "true")
                        .param("acceptedPrivacyPolicy", "true"))
                .andExpect(status().isCreated());

        UserAccount saved = userAccountRepository.findByEmailAndRole(email, UserRole.CASTING).orElseThrow();

        mockMvc.perform(post("/api/admin/verifications/" + saved.getId() + "/reject").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(post("/api/auth/casting/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("rejected")));
    }

    @Test
    void publicWorkflowAndVenueEndpointsRespondOk() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        MockHttpSession adminSession = loginAdmin(mockMvc);

        mockMvc.perform(get("/api/workflow/opportunities").session(adminSession))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/venues"))
                .andExpect(status().isOk());
    }

    @Test
    void castingCompanyRequiresManualAdminApprovalAndMonitoringApproveUnlocksDashboard() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        MockHttpSession adminSession = loginAdmin(mockMvc);
        String email = "casting-sync-" + System.currentTimeMillis() + "@test-ew.com";
        markOtpVerified(email, UserRole.CASTING);
        MockMultipartFile logo = new MockMultipartFile(
                "companyLogo", "logo.png", MediaType.IMAGE_PNG_VALUE, new byte[]{1, 2, 3, 4});

        mockMvc.perform(multipart("/api/auth/register")
                        .file(logo)
                        .param("representativeName", "Manual Check Rep")
                        .param("companyName", "Manual Check Studio")
                        .param("companyEmail", email)
                        .param("contactNumber", "+91 9876543210")
                        .param("password", "secret1234")
                        .param("confirmPassword", "secret1234")
                        .param("companyAddress", "123 Studio Rd")
                        .param("city", "Bengaluru")
                        .param("state", "Karnataka")
                        .param("country", "India")
                        .param("companyDescription", "Casting studio awaiting manual admin approval")
                        .param("termsAccepted", "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.company.accountStatus").value("Pending"))
                .andExpect(jsonPath("$.redirectTarget").value("/company-status.html"));

        // Before Admin approval, company login routes to /company-status.html (never auto-approved)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"secret1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.accountStatus").value("Pending"))
                .andExpect(jsonPath("$.redirectTarget").value("/company-status.html"));

        UserAccount saved = userAccountRepository.findByEmailAndRole(email, UserRole.CASTING).orElseThrow();

        // Admin approves via Users & Partners Live Database Users endpoint (/api/admin/monitoring/users/{id}/status)
        mockMvc.perform(post("/api/admin/monitoring/users/" + saved.getId() + "/status")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));

        // After manual Admin approval, company login unlocks /dashboard.html
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"secret1234\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company.accountStatus").value("Approved"))
                .andExpect(jsonPath("$.redirectTarget").value("/dashboard.html"));
    }
}
