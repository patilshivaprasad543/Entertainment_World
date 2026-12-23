package com.talentplatform.brand;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.OrganizerProfile;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.OrganizerProfileRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromotionalVideo;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoRepository;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class EventSponsorshipAndFollowIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private OrganizerProfileRepository organizerProfileRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private BrandPromotionalVideoRepository videoRepo;
    @Autowired private VendorNotificationRepository vendorNotifRepo;
    @Autowired private ObjectMapper objectMapper;

    private MockHttpSession sessionFor(UserAccount user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthService.SESSION_USER_ID, user.getId());
        session.setAttribute(SessionAuthService.SESSION_USER_ROLE, user.getRole().name());
        session.setAttribute(SessionAuthService.SESSION_ROLE_PREFIX + user.getRole().name(), user.getId());
        return session;
    }

    @Test
    void fullSponsorshipMilestonePaymentBarterFollowAndAiContextFlow() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        long ts = System.nanoTime();

        // 1. Setup Brand, Event Company, User, Professional, Vendor
        UserAccount brandUser = new UserAccount("Nova Drinks Lead", "nova-" + ts + "@brand.test", "Pass@123", UserRole.BRAND);
        brandUser.setOrganizationName("Nova Beverages Pvt Ltd");
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Nova Beverages Pvt Ltd");
        brand.setAccountEmail(brandUser.getEmail());
        brand.setPlanType(PlanType.BRAND_GROWTH);
        brand.setLogoUrl("/uploads/nova-logo.png");
        brand = brandRepo.save(brand);

        BrandPromotionalVideo promoVideo = new BrandPromotionalVideo();
        promoVideo.setBrandId(brand.getId());
        promoVideo.setBrandName(brand.getBrandName());
        promoVideo.setTitle("Nova Summer Splash Commercial");
        promoVideo.setVideoUrl("https://youtu.be/dQw4w9WgXcQ");
        promoVideo.setCategory("Product Launch");
        promoVideo.setCreatedAt(LocalDateTime.now());
        videoRepo.save(promoVideo);

        UserAccount orgUser = new UserAccount("Pulse Events Director", "pulse-" + ts + "@events.test", "Pass@123", UserRole.EVENT_MANAGEMENT);
        orgUser.setOrganizationName("Pulse Live Events");
        orgUser.setVerificationStatus(VerificationStatus.APPROVED);
        orgUser = userRepo.save(orgUser);

        UserAccount fanUser = new UserAccount("Aarav Fan", "fan-" + ts + "@user.test", "Pass@123", UserRole.USER);
        fanUser.setVerificationStatus(VerificationStatus.APPROVED);
        fanUser = userRepo.save(fanUser);

        UserAccount proUser = new UserAccount("Riya Actor", "riya-" + ts + "@pro.test", "Pass@123", UserRole.ACTOR);
        proUser.setVerificationStatus(VerificationStatus.APPROVED);
        proUser = userRepo.save(proUser);

        UserAccount vendorUser = new UserAccount("StageCraft Vendors", "stage-" + ts + "@vendor.test", "Pass@123", UserRole.VENDOR);
        vendorUser.setOrganizationName("StageCraft Audio");
        vendorUser.setVerificationStatus(VerificationStatus.APPROVED);
        vendorUser = userRepo.save(vendorUser);

        MockHttpSession brandSession = sessionFor(brandUser);
        MockHttpSession orgSession = sessionFor(orgUser);
        MockHttpSession fanSession = sessionFor(fanUser);
        MockHttpSession proSession = sessionFor(proUser);
        MockHttpSession vendorSession = sessionFor(vendorUser);

        // 2. Follow the Brand across User, Professional, Event Management, and Vendor
        for (MockHttpSession s : List.of(fanSession, proSession, orgSession, vendorSession)) {
            mvc.perform(post("/api/brand-network/follow")
                            .session(s)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "brand_company_name", brand.getBrandName(),
                                    "brand_email", brand.getAccountEmail()
                            ))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.following").value(true))
                    .andExpect(jsonPath("$.id").doesNotExist());
        }

        // Verify Brand Followers Breakdown
        mvc.perform(get("/api/brand-network/brand-followers").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalFollowers").value(4))
                .andExpect(jsonPath("$.breakdown.Users").value(1))
                .andExpect(jsonPath("$.breakdown.Professionals").value(1))
                .andExpect(jsonPath("$.breakdown['Event Companies']").value(1))
                .andExpect(jsonPath("$.breakdown.Vendors").value(1));

        // 3. Event Management publishes 4-Tier Sponsorship Opportunity
        MvcResult oppRes = mvc.perform(post("/api/organizer/sponsorships/opportunities")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventTitle": "Bengaluru Soundwave Fest 2026",
                                  "category": "Music & Live Concert",
                                  "city": "Bengaluru",
                                  "startDate": "2026-12-20",
                                  "endDate": "2026-12-21",
                                  "expectedFootfall": 5000,
                                  "tiers": [
                                    {"tierName": "Title Sponsor", "enabled": true, "rateType": "INR", "rateInr": 200000, "deliverables": "Event naming rights, LED loop"},
                                    {"tierName": "Gold Sponsor", "enabled": true, "rateType": "INR", "rateInr": 100000, "deliverables": "Stage wing branding"},
                                    {"tierName": "Booth Partner", "enabled": true, "rateType": "INR", "rateInr": 50000, "deliverables": "10x10 kiosk"},
                                    {"tierName": "Product Barter", "enabled": true, "rateType": "Product Barter Value", "rateInr": 30000, "deliverables": "Free beverage hampers"}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.event_company_name").value("Pulse Live Events"))
                .andReturn();
        String oppCode = objectMapper.readTree(oppRes.getResponse().getContentAsString()).get("opportunityCode").asText();

        // 4. Brand searches by City & Budget
        mvc.perform(get("/api/brand/sponsorships/opportunities")
                        .session(brandSession)
                        .param("city", "Bengaluru")
                        .param("tierBudget", "250000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].opportunityCode").value(oppCode))
                .andExpect(jsonPath("$[0].id").doesNotExist());

        // 5. Brand applies for Title Sponsor (Cash 50/50 Milestone)
        MvcResult appRes = mvc.perform(post("/api/brand/sponsorships/apply")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "opportunityCode", oppCode,
                                "selectedTier", "Title Sponsor",
                                "brandLogoUrl", "/uploads/nova-logo.png",
                                "attachedPromoVideos", List.of(Map.of("title", promoVideo.getTitle(), "videoUrl", promoVideo.getVideoUrl())),
                                "customDeliverableNotes", "Play 30s ad every 20 mins on main LED."
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andReturn();
        String spnRef = objectMapper.readTree(appRes.getResponse().getContentAsString()).get("referenceCode").asText();

        // Verify follower received instant notification for sponsored event
        assertTrue(vendorNotifRepo.findByRecipientOrderByCreatedAtDesc(fanUser).stream()
                .anyMatch(n -> "BRAND_SPONSORED_EVENT".equals(n.getType())));

        // 6. Event Management accepts
        mvc.perform(post("/api/organizer/sponsorships/applications/" + spnRef + "/accept").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // 7. Brand pays 50% Advance via UPI + GSTIN
        mvc.perform(post("/api/brand/sponsorships/applications/" + spnRef + "/pay")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "ADVANCE", "paymentMethod": "UPI", "gstin": "29ABCDE1234F1Z5"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("ADVANCE_PAID_50"))
                .andExpect(jsonPath("$.status").value("ADVANCE_PAID"));

        // 8. Event Management uploads Proof of Sponsorship
        MockMultipartFile proofFile = new MockMultipartFile("files", "led-wall.jpg", "image/jpeg", "fake-image-bytes".getBytes());
        mvc.perform(multipart("/api/organizer/sponsorships/applications/" + spnRef + "/proof")
                        .file(proofFile)
                        .param("proofNotes", "Main LED wall active during headliner")
                        .session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROOF_UPLOADED"))
                .andExpect(jsonPath("$.proofFiles[0].fileName").value("led-wall.jpg"));

        // 9. Brand releases 50% Balance & Completes, downloads GST Invoice, and submits 5-star Rating
        mvc.perform(post("/api/brand/sponsorships/applications/" + spnRef + "/pay")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "BALANCE", "paymentMethod": "NetBanking"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAID_100"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mvc.perform(get("/api/brand/sponsorships/applications/" + spnRef + "/invoice").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gstin").value("29ABCDE1234F1Z5"))
                .andExpect(jsonPath("$.totalAmountInr").value(200000));

        mvc.perform(post("/api/brand/sponsorships/applications/" + spnRef + "/rate")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rating": 5, "feedback": "Great LED visibility and crowd engagement!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(5));

        // 10. Product Barter Flow
        MvcResult barterRes = mvc.perform(post("/api/brand/sponsorships/apply")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "opportunityCode", oppCode,
                                "selectedTier", "Product Barter"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String barterRef = objectMapper.readTree(barterRes.getResponse().getContentAsString()).get("referenceCode").asText();

        mvc.perform(post("/api/organizer/sponsorships/applications/" + barterRef + "/accept").session(orgSession))
                .andExpect(status().isOk());

        mvc.perform(post("/api/brand/sponsorships/applications/" + barterRef + "/barter-dispatch")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackingNumber": "BD-998877", "dispatchNote": "300 cans delivered"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISPATCH_CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("BARTER_DISPATCHED"));

        // 11. Brandboard AI Support Bot includes sponsorship & follower context
        MvcResult aiRes = mvc.perform(post("/api/v1/brand/" + brand.getId() + "/ai-assistant")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"prompt": "What are my active event sponsorships and payment status?"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode aiJson = objectMapper.readTree(aiRes.getResponse().getContentAsString());
        assertFalse(aiJson.get("reply").asText().isBlank());
        assertTrue(aiJson.get("contextSummary").asText().contains(spnRef));
        assertTrue(aiJson.get("contextSummary").asText().contains("Followers: 4 total"));
    }

    @Test
    void negotiateDeclineAndOrganizerProfileEmailSyncWorkEndToEnd() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        long ts = System.nanoTime();

        UserAccount brandUser = new UserAccount("Helios Energy", "helios-" + ts + "@brand.test", "Pass@123", UserRole.BRAND);
        brandUser.setOrganizationName("Helios Energy Drink");
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Helios Energy Drink");
        brand.setAccountEmail(brandUser.getEmail());
        brand.setPlanType(PlanType.BRAND_GROWTH);
        brand = brandRepo.save(brand);

        UserAccount orgUser = new UserAccount("Apex Live", "apex-login-" + ts + "@events.test", "Pass@123", UserRole.EVENT_MANAGEMENT);
        orgUser.setOrganizationName("Apex Live Productions");
        orgUser.setVerificationStatus(VerificationStatus.APPROVED);
        orgUser = userRepo.save(orgUser);

        // Organizer saves a different public Company Profile email than their login email
        OrganizerProfile orgProf = new OrganizerProfile();
        orgProf.setUserAccount(orgUser);
        orgProf.setCompanyName("Apex Live Productions");
        orgProf.setEmail("apex-company-" + ts + "@events.test");
        organizerProfileRepo.save(orgProf);

        MockHttpSession brandSession = sessionFor(brandUser);
        MockHttpSession orgSession = sessionFor(orgUser);

        // Organizer publishes sponsorship opportunity
        MvcResult oppRes = mvc.perform(post("/api/organizer/sponsorships/opportunities")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventTitle": "Hyderabad Film & Music Carnival",
                                  "category": "Music & Live Concert",
                                  "city": "Hyderabad",
                                  "venueLocality": "Hitex Grounds",
                                  "startDate": "2026-12-28",
                                  "endDate": "2026-12-29",
                                  "expectedFootfall": 4000,
                                  "tiers": [
                                    {"tierName": "Gold Sponsor", "enabled": true, "rateType": "INR", "rateInr": 120000, "deliverables": "Stage branding"}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String oppCode = objectMapper.readTree(oppRes.getResponse().getContentAsString()).get("opportunityCode").asText();

        // Even if company profile email is updated later via Organizer Profile, Organizer must still see opportunities & Brand applications
        mvc.perform(put("/api/organizer/profile")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Apex Live Productions",
                                "email", "apex-updated-" + ts + "@events.test"
                        ))))
                .andExpect(status().isOk());

        // Brand clicks Negotiate (/respond action=NEGOTIATE)
        MvcResult negRes = mvc.perform(post("/api/brand/sponsorships/respond")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "opportunityCode", oppCode,
                                "action", "NEGOTIATE",
                                "selectedTier", "Gold Sponsor",
                                "proposedAmountInr", 95000,
                                "notes", "Can sponsor Gold tier at Rs 95,000 with VIP tasting booth"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEGOTIATING"))
                .andExpect(jsonPath("$.tierRateInr").value(95000))
                .andReturn();
        String negRef = objectMapper.readTree(negRes.getResponse().getContentAsString()).get("referenceCode").asText();

        // Organizer sees both the Opportunity and the Brand's NEGOTIATING application + notification
        mvc.perform(get("/api/organizer/sponsorships/opportunities").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].opportunityCode").value(oppCode));

        mvc.perform(get("/api/organizer/sponsorships/applications").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].referenceCode").value(negRef))
                .andExpect(jsonPath("$[0].status").value("NEGOTIATING"));

        assertFalse(vendorNotifRepo.findByRecipientOrderByCreatedAtDesc(orgUser).isEmpty());

        // Organizer accepts counter-offer even with updated profile email
        mvc.perform(post("/api/organizer/sponsorships/applications/" + negRef + "/accept").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }
}
