package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.util.DateRangeHelper;
import com.example.demo.util.DateRangeHelper.DateRange;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.CastingMediaJsonHelper;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Coordinates Casting Company workflows with Event Managers, Service Vendors,
 * and Unified Cross-Role Communication (Artists, Event Managers, Vendors, Investors).
 */
@Service
public class CastingCoordinationService {

    private final ProductionCoordinationRequestRepository coordRepo;
    private final ProductionCoordinationMessageRepository coordMsgRepo;
    private final CastingProjectRepository projectRepo;
    private final CastingCompanyRepository companyRepo;
    private final UserAccountRepository userRepo;
    private final OrganizerProfileRepository organizerProfileRepo;
    private final EventRepository eventRepo;
    private final EventPostRepository eventPostRepo;
    private final VendorProfileRepository vendorProfileRepo;
    private final VenueRepository venueRepo;
    private final VendorServiceRepository vendorServiceRepo;
    private final CategoryVendorProfileRepository categoryVendorProfileRepo;
    private final CategoryVendorServiceItemRepository categoryVendorServiceRepo;
    private final CategoryVendorProjectRepository categoryVendorProjectRepo;
    private final VendorListingItemRepository vendorListingRepo;
    private final PartnerWorkReviewRepository partnerReviewRepo;
    private final VendorNotificationRepository vendorNotificationRepo;
    private final NotificationService companyNotificationService;
    private final CategoryVendorService categoryVendorService;
    private final VenueManagementService venueManagementService;
    private final PlatformPaymentService platformPaymentService;
    private final SharedPlatformService sharedPlatformService;
    private final CastingMediaJsonHelper mediaJsonHelper;
    private final FileStorageService fileStorage;

    @Autowired(required = false)
    private PlatformContractRepository platformContractRepository;

    @Autowired(required = false)
    private PlatformContractService platformContractService;

    @Autowired(required = false)
    private ProductionProjectRepository productionProjectRepo;

    @Autowired(required = false)
    private ProductionHouseRepository productionHouseRepo;

    @Autowired(required = false)
    private ProductionHouseVerificationService productionHouseVerificationService;

    public CastingCoordinationService(
            ProductionCoordinationRequestRepository coordRepo,
            ProductionCoordinationMessageRepository coordMsgRepo,
            CastingProjectRepository projectRepo,
            CastingCompanyRepository companyRepo,
            UserAccountRepository userRepo,
            OrganizerProfileRepository organizerProfileRepo,
            EventRepository eventRepo,
            EventPostRepository eventPostRepo,
            VendorProfileRepository vendorProfileRepo,
            VenueRepository venueRepo,
            VendorServiceRepository vendorServiceRepo,
            CategoryVendorProfileRepository categoryVendorProfileRepo,
            CategoryVendorServiceItemRepository categoryVendorServiceRepo,
            CategoryVendorProjectRepository categoryVendorProjectRepo,
            VendorListingItemRepository vendorListingRepo,
            PartnerWorkReviewRepository partnerReviewRepo,
            VendorNotificationRepository vendorNotificationRepo,
            NotificationService companyNotificationService,
            CategoryVendorService categoryVendorService,
            VenueManagementService venueManagementService,
            PlatformPaymentService platformPaymentService,
            SharedPlatformService sharedPlatformService,
            CastingMediaJsonHelper mediaJsonHelper,
            FileStorageService fileStorage
    ) {
        this.coordRepo = coordRepo;
        this.coordMsgRepo = coordMsgRepo;
        this.projectRepo = projectRepo;
        this.companyRepo = companyRepo;
        this.userRepo = userRepo;
        this.organizerProfileRepo = organizerProfileRepo;
        this.eventRepo = eventRepo;
        this.eventPostRepo = eventPostRepo;
        this.vendorProfileRepo = vendorProfileRepo;
        this.venueRepo = venueRepo;
        this.vendorServiceRepo = vendorServiceRepo;
        this.categoryVendorProfileRepo = categoryVendorProfileRepo;
        this.categoryVendorServiceRepo = categoryVendorServiceRepo;
        this.categoryVendorProjectRepo = categoryVendorProjectRepo;
        this.vendorListingRepo = vendorListingRepo;
        this.partnerReviewRepo = partnerReviewRepo;
        this.vendorNotificationRepo = vendorNotificationRepo;
        this.companyNotificationService = companyNotificationService;
        this.categoryVendorService = categoryVendorService;
        this.venueManagementService = venueManagementService;
        this.platformPaymentService = platformPaymentService;
        this.sharedPlatformService = sharedPlatformService;
        this.mediaJsonHelper = mediaJsonHelper;
        this.fileStorage = fileStorage;
    }

    // ==================== 1. EVENT MANAGER COORDINATION ====================

    private static final Set<String> ACTIVE_BOOKED_STATUSES = Set.of("ACCEPTED", "IN_PROGRESS");

    public record RequesterContext(String role, CastingCompany castingCompany, ProductionHouse productionHouse) {
        public static RequesterContext of(CastingCompany c) {
            return new RequesterContext("CASTING", c, null);
        }
        public static RequesterContext of(ProductionHouse ph) {
            return new RequesterContext("PRODUCTION_HOUSE", null, ph);
        }
        public boolean isProductionHouse() {
            return "PRODUCTION_HOUSE".equalsIgnoreCase(role) && productionHouse != null;
        }
        public Long entityId() {
            return isProductionHouse() ? productionHouse.getId() : castingCompany.getId();
        }
        public String displayName() {
            return isProductionHouse() ? productionHouse.getCompanyName() : castingCompany.getCompanyName();
        }
        public String email() {
            return isProductionHouse() ? productionHouse.getOfficialEmail() : castingCompany.getCompanyEmail();
        }
        public String contactPhone() {
            return isProductionHouse() ? productionHouse.getPhoneNumber() : castingCompany.getContactNumber();
        }
        public String city() {
            return isProductionHouse() ? productionHouse.getCity() : castingCompany.getCity();
        }
        public String requesterTypeLabel() {
            return isProductionHouse() ? "Production Company" : "Casting Company";
        }
        public boolean isVerified() {
            if (isProductionHouse()) {
                return "APPROVED".equalsIgnoreCase(productionHouse.getVerificationStatus()) && !productionHouse.isSuspended();
            }
            return castingCompany != null
                    && "Approved".equalsIgnoreCase(castingCompany.getAccountStatus())
                    && !"Suspended".equalsIgnoreCase(castingCompany.getAccountSuspension());
        }
    }

    private UserAccount resolveRequesterUserAccount(RequesterContext ctx) {
        if (ctx.isProductionHouse()) {
            UserAccount acc = ctx.productionHouse().getUserAccount();
            if (acc == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Production Company user account not linked.");
            }
            return acc;
        }
        return resolveCastingUserAccount(ctx.castingCompany());
    }

    private static String requesterRoleOf(ProductionCoordinationRequest req) {
        if (req == null) return "CASTING";
        if ("PRODUCTION_HOUSE".equalsIgnoreCase(req.getRequesterRole()) || req.getProductionHouse() != null) {
            return "PRODUCTION_HOUSE";
        }
        return "CASTING";
    }

    private static String requesterTypeLabel(ProductionCoordinationRequest req) {
        return "PRODUCTION_HOUSE".equals(requesterRoleOf(req)) ? "Production Company" : "Casting Company";
    }

    private static String requesterDisplayName(ProductionCoordinationRequest req) {
        if (req == null) return "Company";
        if (req.getProductionHouse() != null) return req.getProductionHouse().getCompanyName();
        return req.getCompany() != null ? req.getCompany().getCompanyName() : "Casting Company";
    }

    private static boolean isRequesterVerified(ProductionCoordinationRequest req) {
        if (req == null) return false;
        if ("PRODUCTION_HOUSE".equals(requesterRoleOf(req))) {
            ProductionHouse ph = req.getProductionHouse();
            return ph != null && "APPROVED".equalsIgnoreCase(ph.getVerificationStatus()) && !ph.isSuspended();
        }
        CastingCompany c = req.getCompany();
        return c != null && "Approved".equalsIgnoreCase(c.getAccountStatus()) && !"Suspended".equalsIgnoreCase(c.getAccountSuspension());
    }

    private ProductionCoordinationRequest findByIdForRequester(Long requestId, RequesterContext ctx) {
        if (ctx.isProductionHouse()) {
            return coordRepo.findByIdAndProductionHouseId(requestId, ctx.entityId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        }
        return coordRepo.findByIdAndCompanyId(requestId, ctx.entityId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
    }

    private void assertOrganizerRequestRole(ProductionCoordinationRequest req, String expectedRole) {
        if (notBlank(expectedRole) && !expectedRole.equalsIgnoreCase(requesterRoleOf(req))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found.");
        }
    }

    private void notifyRequester(ProductionCoordinationRequest req, String title, String message, String type) {
        if (req == null) return;
        if ("PRODUCTION_HOUSE".equals(requesterRoleOf(req)) && req.getProductionHouse() != null) {
            if (productionHouseVerificationService != null) {
                productionHouseVerificationService.notifyProductionHouse(
                        req.getProductionHouse(),
                        title,
                        message,
                        notBlank(type) ? type : "PRODUCTION_COORDINATION_UPDATE",
                        req.getId()
                );
            }
            return;
        }
        if (req.getCompany() != null) {
            companyNotificationService.notifyCompany(req.getCompany().getId(), req.getCompany().getCompanyEmail(), title, message);
        }
    }

    @Transactional
    public List<Map<String, Object>> searchEventManagers(String q, String city) {
        autoCompleteExpiredCoordinationRequests();
        String qF = str(q).toLowerCase(Locale.ROOT);
        String cF = str(city).toLowerCase(Locale.ROOT);
        Map<Long, OrganizerProfile> orgByUserId = organizerProfileRepo.findAll().stream()
                .filter(p -> p.getUserAccount() != null)
                .collect(Collectors.toMap(p -> p.getUserAccount().getId(), p -> p, (a, b) -> a));

        List<UserAccount> accounts = userRepo.findByRoleInOrderByIdDesc(List.of(UserRole.EVENT_MANAGEMENT)).stream()
                .filter(u -> !u.isSuspended() && u.getVerificationStatus() != VerificationStatus.REJECTED)
                .toList();
        Map<Long, List<PartnerWorkReview>> reviewsByPartner = partnerReviewRepo
                .findByPartnerUserIdIn(accounts.stream().map(UserAccount::getId).toList()).stream()
                .collect(Collectors.groupingBy(PartnerWorkReview::getPartnerUserId));

        return accounts.stream()
                .map(u -> {
                    OrganizerProfile prof = orgByUserId.get(u.getId());
                    List<PartnerWorkReview> revs = reviewsByPartner.getOrDefault(u.getId(), List.of());
                    Map<String, Object> stats = computePartnerRatingStats(revs);
                    List<Event> orgEvents = eventRepo.findByOrganizerOrderByIdDesc(u);
                    List<Event> activeEvents = orgEvents.stream()
                            .filter(e -> !"CANCELLED".equalsIgnoreCase(e.getStatus()) && !"DRAFT".equalsIgnoreCase(e.getStatus()))
                            .toList();
                    Map<Long, List<Map<String, Object>>> bookedSlotsByEvent = loadBookedSlotsByEventIds(
                            activeEvents.stream().map(Event::getId).toList());
                    List<Map<String, Object>> hostedEvents = activeEvents.stream()
                            .map(e -> {
                                List<Map<String, Object>> slots = bookedSlotsByEvent.getOrDefault(e.getId(), List.of());
                                Map<String, Object> em = new LinkedHashMap<>();
                                em.put("eventId", e.getId());
                                em.put("eventName", e.getEventName());
                                em.put("eventType", e.getEventType());
                                em.put("city", e.getCity());
                                em.put("eventDate", e.getEventDate() != null ? e.getEventDate().toString() : "");
                                em.put("status", e.getStatus());
                                em.put("imageUrl", EventManagementService.resolveCoverUrl(e));
                                em.put("photos", EventManagementService.toPhotoUrls(e));
                                em.put("videos", EventManagementService.toVideoUrls(e));
                                em.put("customerUpdateInfo", EventManagementService.extractCustomerUpdateInfo(e));
                                em.put("bookedSlots", slots);
                                em.put("hasActiveBookings", !slots.isEmpty());
                                return em;
                            }).toList();
                    int eventsCount = orgEvents.size();
                    int postsCount = (int) eventPostRepo.findByOrganizerOrderByIdDesc(u).stream()
                            .filter(p -> p.getEventDate() == null || !p.getEventDate().isBefore(LocalDate.now()))
                            .count();
                    String logoUrl = prof != null && notBlank(prof.getLogoFileName())
                            ? "/api/organizer/media/" + prof.getLogoFileName()
                            : (prof != null && notBlank(prof.getCoverImageFileName())
                                ? "/api/organizer/media/" + prof.getCoverImageFileName() : null);
                    String coverUrl = prof != null && notBlank(prof.getCoverImageFileName())
                            ? "/api/organizer/media/" + prof.getCoverImageFileName() : null;

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("userId", u.getId());
                    m.put("fullName", u.getFullName());
                    m.put("companyName", prof != null && notBlank(prof.getCompanyName()) ? prof.getCompanyName()
                            : nonBlank(u.getOrganizationName(), u.getFullName()));
                    m.put("specialization", prof != null ? nonBlank(prof.getSpecialization(), "Film & Live Production") : "Film & Live Production");
                    m.put("city", prof != null && notBlank(prof.getCity()) ? prof.getCity() : nonBlank(u.getCity(), ""));
                    m.put("email", u.getEmail());
                    m.put("phone", prof != null && notBlank(prof.getContactNumber()) ? prof.getContactNumber() : nonBlank(u.getPhone(), ""));
                    m.put("bio", prof != null && notBlank(prof.getBio()) ? prof.getBio() : nonBlank(u.getPortfolioOrBio(), ""));
                    m.put("aboutUs", prof != null ? nonBlank(prof.getAboutUs(), "") : "");
                    m.put("website", prof != null ? nonBlank(prof.getWebsite(), "") : "");
                    m.put("logoUrl", logoUrl);
                    m.put("coverImageUrl", coverUrl);
                    m.put("eventsCount", eventsCount);
                    m.put("hostedEventsCount", hostedEvents.size());
                    m.put("hostedEvents", hostedEvents);
                    m.put("postsCount", postsCount);
                    m.put("worksCount", eventsCount + postsCount);
                    m.put("avgRating", stats.get("avgRating"));
                    m.put("ratingCount", stats.get("ratingCount"));
                    m.put("commentCount", stats.get("commentCount"));
                    m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
                    return m;
                })
                .filter(m -> {
                    if (qF.isBlank()) return true;
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> hList = (List<Map<String, Object>>) m.get("hostedEvents");
                    String evNames = hList == null ? "" : hList.stream()
                            .map(x -> str(x.get("eventName")) + " " + str(x.get("eventType")))
                            .collect(Collectors.joining(" "));
                    return (m.get("fullName") + " " + m.get("companyName") + " " + m.get("specialization") + " " + m.get("bio") + " " + evNames)
                            .toLowerCase(Locale.ROOT).contains(qF);
                })
                .filter(m -> cF.isBlank() || String.valueOf(m.get("city")).toLowerCase(Locale.ROOT).contains(cF))
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> listHostedEvents(String q, String city, String eventType, Long companyUserId) {
        autoCompleteExpiredCoordinationRequests();
        String qF = str(q).toLowerCase(Locale.ROOT);
        String cF = str(city).toLowerCase(Locale.ROOT);
        String tF = str(eventType).toLowerCase(Locale.ROOT);

        Map<Long, OrganizerProfile> orgByUserId = organizerProfileRepo.findAll().stream()
                .filter(p -> p.getUserAccount() != null)
                .collect(Collectors.toMap(p -> p.getUserAccount().getId(), p -> p, (a, b) -> a));

        List<UserAccount> managers = userRepo.findByRoleInOrderByIdDesc(List.of(UserRole.EVENT_MANAGEMENT)).stream()
                .filter(u -> !u.isSuspended() && u.getVerificationStatus() != VerificationStatus.REJECTED)
                .filter(u -> companyUserId == null || companyUserId.equals(u.getId()))
                .toList();

        Map<Long, List<PartnerWorkReview>> reviewsByPartner = partnerReviewRepo
                .findByPartnerUserIdIn(managers.stream().map(UserAccount::getId).toList()).stream()
                .collect(Collectors.groupingBy(PartnerWorkReview::getPartnerUserId));

        List<Map<String, Object>> out = new ArrayList<>();
        List<Event> matchedEvents = new ArrayList<>();
        Map<Long, UserAccount> managerByEventId = new HashMap<>();
        Map<Long, OrganizerProfile> profByManagerId = new HashMap<>();
        Map<Long, Map<String, Object>> statsByManagerId = new HashMap<>();
        Map<Long, String> companyNameByManagerId = new HashMap<>();
        Map<Long, String> logoUrlByManagerId = new HashMap<>();

        for (UserAccount u : managers) {
            OrganizerProfile prof = orgByUserId.get(u.getId());
            Map<String, Object> stats = computePartnerRatingStats(reviewsByPartner.getOrDefault(u.getId(), List.of()));
            String companyName = prof != null && notBlank(prof.getCompanyName()) ? prof.getCompanyName()
                    : nonBlank(u.getOrganizationName(), u.getFullName());
            String logoUrl = prof != null && notBlank(prof.getLogoFileName())
                    ? "/api/organizer/media/" + prof.getLogoFileName()
                    : (prof != null && notBlank(prof.getCoverImageFileName())
                        ? "/api/organizer/media/" + prof.getCoverImageFileName() : null);

            profByManagerId.put(u.getId(), prof);
            statsByManagerId.put(u.getId(), stats);
            companyNameByManagerId.put(u.getId(), companyName);
            logoUrlByManagerId.put(u.getId(), logoUrl);

            for (Event e : eventRepo.findByOrganizerOrderByIdDesc(u)) {
                if ("CANCELLED".equalsIgnoreCase(e.getStatus()) || "DRAFT".equalsIgnoreCase(e.getStatus())) continue;
                String evCity = nonBlank(e.getCity(), prof != null ? nonBlank(prof.getCity(), u.getCity()) : "");
                if (!cF.isBlank() && !evCity.toLowerCase(Locale.ROOT).contains(cF)) continue;
                if (!tF.isBlank() && !"all".equals(tF) && !str(e.getEventType()).toLowerCase(Locale.ROOT).contains(tF)) continue;
                String hay = (str(e.getEventName()) + " " + str(e.getEventType()) + " " + str(e.getDescription())
                        + " " + companyName + " " + str(u.getFullName())).toLowerCase(Locale.ROOT);
                if (!qF.isBlank() && !hay.contains(qF)) continue;

                matchedEvents.add(e);
                managerByEventId.put(e.getId(), u);
            }
        }

        Map<Long, List<Map<String, Object>>> bookedSlotsByEvent = loadBookedSlotsByEventIds(
                matchedEvents.stream().map(Event::getId).toList());

        for (Event e : matchedEvents) {
            UserAccount u = managerByEventId.get(e.getId());
            OrganizerProfile prof = profByManagerId.get(u.getId());
            Map<String, Object> stats = statsByManagerId.get(u.getId());
            String companyName = companyNameByManagerId.get(u.getId());
            String logoUrl = logoUrlByManagerId.get(u.getId());
            String evCity = nonBlank(e.getCity(), prof != null ? nonBlank(prof.getCity(), u.getCity()) : "");
            List<Map<String, Object>> slots = bookedSlotsByEvent.getOrDefault(e.getId(), List.of());

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("eventId", e.getId());
            m.put("eventName", e.getEventName());
            m.put("eventType", e.getEventType());
            m.put("city", evCity);
            m.put("address", nonBlank(e.getAddress(), nonBlank(e.getArea(), evCity)));
            m.put("eventDate", e.getEventDate() != null ? e.getEventDate().toString() : "");
            m.put("startTime", nonBlank(e.getStartTime(), ""));
            m.put("endTime", nonBlank(e.getEndTime(), ""));
            m.put("expectedGuests", e.getExpectedGuests());
            m.put("budget", e.getBudget());
            m.put("status", e.getStatus());
            m.put("description", nonBlank(e.getDescription(), ""));
            m.put("imageUrl", EventManagementService.resolveCoverUrl(e));
            m.put("photos", EventManagementService.toPhotoUrls(e));
            m.put("videos", EventManagementService.toVideoUrls(e));
            m.put("customerUpdateInfo", EventManagementService.extractCustomerUpdateInfo(e));
            m.put("organizerUserId", u.getId());
            m.put("organizerName", u.getFullName());
            m.put("companyName", companyName);
            m.put("specialization", prof != null ? nonBlank(prof.getSpecialization(), "Film & Live Production") : "Film & Live Production");
            m.put("logoUrl", logoUrl);
            m.put("avgRating", stats.get("avgRating"));
            m.put("ratingCount", stats.get("ratingCount"));
            m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
            m.put("bookedSlots", slots);
            m.put("hasActiveBookings", !slots.isEmpty());
            out.add(m);
        }
        return out;
    }

    @Transactional
    public List<Map<String, Object>> getHostedEventAvailability(Long eventId, LocalDate start, LocalDate end) {
        autoCompleteExpiredCoordinationRequests();
        Event ev = eventRepo.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hosted event not found."));
        LocalDate from = start != null ? start : LocalDate.now().withDayOfMonth(1);
        LocalDate to = end != null ? end : from.plusMonths(3);
        Map<LocalDate, Map<String, Object>> byDate = new LinkedHashMap<>();
        List<ProductionCoordinationRequest> active = coordRepo.findByHostedEventIdAndStatusIn(ev.getId(), ACTIVE_BOOKED_STATUSES);
        for (ProductionCoordinationRequest r : active) {
            for (DateRange dr : extractRequestRanges(r)) {
                LocalDate cur = dr.startDate().isBefore(from) ? from : dr.startDate();
                LocalDate limit = dr.effectiveEnd().isAfter(to) ? to : dr.effectiveEnd();
                while (!cur.isAfter(limit)) {
                    byDate.put(cur, Map.of(
                            "date", cur.toString(),
                            "status", "BOOKED",
                            "note", "Booked (" + r.getRequestCode() + ")"
                    ));
                    cur = cur.plusDays(1);
                }
            }
        }
        return byDate.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .toList();
    }

    @Transactional
    public Map<String, Object> createEventCoordinationRequest(CastingCompany company, Map<String, Object> body) {
        return createEventCoordinationRequestInternal(RequesterContext.of(company), body);
    }

    @Transactional
    public Map<String, Object> createEventCoordinationRequest(ProductionHouse ph, Map<String, Object> body) {
        if (productionHouseVerificationService != null && ph != null && ph.getUserAccount() != null) {
            productionHouseVerificationService.requireApprovedProductionHouse(ph.getUserAccount());
        } else if (ph == null || !"APPROVED".equalsIgnoreCase(ph.getVerificationStatus()) || ph.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Verified Production Companies can send Event requests.");
        }
        return createEventCoordinationRequestInternal(RequesterContext.of(ph), body);
    }

    private Map<String, Object> createEventCoordinationRequestInternal(RequesterContext ctx, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        Long projectId = parseLong(body.get("projectId"));
        Long eventId = parseLong(body.get("eventId"));
        Long managerUserId = parseLong(body.get("eventManagerUserId"));
        if (projectId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectId is required.");
        }
        CastingProject castingProject = null;
        ProductionProject productionProject = null;
        String projTitle;
        String projType;
        String projGenre;
        String projDetails;
        LocalDate projShootStart;
        LocalDate projShootEnd = null;
        String projLocFallback = ctx.city();

        if (ctx.isProductionHouse()) {
            if (productionProjectRepo == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Production project repository unavailable.");
            }
            productionProject = productionProjectRepo.findByIdAndProductionHouseId(projectId, ctx.entityId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found for your production company."));
            projTitle = productionProject.getProjectTitle();
            projType = productionProject.getProjectType();
            projGenre = nonBlank(productionProject.getGenre(), "");
            projDetails = nonBlank(productionProject.getProjectDetails(), nonBlank(productionProject.getLogline(), ""));
            projShootStart = productionProject.getShootingStartDate();
        } else {
            castingProject = projectRepo.findByIdAndCompanyId(projectId, ctx.entityId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found for your casting company."));
            projTitle = castingProject.getProjectTitle();
            projType = castingProject.getProjectType();
            projGenre = nonBlank(castingProject.getGenre(), "");
            projDetails = nonBlank(castingProject.getProjectDetails(), "");
            projShootStart = castingProject.getShootingStartDate();
            projShootEnd = castingProject.getShootingEndDate();
            projLocFallback = nonBlank(castingProject.getLocation(), ctx.city());
        }

        Event hostedEvent = null;
        if (eventId != null) {
            hostedEvent = eventRepo.findById(eventId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hosted event not found."));
            if ("CANCELLED".equalsIgnoreCase(hostedEvent.getStatus()) || "DRAFT".equalsIgnoreCase(hostedEvent.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected event is not currently hosted.");
            }
            if (managerUserId == null) {
                managerUserId = hostedEvent.getOrganizer().getId();
            } else if (!managerUserId.equals(hostedEvent.getOrganizer().getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected event does not belong to the specified Event Management Company.");
            }
        }
        if (managerUserId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a hosted event first.");
        }
        UserAccount manager = userRepo.findById(managerUserId)
                .filter(u -> u.getRole() == UserRole.EVENT_MANAGEMENT && !u.isSuspended())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event Manager account not found."));

        if (hostedEvent == null) {
            boolean hasHosted = eventRepo.findByOrganizerOrderByIdDesc(manager).stream()
                    .anyMatch(e -> !"CANCELLED".equalsIgnoreCase(e.getStatus()) && !"DRAFT".equalsIgnoreCase(e.getStatus()));
            if (Boolean.TRUE.equals(body.get("requireHostedEvent")) || hasHosted) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a hosted event to send this request.");
            }
        }

        ProductionCoordinationRequest req = new ProductionCoordinationRequest();
        req.setRequestCode("PCR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        req.setRequesterRole(ctx.role());
        req.setProject(castingProject);
        req.setCompany(ctx.castingCompany());
        req.setProductionProject(productionProject);
        req.setProductionHouse(ctx.productionHouse());
        req.setEventManager(manager);
        req.setHostedEvent(hostedEvent);
        String reqType = nonBlank(str(body.get("requestType")), "Shooting Arrangement");
        if (reqType.length() > 80) {
            reqType = reqType.substring(0, 80);
        }
        req.setRequestType(reqType);
        String defaultTitle = (hostedEvent != null ? hostedEvent.getEventName() + " — " : "") + projTitle + " (" + req.getRequestType() + ")";
        String resolvedTitle = nonBlank(str(body.get("title")), defaultTitle);
        if (resolvedTitle.length() > 200) {
            resolvedTitle = resolvedTitle.substring(0, 200);
        }
        req.setTitle(resolvedTitle);
        req.setProjectDetailsSnapshot(nonBlank(str(body.get("projectDetailsSnapshot")),
                projTitle + " (" + projType + ", " + projGenre + ") — " + projDetails));
        req.setRequirements(str(body.get("requirements")));

        String rawLocType = str(body.get("locationType")).toUpperCase(Locale.ROOT);
        String resolvedLocType = null;
        if ("OUR_LAND".equals(rawLocType) || "OUR LAND".equals(rawLocType)) {
            resolvedLocType = "OUR_LAND";
        } else if ("EVENT_OWN_LOCATION".equals(rawLocType) || "YOUR_EVENT_OWN_LOCATION".equals(rawLocType) || "EVENT_SIDE".equals(rawLocType)) {
            resolvedLocType = "EVENT_OWN_LOCATION";
        }
        req.setLocationType(resolvedLocType);

        String rawLocation = str(body.get("location"));
        if ("OUR_LAND".equals(resolvedLocType)) {
            if (!notBlank(rawLocation)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        ctx.isProductionHouse() ? "Please enter your production company's decided location." : "Please enter your casting company's decided location.");
            }
            req.setLocation(rawLocation.length() > 180 ? rawLocation.substring(0, 180) : rawLocation);
        } else if ("EVENT_OWN_LOCATION".equals(resolvedLocType)) {
            String cityPrefix = (hostedEvent != null && notBlank(hostedEvent.getCity())) ? hostedEvent.getCity() + " — " : "";
            String locText = cityPrefix + "Requested Event Manager to share location";
            req.setLocation(locText.length() > 180 ? locText.substring(0, 180) : locText);
        } else {
            String fallbackLoc = nonBlank(rawLocation,
                    hostedEvent != null ? nonBlank(hostedEvent.getCity(), ctx.city()) : projLocFallback);
            req.setLocation(fallbackLoc != null && fallbackLoc.length() > 180 ? fallbackLoc.substring(0, 180) : fallbackLoc);
        }
        req.setVenueRequirements(str(body.get("venueRequirements")));
        req.setMeetingLinkOrPlace(str(body.get("meetingLinkOrPlace")));

        String startStr = str(body.get("shootingStartDate"));
        LocalDate fallbackStart = !startStr.isBlank() ? LocalDate.parse(startStr)
                : (hostedEvent != null && hostedEvent.getEventDate() != null ? hostedEvent.getEventDate() : projShootStart);
        String endStr = str(body.get("shootingEndDate"));
        LocalDate fallbackEnd = !endStr.isBlank() ? LocalDate.parse(endStr) : projShootEnd;
        if (fallbackStart != null && fallbackEnd != null && fallbackEnd.isBefore(fallbackStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Shooting End Date cannot be before Shooting Start Date.");
        }
        List<DateRange> requestedRanges;
        try {
            requestedRanges = DateRangeHelper.parseFromBody(body.get("dateRanges"), fallbackStart, fallbackEnd);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        if (!requestedRanges.isEmpty()) {
            req.setDateRangesJson(DateRangeHelper.toJson(requestedRanges));
            req.setShootingStartDate(DateRangeHelper.minStart(requestedRanges, fallbackStart));
            req.setShootingEndDate(DateRangeHelper.maxEnd(requestedRanges, fallbackEnd));
        } else {
            req.setShootingStartDate(fallbackStart);
            req.setShootingEndDate(fallbackEnd);
        }
        ensureHostedEventSlotAvailable(hostedEvent, extractRequestRanges(req), null);
        String meetStr = str(body.get("meetingScheduledAt"));
        if (!meetStr.isBlank()) {
            req.setMeetingScheduledAt(LocalDateTime.parse(meetStr));
        }

        req.setStatus("PENDING");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        ProductionCoordinationRequest saved = coordRepo.save(req);

        String targetLabel = hostedEvent != null ? " for hosted event '" + hostedEvent.getEventName() + "'" : "";
        String locNotifSuffix = "EVENT_OWN_LOCATION".equals(saved.getLocationType())
                ? " [Location Type: Your Event Own Location — Please share location with " + ctx.requesterTypeLabel() + "]"
                : ("OUR_LAND".equals(saved.getLocationType())
                        ? " [Location Type: Our Land — " + saved.getLocation() + "]"
                        : "");
        String notifTitle = ctx.isProductionHouse()
                ? "New Production Request: " + projTitle
                : "New Production Coordination Request: " + projTitle;
        String notifType = ctx.isProductionHouse() ? "PRODUCTION_COORDINATION" : "CASTING_COORDINATION";
        vendorNotificationRepo.save(new VendorNotification(
                manager,
                notifTitle,
                ctx.displayName() + " (" + ctx.requesterTypeLabel() + ") sent a " + saved.getRequestType() + " request" + targetLabel + " (" + saved.getRequestCode() + ")." + locNotifSuffix,
                notifType,
                saved.getId()
        ));
        notifyRequester(saved,
                "Event Coordination Request Sent",
                "Sent " + saved.getRequestType() + " request" + targetLabel + " to " + manager.getFullName() + " for '" + projTitle + "'.",
                "EVENT_COORD_SENT");

        return toCoordMap(saved);
    }

    @Transactional
    public List<Map<String, Object>> listCompanyEventRequests(CastingCompany company, Long projectId, String status) {
        autoCompleteExpiredCoordinationRequests();
        return coordRepo.findByCompanyIdOrderByCreatedAtDescIdDesc(company.getId()).stream()
                .filter(r -> projectId == null || (r.getProject() != null && projectId.equals(r.getProject().getId())))
                .filter(r -> !notBlank(status) || "ALL".equalsIgnoreCase(status) || status.equalsIgnoreCase(r.getStatus()))
                .map(this::toCoordMap)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> listCompanyEventRequests(ProductionHouse ph, Long projectId, String status) {
        autoCompleteExpiredCoordinationRequests();
        return coordRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).stream()
                .filter(r -> projectId == null || (r.getProductionProject() != null && projectId.equals(r.getProductionProject().getId())))
                .filter(r -> !notBlank(status) || "ALL".equalsIgnoreCase(status) || status.equalsIgnoreCase(r.getStatus()))
                .map(this::toCoordMap)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> listOrganizerEventRequests(UserAccount organizer) {
        return listOrganizerEventRequests(organizer, null);
    }

    @Transactional
    public List<Map<String, Object>> listOrganizerEventRequests(UserAccount organizer, String requesterRoleFilter) {
        autoCompleteExpiredCoordinationRequests();
        String rf = notBlank(requesterRoleFilter) ? requesterRoleFilter.trim().toUpperCase(Locale.ROOT) : null;
        return coordRepo.findByEventManagerIdOrderByCreatedAtDescIdDesc(organizer.getId()).stream()
                .filter(r -> rf == null || rf.equalsIgnoreCase(requesterRoleOf(r)))
                .map(this::toCoordMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> updateEventRequestStatusAsCompany(CastingCompany company, Long requestId, Map<String, Object> body) {
        return updateEventRequestStatusInternal(RequesterContext.of(company), requestId, body);
    }

    @Transactional
    public Map<String, Object> updateEventRequestStatusAsCompany(ProductionHouse ph, Long requestId, Map<String, Object> body) {
        return updateEventRequestStatusInternal(RequesterContext.of(ph), requestId, body);
    }

    private Map<String, Object> updateEventRequestStatusInternal(RequesterContext ctx, Long requestId, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = findByIdForRequester(requestId, ctx);
        String nextStatus = str(body.get("status")).toUpperCase(Locale.ROOT);
        if (notBlank(nextStatus) && Set.of("PENDING", "QUOTED", "ACCEPTED", "IN_PROGRESS", "REJECTED", "COMPLETED", "CANCELLED").contains(nextStatus)) {
            if ("ACCEPTED".equals(nextStatus) && !hasPaidRequiredAdvance(req)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Advance payment is required before accepting this coordination request.");
            }
            if (ACTIVE_BOOKED_STATUSES.contains(nextStatus)) {
                ensureHostedEventSlotAvailable(req.getHostedEvent(), extractRequestRanges(req), req.getId());
                if ("ACCEPTED".equals(nextStatus) && req.getAcceptedAt() == null) {
                    req.setAcceptedAt(LocalDateTime.now());
                }
            } else if ("COMPLETED".equals(nextStatus) && !"COMPLETED".equalsIgnoreCase(req.getStatus())) {
                String curStatus = req.getStatus() == null ? "PENDING" : req.getStatus().toUpperCase(Locale.ROOT);
                if (!Set.of("ACCEPTED", "IN_PROGRESS").contains(curStatus)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Coordination request must be accepted before marking it completed.");
                }
                BigDecimal total = req.getGrandTotal() != null ? req.getGrandTotal() : BigDecimal.ZERO;
                BigDecimal paid = req.getPaidAmount() != null ? req.getPaidAmount() : BigDecimal.ZERO;
                if (total.compareTo(BigDecimal.ZERO) > 0 && paid.compareTo(total) < 0) {
                    BigDecimal remaining = total.subtract(paid);
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Full balance payment (₹" + remaining.toPlainString() + " remaining) is required before marking this request as COMPLETED.");
                }
                req.setCompletedAt(LocalDateTime.now());
                req.setAutoCompleted(Boolean.FALSE);
            }
            req.setStatus(nextStatus);
        }
        String meetStr = str(body.get("meetingScheduledAt"));
        if (!meetStr.isBlank()) req.setMeetingScheduledAt(LocalDateTime.parse(meetStr));
        if (body.containsKey("meetingLinkOrPlace")) req.setMeetingLinkOrPlace(str(body.get("meetingLinkOrPlace")));
        if (body.containsKey("venueRequirements")) req.setVenueRequirements(str(body.get("venueRequirements")));
        req.setUpdatedAt(LocalDateTime.now());
        ProductionCoordinationRequest saved = coordRepo.save(req);

        vendorNotificationRepo.save(new VendorNotification(
                saved.getEventManager(),
                "Coordination Updated: " + saved.getRequestCode(),
                ctx.displayName() + " (" + ctx.requesterTypeLabel() + ") updated request status to " + saved.getStatus() + ".",
                ctx.isProductionHouse() ? "PRODUCTION_COORDINATION_UPDATE" : "CASTING_COORDINATION_UPDATE",
                saved.getId()
        ));
        return toCoordMap(saved);
    }

    private static final long CANCEL_WINDOW_HOURS = 12L;

    private LocalDateTime resolveCancelWindowStart(ProductionCoordinationRequest req) {
        String st = req.getStatus() == null ? "" : req.getStatus().toUpperCase(Locale.ROOT);
        if ("ACCEPTED".equals(st) || "IN_PROGRESS".equals(st)) {
            if (req.getAcceptedAt() != null) return req.getAcceptedAt();
            if (req.getUpdatedAt() != null) return req.getUpdatedAt();
        }
        return req.getCreatedAt();
    }

    @Transactional
    public Map<String, Object> respondEventRequestAsOrganizer(UserAccount organizer, Long requestId, Map<String, Object> body) {
        return respondEventRequestAsOrganizer(organizer, requestId, null, body);
    }

    @Transactional
    public Map<String, Object> respondEventRequestAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        assertOrganizerRequestRole(req, expectedRequesterRole);
        String action = nonBlank(str(body.get("action")), str(body.get("status"))).toUpperCase(Locale.ROOT);
        String nextStatus = switch (action) {
            case "ACCEPT", "ACCEPTED" -> "ACCEPTED";
            case "REJECT", "DECLINE", "REJECTED" -> "REJECTED";
            case "IN_PROGRESS" -> "IN_PROGRESS";
            case "COMPLETE", "COMPLETED" -> "COMPLETED";
            case "CANCEL", "CANCELLED" -> "CANCELLED";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
        };
        if ("ACCEPTED".equals(nextStatus) && !hasPaidRequiredAdvance(req)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You cannot accept directly without sending a quote and receiving advance payment. Use 'Send Quote' first; once the "
                            + requesterTypeLabel(req) + " pays the advance, the request will be accepted automatically.");
        }
        if ("COMPLETED".equals(nextStatus) && "COMPLETED".equalsIgnoreCase(req.getStatus())) {
            return toCoordMap(req);
        }
        if ("CANCELLED".equals(nextStatus)) {
            String curStatus = req.getStatus() == null ? "" : req.getStatus().toUpperCase(Locale.ROOT);
            if (!Set.of("PENDING", "QUOTED", "ACCEPTED", "IN_PROGRESS").contains(curStatus)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot cancel request with status " + req.getStatus() + ".");
            }
            LocalDateTime windowStart = resolveCancelWindowStart(req);
            if (windowStart != null && LocalDateTime.now().isAfter(windowStart.plusHours(CANCEL_WINDOW_HOURS))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Cancellation is allowed only within 12 hours. The 12-hour cancellation window has expired.");
            }
        }
        if (ACTIVE_BOOKED_STATUSES.contains(nextStatus)) {
            ensureHostedEventSlotAvailable(req.getHostedEvent(), extractRequestRanges(req), req.getId());
        }
        if ("ACCEPTED".equals(nextStatus) && req.getAcceptedAt() == null) {
            req.setAcceptedAt(LocalDateTime.now());
        }
        if ("COMPLETED".equals(nextStatus)) {
            if (!Set.of("PENDING", "QUOTED", "ACCEPTED", "IN_PROGRESS").contains(req.getStatus() == null ? "" : req.getStatus().toUpperCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot mark request with status " + req.getStatus() + " as COMPLETED.");
            }
            req.setCompletedAt(LocalDateTime.now());
            req.setAutoCompleted(Boolean.FALSE);
        }
        if ("REJECTED".equals(nextStatus) && notBlank(req.getQuoteStatus()) && !"NONE".equalsIgnoreCase(req.getQuoteStatus())) {
            req.setQuoteStatus("DECLINED");
        }
        req.setStatus(nextStatus);
        if (body.containsKey("note") || body.containsKey("managerResponseNote") || body.containsKey("responseNote")) {
            req.setManagerResponseNote(nonBlank(str(body.get("note")),
                    nonBlank(str(body.get("managerResponseNote")), str(body.get("responseNote")))));
        }
        String meetStr = str(body.get("meetingScheduledAt"));
        if (!meetStr.isBlank()) req.setMeetingScheduledAt(LocalDateTime.parse(meetStr));
        if (body.containsKey("meetingLinkOrPlace")) req.setMeetingLinkOrPlace(str(body.get("meetingLinkOrPlace")));
        req.setUpdatedAt(LocalDateTime.now());
        ProductionCoordinationRequest saved = coordRepo.save(req);

        String notifMsg = "COMPLETED".equals(nextStatus)
                ? organizer.getFullName() + " marked request " + saved.getRequestCode() + " as COMPLETED. The venue/event slot is now released."
                : organizer.getFullName() + " marked request " + saved.getRequestCode() + " as " + nextStatus + ".";
        notifyRequester(saved, "Event Coordination " + nextStatus, notifMsg, "EVENT_COORD_" + nextStatus);
        return toCoordMap(saved);
    }

    @Transactional
    public Map<String, Object> sendEventQuoteAsOrganizer(UserAccount organizer, Long requestId, Map<String, Object> body) {
        return sendEventQuoteAsOrganizer(organizer, requestId, null, body);
    }

    @Transactional
    public Map<String, Object> sendEventQuoteAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        assertOrganizerRequestRole(req, expectedRequesterRole);
        String curStatus = req.getStatus() == null ? "PENDING" : req.getStatus().toUpperCase(Locale.ROOT);
        if (!Set.of("PENDING", "QUOTED", "ON_HOLD").contains(curStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot send quote for request with status " + req.getStatus() + ".");
        }

        BigDecimal baseAmount = parseDecimal(body.get("quotedAmount"),
                parseDecimal(body.get("unitPrice"), parseDecimal(body.get("amount"), null)));
        if (baseAmount == null || baseAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quoted amount must be greater than zero.");
        }
        BigDecimal tax = parseDecimal(body.get("taxAmount"), BigDecimal.ZERO).max(BigDecimal.ZERO);
        BigDecimal grandTotal = baseAmount.add(tax);
        BigDecimal advance = parseDecimal(body.get("advanceAmount"), null);
        if (advance == null || advance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Advance payment amount must be greater than zero.");
        }
        if (advance.compareTo(grandTotal) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Advance payment (₹" + advance + ") cannot exceed Grand Total (₹" + grandTotal + ").");
        }

        ensureHostedEventSlotAvailable(req.getHostedEvent(), extractRequestRanges(req), req.getId());

        String validStr = str(body.get("validUntil"));
        LocalDate validUntil = notBlank(validStr) ? LocalDate.parse(validStr) : LocalDate.now().plusDays(7);
        String quoteNotes = nonBlank(str(body.get("notes")),
                nonBlank(str(body.get("quoteNotes")), str(body.get("responseNote"))));

        if (body.containsKey("location") && notBlank(str(body.get("location")))) {
            String loc = str(body.get("location"));
            req.setLocation(loc.length() > 180 ? loc.substring(0, 180) : loc);
        }
        String meetStr = str(body.get("meetingScheduledAt"));
        if (!meetStr.isBlank()) {
            req.setMeetingScheduledAt(LocalDateTime.parse(meetStr));
        }
        if (body.containsKey("meetingLinkOrPlace") && notBlank(str(body.get("meetingLinkOrPlace")))) {
            req.setMeetingLinkOrPlace(str(body.get("meetingLinkOrPlace")));
        }

        req.setQuotedAmount(baseAmount);
        req.setTaxAmount(tax);
        req.setGrandTotal(grandTotal);
        req.setAdvanceAmount(advance);
        if (req.getPaidAmount() == null) {
            req.setPaidAmount(BigDecimal.ZERO);
        }
        req.setQuoteStatus("SENT");
        req.setPaymentStatus("PENDING");
        req.setQuoteNotes(quoteNotes);
        if (notBlank(quoteNotes)) {
            req.setManagerResponseNote(quoteNotes);
        }
        req.setQuoteValidUntil(validUntil);
        req.setQuoteSentAt(LocalDateTime.now());
        req.setStatus("QUOTED");
        req.setUpdatedAt(LocalDateTime.now());
        ProductionCoordinationRequest saved = coordRepo.save(req);

        String orgLabel = nonBlank(organizer.getOrganizationName(), organizer.getFullName());
        notifyRequester(saved,
                "Event Quotation Received: " + saved.getRequestCode(),
                orgLabel + " sent a quotation of ₹" + grandTotal.toPlainString()
                        + " (Advance Required: ₹" + advance.toPlainString() + ") for '"
                        + saved.getTitle() + "'. Pay the advance to accept and confirm booking.",
                "EVENT_COORD_QUOTED");
        return toCoordMap(saved);
    }

    @Transactional
    public Map<String, Object> payEventRequestAdvanceAsCompany(CastingCompany company, Long requestId, Map<String, Object> body) {
        return payEventRequestAdvanceInternal(RequesterContext.of(company), requestId, body);
    }

    @Transactional
    public Map<String, Object> payEventRequestAdvanceAsCompany(ProductionHouse ph, Long requestId, Map<String, Object> body) {
        return payEventRequestAdvanceInternal(RequesterContext.of(ph), requestId, body);
    }

    private Map<String, Object> payEventRequestAdvanceInternal(RequesterContext ctx, Long requestId, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = findByIdForRequester(requestId, ctx);
        String curStatus = req.getStatus() == null ? "PENDING" : req.getStatus().toUpperCase(Locale.ROOT);
        if (Set.of("REJECTED", "CANCELLED").contains(curStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot pay for coordination request with status " + req.getStatus() + ".");
        }
        if (req.getQuoteSentAt() == null || req.getGrandTotal() == null || req.getGrandTotal().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Event Manager has not sent a quotation yet.");
        }

        BigDecimal payNow = parseDecimal(body.get("advancePaidAmount"),
                parseDecimal(body.get("paidAmount"), parseDecimal(body.get("amount"), BigDecimal.ZERO)));
        if (payNow == null || payNow.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be greater than zero.");
        }

        BigDecimal alreadyPaid = req.getPaidAmount() != null ? req.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal cumulativePaid = alreadyPaid.add(payNow);
        if (cumulativePaid.compareTo(req.getGrandTotal()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Total paid amount cannot exceed Grand Total (₹" + req.getGrandTotal() + ").");
        }

        BigDecimal requiredAdvance = req.getAdvanceAmount() != null ? req.getAdvanceAmount() : BigDecimal.ZERO;
        boolean newlyAccepted = !"ACCEPTED".equals(curStatus) && !"IN_PROGRESS".equals(curStatus) && !"COMPLETED".equals(curStatus);
        if (newlyAccepted) {
            if (cumulativePaid.compareTo(requiredAdvance) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Minimum advance payment of ₹" + requiredAdvance + " is required to accept this request.");
            }
            ensureHostedEventSlotAvailable(req.getHostedEvent(), extractRequestRanges(req), req.getId());
            req.setStatus("ACCEPTED");
            req.setQuoteStatus("ACCEPTED");
            if (req.getAcceptedAt() == null) {
                req.setAcceptedAt(LocalDateTime.now());
            }
            if (req.getAdvancePaidAt() == null) {
                req.setAdvancePaidAt(LocalDateTime.now());
            }
        }

        String paymentMethod = nonBlank(str(body.get("paymentMethod")), "RAZORPAY").toUpperCase(Locale.ROOT);
        String rzpPaymentId = str(body.get("razorpayPaymentId"));
        String rzpOrderId = str(body.get("razorpayOrderId"));
        String note = str(body.get("note"));

        String payStatus = cumulativePaid.compareTo(req.getGrandTotal()) >= 0
                ? "PAID"
                : "PARTIALLY_PAID";

        req.setPaidAmount(cumulativePaid);
        req.setPaymentStatus(payStatus);
        req.setPaymentMethod(paymentMethod);
        if (notBlank(rzpPaymentId)) req.setRazorpayPaymentId(rzpPaymentId);
        if (notBlank(rzpOrderId)) req.setRazorpayOrderId(rzpOrderId);
        req.setUpdatedAt(LocalDateTime.now());
        ProductionCoordinationRequest saved = coordRepo.save(req);

        UserAccount requesterUser = resolveRequesterUserAccount(ctx);
        List<Map<String, Object>> existingPayRecs = platformPaymentService.listForUser(requesterUser, "EVENT_COORDINATION", saved.getId());
        String desc = "Event coordination " + saved.getRequestCode()
                + (notBlank(rzpPaymentId) ? " [Razorpay: " + rzpPaymentId + "]" : "")
                + (notBlank(note) ? " — " + note : "");
        if (existingPayRecs.isEmpty()) {
            Map<String, Object> payBody = new LinkedHashMap<>();
            payBody.put("relatedModule", "EVENT_COORDINATION");
            payBody.put("relatedRecordId", saved.getId());
            payBody.put("payerId", requesterUser.getId());
            payBody.put("receiverId", saved.getEventManager().getId());
            payBody.put("totalAmount", saved.getGrandTotal());
            payBody.put("advanceAmount", requiredAdvance);
            payBody.put("paidAmount", cumulativePaid);
            payBody.put("paymentMethod", paymentMethod);
            payBody.put("paymentStatus", payStatus);
            payBody.put("description", desc.length() > 500 ? desc.substring(0, 500) : desc);
            platformPaymentService.createRecord(requesterUser, payBody);
        } else {
            Long recId = parseLong(existingPayRecs.get(0).get("id"));
            if (recId != null) {
                Map<String, Object> updBody = new LinkedHashMap<>();
                updBody.put("paidAmount", cumulativePaid);
                updBody.put("paymentMethod", paymentMethod);
                updBody.put("paymentStatus", payStatus);
                updBody.put("description", desc.length() > 500 ? desc.substring(0, 500) : desc);
                platformPaymentService.updatePaymentStatus(requesterUser, recId, updBody);
            }
        }

        vendorNotificationRepo.save(new VendorNotification(
                saved.getEventManager(),
                newlyAccepted ? "Advance Paid & Request Accepted: " + saved.getRequestCode() : "Balance Payment Received: " + saved.getRequestCode(),
                ctx.displayName() + " (" + ctx.requesterTypeLabel() + ") paid ₹" + payNow.toPlainString() + " via " + paymentMethod
                        + " (Total Paid: ₹" + cumulativePaid.toPlainString() + " / ₹" + saved.getGrandTotal().toPlainString() + ")."
                        + (newlyAccepted ? " Request is now ACCEPTED." : ""),
                ctx.isProductionHouse() ? "PRODUCTION_COORDINATION_PAYMENT" : "CASTING_COORDINATION_PAYMENT",
                saved.getId()
        ));
        notifyRequester(saved,
                newlyAccepted ? "Advance Paid & Event Request Accepted: " + saved.getRequestCode() : "Event Payment Recorded: " + saved.getRequestCode(),
                "Paid ₹" + payNow.toPlainString() + " to " + nonBlank(saved.getEventManager().getOrganizationName(), saved.getEventManager().getFullName())
                        + " for " + saved.getRequestCode() + ". Status: " + saved.getStatus() + ".",
                "EVENT_COORD_PAYMENT");

        return toCoordMap(saved);
    }

    private boolean hasPaidRequiredAdvance(ProductionCoordinationRequest req) {
        if (req == null || req.getQuoteSentAt() == null) return false;
        BigDecimal paid = req.getPaidAmount() != null ? req.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal adv = req.getAdvanceAmount() != null ? req.getAdvanceAmount() : BigDecimal.ZERO;
        return paid.compareTo(BigDecimal.ZERO) > 0 && paid.compareTo(adv) >= 0;
    }

    @Transactional
    public Map<String, Object> deleteEventRequestAsOrganizer(UserAccount organizer, Long requestId) {
        return deleteEventRequestAsOrganizer(organizer, requestId, null);
    }

    @Transactional
    public Map<String, Object> deleteEventRequestAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        assertOrganizerRequestRole(req, expectedRequesterRole);
        String reqCode = req.getRequestCode();
        coordMsgRepo.deleteByRequestId(req.getId());
        coordRepo.delete(req);
        return Map.of("deleted", true, "id", requestId, "requestCode", reqCode);
    }

    @Transactional
    public Map<String, Object> uploadCoordinationDocument(CastingCompany company, UserAccount organizer, Long requestId, MultipartFile file) {
        return uploadCoordinationDocumentInternal(company != null ? RequesterContext.of(company) : null, organizer, requestId, null, file);
    }

    @Transactional
    public Map<String, Object> uploadCoordinationDocument(ProductionHouse ph, UserAccount organizer, Long requestId, MultipartFile file) {
        return uploadCoordinationDocumentInternal(ph != null ? RequesterContext.of(ph) : null, organizer, requestId, null, file);
    }

    @Transactional
    public Map<String, Object> uploadCoordinationDocumentAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole, MultipartFile file) {
        return uploadCoordinationDocumentInternal(null, organizer, requestId, expectedRequesterRole, file);
    }

    private Map<String, Object> uploadCoordinationDocumentInternal(RequesterContext ctx, UserAccount organizer, Long requestId, String expectedRequesterRole, MultipartFile file) {
        ProductionCoordinationRequest req = ctx != null
                ? findByIdForRequester(requestId, ctx)
                : coordRepo.findByIdAndEventManagerId(requestId, organizer.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
        if (ctx == null) assertOrganizerRequestRole(req, expectedRequesterRole);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document file is required.");
        }
        String url = fileStorage.store(file, "docs");
        List<String> docs = new ArrayList<>(mediaJsonHelper.parsePhotos(req.getSharedDocumentsJson()));
        docs.add(url);
        req.setSharedDocumentsJson(mediaJsonHelper.toPhotosJson(docs));
        req.setUpdatedAt(LocalDateTime.now());
        return toCoordMap(coordRepo.save(req));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCoordinationMessages(CastingCompany company, UserAccount organizer, Long requestId) {
        return listCoordinationMessagesInternal(company != null ? RequesterContext.of(company) : null, organizer, requestId, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCoordinationMessages(ProductionHouse ph, UserAccount organizer, Long requestId) {
        return listCoordinationMessagesInternal(ph != null ? RequesterContext.of(ph) : null, organizer, requestId, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCoordinationMessagesAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole) {
        return listCoordinationMessagesInternal(null, organizer, requestId, expectedRequesterRole);
    }

    private List<Map<String, Object>> listCoordinationMessagesInternal(RequesterContext ctx, UserAccount organizer, Long requestId, String expectedRequesterRole) {
        ProductionCoordinationRequest req = ctx != null
                ? findByIdForRequester(requestId, ctx)
                : coordRepo.findByIdAndEventManagerId(requestId, organizer.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
        if (ctx == null) assertOrganizerRequestRole(req, expectedRequesterRole);
        return coordMsgRepo.findByRequestIdOrderBySentAtAscIdAsc(req.getId()).stream()
                .map(this::toCoordMsgMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> postCoordinationMessage(CastingCompany company, UserAccount organizer, Long requestId, Map<String, String> body) {
        return postCoordinationMessageInternal(company != null ? RequesterContext.of(company) : null, organizer, requestId, null, body);
    }

    @Transactional
    public Map<String, Object> postCoordinationMessage(ProductionHouse ph, UserAccount organizer, Long requestId, Map<String, String> body) {
        return postCoordinationMessageInternal(ph != null ? RequesterContext.of(ph) : null, organizer, requestId, null, body);
    }

    @Transactional
    public Map<String, Object> postCoordinationMessageAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole, Map<String, String> body) {
        return postCoordinationMessageInternal(null, organizer, requestId, expectedRequesterRole, body);
    }

    private Map<String, Object> postCoordinationMessageInternal(RequesterContext ctx, UserAccount organizer, Long requestId, String expectedRequesterRole, Map<String, String> body) {
        ProductionCoordinationRequest req = ctx != null
                ? findByIdForRequester(requestId, ctx)
                : coordRepo.findByIdAndEventManagerId(requestId, organizer.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
        if (ctx == null) assertOrganizerRequestRole(req, expectedRequesterRole);
        String text = nonBlank(str(body.get("messageText")), str(body.get("message")));
        if (text.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "messageText is required.");

        ProductionCoordinationMessage msg = new ProductionCoordinationMessage();
        msg.setRequest(req);
        if (ctx != null) {
            UserAccount ru = resolveRequesterUserAccount(ctx);
            msg.setSenderUserId(ru.getId());
            msg.setSenderName(ctx.displayName());
            msg.setSenderRole(ctx.role());
        } else {
            msg.setSenderUserId(organizer.getId());
            msg.setSenderName(organizer.getFullName());
            msg.setSenderRole("EVENT_MANAGEMENT");
        }
        msg.setMessageText(text);
        msg.setAttachmentUrl(str(body.get("attachmentUrl")));
        msg.setSentAt(LocalDateTime.now());
        ProductionCoordinationMessage saved = coordMsgRepo.save(msg);

        if (ctx != null) {
            vendorNotificationRepo.save(new VendorNotification(
                    req.getEventManager(),
                    "Message from " + ctx.displayName() + " (" + ctx.requesterTypeLabel() + " • " + req.getRequestCode() + ")",
                    text,
                    ctx.isProductionHouse() ? "PRODUCTION_COORDINATION_MSG" : "CASTING_COORDINATION_MSG",
                    req.getId()
            ));
        } else {
            notifyRequester(req,
                    "Message from Event Manager (" + req.getRequestCode() + ")",
                    organizer.getFullName() + ": " + text,
                    "EVENT_COORD_MESSAGE");
        }
        return toCoordMsgMap(saved);
    }

    // ==================== 2. VENDOR COORDINATION ====================

    @Transactional
    public UserAccount resolveCastingUserAccount(CastingCompany company) {
        String email = company.getCompanyEmail().trim().toLowerCase(Locale.ROOT);
        return userRepo.findByEmailAndRole(email, UserRole.CASTING).orElseGet(() -> {
            UserAccount acc = new UserAccount(
                    nonBlank(company.getRepresentativeName(), company.getCompanyName()),
                    email,
                    UUID.randomUUID().toString(),
                    UserRole.CASTING
            );
            acc.setOrganizationName(company.getCompanyName());
            acc.setCity(company.getCity());
            acc.setPhone(company.getContactNumber());
            acc.setVerificationStatus(VerificationStatus.APPROVED);
            return userRepo.save(acc);
        });
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchVendors(String category, String city, BigDecimal maxPrice, String q) {
        List<Map<String, Object>> vendors = categoryVendorService.searchServiceVendorsForOrganizer(category, city, maxPrice, q);
        if (vendors.isEmpty()) return vendors;
        List<Long> vendorUserIds = vendors.stream()
                .map(m -> parseLong(m.get("vendorId")))
                .filter(Objects::nonNull)
                .toList();
        Map<Long, List<PartnerWorkReview>> revsByVendor = vendorUserIds.isEmpty() ? Map.of()
                : partnerReviewRepo.findByPartnerUserIdIn(vendorUserIds).stream()
                        .collect(Collectors.groupingBy(PartnerWorkReview::getPartnerUserId));
        return vendors.stream().map(orig -> {
            Map<String, Object> m = new LinkedHashMap<>(orig);
            Long vid = parseLong(m.get("vendorId"));
            Map<String, Object> stats = computePartnerRatingStats(revsByVendor.getOrDefault(vid, List.of()));
            m.put("partnerRating", stats.get("avgRating"));
            m.put("partnerRatingCount", stats.get("ratingCount"));
            m.put("partnerCommentCount", stats.get("commentCount"));
            if (vid != null) {
                userRepo.findById(vid).ifPresent(u -> {
                    m.put("projectsCount", categoryVendorProjectRepo.findByVendorOrderByIdDesc(u).size());
                });
            }
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorServices(String category, String city, BigDecimal maxPrice, Long companyUserId, String q) {
        List<Map<String, Object>> vendors = searchVendors(category, city, null, null);
        String qF = notBlank(q) ? q.trim().toLowerCase(Locale.ROOT) : null;
        String catF = notBlank(category) ? category.trim().toLowerCase(Locale.ROOT) : null;
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> v : vendors) {
            Long vid = parseLong(v.get("vendorId"));
            if (companyUserId != null && !Objects.equals(companyUserId, vid)) continue;
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> svcs = (List<Map<String, Object>>) v.get("services");
            if (svcs == null) continue;
            for (Map<String, Object> s : svcs) {
                BigDecimal price = s.get("price") instanceof BigDecimal bd ? bd
                        : new BigDecimal(String.valueOf(s.getOrDefault("price", "0")));
                if (maxPrice != null && price.compareTo(maxPrice) > 0) continue;
                String svcName = String.valueOf(s.getOrDefault("serviceName", ""));
                String svcCat = String.valueOf(s.getOrDefault("vendorCategory", v.getOrDefault("vendorCategory", "")));
                String svcDesc = String.valueOf(s.getOrDefault("description", ""));
                String loc = String.valueOf(s.getOrDefault("location", v.getOrDefault("city", "")));
                String biz = String.valueOf(v.getOrDefault("businessName", ""));
                if (catF != null && !svcCat.toLowerCase(Locale.ROOT).contains(catF)) continue;
                if (qF != null && !(svcName + " " + svcDesc + " " + biz + " " + loc).toLowerCase(Locale.ROOT).contains(qF)) continue;
                Map<String, Object> row = new LinkedHashMap<>(s);
                row.put("serviceId", s.get("id"));
                row.put("vendorId", vid);
                row.put("businessName", biz);
                row.put("vendorCity", v.getOrDefault("city", ""));
                row.put("logoUrl", v.get("logoUrl"));
                row.put("avgRating", v.getOrDefault("partnerRating", v.getOrDefault("avgRating", 0.0)));
                row.put("ratingCount", v.getOrDefault("partnerRatingCount", v.getOrDefault("reviewCount", 0)));
                out.add(row);
            }
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getServiceVendorAvailability(Long vendorUserId, LocalDate start, LocalDate end) {
        return categoryVendorService.getVendorAvailabilityForPublic(vendorUserId, start, end);
    }

    @Transactional
    public Map<String, Object> sendVendorEnquiry(CastingCompany company, Long vendorId, Map<String, Object> body) {
        return sendVendorEnquiryInternal(RequesterContext.of(company), vendorId, body);
    }

    @Transactional
    public Map<String, Object> sendVendorEnquiry(ProductionHouse ph, Long vendorId, Map<String, Object> body) {
        if (productionHouseVerificationService != null && ph != null && ph.getUserAccount() != null) {
            productionHouseVerificationService.requireApprovedProductionHouse(ph.getUserAccount());
        } else if (ph == null || !"APPROVED".equalsIgnoreCase(ph.getVerificationStatus()) || ph.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Verified Production Companies can send Vendor enquiries.");
        }
        return sendVendorEnquiryInternal(RequesterContext.of(ph), vendorId, body);
    }

    private Map<String, Object> sendVendorEnquiryInternal(RequesterContext ctx, Long vendorId, Map<String, Object> body) {
        UserAccount requesterUser = resolveRequesterUserAccount(ctx);
        Map<String, Object> payload = new LinkedHashMap<>(body);
        Long projectId = parseLong(body.get("projectId"));
        if (projectId != null) {
            if (ctx.isProductionHouse() && productionProjectRepo != null) {
                productionProjectRepo.findByIdAndProductionHouseId(projectId, ctx.entityId()).ifPresent(p -> {
                    payload.putIfAbsent("eventName", p.getProjectTitle());
                    if (!notBlank(str(payload.get("eventDate"))) && p.getShootingStartDate() != null) {
                        payload.put("eventDate", p.getShootingStartDate().toString());
                    }
                });
            } else if (!ctx.isProductionHouse()) {
                projectRepo.findByIdAndCompanyId(projectId, ctx.entityId()).ifPresent(p -> {
                    payload.putIfAbsent("eventName", p.getProjectTitle());
                    if (!notBlank(str(payload.get("eventDate"))) && p.getShootingStartDate() != null) {
                        payload.put("eventDate", p.getShootingStartDate().toString());
                    }
                });
            }
        }
        if (!notBlank(str(payload.get("eventDate")))) {
            payload.put("eventDate", LocalDate.now().plusDays(7).toString());
        }
        payload.putIfAbsent("requestingModule", ctx.role());
        return categoryVendorService.sendServiceVendorEnquiry(requesterUser, vendorId, payload);
    }

    @Transactional
    public List<Map<String, Object>> listVendorBookings(CastingCompany company) {
        return categoryVendorService.listOrganizerServiceBookings(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVendorBookings(ProductionHouse ph) {
        return categoryVendorService.listOrganizerServiceBookings(resolveRequesterUserAccount(RequesterContext.of(ph)));
    }

    @Transactional
    public List<Map<String, Object>> listVendorQuotations(CastingCompany company) {
        return categoryVendorService.listOrganizerServiceQuotations(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVendorQuotations(ProductionHouse ph) {
        return categoryVendorService.listOrganizerServiceQuotations(resolveRequesterUserAccount(RequesterContext.of(ph)));
    }

    @Transactional
    public Map<String, Object> respondVendorQuotation(CastingCompany company, Long quotationId, String action, String note) {
        return categoryVendorService.respondToServiceQuotation(resolveCastingUserAccount(company), quotationId, action, note);
    }

    @Transactional
    public Map<String, Object> respondVendorQuotation(CastingCompany company, Long quotationId, Map<String, Object> body) {
        return categoryVendorService.respondToServiceQuotation(resolveCastingUserAccount(company), quotationId, body);
    }

    @Transactional
    public Map<String, Object> respondVendorQuotation(ProductionHouse ph, Long quotationId, Map<String, Object> body) {
        return categoryVendorService.respondToServiceQuotation(resolveRequesterUserAccount(RequesterContext.of(ph)), quotationId, body);
    }

    @Transactional
    public List<Map<String, Object>> listVendorPayments(CastingCompany company) {
        return listVendorPaymentsForUser(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVendorPayments(ProductionHouse ph) {
        return listVendorPaymentsForUser(resolveRequesterUserAccount(RequesterContext.of(ph)));
    }

    private List<Map<String, Object>> listVendorPaymentsForUser(UserAccount user) {
        return platformPaymentService.listForUser(user, null, null).stream()
                .filter(p -> "CATEGORY_VENDOR_BOOKING".equalsIgnoreCase(String.valueOf(p.get("relatedModule"))))
                .toList();
    }

    @Transactional
    public Map<String, Object> recordVendorPayment(CastingCompany company, Long paymentId, Map<String, Object> body) {
        return recordVendorPaymentForUser(resolveCastingUserAccount(company), paymentId, body);
    }

    @Transactional
    public Map<String, Object> recordVendorPayment(ProductionHouse ph, Long paymentId, Map<String, Object> body) {
        return recordVendorPaymentForUser(resolveRequesterUserAccount(RequesterContext.of(ph)), paymentId, body);
    }

    private Map<String, Object> recordVendorPaymentForUser(UserAccount user, Long paymentId, Map<String, Object> body) {
        Map<String, Object> updated = platformPaymentService.updatePaymentStatus(user, paymentId, body);
        categoryVendorService.syncBookingPaymentFromRecord(paymentId);
        return updated;
    }

    // ==================== 2B. VENUE VENDOR DISCOVERY, ENQUIRY & BOOKING ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchVenues(String city, String venueType, Integer guests, BigDecimal maxBudget, String query) {
        List<Map<String, Object>> list = venueManagementService.searchPublicVenues(city, venueType, guests, maxBudget, query);
        if (list.isEmpty()) return list;
        List<Long> venueIds = list.stream().map(m -> parseLong(m.get("id"))).filter(Objects::nonNull).toList();
        Map<Long, Venue> venueById = venueRepo.findAllById(venueIds).stream()
                .collect(Collectors.toMap(Venue::getId, v -> v, (a, b) -> a));
        List<Long> vendorUserIds = venueById.values().stream()
                .map(v -> v.getVendor() != null ? v.getVendor().getId() : null)
                .filter(Objects::nonNull)
                .distinct().toList();
        Map<Long, VendorProfile> vpByUserId = vendorProfileRepo.findAll().stream()
                .filter(vp -> vp.getUserAccount() != null && vendorUserIds.contains(vp.getUserAccount().getId()))
                .collect(Collectors.toMap(vp -> vp.getUserAccount().getId(), vp -> vp, (a, b) -> a));
        Map<Long, List<PartnerWorkReview>> revsByPartner = vendorUserIds.isEmpty() ? Map.of()
                : partnerReviewRepo.findByPartnerUserIdIn(vendorUserIds).stream()
                        .collect(Collectors.groupingBy(PartnerWorkReview::getPartnerUserId));

        return list.stream().map(orig -> {
            Map<String, Object> m = new LinkedHashMap<>(orig);
            Venue v = venueById.get(parseLong(m.get("id")));
            if (v != null && v.getVendor() != null) {
                Long vendorUid = v.getVendor().getId();
                VendorProfile vp = vpByUserId.get(vendorUid);
                m.put("vendorUserId", vendorUid);
                if (vp != null) {
                    if (notBlank(vp.getLogoFileName())) {
                        m.put("vendorLogoUrl", "/api/vendors/logo/" + vp.getLogoFileName());
                    }
                    if (notBlank(vp.getCoverImageFileName())) {
                        m.put("vendorCoverUrl", "/api/vendors/cover/" + vp.getCoverImageFileName());
                    }
                    m.put("vendorBio", nonBlank(vp.getBio(), nonBlank(vp.getAboutUs(), "")));
                }
                Map<String, Object> stats = computePartnerRatingStats(revsByPartner.getOrDefault(vendorUid, List.of()));
                m.put("avgRating", stats.get("avgRating"));
                m.put("ratingCount", stats.get("ratingCount"));
                m.put("commentCount", stats.get("commentCount"));
            }
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> sendVenueEnquiry(CastingCompany company, Long venueId, Map<String, Object> body) {
        return sendVenueEnquiryInternal(RequesterContext.of(company), venueId, body);
    }

    @Transactional
    public Map<String, Object> sendVenueEnquiry(ProductionHouse ph, Long venueId, Map<String, Object> body) {
        if (productionHouseVerificationService != null && ph != null && ph.getUserAccount() != null) {
            productionHouseVerificationService.requireApprovedProductionHouse(ph.getUserAccount());
        } else if (ph == null || !"APPROVED".equalsIgnoreCase(ph.getVerificationStatus()) || ph.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Verified Production Companies can send Venue enquiries.");
        }
        return sendVenueEnquiryInternal(RequesterContext.of(ph), venueId, body);
    }

    private Map<String, Object> sendVenueEnquiryInternal(RequesterContext ctx, Long venueId, Map<String, Object> body) {
        UserAccount requesterUser = resolveRequesterUserAccount(ctx);
        Map<String, Object> payload = new LinkedHashMap<>(body);
        Long projectId = parseLong(body.get("projectId"));
        if (projectId != null) {
            if (ctx.isProductionHouse() && productionProjectRepo != null) {
                productionProjectRepo.findByIdAndProductionHouseId(projectId, ctx.entityId()).ifPresent(p -> {
                    payload.putIfAbsent("eventName", p.getProjectTitle());
                    payload.putIfAbsent("eventType", nonBlank(p.getProjectType(), "Film Shoot"));
                    if (!notBlank(str(payload.get("eventDate"))) && p.getShootingStartDate() != null) {
                        payload.put("eventDate", p.getShootingStartDate().toString());
                    }
                });
            } else if (!ctx.isProductionHouse()) {
                projectRepo.findByIdAndCompanyId(projectId, ctx.entityId()).ifPresent(p -> {
                    payload.putIfAbsent("eventName", p.getProjectTitle());
                    payload.putIfAbsent("eventType", nonBlank(p.getProjectType(), "Film Shoot"));
                    if (!notBlank(str(payload.get("eventDate"))) && p.getShootingStartDate() != null) {
                        payload.put("eventDate", p.getShootingStartDate().toString());
                    }
                });
            }
        }
        payload.putIfAbsent("customerName", ctx.displayName());
        payload.putIfAbsent("customerEmail", ctx.email());
        payload.putIfAbsent("customerMobile", ctx.contactPhone());
        payload.putIfAbsent("requestingModule", ctx.role());
        if (!notBlank(str(payload.get("eventDate")))) {
            payload.put("eventDate", LocalDate.now().plusDays(7).toString());
        }
        return venueManagementService.submitPublicEnquiry(venueId, requesterUser, payload);
    }

    @Transactional
    public List<Map<String, Object>> listVenueEnquiries(CastingCompany company) {
        return venueManagementService.listRequesterEnquiries(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVenueEnquiries(ProductionHouse ph) {
        return venueManagementService.listRequesterEnquiries(resolveRequesterUserAccount(RequesterContext.of(ph)));
    }

    @Transactional
    public List<Map<String, Object>> listVenueQuotations(CastingCompany company) {
        return venueManagementService.listOrganizerQuotations(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVenueQuotations(ProductionHouse ph) {
        return venueManagementService.listOrganizerQuotations(resolveRequesterUserAccount(RequesterContext.of(ph)));
    }

    @Transactional
    public Map<String, Object> respondVenueQuotation(
            CastingCompany company,
            Long quotationId,
            String action,
            BigDecimal counterOfferAmount,
            String note
    ) {
        return venueManagementService.respondToVenueQuotation(
                resolveCastingUserAccount(company), quotationId, action, counterOfferAmount, note);
    }

    @Transactional
    public Map<String, Object> respondVenueQuotation(
            CastingCompany company,
            Long quotationId,
            String action,
            BigDecimal counterOfferAmount,
            String note,
            BigDecimal advancePaidAmount,
            String paymentMethod
    ) {
        return venueManagementService.respondToVenueQuotation(
                resolveCastingUserAccount(company), quotationId, action, counterOfferAmount, note, advancePaidAmount, paymentMethod);
    }

    @Transactional
    public Map<String, Object> respondVenueQuotation(
            ProductionHouse ph,
            Long quotationId,
            String action,
            BigDecimal counterOfferAmount,
            String note,
            BigDecimal advancePaidAmount,
            String paymentMethod
    ) {
        return venueManagementService.respondToVenueQuotation(
                resolveRequesterUserAccount(RequesterContext.of(ph)), quotationId, action, counterOfferAmount, note, advancePaidAmount, paymentMethod);
    }

    @Transactional
    public List<Map<String, Object>> listVenueBookings(CastingCompany company) {
        return venueManagementService.listOrganizerBookings(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVenueBookings(ProductionHouse ph) {
        return venueManagementService.listOrganizerBookings(resolveRequesterUserAccount(RequesterContext.of(ph)));
    }

    @Transactional
    public Map<String, Object> confirmVenueBooking(CastingCompany company, Long bookingId) {
        return venueManagementService.confirmVenueBookingByOrganizer(resolveCastingUserAccount(company), bookingId);
    }

    @Transactional
    public Map<String, Object> confirmVenueBooking(ProductionHouse ph, Long bookingId) {
        return venueManagementService.confirmVenueBookingByOrganizer(resolveRequesterUserAccount(RequesterContext.of(ph)), bookingId);
    }

    // ==================== 2C. PARTNER PROFILE PICTURES, WORKS PORTFOLIO & RATINGS ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getPartnerProfileAndWorks(Long partnerUserId, String partnerTypeHint) {
        UserAccount partner = userRepo.findById(partnerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Partner company not found."));
        String inferredType = resolvePartnerType(partner, partnerTypeHint);

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("userId", partner.getId());
        profile.put("partnerType", inferredType);
        profile.put("fullName", partner.getFullName());
        profile.put("email", partner.getEmail());
        profile.put("verified", partner.getVerificationStatus() == VerificationStatus.APPROVED);

        List<Map<String, Object>> works = new ArrayList<>();
        if ("EVENT_MANAGER".equals(inferredType)) {
            OrganizerProfile prof = organizerProfileRepo.findByUserAccount(partner).orElse(null);
            profile.put("companyName", prof != null && notBlank(prof.getCompanyName())
                    ? prof.getCompanyName() : nonBlank(partner.getOrganizationName(), partner.getFullName()));
            profile.put("specialization", prof != null ? nonBlank(prof.getSpecialization(), "Film & Live Production") : "Film & Live Production");
            profile.put("city", prof != null ? nonBlank(prof.getCity(), partner.getCity()) : nonBlank(partner.getCity(), ""));
            profile.put("state", prof != null ? nonBlank(prof.getState(), "") : "");
            profile.put("area", prof != null ? nonBlank(prof.getArea(), "") : "");
            profile.put("address", prof != null ? nonBlank(prof.getAddress(), "") : "");
            profile.put("phone", prof != null && notBlank(prof.getContactNumber()) ? prof.getContactNumber() : nonBlank(partner.getPhone(), ""));
            profile.put("bio", prof != null ? nonBlank(prof.getBio(), nonBlank(prof.getAboutUs(), "")) : nonBlank(partner.getPortfolioOrBio(), ""));
            profile.put("aboutUs", prof != null ? nonBlank(prof.getAboutUs(), "") : "");
            profile.put("website", prof != null ? nonBlank(prof.getWebsite(), "") : "");
            profile.put("socialLinks", prof != null ? nonBlank(prof.getSocialLinks(), "") : "");
            profile.put("logoUrl", prof != null && notBlank(prof.getLogoFileName()) ? "/api/organizer/media/" + prof.getLogoFileName() : null);
            profile.put("coverImageUrl", prof != null && notBlank(prof.getCoverImageFileName()) ? "/api/organizer/media/" + prof.getCoverImageFileName() : null);

            for (Event e : eventRepo.findByOrganizerOrderByIdDesc(partner)) {
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("workType", "EVENT");
                w.put("workId", e.getId());
                w.put("title", e.getEventName());
                w.put("category", e.getEventType());
                w.put("location", nonBlank(e.getCity(), e.getAddress()));
                w.put("date", e.getEventDate() != null ? e.getEventDate().toString() : "");
                w.put("status", e.getStatus());
                w.put("description", nonBlank(e.getDescription(), ""));
                w.put("imageUrl", EventManagementService.resolveCoverUrl(e));
                w.put("photos", EventManagementService.toPhotoUrls(e));
                w.put("videos", EventManagementService.toVideoUrls(e));
                w.put("customerUpdateInfo", EventManagementService.extractCustomerUpdateInfo(e));
                works.add(w);
            }
            for (EventPost p : eventPostRepo.findByOrganizerOrderByIdDesc(partner)) {
                if (p.getEventDate() != null && p.getEventDate().isBefore(LocalDate.now())) continue;
                String rawMedia = p.getMediaFileName();
                String mediaUrl = notBlank(rawMedia)
                        ? (rawMedia.startsWith("/") || rawMedia.startsWith("http") ? rawMedia : "/api/organizer/media/" + rawMedia)
                        : null;
                boolean isVid = notBlank(mediaUrl) && ("VIDEO".equalsIgnoreCase(p.getPostType())
                        || mediaUrl.toLowerCase(Locale.ROOT).matches(".*\\.(mp4|webm|mov|ogg|m4v)(\\?.*)?$")
                        || mediaUrl.toLowerCase(Locale.ROOT).contains("youtube")
                        || mediaUrl.toLowerCase(Locale.ROOT).contains("youtu.be")
                        || mediaUrl.toLowerCase(Locale.ROOT).contains("vimeo"));
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("workType", "POST");
                w.put("workId", p.getId());
                w.put("title", nonBlank(p.getTitle(), p.getPostType() + " Update"));
                w.put("category", nonBlank(p.getPostType(), "ANNOUNCEMENT"));
                w.put("description", nonBlank(p.getDescription(), ""));
                w.put("date", p.getCreatedAt() != null ? p.getCreatedAt().toLocalDate().toString() : "");
                w.put("imageUrl", (!isVid && notBlank(mediaUrl)) ? mediaUrl : null);
                w.put("photos", (!isVid && notBlank(mediaUrl)) ? List.of(mediaUrl) : List.of());
                w.put("videoUrl", isVid ? mediaUrl : null);
                w.put("videos", isVid ? List.of(mediaUrl) : List.of());
                works.add(w);
            }
        } else {
            VendorProfile vp = vendorProfileRepo.findByUserAccount(partner).orElse(null);
            CategoryVendorProfile cvp = categoryVendorProfileRepo.findByUserAccount(partner).orElse(null);

            String compName = vp != null && notBlank(vp.getCompanyName())
                    ? vp.getCompanyName()
                    : (cvp != null && notBlank(cvp.getBusinessName()) ? cvp.getBusinessName() : nonBlank(partner.getOrganizationName(), partner.getFullName()));
            String spec = "SERVICE_VENDOR".equals(inferredType)
                    ? (cvp != null && notBlank(cvp.getVendorCategory()) ? cvp.getVendorCategory() : "Venues & Production Services")
                    : (vp != null ? "Venues & Production Locations" : (cvp != null ? cvp.getVendorCategory() : "Production Services"));
            String city = vp != null && notBlank(vp.getCity())
                    ? vp.getCity()
                    : (cvp != null ? nonBlank(cvp.getCity(), partner.getCity()) : nonBlank(partner.getCity(), ""));
            String logoUrl = vp != null && notBlank(vp.getLogoFileName())
                    ? "/api/vendors/logo/" + vp.getLogoFileName()
                    : (cvp != null && notBlank(cvp.getLogoFileName()) ? "/api/category-vendors/logo/" + cvp.getLogoFileName() : null);

            profile.put("companyName", compName);
            profile.put("specialization", spec);
            profile.put("city", city);
            profile.put("state", vp != null ? nonBlank(vp.getState(), "") : "");
            profile.put("area", vp != null && notBlank(vp.getArea()) ? vp.getArea() : (cvp != null ? nonBlank(cvp.getAreaLocality(), "") : ""));
            profile.put("address", vp != null && notBlank(vp.getAddress()) ? vp.getAddress() : (cvp != null ? nonBlank(cvp.getAddress(), "") : ""));
            profile.put("serviceAreas", cvp != null ? nonBlank(cvp.getServiceAreas(), "") : "");
            profile.put("workingHours", cvp != null ? nonBlank(cvp.getWorkingHours(), "") : "");
            profile.put("phone", vp != null && notBlank(vp.getPhone())
                    ? vp.getPhone()
                    : (cvp != null && notBlank(cvp.getPhone()) ? cvp.getPhone() : nonBlank(partner.getPhone(), "")));
            profile.put("email", vp != null && notBlank(vp.getBusinessEmail())
                    ? vp.getBusinessEmail()
                    : (cvp != null && notBlank(cvp.getEmail()) ? cvp.getEmail() : nonBlank(partner.getEmail(), "")));
            profile.put("bio", vp != null && notBlank(nonBlank(vp.getBio(), vp.getAboutUs()))
                    ? nonBlank(vp.getBio(), vp.getAboutUs())
                    : (cvp != null && notBlank(cvp.getAboutBusiness()) ? cvp.getAboutBusiness() : nonBlank(partner.getPortfolioOrBio(), "")));
            profile.put("website", vp != null && notBlank(vp.getWebsiteUrl()) ? vp.getWebsiteUrl() : (cvp != null ? nonBlank(cvp.getWebsiteUrl(), "") : ""));
            profile.put("logoUrl", logoUrl);
            profile.put("coverImageUrl", vp != null && notBlank(vp.getCoverImageFileName()) ? "/api/vendors/cover/" + vp.getCoverImageFileName() : null);

            Set<String> seenWorkTitles = new HashSet<>();

            for (Venue v : venueRepo.findByVendorOrderByIdDesc(partner)) {
                List<String> vPhotos = venueManagementService.getVenuePhotoUrls(v);
                List<String> vVideos = venueManagementService.getVenueVideoUrls(v);
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("workType", "VENUE");
                w.put("workId", v.getId());
                w.put("title", v.getVenueName());
                w.put("category", v.getVenueType());
                w.put("location", v.getCity());
                w.put("price", v.getPricePerDay());
                w.put("description", nonBlank(v.getDescription(), "Capacity: " + v.getMinCapacity() + "-" + v.getMaxCapacity()));
                w.put("imageUrl", !vPhotos.isEmpty() ? vPhotos.get(0) : (notBlank(v.getCoverImageFileName()) ? "/api/public/venues/media/" + v.getCoverImageFileName() : null));
                w.put("photos", vPhotos);
                w.put("videos", vVideos);
                w.put("customerUpdateInfo", VendorClientInfoHelper.extractVenueInfo(v));
                works.add(w);
                if (notBlank(v.getVenueName())) seenWorkTitles.add(v.getVenueName().trim().toLowerCase(Locale.ROOT));
            }

            for (CategoryVendorServiceItem svc : categoryVendorServiceRepo.findByVendorOrderByIdDesc(partner)) {
                List<String> sPhotos = VendorClientInfoHelper.toMediaUrls(svc.getGalleryPhotosJson(), "/api/category-vendors/media/");
                List<String> sVideos = VendorClientInfoHelper.toMediaUrls(svc.getGalleryVideosJson(), "/api/category-vendors/media/");
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("workType", "SERVICE");
                w.put("workId", svc.getId());
                w.put("title", svc.getServiceName());
                w.put("category", nonBlank(svc.getVendorCategory(), cvp != null ? nonBlank(cvp.getVendorCategory(), "Service Package") : "Service Package"));
                w.put("location", nonBlank(svc.getLocation(), city));
                w.put("description", nonBlank(svc.getDescription(), ""));
                w.put("price", svc.getPrice());
                w.put("pricingUnit", svc.getPricingUnit());
                w.put("imageUrl", !sPhotos.isEmpty() ? sPhotos.get(0) : null);
                w.put("photos", sPhotos);
                w.put("videos", sVideos);
                w.put("customerUpdateInfo", VendorClientInfoHelper.extractServiceInfo(svc, cvp));
                works.add(w);
                if (notBlank(svc.getServiceName())) seenWorkTitles.add(svc.getServiceName().trim().toLowerCase(Locale.ROOT));
            }

            for (VendorListingItem li : vendorListingRepo.findByUserAccountOrderByIdDesc(partner)) {
                if (!li.isActive()) continue;
                String normTitle = li.getTitle() != null ? li.getTitle().trim().toLowerCase(Locale.ROOT) : "";
                if (!normTitle.isBlank() && !seenWorkTitles.add(normTitle)) continue;
                List<String> lPhotos = mediaJsonHelper.parsePhotos(li.getMediaUrlsJson());
                boolean isVenueListing = "VENUE".equalsIgnoreCase(li.getCategoryKey()) || "VENUE_HALL".equalsIgnoreCase(li.getVendorCategoryCode());
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("workType", isVenueListing ? "VENUE" : "SERVICE");
                w.put("workId", li.getId());
                w.put("title", li.getTitle());
                w.put("category", nonBlank(li.getVendorCategoryCode(), nonBlank(li.getCategoryKey(), "Listing")));
                w.put("location", nonBlank(li.getCity(), city));
                w.put("price", li.getPrice());
                w.put("pricingUnit", li.getPricingUnit());
                w.put("description", nonBlank(li.getDescription(), nonBlank(li.getSubType(), "")));
                w.put("imageUrl", !lPhotos.isEmpty() ? lPhotos.get(0) : null);
                w.put("photos", lPhotos);
                w.put("videos", List.of());
                works.add(w);
            }

            for (VendorService vs : vendorServiceRepo.findByVendorOrderByIdDesc(partner)) {
                String normTitle = vs.getServiceName() != null ? vs.getServiceName().trim().toLowerCase(Locale.ROOT) : "";
                if (!normTitle.isBlank() && !seenWorkTitles.add(normTitle)) continue;
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("workType", "SERVICE");
                w.put("workId", vs.getId());
                w.put("title", vs.getServiceName());
                w.put("category", vs.getCategory());
                w.put("price", vs.getPricePerDay());
                w.put("description", nonBlank(vs.getDescription(), ""));
                works.add(w);
            }

            for (CategoryVendorProject proj : categoryVendorProjectRepo.findByVendorOrderByIdDesc(partner)) {
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("workType", "PROJECT");
                w.put("workId", proj.getId());
                w.put("title", proj.getProjectName());
                w.put("category", "Project (" + proj.getStatus() + ")");
                w.put("description", nonBlank(proj.getDeliverables(), nonBlank(proj.getNotes(), "Client: " + nonBlank(proj.getClientName(), "Production"))));
                w.put("date", proj.getStartDate() != null ? proj.getStartDate().toString() : "");
                w.put("status", proj.getStatus());
                works.add(w);
            }
        }

        List<PartnerWorkReview> allReviews = partnerReviewRepo.findByPartnerUserIdOrderByCreatedAtDescIdDesc(partnerUserId);
        Map<String, List<PartnerWorkReview>> byWorkKey = allReviews.stream()
                .collect(Collectors.groupingBy(r -> r.getWorkType() + "::" + (r.getWorkId() != null ? r.getWorkId() : 0L)));
        for (Map<String, Object> w : works) {
            String key = w.get("workType") + "::" + (w.get("workId") != null ? w.get("workId") : 0L);
            Map<String, Object> st = computePartnerRatingStats(byWorkKey.getOrDefault(key, List.of()));
            w.put("avgRating", st.get("avgRating"));
            w.put("ratingCount", st.get("ratingCount"));
            w.put("commentCount", st.get("commentCount"));
        }

        Map<String, Object> overallStats = computePartnerRatingStats(allReviews);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("profile", profile);
        out.put("works", works);
        out.put("avgRating", overallStats.get("avgRating"));
        out.put("ratingCount", overallStats.get("ratingCount"));
        out.put("commentCount", overallStats.get("commentCount"));
        out.put("reviews", allReviews.stream().map(this::toPartnerReviewMap).toList());
        return out;
    }

    @Transactional
    public Map<String, Object> submitPartnerWorkReview(CastingCompany company, Long partnerUserId, Map<String, Object> body) {
        return submitPartnerWorkReviewInternal(RequesterContext.of(company), partnerUserId, body);
    }

    @Transactional
    public Map<String, Object> submitPartnerWorkReview(ProductionHouse ph, Long partnerUserId, Map<String, Object> body) {
        return submitPartnerWorkReviewInternal(RequesterContext.of(ph), partnerUserId, body);
    }

    private Map<String, Object> submitPartnerWorkReviewInternal(RequesterContext ctx, Long partnerUserId, Map<String, Object> body) {
        UserAccount partner = userRepo.findById(partnerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Partner company not found."));
        String partnerType = resolvePartnerType(partner, str(body.get("partnerType")));
        String workType = nonBlank(str(body.get("workType")), "OVERALL").toUpperCase(Locale.ROOT);
        Long workId = parseLong(body.get("workId"));
        String workTitle = nonBlank(str(body.get("workTitle")), nonBlank(partner.getOrganizationName(), partner.getFullName()));
        Integer rating = null;
        if (body.get("rating") != null && !String.valueOf(body.get("rating")).isBlank()) {
            rating = Integer.parseInt(String.valueOf(body.get("rating")).trim());
            if (rating < 1 || rating > 5) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
            }
        }
        String comment = str(body.get("commentText"));
        if (rating == null && comment.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a star rating (1-5) or a review comment.");
        }

        PartnerWorkReview r = new PartnerWorkReview();
        r.setPartnerUserId(partnerUserId);
        r.setPartnerType(partnerType);
        r.setWorkType(workType);
        r.setWorkId(workId);
        r.setWorkTitle(workTitle);
        r.setReviewerCompanyId(ctx.entityId());
        r.setReviewerCompanyName(ctx.displayName());
        r.setRating(rating);
        r.setCommentText(comment);
        r.setCreatedAt(LocalDateTime.now());
        PartnerWorkReview saved = partnerReviewRepo.save(r);

        vendorNotificationRepo.save(new VendorNotification(
                partner,
                "New " + ctx.requesterTypeLabel() + " Rating & Review",
                ctx.displayName() + (rating != null ? " rated '" + workTitle + "' " + rating + "★" : " commented on '" + workTitle + "'")
                        + (comment.isBlank() ? "" : ": \"" + (comment.length() > 80 ? comment.substring(0, 80) + "..." : comment) + "\""),
                "PARTNER_WORK_REVIEW",
                saved.getId()
        ));

        return getPartnerProfileAndWorks(partnerUserId, partnerType);
    }

    private String resolvePartnerType(UserAccount partner, String hint) {
        if (notBlank(hint)) {
            return hint.trim().toUpperCase(Locale.ROOT);
        }
        if (partner.getRole() == UserRole.EVENT_MANAGEMENT) return "EVENT_MANAGER";
        if (categoryVendorProfileRepo.findByUserAccount(partner).isPresent()) return "SERVICE_VENDOR";
        return "VENUE_VENDOR";
    }

    private Map<String, Object> computePartnerRatingStats(List<PartnerWorkReview> revs) {
        List<PartnerWorkReview> rated = revs.stream().filter(r -> r.getRating() != null).toList();
        double avg = rated.isEmpty() ? 0.0
                : Math.round(rated.stream().mapToInt(PartnerWorkReview::getRating).average().orElse(0.0) * 10.0) / 10.0;
        long commentCount = revs.stream().filter(r -> notBlank(r.getCommentText())).count();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("avgRating", avg);
        m.put("ratingCount", rated.size());
        m.put("commentCount", commentCount);
        return m;
    }

    private Map<String, Object> toPartnerReviewMap(PartnerWorkReview r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("partnerUserId", r.getPartnerUserId());
        m.put("partnerType", r.getPartnerType());
        m.put("workType", r.getWorkType());
        m.put("workId", r.getWorkId());
        m.put("workTitle", r.getWorkTitle());
        m.put("reviewerCompanyName", r.getReviewerCompanyName());
        m.put("rating", r.getRating());
        m.put("commentText", r.getCommentText());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
        return m;
    }

    // ==================== 3. CENTRALIZED COMMUNICATION CENTER ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUnifiedContacts(CastingCompany company, String roleFilter, String q) {
        return listUnifiedContactsForUser(resolveCastingUserAccount(company), roleFilter, q);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUnifiedContacts(ProductionHouse ph, String roleFilter, String q) {
        return listUnifiedContactsForUser(resolveRequesterUserAccount(RequesterContext.of(ph)), roleFilter, q);
    }

    private List<Map<String, Object>> listUnifiedContactsForUser(UserAccount actorUser, String roleFilter, String q) {
        String rNorm = str(roleFilter).toUpperCase(Locale.ROOT);
        String qNorm = str(q).toLowerCase(Locale.ROOT);

        List<UserRole> allowed = switch (rNorm) {
            case "ACTOR" -> List.of(UserRole.ACTOR);
            case "INFLUENCER" -> List.of(UserRole.INFLUENCER);
            case "ARTIST", "PROFESSIONALS" -> List.of(UserRole.ACTOR, UserRole.INFLUENCER);
            case "EVENT_MANAGEMENT", "EVENT_MANAGER" -> List.of(UserRole.EVENT_MANAGEMENT);
            case "VENDOR" -> List.of(UserRole.VENDOR);
            case "INVESTOR" -> List.of(UserRole.INVESTOR);
            default -> List.of(UserRole.ACTOR, UserRole.INFLUENCER, UserRole.EVENT_MANAGEMENT, UserRole.VENDOR, UserRole.INVESTOR);
        };

        return userRepo.findByRoleInOrderByIdDesc(allowed).stream()
                .filter(u -> !u.getId().equals(actorUser.getId()) && !u.isSuspended())
                .filter(u -> u.getVerificationStatus() != VerificationStatus.REJECTED)
                .filter(u -> qNorm.isBlank()
                        || str(u.getFullName()).toLowerCase(Locale.ROOT).contains(qNorm)
                        || str(u.getOrganizationName()).toLowerCase(Locale.ROOT).contains(qNorm)
                        || str(u.getProfessionalCategory()).toLowerCase(Locale.ROOT).contains(qNorm)
                        || str(u.getCity()).toLowerCase(Locale.ROOT).contains(qNorm))
                .limit(80)
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("userId", u.getId());
                    m.put("fullName", u.getFullName());
                    m.put("displayName", notBlank(u.getOrganizationName()) ? u.getOrganizationName() : u.getFullName());
                    m.put("role", u.getRole().name());
                    m.put("roleDisplay", u.getRole().getDisplayName());
                    m.put("category", nonBlank(u.getProfessionalCategory(), u.getRole().getDisplayName()));
                    m.put("city", nonBlank(u.getCity(), ""));
                    return m;
                })
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> listUnifiedConversations(CastingCompany company) {
        return sharedPlatformService.listConversations(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listUnifiedConversations(ProductionHouse ph) {
        return sharedPlatformService.listConversations(resolveRequesterUserAccount(RequesterContext.of(ph)));
    }

    @Transactional
    public List<Map<String, Object>> getUnifiedConversation(CastingCompany company, Long partnerId) {
        return sharedPlatformService.getConversationWith(resolveCastingUserAccount(company), partnerId);
    }

    @Transactional
    public List<Map<String, Object>> getUnifiedConversation(ProductionHouse ph, Long partnerId) {
        return sharedPlatformService.getConversationWith(resolveRequesterUserAccount(RequesterContext.of(ph)), partnerId);
    }

    @Transactional
    public Map<String, Object> sendUnifiedMessage(CastingCompany company, Long partnerId, Map<String, Object> body) {
        return sharedPlatformService.sendMessageTo(resolveCastingUserAccount(company), partnerId, body);
    }

    @Transactional
    public Map<String, Object> sendUnifiedMessage(ProductionHouse ph, Long partnerId, Map<String, Object> body) {
        return sharedPlatformService.sendMessageTo(resolveRequesterUserAccount(RequesterContext.of(ph)), partnerId, body);
    }

    // ==================== SLOT AVAILABILITY & AUTO-COMPLETION ====================

    @Scheduled(cron = "0 */5 * * * *")
    @Transactional
    public int autoCompleteExpiredCoordinationRequests() {
        List<ProductionCoordinationRequest> active = coordRepo.findByStatusIn(ACTIVE_BOOKED_STATUSES);
        if (active.isEmpty()) return 0;
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        int completedCount = 0;
        for (ProductionCoordinationRequest r : active) {
            LocalDate end = resolveEffectiveEndDate(r);
            if (end != null && end.isBefore(today)) {
                r.setStatus("COMPLETED");
                r.setCompletedAt(now);
                r.setAutoCompleted(Boolean.TRUE);
                r.setUpdatedAt(now);
                coordRepo.save(r);
                completedCount++;
                notifyRequester(r,
                        "Booking Completed (Date Expired): " + r.getRequestCode(),
                        "Booking " + r.getRequestCode() + " automatically marked COMPLETED after " + end + ". The slot is now open.",
                        "EVENT_COORD_COMPLETED");
                if (r.getEventManager() != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            r.getEventManager(),
                            "Slot Auto-Completed (" + r.getRequestCode() + ")",
                            "Booking " + r.getRequestCode() + " expired after " + end + " and was automatically marked COMPLETED. The slot is now available.",
                            "PRODUCTION_HOUSE".equals(requesterRoleOf(r)) ? "PRODUCTION_COORDINATION_COMPLETED" : "CASTING_COORDINATION_COMPLETED",
                            r.getId()
                    ));
                }
            }
        }
        return completedCount;
    }

    private LocalDate resolveEffectiveStartDate(ProductionCoordinationRequest r) {
        if (r == null) return null;
        if (r.getShootingStartDate() != null) return r.getShootingStartDate();
        return r.getHostedEvent() != null ? r.getHostedEvent().getEventDate() : null;
    }

    private LocalDate resolveEffectiveEndDate(ProductionCoordinationRequest r) {
        if (r == null) return null;
        if (r.getShootingEndDate() != null) return r.getShootingEndDate();
        return resolveEffectiveStartDate(r);
    }

    private static boolean datesOverlap(LocalDate s1, LocalDate e1, LocalDate s2, LocalDate e2) {
        if (s1 == null || e1 == null || s2 == null || e2 == null) return false;
        return !e1.isBefore(s2) && !e2.isBefore(s1);
    }

    private List<DateRange> extractRequestRanges(ProductionCoordinationRequest r) {
        return DateRangeHelper.parseJson(r.getDateRangesJson(), resolveEffectiveStartDate(r), resolveEffectiveEndDate(r));
    }

    private void ensureHostedEventSlotAvailable(Event hostedEvent, List<DateRange> requestedRanges, Long excludeRequestId) {
        if (hostedEvent == null || requestedRanges == null || requestedRanges.isEmpty()) return;
        List<ProductionCoordinationRequest> active = coordRepo.findByHostedEventIdAndStatusIn(hostedEvent.getId(), ACTIVE_BOOKED_STATUSES);
        for (ProductionCoordinationRequest other : active) {
            if (excludeRequestId != null && excludeRequestId.equals(other.getId())) continue;
            List<DateRange> otherRanges = extractRequestRanges(other);
            for (DateRange reqDr : requestedRanges) {
                for (DateRange oDr : otherRanges) {
                    if (DateRangeHelper.rangesOverlap(reqDr, oDr)) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "This venue/event slot is already booked from " + oDr.startDate() + " to " + oDr.effectiveEnd()
                                        + " (" + other.getRequestCode() + "). Choose different dates or wait until the active booking is marked Completed.");
                    }
                }
            }
        }
    }

    private Map<Long, List<Map<String, Object>>> loadBookedSlotsByEventIds(List<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) return Map.of();
        List<ProductionCoordinationRequest> active = coordRepo.findByHostedEventIdInAndStatusIn(eventIds, ACTIVE_BOOKED_STATUSES);
        Map<Long, List<Map<String, Object>>> map = new HashMap<>();
        for (ProductionCoordinationRequest r : active) {
            if (r.getHostedEvent() == null) continue;
            for (DateRange dr : extractRequestRanges(r)) {
                Map<String, Object> slot = new LinkedHashMap<>();
                slot.put("id", r.getId());
                slot.put("requestCode", r.getRequestCode());
                slot.put("startDate", dr.startDate().toString());
                slot.put("endDate", dr.effectiveEnd().toString());
                slot.put("status", r.getStatus());
                map.computeIfAbsent(r.getHostedEvent().getId(), k -> new ArrayList<>()).add(slot);
            }
        }
        return map;
    }

    // ==================== MAPPERS & HELPERS ====================

    private Map<String, Object> toCoordMap(ProductionCoordinationRequest r) {
        CastingProject p = r.getProject();
        CastingCompany c = r.getCompany();
        ProductionProject pp = r.getProductionProject();
        ProductionHouse ph = r.getProductionHouse();
        boolean isPh = "PRODUCTION_HOUSE".equals(requesterRoleOf(r));
        UserAccount m = r.getEventManager();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", r.getId());
        out.put("requestCode", r.getRequestCode());
        out.put("requesterRole", isPh ? "PRODUCTION_HOUSE" : "CASTING");
        out.put("requesterTypeLabel", isPh ? "Production Company" : "Casting Company");
        out.put("requesterVerifiedBadge", isPh ? "Verified Production Company" : "Verified Casting Company");
        out.put("requesterVerified", isRequesterVerified(r));
        out.put("projectId", isPh && pp != null ? pp.getId() : (p != null ? p.getId() : null));
        out.put("projectTitle", isPh && pp != null ? pp.getProjectTitle() : (p != null ? p.getProjectTitle() : ""));
        out.put("companyId", c != null ? c.getId() : null);
        out.put("productionHouseId", ph != null ? ph.getId() : null);
        out.put("requesterCompanyId", isPh && ph != null ? ph.getId() : (c != null ? c.getId() : null));
        out.put("companyName", isPh && ph != null ? ph.getCompanyName() : (c != null ? c.getCompanyName() : ""));
        out.put("requesterCompanyName", isPh && ph != null ? ph.getCompanyName() : (c != null ? c.getCompanyName() : ""));
        out.put("requesterCity", isPh && ph != null ? nonBlank(ph.getCity(), "") : (c != null ? nonBlank(c.getCity(), "") : ""));
        out.put("eventManagerUserId", m != null ? m.getId() : null);
        out.put("eventManagerName", m != null ? m.getFullName() : "");
        out.put("eventManagerOrg", m != null ? nonBlank(m.getOrganizationName(), m.getFullName()) : "");
        Event he = r.getHostedEvent();
        out.put("eventId", he != null ? he.getId() : null);
        out.put("hostedEventName", he != null ? he.getEventName() : "");
        out.put("hostedEventType", he != null ? he.getEventType() : "");
        out.put("hostedEventCity", he != null ? nonBlank(he.getCity(), "") : "");
        out.put("hostedEventDate", he != null && he.getEventDate() != null ? he.getEventDate().toString() : "");
        out.put("hostedEventImageUrl", he != null ? EventManagementService.resolveCoverUrl(he) : null);
        out.put("requestType", r.getRequestType());
        out.put("title", r.getTitle());
        out.put("projectDetailsSnapshot", nonBlank(r.getProjectDetailsSnapshot(), ""));
        out.put("requirements", nonBlank(r.getRequirements(), ""));
        out.put("shootingStartDate", r.getShootingStartDate() != null ? r.getShootingStartDate().toString() : "");
        out.put("shootingEndDate", r.getShootingEndDate() != null ? r.getShootingEndDate().toString() : "");
        List<DateRange> coordRanges = extractRequestRanges(r);
        out.put("dateRanges", DateRangeHelper.toMapList(coordRanges));
        out.put("shootingDatesSummary", DateRangeHelper.formatSummary(coordRanges));
        LocalDate effEnd = resolveEffectiveEndDate(r);
        out.put("effectiveEndDate", effEnd != null ? effEnd.toString() : "");
        out.put("locationType", nonBlank(r.getLocationType(), ""));
        out.put("location", nonBlank(r.getLocation(), ""));
        out.put("venueRequirements", nonBlank(r.getVenueRequirements(), ""));
        out.put("meetingScheduledAt", r.getMeetingScheduledAt() != null ? r.getMeetingScheduledAt().toString() : "");
        out.put("meetingLinkOrPlace", nonBlank(r.getMeetingLinkOrPlace(), ""));
        out.put("sharedDocuments", mediaJsonHelper.parsePhotos(r.getSharedDocumentsJson()));
        out.put("status", r.getStatus());
        out.put("managerResponseNote", nonBlank(r.getManagerResponseNote(), ""));
        BigDecimal qAmt = r.getQuotedAmount() != null ? r.getQuotedAmount() : BigDecimal.ZERO;
        BigDecimal tAmt = r.getTaxAmount() != null ? r.getTaxAmount() : BigDecimal.ZERO;
        BigDecimal gTotal = r.getGrandTotal() != null ? r.getGrandTotal() : qAmt.add(tAmt);
        BigDecimal advAmt = r.getAdvanceAmount() != null ? r.getAdvanceAmount() : BigDecimal.ZERO;
        BigDecimal paidAmt = r.getPaidAmount() != null ? r.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal balAmt = gTotal.subtract(paidAmt).max(BigDecimal.ZERO);
        out.put("quotedAmount", qAmt);
        out.put("taxAmount", tAmt);
        out.put("grandTotal", gTotal);
        out.put("advanceAmount", advAmt);
        out.put("paidAmount", paidAmt);
        out.put("balanceAmount", balAmt);
        out.put("quoteStatus", nonBlank(r.getQuoteStatus(), "NONE"));
        out.put("paymentStatus", nonBlank(r.getPaymentStatus(), "PENDING"));
        out.put("paymentMethod", nonBlank(r.getPaymentMethod(), ""));
        out.put("razorpayOrderId", nonBlank(r.getRazorpayOrderId(), ""));
        out.put("razorpayPaymentId", nonBlank(r.getRazorpayPaymentId(), ""));
        out.put("quoteNotes", nonBlank(r.getQuoteNotes(), ""));
        out.put("quoteValidUntil", r.getQuoteValidUntil() != null ? r.getQuoteValidUntil().toString() : "");
        out.put("quoteSentAt", r.getQuoteSentAt() != null ? r.getQuoteSentAt().toString() : "");
        out.put("advancePaidAt", r.getAdvancePaidAt() != null ? r.getAdvancePaidAt().toString() : "");
        out.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
        out.put("acceptedAt", r.getAcceptedAt() != null ? r.getAcceptedAt().toString() : "");
        out.put("completedAt", r.getCompletedAt() != null ? r.getCompletedAt().toString() : "");
        out.put("autoCompleted", Boolean.TRUE.equals(r.getAutoCompleted()));
        out.put("updatedAt", r.getUpdatedAt() != null ? r.getUpdatedAt().toString() : "");
        LocalDateTime windowStart = resolveCancelWindowStart(r);
        LocalDateTime cancelDeadline = windowStart != null ? windowStart.plusHours(CANCEL_WINDOW_HOURS) : null;
        String st = r.getStatus() == null ? "" : r.getStatus().toUpperCase(Locale.ROOT);
        boolean canCancel = Set.of("PENDING", "QUOTED", "ACCEPTED", "IN_PROGRESS").contains(st)
                && (cancelDeadline == null || !LocalDateTime.now().isAfter(cancelDeadline));
        out.put("cancelDeadline", cancelDeadline != null ? cancelDeadline.toString() : "");
        out.put("canCancel", canCancel);
        out.put("slotReleased", Set.of("COMPLETED", "CANCELLED", "REJECTED").contains(st));
        PlatformContract ct = findActiveCoordinationContract(r.getId());
        if (ct != null) {
            String cStatus = ct.getContractStatus() != null ? ct.getContractStatus().trim().toUpperCase(Locale.ROOT) : "SENT";
            out.put("contractId", ct.getId());
            out.put("contractNumber", ct.getContractNumber());
            out.put("contractStatus", cStatus);
            out.put("contractSigned", isContractSigned(ct));
            out.put("contractFirstPartyId", ct.getFirstParty() != null ? ct.getFirstParty().getId() : null);
            out.put("contractSecondPartyId", ct.getSecondParty() != null ? ct.getSecondParty().getId() : null);
            out.put("acceptedByFirstParty", ct.isAcceptedByFirstParty());
            out.put("acceptedBySecondParty", ct.isAcceptedBySecondParty());
            out.put("contractTerms", nonBlank(ct.getTermsAndConditions(), ""));
        } else {
            out.put("contractId", null);
            out.put("contractNumber", "");
            out.put("contractStatus", "NONE");
            out.put("contractSigned", false);
            out.put("contractFirstPartyId", null);
            out.put("contractSecondPartyId", null);
            out.put("acceptedByFirstParty", false);
            out.put("acceptedBySecondParty", false);
            out.put("contractTerms", "");
        }
        return out;
    }

    private PlatformContract findActiveCoordinationContract(Long requestId) {
        if (platformContractRepository == null || requestId == null) return null;
        return platformContractRepository.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("EVENT_COORDINATION", requestId)
                .stream()
                .filter(c -> !"CANCELLED".equalsIgnoreCase(c.getContractStatus()))
                .findFirst()
                .orElse(null);
    }

    private static boolean isContractSigned(PlatformContract ct) {
        if (ct == null || ct.getContractStatus() == null) return false;
        String s = ct.getContractStatus().trim().toUpperCase(Locale.ROOT);
        return Set.of("ACCEPTED", "SIGNED", "ACTIVE", "COMPLETED").contains(s);
    }

    @Transactional
    public Map<String, Object> createCoordinationContractAsOrganizer(UserAccount organizer, Long requestId, Map<String, Object> body) {
        return createCoordinationContractAsOrganizer(organizer, requestId, null, body);
    }

    @Transactional
    public Map<String, Object> createCoordinationContractAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole, Map<String, Object> body) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        assertOrganizerRequestRole(req, expectedRequesterRole);
        UserAccount counterparty = "PRODUCTION_HOUSE".equals(requesterRoleOf(req)) && req.getProductionHouse() != null
                ? req.getProductionHouse().getUserAccount()
                : resolveCastingUserAccount(req.getCompany());
        return createCoordinationContractInternal(organizer, req, counterparty, body);
    }

    @Transactional
    public Map<String, Object> createCoordinationContractAsCompany(CastingCompany company, Long requestId, Map<String, Object> body) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        UserAccount actor = resolveCastingUserAccount(company);
        return createCoordinationContractInternal(actor, req, req.getEventManager(), body);
    }

    @Transactional
    public Map<String, Object> createCoordinationContractAsCompany(ProductionHouse ph, Long requestId, Map<String, Object> body) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        UserAccount actor = resolveRequesterUserAccount(RequesterContext.of(ph));
        return createCoordinationContractInternal(actor, req, req.getEventManager(), body);
    }

    private Map<String, Object> createCoordinationContractInternal(
            UserAccount actor,
            ProductionCoordinationRequest req,
            UserAccount counterparty,
            Map<String, Object> body
    ) {
        if (req.getQuoteSentAt() == null || req.getGrandTotal() == null || req.getGrandTotal().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A quotation must be sent before creating the contract.");
        }
        if (platformContractService == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Contract service unavailable.");
        }
        PlatformContract existing = findActiveCoordinationContract(req.getId());
        if (existing != null) {
            return toCoordMap(req);
        }
        boolean isPh = "PRODUCTION_HOUSE".equals(requesterRoleOf(req));
        Map<String, Object> cBody = new LinkedHashMap<>();
        cBody.put("secondPartyId", counterparty.getId());
        cBody.put("contractType", isPh ? "PRODUCTION_EVENT_COORDINATION" : "CASTING_EVENT_COORDINATION");
        cBody.put("relatedModule", "EVENT_COORDINATION");
        cBody.put("relatedRecordId", req.getId());
        cBody.put("serviceDetails", nonBlank(req.getTitle(), "Event Coordination") + " (" + req.getRequestCode() + ")");
        cBody.put("agreedAmount", req.getGrandTotal());
        if (req.getShootingStartDate() != null) cBody.put("startDate", req.getShootingStartDate().toString());
        if (req.getShootingEndDate() != null) cBody.put("endDate", req.getShootingEndDate().toString());
        String customTerms = body != null ? str(body.get("termsAndConditions")) : "";
        String defaultTerms = "Standard " + (isPh ? "Production Company" : "Casting") + " & Event Management Coordination Contract. Grand Total: ₹"
                + req.getGrandTotal().toPlainString()
                + ", Advance Required: ₹" + (req.getAdvanceAmount() != null ? req.getAdvanceAmount().toPlainString() : "0")
                + ". Payment unlocks only after both parties sign/accept this contract.";
        cBody.put("termsAndConditions", notBlank(customTerms) ? customTerms : defaultTerms);
        cBody.put("contractStatus", "SENT");
        platformContractService.createContract(actor, cBody);
        return toCoordMap(req);
    }

    @Transactional
    public Map<String, Object> signCoordinationContractAsOrganizer(UserAccount organizer, Long requestId) {
        return signCoordinationContractAsOrganizer(organizer, requestId, null);
    }

    @Transactional
    public Map<String, Object> signCoordinationContractAsOrganizer(UserAccount organizer, Long requestId, String expectedRequesterRole) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        assertOrganizerRequestRole(req, expectedRequesterRole);
        return signCoordinationContractInternal(organizer, req);
    }

    @Transactional
    public Map<String, Object> signCoordinationContractAsCompany(CastingCompany company, Long requestId) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        UserAccount actor = resolveCastingUserAccount(company);
        return signCoordinationContractInternal(actor, req);
    }

    @Transactional
    public Map<String, Object> signCoordinationContractAsCompany(ProductionHouse ph, Long requestId) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        UserAccount actor = resolveRequesterUserAccount(RequesterContext.of(ph));
        return signCoordinationContractInternal(actor, req);
    }

    private Map<String, Object> signCoordinationContractInternal(UserAccount actor, ProductionCoordinationRequest req) {
        PlatformContract ct = findActiveCoordinationContract(req.getId());
        if (ct == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No active contract found. Please create the contract first.");
        }
        if (!isContractSigned(ct) && platformContractService != null) {
            platformContractService.updateStatus(actor, ct.getId(), "ACCEPTED");
        }
        return toCoordMap(req);
    }

    private Map<String, Object> toCoordMsgMap(ProductionCoordinationMessage m) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", m.getId());
        out.put("senderUserId", m.getSenderUserId());
        out.put("senderName", m.getSenderName());
        out.put("senderRole", m.getSenderRole());
        out.put("messageText", m.getMessageText());
        out.put("attachmentUrl", nonBlank(m.getAttachmentUrl(), ""));
        out.put("sentAt", m.getSentAt() != null ? m.getSentAt().toString() : "");
        return out;
    }

    private static boolean notBlank(String v) { return v != null && !v.isBlank(); }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nonBlank(String v, String fb) { return notBlank(v) ? v : fb; }
    private static Long parseLong(Object o) {
        try { return o == null || String.valueOf(o).isBlank() ? null : Long.valueOf(String.valueOf(o).trim()); }
        catch (NumberFormatException ex) { return null; }
    }
    private static BigDecimal parseDecimal(Object o, BigDecimal fb) {
        try {
            if (o == null) return fb;
            String s = String.valueOf(o).trim();
            return s.isBlank() ? fb : new BigDecimal(s);
        } catch (NumberFormatException ex) {
            return fb;
        }
    }
}
