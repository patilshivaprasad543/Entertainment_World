package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.RoleAuthService;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SmsWhatsAppNotificationService;
import com.example.demo.service.SubscriptionService;
import org.springframework.beans.factory.annotation.Autowired;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.CastingMediaJsonHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Live database-backed REST API for the Users / Audience Dashboard.
 * Replaces all static catalog and localStorage state with real DB records.
 */
@RestController
@RequestMapping("/api/users/dashboard")
public class UserAudienceController {

    private final SessionAuthService sessionAuthService;
    private final SubscriptionService subscriptionService;
    private final UserAccountRepository userAccountRepo;
    private final CastingCompanyRepository companyRepo;
    private final CastingProjectRepository projectRepo;
    private final CastingMediaJsonHelper mediaJsonHelper;
    private final BrandCampaignRepository brandCampaignRepo;
    private final EventRepository eventRepo;
    private final ArtistProfileRepository artistRepo;
    private final OrganizerProfileRepository organizerProfileRepo;
    private final SavedWishlistItemRepository wishlistRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.EventManagementService eventManagementService;

    private final UserAudienceBookingRepository bookingRepo;
    private final VendorNotificationRepository notificationRepo;
    private final RazorpayPaymentTransactionRepository razorpayTxRepo;
    private final MovieReelReviewRepository movieReelReviewRepo;
    private final UserFollowRepository followRepo;
    private final UserLikeRepository likeRepo;
    private final ProfessionalVideoRepository videoRepo;
    private final MediaPromoViewRepository mediaPromoViewRepo;
    private final BrandPromotionalPostRepository brandPromoPostRepo;
    private final UserMovieDownloadRecordRepository movieDownloadRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private InfluencerPromotionRequestRepository promoRequestRepo;

    @Autowired(required = false)
    private SmsWhatsAppNotificationService smsWhatsAppNotificationService;

    @Autowired(required = false)
    private ProductionHouseRepository productionHouseRepo;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.BrandOfferRepository brandOfferRepo;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.BrandProfileRepository brandProfileRepo;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.BrandOfferClaimRepository brandOfferClaimRepo;

    @Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.CampaignRepository brandStudioCampaignRepo;

    public UserAudienceController(
            SessionAuthService sessionAuthService,
            SubscriptionService subscriptionService,
            UserAccountRepository userAccountRepo,
            CastingCompanyRepository companyRepo,
            CastingProjectRepository projectRepo,
            CastingMediaJsonHelper mediaJsonHelper,
            BrandCampaignRepository brandCampaignRepo,
            EventRepository eventRepo,
            ArtistProfileRepository artistRepo,
            OrganizerProfileRepository organizerProfileRepo,
            SavedWishlistItemRepository wishlistRepo,
            UserAudienceBookingRepository bookingRepo,
            VendorNotificationRepository notificationRepo,
            RazorpayPaymentTransactionRepository razorpayTxRepo,
            MovieReelReviewRepository movieReelReviewRepo,
            UserFollowRepository followRepo,
            UserLikeRepository likeRepo,
            ProfessionalVideoRepository videoRepo,
            MediaPromoViewRepository mediaPromoViewRepo,
            BrandPromotionalPostRepository brandPromoPostRepo,
            UserMovieDownloadRecordRepository movieDownloadRepo
    ) {
        this.sessionAuthService = sessionAuthService;
        this.subscriptionService = subscriptionService;
        this.userAccountRepo = userAccountRepo;
        this.companyRepo = companyRepo;
        this.projectRepo = projectRepo;
        this.mediaJsonHelper = mediaJsonHelper;
        this.brandCampaignRepo = brandCampaignRepo;
        this.eventRepo = eventRepo;
        this.artistRepo = artistRepo;
        this.organizerProfileRepo = organizerProfileRepo;
        this.wishlistRepo = wishlistRepo;
        this.bookingRepo = bookingRepo;
        this.notificationRepo = notificationRepo;
        this.razorpayTxRepo = razorpayTxRepo;
        this.movieReelReviewRepo = movieReelReviewRepo;
        this.followRepo = followRepo;
        this.likeRepo = likeRepo;
        this.videoRepo = videoRepo;
        this.mediaPromoViewRepo = mediaPromoViewRepo;
        this.brandPromoPostRepo = brandPromoPostRepo;
        this.movieDownloadRepo = movieDownloadRepo;
    }

    private UserAccount requireSubscribedUser(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER);
        subscriptionService.requireActiveSubscription(user);
        return user;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview(HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);

        List<Map<String, Object>> movies = loadRealMovies();
        List<Map<String, Object>> promotions = loadRealPromotions(user);
        List<Map<String, Object>> events = List.of();
        List<Map<String, Object>> organizerEvents = loadPublicOrganizerEvents();
        List<Map<String, Object>> talent = loadRealTalent(user);
        List<Map<String, Object>> managers = loadRealManagers();

        List<SavedWishlistItem> savedItems = wishlistRepo.findByUserOrderByCreatedAtDesc(user);
        List<UserAudienceBooking> bookings = bookingRepo.findByUserAccountOrderByIdDesc(user);
        List<VendorNotification> notifications = notificationRepo.findByRecipientOrderByCreatedAtDesc(user);

        long eventPassUsed = 0L;
        int eventPassLimit = 0;
        String eventPriorityLevel = "LOCKED";
        String eventPriorityLabel = "Disabled";
        UserSubscription activeSub = subscriptionService.ensureActiveOrDefaultFree(user);
        int downloadLimit = resolveDownloadLimit(activeSub);
        long downloadsUsed = activeSub != null
                ? movieDownloadRepo.countByUserAccountAndSubscriptionId(user, activeSub.getId())
                : 0L;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("profile", toUserProfileMap(user));
        out.put("movies", movies);
        out.put("promotions", promotions);
        out.put("events", events);
        out.put("organizerEvents", organizerEvents);
        out.put("talent", talent);
        out.put("managers", managers);
        out.put("savedItems", savedItems.stream().map(this::toSavedItemMap).toList());
        out.put("bookings", bookings.stream().map(this::toBookingMap).toList());
        out.put("eventPassUsed", eventPassUsed);
        out.put("eventPassLimit", eventPassLimit);
        out.put("eventPriorityLevel", eventPriorityLevel);
        out.put("eventPriorityLabel", eventPriorityLabel);
        out.put("downloadsUsed", downloadsUsed);
        out.put("downloadLimit", downloadLimit);
        out.put("notifications", notifications.stream().map(this::toNotificationMap).toList());
        return out;
    }

    @PostMapping("/downloads/record")
    @Transactional
    public Map<String, Object> recordMovieDownload(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        Long movieId = parseLong(body.get("movieId"));
        if (movieId == null || movieId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid movieId is required.");
        }
        UserSubscription activeSub = subscriptionService.ensureActiveOrDefaultFree(user);
        int downloadLimit = resolveDownloadLimit(activeSub);
        if (activeSub == null || downloadLimit == 0) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "In-app movie downloads require Audience Standard or higher.");
        }
        long used = movieDownloadRepo.countByUserAccountAndSubscriptionId(user, activeSub.getId());
        if (downloadLimit > 0 && used >= downloadLimit) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Download limit reached (" + used + "/" + downloadLimit + "). Even removed downloads count toward your current plan."
            );
        }
        UserMovieDownloadRecord rec = new UserMovieDownloadRecord();
        rec.setUserAccount(user);
        rec.setSubscriptionId(activeSub.getId());
        rec.setMovieId(movieId);
        rec.setMovieTitle(truncate(nonBlank(str(body.get("title")), "Movie #" + movieId), 220));
        rec.setRemovedFromOffline(false);
        rec.setDownloadedAt(LocalDateTime.now());
        movieDownloadRepo.save(rec);

        long nextUsed = used + 1;
        long remaining = downloadLimit < 0 ? -1L : Math.max(0L, downloadLimit - nextUsed);
        return Map.of(
                "recorded", true,
                "downloadsUsed", nextUsed,
                "downloadLimit", downloadLimit,
                "remaining", remaining
        );
    }

    @PostMapping("/downloads/{movieId}/remove")
    @Transactional
    public Map<String, Object> markDownloadRemoved(@PathVariable("movieId") Long movieId, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        UserSubscription activeSub = subscriptionService.ensureActiveOrDefaultFree(user);
        int downloadLimit = resolveDownloadLimit(activeSub);
        long used = 0L;
        if (activeSub != null) {
            if (movieId != null && movieId > 0) {
                movieDownloadRepo.findFirstByUserAccountAndSubscriptionIdAndMovieIdAndRemovedFromOfflineFalseOrderByIdDesc(
                                user, activeSub.getId(), movieId)
                        .ifPresent(rec -> {
                            rec.setRemovedFromOffline(true);
                            rec.setRemovedAt(LocalDateTime.now());
                            movieDownloadRepo.save(rec);
                        });
            }
            used = movieDownloadRepo.countByUserAccountAndSubscriptionId(user, activeSub.getId());
        }
        return Map.of(
                "removed", true,
                "downloadsUsed", used,
                "downloadLimit", downloadLimit
        );
    }

    private static int resolveDownloadLimit(UserSubscription sub) {
        if (sub == null || sub.getPlan() == null) return 0;
        SubscriptionPlan p = sub.getPlan();
        if (p.getUsageLimit() != null) return p.getUsageLimit();
        String tier = p.getTier() == null ? "FREE" : p.getTier().trim().toUpperCase(Locale.ROOT);
        return switch (tier) {
            case "FREE" -> 0;
            case "VIP", "VIP_PRO", "PRO" -> -1;
            case "PREMIUM" -> 25;
            default -> 10;
        };
    }

    @PostMapping("/wishlist/toggle")
    @Transactional
    public Map<String, Object> toggleSavedItem(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        String itemType = str(body.get("itemType")).toUpperCase(Locale.ROOT);
        if (itemType.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "itemType is required.");
        }
        Long targetId = parseLong(body.get("targetId"));
        if (targetId == null || targetId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid targetId is required.");
        }
        Optional<SavedWishlistItem> existing = wishlistRepo.findByUserAndItemTypeAndTargetId(user, itemType, targetId);
        if (existing.isPresent()) {
            String prevTitle = existing.get().getTitle();
            wishlistRepo.delete(existing.get());
            if ("USER_FOLLOW_BRAND".equals(itemType) && userDashboardFlowService != null) {
                userDashboardFlowService.syncUserBrandFollowFromWishlist(user, targetId, nonBlank(str(body.get("title")), prevTitle), false);
            }
            return Map.of("saved", false, "itemType", itemType, "targetId", targetId);
        }
        SavedWishlistItem item = new SavedWishlistItem();
        item.setUser(user);
        item.setItemType(itemType);
        item.setTargetId(targetId);
        item.setTitle(truncate(nonBlank(str(body.get("title")), "Saved Item"), 150));
        item.setSubtitle(truncate(str(body.get("subtitle")), 255));
        item.setCreatedAt(LocalDateTime.now());
        wishlistRepo.save(item);
        if ("USER_FOLLOW_BRAND".equals(itemType) && userDashboardFlowService != null) {
            userDashboardFlowService.syncUserBrandFollowFromWishlist(user, targetId, item.getTitle(), true);
        }
        return Map.of("saved", true, "itemType", itemType, "targetId", targetId);
    }

    @PostMapping("/bookings")
    @Transactional
    public ResponseEntity<Map<String, Object>> createBooking(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        String bookingType = str(body.get("bookingType")).toUpperCase(Locale.ROOT);
        Long targetId = parseLong(body.get("targetId"));
        String title = str(body.get("title"));
        if (bookingType.isBlank() || targetId == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bookingType, targetId, and title are required.");
        }

        boolean isEnquiry = "MANAGER_ENQUIRY".equals(bookingType);
        if (!isEnquiry) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Organizer Event Passes workflow is disabled.");
        }
        String resolvedPriority = isEnquiry ? null : "STANDARD";
        BigDecimal amount = parseBigDecimal(body.get("amount"), BigDecimal.ZERO);
        if (!isEnquiry) {
            int guestCount = 1;
            if (body.get("guestCount") != null) {
                try { guestCount = Math.max(1, Integer.parseInt(String.valueOf(body.get("guestCount")).trim())); } catch (NumberFormatException ignored) {}
            }
            long activePasses = bookingRepo.findByUserAccountOrderByIdDesc(user).stream()
                    .filter(b -> "EVENT_PASS".equalsIgnoreCase(b.getBookingType()) && !"CANCELLED_REFUNDED".equalsIgnoreCase(b.getStatus()))
                    .mapToLong(SubscriptionService::extractEventPassGuestCount)
                    .sum();
            Event ev = eventRepo.findById(targetId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
            long eventSoldPasses = bookingRepo.findByBookingTypeIgnoreCaseAndTargetId("EVENT_PASS", targetId).stream()
                    .filter(b -> !"CANCELLED_REFUNDED".equalsIgnoreCase(b.getStatus()))
                    .mapToLong(SubscriptionService::extractEventPassGuestCount)
                    .sum();
            resolvedPriority = subscriptionService.validateEventPassQuotaAndPriority(
                    user, ev, guestCount, activePasses, eventSoldPasses
            );
            amount = ev.getPassPrice() != null && ev.getPassPrice().compareTo(BigDecimal.ZERO) > 0
                    ? ev.getPassPrice().multiply(BigDecimal.valueOf(guestCount)).setScale(2, java.math.RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
        }
        String rzpPayId = str(body.get("razorpayPaymentId"));
        if (!isEnquiry && amount.compareTo(BigDecimal.ZERO) > 0) {
            if (rzpPayId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Paid event pass bookings require verified Razorpay checkout.");
            }
            RazorpayPaymentTransaction tx = razorpayTxRepo.findByRazorpayPaymentId(rzpPayId)
                    .filter(t -> "PAID".equalsIgnoreCase(t.getStatus()))
                    .filter(t -> Objects.equals(t.getPayerUserId(), user.getId()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                            "Unverified Razorpay payment reference."));
            if (tx.getAmountInr() == null || tx.getAmountInr().compareTo(amount) < 0) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Verified payment amount does not cover booking total.");
            }
        }
        UserAudienceBooking booking = new UserAudienceBooking();
        booking.setBookingCode((isEnquiry ? "ENQ-" : "BK-") + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        booking.setUserAccount(user);
        booking.setBookingType(isEnquiry ? "MANAGER_ENQUIRY" : "EVENT_PASS");
        booking.setTargetId(targetId);
        booking.setTitle(truncate(title, 180));
        booking.setVenueOrHost(truncate(str(body.get("venueOrHost")), 180));
        booking.setScheduledSlot(truncate(str(body.get("scheduledSlot")), 120));
        booking.setAmount(amount);
        booking.setStatus(isEnquiry ? "ENQUIRY_SENT" : "CONFIRMED");
        booking.setTicketCode(isEnquiry ? null : "EW-PASS-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
        booking.setPriorityLevel(resolvedPriority);
        booking.setNotes(truncate(str(body.get("notes")), 4000));
        booking.setCreatedAt(LocalDateTime.now());

        UserAudienceBooking saved = bookingRepo.save(booking);

        VendorNotification notif = new VendorNotification(
                user,
                isEnquiry ? "Event Enquiry Sent: " + saved.getBookingCode() : "Booking Confirmed: " + saved.getBookingCode(),
                isEnquiry
                        ? "Your enquiry for " + saved.getTitle() + " was submitted."
                        : "Your pass (" + saved.getTicketCode() + ") for " + saved.getTitle() + " is active.",
                "USER_BOOKING",
                saved.getId()
        );
        notificationRepo.save(notif);

        if (isEnquiry && targetId != null) {
            userAccountRepo.findById(targetId).ifPresent(org -> {
                notificationRepo.save(new VendorNotification(
                        org,
                        "New Client Enquiry: " + saved.getBookingCode(),
                        "From " + user.getFullName() + " • " + saved.getTitle() + " (" + nonBlank(saved.getScheduledSlot(), "TBD") + ")",
                        "CLIENT_ENQUIRY",
                        saved.getId()
                ));
                if (smsWhatsAppNotificationService != null) {
                    smsWhatsAppNotificationService.sendEnquiryAlertToOrganizer(org, user, saved);
                }
            });
        }
        if (smsWhatsAppNotificationService != null) {
            smsWhatsAppNotificationService.sendBookingAlert(user, saved);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(toBookingMap(saved));
    }

    @PostMapping("/enquiries/{id}/contract/sign")
    public Map<String, Object> signEnquiryContract(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        if (eventManagementService == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Event service unavailable.");
        }
        return eventManagementService.signClientEnquiryContract(user, id);
    }

    @PostMapping("/enquiries/{id}/pay")
    public Map<String, Object> payEnquiry(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = requireSubscribedUser(request);
        if (eventManagementService == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Event service unavailable.");
        }
        return eventManagementService.payClientEnquiry(user, id, body);
    }

    @PostMapping("/bookings/{id}/cancel")
    @Transactional
    public Map<String, Object> cancelBooking(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        UserAudienceBooking booking = bookingRepo.findByIdAndUserAccount(id, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        booking.setStatus("CANCELLED_REFUNDED");
        booking.setRefundNote("Cancelled by user; refund initiated per organizer terms.");
        UserAudienceBooking saved = bookingRepo.save(booking);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.onUserBookingCancelled(user, saved);
        }
        if (smsWhatsAppNotificationService != null) {
            smsWhatsAppNotificationService.sendBookingCancellationAlert(user, saved);
        }
        return toBookingMap(saved);
    }

    private static String rejectIfLockedChanged(String existing, String incoming, String fieldLabel) {
        String ex = existing == null ? "" : existing.trim();
        String in = incoming == null ? "" : incoming.trim();
        if (!ex.isEmpty() && !in.isEmpty() && !ex.equalsIgnoreCase(in)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldLabel + " cannot be changed once saved.");
        }
        return ex.isEmpty() ? in : ex;
    }

    @PutMapping("/profile")
    @Transactional
    public Map<String, Object> updateProfile(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        if (body.containsKey("fullName")) {
            String nextName = rejectIfLockedChanged(user.getFullName(), str(body.get("fullName")), "Full Name");
            if (!nextName.isBlank()) user.setFullName(truncate(nextName, 120));
        }
        if (body.containsKey("phone")) user.setPhone(truncate(str(body.get("phone")), 30));
        if (body.containsKey("dateOfBirth")) {
            String nextDob = rejectIfLockedChanged(user.getDateOfBirth(), str(body.get("dateOfBirth")), "Date of Birth");
            user.setDateOfBirth(truncate(nextDob, 20));
        }
        if (body.containsKey("gender")) {
            String nextGender = rejectIfLockedChanged(user.getGender(), str(body.get("gender")), "Gender");
            user.setGender(truncate(nextGender, 30));
        }
        if (body.containsKey("city")) user.setCity(truncate(str(body.get("city")), 80));
        if (body.containsKey("bio")) user.setPortfolioOrBio(truncate(str(body.get("bio")), 500));
        if (body.containsKey("publicProfile")) user.setPublicProfile(Boolean.TRUE.equals(body.get("publicProfile")));
        if (body.containsKey("emailAlerts")) user.setEmailAlerts(Boolean.TRUE.equals(body.get("emailAlerts")));
        if (body.containsKey("eventReminders")) user.setAuditionReminders(Boolean.TRUE.equals(body.get("eventReminders")));
        userAccountRepo.save(user);
        return toUserProfileMap(user);
    }

    @PostMapping(value = "/profile/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String, Object> uploadPhoto(@RequestParam("photo") MultipartFile file, HttpServletRequest request) throws IOException {
        UserAccount user = requireSubscribedUser(request);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose an image file.");
        }
        Files.createDirectories(RoleAuthService.PHOTO_DIR);
        String original = file.getOriginalFilename() == null ? "avatar.jpg" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String safeName = UUID.randomUUID() + "_" + original.replaceAll("[^a-zA-Z0-9._-]", "_");
        Files.copy(file.getInputStream(), RoleAuthService.PHOTO_DIR.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
        user.setProfilePhotoFileName(safeName);
        userAccountRepo.save(user);
        return Map.of("profilePhotoUrl", "/api/auth/actors/photo/" + safeName);
    }

    @PostMapping("/notifications/{id}/read")
    @Transactional
    public Map<String, Object> markNotifRead(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        notificationRepo.findById(id)
                .filter(n -> Objects.equals(n.getRecipient().getId(), user.getId()))
                .ifPresent(n -> {
                    n.setReadFlag(true);
                    notificationRepo.save(n);
                });
        return Map.of("read", true);
    }

    @PostMapping("/notifications/read-all")
    @Transactional
    public Map<String, Object> markAllNotifsRead(HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        List<VendorNotification> list = notificationRepo.findByRecipientOrderByCreatedAtDesc(user);
        list.forEach(n -> n.setReadFlag(true));
        notificationRepo.saveAll(list);
        return Map.of("readAll", true);
    }

    @DeleteMapping("/notifications/{id}")
    @Transactional
    public Map<String, Object> deleteNotif(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        boolean deleted = notificationRepo.findById(id)
                .filter(n -> n.getRecipient() != null && Objects.equals(n.getRecipient().getId(), user.getId()))
                .map(n -> {
                    notificationRepo.delete(n);
                    return true;
                })
                .orElse(false);
        return Map.of("deleted", deleted, "id", id);
    }

    @DeleteMapping("/notifications")
    @Transactional
    public Map<String, Object> deleteAllNotifs(HttpServletRequest request) {
        UserAccount user = requireSubscribedUser(request);
        List<VendorNotification> list = notificationRepo.findByRecipientOrderByCreatedAtDesc(user);
        int count = list.size();
        if (!list.isEmpty()) {
            notificationRepo.deleteAll(list);
        }
        return Map.of("deletedAll", true, "deleted", count);
    }

    @PostMapping("/views/casting-media/{companyId}/{movieId}")
    public Map<String, Object> recordCastingMediaView(
            @PathVariable("companyId") Long companyId,
            @PathVariable("movieId") String movieId,
            HttpServletRequest request
    ) {
        UserAccount user = requireSubscribedUser(request);
        if (companyRepo.existsById(companyId)) {
            mediaPromoViewRepo.save(new MediaPromoView("CASTING_VIDEO", companyId, movieId, user.getId()));
        }
        return Map.of("recorded", true);
    }

    @PostMapping("/views/brand-promo/{itemId}")
    public Map<String, Object> recordBrandPromoView(
            @PathVariable("itemId") String itemId,
            HttpServletRequest request
    ) {
        UserAccount user = requireSubscribedUser(request);
        if (itemId != null && itemId.startsWith("post-")) {
            try {
                Long postId = Long.valueOf(itemId.substring(5));
                brandPromoPostRepo.findById(postId).ifPresent(p -> {
                    if (p.getBrand() != null) {
                        mediaPromoViewRepo.save(new MediaPromoView("BRAND_PROMO", p.getBrand().getId(), itemId, user.getId()));
                    }
                });
            } catch (NumberFormatException ignored) {}
        } else {
            try {
                Long campaignId = Long.valueOf(itemId);
                brandCampaignRepo.findById(campaignId).ifPresent(c -> {
                    if (c.getBrand() != null) {
                        mediaPromoViewRepo.save(new MediaPromoView("BRAND_PROMO", c.getBrand().getId(), String.valueOf(campaignId), user.getId()));
                    }
                });
            } catch (NumberFormatException ignored) {}
        }
        return Map.of("recorded", true);
    }

    private List<Map<String, Object>> loadRealMovies() {
        List<CastingCompany> studios = companyRepo.findAll().stream()
                .filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus())
                        && !"Suspended".equalsIgnoreCase(c.getAccountSuspension()))
                .toList();
        List<Map<String, Object>> items = new ArrayList<>();
        long syntheticSeq = 1;
        Map<String, List<MovieReelReview>> reviewsByKey = movieReelReviewRepo.findAll().stream()
                .collect(Collectors.groupingBy(r -> r.getCompanyId() + "::" + r.getMovieId()));
        Map<String, Long> viewsByKey = new HashMap<>();
        for (MediaPromoView v : mediaPromoViewRepo.findAll()) {
            if ("CASTING_VIDEO".equalsIgnoreCase(v.getTargetType()) && v.getOwnerId() != null && v.getItemId() != null) {
                viewsByKey.merge(v.getOwnerId() + "::" + v.getItemId(), 1L, Long::sum);
            }
        }
        for (CastingCompany c : studios) {
            List<Map<String, Object>> reels = mediaJsonHelper.parseVideos(c.getShowreelVideosJson());
            int idx = 0;
            for (Map<String, Object> r : reels) {
                String movieItemId = String.valueOf(r.getOrDefault("id", "idx-" + idx));
                idx++;
                String format = String.valueOf(r.getOrDefault("category", "Showcase"));
                String genreVal = String.valueOf(r.getOrDefault("genre", "")).trim();
                String relLabel = String.valueOf(r.getOrDefault("releaseYear", "")).trim();
                List<MovieReelReview> movieRevs = reviewsByKey.getOrDefault(c.getId() + "::" + movieItemId, List.of());
                Map<String, Object> stats = MovieReelReviewController.computeRatingStats(movieRevs);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", syntheticSeq++);
                m.put("companyId", c.getId());
                m.put("movieId", movieItemId);
                m.put("kind", format.toLowerCase(Locale.ROOT).contains("trailer") ? "trailer" : "movie");
                m.put("format", format);
                m.put("title", r.getOrDefault("title", c.getCompanyName() + " Showcase"));
                m.put("studio", c.getCompanyName());
                m.put("genre", genreVal.isEmpty() ? format : genreVal);
                m.put("language", !relLabel.isEmpty() ? relLabel : "Multi-lingual");
                m.put("releaseLabel", relLabel);
                m.put("createdAt", str(r.get("createdAt")));
                m.put("viewsCount", viewsByKey.getOrDefault(c.getId() + "::" + movieItemId, 0L));
                m.put("avgRating", stats.get("avgRating"));
                m.put("ratingCount", stats.get("ratingCount"));
                m.put("commentCount", stats.get("commentCount"));
                m.put("desc", r.getOrDefault("description", c.getCompanyDescription()));
                m.put("videoUrl", r.getOrDefault("url", ""));
                m.put("thumbUrl", r.getOrDefault("thumb", c.getCompanyLogoPath()));
                items.add(m);
            }
        }
        if (productionHouseRepo != null) {
            List<ProductionHouse> houses = productionHouseRepo.findAll().stream()
                    .filter(ph -> !ph.isSuspended()
                            && "APPROVED".equalsIgnoreCase(ph.getVerificationStatus())
                            && ph.getShowreelVideosJson() != null && !ph.getShowreelVideosJson().isBlank())
                    .toList();
            for (ProductionHouse ph : houses) {
                List<Map<String, Object>> reels = mediaJsonHelper.parseVideos(ph.getShowreelVideosJson());
                int idx = 0;
                for (Map<String, Object> r : reels) {
                    String videoUrl = str(r.get("videoUrl"));
                    if (videoUrl.isBlank()) videoUrl = str(r.get("url"));
                    if (videoUrl.isBlank()) continue;
                    String movieItemId = nonBlank(str(r.get("id")), "ph-" + ph.getId() + "-" + idx);
                    idx++;
                    String format = nonBlank(str(r.get("category")), "Trailer");
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", syntheticSeq++);
                    m.put("companyId", null);
                    m.put("productionHouseId", ph.getId());
                    m.put("movieId", movieItemId);
                    m.put("kind", format.toLowerCase(Locale.ROOT).contains("trailer") ? "trailer" : "movie");
                    m.put("format", format);
                    m.put("title", nonBlank(str(r.get("title")), ph.getCompanyName() + " Release"));
                    m.put("studio", ph.getCompanyName());
                    m.put("genre", nonBlank(str(r.get("genre")), format));
                    m.put("language", nonBlank(str(r.get("language")), "Multi-lingual"));
                    m.put("releaseLabel", nonBlank(str(r.get("releaseYear")), ""));
                    m.put("avgRating", 0.0);
                    m.put("ratingCount", 0);
                    m.put("commentCount", 0);
                    m.put("desc", nonBlank(str(r.get("description")), nonBlank(ph.getDescription(), "Official release by " + ph.getCompanyName())));
                    m.put("videoUrl", videoUrl);
                    m.put("thumbUrl", nonBlank(str(r.get("thumb")), nonBlank(ph.getLogoUrl(), "")));
                    items.add(m);
                }
            }
        }
        return items;
    }

    private List<Map<String, Object>> loadRealPromotions(UserAccount viewer) {
        List<BrandPromotionalPost> expired = brandPromoPostRepo.findByOfferEndDateBefore(java.time.LocalDate.now());
        boolean changed = false;
        for (BrandPromotionalPost ep : expired) {
            if (!"EXPIRED".equalsIgnoreCase(ep.getStatus())) {
                ep.setStatus("EXPIRED");
                changed = true;
            }
        }
        if (changed) {
            brandPromoPostRepo.saveAll(expired);
        }
        List<Map<String, Object>> list = new ArrayList<>();
        brandPromoPostRepo.findByStatusOrderByCreatedAtDescIdDesc("ACTIVE").forEach(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", "post-" + p.getId());
            m.put("saveId", 1000000L + p.getId());
            m.put("brand", p.getBrand() != null ? nonBlank(p.getBrand().getOrganizationName(), p.getBrand().getFullName()) : "Brand");
            m.put("brandId", p.getBrand() != null ? p.getBrand().getId() : null);
            m.put("brandEmail", p.getBrand() != null ? nonBlank(p.getBrand().getEmail(), "") : "");
            m.put("title", p.getTitle());
            m.put("type", "video");
            m.put("desc", nonBlank(p.getDescription(), "Official brand promotional video"));
            m.put("targetLocations", nonBlank(p.getTargetLocations(), "Pan-India"));
            m.put("platforms", nonBlank(p.getPlatforms(), "Entertainment World"));
            m.put("offerCode", nonBlank(p.getOfferCode(), ""));
            m.put("productCategory", nonBlank(p.getProductCategory(), "General Products"));
            m.put("offerEndDate", p.getOfferEndDate() != null ? p.getOfferEndDate().toString() : "");
            m.put("videoUrl", p.getVideoUrl());
            m.put("thumbUrl", p.getThumbUrl());
            m.put("availabilityType", nonBlank(p.getAvailabilityType(), "NONE"));
            m.put("onlineProductUrl", nonBlank(p.getOnlineProductUrl(), ""));
            m.put("offlineLocationUrl", nonBlank(p.getOfflineLocationUrl(), ""));
            m.put("offlineStoreAddress", nonBlank(p.getOfflineStoreAddress(), ""));
            list.add(m);
        });
        brandCampaignRepo.findAll().stream()
                .filter(c -> "PUBLISHED".equalsIgnoreCase(c.getStatus()) || "ACTIVE".equalsIgnoreCase(c.getStatus()))
                .forEach(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("brand", c.getBrand() != null ? nonBlank(c.getBrand().getOrganizationName(), c.getBrand().getFullName()) : "Brand");
                    m.put("brandId", c.getBrand() != null ? c.getBrand().getId() : null);
                    m.put("title", c.getTitle());
                    m.put("type", "featured");
                    m.put("desc", nonBlank(c.getDescription(), c.getBrandObjective()));
                    m.put("targetLocations", nonBlank(c.getTargetLocations(), "Pan-India"));
                    m.put("platforms", nonBlank(c.getTargetPlatforms(), "Multi-channel"));
                    m.put("offerCode", c.getCampaignCode());
                    list.add(m);
                });
        if (brandStudioCampaignRepo != null) {
            Map<Long, com.talentplatform.brand.model.BrandProfile> bpMap = brandProfileRepo != null
                    ? brandProfileRepo.findAll().stream()
                        .filter(bp -> bp.getId() != null)
                        .collect(Collectors.toMap(com.talentplatform.brand.model.BrandProfile::getId, Function.identity(), (a, b) -> a))
                    : Map.of();
            brandStudioCampaignRepo.findAll().stream()
                    .filter(c -> {
                        String st = nonBlank(c.getStatus(), "").toUpperCase(Locale.ROOT);
                        return Set.of("ACTIVE", "LIVE", "PUBLISHED", "ACCEPTING_APPLICATIONS").contains(st);
                    })
                    .sorted(Comparator.comparing(com.talentplatform.brand.model.Campaign::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                    .forEach(c -> {
                        com.talentplatform.brand.model.BrandProfile bp = c.getBrandId() != null ? bpMap.get(c.getBrandId()) : null;
                        String bName = bp != null ? nonBlank(bp.getBrandName(), "Brand Partner") : "Brand Partner";
                        String bEmail = bp != null ? nonBlank(bp.getAccountEmail(), "") : "";
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", "camp-" + c.getId());
                        m.put("campaignId", c.getId());
                        m.put("saveId", 3000000L + c.getId());
                        m.put("brand", bName);
                        m.put("brandId", c.getBrandId());
                        m.put("brandEmail", bEmail);
                        m.put("title", nonBlank(c.getTitle(), "Brand Campaign"));
                        m.put("type", "featured");
                        m.put("desc", nonBlank(c.getBrief(), nonBlank(c.getDeliverables(), "Live brand campaign on Entertainment World")));
                        m.put("targetLocations", nonBlank(c.getShootCity(), nonBlank(c.getLocation(), "Pan-India")));
                        m.put("platforms", nonBlank(c.getShootType(), "Brand Campaign"));
                        m.put("productCategory", nonBlank(c.getProfessionalTypes(), "Featured Campaign"));
                        m.put("offerCode", "");
                        m.put("offerEndDate", nonBlank(c.getEndDate(), ""));
                        m.put("thumbUrl", nonBlank(c.getBackgroundImageUrl(), bp != null ? nonBlank(bp.getLogoUrl(), "") : ""));
                        m.put("videoUrl", "");
                        m.put("availabilityType", "NONE");
                        list.add(m);
                    });
        }
        if (brandOfferRepo != null) {
            java.time.LocalDate today = java.time.LocalDate.now();
            Set<Long> claimedOfferIds = (viewer != null && brandOfferClaimRepo != null)
                    ? brandOfferClaimRepo.findByUserIdOrderByCreatedAtDesc(viewer.getId()).stream()
                        .map(com.talentplatform.brand.model.BrandOfferClaim::getOfferId)
                        .collect(Collectors.toSet())
                    : Set.of();
            Map<Long, com.talentplatform.brand.model.BrandProfile> bpById = brandProfileRepo != null
                    ? brandProfileRepo.findAll().stream()
                        .filter(bp -> bp.getId() != null)
                        .collect(Collectors.toMap(com.talentplatform.brand.model.BrandProfile::getId, Function.identity(), (a, b) -> a))
                    : Map.of();
            brandOfferRepo.findByStatusOrderByCreatedAtDesc("ACTIVE").stream()
                    .filter(o -> o.getStartDate() == null || !o.getStartDate().isAfter(today))
                    .filter(o -> o.getEndDate() == null || !o.getEndDate().isBefore(today))
                    .filter(o -> o.getTotalUsesAllowed() == null || o.getTotalUsesAllowed() <= 0
                            || (o.getTotalClaims() == null ? 0 : o.getTotalClaims()) < o.getTotalUsesAllowed())
                    .filter(o -> {
                        String aud = nonBlank(o.getAudienceType(), "ALL").toUpperCase(Locale.ROOT);
                        return "ALL".equals(aud) || "PUBLIC".equals(aud) || "USERS".equals(aud) || "USER".equals(aud);
                    })
                    .forEach(o -> {
                        com.talentplatform.brand.model.BrandProfile bp = o.getBrandId() != null ? bpById.get(o.getBrandId()) : null;
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", "offer-" + o.getId());
                        m.put("offerId", o.getId());
                        m.put("saveId", 2000000L + o.getId());
                        m.put("brand", nonBlank(o.getBrandName(), bp != null ? nonBlank(bp.getBrandName(), "Brand Partner") : "Brand Partner"));
                        m.put("brandId", o.getBrandId());
                        m.put("brandEmail", bp != null ? nonBlank(bp.getAccountEmail(), "") : "");
                        m.put("title", o.getTitle());
                        m.put("type", "offer");
                        m.put("desc", nonBlank(o.getShortDescription(), nonBlank(o.getWhatUserGets(), "Exclusive brand offer")));
                        m.put("targetLocations", nonBlank(o.getCity(), "Pan-India"));
                        m.put("platforms", nonBlank(o.getAvailabilityChannel(), "ONLINE"));
                        m.put("offerCode", nonBlank(o.getCouponCode(), "EW-OFFER-" + o.getId()));
                        m.put("productCategory", nonBlank(o.getCategory(), "Brand Deal"));
                        m.put("offerEndDate", o.getEndDate() != null ? o.getEndDate().toString() : "");
                        m.put("videoUrl", nonBlank(o.getVideoUrl(), ""));
                        m.put("thumbUrl", nonBlank(o.getBannerImageUrl(), nonBlank(o.getBrandLogoUrl(), "")));
                        m.put("availabilityType", nonBlank(o.getAvailabilityChannel(), "ONLINE"));
                        m.put("onlineProductUrl", nonBlank(o.getRedemptionUrl(), nonBlank(o.getWebsiteUrl(), "")));
                        m.put("offlineLocationUrl", "");
                        m.put("offlineStoreAddress", nonBlank(o.getSelectedCities(), ""));
                        m.put("ctaLabel", nonBlank(o.getCtaLabel(), "Claim Offer"));
                        m.put("alreadyClaimed", claimedOfferIds.contains(o.getId()));
                        list.add(m);
                    });
        }
        return list;
    }

    private List<Map<String, Object>> loadPublicOrganizerEvents() {
        return eventRepo.findAll().stream()
                .filter(e -> !"CANCELLED".equalsIgnoreCase(e.getStatus())
                        && !"DRAFT".equalsIgnoreCase(e.getStatus())
                        && !"BLOCKED".equalsIgnoreCase(e.getStatus())
                        && !"SUSPENDED".equalsIgnoreCase(e.getStatus()))
                .sorted(Comparator.comparing(Event::getEventDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Event::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(e -> {
                    UserAccount org = e.getOrganizer();
                    OrganizerProfile op = org != null ? organizerProfileRepo.findByUserAccount(org).orElse(null) : null;
                    String orgName = org != null
                            ? (op != null
                                    ? nonBlank(op.getCompanyName(), nonBlank(org.getOrganizationName(), org.getFullName()))
                                    : nonBlank(org.getOrganizationName(), org.getFullName()))
                            : "Organizer";
                    String logoUrl = op != null && op.getLogoFileName() != null && !op.getLogoFileName().isBlank()
                            ? "/api/organizer/media/" + op.getLogoFileName()
                            : (org != null && org.getProfilePhotoFileName() != null && !org.getProfilePhotoFileName().isBlank()
                                    ? "/api/auth/actors/photo/" + org.getProfilePhotoFileName()
                                    : "");
                    String mapLink = com.example.demo.service.EventManagementService.normalizeGpsMapUrl(e.getMapLink());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", e.getId());
                    m.put("title", nonBlank(e.getEventName(), "Live Event"));
                    m.put("eventType", nonBlank(e.getEventType(), "Event"));
                    m.put("city", nonBlank(e.getCity(), "India"));
                    m.put("venue", nonBlank(e.getAddress(), nonBlank(e.getArea(), nonBlank(e.getCity(), "Venue TBA"))));
                    m.put("mapLink", mapLink != null ? mapLink : "");
                    m.put("hasGpsLocation", mapLink != null);
                    m.put("date", e.getEventDate() != null ? e.getEventDate().toString() : "");
                    m.put("time", nonBlank(e.getStartTime(), "TBA"));
                    m.put("organizerId", org != null ? org.getId() : null);
                    m.put("organizer", orgName);
                    m.put("logoUrl", logoUrl);
                    m.put("desc", nonBlank(e.getDescription(), ""));
                    m.put("status", nonBlank(e.getStatus(), "PUBLISHED"));
                    m.put("enquiryOnly", true);
                    m.put("imageUrl", com.example.demo.service.EventManagementService.resolveCoverUrl(e));
                    m.put("photos", com.example.demo.service.EventManagementService.toPhotoUrls(e));
                    m.put("videos", com.example.demo.service.EventManagementService.toVideoUrls(e));
                    m.put("customerUpdateInfo", com.example.demo.service.EventManagementService.extractCustomerUpdateInfo(e));
                    return m;
                })
                .toList();
    }

    private List<Map<String, Object>> loadRealEvents(UserAccount viewer) {
        Map<Long, Long> soldByEventId = new HashMap<>();
        for (UserAudienceBooking b : bookingRepo.findAll()) {
            if ("EVENT_PASS".equalsIgnoreCase(b.getBookingType())
                    && !"CANCELLED_REFUNDED".equalsIgnoreCase(b.getStatus())
                    && b.getTargetId() != null) {
                soldByEventId.merge(b.getTargetId(), SubscriptionService.extractEventPassGuestCount(b), Long::sum);
            }
        }
        String userPriority = subscriptionService.resolveEventBookingPriority(viewer);
        String userPriorityLabel = subscriptionService.resolveEventBookingPriorityLabel(userPriority);
        boolean userHasPriorityAccess = "VIP_PRIORITY".equals(userPriority) || "EARLY_ACCESS".equals(userPriority);

        return eventRepo.findAll().stream()
                .filter(e -> e.isPassesPublished()
                        && !"CANCELLED".equalsIgnoreCase(e.getStatus())
                        && !"DRAFT".equalsIgnoreCase(e.getStatus())
                        && !"COMPLETED".equalsIgnoreCase(e.getStatus()))
                .map(e -> {
                    UserAccount org = e.getOrganizer();
                    OrganizerProfile op = org != null ? organizerProfileRepo.findByUserAccount(org).orElse(null) : null;
                    String orgName = org != null
                            ? (op != null
                                    ? nonBlank(op.getCompanyName(), nonBlank(org.getOrganizationName(), org.getFullName()))
                                    : nonBlank(org.getOrganizationName(), org.getFullName()))
                            : "Organizer";
                    String logoUrl = op != null && op.getLogoFileName() != null && !op.getLogoFileName().isBlank()
                            ? "/api/organizer/media/" + op.getLogoFileName()
                            : (org != null && org.getProfilePhotoFileName() != null && !org.getProfilePhotoFileName().isBlank()
                                    ? "/api/auth/actors/photo/" + org.getProfilePhotoFileName()
                                    : "");
                    int totalQty = e.getPassTotalQuantity() != null ? Math.max(0, e.getPassTotalQuantity()) : 100;
                    long sold = soldByEventId.getOrDefault(e.getId(), 0L);
                    long remaining = Math.max(0L, totalQty - sold);
                    int vipReserved = SubscriptionService.computeVipReservedQuota(totalQty);
                    boolean priorityOnlyWindow = vipReserved > 0 && remaining > 0 && remaining <= vipReserved;
                    boolean canBookWithPlan = !"LOCKED".equals(userPriority) && remaining > 0 && (!priorityOnlyWindow || userHasPriorityAccess);

                    Map<String, Object> m = new LinkedHashMap<>();
                    String mapLink = com.example.demo.service.EventManagementService.normalizeGpsMapUrl(e.getMapLink());
                    m.put("id", e.getId());
                    m.put("title", e.getEventName());
                    m.put("eventType", e.getEventType());
                    m.put("city", e.getCity());
                    m.put("venue", nonBlank(e.getAddress(), nonBlank(e.getArea(), e.getCity())));
                    m.put("mapLink", mapLink != null ? mapLink : "");
                    m.put("hasGpsLocation", mapLink != null);
                    m.put("date", e.getEventDate() != null ? e.getEventDate().toString() : "");
                    m.put("time", nonBlank(e.getStartTime(), "TBA"));
                    m.put("organizerId", org != null ? org.getId() : null);
                    m.put("organizer", orgName);
                    m.put("logoUrl", logoUrl);
                    m.put("price", e.getPassPrice() != null ? e.getPassPrice() : BigDecimal.ZERO);
                    m.put("passTotalQuantity", totalQty);
                    m.put("passesSold", sold);
                    m.put("passesRemaining", remaining);
                    m.put("vipReserved", vipReserved);
                    m.put("priorityOnlyWindow", priorityOnlyWindow);
                    m.put("userPriorityLevel", userPriority);
                    m.put("userPriorityLabel", userPriorityLabel);
                    m.put("canBookWithPlan", canBookWithPlan);
                    m.put("desc", nonBlank(e.getDescription(), ""));
                    m.put("status", e.getStatus());
                    m.put("imageUrl", com.example.demo.service.EventManagementService.resolveCoverUrl(e));
                    m.put("photos", com.example.demo.service.EventManagementService.toPhotoUrls(e));
                    m.put("videos", com.example.demo.service.EventManagementService.toVideoUrls(e));
                    m.put("customerUpdateInfo", com.example.demo.service.EventManagementService.extractCustomerUpdateInfo(e));
                    return m;
                })
                .sorted(Comparator.comparing((Map<String, Object> ev) -> ((Number) ev.get("passesRemaining")).longValue() <= 0))
                .toList();
    }

    private List<Map<String, Object>> loadRealTalent(UserAccount viewer) {
        Map<String, ArtistProfile> artistsByEmail = artistRepo.findAll().stream()
                .filter(a -> a.getEmail() != null)
                .collect(Collectors.toMap(a -> a.getEmail().toLowerCase(Locale.ROOT), Function.identity(), (a, b) -> a));

        Long viewerId = viewer.getId();
        Map<Long, Long> followerCounts = new HashMap<>();
        Set<Long> myFollowingIds = new HashSet<>();
        for (UserFollow f : followRepo.findAll()) {
            if (f.getFollowing() != null) {
                Long tid = f.getFollowing().getId();
                followerCounts.merge(tid, 1L, Long::sum);
                if (f.getFollower() != null && viewerId.equals(f.getFollower().getId())) {
                    myFollowingIds.add(tid);
                }
            }
        }
        Map<Long, Long> likeCounts = new HashMap<>();
        Set<Long> myLikedIds = new HashSet<>();
        for (UserLike l : likeRepo.findAll()) {
            if (l.getLikedUser() != null) {
                Long tid = l.getLikedUser().getId();
                likeCounts.merge(tid, 1L, Long::sum);
                if (l.getLiker() != null && viewerId.equals(l.getLiker().getId())) {
                    myLikedIds.add(tid);
                }
            }
        }
        Map<Long, List<ProfessionalVideo>> videosByUserId = new HashMap<>();
        for (ProfessionalVideo v : videoRepo.findAll()) {
            if (v.getUser() != null) {
                videosByUserId.computeIfAbsent(v.getUser().getId(), k -> new ArrayList<>()).add(v);
            }
        }
        videosByUserId.values().forEach(list -> list.sort(
                Comparator.comparing(ProfessionalVideo::getUploadedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ProfessionalVideo::getId, Comparator.nullsLast(Comparator.reverseOrder()))
        ));
        Map<Long, List<Map<String, Object>>> moviePromosByUserId = new HashMap<>();
        if (promoRequestRepo != null) {
            for (InfluencerPromotionRequest req : promoRequestRepo.findAll()) {
                if (req.getInfluencerId() == null) continue;
                String st = req.getStatus() == null ? "" : req.getStatus().trim().toUpperCase(Locale.ROOT);
                if (!("APPROVED_LIVE".equals(st) || "COMPLETED".equals(st) || "DRAFT_SUBMITTED".equals(st))) continue;
                String mediaUrl = req.getLivePostUrl() != null && !req.getLivePostUrl().isBlank()
                        ? req.getLivePostUrl().trim()
                        : (req.getDraftUrl() != null ? req.getDraftUrl().trim() : "");
                if (mediaUrl.isBlank()) continue;
                Map<String, Object> mp = new LinkedHashMap<>();
                mp.put("id", "mp-" + req.getId());
                mp.put("title", (req.getMovieTitle() != null && !req.getMovieTitle().isBlank() ? req.getMovieTitle() : "Movie Promotion")
                        + (req.getDeliverables() != null && !req.getDeliverables().isBlank() ? " — " + req.getDeliverables() : ""));
                mp.put("category", nonBlank(req.getDeliverables(), "Movie Promotion"));
                mp.put("videoType", "MOVIE_PROMO");
                mp.put("movieTitle", nonBlank(req.getMovieTitle(), ""));
                mp.put("companyName", "");
                mp.put("description", nonBlank(req.getCustomBrief(), ""));
                mp.put("videoUrl", mediaUrl);
                mp.put("durationLabel", st.replace('_', ' '));
                moviePromosByUserId.computeIfAbsent(req.getInfluencerId(), k -> new ArrayList<>()).add(mp);
            }
        }

        return userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR, UserRole.INFLUENCER)).stream()
                .filter(u -> !u.isSuspended() && u.isPublicProfile())
                .map(u -> {
                    Long uid = u.getId();
                    ArtistProfile ap = artistsByEmail.get(u.getEmail().toLowerCase(Locale.ROOT));
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", uid);
                    m.put("kind", u.getRole() == UserRole.INFLUENCER || "Influencer".equalsIgnoreCase(u.getProfessionalCategory()) ? "influencer" : "actor");
                    m.put("name", u.getFullName());
                    m.put("role", nonBlank(u.getProfessionalCategory(), u.getRole().getDisplayName()));
                    m.put("city", nonBlank(u.getCity(), ap != null ? nonBlank(ap.getCity(), "India") : "India"));
                    m.put("languages", ap != null ? nonBlank(ap.getLanguages(), "") : "");
                    m.put("skills", ap != null ? nonBlank(ap.getSkills(), "") : "");
                    m.put("experienceCategory", nonBlank(u.getExperienceCategory(), ap != null ? nonBlank(ap.getExpertise(), "") : ""));
                    m.put("availabilityLabel", nonBlank(u.getAvailabilityLabel(), ""));
                    m.put("gender", nonBlank(u.getGender(), ap != null ? nonBlank(ap.getGender(), "") : ""));
                    m.put("bio", nonBlank(u.getPortfolioOrBio(), ap != null ? nonBlank(ap.getSkills(), "") : ""));
                    m.put("photoUrl", u.getProfilePhotoFileName() != null ? "/api/auth/actors/photo/" + u.getProfilePhotoFileName() : "");
                    m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
                    m.put("followersCount", followerCounts.getOrDefault(uid, 0L));
                    m.put("following", myFollowingIds.contains(uid));
                    m.put("likesCount", likeCounts.getOrDefault(uid, 0L));
                    m.put("liked", myLikedIds.contains(uid));
                    List<Map<String, Object>> videos = videosByUserId.getOrDefault(uid, List.of()).stream()
                            .filter(v -> v.getVideoUrl() != null && !v.getVideoUrl().isBlank())
                            .map(v -> {
                                Map<String, Object> vm = new LinkedHashMap<>();
                                vm.put("id", v.getId());
                                vm.put("title", nonBlank(v.getTitle(), "Showreel"));
                                vm.put("category", nonBlank(v.getCategory(), "Showreel"));
                                vm.put("videoType", v.getVideoType() == null || v.getVideoType().isBlank() ? "PORTFOLIO" : v.getVideoType());
                                vm.put("companyName", nonBlank(v.getCompanyName(), ""));
                                vm.put("description", nonBlank(v.getDescription(), ""));
                                vm.put("videoUrl", v.getVideoUrl());
                                vm.put("durationLabel", nonBlank(v.getDurationLabel(), ""));
                                return vm;
                            })
                            .collect(Collectors.toCollection(ArrayList::new));
                    if (videos.isEmpty() && ap != null && ap.getVideoUrl() != null && !ap.getVideoUrl().isBlank()) {
                        Map<String, Object> fallback = new LinkedHashMap<>();
                        fallback.put("id", 0L);
                        fallback.put("title", "Profile Showreel");
                        fallback.put("category", "Showreel");
                        fallback.put("videoType", "PORTFOLIO");
                        fallback.put("companyName", "");
                        fallback.put("description", "");
                        fallback.put("videoUrl", ap.getVideoUrl());
                        fallback.put("durationLabel", "");
                        videos.add(fallback);
                    }
                    List<Map<String, Object>> moviePromos = moviePromosByUserId.getOrDefault(uid, List.of());
                    videos.addAll(moviePromos);
                    m.put("videos", videos);
                    m.put("moviePromotions", moviePromos);
                    m.put("videosCount", videos.size());
                    return m;
                }).toList();
    }

    private List<Map<String, Object>> loadRealManagers() {
        return userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.EVENT_MANAGEMENT)).stream()
                .filter(u -> !u.isSuspended() && (u.getVerificationStatus() == null || u.getVerificationStatus() == VerificationStatus.APPROVED))
                .map(u -> {
                    OrganizerProfile op = organizerProfileRepo.findByUserAccount(u).orElse(null);
                    List<Event> orgEvents = eventRepo.findByOrganizerOrderByIdDesc(u);
                    BigDecimal startingPrice = orgEvents.stream()
                            .map(ev -> ev.getBudgetMin() != null && ev.getBudgetMin().compareTo(BigDecimal.ZERO) > 0
                                    ? ev.getBudgetMin()
                                    : (ev.getBudget() != null && ev.getBudget().compareTo(BigDecimal.ZERO) > 0
                                            ? ev.getBudget()
                                            : (ev.getPassPrice() != null ? ev.getPassPrice() : BigDecimal.ZERO)))
                            .filter(p -> p.compareTo(BigDecimal.ZERO) > 0)
                            .min(BigDecimal::compareTo)
                            .orElse(op != null && op.getBudgetMin() != null && op.getBudgetMin().compareTo(BigDecimal.ZERO) > 0
                                    ? op.getBudgetMin()
                                    : BigDecimal.ZERO);

                    Set<String> facilities = new LinkedHashSet<>();
                    for (Event ev : orgEvents) {
                        if (ev.getRequirements() != null && !ev.getRequirements().isBlank()) {
                            for (String part : ev.getRequirements().split("[,;|\\n]+")) {
                                String cleaned = part.trim();
                                if (!cleaned.isEmpty() && cleaned.length() <= 60) {
                                    facilities.add(cleaned);
                                }
                            }
                        }
                        if (ev.getEventType() != null && !ev.getEventType().isBlank()) {
                            facilities.add(ev.getEventType().trim() + " Production");
                        }
                    }
                    if (facilities.isEmpty()) {
                        facilities.add("End-to-End Event Coordination");
                        facilities.add("Stage, Sound & Lighting Setup");
                        facilities.add("Vendor & Venue Management");
                        facilities.add("Guest & Hospitality Desk");
                    }

                    List<Map<String, Object>> orgEventList = orgEvents.stream()
                            .filter(ev -> !"CANCELLED".equalsIgnoreCase(ev.getStatus()))
                            .limit(5)
                            .map(ev -> {
                                Map<String, Object> em = new LinkedHashMap<>();
                                em.put("id", ev.getId());
                                em.put("title", ev.getEventName());
                                em.put("eventType", ev.getEventType());
                                em.put("date", ev.getEventDate() != null ? ev.getEventDate().toString() : "");
                                em.put("city", ev.getCity());
                                em.put("budget", ev.getBudget());
                                em.put("requirements", nonBlank(ev.getRequirements(), ""));
                                return em;
                            }).toList();

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.getId());
                    m.put("name", op != null ? nonBlank(op.getCompanyName(), u.getFullName()) : nonBlank(u.getOrganizationName(), u.getFullName()));
                    String logoUrl = op != null && op.getLogoFileName() != null && !op.getLogoFileName().isBlank()
                            ? "/api/organizer/media/" + op.getLogoFileName()
                            : (u.getProfilePhotoFileName() != null && !u.getProfilePhotoFileName().isBlank()
                                    ? "/api/auth/actors/photo/" + u.getProfilePhotoFileName()
                                    : "");
                    m.put("logoUrl", logoUrl);
                    m.put("city", op != null ? nonBlank(op.getCity(), nonBlank(u.getCity(), "India")) : nonBlank(u.getCity(), "India"));
                    m.put("area", op != null ? nonBlank(op.getArea(), "") : "");
                    m.put("address", op != null ? nonBlank(op.getAddress(), "") : "");
                    m.put("specialization", op != null ? nonBlank(op.getSpecialization(), "Event Management") : "Event Management");
                    m.put("desc", op != null ? nonBlank(op.getAboutUs(), nonBlank(op.getBio(), "")) : nonBlank(u.getPortfolioOrBio(), ""));
                    m.put("website", op != null ? nonBlank(op.getWebsite(), "") : "");
                    m.put("socialLinks", op != null ? nonBlank(op.getSocialLinks(), "") : "");
                    m.put("contactNumber", op != null ? nonBlank(op.getContactNumber(), nonBlank(u.getPhone(), "")) : nonBlank(u.getPhone(), ""));
                    m.put("email", op != null ? nonBlank(op.getEmail(), u.getEmail()) : u.getEmail());
                    m.put("startingPrice", startingPrice);
                    m.put("eventsCount", orgEvents.size());
                    m.put("facilities", new ArrayList<>(facilities));
                    m.put("events", orgEventList);
                    return m;
                }).toList();
    }

    private Map<String, Object> toUserProfileMap(UserAccount u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("fullName", u.getFullName());
        m.put("email", u.getEmail());
        m.put("phone", nonBlank(u.getPhone(), ""));
        m.put("dob", nonBlank(u.getDateOfBirth(), ""));
        m.put("gender", nonBlank(u.getGender(), ""));
        m.put("city", nonBlank(u.getCity(), ""));
        m.put("bio", nonBlank(u.getPortfolioOrBio(), ""));
        m.put("photoUrl", u.getProfilePhotoFileName() != null ? "/api/auth/actors/photo/" + u.getProfilePhotoFileName() : "");
        m.put("publicProfile", u.isPublicProfile());
        m.put("emailAlerts", u.isEmailAlerts());
        m.put("eventReminders", u.isAuditionReminders());
        return m;
    }

    private Map<String, Object> toSavedItemMap(SavedWishlistItem s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("itemType", s.getItemType());
        m.put("targetId", s.getTargetId());
        m.put("title", s.getTitle());
        m.put("subtitle", nonBlank(s.getSubtitle(), ""));
        m.put("createdAt", s.getCreatedAt() != null ? s.getCreatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toBookingMap(UserAudienceBooking b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("bookingCode", b.getBookingCode());
        m.put("bookingType", b.getBookingType());
        m.put("targetId", b.getTargetId());
        m.put("title", b.getTitle());
        m.put("venueOrHost", nonBlank(b.getVenueOrHost(), ""));
        m.put("scheduledSlot", nonBlank(b.getScheduledSlot(), ""));
        m.put("amount", b.getAmount() != null ? b.getAmount() : BigDecimal.ZERO);
        m.put("status", b.getStatus());
        m.put("ticketCode", nonBlank(b.getTicketCode(), ""));
        String priorityLevel = nonBlank(b.getPriorityLevel(), "STANDARD");
        m.put("priorityLevel", priorityLevel);
        m.put("priorityLabel", subscriptionService.resolveEventBookingPriorityLabel(priorityLevel));
        m.put("notes", nonBlank(b.getNotes(), ""));
        m.put("refundNote", nonBlank(b.getRefundNote(), ""));
        m.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : "");
        if ("EVENT_PASS".equalsIgnoreCase(b.getBookingType()) && b.getTargetId() != null && b.getTargetId() > 0) {
            String mapLink = eventRepo.findById(b.getTargetId())
                    .map(ev -> com.example.demo.service.EventManagementService.normalizeGpsMapUrl(ev.getMapLink()))
                    .orElse(null);
            m.put("mapLink", mapLink != null ? mapLink : "");
        }
        if ("MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()) && eventManagementService != null) {
            eventManagementService.enrichClientEnquiryContractAndPayment(m, b);
        }
        return m;
    }

    private Map<String, Object> toNotificationMap(VendorNotification n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("title", n.getTitle());
        m.put("body", n.getMessage());
        m.put("category", nonBlank(n.getType(), "general"));
        m.put("read", n.isReadFlag());
        m.put("time", n.getCreatedAt() != null ? n.getCreatedAt().toString() : "");
        return m;
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nonBlank(String v, String fallback) { return (v == null || v.isBlank()) ? fallback : v; }
    private static String truncate(String v, int max) { return v == null || v.length() <= max ? v : v.substring(0, max); }
    private static Long parseLong(Object o) {
        try { return o == null ? null : Long.valueOf(String.valueOf(o).trim()); }
        catch (NumberFormatException ex) { return null; }
    }
    private static BigDecimal parseBigDecimal(Object o, BigDecimal fallback) {
        try { return o == null || String.valueOf(o).isBlank() ? fallback : new BigDecimal(String.valueOf(o).trim()); }
        catch (NumberFormatException ex) { return fallback; }
    }
}
