package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.model.BrandOffer;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromotionalVideo;
import com.talentplatform.brand.repository.BrandFollowRepository;
import com.talentplatform.brand.repository.BrandOfferRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end verification of automatic cross-dashboard backend flows between the
 * standalone User Portal and all respective dashboards (Admin, Production House,
 * Casting, Brands, Event Management, and Professionals).
 */
@SpringBootTest(classes = EntertainmentWorldApplication.class)
class UserAutomaticDashboardFlowIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private UserSubscriptionRepository subRepo;
    @Autowired private VendorNotificationRepository notifRepo;
    @Autowired private ProductionHouseRepository phRepo;
    @Autowired private BrandProfileRepository brandProfileRepo;
    @Autowired private BrandFollowRepository brandFollowRepo;
    @Autowired private BrandOfferRepository brandOfferRepo;
    @Autowired private BrandPromotionalVideoRepository brandVideoRepo;
    @Autowired private PlatformContractRepository platformContractRepo;
    @Autowired private PlatformPaymentRecordRepository platformPaymentRepo;
    @Autowired private EmailOtpVerificationRepository otpRepo;
    @Autowired private CastingCompanyRepository castingCompanyRepo;

    private MockMvc mvc;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private void markOtpVerified(String email, UserRole role) {
        EmailOtpVerification v = new EmailOtpVerification();
        v.setEmail(email.toLowerCase());
        v.setRole(role);
        v.setOtpHash("test-hash");
        v.setVerified(true);
        v.setVerifiedAt(LocalDateTime.now());
        v.setExpiresAt(LocalDateTime.now().plusHours(2));
        v.setCreatedAt(LocalDateTime.now());
        v.setResendAvailableAt(LocalDateTime.now());
        otpRepo.save(v);
    }

    private MockHttpSession login(String endpoint, String email, String password) throws Exception {
        MvcResult res = mvc.perform(post(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void automaticUserFlowsSyncAcrossAdminProductionHouseBrandEventAndProfessionalDashboards() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);

        // 0. Ensure an Admin exists
        UserAccount admin = new UserAccount("Flow Admin " + sfx, "flow-admin-" + sfx + "@ew.test", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        admin = userRepo.save(admin);
        MockHttpSession adminSession = login("/api/auth/admin/login", admin.getEmail(), "Secret123!");

        // 1. User registers via /api/auth/users/register -> auto-provisions FREE subscription + notifies Admin
        String userEmail = "flow-user-" + sfx + "@ew.test";
        markOtpVerified(userEmail, UserRole.USER);
        mvc.perform(post("/api/auth/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Flow User " + sfx + "\",\"email\":\"" + userEmail + "\",\"password\":\"Secret123!\",\"phone\":\"9876543210\",\"city\":\"Hyderabad\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.redirectUrl").value("/dashboards/users.html"));

        UserAccount user = userRepo.findByEmailAndRole(userEmail, UserRole.USER).orElseThrow();
        assertTrue(subRepo.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE").isPresent(),
                "New User must automatically receive an active default subscription");
        List<VendorNotification> adminNotesAfterReg = notifRepo.findByRecipientOrderByCreatedAtDesc(admin);
        assertTrue(adminNotesAfterReg.stream().anyMatch(n -> "USER_REGISTERED".equals(n.getType()) && user.getId().equals(n.getReferenceId())),
                "Admin must automatically receive USER_REGISTERED notification");

        MockHttpSession userSession = login("/api/auth/users/login", userEmail, "Secret123!");

        // 2. Production House uploads a movie reel -> appears in User Dashboard overview + User notified
        UserAccount phUser = new UserAccount("Flow PH " + sfx, "flow-ph-" + sfx + "@ew.test", "Secret123!", UserRole.PRODUCTION_HOUSE);
        phUser.setVerificationStatus(VerificationStatus.APPROVED);
        phUser = userRepo.save(phUser);
        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(phUser);
        ph.setCompanyName("Galaxy Films " + sfx);
        ph.setCompanyType("Private Limited");
        ph.setRegisteredOfficeAddress("Film Nagar");
        ph.setCity("Hyderabad");
        ph.setState("Telangana");
        ph.setOfficialEmail(phUser.getEmail());
        ph.setPhoneNumber("9876500001");
        ph.setContactPersonName("Director");
        ph.setContactPersonDesignation("Producer");
        ph.setContactPersonMobile("9876500001");
        ph.setContactPersonEmail(phUser.getEmail());
        ph.setVerificationStatus("APPROVED");
        ph.setSuspended(false);
        ph = phRepo.save(ph);

        MockHttpSession phSession = login("/api/auth/production-house/login", phUser.getEmail(), "Secret123!");
        mvc.perform(post("/api/production-house/tools/movies-reels")
                        .session(phSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Neon Horizon " + sfx + "\",\"videoUrl\":\"https://example.com/neon-" + sfx + ".mp4\",\"category\":\"Trailer\"}"))
                .andExpect(status().isCreated());

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(user).stream()
                        .anyMatch(n -> "NEW_MOVIE_RELEASE".equals(n.getType()) && n.getTitle().contains("Neon Horizon " + sfx)),
                "User must receive NEW_MOVIE_RELEASE when Production House publishes a trailer");

        // 3. Brand creates Offer & Promo Video -> User sees Offer in overview, follows Brand, reviews Video, claims Offer
        UserAccount brandUser = new UserAccount("Flow Brand " + sfx, "flow-brand-" + sfx + "@ew.test", "Secret123!", UserRole.BRAND);
        brandUser.setOrganizationName("Aura Cosmetics " + sfx);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);
        BrandProfile bp = new BrandProfile();
        bp.setAccountEmail(brandUser.getEmail());
        bp.setBrandName("Aura Cosmetics " + sfx);
        bp = brandProfileRepo.save(bp);

        MockHttpSession brandSession = login("/api/auth/brands/login", brandUser.getEmail(), "Secret123!");

        // Create Brand Offer via BrandOffersController -> notifies User & appears in User overview
        MvcResult offerRes = mvc.perform(post("/api/v1/brand/offers")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Glow Fest " + sfx + "\",\"offerType\":\"DISCOUNT_PCT\",\"discountValue\":25,\"couponCode\":\"GLOW" + sfx.toUpperCase() + "\",\"audienceType\":\"ALL\",\"status\":\"ACTIVE\",\"endDate\":\"" + LocalDate.now().plusDays(14) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long offerId = mapper.readTree(offerRes.getResponse().getContentAsString()).get("id").asLong();

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(user).stream()
                        .anyMatch(n -> "BRAND_OFFER".equals(n.getType()) && offerId.equals(n.getReferenceId())),
                "User must automatically receive BRAND_OFFER notification when Brand publishes an ALL offer");

        // Verify User Dashboard overview returns BOTH Production House movie AND Brand Offer
        mvc.perform(get("/api/users/dashboard/overview").session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movies[*].title", hasItem("Neon Horizon " + sfx)))
                .andExpect(jsonPath("$.promotions[*].title", hasItem("Glow Fest " + sfx)));

        // User follows Brand via wishlist toggle -> automatically syncs to BrandFollowRepository & notifies Brand
        mvc.perform(post("/api/users/dashboard/wishlist/toggle")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemType\":\"USER_FOLLOW_BRAND\",\"targetId\":" + brandUser.getId() + ",\"title\":\"Aura Cosmetics " + sfx + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        assertTrue(brandFollowRepo.findByBrandEmailIgnoreCaseAndFollowerEmailIgnoreCase(brandUser.getEmail(), user.getEmail()).isPresent(),
                "USER_FOLLOW_BRAND must automatically sync to brand_follows for Brand Dashboard");
        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(brandUser).stream()
                        .anyMatch(n -> "NEW_FOLLOWER".equals(n.getType())),
                "Brand must automatically receive NEW_FOLLOWER notification");

        // User claims Brand Offer -> notifies Brand & User
        mvc.perform(post("/api/offers/" + offerId + "/claim")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(brandUser).stream()
                        .anyMatch(n -> "OFFER_CLAIM".equals(n.getType()) && offerId.equals(n.getReferenceId())),
                "Brand must automatically receive OFFER_CLAIM notification");

        // User reviews Brand Promotional Video -> notifies Brand
        BrandPromotionalVideo bv = new BrandPromotionalVideo();
        bv.setBrandId(bp.getId());
        bv.setBrandName(bp.getBrandName());
        bv.setTitle("Aura Launch Film " + sfx);
        bv.setVideoUrl("https://example.com/aura-" + sfx + ".mp4");
        bv.setCreatedAt(LocalDateTime.now());
        bv = brandVideoRepo.save(bv);

        mvc.perform(post("/api/public/brand-videos/" + bv.getId() + "/reviews")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Loved this campaign!\"}"))
                .andExpect(status().isCreated());

        Long videoId = bv.getId();
        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(brandUser).stream()
                        .anyMatch(n -> "BRAND_VIDEO_REVIEW".equals(n.getType()) && videoId.equals(n.getReferenceId())),
                "Brand must automatically receive BRAND_VIDEO_REVIEW notification");

        // 4. Professional uploads a video while followed by User -> User receives FOLLOWED_PRO_POST
        UserAccount proUser = new UserAccount("Flow Star " + sfx, "flow-pro-" + sfx + "@ew.test", "Secret123!", UserRole.ACTOR);
        proUser.setProfessionalCategory("Actor");
        proUser.setVerificationStatus(VerificationStatus.APPROVED);
        proUser = userRepo.save(proUser);
        MockHttpSession proSession = login("/api/auth/actors/login", proUser.getEmail(), "Secret123!");

        mvc.perform(post("/api/platform/follow/" + proUser.getId()).session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true));

        MockMultipartFile reelFile = new MockMultipartFile("file", "reel.mp4", "video/mp4", new byte[]{1, 2, 3, 4});
        mvc.perform(multipart("/api/professional/videos")
                        .file(reelFile)
                        .param("title", "Action Reel " + sfx)
                        .param("category", "Showreel")
                        .session(proSession))
                .andExpect(status().isCreated());

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(user).stream()
                        .anyMatch(n -> "FOLLOWED_PRO_POST".equals(n.getType()) && n.getMessage().contains("Action Reel " + sfx)),
                "User following a Professional must automatically receive FOLLOWED_PRO_POST on new video upload");

        // 5. Event Organizer <-> User flow: showcase post like, enquiry -> contract -> sign -> pay -> cancel
        UserAccount orgUser = new UserAccount("Flow Org " + sfx, "flow-org-" + sfx + "@ew.test", "Secret123!", UserRole.EVENT_MANAGEMENT);
        orgUser.setOrganizationName("Starlight Events " + sfx);
        orgUser.setVerificationStatus(VerificationStatus.APPROVED);
        orgUser = userRepo.save(orgUser);
        MockHttpSession orgSession = login("/api/auth/events/login", orgUser.getEmail(), "Secret123!");

        MvcResult postRes = mvc.perform(post("/api/organizer/posts")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Premiere Night " + sfx + "\",\"description\":\"Red carpet gala\",\"city\":\"Hyderabad\",\"postType\":\"ANNOUNCEMENT\",\"targetDashboards\":\"ALL\",\"broadcastToAll\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long postId = mapper.readTree(postRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/platform/event-posts/" + postId + "/like").session(userSession))
                .andExpect(status().isOk());

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(orgUser).stream()
                        .anyMatch(n -> "EVENT_POST_ENGAGEMENT".equals(n.getType()) && postId.equals(n.getReferenceId())),
                "Event Organizer must automatically receive EVENT_POST_ENGAGEMENT when User likes showcase post");

        // Enquiry -> Contract -> Sign -> Pay -> PlatformPaymentRecord & User Receipt
        MvcResult enqRes = mvc.perform(post("/api/users/dashboard/bookings")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"MANAGER_ENQUIRY\",\"targetId\":" + orgUser.getId() + ",\"title\":\"Private Premiere " + sfx + "\",\"venueOrHost\":\"Starlight Events\",\"scheduledSlot\":\"2026-12-30\",\"amount\":15000}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long enqId = mapper.readTree(enqRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/organizer/client-enquiries/" + enqId + "/contract")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agreedAmount\":15000,\"termsAndConditions\":\"Standard gala setup\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/users/dashboard/enquiries/" + enqId + "/contract/sign")
                        .session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractSigned").value(true));

        mvc.perform(post("/api/users/dashboard/enquiries/" + enqId + "/pay")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":15000,\"paymentMode\":\"RAZORPAY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        assertFalse(platformPaymentRepo.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("EVENT_BOOKING", enqId).isEmpty(),
                "Client enquiry payment must automatically sync to PlatformPaymentRecord for Admin & User ledgers");
        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(user).stream()
                        .anyMatch(n -> "USER_PAYMENT_RECEIPT".equals(n.getType()) && enqId.equals(n.getReferenceId())),
                "User must receive USER_PAYMENT_RECEIPT notification");

        // Second enquiry cancelled by User -> notifies Organizer & cancels active contract
        MvcResult enq2Res = mvc.perform(post("/api/users/dashboard/bookings")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingType\":\"MANAGER_ENQUIRY\",\"targetId\":" + orgUser.getId() + ",\"title\":\"Cancel Test " + sfx + "\",\"venueOrHost\":\"Starlight Events\",\"scheduledSlot\":\"2026-12-31\",\"amount\":5000}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long enq2Id = mapper.readTree(enq2Res.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/organizer/client-enquiries/" + enq2Id + "/contract")
                        .session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agreedAmount\":5000}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/users/dashboard/bookings/" + enq2Id + "/cancel").session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED_REFUNDED"));

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(orgUser).stream()
                        .anyMatch(n -> "CLIENT_ENQUIRY_CANCELLED".equals(n.getType()) && enq2Id.equals(n.getReferenceId())),
                "Event Organizer must automatically receive CLIENT_ENQUIRY_CANCELLED when User cancels enquiry");
        List<PlatformContract> cancelledContracts = platformContractRepo.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CLIENT_ENQUIRY", enq2Id);
        assertFalse(cancelledContracts.isEmpty());
        assertEquals("CANCELLED", cancelledContracts.get(0).getContractStatus());

        // 6. Admin announcement -> User receives PLATFORM_ANNOUNCEMENT; User Support reply -> Admin receives SUPPORT_TICKET_USER_REPLY
        mvc.perform(post("/api/admin/announcements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Holiday Schedule " + sfx + "\",\"message\":\"Special festive releases!\",\"targetRole\":\"USER\"}"))
                .andExpect(status().isOk());

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(user).stream()
                        .anyMatch(n -> "PLATFORM_ANNOUNCEMENT".equals(n.getType()) && n.getTitle().contains("Holiday Schedule " + sfx)),
                "User must automatically receive PLATFORM_ANNOUNCEMENT when Admin publishes announcement");

        MvcResult tktRes = mvc.perform(post("/api/platform/support/tickets")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Playback help " + sfx + "\",\"description\":\"Need help with trailer\",\"category\":\"GENERAL\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Long tktId = mapper.readTree(tktRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/platform/support/tickets/" + tktId + "/reply")
                        .session(userSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Following up on playback issue\"}"))
                .andExpect(status().isOk());

        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(admin).stream()
                        .anyMatch(n -> "SUPPORT_TICKET_USER_REPLY".equals(n.getType()) && tktId.equals(n.getReferenceId())),
                "Admin must automatically receive SUPPORT_TICKET_USER_REPLY when User replies on a support ticket");

        // 7. User notification delete (single & delete-all)
        List<VendorNotification> userNotifsBefore = notifRepo.findByRecipientOrderByCreatedAtDesc(user);
        assertTrue(userNotifsBefore.size() >= 2, "Expected at least 2 notifications for User before deletion");
        Long firstNotifId = userNotifsBefore.get(0).getId();

        mvc.perform(delete("/api/users/dashboard/notifications/" + firstNotifId).session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
        assertTrue(notifRepo.findById(firstNotifId).isEmpty(), "Single notification must be deleted from DB");

        mvc.perform(delete("/api/users/dashboard/notifications").session(userSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAll").value(true));
        assertTrue(notifRepo.findByRecipientOrderByCreatedAtDesc(user).isEmpty(),
                "Delete-all must remove all remaining notifications for User");
    }
}
