package com.example.demo;

import com.example.demo.model.EmailOtpVerification;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.EmailOtpVerificationRepository;
import com.example.demo.repository.UserAccountRepository;
import jakarta.mail.BodyPart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(
        classes = EntertainmentWorldApplication.class,
        properties = {
                "spring.mail.username=noreply@entertainmentworld.test",
                "spring.mail.password=test-smtp-secret",
                "app.mail.from=noreply@entertainmentworld.test",
                "app.mail.enabled=true"
        }
)
@Transactional
class EmailOtpAndApprovalIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EmailOtpVerificationRepository otpRepository;

    @MockitoBean
    private JavaMailSender javaMailSender;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        when(javaMailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
    }

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.org";
    }

    private String extractHtml(MimeMessage msg) throws Exception {
        msg.saveChanges();
        String html = findPartContent(msg.getContent(), true);
        if (html != null) {
            return html;
        }
        String fallback = findPartContent(msg.getContent(), false);
        if (fallback != null) {
            return fallback;
        }
        throw new IllegalStateException("Could not extract HTML body from MimeMessage");
    }

    private String findPartContent(Object content, boolean htmlOnly) throws Exception {
        if (content instanceof java.io.InputStream is) {
            content = new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        if (content instanceof String str) {
            if (!htmlOnly || str.contains("<")) {
                return str;
            }
            return null;
        }
        if (content instanceof MimeMultipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart part = multipart.getBodyPart(i);
                String found = findPartContent(part.getContent(), htmlOnly);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private String extractOtpFromHtml(String html) {
        Matcher m = Pattern.compile(">(\\d{6})</div>").matcher(html);
        assertTrue(m.find(), "Expected 6-digit OTP inside email HTML");
        return m.group(1);
    }

    private String sendAndCaptureOtp(String email, String role) throws Exception {
        reset(javaMailSender);
        when(javaMailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", not(containsString("otpHash"))))
                .andExpect(jsonPath("$.otp").doesNotExist());

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, times(1)).send(captor.capture());
        String html = extractHtml(captor.getValue());
        assertTrue(html.contains("5 minutes"), "Email should mention 5-minute expiry");
        assertTrue(html.contains("Never share this OTP"), "Email should contain security warning");
        return extractOtpFromHtml(html);
    }

    private void verifyOtp(String email, String role, String otp) throws Exception {
        mockMvc.perform(post("/api/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\",\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));
    }

    private UserAccount createAdmin(String email, String rawPassword) {
        UserAccount admin = new UserAccount("Test Admin", email, rawPassword, UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        admin.setEmailVerified(true);
        return userAccountRepository.save(admin);
    }

    private List<EmailOtpVerification> findOtps(String email, UserRole role) {
        return otpRepository.findAll().stream()
                .filter(o -> email.equalsIgnoreCase(o.getEmail()) && role == o.getRole())
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .toList();
    }

    private MockMultipartHttpServletRequestBuilder buildDocumentRegistration(String endpoint, String fullName, String email, String orgName) {
        MockMultipartFile docFile = new MockMultipartFile(
                "documentFile", "license.pdf", "application/pdf", "PDF-DATA".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile logoFile = new MockMultipartFile(
                "logoFile", "logo.png", "image/png", "PNG-LOGO".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile coverFile = new MockMultipartFile(
                "coverFile", "cover.jpg", "image/jpeg", "JPG-COVER".getBytes(StandardCharsets.UTF_8));

        return (MockMultipartHttpServletRequestBuilder) multipart(endpoint)
                .file(docFile)
                .file(logoFile)
                .file(coverFile)
                .param("fullName", fullName)
                .param("email", email)
                .param("password", "Secret123!")
                .param("organizationName", orgName)
                .param("designation", "Managing Director")
                .param("phone", "+91 9876543210")
                .param("alternatePhone", "+91 9123456780")
                .param("yearsInBusiness", "5")
                .param("venuesManaged", "2")
                .param("country", "India")
                .param("state", "Karnataka")
                .param("city", "Bengaluru")
                .param("pincode", "560001")
                .param("websiteUrl", "https://studios.example.org")
                .param("documentType", "Business License")
                .param("documentNumber", "BL-" + UUID.randomUUID().toString().substring(0, 6))
                .param("acceptedTerms", "true")
                .param("acceptedPrivacyPolicy", "true");
    }

    @Test
    void testInvalidEmailAndAlreadyRegisteredEmailRejected() throws Exception {
        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"role\":\"VENDOR\"}"))
                .andExpect(status().isBadRequest());

        String existingEmail = uniqueEmail("existing");
        UserAccount existing = new UserAccount("Existing Vendor", existingEmail, "Secret123!", UserRole.VENDOR);
        existing.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(existing);

        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + existingEmail + "\",\"role\":\"VENDOR\"}"))
                .andExpect(status().isConflict());

        verify(javaMailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void testSmtpFailureReturns503() throws Exception {
        doThrow(new MailSendException("SMTP connection refused"))
                .when(javaMailSender).send(any(MimeMessage.class));

        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + uniqueEmail("smtpfail") + "\",\"role\":\"VENDOR\"}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void testOtpCooldownRateLimitExpiryAttemptsAndReuse() throws Exception {
        String email = uniqueEmail("otprules");
        sendAndCaptureOtp(email, "VENDOR");

        // Resend cooldown within 60s -> 429
        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"VENDOR\"}"))
                .andExpect(status().isTooManyRequests());

        // 5 wrong OTP attempts -> 400 and invalidates OTP
        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/auth/otp/verify")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"role\":\"VENDOR\",\"otp\":\"000000\"}"))
                    .andExpect(status().isBadRequest());
        }
        assertTrue(findOtps(email, UserRole.VENDOR).get(0).isInvalidated());

        // Bypass cooldown in DB to request a fresh OTP and test expiry
        List<EmailOtpVerification> records = findOtps(email, UserRole.VENDOR);
        records.forEach(r -> r.setResendAvailableAt(LocalDateTime.now().minusSeconds(5)));
        otpRepository.saveAll(records);

        String otp2 = sendAndCaptureOtp(email, "VENDOR");
        EmailOtpVerification latest = findOtps(email, UserRole.VENDOR).get(0);
        latest.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        otpRepository.save(latest);

        mockMvc.perform(post("/api/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"VENDOR\",\"otp\":\"" + otp2 + "\"}"))
                .andExpect(status().isBadRequest());

        // Rate limit: 5 requests within 15 minutes -> 6th fails with 429
        String rateEmail = uniqueEmail("ratelimit");
        for (int i = 0; i < 5; i++) {
            sendAndCaptureOtp(rateEmail, "EVENT_MANAGEMENT");
            EmailOtpVerification r = findOtps(rateEmail, UserRole.EVENT_MANAGEMENT).get(0);
            r.setResendAvailableAt(LocalDateTime.now().minusSeconds(5));
            otpRepository.save(r);
        }
        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + rateEmail + "\",\"role\":\"EVENT_MANAGEMENT\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void testRegistrationRequiresVerifiedOtpAndBlocksEmailMismatch() throws Exception {
        String email = uniqueEmail("unverified");

        // 1. Register without OTP -> 403
        mockMvc.perform(buildDocumentRegistration("/api/auth/vendors/register", "Unverified Vendor", email, "Unverified Studios"))
                .andExpect(status().isForbidden());

        // 2. Verify OTP for email A, try registering email B -> 403
        String verifiedEmailA = uniqueEmail("verifiedA");
        String otpA = sendAndCaptureOtp(verifiedEmailA, "VENDOR");
        verifyOtp(verifiedEmailA, "VENDOR", otpA);

        mockMvc.perform(buildDocumentRegistration("/api/auth/vendors/register", "Mismatch Vendor", uniqueEmail("mismatchB"), "Mismatch Studios"))
                .andExpect(status().isForbidden());
    }

    @Test
    void testFullVendorRegistrationPendingBlockAndAdminApproveRejectFlow() throws Exception {
        String adminEmail = uniqueEmail("admin");
        createAdmin(adminEmail, "AdminPass123!");

        String vendorEmail = uniqueEmail("vendor-flow");
        String otp = sendAndCaptureOtp(vendorEmail, "VENDOR");
        verifyOtp(vendorEmail, "VENDOR", otp);

        mockMvc.perform(buildDocumentRegistration("/api/auth/vendors/register", "Aarav Venues", vendorEmail, "Aarav Palace"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));

        UserAccount savedVendor = userAccountRepository.findByEmailAndRole(vendorEmail, UserRole.VENDOR).orElseThrow();
        assertEquals(VerificationStatus.PENDING, savedVendor.getVerificationStatus());
        assertTrue(savedVendor.isEmailVerified());
        assertNotNull(savedVendor.getEmailVerifiedAt());

        // OTP marked used after registration
        EmailOtpVerification otpRecord = findOtps(vendorEmail, UserRole.VENDOR).get(0);
        assertTrue(otpRecord.isUsed());

        // Pending user cannot log in -> 403
        mockMvc.perform(post("/api/auth/vendors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + vendorEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isForbidden());

        // Log in as Admin
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + adminEmail + "\",\"password\":\"AdminPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);
        assertNotNull(adminSession);

        // Admin rejects first with reason -> sends email & sets REJECTED -> login blocked
        mockMvc.perform(post("/api/admin/verifications/" + savedVendor.getId() + "/reject")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Incomplete GST document\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        UserAccount rejectedVendor = userAccountRepository.findById(savedVendor.getId()).orElseThrow();
        assertEquals(VerificationStatus.REJECTED, rejectedVendor.getVerificationStatus());
        assertEquals("Incomplete GST document", rejectedVendor.getRejectionReason());

        mockMvc.perform(post("/api/auth/vendors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + vendorEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isForbidden());

        // Admin approves -> sends email & sets APPROVED -> login succeeds
        mockMvc.perform(post("/api/admin/verifications/" + savedVendor.getId() + "/approve")
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        MvcResult vendorLogin = mockMvc.perform(post("/api/auth/vendors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + vendorEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(vendorEmail))
                .andReturn();

        MockHttpSession vendorSession = (MockHttpSession) vendorLogin.getRequest().getSession(false);
        assertNotNull(vendorSession);

        mockMvc.perform(get("/api/vendor/dashboard").session(vendorSession))
                .andExpect(status().isOk());

        // If account is moved back to PENDING while session exists, protected API rejects with 403
        UserAccount reload = userAccountRepository.findById(savedVendor.getId()).orElseThrow();
        reload.setVerificationStatus(VerificationStatus.PENDING);
        userAccountRepository.save(reload);

        mockMvc.perform(get("/api/vendor/dashboard").session(vendorSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void testProfessionalAndEventOrganizerOtpRegistrationAndPendingBlock() throws Exception {
        // Professional (ACTOR)
        String actorEmail = uniqueEmail("actor");
        String actorOtp = sendAndCaptureOtp(actorEmail, "ACTOR");
        verifyOtp(actorEmail, "ACTOR", actorOtp);

        MockMultipartFile photoFile = new MockMultipartFile(
                "photoFile", "avatar.jpg", "image/jpeg", "JPG-DATA".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/auth/actors/register")
                        .file(photoFile)
                        .param("fullName", "Kiran Rao")
                        .param("email", actorEmail)
                        .param("password", "Secret123!")
                        .param("professionalCategory", "Actor")
                        .param("actingStartAge", "22")
                        .param("phone", "+91 9876543210")
                        .param("city", "Mumbai"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));

        UserAccount savedActor = userAccountRepository.findByEmailAndRole(actorEmail, UserRole.ACTOR).orElseThrow();
        assertEquals(VerificationStatus.APPROVED, savedActor.getVerificationStatus());

        mockMvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + actorEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Event Management
        String eventEmail = uniqueEmail("event");
        String eventOtp = sendAndCaptureOtp(eventEmail, "EVENT_MANAGEMENT");
        verifyOtp(eventEmail, "EVENT_MANAGEMENT", eventOtp);

        mockMvc.perform(buildDocumentRegistration("/api/auth/events/register", "Neha Events", eventEmail, "Starlight Live"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));

        UserAccount savedEvent = userAccountRepository.findByEmailAndRole(eventEmail, UserRole.EVENT_MANAGEMENT).orElseThrow();
        assertEquals(VerificationStatus.PENDING, savedEvent.getVerificationStatus());

        mockMvc.perform(post("/api/auth/events/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + eventEmail + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void testCastingCompanyRegistrationRequiresOtpAndMarksEmailVerified() throws Exception {
        String castingEmail = uniqueEmail("casting");
        MockMultipartFile logoFile = new MockMultipartFile(
                "companyLogo", "studio-logo.png", "image/png", "PNG-LOGO".getBytes(StandardCharsets.UTF_8));

        MockMultipartHttpServletRequestBuilder withoutOtp = (MockMultipartHttpServletRequestBuilder) multipart("/api/auth/register")
                .file(logoFile)
                .param("representativeName", "Meera Kapoor")
                .param("companyName", "Spotlight Casting")
                .param("companyEmail", castingEmail)
                .param("contactNumber", "+91 9876543210")
                .param("password", "Secret123!")
                .param("confirmPassword", "Secret123!")
                .param("companyAddress", "12 Film Nagar")
                .param("city", "Mumbai")
                .param("state", "Maharashtra")
                .param("country", "India")
                .param("companyDescription", "Feature film casting studio")
                .param("termsAccepted", "true");

        mockMvc.perform(withoutOtp)
                .andExpect(status().isForbidden());

        String otp = sendAndCaptureOtp(castingEmail, "CASTING");
        verifyOtp(castingEmail, "CASTING", otp);

        MvcResult created = mockMvc.perform(multipart("/api/auth/register")
                        .file(logoFile)
                        .param("representativeName", "Meera Kapoor")
                        .param("companyName", "Spotlight Casting")
                        .param("companyEmail", castingEmail)
                        .param("contactNumber", "+91 9876543210")
                        .param("password", "Secret123!")
                        .param("confirmPassword", "Secret123!")
                        .param("companyAddress", "12 Film Nagar")
                        .param("city", "Mumbai")
                        .param("state", "Maharashtra")
                        .param("country", "India")
                        .param("companyDescription", "Feature film casting studio")
                        .param("termsAccepted", "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.company.emailVerification").value("Verified"))
                .andReturn();

        Matcher logoMatcher = Pattern.compile("\"companyLogoPath\":\"([^\"]+)\"")
                .matcher(created.getResponse().getContentAsString());
        if (logoMatcher.find()) {
            java.nio.file.Path diskPath = java.nio.file.Paths.get("." + logoMatcher.group(1)).toAbsolutePath().normalize();
            java.nio.file.Files.deleteIfExists(diskPath);
        }
    }
}
