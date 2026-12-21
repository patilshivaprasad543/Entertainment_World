package com.example.demo;

import com.example.demo.model.CategoryVendorProfile;
import com.example.demo.model.EmailOtpVerification;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorProfile;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.CategoryVendorProfileRepository;
import com.example.demo.repository.EmailOtpVerificationRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorProfileRepository;
import com.example.demo.service.CategoryVendorService;
import com.example.demo.service.RoleAuthService;
import com.example.demo.service.VendorPortalService;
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
import java.nio.file.Files;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class VendorRegistrationIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private VendorProfileRepository vendorProfileRepository;

    @Autowired
    private CategoryVendorProfileRepository categoryVendorProfileRepository;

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

    @Test
    void venueVendorCanRegisterLoginAndLoadDashboardAndProfile() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "venue-vendor-" + suffix + "@example.org";
        markOtpVerified(email, UserRole.VENDOR);

        MockMultipartFile docFile = new MockMultipartFile(
                "documentFile", "license.pdf", "application/pdf", "PDF-DATA".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile logoFile = new MockMultipartFile(
                "logoFile", "logo.png", "image/png", "PNG-LOGO".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile coverFile = new MockMultipartFile(
                "coverFile", "cover.jpg", "image/jpeg", "JPG-COVER".getBytes(StandardCharsets.UTF_8));

        try {
            mockMvc.perform(multipart("/api/auth/vendors/register")
                            .file(docFile)
                            .file(logoFile)
                            .file(coverFile)
                            .param("fullName", "Rohan Deshmukh")
                            .param("email", email)
                            .param("password", "Secret123!")
                            .param("organizationName", "Grand Lotus Studios " + suffix)
                            .param("designation", "Managing Director")
                            .param("phone", "+91 9876543210")
                            .param("alternatePhone", "+91 9123456780")
                            .param("yearsInBusiness", "7")
                            .param("venuesManaged", "4")
                            .param("country", "India")
                            .param("state", "Karnataka")
                            .param("city", "Bengaluru")
                            .param("pincode", "560001")
                            .param("websiteUrl", "https://grandlotus.example.org")
                            .param("documentType", "Business License")
                            .param("documentNumber", "BL-" + suffix)
                            .param("acceptedTerms", "true")
                            .param("acceptedPrivacyPolicy", "true"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.email").value(email));

            UserAccount savedUser = userAccountRepository.findByEmailAndRole(email, UserRole.VENDOR).orElseThrow();
            assertEquals("+91 9876543210", savedUser.getPhone());
            assertEquals("Bengaluru", savedUser.getCity());

            VendorProfile profile = vendorProfileRepository.findByUserAccount(savedUser).orElseThrow();
            assertEquals("Managing Director", profile.getDesignation());
            assertEquals(7, profile.getYearsInBusiness());
            assertEquals(4, profile.getVenuesManaged());
            assertTrue(profile.isAcceptedTerms());
            assertTrue(profile.isAcceptedPrivacyPolicy());

            savedUser.setVerificationStatus(VerificationStatus.APPROVED);
            userAccountRepository.save(savedUser);

            MvcResult loginRes = mockMvc.perform(post("/api/auth/vendors/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"Secret123!\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.redirectUrl").value("/dashboards/vendors.html"))
                    .andReturn();

            MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);
            assertNotNull(session);

            mockMvc.perform(get("/api/vendor/dashboard").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.currentPlan").value("Vendors Basic"));

            mockMvc.perform(get("/api/vendors/profile").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.companyName").value("Grand Lotus Studios " + suffix))
                    .andExpect(jsonPath("$.city").value("Bengaluru"));
        } finally {
            userAccountRepository.findByEmailAndRole(email, UserRole.VENDOR).ifPresent(user -> {
                if (user.getDocumentFileName() != null) {
                    try { Files.deleteIfExists(RoleAuthService.UPLOAD_DIR.resolve(user.getDocumentFileName())); } catch (Exception ignored) {}
                }
                vendorProfileRepository.findByUserAccount(user).ifPresent(p -> {
                    if (p.getLogoFileName() != null) {
                        try { Files.deleteIfExists(VendorPortalService.LOGO_DIR.resolve(p.getLogoFileName())); } catch (Exception ignored) {}
                    }
                    if (p.getCoverImageFileName() != null) {
                        try { Files.deleteIfExists(VendorPortalService.COVER_DIR.resolve(p.getCoverImageFileName())); } catch (Exception ignored) {}
                    }
                });
            });
        }
    }

    @Test
    void venueVendorRegistrationRejectsMissingTermsOrPrivacy() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "venue-missing-terms-" + suffix + "@example.org";

        MockMultipartFile docFile = new MockMultipartFile(
                "documentFile", "license.pdf", "application/pdf", "PDF-DATA".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/auth/vendors/register")
                        .file(docFile)
                        .param("fullName", "Rohan Deshmukh")
                        .param("email", email)
                        .param("password", "Secret123!")
                        .param("organizationName", "Test Studio")
                        .param("documentType", "Business License")
                        .param("documentNumber", "BL-" + suffix)
                        .param("acceptedTerms", "true")
                        .param("acceptedPrivacyPolicy", "false"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        assertTrue(userAccountRepository.findByEmailAndRole(email, UserRole.VENDOR).isEmpty());
    }

    @Test
    void serviceVendorCanRegisterLoginAndLoadServiceDashboard() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "service-vendor-" + suffix + "@example.org";
        markOtpVerified(email, UserRole.VENDOR);

        MockMultipartFile logoFile = new MockMultipartFile(
                "logoFile", "logo.png", "image/png", "PNG-LOGO".getBytes(StandardCharsets.UTF_8));

        try {
            mockMvc.perform(multipart("/api/category-vendors/register")
                            .file(logoFile))
                    .andExpect(status().isGone())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.redirectUrl").value("/vendors-login.html"));
            assertTrue(userAccountRepository.findByEmailAndRole(email, UserRole.VENDOR).isEmpty());
        } finally {
            userAccountRepository.findByEmailAndRole(email, UserRole.VENDOR).ifPresent(user ->
                    categoryVendorProfileRepository.findByUserAccount(user).ifPresent(p -> {
                        if (p.getLogoFileName() != null) {
                            try { Files.deleteIfExists(CategoryVendorService.CAT_LOGO_DIR.resolve(p.getLogoFileName())); } catch (Exception ignored) {}
                        }
                    }));
        }
    }
}
