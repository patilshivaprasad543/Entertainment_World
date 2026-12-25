package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class EventManagementService {

    public static final Path ORG_MEDIA_DIR = Paths.get("uploads", "organizer-media").toAbsolutePath().normalize();
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    private final OrganizerProfileRepository profileRepository;
    private final EventRepository eventRepository;
    private final EventPostRepository postRepository;
    private final EventProfessionalBookingRepository profBookingRepository;
    private final ProfessionalShortlistRepository shortlistRepository;
    private final EventTeamMemberRepository teamRepository;
    private final EventExpenseRepository expenseRepository;
    private final EventScheduleItemRepository scheduleRepository;
    private final BookingReviewRepository reviewRepository;
    private final EventPaymentRecordRepository paymentRepository;
    private final OrganizerTeamMemberRepository orgTeamRepository;
    private final UserAccountRepository userAccountRepository;
    private final SavedWishlistItemRepository wishlistRepository;
    private final VendorNotificationRepository notificationRepository;
    private final VenueBookingRepository venueBookingRepository;
    private final VenueEnquiryRepository venueEnquiryRepository;
    private final VenueRepository venueRepository;
    private final SubscriptionService subscriptionService;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private NetworkConnectionRepository networkConnectionRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CategoryVendorBookingRepository categoryVendorBookingRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PlatformContractRepository platformContractRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalAvailabilityRepository professionalAvailabilityRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PlatformPaymentRecordRepository platformPaymentRecordRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserAudienceBookingRepository audienceBookingRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PlatformContractService platformContractService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalAvailabilitySyncService availabilitySyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionCoordinationRequestRepository coordRequestRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.EventSponsorshipOpportunityRepository sponsorshipOpportunityRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.EventSponsorshipApplicationRepository sponsorshipApplicationRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserDashboardFlowService userDashboardFlowService;
    public EventManagementService(
            OrganizerProfileRepository profileRepository,
            EventRepository eventRepository,
            EventPostRepository postRepository,
            EventProfessionalBookingRepository profBookingRepository,
            ProfessionalShortlistRepository shortlistRepository,
            EventTeamMemberRepository teamRepository,
            EventExpenseRepository expenseRepository,
            EventScheduleItemRepository scheduleRepository,
            BookingReviewRepository reviewRepository,
            EventPaymentRecordRepository paymentRepository,
            OrganizerTeamMemberRepository orgTeamRepository,
            UserAccountRepository userAccountRepository,
            SavedWishlistItemRepository wishlistRepository,
            VendorNotificationRepository notificationRepository,
            VenueBookingRepository venueBookingRepository,
            VenueEnquiryRepository venueEnquiryRepository,
            VenueRepository venueRepository,
            SubscriptionService subscriptionService
    ) {
        this.profileRepository = profileRepository;
        this.eventRepository = eventRepository;
        this.postRepository = postRepository;
        this.profBookingRepository = profBookingRepository;
        this.shortlistRepository = shortlistRepository;
        this.teamRepository = teamRepository;
        this.expenseRepository = expenseRepository;
        this.scheduleRepository = scheduleRepository;
        this.reviewRepository = reviewRepository;
        this.paymentRepository = paymentRepository;
        this.orgTeamRepository = orgTeamRepository;
        this.userAccountRepository = userAccountRepository;
        this.wishlistRepository = wishlistRepository;
        this.notificationRepository = notificationRepository;
        this.venueBookingRepository = venueBookingRepository;
        this.venueEnquiryRepository = venueEnquiryRepository;
        this.venueRepository = venueRepository;
        this.subscriptionService = subscriptionService;
    }

    public record OrganizerPlanLimits(
            String tier,
            String planName,
            int maxActiveEvents,
            int maxWishlist,
            int maxTeamAccounts,
            int aiMatchingLimit,
            boolean allowTeamBuilder,
            boolean allowMultiEvent,
            String budgetLevel,
            String reportLevel
    ) {}

    public OrganizerPlanLimits getPlanLimits(UserAccount organizer) {
        UserSubscription sub = subscriptionService.ensureActiveOrDefaultFree(organizer);
        SubscriptionPlan plan = sub != null ? sub.getPlan() : null;
        String tier = plan != null && plan.getTier() != null ? plan.getTier().toUpperCase(Locale.ROOT) : "FREE";
        String planName = plan != null && plan.getPlanName() != null ? plan.getPlanName() : "Event Management Basic";

        OrganizerPlanLimits defaults = switch (tier) {
            case "PRO" -> new OrganizerPlanLimits(tier, planName, 20, 500, 10, 100, true, true, "ADVANCED", "DETAILED");
            case "PREMIUM" -> new OrganizerPlanLimits(tier, planName, 5, 100, 3, 20, true, true, "ADVANCED", "DETAILED");
            default -> new OrganizerPlanLimits("FREE", planName, 1, 20, 1, 0, false, false, "BASIC", "BASIC");
        };
        if (plan == null) {
            return defaults;
        }
        int maxEvents = normalizePlanCap(plan.getUsageLimit(), defaults.maxActiveEvents());
        int maxTeams = normalizePlanCap(plan.getTeamAccountsLimit(), defaults.maxTeamAccounts());
        int maxWish = normalizePlanCap(plan.getWishlistLimit(), defaults.maxWishlist());
        int aiLimit = normalizePlanCap(plan.getAiPracticeLimit(), defaults.aiMatchingLimit());
        boolean allowTeamBuilder = plan.getTeamAccountsLimit() != null ? maxTeams > 1 : defaults.allowTeamBuilder();
        boolean allowMultiEvent = plan.getUsageLimit() != null ? maxEvents > 1 : defaults.allowMultiEvent();
        return new OrganizerPlanLimits(
                tier,
                planName,
                maxEvents,
                maxWish,
                maxTeams,
                aiLimit,
                allowTeamBuilder,
                allowMultiEvent,
                defaults.budgetLevel(),
                defaults.reportLevel()
        );
    }

    private static int normalizePlanCap(Integer dbVal, int fallback) {
        if (dbVal == null) return fallback;
        return dbVal < 0 ? Integer.MAX_VALUE : dbVal;
    }

    // ==================== DASHBOARD HOME ====================

    public Map<String, Object> getDashboardHome(UserAccount org) {
        OrganizerPlanLimits limits = getPlanLimits(org);
        List<Event> events = eventRepository.findByOrganizerOrderByIdDesc(org);
        LocalDate today = LocalDate.now();
        long upcoming = events.stream().filter(e -> "PUBLISHED".equals(e.getStatus()) && e.getEventDate().isAfter(today)).count();
        long ongoing = events.stream().filter(e -> "ONGOING".equals(e.getStatus()) || ("PUBLISHED".equals(e.getStatus()) && e.getEventDate().equals(today))).count();
        long completed = events.stream().filter(e -> "COMPLETED".equals(e.getStatus())).count();

        List<EventProfessionalBooking> profBookings = profBookingRepository.findByOrganizerOrderByIdDesc(org);
        long pendingProf = profBookings.stream()
                .filter(b -> "PENDING".equalsIgnoreCase(b.getStatus())
                        || "COUNTEROFFER".equalsIgnoreCase(b.getStatus())
                        || "ACCEPTED".equalsIgnoreCase(b.getStatus()))
                .count();
        long confirmedProf = profBookings.stream().filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()) || "COMPLETED".equalsIgnoreCase(b.getStatus())).count();

        List<VenueEnquiry> venueEnqs = venueEnquiryRepository.findByRequesterOrderByIdDesc(org);
        long pendingVenueEnq = venueEnqs.stream().filter(e -> "NEW".equals(e.getStatus()) || "UNDER_REVIEW".equals(e.getStatus()) || "QUOTATION_SENT".equals(e.getStatus())).count();

        List<VenueBooking> venueBookings = venueBookingRepository.findByRequesterOrderByIdDesc(org);
        long confirmedVenue = venueBookings.stream().filter(b -> "CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus())).count();

        BigDecimal totalBudget = events.stream().map(e -> e.getBudget() == null ? BigDecimal.ZERO : e.getBudget()).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<EventPaymentRecord> payments = paymentRepository.findByOrganizerOrderByIdDesc(org);
        BigDecimal totalPayments = payments.stream().map(p -> p.getPaidAmount() == null ? BigDecimal.ZERO : p.getPaidAmount()).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<VendorNotification> notifs = notificationRepository.findByRecipientOrderByCreatedAtDesc(org);
        long unreadNotifs = notifs.stream().filter(n -> !n.isReadFlag()).count();

        List<ProductionCoordinationRequest> coordReqs = coordRequestRepository != null
                ? coordRequestRepository.findByEventManagerIdOrderByCreatedAtDescIdDesc(org.getId())
                : List.of();
        long castingRequestsCount = coordReqs.stream()
                .filter(r -> !"PRODUCTION_HOUSE".equalsIgnoreCase(r.getRequesterRole()) && r.getProductionHouse() == null)
                .count();
        long productionRequestsCount = coordReqs.stream()
                .filter(r -> "PRODUCTION_HOUSE".equalsIgnoreCase(r.getRequesterRole()) || r.getProductionHouse() != null)
                .count();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalEvents", events.size());
        res.put("upcomingEvents", upcoming);
        res.put("ongoingEvents", ongoing);
        res.put("completedEvents", completed);
        res.put("pendingProfessionalRequests", pendingProf);
        res.put("confirmedProfessionalBookings", confirmedProf);
        res.put("pendingVenueEnquiries", pendingVenueEnq);
        res.put("confirmedVenueBookings", confirmedVenue);
        res.put("totalEventBudget", totalBudget);
        res.put("totalPayments", totalPayments);
        res.put("unreadNotifications", unreadNotifs);
        res.put("castingRequestsCount", castingRequestsCount);
        res.put("productionRequestsCount", productionRequestsCount);
        res.put("planLimits", limits);
        res.put("upcomingEventsList", events.stream().filter(e -> !e.getEventDate().isBefore(today)).limit(5).map(this::toEventMap).toList());
        res.put("pendingRequests", profBookings.stream()
                .filter(b -> "PENDING".equalsIgnoreCase(b.getStatus())
                        || "COUNTEROFFER".equalsIgnoreCase(b.getStatus())
                        || "ACCEPTED".equalsIgnoreCase(b.getStatus()))
                .limit(5).map(this::toProfBookingMap).toList());
        res.put("upcomingSchedule", scheduleRepository.findByOrganizerOrderByScheduleDateAscStartTimeAsc(org).stream().limit(5).map(this::toScheduleMap).toList());
        res.put("recentPayments", payments.stream().limit(5).map(this::toPaymentMap).toList());
        return res;
    }

    // ==================== PROFILE & VERIFICATION ====================

    public Map<String, Object> getProfile(UserAccount org) {
        OrganizerProfile p = profileRepository.findByUserAccount(org).orElseGet(() -> {
            OrganizerProfile np = new OrganizerProfile();
            np.setUserAccount(org);
            np.setCompanyName(isNotBlank(org.getOrganizationName()) ? org.getOrganizationName() : org.getFullName());
            np.setEmail(org.getEmail());
            np.setContactNumber(org.getPhone());
            np.setCity(org.getCity());
            np.setUpdatedAt(LocalDateTime.now());
            return profileRepository.save(np);
        });
        return toProfileMap(p, org);
    }

    @Transactional
    public Map<String, Object> updateProfile(UserAccount org, Map<String, Object> body) {
        OrganizerProfile p = profileRepository.findByUserAccount(org).orElseGet(() -> {
            OrganizerProfile np = new OrganizerProfile();
            np.setUserAccount(org);
            return np;
        });
        String previousEmail = trimOrNull(p.getEmail());
        p.setCompanyName(strOrDefault(body.get("companyName"), org.getFullName()));
        p.setAboutUs(trimOrNull(str(body.get("aboutUs"))));
        p.setBio(trimOrNull(str(body.get("bio"))));
        p.setSpecialization(trimOrNull(str(body.get("specialization"))));
        p.setCountry(strOrDefault(body.get("country"), "India"));
        p.setState(trimOrNull(str(body.get("state"))));
        p.setCity(trimOrNull(str(body.get("city"))));
        p.setArea(trimOrNull(str(body.get("area"))));
        p.setAddress(trimOrNull(str(body.get("address"))));
        p.setContactNumber(trimOrNull(str(body.get("contactNumber"))));
        String nextEmail = strOrDefault(body.get("email"), org.getEmail());
        p.setEmail(nextEmail);
        syncSponsorshipCompanyEmail(previousEmail, nextEmail, p.getCompanyName());
        p.setWebsite(trimOrNull(str(body.get("website"))));
        p.setSocialLinks(trimOrNull(str(body.get("socialLinks"))));
        BigDecimal budgetMin = body.get("budgetMin") != null && !str(body.get("budgetMin")).isBlank()
                ? toDecimal(body.get("budgetMin"), null) : null;
        BigDecimal budgetMax = body.get("budgetMax") != null && !str(body.get("budgetMax")).isBlank()
                ? toDecimal(body.get("budgetMax"), null) : null;
        if ((budgetMin != null && budgetMin.compareTo(BigDecimal.ZERO) < 0)
                || (budgetMax != null && budgetMax.compareTo(BigDecimal.ZERO) < 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event budget must be zero or positive.");
        }
        if (budgetMin != null && budgetMax != null && budgetMax.compareTo(budgetMin) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maximum event budget must be greater than or equal to minimum budget.");
        }
        p.setBudgetMin(budgetMin);
        p.setBudgetMax(budgetMax);
        p.setUpdatedAt(LocalDateTime.now());
        return toProfileMap(profileRepository.save(p), org);
    }

    private void syncSponsorshipCompanyEmail(String previousEmail, String nextEmail, String companyName) {
        if (previousEmail == null || nextEmail == null || nextEmail.isBlank() || previousEmail.equalsIgnoreCase(nextEmail)) {
            return;
        }
        String normalizedNext = nextEmail.trim().toLowerCase(Locale.ROOT);
        if (sponsorshipOpportunityRepository != null) {
            var opps = sponsorshipOpportunityRepository.findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(previousEmail);
            if (!opps.isEmpty()) {
                opps.forEach(o -> {
                    o.setEventCompanyEmail(normalizedNext);
                    if (isNotBlank(companyName)) o.setEventCompanyName(companyName);
                });
                sponsorshipOpportunityRepository.saveAll(opps);
            }
        }
        if (sponsorshipApplicationRepository != null) {
            var apps = sponsorshipApplicationRepository.findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(previousEmail);
            if (!apps.isEmpty()) {
                apps.forEach(a -> {
                    a.setEventCompanyEmail(normalizedNext);
                    if (isNotBlank(companyName)) a.setEventCompanyName(companyName);
                });
                sponsorshipApplicationRepository.saveAll(apps);
            }
        }
    }

    @Transactional
    public Map<String, Object> uploadProfileMedia(UserAccount org, String kind, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose an image file.");
        }
        OrganizerProfile p = profileRepository.findByUserAccount(org).orElseGet(() -> {
            OrganizerProfile np = new OrganizerProfile();
            np.setUserAccount(org);
            np.setCompanyName(org.getFullName());
            return np;
        });
        try {
            String stored = storeFile(file, ORG_MEDIA_DIR);
            if ("COVER".equalsIgnoreCase(kind)) p.setCoverImageFileName(stored);
            else p.setLogoFileName(stored);
            p.setUpdatedAt(LocalDateTime.now());
            return toProfileMap(profileRepository.save(p), org);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save image.");
        }
    }

    // ==================== EVENT POSTS ====================

    @Transactional
    public int purgeExpiredPosts() {
        List<EventPost> expired = postRepository.findByEventDateBefore(LocalDate.now());
        if (expired.isEmpty()) {
            return 0;
        }
        postRepository.deleteAll(expired);
        return expired.size();
    }

    @Transactional
    public List<Map<String, Object>> listPosts() {
        purgeExpiredPosts();
        return postRepository.findAllByOrderByIdDesc().stream()
                .sorted(Comparator.comparing(EventPost::isPinned).reversed())
                .map(this::toPostMap)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> listPromotionalPostsForDashboard(UserAccount viewer, String roleOverride) {
        purgeExpiredPosts();
        String viewerRole = isNotBlank(roleOverride)
                ? roleOverride.trim().toUpperCase(Locale.ROOT)
                : (viewer != null && viewer.getRole() != null ? viewer.getRole().name() : "USER");
        boolean countView = viewer == null || viewer.getRole() != UserRole.EVENT_MANAGEMENT;
        List<EventPost> matched = postRepository.findAllByOrderByIdDesc().stream()
                .filter(EventPost::isBroadcasted)
                .filter(p -> {
                    if ("ADMIN".equals(viewerRole)) return true;
                    String targets = p.getTargetDashboards() == null ? "ALL" : p.getTargetDashboards().trim().toUpperCase(Locale.ROOT);
                    if (targets.isEmpty() || "ALL".equals(targets)) return true;
                    return Arrays.stream(targets.split(",")).map(String::trim).anyMatch(t -> t.equals(viewerRole) || "ALL".equals(t));
                })
                .sorted(Comparator.comparing(EventPost::isPinned).reversed())
                .toList();
        if (countView && !matched.isEmpty()) {
            matched.forEach(p -> p.setViewsCount(p.getViewsCount() + 1));
            postRepository.saveAll(matched);
        }
        return matched.stream().map(p -> toPostMap(p, viewer)).toList();
    }

    @Transactional
    public Map<String, Object> createPost(UserAccount org, Map<String, Object> body) {
        String desc = str(body.get("description"));
        if (!isNotBlank(desc)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Post description is required.");
        EventPost p = new EventPost();
        p.setOrganizer(org);
        p.setTitle(trimOrNull(str(body.get("title"))));
        p.setDescription(desc.trim());
        p.setPostType(strOrDefault(body.get("postType"), "ANNOUNCEMENT").toUpperCase(Locale.ROOT));
        p.setCategory(strOrDefault(body.get("category"), "PROMOTIONAL").toUpperCase(Locale.ROOT));
        String targets = strOrDefault(body.get("targetDashboards"), "ALL").toUpperCase(Locale.ROOT);
        p.setTargetDashboards(targets.isBlank() ? "ALL" : targets);
        p.setCity(trimOrNull(str(body.get("city"))));
        p.setEventDate(parseDate(body.get("eventDate")));
        p.setCtaLabel(trimOrNull(str(body.get("ctaLabel"))));
        p.setCtaLink(trimOrNull(str(body.get("ctaLink"))));
        p.setTags(trimOrNull(str(body.get("tags"))));
        p.setPinned(toBool(body.get("pinned"), false));
        String mediaUrl = trimOrNull(str(body.get("videoUrl")));
        if (!isNotBlank(mediaUrl)) mediaUrl = trimOrNull(str(body.get("mediaUrl")));
        if (isNotBlank(mediaUrl)) p.setMediaFileName(mediaUrl);
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        EventPost saved = postRepository.save(p);
        if (toBool(body.get("broadcastToAll"), true) && !"NONE".equalsIgnoreCase(saved.getTargetDashboards())) {
            dispatchPostBroadcast(org, saved, saved.getTargetDashboards());
        }
        return toPostMap(saved);
    }

    @Transactional
    public Map<String, Object> broadcastPost(UserAccount org, Long id, String targetDashboardsRaw) {
        EventPost p = postRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event post not found."));
        String targets = isNotBlank(targetDashboardsRaw) ? targetDashboardsRaw.trim().toUpperCase(Locale.ROOT)
                : (isNotBlank(p.getTargetDashboards()) ? p.getTargetDashboards() : "ALL");
        p.setTargetDashboards(targets);
        dispatchPostBroadcast(org, p, targets);
        return toPostMap(postRepository.save(p));
    }

    @Transactional
    public Map<String, Object> togglePinPost(UserAccount org, Long id) {
        EventPost p = postRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event post not found."));
        p.setPinned(!p.isPinned());
        p.setUpdatedAt(LocalDateTime.now());
        return toPostMap(postRepository.save(p));
    }

    private int dispatchPostBroadcast(UserAccount org, EventPost p, String targetsRaw) {
        List<UserRole> roles = resolveTargetRoles(targetsRaw);
        List<UserAccount> recipients = userAccountRepository.findByRoleInOrderByIdDesc(roles);
        String headline = isNotBlank(p.getTitle()) ? p.getTitle() : "Event Promotional Post";
        String bodyText = org.getFullName() + " shared a promotional post: " + headline
                + (isNotBlank(p.getCity()) ? " (" + p.getCity() + ")" : "")
                + " — " + (p.getDescription().length() > 160 ? p.getDescription().substring(0, 160) + "..." : p.getDescription());
        int sent = 0;
        for (UserAccount u : recipients) {
            if (u.isSuspended() || Objects.equals(u.getId(), org.getId())) continue;
            if (u.getVerificationStatus() != null && u.getVerificationStatus() != VerificationStatus.APPROVED) continue;
            notificationRepository.save(new VendorNotification(
                    u,
                    "Promo: " + headline,
                    bodyText,
                    "EVENT_PROMO_POST",
                    p.getId()
            ));
            sent++;
        }
        p.setBroadcasted(true);
        p.setNotifiedCount(p.getNotifiedCount() + sent);
        p.setUpdatedAt(LocalDateTime.now());
        postRepository.save(p);
        return sent;
    }

    private static List<UserRole> resolveTargetRoles(String targetsRaw) {
        List<UserRole> allDashboardRoles = List.of(
                UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER,
                UserRole.BRAND, UserRole.VENDOR, UserRole.CASTING, UserRole.INVESTOR
        );
        if (!isNotBlank(targetsRaw) || "ALL".equalsIgnoreCase(targetsRaw.trim())) {
            return allDashboardRoles;
        }
        List<UserRole> parsed = new ArrayList<>();
        for (String token : targetsRaw.split(",")) {
            String t = token.trim().toUpperCase(Locale.ROOT);
            if ("ALL".equals(t)) return allDashboardRoles;
            try {
                parsed.add(UserRole.valueOf(t));
            } catch (IllegalArgumentException ignored) {}
        }
        return parsed.isEmpty() ? allDashboardRoles : parsed;
    }

    @Transactional
    public Map<String, Object> uploadPostMedia(UserAccount org, Long postId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose an image or video file.");
        }
        EventPost p = postRepository.findByIdAndOrganizer(postId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event post not found."));
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        boolean isVid = ct.startsWith("video/") || orig.matches(".*\\.(mp4|webm|mov|ogg|m4v)$");
        boolean isImg = ct.startsWith("image/") || orig.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$");
        if (!isVid && !isImg) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image or video files (JPG, PNG, WEBP, MP4, WebM, MOV) are supported.");
        }
        try {
            String stored = storeFile(file, ORG_MEDIA_DIR);
            p.setMediaFileName(stored);
            if ("ANNOUNCEMENT".equalsIgnoreCase(p.getPostType()) || "UPDATE".equalsIgnoreCase(p.getPostType())) {
                p.setPostType(isVid ? "VIDEO" : "PHOTO");
            }
            p.setUpdatedAt(LocalDateTime.now());
            return toPostMap(postRepository.save(p));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store post media.");
        }
    }

    @Transactional
    public Map<String, Object> uploadPostBackground(UserAccount org, Long postId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a background image file.");
        }
        EventPost p = postRepository.findByIdAndOrganizer(postId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event post not found."));
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        boolean isImg = ct.startsWith("image/") || orig.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$");
        if (!isImg) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image files (JPG, PNG, WEBP, AVIF) are supported for card background.");
        }
        try {
            String stored = storeFile(file, ORG_MEDIA_DIR);
            p.setBackgroundImageFileName(stored);
            p.setUpdatedAt(LocalDateTime.now());
            return toPostMap(postRepository.save(p));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store post background image.");
        }
    }

    private static boolean hasActorId(String csv, Long userId) {
        if (userId == null || !isNotBlank(csv)) return false;
        String target = String.valueOf(userId);
        return Arrays.stream(csv.split(",")).map(String::trim).anyMatch(target::equals);
    }

    private static String appendActorId(String csv, Long userId) {
        if (userId == null) return csv;
        if (hasActorId(csv, userId)) return csv;
        String idStr = String.valueOf(userId);
        return isNotBlank(csv) ? csv + "," + idStr : idStr;
    }

    @Transactional
    public Map<String, Object> likePost(Long id) {
        return likePost(null, id);
    }

    @Transactional
    public Map<String, Object> likePost(UserAccount actor, Long id) {
        EventPost p = postRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found."));
        if (actor != null && hasActorId(p.getLikedUserIds(), actor.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You have already liked this post.");
        }
        p.setLikesCount(p.getLikesCount() + 1);
        if (actor != null) {
            p.setLikedUserIds(appendActorId(p.getLikedUserIds(), actor.getId()));
        }
        EventPost saved = postRepository.save(p);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyOrganizerOfPostEngagement(saved, actor, "liked", null);
        }
        return toPostMap(saved, actor);
    }

    @Transactional
    public Map<String, Object> commentPost(UserAccount org, Long id, String comment) {
        if (!isNotBlank(comment)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment cannot be empty.");
        EventPost p = postRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found."));
        if (org != null && hasActorId(p.getCommentedUserIds(), org.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You have already commented on this post.");
        }
        String entry = (org != null ? org.getFullName() : "Member") + ": " + comment.trim();
        p.setCommentsLog(p.getCommentsLog() == null ? entry : p.getCommentsLog() + "\n" + entry);
        if (org != null) {
            p.setCommentedUserIds(appendActorId(p.getCommentedUserIds(), org.getId()));
        }
        EventPost saved = postRepository.save(p);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyOrganizerOfPostEngagement(saved, org, "commented on", comment);
        }
        return toPostMap(saved, org);
    }

    @Transactional
    public Map<String, Object> reviewPost(UserAccount actor, Long id, Integer rating, String comment) {
        if (rating == null && !isNotBlank(comment)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide a rating (1-5) or review text.");
        }
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }
        EventPost p = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found."));
        if (actor != null && hasActorId(p.getRatedUserIds(), actor.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You have already rated this post.");
        }
        if (rating != null) {
            p.setRatingSum(p.getRatingSum() + rating);
            p.setRatingCount(p.getRatingCount() + 1);
        }
        if (actor != null) {
            p.setRatedUserIds(appendActorId(p.getRatedUserIds(), actor.getId()));
        }
        String stars = rating != null ? ("★" + rating + "/5 ") : "";
        String body = isNotBlank(comment) ? comment.trim() : "Rated this promotional post";
        String entry = (actor != null ? actor.getFullName() : "Member") + ": " + stars + body;
        p.setCommentsLog(p.getCommentsLog() == null ? entry : p.getCommentsLog() + "\n" + entry);
        p.setUpdatedAt(LocalDateTime.now());
        EventPost saved = postRepository.save(p);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyOrganizerOfPostEngagement(saved, actor, "reviewed", stars + body);
        }
        return toPostMap(saved, actor);
    }

    @Transactional
    public void deletePost(UserAccount org, Long id) {
        EventPost p = postRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the post owner can delete this post."));
        postRepository.delete(p);
    }

    // ==================== EVENTS CRUD ====================

    public List<Map<String, Object>> listEvents(UserAccount org) {
        return eventRepository.findByOrganizerOrderByIdDesc(org).stream().map(this::toEventMap).toList();
    }

    public Map<String, Object> getEventFullDetails(UserAccount org, Long eventId) {
        Event e = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        Map<String, Object> res = new LinkedHashMap<>(toEventMap(e));
        res.put("venueBookings", venueBookingRepository.findByEventIdOrderByIdDesc(eventId).stream().map(b -> Map.<String, Object>of(
                "id", b.getId(),
                "bookingCode", b.getBookingCode(),
                "venueId", b.getVenue().getId(),
                "venueName", b.getVenue().getVenueName(),
                "eventDate", b.getEventDate().toString(),
                "totalAmount", b.getTotalAmount(),
                "advancePaid", b.getAdvancePaid(),
                "status", b.getStatus()
        )).toList());
        res.put("professionalBookings", profBookingRepository.findByEventOrderByIdDesc(e).stream().map(this::toProfBookingMap).toList());
        res.put("teamMembers", teamRepository.findByEventAndOrganizerOrderByIdDesc(e, org).stream().map(this::toEventTeamMap).toList());
        res.put("expenses", expenseRepository.findByEventAndOrganizerOrderByIdDesc(e, org).stream().map(this::toExpenseMap).toList());
        res.put("schedule", scheduleRepository.findByEventAndOrganizerOrderByScheduleDateAscSortOrderAscStartTimeAsc(e, org).stream().map(this::toScheduleMap).toList());
        return res;
    }

    @Transactional
    public Map<String, Object> saveEvent(UserAccount org, Long id, Map<String, Object> body) {
        OrganizerPlanLimits limits = getPlanLimits(org);
        String targetStatus = strOrDefault(body.get("status"), "DRAFT").toUpperCase();
        if (!Set.of("DRAFT", "PUBLISHED", "ONGOING", "COMPLETED", "CANCELLED").contains(targetStatus)) {
            targetStatus = "DRAFT";
        }

        if (id != null) {
            Event existingEv = eventRepository.findByIdAndOrganizer(id, org)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
            if ("COMPLETED".equalsIgnoreCase(existingEv.getStatus()) || "CANCELLED".equalsIgnoreCase(existingEv.getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Completed or cancelled events are locked and cannot be edited.");
            }
        }
        if ("PUBLISHED".equals(targetStatus)) {
            long activeCount = eventRepository.countByOrganizerAndStatusIn(org, List.of("PUBLISHED", "ONGOING"));
            boolean alreadyActive = id != null && eventRepository.findByIdAndOrganizer(id, org)
                    .map(ev -> "PUBLISHED".equals(ev.getStatus()) || "ONGOING".equals(ev.getStatus())).orElse(false);
            if (!alreadyActive && activeCount >= limits.maxActiveEvents()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Active event limit reached (" + activeCount + "/" + limits.maxActiveEvents() + ") on " + limits.planName() + ". Please upgrade your plan.");
            }
        }

        String name = str(body.get("eventName"));
        String type = str(body.get("eventType"));
        String city = str(body.get("city"));
        LocalDate date = parseDate(body.get("eventDate"));
        Integer guests = toInt(body.get("expectedGuests"), 0);
        BigDecimal budget = toDecimal(body.get("budget"), BigDecimal.ZERO);
        BigDecimal budgetMin = body.get("budgetMin") != null ? toDecimal(body.get("budgetMin"), BigDecimal.ZERO) : budget;
        BigDecimal budgetMax = body.get("budgetMax") != null ? toDecimal(body.get("budgetMax"), budgetMin) : budget;
        if (body.get("budget") == null) {
            budget = budgetMax;
        }

        if (!isNotBlank(name) || !isNotBlank(type) || !isNotBlank(city) || date == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event Name, Type, City, and Event Date are required.");
        }
        if (guests <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected guests must be a positive number.");
        }
        if (budgetMin.compareTo(BigDecimal.ZERO) < 0 || budgetMax.compareTo(BigDecimal.ZERO) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Budget must be zero or positive.");
        }
        if (budgetMax.compareTo(budgetMin) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maximum budget must be greater than or equal to minimum budget.");
        }
        String start = trimOrNull(str(body.get("startTime")));
        String end = trimOrNull(str(body.get("endTime")));
        if (start != null && end != null && end.compareTo(start) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after Start time.");
        }

        Event ev = id != null
                ? eventRepository.findByIdAndOrganizer(id, org).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."))
                : new Event();
        LocalDate oldDate = id != null ? ev.getEventDate() : null;
        String oldStart = id != null ? ev.getStartTime() : null;
        String oldEnd = id != null ? ev.getEndTime() : null;
        boolean scheduleShifted = id != null && (
                !Objects.equals(oldDate, date)
                        || !Objects.equals(trimOrNull(oldStart), start)
                        || !Objects.equals(trimOrNull(oldEnd), end)
        );
        ev.setOrganizer(org);
        ev.setEventName(name.trim());
        ev.setEventType(type.trim());
        ev.setDescription(trimOrNull(str(body.get("description"))));
        ev.setCountry(strOrDefault(body.get("country"), "India"));
        ev.setState(trimOrNull(str(body.get("state"))));
        ev.setCity(city.trim());
        ev.setArea(trimOrNull(str(body.get("area"))));
        ev.setAddress(trimOrNull(str(body.get("address"))));
        ev.setMapLink(normalizeGpsMapUrl(str(body.get("mapLink"))));
        ev.setEventDate(date);
        ev.setStartTime(start);
        ev.setEndTime(end);
        ev.setBudget(budget);
        ev.setBudgetMin(budgetMin);
        ev.setBudgetMax(budgetMax);
        ev.setExpectedGuests(guests);
        ev.setRequirements(trimOrNull(str(body.get("requirements"))));
        ev.setStatus(targetStatus);
        Object rawInfo = body.get("customerUpdateInfo");
        if (rawInfo instanceof Map<?, ?> infoMap) {
            @SuppressWarnings("unchecked")
            Map<String, Object> castMap = (Map<String, Object>) infoMap;
            applyCustomerInfoFromMap(ev, castMap);
        }
        if (scheduleShifted) {
            String oldTiming = formatTimingLabel(oldDate, oldStart, oldEnd);
            String newTiming = formatTimingLabel(date, start, end);
            String reason = trimOrNull(str(body.get("rescheduleReason")));
            if (reason == null) reason = trimOrNull(str(body.get("reason")));
            Map<String, Object> infoMap = new LinkedHashMap<>(extractCustomerUpdateInfo(ev));
            infoMap.put("dateAndTimings", newTiming);
            String shiftNote = "EVENT RESCHEDULED: Shifted from " + oldTiming + " to " + newTiming
                    + (reason != null ? " (" + reason + ")" : "");
            String existingExtra = trimOrNull(str(infoMap.get("extraServicesUpdates")));
            infoMap.put("extraServicesUpdates", existingExtra != null ? shiftNote + " | " + existingExtra : shiftNote);
            applyCustomerInfoFromMap(ev, infoMap);
        }
        if (ev.getCreatedAt() == null) ev.setCreatedAt(LocalDateTime.now());
        ev.setUpdatedAt(LocalDateTime.now());
        Event saved = eventRepository.save(ev);
        Map<String, Object> out = new LinkedHashMap<>(toEventMap(saved));
        if (scheduleShifted) {
            int notified = broadcastEventReschedule(org, saved, oldDate, oldStart, oldEnd, trimOrNull(str(body.get("rescheduleReason"))));
            out.put("rescheduleNotifiedCount", notified);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> saveEventCustomerInfo(UserAccount org, Long eventId, Map<String, Object> body) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        applyCustomerInfoFromMap(ev, body == null ? Map.of() : body);
        ev.setUpdatedAt(LocalDateTime.now());
        return toEventMap(eventRepository.save(ev));
    }

    private static void applyCustomerInfoFromMap(Event ev, Map<String, Object> info) {
        Map<String, String> clean = new LinkedHashMap<>();
        putClean(clean, "eventNameAndType", str(info.get("eventNameAndType")));
        putClean(clean, "dateAndTimings", str(info.get("dateAndTimings")));
        putClean(clean, "venueOrLink", str(info.get("venueOrLink")));
        putClean(clean, "spaceFacilities", str(info.get("spaceFacilities")));
        putClean(clean, "technicalAvFacilities", str(info.get("technicalAvFacilities")));
        putClean(clean, "foodHospitality", str(info.get("foodHospitality")));
        putClean(clean, "parkingSecurity", str(info.get("parkingSecurity")));
        putClean(clean, "extraServicesUpdates", str(info.get("extraServicesUpdates")));
        putClean(clean, "contactPerson", str(info.get("contactPerson")));
        putClean(clean, "formatNeeded", strOrDefault(info.get("formatNeeded"), "WhatsApp Message"));

        boolean anyContent = List.of(
                "eventNameAndType", "dateAndTimings", "venueOrLink",
                "spaceFacilities", "technicalAvFacilities", "foodHospitality",
                "parkingSecurity", "extraServicesUpdates", "contactPerson"
        ).stream().anyMatch(k -> isNotBlank(clean.get(k)));

        if (!anyContent) {
            ev.setCustomerUpdateInfoJson(null);
            return;
        }
        clean.put("updatedAt", LocalDateTime.now().withNano(0).toString());
        try {
            ev.setCustomerUpdateInfoJson(JSON_MAPPER.writeValueAsString(clean));
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not serialize event information.");
        }
    }

    private static void putClean(Map<String, String> map, String key, String val) {
        String v = trimOrNull(val);
        map.put(key, v == null ? "" : v);
    }

    public static Map<String, Object> extractCustomerUpdateInfo(Event e) {
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, String> stored = new LinkedHashMap<>();
        if (e != null && isNotBlank(e.getCustomerUpdateInfoJson())) {
            try {
                Map<String, String> parsed = JSON_MAPPER.readValue(
                        e.getCustomerUpdateInfoJson(),
                        new TypeReference<Map<String, String>>() {}
                );
                if (parsed != null) stored.putAll(parsed);
            } catch (Exception ignored) {}
        }

        String nameAndType = firstNonBlank(stored.get("eventNameAndType"),
                e != null && isNotBlank(e.getEventName())
                        ? (isNotBlank(e.getEventType()) ? e.getEventName() + " (" + e.getEventType() + ")" : e.getEventName())
                        : "");
        String defaultTimings = "";
        if (e != null && e.getEventDate() != null) {
            defaultTimings = e.getEventDate().toString()
                    + (isNotBlank(e.getStartTime()) ? " | " + e.getStartTime() : "")
                    + (isNotBlank(e.getEndTime()) ? " – " + e.getEndTime() : "");
        }
        String dateAndTimings = firstNonBlank(stored.get("dateAndTimings"), defaultTimings);
        String defaultVenue = "";
        if (e != null) {
            String addr = isNotBlank(e.getAddress()) ? e.getAddress() : (isNotBlank(e.getCity()) ? e.getCity() : "");
            defaultVenue = isNotBlank(e.getMapLink()) ? (addr.isEmpty() ? e.getMapLink() : addr + " | " + e.getMapLink()) : addr;
        }
        String venueOrLink = firstNonBlank(stored.get("venueOrLink"), defaultVenue);
        String spaceFacilities = firstNonBlank(stored.get("spaceFacilities"), "");
        String technicalAvFacilities = firstNonBlank(stored.get("technicalAvFacilities"), "");
        String foodHospitality = firstNonBlank(stored.get("foodHospitality"), "");
        String parkingSecurity = firstNonBlank(stored.get("parkingSecurity"), "");
        String extraServicesUpdates = firstNonBlank(stored.get("extraServicesUpdates"), "");
        String contactPerson = firstNonBlank(stored.get("contactPerson"),
                e != null && e.getOrganizer() != null
                        ? (isNotBlank(e.getOrganizer().getFullName()) ? e.getOrganizer().getFullName() : "")
                        + (isNotBlank(e.getOrganizer().getPhone()) ? " (" + e.getOrganizer().getPhone() + ")" : "")
                        : "");
        String formatNeeded = firstNonBlank(stored.get("formatNeeded"), "WhatsApp Message");
        String updatedAt = firstNonBlank(stored.get("updatedAt"), "");

        boolean hasInfo = !stored.isEmpty() && List.of(
                "spaceFacilities", "technicalAvFacilities", "foodHospitality",
                "parkingSecurity", "extraServicesUpdates", "venueOrLink", "dateAndTimings", "contactPerson", "eventNameAndType"
        ).stream().anyMatch(k -> isNotBlank(stored.get(k)));

        out.put("eventNameAndType", nameAndType);
        out.put("dateAndTimings", dateAndTimings);
        out.put("venueOrLink", venueOrLink);
        out.put("spaceFacilities", spaceFacilities);
        out.put("technicalAvFacilities", technicalAvFacilities);
        out.put("foodHospitality", foodHospitality);
        out.put("parkingSecurity", parkingSecurity);
        out.put("extraServicesUpdates", extraServicesUpdates);
        out.put("contactPerson", contactPerson);
        out.put("formatNeeded", formatNeeded);
        out.put("updatedAt", updatedAt);
        out.put("hasInfo", hasInfo);
        out.put("formattedMessage", buildFormattedEventMessage(
                nameAndType, dateAndTimings, venueOrLink, spaceFacilities,
                technicalAvFacilities, foodHospitality, parkingSecurity,
                extraServicesUpdates, contactPerson, formatNeeded
        ));
        return out;
    }

    private static String firstNonBlank(String primary, String fallback) {
        return isNotBlank(primary) ? primary.trim() : (fallback == null ? "" : fallback.trim());
    }

    private static String buildFormattedEventMessage(
            String nameAndType, String dateAndTimings, String venueOrLink,
            String spaceFacilities, String technicalAvFacilities, String foodHospitality,
            String parkingSecurity, String extraServicesUpdates, String contactPerson, String formatNeeded
    ) {
        String fmt = formatNeeded == null ? "" : formatNeeded.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        if (fmt.contains("email")) {
            sb.append("Subject: Event Details & Available Facilities — ").append(nameAndType).append("\n\n");
            sb.append("Dear Client / Guest,\n\nWe are pleased to share complete details and facilities for ").append(nameAndType).append(":\n\n");
        } else if (fmt.contains("website") || fmt.contains("listing")) {
            sb.append(nameAndType).append(" — Event & Venue Facility Guide\n\n");
        } else {
            sb.append("✨ Event & Venue Details — ").append(nameAndType).append(" ✨\n\n");
        }
        if (isNotBlank(dateAndTimings)) sb.append("📅 Date & Timings: ").append(dateAndTimings).append("\n");
        if (isNotBlank(venueOrLink)) sb.append("📍 Location / Link: ").append(venueOrLink).append("\n");
        if (isNotBlank(spaceFacilities)) sb.append("🏢 Space & Setup: ").append(spaceFacilities).append("\n");
        if (isNotBlank(technicalAvFacilities)) sb.append("🎙️ Technical & AV: ").append(technicalAvFacilities).append("\n");
        if (isNotBlank(foodHospitality)) sb.append("☕ Food & Hospitality: ").append(foodHospitality).append("\n");
        if (isNotBlank(parkingSecurity)) sb.append("🅿️ Parking & Security: ").append(parkingSecurity).append("\n");
        if (isNotBlank(extraServicesUpdates)) sb.append("🔔 Extra Services / Updates: ").append(extraServicesUpdates).append("\n");
        if (isNotBlank(contactPerson)) sb.append("📞 Event Manager Contact: ").append(contactPerson).append("\n");
        return sb.toString().trim();
    }

    @Transactional
    public Map<String, Object> uploadEventPhotos(UserAccount org, Long eventId, List<MultipartFile> files) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        if (files == null || files.stream().allMatch(f -> f == null || f.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select at least one event photo.");
        }
        List<String> existing = new ArrayList<>(extractPhotoFileNames(ev));
        int added = 0;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            if (existing.size() >= 12) break;
            String contentType = file.getContentType();
            String origName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
            boolean isImage = (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("image/"))
                    || origName.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$");
            if (!isImage) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image files (JPG, PNG, WEBP, GIF) are allowed for event photos.");
            }
            try {
                String stored = storeFile(file, ORG_MEDIA_DIR);
                existing.add(stored);
                added++;
            } catch (IOException ex) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save event photo.");
            }
        }
        if (added == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No valid photo files uploaded (max 12 per event).");
        }
        syncEventPhotos(ev, existing);
        ev.setUpdatedAt(LocalDateTime.now());
        return toEventMap(eventRepository.save(ev));
    }

    @Transactional
    public Map<String, Object> deleteEventPhoto(UserAccount org, Long eventId, String fileName) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        String target = Path.of(fileName == null ? "" : fileName).getFileName().toString();
        List<String> existing = new ArrayList<>(extractPhotoFileNames(ev));
        boolean removed = existing.removeIf(fn -> fn.equals(target));
        if (!removed) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event photo not found.");
        }
        syncEventPhotos(ev, existing);
        ev.setUpdatedAt(LocalDateTime.now());
        Event saved = eventRepository.save(ev);
        try {
            Path p = ORG_MEDIA_DIR.resolve(target).normalize();
            if (p.startsWith(ORG_MEDIA_DIR)) Files.deleteIfExists(p);
        } catch (IOException ignored) {}
        return toEventMap(saved);
    }

    private static void syncEventPhotos(Event ev, List<String> fileNames) {
        List<String> deduped = new ArrayList<>();
        for (String fn : fileNames) {
            if (isNotBlank(fn) && !deduped.contains(fn.trim())) {
                deduped.add(fn.trim());
            }
        }
        ev.setImageFileName(deduped.isEmpty() ? null : deduped.get(0));
        try {
            ev.setGalleryPhotosJson(deduped.isEmpty() ? null : JSON_MAPPER.writeValueAsString(deduped));
        } catch (Exception ex) {
            ev.setGalleryPhotosJson(null);
        }
    }

    public static List<String> extractPhotoFileNames(Event e) {
        if (e == null) return List.of();
        LinkedHashSet<String> set = new LinkedHashSet<>();
        if (isNotBlank(e.getImageFileName())) {
            set.add(e.getImageFileName().trim());
        }
        if (isNotBlank(e.getGalleryPhotosJson())) {
            try {
                List<String> parsed = JSON_MAPPER.readValue(e.getGalleryPhotosJson(), new TypeReference<List<String>>() {});
                if (parsed != null) {
                    for (String item : parsed) {
                        if (isNotBlank(item)) set.add(item.trim());
                    }
                }
            } catch (Exception ignored) {}
        }
        return new ArrayList<>(set);
    }

    public static List<String> toPhotoUrls(Event e) {
        return extractPhotoFileNames(e).stream()
                .map(fn -> fn.startsWith("/") || fn.startsWith("http") ? fn : "/api/organizer/media/" + fn)
                .toList();
    }

    public static String resolveCoverUrl(Event e) {
        List<String> urls = toPhotoUrls(e);
        return urls.isEmpty() ? null : urls.get(0);
    }

    @Transactional
    public Map<String, Object> uploadEventVideos(UserAccount org, Long eventId, List<MultipartFile> files, String videoUrl) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        List<String> existing = new ArrayList<>(extractVideoEntries(ev));
        int added = 0;
        if (files != null) {
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) continue;
                if (existing.size() >= 8) break;
                String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
                String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
                boolean isVid = ct.startsWith("video/") || orig.matches(".*\\.(mp4|webm|mov|ogg|m4v)$");
                if (!isVid) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only video files (MP4, WebM, MOV, OGG) are allowed.");
                }
                try {
                    existing.add(storeFile(file, ORG_MEDIA_DIR));
                    added++;
                } catch (IOException ex) {
                    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save event video.");
                }
            }
        }
        if (isNotBlank(videoUrl) && existing.size() < 8) {
            existing.add(videoUrl.trim());
            added++;
        }
        if (added == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one video file or provide a valid video URL (max 8 videos per event).");
        }
        syncEventVideos(ev, existing);
        ev.setUpdatedAt(LocalDateTime.now());
        return toEventMap(eventRepository.save(ev));
    }

    @Transactional
    public Map<String, Object> deleteEventVideo(UserAccount org, Long eventId, String targetRaw) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        String trimmed = targetRaw == null ? "" : targetRaw.trim();
        String filePart = trimmed.startsWith("/api/organizer/media/") ? trimmed.substring("/api/organizer/media/".length()) : trimmed;
        List<String> existing = new ArrayList<>(extractVideoEntries(ev));
        boolean removed = existing.removeIf(v -> v.equals(trimmed) || v.equals(filePart));
        if (!removed) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event video not found.");
        }
        syncEventVideos(ev, existing);
        ev.setUpdatedAt(LocalDateTime.now());
        Event saved = eventRepository.save(ev);
        if (!filePart.startsWith("http") && !filePart.startsWith("/")) {
            try {
                Path p = ORG_MEDIA_DIR.resolve(Path.of(filePart).getFileName().toString()).normalize();
                if (p.startsWith(ORG_MEDIA_DIR)) Files.deleteIfExists(p);
            } catch (IOException ignored) {}
        }
        return toEventMap(saved);
    }

    private static void syncEventVideos(Event ev, List<String> entries) {
        List<String> deduped = new ArrayList<>();
        for (String v : entries) {
            if (isNotBlank(v) && !deduped.contains(v.trim())) deduped.add(v.trim());
        }
        try {
            ev.setGalleryVideosJson(deduped.isEmpty() ? null : JSON_MAPPER.writeValueAsString(deduped));
        } catch (Exception ex) {
            ev.setGalleryVideosJson(null);
        }
    }

    public static List<String> extractVideoEntries(Event e) {
        if (e == null || !isNotBlank(e.getGalleryVideosJson())) return List.of();
        try {
            List<String> parsed = JSON_MAPPER.readValue(e.getGalleryVideosJson(), new TypeReference<List<String>>() {});
            if (parsed == null) return List.of();
            return parsed.stream().filter(EventManagementService::isNotBlank).map(String::trim).distinct().toList();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    public static List<String> toVideoUrls(Event e) {
        return extractVideoEntries(e).stream()
                .map(v -> v.startsWith("/") || v.startsWith("http") ? v : "/api/organizer/media/" + v)
                .toList();
    }

    @Transactional
    public Map<String, Object> updateEventStatus(UserAccount org, Long id, String status) {
        return updateEventStatus(org, id, status, null);
    }

    @Transactional
    public Map<String, Object> updateEventStatus(UserAccount org, Long id, String status, String reason) {
        Event ev = eventRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        if ("BLOCKED".equalsIgnoreCase(ev.getStatus()) || "SUSPENDED".equalsIgnoreCase(ev.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This event is currently blocked by Admin and cannot be modified.");
        }
        String st = status == null ? "" : status.trim().toUpperCase();
        if (!Set.of("DRAFT", "PUBLISHED", "ONGOING", "COMPLETED", "CANCELLED").contains(st)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event status.");
        }
        if ("PUBLISHED".equals(st) && !"PUBLISHED".equals(ev.getStatus())) {
            OrganizerPlanLimits limits = getPlanLimits(org);
            long activeCount = eventRepository.countByOrganizerAndStatusIn(org, List.of("PUBLISHED", "ONGOING"));
            if (activeCount >= limits.maxActiveEvents()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Active event limit reached (" + activeCount + "/" + limits.maxActiveEvents() + "). Upgrade your plan.");
            }
        }
        ev.setStatus(st);
        ev.setUpdatedAt(LocalDateTime.now());
        if ("CANCELLED".equals(st)) {
            Map<String, Object> infoMap = new LinkedHashMap<>(extractCustomerUpdateInfo(ev));
            String cancelNote = "EVENT CANCELLED" + (isNotBlank(reason) ? ": " + reason.trim() : " by organizer.");
            String existingExtra = trimOrNull(str(infoMap.get("extraServicesUpdates")));
            infoMap.put("extraServicesUpdates", existingExtra != null ? cancelNote + " | " + existingExtra : cancelNote);
            applyCustomerInfoFromMap(ev, infoMap);
        }
        Event saved = eventRepository.save(ev);
        if ("COMPLETED".equals(st)) {
            profBookingRepository.findByOrganizerOrderByIdDesc(org).stream()
                    .filter(b -> b.getEvent() != null && b.getEvent().getId().equals(saved.getId()))
                    .filter(b -> "ACCEPTED".equalsIgnoreCase(b.getStatus()) || "CONFIRMED".equalsIgnoreCase(b.getStatus()))
                    .forEach(b -> {
                        b.setStatus("COMPLETED");
                        b.setUpdatedAt(LocalDateTime.now());
                        profBookingRepository.save(b);
                        notificationRepository.save(new VendorNotification(
                                b.getProfessional(),
                                "Event Completed (" + saved.getEventName() + ")",
                                "The event '" + saved.getEventName() + "' has been marked Completed. You can now submit your rating & feedback.",
                                "EVENT_COMPLETED",
                                b.getId()
                        ));
                    });
        } else if ("CANCELLED".equals(st)) {
            int notified = broadcastEventCancellation(org, saved, reason);
            Map<String, Object> out = new LinkedHashMap<>(toEventMap(saved));
            out.put("notifiedCount", notified);
            return out;
        }
        return toEventMap(saved);
    }

    private static String formatTimingLabel(LocalDate date, String start, String end) {
        StringBuilder sb = new StringBuilder(date != null ? date.toString() : "TBD");
        if (isNotBlank(start)) sb.append(" ").append(start.trim());
        if (isNotBlank(end)) sb.append("-").append(end.trim());
        return sb.toString();
    }

    private int broadcastEventReschedule(UserAccount org, Event ev, LocalDate oldDate, String oldStart, String oldEnd, String reason) {
        String oldTiming = formatTimingLabel(oldDate, oldStart, oldEnd);
        String newTiming = formatTimingLabel(ev.getEventDate(), ev.getStartTime(), ev.getEndTime());
        String reasonSuffix = isNotBlank(reason) ? " Reason: " + reason.trim() : "";
        String msgBody = "The event '" + ev.getEventName() + "' has been rescheduled from " + oldTiming
                + " to " + newTiming + " by " + org.getFullName() + "." + reasonSuffix;

        // Sync active professional bookings to the new date/time
        for (EventProfessionalBooking b : profBookingRepository.findByOrganizerOrderByIdDesc(org)) {
            if (b.getEvent() == null || !Objects.equals(b.getEvent().getId(), ev.getId())) continue;
            String bSt = b.getStatus() == null ? "" : b.getStatus().trim().toUpperCase();
            if (!"CANCELLED".equals(bSt) && !"REJECTED".equals(bSt) && !"COMPLETED".equals(bSt)) {
                b.setEventDate(ev.getEventDate());
                if (ev.getStartTime() != null) b.setStartTime(ev.getStartTime());
                if (ev.getEndTime() != null) b.setEndTime(ev.getEndTime());
                b.setUpdatedAt(LocalDateTime.now());
                profBookingRepository.save(b);
            }
        }
        return notifyEventStakeholders(org, ev, "Event Rescheduled: " + ev.getEventName(), msgBody, "EVENT_RESCHEDULED", false);
    }

    private int broadcastEventCancellation(UserAccount org, Event ev, String reason) {
        String reasonSuffix = isNotBlank(reason) ? " Reason: " + reason.trim() : "";
        String msgBody = "The event '" + ev.getEventName() + "' scheduled on " + ev.getEventDate()
                + " has been cancelled by " + org.getFullName() + "." + reasonSuffix;
        return notifyEventStakeholders(org, ev, "Event Cancelled: " + ev.getEventName(), msgBody, "EVENT_CANCELLED", true);
    }

    private int notifyEventStakeholders(UserAccount org, Event ev, String title, String msgBody, String notifType, boolean cancelBookings) {
        int count = 0;
        Set<Long> notifiedUserIds = new HashSet<>();

        // 1. Professionals
        for (EventProfessionalBooking b : profBookingRepository.findByOrganizerOrderByIdDesc(org)) {
            if (b.getEvent() == null || !Objects.equals(b.getEvent().getId(), ev.getId())) continue;
            if (cancelBookings) {
                String bSt = b.getStatus() == null ? "" : b.getStatus().trim().toUpperCase();
                if (!"CANCELLED".equals(bSt) && !"REJECTED".equals(bSt) && !"COMPLETED".equals(bSt)) {
                    b.setStatus("CANCELLED");
                    b.setUpdatedAt(LocalDateTime.now());
                    profBookingRepository.save(b);
                    if (availabilitySyncService != null && b.getProfessional() != null) {
                        availabilitySyncService.syncForUser(b.getProfessional());
                    }
                }
            }
            if (b.getProfessional() != null && notifiedUserIds.add(b.getProfessional().getId())) {
                notificationRepository.save(new VendorNotification(b.getProfessional(), title, msgBody, notifType, ev.getId()));
                count++;
            }
        }

        // 2. Venue vendors
        for (VenueBooking vb : venueBookingRepository.findByEventIdOrderByIdDesc(ev.getId())) {
            if (cancelBookings) {
                String vSt = vb.getStatus() == null ? "" : vb.getStatus().trim().toUpperCase();
                if (!"CANCELLED".equals(vSt) && !"REJECTED".equals(vSt) && !"COMPLETED".equals(vSt)) {
                    vb.setStatus("CANCELLED");
                    vb.setUpdatedAt(LocalDateTime.now());
                    venueBookingRepository.save(vb);
                }
            }
            if (vb.getVendor() != null && notifiedUserIds.add(vb.getVendor().getId())) {
                notificationRepository.save(new VendorNotification(vb.getVendor(), title, msgBody, notifType, ev.getId()));
                count++;
            }
        }

        // 3. Service vendors
        if (categoryVendorBookingRepository != null) {
            for (CategoryVendorBooking cb : categoryVendorBookingRepository.findByOrganizerOrderByIdDesc(org)) {
                if (!Objects.equals(cb.getEventId(), ev.getId())) continue;
                if (cancelBookings) {
                    String cSt = cb.getStatus() == null ? "" : cb.getStatus().trim().toUpperCase();
                    if (!"CANCELLED".equals(cSt) && !"REJECTED".equals(cSt) && !"COMPLETED".equals(cSt)) {
                        cb.setStatus("CANCELLED");
                        cb.setUpdatedAt(LocalDateTime.now());
                        categoryVendorBookingRepository.save(cb);
                    }
                }
                if (cb.getVendor() != null && notifiedUserIds.add(cb.getVendor().getId())) {
                    notificationRepository.save(new VendorNotification(cb.getVendor(), title, msgBody, notifType, ev.getId()));
                    count++;
                }
            }
        }

        // 4. Audience pass holders (Users Dashboard)
        if (audienceBookingRepository != null) {
            for (UserAudienceBooking ab : audienceBookingRepository.findByBookingTypeIgnoreCaseAndTargetId("EVENT_PASS", ev.getId())) {
                if (cancelBookings && !"CANCELLED".equalsIgnoreCase(ab.getStatus())) {
                    ab.setStatus("CANCELLED");
                    audienceBookingRepository.save(ab);
                }
                if (ab.getUserAccount() != null && notifiedUserIds.add(ab.getUserAccount().getId())) {
                    notificationRepository.save(new VendorNotification(ab.getUserAccount(), title, msgBody, notifType, ev.getId()));
                    count++;
                }
            }
        }
        return count;
    }

    @Transactional
    public Map<String, Object> publishEventPasses(UserAccount org, Long id, Map<String, Object> body) {
        Event ev = eventRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        if ("BLOCKED".equalsIgnoreCase(ev.getStatus()) || "SUSPENDED".equalsIgnoreCase(ev.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This event is currently blocked by Admin and cannot be modified.");
        }
        if ("CANCELLED".equalsIgnoreCase(ev.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cancelled events cannot publish passes.");
        }
        boolean publish = body.get("published") == null || Boolean.parseBoolean(String.valueOf(body.get("published")));
        if (body.get("passPrice") != null && !String.valueOf(body.get("passPrice")).isBlank()) {
            BigDecimal price = new BigDecimal(String.valueOf(body.get("passPrice")));
            if (price.compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pass price cannot be negative.");
            }
            ev.setPassPrice(price);
        }
        if (body.get("totalQuantity") != null && !String.valueOf(body.get("totalQuantity")).isBlank()) {
            int qty = Integer.parseInt(String.valueOf(body.get("totalQuantity")));
            ev.setPassTotalQuantity(Math.max(1, qty));
        }
        if (publish && ("COMPLETED".equalsIgnoreCase(ev.getStatus()) || "CANCELLED".equalsIgnoreCase(ev.getStatus())
                || "BLOCKED".equalsIgnoreCase(ev.getStatus()) || "SUSPENDED".equalsIgnoreCase(ev.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot publish passes for a completed, cancelled, or blocked event.");
        }
        Object rawGps = body.get("mapLink") != null ? body.get("mapLink") : body.get("gpsLocation");
        if (rawGps != null && !String.valueOf(rawGps).isBlank()) {
            ev.setMapLink(normalizeGpsMapUrl(String.valueOf(rawGps)));
        }
        ev.setPassesPublished(publish);
        if (publish && "DRAFT".equalsIgnoreCase(ev.getStatus())) {
            OrganizerPlanLimits limits = getPlanLimits(org);
            long activeCount = eventRepository.countByOrganizerAndStatusIn(org, List.of("PUBLISHED", "ONGOING"));
            if (activeCount >= limits.maxActiveEvents()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Active event limit reached (" + activeCount + "/" + limits.maxActiveEvents() + "). Upgrade your plan.");
            }
            ev.setStatus("PUBLISHED");
        }
        ev.setUpdatedAt(LocalDateTime.now());
        return toEventMap(eventRepository.save(ev));
    }

    public static String normalizeGpsMapUrl(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        String result;
        if (trimmed.matches("^(?i)https?://.+")) {
            result = trimmed;
        } else if (trimmed.matches("^(?i)(www\\.|maps\\.|goo\\.gl/|maps\\.app\\.goo\\.gl/).+")) {
            result = "https://" + trimmed;
        } else if (trimmed.matches("^-?\\d+(?:\\.\\d+)?\\s*,\\s*-?\\d+(?:\\.\\d+)?$")) {
            result = "https://www.google.com/maps?q=" + trimmed.replaceAll("\\s+", "");
        } else {
            result = "https://www.google.com/maps/search/?api=1&query="
                    + java.net.URLEncoder.encode(trimmed, java.nio.charset.StandardCharsets.UTF_8);
        }
        return result.length() <= 500 ? result : result.substring(0, 500);
    }

    @Transactional
    public void deleteDraftEvent(UserAccount org, Long id) {
        Event ev = eventRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        if ("BLOCKED".equalsIgnoreCase(ev.getStatus()) || "SUSPENDED".equalsIgnoreCase(ev.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This event is currently blocked by Admin and cannot be modified.");
        }
        List<UserAccount> affectedPros = profBookingRepository.findByEventOrderByIdDesc(ev).stream()
                .map(EventProfessionalBooking::getProfessional)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        entityManager.createQuery("DELETE FROM EventOpportunityApplication a WHERE a.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        entityManager.createQuery("DELETE FROM EventOpportunity o WHERE o.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        entityManager.createQuery("DELETE FROM EventPaymentRecord p WHERE p.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        entityManager.createQuery("DELETE FROM EventProfessionalBooking b WHERE b.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        entityManager.createQuery("DELETE FROM EventExpense e WHERE e.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        entityManager.createQuery("DELETE FROM EventScheduleItem s WHERE s.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        entityManager.createQuery("DELETE FROM EventTeamMember t WHERE t.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        entityManager.createQuery("DELETE FROM ProfessionalShortlist s WHERE s.event = :ev")
                .setParameter("ev", ev).executeUpdate();
        eventRepository.delete(ev);
        entityManager.flush();
        if (availabilitySyncService != null) {
            affectedPros.forEach(availabilitySyncService::syncForUser);
        }
    }

    // ==================== PROFESSIONALS SEARCH, SHORTLIST & BOOKINGS ====================

    @Transactional
    public List<Map<String, Object>> searchProfessionals(String category, String city, String query) {
        LocalDate from = LocalDate.now();
        LocalDate to = from.plusMonths(3);
        return userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR, UserRole.INFLUENCER)).stream()
                .filter(u -> u.getVerificationStatus() == VerificationStatus.APPROVED && !u.isSuspended())
                .filter(u -> !isNotBlank(category) || (u.getProfessionalCategory() != null && u.getProfessionalCategory().equalsIgnoreCase(category.trim())))
                .filter(u -> !isNotBlank(city) || (u.getCity() != null && u.getCity().toLowerCase().contains(city.trim().toLowerCase())))
                .filter(u -> !isNotBlank(query) || matchesProfQuery(u, query.trim().toLowerCase()))
                .map(u -> {
                    List<BookingReview> revs = reviewRepository.findByTargetTypeAndTargetIdOrderByIdDesc("PROFESSIONAL", u.getId());
                    double avgRating = revs.isEmpty() ? 0.0 : revs.stream().mapToInt(BookingReview::getRating).average().orElse(0.0);
                    List<Map<String, Object>> availDates = availabilitySyncService != null
                            ? availabilitySyncService.syncAndListForRange(u, from, to)
                            : List.of();
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.getId());
                    m.put("fullName", u.getFullName());
                    m.put("category", u.getProfessionalCategory() != null ? u.getProfessionalCategory() : "Entertainment Professional");
                    m.put("city", u.getCity() != null ? u.getCity() : "India");
                    m.put("bio", u.getPortfolioOrBio() != null ? u.getPortfolioOrBio() : "");
                    m.put("phone", u.getPhone());
                    m.put("rating", Math.round(avgRating * 10.0) / 10.0);
                    m.put("reviewsCount", revs.size());
                    m.put("availabilityLabel", u.getAvailabilityLabel() != null ? u.getAvailabilityLabel() : "");
                    m.put("availabilityDates", availDates);
                    return m;
                }).toList();
    }

    public List<Map<String, Object>> listShortlist(UserAccount org, Long eventId) {
        List<ProfessionalShortlist> list = eventId != null
                ? shortlistRepository.findByOrganizerAndEventOrderByIdDesc(org, eventRepository.findByIdAndOrganizer(eventId, org).orElse(null))
                : shortlistRepository.findByOrganizerOrderByIdDesc(org);
        return list.stream().map(this::toShortlistMap).toList();
    }

    @Transactional
    public Map<String, Object> addToShortlist(UserAccount org, Map<String, Object> body) {
        Long profId = toLong(body.get("professionalId"));
        Long eventId = toLong(body.get("eventId"));
        UserAccount prof = userAccountRepository.findById(profId)
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional not found."));
        Event ev = eventId != null ? eventRepository.findByIdAndOrganizer(eventId, org).orElse(null) : null;
        if (ev != null && shortlistRepository.existsByOrganizerAndEventAndProfessional(org, ev, prof)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Professional already shortlisted for this event.");
        }
        ProfessionalShortlist s = new ProfessionalShortlist();
        s.setOrganizer(org);
        s.setEvent(ev);
        s.setProfessional(prof);
        s.setQuotedCharge(toDecimal(body.get("quotedCharge"), BigDecimal.ZERO));
        s.setNotes(trimOrNull(str(body.get("notes"))));
        s.setPreferred(toBool(body.get("preferred"), false));
        s.setCreatedAt(LocalDateTime.now());
        return toShortlistMap(shortlistRepository.save(s));
    }

    @Transactional
    public void removeShortlist(UserAccount org, Long id) {
        ProfessionalShortlist s = shortlistRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shortlist entry not found."));
        shortlistRepository.delete(s);
    }

    public List<Map<String, Object>> listProfBookings(UserAccount org) {
        Map<String, EventPaymentRecord> paymentByRef = paymentRepository.findByOrganizerOrderByIdDesc(org).stream()
                .filter(p -> p.getBookingReference() != null)
                .collect(java.util.stream.Collectors.toMap(p -> p.getBookingReference().toUpperCase(), p -> p, (a, b) -> a));
        Map<Long, PlatformContract> contractByBookingId = new LinkedHashMap<>();
        if (platformContractRepository != null && org != null) {
            platformContractRepository.findByPartyId(org.getId()).stream()
                    .filter(c -> c.getRelatedRecordId() != null
                            && c.getRelatedModule() != null
                            && c.getRelatedModule().trim().toUpperCase(java.util.Locale.ROOT).startsWith("EVENT"))
                    .forEach(c -> contractByBookingId.putIfAbsent(c.getRelatedRecordId(), c));
        }
        return profBookingRepository.findByOrganizerOrderByIdDesc(org).stream().map(b -> {
            Map<String, Object> m = toProfBookingMap(b);
            EventPaymentRecord pay = b.getBookingCode() != null ? paymentByRef.get(b.getBookingCode().toUpperCase()) : null;
            if (pay != null) {
                m.put("paymentStatus", pay.getPaymentStatus());
                m.put("contractStatus", pay.getContractStatus());
                m.put("paidAmount", pay.getPaidAmount());
                m.put("remainingBalance", pay.getRemainingBalance());
                m.put("paymentMode", pay.getPaymentMode());
            }
            PlatformContract ct = contractByBookingId.get(b.getId());
            if (ct != null) {
                String cStatus = ct.getContractStatus() != null ? ct.getContractStatus().trim().toUpperCase(java.util.Locale.ROOT) : "SENT";
                boolean signed = "SIGNED".equals(cStatus) || "ACCEPTED".equals(cStatus) || "ACTIVE".equals(cStatus) || "COMPLETED".equals(cStatus);
                m.put("platformContractId", ct.getId());
                m.put("platformContractCode", ct.getContractNumber());
                m.put("platformContractStatus", cStatus);
                m.put("platformContractSigned", signed);
                m.putIfAbsent("contractStatus", cStatus);
            } else {
                m.put("platformContractSigned", false);
            }
            return m;
        }).toList();
    }

    @Transactional
    public List<Map<String, Object>> checkProfessionalAvailabilityRange(UserAccount org, Long professionalId, LocalDate start, LocalDate end) {
        UserAccount prof = userAccountRepository.findById(professionalId)
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional not found."));
        LocalDate from = start != null ? start : LocalDate.now().withDayOfMonth(1);
        LocalDate to = end != null ? end : from.plusMonths(2);
        if (availabilitySyncService != null) {
            return availabilitySyncService.syncAndListForRange(prof, from, to);
        }
        return List.of();
    }

    @Transactional
    public Map<String, Object> checkProfessionalAvailability(UserAccount org, Long professionalId, String dateStr) {
        UserAccount prof = userAccountRepository.findById(professionalId)
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional not found."));
        LocalDate targetDate = parseDate(dateStr);
        if (targetDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid date (YYYY-MM-DD) is required.");
        }
        if (availabilitySyncService != null) {
            return availabilitySyncService.checkAvailabilityOnDate(prof, targetDate);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("professionalId", prof.getId());
        out.put("professionalName", prof.getFullName());
        out.put("date", targetDate.toString());

        if (professionalAvailabilityRepository != null) {
            var opt = professionalAvailabilityRepository.findByUserAndAvailableDate(prof, targetDate);
            if (opt.isPresent()) {
                ProfessionalAvailability pa = opt.get();
                String st = pa.getStatus() != null ? pa.getStatus().trim().toUpperCase(java.util.Locale.ROOT) : "AVAILABLE";
                if (!"AVAILABLE".equals(st)) {
                    String notePart = pa.getNote() != null && !pa.getNote().isBlank() ? " (" + pa.getNote().trim() + ")" : "";
                    out.put("available", false);
                    out.put("status", st);
                    out.put("reason", prof.getFullName() + " marked " + targetDate + " as " + st + notePart + ".");
                    return out;
                }
            }
        }

        List<EventProfessionalBooking> bookings = profBookingRepository.findByProfessionalOrderByIdDesc(prof);
        for (EventProfessionalBooking existing : bookings) {
            if (existing.getEventDate() != null && existing.getEventDate().equals(targetDate)) {
                String st = existing.getStatus() != null ? existing.getStatus().trim().toUpperCase(java.util.Locale.ROOT) : "";
                if ("ACCEPTED".equals(st) || "CONFIRMED".equals(st)) {
                    String evTitle = existing.getEvent() != null ? existing.getEvent().getEventName() : "another event";
                    out.put("available", false);
                    out.put("status", "BOOKED");
                    out.put("reason", prof.getFullName() + " is already booked on " + targetDate + " for \"" + evTitle + "\".");
                    return out;
                }
            }
        }

        out.put("available", true);
        out.put("status", "AVAILABLE");
        out.put("reason", prof.getFullName() + " is available on " + targetDate + ".");
        return out;
    }

    @Transactional
    public Map<String, Object> createProfBooking(UserAccount org, Map<String, Object> body) {
        Long eventId = toLong(body.get("eventId"));
        Long profId = toLong(body.get("professionalId"));
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        UserAccount prof = userAccountRepository.findById(profId)
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional not found."));

        if (profBookingRepository.existsByEventAndProfessionalAndStatusNotIn(ev, prof, List.of("CANCELLED", "REJECTED", "COMPLETED"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An active booking request already exists for this professional and event.");
        }

        LocalDate d = parseDate(body.get("eventDate"));
        LocalDate effectiveDate = d != null ? d : ev.getEventDate();
        if (effectiveDate != null) {
            Map<String, Object> avail = checkProfessionalAvailability(org, prof.getId(), effectiveDate.toString());
            if (!Boolean.TRUE.equals(avail.get("available"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, String.valueOf(avail.getOrDefault("reason", "Professional is not available on " + effectiveDate + ".")));
            }
        }

        EventProfessionalBooking b = new EventProfessionalBooking();
        b.setBookingCode("PBK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        b.setOrganizer(org);
        b.setEvent(ev);
        b.setProfessional(prof);
        b.setRequiredCategory(strOrDefault(body.get("requiredCategory"), prof.getProfessionalCategory() != null ? prof.getProfessionalCategory() : "Professional"));
        b.setEventDate(effectiveDate);
        b.setStartTime(strOrDefault(body.get("startTime"), ev.getStartTime()));
        b.setEndTime(strOrDefault(body.get("endTime"), ev.getEndTime()));
        b.setEventLocation(strOrDefault(body.get("eventLocation"), ev.getCity()));
        b.setOfferedFee(toDecimal(body.get("offeredFee"), BigDecimal.ZERO));
        b.setRequirements(trimOrNull(str(body.get("requirements"))));
        b.setMessage(trimOrNull(str(body.get("message"))));
        b.setStatus("PENDING");
        b.setCreatedAt(LocalDateTime.now());
        b.setUpdatedAt(LocalDateTime.now());
        b.setHistoryLog(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + " - Requested by " + org.getFullName());

        EventProfessionalBooking saved = profBookingRepository.save(b);
        notificationRepository.save(new VendorNotification(
                prof,
                "New Event Booking Request (" + saved.getBookingCode() + ")",
                org.getFullName() + " invited you for " + ev.getEventName() + " on " + saved.getEventDate(),
                "PROF_BOOKING_NEW",
                saved.getId()
        ));
        return toProfBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> updateProfBookingStatus(UserAccount org, Long id, Map<String, Object> body) {
        EventProfessionalBooking b = profBookingRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        String status = strOrDefault(body.get("status"), "").toUpperCase();
        if (!Set.of("PENDING", "ACCEPTED", "REJECTED", "COUNTEROFFER", "RESCHEDULE_REQUESTED", "CANCELLATION_REQUESTED", "CONFIRMED", "CANCELLED", "COMPLETED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid booking status.");
        }
        if (body.containsKey("counterOfferFee") && body.get("counterOfferFee") != null) {
            b.setCounterOfferFee(toDecimal(body.get("counterOfferFee"), b.getOfferedFee()));
        }
        b.setStatus(status);
        b.setUpdatedAt(LocalDateTime.now());
        String note = trimOrNull(str(body.get("note")));
        String entry = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + " - " + status + (note != null ? " (" + note + ")" : "");
        b.setHistoryLog(b.getHistoryLog() == null ? entry : b.getHistoryLog() + "\n" + entry);
        EventProfessionalBooking saved = profBookingRepository.save(b);

        if ("CONFIRMED".equals(status)) {
            createPaymentRecordIfMissing(org, saved.getEvent(), saved.getBookingCode(), saved.getProfessional().getFullName(), "PROFESSIONAL",
                    saved.getCounterOfferFee() != null ? saved.getCounterOfferFee() : saved.getOfferedFee(), BigDecimal.ZERO);
        }
        if (availabilitySyncService != null && saved.getProfessional() != null) {
            availabilitySyncService.syncForUser(saved.getProfessional());
        }
        return toProfBookingMap(saved);
    }

    // ==================== TEAM BUILDER, BUDGET, SCHEDULE ====================

    public List<Map<String, Object>> listEventTeam(UserAccount org, Long eventId) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        return teamRepository.findByEventAndOrganizerOrderByIdDesc(ev, org).stream().map(this::toEventTeamMap).toList();
    }

    @Transactional
    public Map<String, Object> addEventTeamMember(UserAccount org, Long eventId, Map<String, Object> body) {
        OrganizerPlanLimits limits = getPlanLimits(org);
        if (!limits.allowTeamBuilder()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Event Team Builder requires Premium (₹799) or Pro (₹1,999) plan.");
        }
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        EventTeamMember m = new EventTeamMember();
        m.setOrganizer(org);
        m.setEvent(ev);
        m.setMemberType(strOrDefault(body.get("memberType"), "PROFESSIONAL").toUpperCase());
        m.setReferenceId(toLong(body.get("referenceId")));
        m.setMemberName(strOrDefault(body.get("memberName"), "Team Member"));
        m.setAssignedRole(strOrDefault(body.get("assignedRole"), "Anchor"));
        m.setCharges(toDecimal(body.get("charges"), BigDecimal.ZERO));
        m.setBookingStatus(strOrDefault(body.get("bookingStatus"), "PLANNED"));
        m.setCreatedAt(LocalDateTime.now());
        return toEventTeamMap(teamRepository.save(m));
    }

    @Transactional
    public void removeEventTeamMember(UserAccount org, Long id) {
        EventTeamMember m = teamRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        teamRepository.delete(m);
    }

    public Map<String, Object> getBudgetPlanner(UserAccount org, Long eventId) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        List<EventExpense> expenses = expenseRepository.findByEventAndOrganizerOrderByIdDesc(ev, org);
        BigDecimal totalEst = expenses.stream().map(EventExpense::getEstimatedAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalActual = expenses.stream().map(EventExpense::getActualAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = ev.getBudget().subtract(totalActual);
        return Map.of(
                "eventBudget", ev.getBudget(),
                "totalEstimated", totalEst,
                "totalActual", totalActual,
                "remainingBudget", remaining,
                "expenses", expenses.stream().map(this::toExpenseMap).toList()
        );
    }

    @Transactional
    public Map<String, Object> saveExpense(UserAccount org, Long eventId, Long expenseId, Map<String, Object> body) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        EventExpense ex = expenseId != null
                ? expenseRepository.findByIdAndOrganizer(expenseId, org).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found."))
                : new EventExpense();
        ex.setOrganizer(org);
        ex.setEvent(ev);
        ex.setCategory(strOrDefault(body.get("category"), "Other Expenses"));
        ex.setTitle(strOrDefault(body.get("title"), ex.getCategory()));
        ex.setEstimatedAmount(toDecimal(body.get("estimatedAmount"), BigDecimal.ZERO));
        ex.setActualAmount(toDecimal(body.get("actualAmount"), BigDecimal.ZERO));
        ex.setNotes(trimOrNull(str(body.get("notes"))));
        if (ex.getCreatedAt() == null) ex.setCreatedAt(LocalDateTime.now());
        return toExpenseMap(expenseRepository.save(ex));
    }

    @Transactional
    public void deleteExpense(UserAccount org, Long id) {
        EventExpense ex = expenseRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found."));
        expenseRepository.delete(ex);
    }

    public List<Map<String, Object>> listSchedule(UserAccount org, Long eventId) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        return scheduleRepository.findByEventAndOrganizerOrderByScheduleDateAscSortOrderAscStartTimeAsc(ev, org)
                .stream().map(this::toScheduleMap).toList();
    }

    @Transactional
    public Map<String, Object> saveScheduleItem(UserAccount org, Long eventId, Long itemId, Map<String, Object> body) {
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        String title = str(body.get("title"));
        LocalDate date = parseDate(body.get("scheduleDate"));
        if (date == null) date = ev.getEventDate();
        String start = strOrDefault(body.get("startTime"), "09:00");
        String end = strOrDefault(body.get("endTime"), "10:00");
        if (!isNotBlank(title)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Schedule title is required.");
        if (end.compareTo(start) <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after Start time.");

        Long profId = toLong(body.get("assignedProfessionalId"));
        if (profId != null) {
            List<EventScheduleItem> existing = scheduleRepository.findByAssignedProfessionalIdAndScheduleDate(profId, date);
            for (EventScheduleItem s : existing) {
                if ((itemId == null || !s.getId().equals(itemId)) && timesOverlap(start, end, s.getStartTime(), s.getEndTime())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Schedule conflict: assigned professional already has a slot (" + s.getStartTime() + "-" + s.getEndTime() + ").");
                }
            }
        }

        EventScheduleItem item = itemId != null
                ? scheduleRepository.findByIdAndOrganizer(itemId, org).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schedule item not found."))
                : new EventScheduleItem();
        item.setOrganizer(org);
        item.setEvent(ev);
        item.setTitle(title.trim());
        item.setScheduleDate(date);
        item.setStartTime(start);
        item.setEndTime(end);
        item.setAssignedProfessionalId(profId);
        item.setAssignedProfessionalName(trimOrNull(str(body.get("assignedProfessionalName"))));
        item.setDescription(trimOrNull(str(body.get("description"))));
        item.setStatus(strOrDefault(body.get("status"), "PLANNED"));
        item.setSortOrder(toInt(body.get("sortOrder"), 0));
        if (item.getCreatedAt() == null) item.setCreatedAt(LocalDateTime.now());
        return toScheduleMap(scheduleRepository.save(item));
    }

    @Transactional
    public void deleteScheduleItem(UserAccount org, Long id) {
        EventScheduleItem item = scheduleRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schedule item not found."));
        scheduleRepository.delete(item);
    }

    // ==================== REVIEWS, PAYMENTS, REPORTS, TEAM ====================

    @Transactional
    public Map<String, Object> submitReview(UserAccount org, Map<String, Object> body) {
        String targetType = strOrDefault(body.get("targetType"), "VENUE").toUpperCase();
        Long targetId = toLong(body.get("targetId"));
        Long bookingId = toLong(body.get("bookingId"));
        Integer rating = toInt(body.get("rating"), 5);
        String title = str(body.get("title"));

        if (targetId == null || bookingId == null || !isNotBlank(title)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target, Booking ID, and Review Title are required.");
        }
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }
        if (reviewRepository.existsByReviewerAndTargetTypeAndBookingId(org, targetType, bookingId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this completed booking.");
        }

        if ("VENUE".equals(targetType)) {
            VenueBooking vb = venueBookingRepository.findById(bookingId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
            if (vb.getRequester() == null || !vb.getRequester().getId().equals(org.getId()) || !"COMPLETED".equals(vb.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can only review COMPLETED venue bookings.");
            }
        } else {
            EventProfessionalBooking pb = profBookingRepository.findByIdAndOrganizer(bookingId, org)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional booking not found."));
            if (!"COMPLETED".equals(pb.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can only review COMPLETED professional bookings.");
            }
        }

        BookingReview r = new BookingReview();
        r.setReviewer(org);
        r.setTargetType(targetType);
        r.setTargetId(targetId);
        r.setBookingId(bookingId);
        r.setRating(rating);
        r.setTitle(title.trim());
        r.setDescription(trimOrNull(str(body.get("description"))));
        r.setCreatedAt(LocalDateTime.now());
        return toReviewMap(reviewRepository.save(r));
    }

    public List<Map<String, Object>> listMyReviews(UserAccount org) {
        return reviewRepository.findByReviewerOrderByIdDesc(org).stream().map(this::toReviewMap).toList();
    }

    public List<Map<String, Object>> listPayments(UserAccount org) {
        return paymentRepository.findByOrganizerOrderByIdDesc(org).stream().map(this::toPaymentMap).toList();
    }

    @Transactional
    public Map<String, Object> recordPayment(UserAccount org, Map<String, Object> body) {
        Long id = toLong(body.get("id"));
        EventPaymentRecord rec = null;
        if (id != null) {
            rec = paymentRepository.findByIdAndOrganizer(id, org)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        } else {
            String reqRef = trimOrNull(str(body.get("bookingReference")));
            if (reqRef != null) {
                rec = paymentRepository.findFirstByBookingReferenceIgnoreCaseOrderByIdDesc(reqRef)
                        .filter(r -> r.getOrganizer() != null && Objects.equals(r.getOrganizer().getId(), org.getId()))
                        .orElse(null);
                if (rec != null) {
                    id = rec.getId();
                }
            }
            if (rec == null) {
                rec = new EventPaymentRecord();
            }
        }

        Long eventId = toLong(body.get("eventId"));
        if (eventId != null) {
            eventRepository.findByIdAndOrganizer(eventId, org).ifPresent(rec::setEvent);
        }
        rec.setOrganizer(org);
        if (rec.getBookingReference() == null) {
            rec.setBookingReference(strOrDefault(body.get("bookingReference"), "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()));
        }
        if (body.containsKey("payeeName")) rec.setPayeeName(strOrDefault(body.get("payeeName"), "Vendor / Professional"));
        if (body.containsKey("payeeType")) rec.setPayeeType(strOrDefault(body.get("payeeType"), "VENUE"));

        BigDecimal bookingAmt = toDecimal(body.get("bookingAmount"), rec.getBookingAmount());
        BigDecimal advAmt = toDecimal(body.get("advanceAmount"), rec.getAdvanceAmount());
        BigDecimal incomingPaid = toDecimal(body.get("paidAmount"), rec.getPaidAmount());
        boolean isRazorpay = Boolean.TRUE.equals(body.get("isRazorpay"))
                || "RAZORPAY".equalsIgnoreCase(str(body.get("paymentMode")));
        if (id != null && rec.getBookingAmount() != null && rec.getBookingAmount().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal existingPaid = rec.getPaidAmount() != null ? rec.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal existingRem = rec.getRemainingBalance() != null
                    ? rec.getRemainingBalance()
                    : rec.getBookingAmount().subtract(existingPaid).max(BigDecimal.ZERO);
            if (existingRem.compareTo(BigDecimal.ZERO) <= 0 && incomingPaid.compareTo(BigDecimal.ZERO) > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Payment is already completed for the full contracted/booking amount (₹" + rec.getBookingAmount() + ").");
            }
        }
        BigDecimal paidAmt;
        if (id != null && isRazorpay && rec.getPaidAmount() != null) {
            paidAmt = rec.getPaidAmount().add(incomingPaid);
            if (bookingAmt.compareTo(BigDecimal.ZERO) > 0 && paidAmt.compareTo(bookingAmt) > 0) {
                BigDecimal remAllowed = bookingAmt.subtract(rec.getPaidAmount()).max(BigDecimal.ZERO);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Payment amount (₹" + incomingPaid + ") exceeds the remaining contract/booking balance (₹" + remAllowed + ").");
            }
        } else {
            paidAmt = incomingPaid;
            if (bookingAmt.compareTo(BigDecimal.ZERO) > 0 && paidAmt.compareTo(bookingAmt) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Payment amount (₹" + paidAmt + ") exceeds the contracted/booking amount (₹" + bookingAmt + ").");
            }
        }
        BigDecimal rem = bookingAmt.subtract(paidAmt).max(BigDecimal.ZERO);

        rec.setBookingAmount(bookingAmt);
        rec.setAdvanceAmount(advAmt);
        rec.setPaidAmount(paidAmt);
        rec.setRemainingBalance(rem);
        String reqPayType = strOrDefault(body.get("paymentType"), "").trim().toUpperCase(java.util.Locale.ROOT);
        if ("ADVANCE".equals(reqPayType) && paidAmt.compareTo(BigDecimal.ZERO) > 0) {
            if (advAmt.compareTo(BigDecimal.ZERO) == 0) {
                rec.setAdvanceAmount(paidAmt);
            }
        }
        String pStatus = "ADVANCE".equals(reqPayType) && paidAmt.compareTo(BigDecimal.ZERO) > 0
                ? "ADVANCE_PAID"
                : (rem.compareTo(BigDecimal.ZERO) == 0 && bookingAmt.compareTo(BigDecimal.ZERO) > 0
                    ? "PAID"
                    : (paidAmt.compareTo(BigDecimal.ZERO) > 0 ? "PARTIALLY_PAID" : "PENDING"));
        if (body.containsKey("paymentStatus") && (!isRazorpay || (rem.compareTo(BigDecimal.ZERO) == 0 && !"ADVANCE".equals(reqPayType)))) {
            pStatus = strOrDefault(body.get("paymentStatus"), pStatus).toUpperCase();
        }
        rec.setPaymentStatus(pStatus);
        rec.setContractStatus(strOrDefault(body.get("contractStatus"), rec.getContractStatus() != null ? rec.getContractStatus() : "SIGNED"));
        rec.setPaymentMode(strOrDefault(body.get("paymentMode"), rec.getPaymentMode() != null ? rec.getPaymentMode() : "MANUAL_RECORD").toUpperCase());
        String notes = trimOrNull(str(body.get("notes")));
        if (notes != null && notes.length() > 490) notes = notes.substring(0, 490);
        if (notes != null) rec.setNotes(notes);
        if (rec.getCreatedAt() == null) rec.setCreatedAt(LocalDateTime.now());
        rec.setUpdatedAt(LocalDateTime.now());
        EventPaymentRecord saved = paymentRepository.save(rec);

        syncLinkedBookingsAfterPayment(org, saved);
        return toPaymentMap(saved);
    }

    private void syncLinkedBookingsAfterPayment(UserAccount org, EventPaymentRecord saved) {
        String ref = saved.getBookingReference();
        if (ref == null || ref.isBlank()) return;
        String status = saved.getPaymentStatus() != null ? saved.getPaymentStatus().toUpperCase() : "PAID";
        try {
            List<EventProfessionalBooking> orgBookings = profBookingRepository.findByOrganizerOrderByIdDesc(org);
            EventProfessionalBooking matchedBooking = orgBookings.stream()
                    .filter(b -> ref.equalsIgnoreCase(b.getBookingCode()))
                    .findFirst()
                    .orElseGet(() -> {
                        if (!"PROFESSIONAL".equalsIgnoreCase(saved.getPayeeType()) || saved.getPayeeName() == null || saved.getPayeeName().isBlank()) {
                            return null;
                        }
                        String targetName = saved.getPayeeName().trim();
                        return orgBookings.stream()
                                .filter(b -> b.getProfessional() != null)
                                .filter(b -> saved.getEvent() == null || b.getEvent() == null || Objects.equals(saved.getEvent().getId(), b.getEvent().getId()))
                                .filter(b -> targetName.equalsIgnoreCase(String.valueOf(b.getProfessional().getFullName()).trim()))
                                .findFirst()
                                .orElse(null);
                    });
            if (matchedBooking != null) {
                EventProfessionalBooking b = matchedBooking;
                        if (platformPaymentRecordRepository != null && b.getProfessional() != null) {
                            List<PlatformPaymentRecord> existingList = platformPaymentRecordRepository
                                    .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("EVENT_MANAGEMENT", b.getId());
                            if (existingList.isEmpty()) {
                                existingList = platformPaymentRecordRepository
                                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("EVENT_BOOKING", b.getId());
                            }
                            PlatformPaymentRecord pr = existingList.isEmpty() ? new PlatformPaymentRecord() : existingList.get(0);
                            if (pr.getTransactionReference() == null || pr.getTransactionReference().isBlank()) {
                                pr.setTransactionReference("PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
                            }
                            if (pr.getRelatedModule() == null || pr.getRelatedModule().isBlank()) {
                                pr.setRelatedModule("EVENT_MANAGEMENT");
                            }
                            pr.setRelatedRecordId(b.getId());
                            pr.setPayer(org);
                            pr.setReceiver(b.getProfessional());
                            BigDecimal totalAmt = saved.getBookingAmount() != null ? saved.getBookingAmount() : BigDecimal.ZERO;
                            BigDecimal advAmt = saved.getAdvanceAmount() != null ? saved.getAdvanceAmount() : BigDecimal.ZERO;
                            BigDecimal paidAmt = saved.getPaidAmount() != null ? saved.getPaidAmount() : BigDecimal.ZERO;
                            BigDecimal pendAmt = saved.getRemainingBalance() != null
                                    ? saved.getRemainingBalance()
                                    : totalAmt.subtract(paidAmt).max(BigDecimal.ZERO);
                            pr.setTotalAmount(totalAmt);
                            pr.setAdvanceAmount(advAmt);
                            pr.setPaidAmount(paidAmt);
                            pr.setPendingAmount(pendAmt);
                            pr.setPaymentStatus(status);
                            if (saved.getPaymentMode() != null && !saved.getPaymentMode().isBlank()) {
                                pr.setPaymentMethod(saved.getPaymentMode());
                            }
                            pr.setPaymentDate(LocalDate.now());
                            if (pr.getDescription() == null || pr.getDescription().isBlank()) {
                                pr.setDescription("Event engagement fee for " + b.getBookingCode()
                                        + (b.getEvent() != null ? " (" + b.getEvent().getEventName() + ")" : ""));
                            }
                            if (pr.getCreatedAt() == null) pr.setCreatedAt(LocalDateTime.now());
                            pr.setUpdatedAt(LocalDateTime.now());
                            platformPaymentRecordRepository.save(pr);
                        }
                        notificationRepository.save(new VendorNotification(
                                b.getProfessional(),
                                "Payment " + status + " (" + ref + ")",
                                org.getFullName() + " settled ₹" + saved.getPaidAmount() + " via " + saved.getPaymentMode() + ".",
                                "PAYMENT_" + status,
                                saved.getId()
                        ));
            }
        } catch (Exception ignored) {}
        try {
            venueBookingRepository.findByRequesterOrderByIdDesc(org).stream()
                    .filter(vb -> ref.equalsIgnoreCase(vb.getBookingCode()))
                    .findFirst()
                    .ifPresent(vb -> {
                        if (saved.getPaidAmount() != null) {
                            vb.setAdvancePaid(saved.getPaidAmount());
                        }
                        vb.setPaymentStatus(status);
                        if (("PAID".equalsIgnoreCase(status) || "PARTIALLY_PAID".equalsIgnoreCase(status))
                                && "PENDING".equalsIgnoreCase(vb.getStatus())) {
                            vb.setStatus("CONFIRMED");
                        }
                        vb.setUpdatedAt(LocalDateTime.now());
                        venueBookingRepository.save(vb);
                        if (vb.getVendor() != null) {
                            notificationRepository.save(new VendorNotification(
                                    vb.getVendor(),
                                    "Venue Payment " + status + " (" + ref + ")",
                                    org.getFullName() + " settled ₹" + saved.getPaidAmount() + " via " + saved.getPaymentMode() + ".",
                                    "PAYMENT_" + status,
                                    saved.getId()
                            ));
                        }
                    });
        } catch (Exception ignored) {}
        if (categoryVendorBookingRepository != null) {
            try {
                categoryVendorBookingRepository.findByOrganizerOrderByIdDesc(org).stream()
                        .filter(cb -> ref.equalsIgnoreCase(cb.getBookingCode()))
                        .findFirst()
                        .ifPresent(cb -> {
                            if (saved.getPaidAmount() != null) {
                                cb.setAdvancePaid(saved.getPaidAmount());
                            }
                            cb.setPaymentStatus(status);
                            if (("PAID".equalsIgnoreCase(status) || "PARTIALLY_PAID".equalsIgnoreCase(status))
                                    && ("PENDING".equalsIgnoreCase(cb.getStatus()) || "ENQUIRY".equalsIgnoreCase(cb.getStatus()))) {
                                cb.setStatus("CONFIRMED");
                            }
                            cb.setUpdatedAt(LocalDateTime.now());
                            categoryVendorBookingRepository.save(cb);
                            if (platformPaymentRecordRepository != null) {
                                List<PlatformPaymentRecord> existingList = platformPaymentRecordRepository
                                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", cb.getId());
                                PlatformPaymentRecord pr = existingList.isEmpty() ? new PlatformPaymentRecord() : existingList.get(0);
                                if (pr.getTransactionReference() == null || pr.getTransactionReference().isBlank()) {
                                    pr.setTransactionReference("PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
                                }
                                pr.setRelatedModule("CATEGORY_VENDOR_BOOKING");
                                pr.setRelatedRecordId(cb.getId());
                                pr.setPayer(org);
                                pr.setReceiver(cb.getVendor());
                                BigDecimal totalAmt = saved.getBookingAmount() != null ? saved.getBookingAmount() : BigDecimal.ZERO;
                                BigDecimal paidAmt = saved.getPaidAmount() != null ? saved.getPaidAmount() : BigDecimal.ZERO;
                                pr.setTotalAmount(totalAmt);
                                pr.setAdvanceAmount(saved.getAdvanceAmount() != null ? saved.getAdvanceAmount() : BigDecimal.ZERO);
                                pr.setPaidAmount(paidAmt);
                                pr.setPendingAmount(totalAmt.subtract(paidAmt).max(BigDecimal.ZERO));
                                pr.setPaymentStatus(status);
                                if (saved.getPaymentMode() != null && !saved.getPaymentMode().isBlank()) {
                                    pr.setPaymentMethod(saved.getPaymentMode());
                                }
                                pr.setPaymentDate(LocalDate.now());
                                if (pr.getCreatedAt() == null) pr.setCreatedAt(LocalDateTime.now());
                                pr.setUpdatedAt(LocalDateTime.now());
                                platformPaymentRecordRepository.save(pr);
                            }
                            if (cb.getVendor() != null) {
                                notificationRepository.save(new VendorNotification(
                                        cb.getVendor(),
                                        "Vendor Payment " + status + " (" + ref + ")",
                                        org.getFullName() + " settled ₹" + saved.getPaidAmount() + " via " + saved.getPaymentMode() + ".",
                                        "PAYMENT_" + status,
                                        saved.getId()
                                ));
                            }
                        });
            } catch (Exception ignored) {}
        }
    }

    public void createPaymentRecordIfMissing(UserAccount org, Event ev, String bookingRef, String payeeName, String payeeType, BigDecimal total, BigDecimal advance) {
        boolean exists = paymentRepository.findByOrganizerOrderByIdDesc(org).stream()
                .anyMatch(p -> bookingRef.equals(p.getBookingReference()));
        if (exists) return;
        EventPaymentRecord rec = new EventPaymentRecord();
        rec.setOrganizer(org);
        rec.setEvent(ev);
        rec.setBookingReference(bookingRef);
        rec.setPayeeName(payeeName);
        rec.setPayeeType(payeeType);
        rec.setBookingAmount(total);
        rec.setAdvanceAmount(advance);
        rec.setPaidAmount(BigDecimal.ZERO);
        rec.setRemainingBalance(total);
        rec.setPaymentStatus("PENDING");
        rec.setContractStatus("SIGNED");
        rec.setPaymentMode("MANUAL_RECORD");
        rec.setCreatedAt(LocalDateTime.now());
        rec.setUpdatedAt(LocalDateTime.now());
        paymentRepository.save(rec);
    }

    public Map<String, Object> getReports(UserAccount org) {
        List<Event> events = eventRepository.findByOrganizerOrderByIdDesc(org);
        List<EventExpense> expenses = expenseRepository.findByOrganizerOrderByIdDesc(org);
        List<EventPaymentRecord> payments = paymentRepository.findByOrganizerOrderByIdDesc(org);
        List<VenueBooking> venueBookings = venueBookingRepository.findByRequesterOrderByIdDesc(org);
        List<EventProfessionalBooking> profBookings = profBookingRepository.findByOrganizerOrderByIdDesc(org);

        BigDecimal totalBudget = events.stream().map(Event::getBudget).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expensesActual = expenses.stream().map(EventExpense::getActualAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paidFromRecords = payments.stream()
                .filter(p -> p.getPaidAmount() != null && p.getPaidAmount().compareTo(BigDecimal.ZERO) > 0)
                .filter(p -> {
                    String ref = p.getBookingReference();
                    if (ref == null || ref.isBlank()) return true;
                    return expenses.stream().noneMatch(ex -> ex.getTitle() != null && ex.getTitle().contains(ref));
                })
                .map(EventPaymentRecord::getPaidAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalActual = expensesActual.add(paidFromRecords);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalEvents", events.size());
        res.put("upcomingEvents", events.stream().filter(e -> "PUBLISHED".equals(e.getStatus())).count());
        res.put("completedEvents", events.stream().filter(e -> "COMPLETED".equals(e.getStatus())).count());
        res.put("cancelledEvents", events.stream().filter(e -> "CANCELLED".equals(e.getStatus())).count());
        res.put("totalBudget", totalBudget);
        res.put("totalActualCost", totalActual);
        res.put("venueBookingsCount", venueBookings.size());
        res.put("professionalBookingsCount", profBookings.size());
        res.put("paymentsCount", payments.size());
        res.put("reportLevel", getPlanLimits(org).reportLevel());
        return res;
    }

    public List<Map<String, Object>> listTeamAccounts(UserAccount org) {
        return orgTeamRepository.findByOrganizerOrderByIdDesc(org).stream().map(this::toOrgTeamMap).toList();
    }

    @Transactional
    public Map<String, Object> addTeamAccount(UserAccount org, Map<String, Object> body) {
        OrganizerPlanLimits limits = getPlanLimits(org);
        long count = orgTeamRepository.countByOrganizer(org);
        if (count >= limits.maxTeamAccounts()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Team account limit reached (" + count + "/" + limits.maxTeamAccounts() + ") on " + limits.planName() + ".");
        }
        OrganizerTeamMember m = new OrganizerTeamMember();
        m.setOrganizer(org);
        m.setFullName(strOrDefault(body.get("fullName"), "Team Member"));
        m.setEmail(strOrDefault(body.get("email"), ""));
        m.setPhone(trimOrNull(str(body.get("phone"))));
        m.setRole(strOrDefault(body.get("role"), "COORDINATOR"));
        m.setPermissions(strOrDefault(body.get("permissions"), "EVENTS,SEARCH,BOOKINGS,BUDGET,SCHEDULE"));
        m.setCreatedAt(LocalDateTime.now());
        return toOrgTeamMap(orgTeamRepository.save(m));
    }

    @Transactional
    public void deleteTeamAccount(UserAccount org, Long id) {
        OrganizerTeamMember m = orgTeamRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        orgTeamRepository.delete(m);
    }

    // ==================== WISHLIST WITH PLAN LIMIT ====================

    @Transactional
    public SavedWishlistItem addWishlistWithLimit(UserAccount org, Map<String, Object> body) {
        OrganizerPlanLimits limits = getPlanLimits(org);
        long count = wishlistRepository.findByUserOrderByCreatedAtDesc(org).size();
        if (count >= limits.maxWishlist()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Wishlist limit reached (" + count + "/" + limits.maxWishlist() + ") on " + limits.planName() + ".");
        }
        String itemType = String.valueOf(body.getOrDefault("itemType", "VENUE"));
        Long targetId = Long.valueOf(String.valueOf(body.get("targetId")));
        if (wishlistRepository.existsByUserAndItemTypeAndTargetId(org, itemType, targetId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already saved in your wishlist.");
        }
        SavedWishlistItem item = new SavedWishlistItem();
        item.setUser(org);
        item.setItemType(itemType);
        item.setTargetId(targetId);
        item.setTitle(String.valueOf(body.getOrDefault("title", "Saved Item")));
        item.setSubtitle(body.get("subtitle") == null ? null : String.valueOf(body.get("subtitle")));
        item.setCreatedAt(LocalDateTime.now());
        return wishlistRepository.save(item);
    }

    // ==================== MAPPERS & HELPERS ====================

    private Map<String, Object> toProfileMap(OrganizerProfile p, UserAccount org) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("companyName", p.getCompanyName());
        m.put("aboutUs", p.getAboutUs());
        m.put("bio", p.getBio());
        m.put("specialization", p.getSpecialization());
        m.put("country", p.getCountry());
        m.put("state", p.getState());
        m.put("city", p.getCity());
        m.put("area", p.getArea());
        m.put("address", p.getAddress());
        m.put("contactNumber", p.getContactNumber());
        m.put("email", p.getEmail());
        m.put("website", p.getWebsite());
        m.put("socialLinks", p.getSocialLinks());
        m.put("budgetMin", p.getBudgetMin());
        m.put("budgetMax", p.getBudgetMax());
        m.put("logoUrl", isNotBlank(p.getLogoFileName()) ? "/api/organizer/media/" + p.getLogoFileName() : null);
        m.put("coverImageUrl", isNotBlank(p.getCoverImageFileName()) ? "/api/organizer/media/" + p.getCoverImageFileName() : null);
        m.put("organizationName", org.getOrganizationName());
        m.put("documentType", org.getDocumentType());
        m.put("documentNumber", org.getDocumentNumber());
        m.put("verificationStatus", org.getVerificationStatus() != null ? org.getVerificationStatus().name() : "APPROVED");
        m.put("documentUrl", isNotBlank(org.getDocumentFileName()) ? "/api/auth/documents/" + org.getDocumentFileName() : null);
        PortalBridgeService.populateReferralFields(org, userAccountRepository, m);
        return m;
    }

    private Map<String, Object> toEventMap(Event e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("eventName", e.getEventName());
        m.put("eventType", e.getEventType());
        m.put("description", e.getDescription());
        m.put("country", e.getCountry());
        m.put("state", e.getState());
        m.put("city", e.getCity());
        m.put("area", e.getArea());
        m.put("address", e.getAddress());
        m.put("mapLink", e.getMapLink());
        m.put("eventDate", e.getEventDate().toString());
        m.put("startTime", e.getStartTime());
        m.put("endTime", e.getEndTime());
        m.put("budget", e.getBudget());
        m.put("budgetMin", e.getBudgetMin() != null && e.getBudgetMin().compareTo(BigDecimal.ZERO) > 0 ? e.getBudgetMin() : e.getBudget());
        m.put("budgetMax", e.getBudgetMax() != null && e.getBudgetMax().compareTo(BigDecimal.ZERO) > 0 ? e.getBudgetMax() : e.getBudget());
        m.put("expectedGuests", e.getExpectedGuests());
        m.put("requirements", e.getRequirements());
        m.put("status", e.getStatus());
        m.put("imageUrl", resolveCoverUrl(e));
        m.put("photos", toPhotoUrls(e));
        m.put("videos", toVideoUrls(e));
        m.put("customerUpdateInfo", extractCustomerUpdateInfo(e));
        int totalPassQty = e.getPassTotalQuantity() != null ? e.getPassTotalQuantity() : 100;
        int passesSold = 0;
        BigDecimal passRevenue = BigDecimal.ZERO;
        if (audienceBookingRepository != null && e.getId() != null) {
            java.util.regex.Pattern guestPat = java.util.regex.Pattern.compile("Guests:\\s*(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE);
            for (UserAudienceBooking ab : audienceBookingRepository.findByBookingTypeIgnoreCaseAndTargetId("EVENT_PASS", e.getId())) {
                String st = ab.getStatus() == null ? "" : ab.getStatus().toUpperCase(Locale.ROOT);
                if (st.contains("CANCEL")) continue;
                int qty = 1;
                if (ab.getNotes() != null) {
                    java.util.regex.Matcher gm = guestPat.matcher(ab.getNotes());
                    if (gm.find()) {
                        try { qty = Math.max(1, Integer.parseInt(gm.group(1))); } catch (NumberFormatException ignored) {}
                    }
                }
                passesSold += qty;
                if (ab.getAmount() != null) {
                    passRevenue = passRevenue.add(ab.getAmount());
                }
            }
        }
        int passesRemaining = Math.max(0, totalPassQty - passesSold);
        m.put("passesPublished", e.isPassesPublished());
        m.put("passPrice", e.getPassPrice() != null ? e.getPassPrice() : BigDecimal.ZERO);
        m.put("passTotalQuantity", totalPassQty);
        m.put("passesSold", passesSold);
        m.put("passesRemaining", passesRemaining);
        m.put("passesSoldOut", totalPassQty > 0 && passesRemaining == 0);
        m.put("passRevenue", passRevenue);
        return m;
    }

    private Map<String, Object> toPostMap(EventPost p) {
        return toPostMap(p, null);
    }

    private Map<String, Object> toPostMap(EventPost p, UserAccount viewer) {
        String rawMedia = p.getMediaFileName();
        String mediaUrl = isNotBlank(rawMedia)
                ? (rawMedia.startsWith("/") || rawMedia.startsWith("http") ? rawMedia : "/api/organizer/media/" + rawMedia)
                : null;
        String rawBg = p.getBackgroundImageFileName();
        String backgroundImageUrl = isNotBlank(rawBg)
                ? (rawBg.startsWith("/") || rawBg.startsWith("http") ? rawBg : "/api/organizer/media/" + rawBg)
                : null;
        double avgRating = p.getRatingCount() > 0
                ? Math.round((p.getRatingSum() * 10.0) / p.getRatingCount()) / 10.0
                : 0.0;
        boolean isVid = isNotBlank(mediaUrl) && ("VIDEO".equalsIgnoreCase(p.getPostType())
                || mediaUrl.toLowerCase(Locale.ROOT).matches(".*\\.(mp4|webm|mov|ogg|m4v)(\\?.*)?$")
                || mediaUrl.toLowerCase(Locale.ROOT).contains("youtube")
                || mediaUrl.toLowerCase(Locale.ROOT).contains("youtu.be")
                || mediaUrl.toLowerCase(Locale.ROOT).contains("vimeo"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("organizerId", p.getOrganizer().getId());
        m.put("organizerName", p.getOrganizer().getFullName());
        m.put("title", p.getTitle());
        m.put("description", p.getDescription());
        m.put("postType", p.getPostType());
        m.put("category", p.getCategory() != null ? p.getCategory() : "PROMOTIONAL");
        m.put("targetDashboards", p.getTargetDashboards() != null ? p.getTargetDashboards() : "ALL");
        m.put("city", p.getCity());
        m.put("eventDate", p.getEventDate() != null ? p.getEventDate().toString() : null);
        m.put("ctaLabel", p.getCtaLabel());
        m.put("ctaLink", p.getCtaLink());
        m.put("tags", p.getTags());
        m.put("pinned", p.isPinned());
        m.put("broadcasted", p.isBroadcasted());
        m.put("notifiedCount", p.getNotifiedCount());
        m.put("mediaUrl", mediaUrl);
        m.put("backgroundImageUrl", backgroundImageUrl);
        m.put("ratingCount", p.getRatingCount());
        m.put("avgRating", avgRating);
        m.put("viewsCount", p.getViewsCount());
        m.put("likedByMe", viewer != null && hasActorId(p.getLikedUserIds(), viewer.getId()));
        m.put("commentedByMe", viewer != null && hasActorId(p.getCommentedUserIds(), viewer.getId()));
        m.put("ratedByMe", viewer != null && hasActorId(p.getRatedUserIds(), viewer.getId()));
        m.put("isVideo", isVid);
        m.put("likesCount", p.getLikesCount());
        m.put("commentsLog", p.getCommentsLog());
        List<String> comments = isNotBlank(p.getCommentsLog())
                ? Arrays.stream(p.getCommentsLog().split("\\r?\\n")).filter(EventManagementService::isNotBlank).toList()
                : List.of();
        m.put("comments", comments);
        m.put("createdAt", p.getCreatedAt());
        return m;
    }

    private Map<String, Object> toProfBookingMap(EventProfessionalBooking b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("bookingCode", b.getBookingCode());
        m.put("eventId", b.getEvent() != null ? b.getEvent().getId() : null);
        m.put("eventName", b.getEvent() != null ? b.getEvent().getEventName() : "Event");
        m.put("professionalId", b.getProfessional() != null ? b.getProfessional().getId() : null);
        m.put("professionalName", b.getProfessional() != null ? b.getProfessional().getFullName() : "Professional");
        m.put("requiredCategory", b.getRequiredCategory());
        m.put("eventDate", b.getEventDate() != null ? b.getEventDate().toString() : "");
        m.put("startTime", b.getStartTime());
        m.put("endTime", b.getEndTime());
        m.put("eventLocation", b.getEventLocation());
        m.put("offeredFee", b.getOfferedFee());
        m.put("counterOfferFee", b.getCounterOfferFee());
        m.put("requirements", b.getRequirements());
        m.put("message", b.getMessage());
        m.put("status", b.getStatus());
        m.put("historyLog", b.getHistoryLog());
        m.put("connectionStatus", resolveConnectionStatus(b.getOrganizer(), b.getProfessional()));
        m.put("imageUrl", resolveCoverUrl(b.getEvent()));
        m.put("photos", toPhotoUrls(b.getEvent()));
        m.put("videos", toVideoUrls(b.getEvent()));
        return m;
    }

    private String resolveConnectionStatus(UserAccount me, UserAccount other) {
        if (networkConnectionRepository == null || me == null || other == null || Objects.equals(me.getId(), other.getId())) {
            return "NONE";
        }
        List<NetworkConnection> between = networkConnectionRepository.findBetweenUsers(me, other);
        for (NetworkConnection nc : between) {
            if ("ACCEPTED".equalsIgnoreCase(nc.getStatus())) {
                return "ACCEPTED";
            }
        }
        for (NetworkConnection nc : between) {
            if ("PENDING".equalsIgnoreCase(nc.getStatus())) {
                return Objects.equals(nc.getRequester().getId(), me.getId()) ? "PENDING_SENT" : "PENDING_RECEIVED";
            }
        }
        return "NONE";
    }

    @Transactional
    public Map<String, Object> mutualConnectForProfBooking(UserAccount org, Long bookingId) {
        EventProfessionalBooking booking = profBookingRepository.findByIdAndOrganizer(bookingId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        UserAccount prof = booking.getProfessional();
        if (prof == null || Objects.equals(org.getId(), prof.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot connect to this professional.");
        }
        if (networkConnectionRepository == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Networking service is unavailable.");
        }

        List<NetworkConnection> existing = networkConnectionRepository.findBetweenUsers(org, prof);
        for (NetworkConnection nc : existing) {
            if ("ACCEPTED".equalsIgnoreCase(nc.getStatus())) {
                return Map.of(
                        "ok", true,
                        "bookingId", bookingId,
                        "professionalId", prof.getId(),
                        "professionalName", prof.getFullName(),
                        "connectionStatus", "ACCEPTED"
                );
            }
        }
        for (NetworkConnection nc : existing) {
            if ("PENDING".equalsIgnoreCase(nc.getStatus())) {
                if (Objects.equals(nc.getRecipient().getId(), org.getId())) {
                    nc.setStatus("ACCEPTED");
                    nc.setRespondedAt(LocalDateTime.now());
                    networkConnectionRepository.save(nc);
                    return Map.of(
                            "ok", true,
                            "bookingId", bookingId,
                            "professionalId", prof.getId(),
                            "professionalName", prof.getFullName(),
                            "connectionStatus", "ACCEPTED"
                    );
                }
                return Map.of(
                        "ok", true,
                        "bookingId", bookingId,
                        "professionalId", prof.getId(),
                        "professionalName", prof.getFullName(),
                        "connectionStatus", "PENDING_SENT"
                );
            }
        }

        NetworkConnection created = new NetworkConnection();
        created.setRequester(org);
        created.setRecipient(prof);
        created.setStatus("PENDING");
        networkConnectionRepository.save(created);
        return Map.of(
                "ok", true,
                "bookingId", bookingId,
                "professionalId", prof.getId(),
                "professionalName", prof.getFullName(),
                "connectionStatus", "PENDING_SENT"
        );
    }

    private Map<String, Object> toShortlistMap(ProfessionalShortlist s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("eventId", s.getEvent() != null ? s.getEvent().getId() : null);
        m.put("eventName", s.getEvent() != null ? s.getEvent().getEventName() : "General");
        m.put("professionalId", s.getProfessional().getId());
        m.put("professionalName", s.getProfessional().getFullName());
        m.put("category", s.getProfessional().getProfessionalCategory());
        m.put("city", s.getProfessional().getCity());
        m.put("quotedCharge", s.getQuotedCharge());
        m.put("notes", s.getNotes());
        m.put("preferred", s.isPreferred());
        return m;
    }

    private Map<String, Object> toEventTeamMap(EventTeamMember t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("eventId", t.getEvent().getId());
        m.put("memberType", t.getMemberType());
        m.put("referenceId", t.getReferenceId());
        m.put("memberName", t.getMemberName());
        m.put("assignedRole", t.getAssignedRole());
        m.put("charges", t.getCharges());
        m.put("bookingStatus", t.getBookingStatus());
        return m;
    }

    private Map<String, Object> toExpenseMap(EventExpense e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("eventId", e.getEvent().getId());
        m.put("category", e.getCategory());
        m.put("title", e.getTitle());
        m.put("estimatedAmount", e.getEstimatedAmount());
        m.put("actualAmount", e.getActualAmount());
        m.put("notes", e.getNotes());
        return m;
    }

    private Map<String, Object> toScheduleMap(EventScheduleItem s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("eventId", s.getEvent().getId());
        m.put("eventName", s.getEvent().getEventName());
        m.put("title", s.getTitle());
        m.put("scheduleDate", s.getScheduleDate().toString());
        m.put("startTime", s.getStartTime());
        m.put("endTime", s.getEndTime());
        m.put("assignedProfessionalId", s.getAssignedProfessionalId());
        m.put("assignedProfessionalName", s.getAssignedProfessionalName());
        m.put("description", s.getDescription());
        m.put("status", s.getStatus());
        m.put("sortOrder", s.getSortOrder());
        return m;
    }

    private Map<String, Object> toReviewMap(BookingReview r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("reviewerName", r.getReviewer().getFullName());
        m.put("targetType", r.getTargetType());
        m.put("targetId", r.getTargetId());
        m.put("bookingId", r.getBookingId());
        m.put("rating", r.getRating());
        m.put("title", r.getTitle());
        m.put("description", r.getDescription());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    private Map<String, Object> toPaymentMap(EventPaymentRecord p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("eventId", p.getEvent() != null ? p.getEvent().getId() : null);
        m.put("eventName", p.getEvent() != null ? p.getEvent().getEventName() : "General");
        m.put("bookingReference", p.getBookingReference());
        m.put("payeeName", p.getPayeeName());
        m.put("payeeType", p.getPayeeType());
        m.put("bookingAmount", p.getBookingAmount());
        m.put("advanceAmount", p.getAdvanceAmount());
        m.put("paidAmount", p.getPaidAmount());
        m.put("remainingBalance", p.getRemainingBalance());
        m.put("paymentStatus", p.getPaymentStatus());
        m.put("contractStatus", p.getContractStatus());
        m.put("paymentMode", p.getPaymentMode());
        m.put("notes", p.getNotes());
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
        m.put("updatedAt", p.getUpdatedAt() != null ? p.getUpdatedAt().toString() : null);
        LocalDateTime effectiveDt = p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt();
        m.put("paymentDateTime", effectiveDt != null ? effectiveDt.toString() : null);
        return m;
    }

    private Map<String, Object> toOrgTeamMap(OrganizerTeamMember t) {
        return Map.of(
                "id", t.getId(),
                "fullName", t.getFullName(),
                "email", t.getEmail(),
                "phone", t.getPhone() == null ? "" : t.getPhone(),
                "role", t.getRole(),
                "permissions", t.getPermissions(),
                "active", t.isActive()
        );
    }

    private boolean matchesProfQuery(UserAccount u, String q) {
        return (u.getFullName() != null && u.getFullName().toLowerCase().contains(q))
                || (u.getProfessionalCategory() != null && u.getProfessionalCategory().toLowerCase().contains(q))
                || (u.getCity() != null && u.getCity().toLowerCase().contains(q))
                || (u.getPortfolioOrBio() != null && u.getPortfolioOrBio().toLowerCase().contains(q));
    }

    private static boolean timesOverlap(String s1, String e1, String s2, String e2) {
        return s1.compareTo(e2) < 0 && s2.compareTo(e1) < 0;
    }

    private static String storeFile(MultipartFile file, Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        String original = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String safeName = UUID.randomUUID() + "_" + original.replaceAll("[^a-zA-Z0-9._-]", "_");
        Files.copy(file.getInputStream(), targetDir.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
        return safeName;
    }

    // ==================== CLIENT ENQUIRIES (EVENT <-> USERS CONTRACT & PAYMENT) ====================

    public List<Map<String, Object>> listClientEnquiries(UserAccount org) {
        if (audienceBookingRepository == null) return List.of();
        return audienceBookingRepository.findAll().stream()
                .filter(b -> "MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()) && org.getId().equals(b.getTargetId()))
                .sorted(Comparator.comparing(UserAudienceBooking::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(b -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    UserAccount client = b.getUserAccount();
                    m.put("id", b.getId());
                    m.put("bookingCode", b.getBookingCode());
                    m.put("title", b.getTitle());
                    m.put("venueOrHost", b.getVenueOrHost());
                    m.put("scheduledSlot", b.getScheduledSlot());
                    m.put("amount", b.getAmount());
                    m.put("notes", b.getNotes() == null ? "" : b.getNotes());
                    m.put("status", b.getStatus());
                    m.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : "");
                    m.put("clientUserId", client != null ? client.getId() : null);
                    m.put("clientName", client != null ? client.getFullName() : "Guest User");
                    m.put("clientEmail", client != null ? client.getEmail() : "");
                    m.put("clientPhone", client != null && client.getPhone() != null ? client.getPhone() : "");
                    enrichClientEnquiryContractAndPayment(m, b);
                    return m;
                })
                .toList();
    }

    public void enrichClientEnquiryContractAndPayment(Map<String, Object> m, UserAudienceBooking b) {
        if (b == null || b.getId() == null) return;
        PlatformContract ct = findActiveClientEnquiryContract(b.getId());
        if (ct != null) {
            String cStatus = ct.getContractStatus() != null ? ct.getContractStatus().trim().toUpperCase(Locale.ROOT) : "SENT";
            boolean signed = Set.of("ACCEPTED", "SIGNED", "ACTIVE", "COMPLETED").contains(cStatus);
            m.put("contractId", ct.getId());
            m.put("contractNumber", ct.getContractNumber());
            m.put("contractStatus", cStatus);
            m.put("contractSigned", signed);
            m.put("contractAmount", ct.getAgreedAmount());
            m.put("contractTerms", ct.getTermsAndConditions() != null ? ct.getTermsAndConditions() : "");
            m.put("acceptedByFirstParty", ct.isAcceptedByFirstParty());
            m.put("acceptedBySecondParty", ct.isAcceptedBySecondParty());
        } else {
            m.put("contractId", null);
            m.put("contractNumber", "");
            m.put("contractStatus", "NONE");
            m.put("contractSigned", false);
            m.put("contractAmount", b.getAmount() != null ? b.getAmount() : BigDecimal.ZERO);
            m.put("contractTerms", "");
            m.put("acceptedByFirstParty", false);
            m.put("acceptedBySecondParty", false);
        }

        BigDecimal total = ct != null && ct.getAgreedAmount() != null && ct.getAgreedAmount().compareTo(BigDecimal.ZERO) > 0
                ? ct.getAgreedAmount()
                : (b.getAmount() != null ? b.getAmount() : BigDecimal.ZERO);
        EventPaymentRecord pay = isNotBlank(b.getBookingCode())
                ? paymentRepository.findFirstByBookingReferenceIgnoreCaseOrderByIdDesc(b.getBookingCode()).orElse(null)
                : null;
        BigDecimal paid = pay != null && pay.getPaidAmount() != null ? pay.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal rem = pay != null && pay.getRemainingBalance() != null
                ? pay.getRemainingBalance()
                : total.subtract(paid).max(BigDecimal.ZERO);
        String payStatus = pay != null && isNotBlank(pay.getPaymentStatus())
                ? pay.getPaymentStatus()
                : (paid.compareTo(BigDecimal.ZERO) > 0 && rem.compareTo(BigDecimal.ZERO) <= 0 ? "PAID" : "PENDING");
        m.put("totalAmount", total);
        m.put("paidAmount", paid);
        m.put("remainingBalance", rem);
        m.put("paymentStatus", payStatus);
    }

    private PlatformContract findActiveClientEnquiryContract(Long bookingId) {
        if (platformContractRepository == null || bookingId == null) return null;
        return platformContractRepository.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CLIENT_ENQUIRY", bookingId)
                .stream()
                .filter(c -> !"CANCELLED".equalsIgnoreCase(c.getContractStatus()))
                .findFirst()
                .orElse(null);
    }

    @Transactional
    public Map<String, Object> createClientEnquiryContract(UserAccount org, Long bookingId, Map<String, Object> body) {
        if (audienceBookingRepository == null || platformContractService == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Client enquiry contract service unavailable.");
        }
        UserAudienceBooking booking = audienceBookingRepository.findById(bookingId)
                .filter(b -> "MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()) && org.getId().equals(b.getTargetId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client enquiry not found."));
        if (booking.getUserAccount() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client account not found for this enquiry.");
        }
        PlatformContract existing = findActiveClientEnquiryContract(bookingId);
        if (existing != null) {
            Map<String, Object> out = new LinkedHashMap<>();
            enrichClientEnquiryContractAndPayment(out, booking);
            return out;
        }
        BigDecimal agreed = toDecimal(body != null ? body.get("agreedAmount") : null,
                booking.getAmount() != null ? booking.getAmount() : BigDecimal.ZERO);
        if (agreed.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid agreed contract amount (> 0).");
        }
        booking.setAmount(agreed);
        if ("ENQUIRY_SENT".equalsIgnoreCase(booking.getStatus()) || "REVIEWED".equalsIgnoreCase(booking.getStatus())) {
            booking.setStatus("CONFIRMED");
        }
        audienceBookingRepository.save(booking);

        String terms = body != null && isNotBlank(str(body.get("termsAndConditions")))
                ? str(body.get("termsAndConditions")).trim()
                : "Standard Event Management & Client Contract (" + booking.getBookingCode()
                        + "). Agreed Amount: ₹" + agreed.toPlainString()
                        + ". Payment unlocks only after both parties sign/accept this contract.";
        Map<String, Object> cBody = new LinkedHashMap<>();
        cBody.put("secondPartyId", booking.getUserAccount().getId());
        cBody.put("contractType", "EVENT_CLIENT_ENQUIRY");
        cBody.put("relatedModule", "CLIENT_ENQUIRY");
        cBody.put("relatedRecordId", booking.getId());
        cBody.put("serviceDetails", booking.getTitle() + " (" + booking.getBookingCode() + ")");
        cBody.put("agreedAmount", agreed);
        cBody.put("termsAndConditions", terms);
        cBody.put("contractStatus", "SENT");
        platformContractService.createContract(org, cBody);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", booking.getId());
        enrichClientEnquiryContractAndPayment(out, booking);
        return out;
    }

    @Transactional
    public Map<String, Object> signClientEnquiryContract(UserAccount actor, Long bookingId) {
        if (audienceBookingRepository == null || platformContractService == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Client enquiry contract service unavailable.");
        }
        UserAudienceBooking booking = audienceBookingRepository.findById(bookingId)
                .filter(b -> "MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client enquiry not found."));
        boolean isClient = booking.getUserAccount() != null && Objects.equals(booking.getUserAccount().getId(), actor.getId());
        boolean isOrg = Objects.equals(booking.getTargetId(), actor.getId());
        if (!isClient && !isOrg) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a party to this client enquiry.");
        }
        PlatformContract ct = findActiveClientEnquiryContract(bookingId);
        if (ct == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No contract found for this enquiry yet. Event Manager must create the contract first.");
        }
        String cStatus = ct.getContractStatus() != null ? ct.getContractStatus().trim().toUpperCase(Locale.ROOT) : "SENT";
        if (!Set.of("ACCEPTED", "SIGNED", "ACTIVE", "COMPLETED").contains(cStatus)) {
            platformContractService.updateStatus(actor, ct.getId(), "ACCEPTED");
        }
        if ("ENQUIRY_SENT".equalsIgnoreCase(booking.getStatus()) || "REVIEWED".equalsIgnoreCase(booking.getStatus())) {
            booking.setStatus("CONFIRMED");
            audienceBookingRepository.save(booking);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", booking.getId());
        enrichClientEnquiryContractAndPayment(out, booking);
        return out;
    }

    @Transactional
    public Map<String, Object> payClientEnquiry(UserAccount client, Long bookingId, Map<String, Object> body) {
        if (audienceBookingRepository == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Enquiry repository unavailable.");
        }
        UserAudienceBooking booking = audienceBookingRepository.findByIdAndUserAccount(bookingId, client)
                .filter(b -> "MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client enquiry not found."));
        PlatformContract ct = findActiveClientEnquiryContract(bookingId);
        String cStatus = ct != null && ct.getContractStatus() != null ? ct.getContractStatus().trim().toUpperCase(Locale.ROOT) : "NONE";
        if (ct == null || !Set.of("ACCEPTED", "SIGNED", "ACTIVE", "COMPLETED").contains(cStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Contract must be created and signed before making payment.");
        }
        BigDecimal total = ct.getAgreedAmount() != null && ct.getAgreedAmount().compareTo(BigDecimal.ZERO) > 0
                ? ct.getAgreedAmount()
                : (booking.getAmount() != null ? booking.getAmount() : BigDecimal.ZERO);
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contract amount must be greater than zero.");
        }
        UserAccount organizer = booking.getTargetId() != null
                ? userAccountRepository.findById(booking.getTargetId()).orElse(null)
                : null;
        if (organizer == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event organizer not found.");
        }
        EventPaymentRecord rec = paymentRepository.findFirstByBookingReferenceIgnoreCaseOrderByIdDesc(booking.getBookingCode())
                .orElseGet(() -> {
                    EventPaymentRecord np = new EventPaymentRecord();
                    np.setOrganizer(organizer);
                    np.setBookingReference(booking.getBookingCode());
                    np.setPayeeType("CLIENT_ENQUIRY");
                    np.setPayeeName(client.getFullName());
                    np.setBookingAmount(total);
                    np.setPaidAmount(BigDecimal.ZERO);
                    np.setRemainingBalance(total);
                    np.setContractStatus("SIGNED");
                    np.setCreatedAt(LocalDateTime.now());
                    return np;
                });

        BigDecimal alreadyPaid = rec.getPaidAmount() != null ? rec.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal remAllowed = total.subtract(alreadyPaid).max(BigDecimal.ZERO);
        BigDecimal payNow = toDecimal(body != null ? body.get("paidAmount") : null,
                toDecimal(body != null ? body.get("amount") : null, remAllowed));
        if (payNow.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be greater than zero.");
        }
        if (payNow.compareTo(remAllowed) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Payment amount (₹" + payNow + ") exceeds remaining balance (₹" + remAllowed + ").");
        }

        BigDecimal newPaid = alreadyPaid.add(payNow);
        BigDecimal newRem = total.subtract(newPaid).max(BigDecimal.ZERO);
        String payStatus = newRem.compareTo(BigDecimal.ZERO) <= 0 ? "PAID" : "PARTIALLY_PAID";
        rec.setBookingAmount(total);
        rec.setPaidAmount(newPaid);
        rec.setRemainingBalance(newRem);
        rec.setPaymentStatus(payStatus);
        rec.setContractStatus("SIGNED");
        rec.setPaymentMode(strOrDefault(body != null ? body.get("paymentMode") : null, "RAZORPAY"));
        rec.setUpdatedAt(LocalDateTime.now());
        paymentRepository.save(rec);

        booking.setStatus(payStatus);
        audienceBookingRepository.save(booking);

        notificationRepository.save(new VendorNotification(
                organizer,
                "Client Enquiry Payment: " + booking.getBookingCode(),
                client.getFullName() + " paid ₹" + payNow.toPlainString() + " (" + payStatus + ") for " + booking.getTitle() + ".",
                "CLIENT_ENQUIRY_PAYMENT",
                booking.getId()
        ));
        if (userDashboardFlowService != null) {
            userDashboardFlowService.syncClientEnquiryPaymentToPlatform(
                    client, organizer, booking, total, payNow, newPaid, newRem, payStatus, rec.getPaymentMode()
            );
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", booking.getId());
        out.put("status", booking.getStatus());
        enrichClientEnquiryContractAndPayment(out, booking);
        return out;
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String strOrDefault(Object o, String def) { String s = str(o); return isNotBlank(s) ? s.trim() : def; }
    private static boolean isNotBlank(String s) { return s != null && !s.trim().isEmpty(); }
    private static String trimOrNull(String s) { return isNotBlank(s) ? s.trim() : null; }
    private static Integer toInt(Object o, Integer def) { return (o == null || String.valueOf(o).isBlank()) ? def : Integer.parseInt(String.valueOf(o).trim()); }
    private static Long toLong(Object o) { return (o == null || String.valueOf(o).isBlank()) ? null : Long.parseLong(String.valueOf(o).trim()); }
    private static BigDecimal toDecimal(Object o, BigDecimal def) { return (o == null || String.valueOf(o).isBlank()) ? def : new BigDecimal(String.valueOf(o).trim()); }
    private static boolean toBool(Object o, boolean def) { return o == null ? def : (o instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(o))); }
    private static LocalDate parseDate(Object o) { return (o == null || String.valueOf(o).isBlank()) ? null : LocalDate.parse(String.valueOf(o).trim()); }
}
