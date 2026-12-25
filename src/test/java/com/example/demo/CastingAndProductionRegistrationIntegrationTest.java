package com.example.demo;

import com.example.demo.model.EmailOtpVerification;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.EmailOtpVerificationRepository;
import com.example.demo.repository.ProductionHouseRepository;
import com.example.demo.repository.UserAccountRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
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
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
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
class CastingAndProductionRegistrationIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private CastingCompanyRepository castingCompanyRepository;

    @Autowired
    private ProductionHouseRepository productionHouseRepository;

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

    private String findPartContent(Object content, boolean htmlOnly) throws Exception {
        if (content instanceof java.io.InputStream is) {
            content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (content instanceof String str) {
            if (!htmlOnly || str.contains("<")) return str;
            return null;
        }
        if (content instanceof MimeMultipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart part = multipart.getBodyPart(i);
                String found = findPartContent(part.getContent(), htmlOnly);
                if (found != null) return found;
            }
        }
        return null;
    }

    private String sendAndVerifyOtp(String email, String role) throws Exception {
        reset(javaMailSender);
        when(javaMailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, atLeastOnce()).send(captor.capture());
        String otp = null;
        for (MimeMessage candidate : captor.getAllValues()) {
            candidate.saveChanges();
            var recipients = candidate.getAllRecipients();
            boolean matchesRecipient = recipients != null && java.util.Arrays.stream(recipients)
                    .anyMatch(a -> email.equalsIgnoreCase(String.valueOf(a)));
            if (!matchesRecipient) continue;
            String html = findPartContent(candidate.getContent(), true);
            if (html == null) html = findPartContent(candidate.getContent(), false);
            Matcher m = Pattern.compile(">(\\d{6})</div>").matcher(html != null ? html : "");
            if (m.find()) {
                otp = m.group(1);
            }
        }
        assertNotNull(otp, "Expected 6-digit OTP in email HTML for " + email);

        mockMvc.perform(post("/api/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\",\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));
        return otp;
    }

    private List<EmailOtpVerification> findOtps(String email, UserRole role) {
        return otpRepository.findAll().stream()
                .filter(o -> email.equalsIgnoreCase(o.getEmail()) && role == o.getRole())
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .toList();
    }

    @Test
    void castingRegistrationPreservesOtpOnValidationFailureAndTruncatesLongFieldsCleanly() throws Exception {
        String email = uniqueEmail("casting-studio");
        sendAndVerifyOtp(email, "CASTING");

        MockMultipartFile badLogo = new MockMultipartFile(
                "companyLogo", "logo.png", "image/png", "PNGDATA".getBytes(StandardCharsets.UTF_8));

        // 1. Failing attempt (invalid year) must NOT burn the verified OTP
        mockMvc.perform(multipart("/api/auth/register")
                        .file(badLogo)
                        .param("representativeName", "Rep Name")
                        .param("companyName", "Long Studio Banner")
                        .param("companyEmail", email)
                        .param("contactNumber", "+91 9876543210")
                        .param("password", "StudioPass@123")
                        .param("confirmPassword", "StudioPass@123")
                        .param("companyAddress", "Film Nagar Road 12")
                        .param("city", "Hyderabad")
                        .param("state", "Telangana")
                        .param("country", "India")
                        .param("yearEstablished", "1800")
                        .param("companyDescription", "Short bio")
                        .param("termsAccepted", "true"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());

        EmailOtpVerification otpAfterFail = findOtps(email, UserRole.CASTING).get(0);
        assertTrue(otpAfterFail.isVerified(), "OTP should stay verified");
        assertFalse(otpAfterFail.isUsed(), "OTP must NOT be burned when registration fails validation");
        assertFalse(castingCompanyRepository.existsByCompanyEmailIgnoreCase(email));

        // 2. Retry with very long description (>500 chars), >150 company name, >30 phone, >80 city, and long filename
        String longFilename = "studio_logo_" + "x".repeat(160) + ".png";
        MockMultipartFile logo = new MockMultipartFile(
                "companyLogo", longFilename, "image/png", "PNGDATA".getBytes(StandardCharsets.UTF_8));
        String longBio = "Casting for feature films, web series, ad campaigns, and PAN-India theatrical releases. ".repeat(12);
        String longCompany = "Grand Horizon Pan India Casting & Motion Pictures Entertainment Pvt Ltd " + "Z".repeat(120);
        String longPhone = "+91 98765 43210 / +91 99887 76655 ext 1029";
        String longCity = "Hyderabad Film City Metropolitan Zone " + "C".repeat(70);

        MvcResult regResult = mockMvc.perform(multipart("/api/auth/register")
                        .file(logo)
                        .param("representativeName", "Ramesh Representative")
                        .param("companyName", longCompany)
                        .param("companyEmail", email)
                        .param("contactNumber", longPhone)
                        .param("password", "StudioPass@123")
                        .param("confirmPassword", "StudioPass@123")
                        .param("companyAddress", "Jubilee Hills")
                        .param("city", longCity)
                        .param("state", "Telangana")
                        .param("country", "India")
                        .param("yearEstablished", "2020")
                        .param("companyDescription", longBio)
                        .param("organizationType", "Casting Agency")
                        .param("termsAccepted", "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.redirectTarget").value("/company-status.html"))
                .andReturn();

        CastingCompany savedCompany = castingCompanyRepository.findByCompanyEmailIgnoreCase(email).orElseThrow();
        assertTrue(savedCompany.getCompanyLogoPath().length() <= 500);
        UserAccount syncedUser = userAccountRepository.findByEmailAndRole(email, UserRole.CASTING).orElseThrow();
        assertTrue(syncedUser.getPortfolioOrBio().length() <= 500);
        assertTrue(syncedUser.getOrganizationName().length() <= 150);
        assertTrue(syncedUser.getPhone().length() <= 30);
        assertTrue(syncedUser.getCity().length() <= 80);

        EmailOtpVerification otpAfterSuccess = findOtps(email, UserRole.CASTING).get(0);
        assertTrue(otpAfterSuccess.isUsed(), "OTP must be marked used after registration succeeds");

        MockHttpSession session = (MockHttpSession) regResult.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true));
        // CASTING session is bound (403 awaiting Admin approval rather than 401 unauthenticated)
        mockMvc.perform(get("/api/platform/profile").header("X-EW-Portal-Role", "CASTING").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void productionHouseRegistrationHandlesLongDescriptionAndOpensSessionCleanly() throws Exception {
        String email = uniqueEmail("ph-studio");
        MockMultipartFile regCert = new MockMultipartFile(
                "companyRegCert", "cert.pdf", "application/pdf", "%PDF-1.4\n".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile gstPan = new MockMultipartFile(
                "gstOrPan", "pan.png", "image/png", "PNGPAN".getBytes(StandardCharsets.UTF_8));

        String longDesc = "Full-service motion picture and OTT original production house across Telugu, Hindi, and Tamil markets. ".repeat(10);
        String proofsJson = "["
                + "{\"projectName\":\"Project One\",\"projectType\":\"Film\",\"releaseYear\":\"2023\",\"roleDescription\":\"Producer\",\"projectLink\":\"https://youtube.com/watch?v=1\",\"posterOrImdbLink\":\"\"},"
                + "{\"projectName\":\"Project Two\",\"projectType\":\"Web Series\",\"releaseYear\":\"2024\",\"roleDescription\":\"Banner\",\"projectLink\":\"https://youtube.com/watch?v=2\",\"posterOrImdbLink\":\"\"}"
                + "]";

        MvcResult res = mockMvc.perform(multipart("/api/auth/production-house/register")
                        .file(regCert)
                        .file(gstPan)
                        .param("companyName", "Silver Screen Productions " + "A".repeat(160))
                        .param("companyType", "Private Limited")
                        .param("yearEstablished", "2021")
                        .param("registeredOfficeAddress", "Road No 45 Jubilee Hills")
                        .param("city", "Hyderabad " + "X".repeat(90))
                        .param("state", "Telangana")
                        .param("officialEmail", email)
                        .param("phoneNumber", "+91 9876543210 / 040-23456789 ext 99")
                        .param("description", longDesc)
                        .param("contactPersonName", "Deekshith Kumar")
                        .param("contactPersonDesignation", "Executive Producer")
                        .param("contactPersonMobile", "+91 9876543210")
                        .param("contactPersonEmail", email)
                        .param("password", "ProdHouse@123")
                        .param("newcomerWithoutPastProjects", "false")
                        .param("projectProofsJson", proofsJson)
                        .param("termsAccepted", "true")
                        .param("noActorFeeDeclared", "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.redirectTarget").value("/dashboards/production-house.html"))
                .andReturn();

        UserAccount phUser = userAccountRepository.findByEmailAndRole(email, UserRole.PRODUCTION_HOUSE).orElseThrow();
        assertTrue(phUser.getPortfolioOrBio().length() <= 500);
        assertTrue(phUser.getOrganizationName().length() <= 150);
        assertTrue(phUser.getPhone().length() <= 30);
        assertTrue(phUser.getCity().length() <= 80);
        assertNotNull(productionHouseRepository.findByUserAccountId(phUser.getId()).orElse(null));

        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/api/production-house/overview").header("X-EW-Portal-Role", "PRODUCTION_HOUSE").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productionHouse.officialEmail").value(email));
        mockMvc.perform(get("/api/platform/announcements").header("X-EW-Portal-Role", "PRODUCTION_HOUSE").session(session))
                .andExpect(status().isOk());
    }
}
