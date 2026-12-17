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

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PlatformContractRepository platformContractRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PlatformContractService platformContractService;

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
        autoCompleteExpiredCoordinationRequests();
        Long projectId = parseLong(body.get("projectId"));
        Long eventId = parseLong(body.get("eventId"));
        Long managerUserId = parseLong(body.get("eventManagerUserId"));
        if (projectId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectId is required.");
        }
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found for your casting company."));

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
        req.setProject(project);
        req.setCompany(company);
        req.setEventManager(manager);
        req.setHostedEvent(hostedEvent);
        String reqType = nonBlank(str(body.get("requestType")), "Shooting Arrangement");
        if (reqType.length() > 80) {
            reqType = reqType.substring(0, 80);
        }
        req.setRequestType(reqType);
        String defaultTitle = (hostedEvent != null ? hostedEvent.getEventName() + " — " : "") + project.getProjectTitle() + " (" + req.getRequestType() + ")";
        String resolvedTitle = nonBlank(str(body.get("title")), defaultTitle);
        if (resolvedTitle.length() > 200) {
            resolvedTitle = resolvedTitle.substring(0, 200);
        }
        req.setTitle(resolvedTitle);
        req.setProjectDetailsSnapshot(nonBlank(str(body.get("projectDetailsSnapshot")),
                project.getProjectTitle() + " (" + project.getProjectType() + ", " + nonBlank(project.getGenre(), "") + ") — " + project.getProjectDetails()));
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
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter your casting company's decided location.");
            }
            req.setLocation(rawLocation.length() > 180 ? rawLocation.substring(0, 180) : rawLocation);
        } else if ("EVENT_OWN_LOCATION".equals(resolvedLocType)) {
            String cityPrefix = (hostedEvent != null && notBlank(hostedEvent.getCity())) ? hostedEvent.getCity() + " — " : "";
            String locText = cityPrefix + "Requested Event Manager to share location";
            req.setLocation(locText.length() > 180 ? locText.substring(0, 180) : locText);
        } else {
            String fallbackLoc = nonBlank(rawLocation,
                    hostedEvent != null ? nonBlank(hostedEvent.getCity(), company.getCity()) : nonBlank(project.getLocation(), company.getCity()));
            req.setLocation(fallbackLoc != null && fallbackLoc.length() > 180 ? fallbackLoc.substring(0, 180) : fallbackLoc);
        }
        req.setVenueRequirements(str(body.get("venueRequirements")));
        req.setMeetingLinkOrPlace(str(body.get("meetingLinkOrPlace")));

        String startStr = str(body.get("shootingStartDate"));
        LocalDate fallbackStart = !startStr.isBlank() ? LocalDate.parse(startStr)
                : (hostedEvent != null && hostedEvent.getEventDate() != null ? hostedEvent.getEventDate() : project.getShootingStartDate());
        String endStr = str(body.get("shootingEndDate"));
        LocalDate fallbackEnd = !endStr.isBlank() ? LocalDate.parse(endStr) : project.getShootingEndDate();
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
                ? " [Location Type: Your Event Own Location — Please share location with Casting Company]"
                : ("OUR_LAND".equals(saved.getLocationType())
                        ? " [Location Type: Our Land — " + saved.getLocation() + "]"
                        : "");
        vendorNotificationRepo.save(new VendorNotification(
                manager,
                "New Production Coordination Request: " + project.getProjectTitle(),
                company.getCompanyName() + " sent a " + saved.getRequestType() + " request" + targetLabel + " (" + saved.getRequestCode() + ")." + locNotifSuffix,
                "CASTING_COORDINATION",
                saved.getId()
        ));
        companyNotificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Event Coordination Request Sent",
                "Sent " + saved.getRequestType() + " request" + targetLabel + " to " + manager.getFullName() + " for '" + project.getProjectTitle() + "'.");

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
    public List<Map<String, Object>> listOrganizerEventRequests(UserAccount organizer) {
        autoCompleteExpiredCoordinationRequests();
        return coordRepo.findByEventManagerIdOrderByCreatedAtDescIdDesc(organizer.getId()).stream()
                .map(this::toCoordMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> updateEventRequestStatusAsCompany(CastingCompany company, Long requestId, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = coordRepo.findByIdAndCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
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
                company.getCompanyName() + " updated request status to " + saved.getStatus() + ".",
                "CASTING_COORDINATION_UPDATE",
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
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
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
                    "You cannot accept directly without sending a quote and receiving advance payment. Use 'Send Quote' first; once the Casting Company pays the advance, the request will be accepted automatically.");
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
        companyNotificationService.notifyCompany(saved.getCompany().getId(), saved.getCompany().getCompanyEmail(),
                "Event Coordination " + nextStatus,
                notifMsg);
        return toCoordMap(saved);
    }

    @Transactional
    public Map<String, Object> sendEventQuoteAsOrganizer(UserAccount organizer, Long requestId, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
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
        companyNotificationService.notifyCompany(saved.getCompany().getId(), saved.getCompany().getCompanyEmail(),
                "Event Quotation Received: " + saved.getRequestCode(),
                orgLabel + " sent a quotation of ₹" + grandTotal.toPlainString()
                        + " (Advance Required: ₹" + advance.toPlainString() + ") for '"
                        + saved.getTitle() + "'. Pay the advance to accept and confirm booking.");
        return toCoordMap(saved);
    }

    @Transactional
    public Map<String, Object> payEventRequestAdvanceAsCompany(CastingCompany company, Long requestId, Map<String, Object> body) {
        autoCompleteExpiredCoordinationRequests();
        ProductionCoordinationRequest req = coordRepo.findByIdAndCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        String curStatus = req.getStatus() == null ? "PENDING" : req.getStatus().toUpperCase(Locale.ROOT);
        if (Set.of("REJECTED", "CANCELLED").contains(curStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot pay for coordination request with status " + req.getStatus() + ".");
        }
        if (req.getQuoteSentAt() == null || req.getGrandTotal() == null || req.getGrandTotal().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Event Manager has not sent a quotation yet.");
        }
        PlatformContract activeContract = findActiveCoordinationContract(req.getId());
        if (activeContract == null || !isContractSigned(activeContract)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Contract must be created and signed before making payment. Please create and sign the contract first.");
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

        UserAccount castingUser = resolveCastingUserAccount(company);
        List<Map<String, Object>> existingPayRecs = platformPaymentService.listForUser(castingUser, "EVENT_COORDINATION", saved.getId());
        String desc = "Event coordination " + saved.getRequestCode()
                + (notBlank(rzpPaymentId) ? " [Razorpay: " + rzpPaymentId + "]" : "")
                + (notBlank(note) ? " — " + note : "");
        if (existingPayRecs.isEmpty()) {
            Map<String, Object> payBody = new LinkedHashMap<>();
            payBody.put("relatedModule", "EVENT_COORDINATION");
            payBody.put("relatedRecordId", saved.getId());
            payBody.put("payerId", castingUser.getId());
            payBody.put("receiverId", saved.getEventManager().getId());
            payBody.put("totalAmount", saved.getGrandTotal());
            payBody.put("advanceAmount", requiredAdvance);
            payBody.put("paidAmount", cumulativePaid);
            payBody.put("paymentMethod", paymentMethod);
            payBody.put("paymentStatus", payStatus);
            payBody.put("description", desc.length() > 500 ? desc.substring(0, 500) : desc);
            platformPaymentService.createRecord(castingUser, payBody);
        } else {
            Long recId = parseLong(existingPayRecs.get(0).get("id"));
            if (recId != null) {
                Map<String, Object> updBody = new LinkedHashMap<>();
                updBody.put("paidAmount", cumulativePaid);
                updBody.put("paymentMethod", paymentMethod);
                updBody.put("paymentStatus", payStatus);
                updBody.put("description", desc.length() > 500 ? desc.substring(0, 500) : desc);
                platformPaymentService.updatePaymentStatus(castingUser, recId, updBody);
            }
        }

        vendorNotificationRepo.save(new VendorNotification(
                saved.getEventManager(),
                newlyAccepted ? "Advance Paid & Request Accepted: " + saved.getRequestCode() : "Balance Payment Received: " + saved.getRequestCode(),
                company.getCompanyName() + " paid ₹" + payNow.toPlainString() + " via " + paymentMethod
                        + " (Total Paid: ₹" + cumulativePaid.toPlainString() + " / ₹" + saved.getGrandTotal().toPlainString() + ")."
                        + (newlyAccepted ? " Request is now ACCEPTED." : ""),
                "CASTING_COORDINATION_PAYMENT",
                saved.getId()
        ));
        companyNotificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                newlyAccepted ? "Advance Paid & Event Request Accepted: " + saved.getRequestCode() : "Event Payment Recorded: " + saved.getRequestCode(),
                "Paid ₹" + payNow.toPlainString() + " to " + nonBlank(saved.getEventManager().getOrganizationName(), saved.getEventManager().getFullName())
                        + " for " + saved.getRequestCode() + ". Status: " + saved.getStatus() + ".");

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
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        String reqCode = req.getRequestCode();
        coordMsgRepo.deleteByRequestId(req.getId());
        coordRepo.delete(req);
        return Map.of("deleted", true, "id", requestId, "requestCode", reqCode);
    }

    @Transactional
    public Map<String, Object> uploadCoordinationDocument(CastingCompany company, UserAccount organizer, Long requestId, MultipartFile file) {
        ProductionCoordinationRequest req = company != null
                ? coordRepo.findByIdAndCompanyId(requestId, company.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."))
                : coordRepo.findByIdAndEventManagerId(requestId, organizer.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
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
        ProductionCoordinationRequest req = company != null
                ? coordRepo.findByIdAndCompanyId(requestId, company.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."))
                : coordRepo.findByIdAndEventManagerId(requestId, organizer.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
        return coordMsgRepo.findByRequestIdOrderBySentAtAscIdAsc(req.getId()).stream()
                .map(this::toCoordMsgMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> postCoordinationMessage(CastingCompany company, UserAccount organizer, Long requestId, Map<String, String> body) {
        ProductionCoordinationRequest req = company != null
                ? coordRepo.findByIdAndCompanyId(requestId, company.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."))
                : coordRepo.findByIdAndEventManagerId(requestId, organizer.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
        String text = str(body.get("messageText"));
        if (text.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "messageText is required.");

        ProductionCoordinationMessage msg = new ProductionCoordinationMessage();
        msg.setRequest(req);
        if (company != null) {
            UserAccount cu = resolveCastingUserAccount(company);
            msg.setSenderUserId(cu.getId());
            msg.setSenderName(company.getCompanyName());
            msg.setSenderRole("CASTING");
        } else {
            msg.setSenderUserId(organizer.getId());
            msg.setSenderName(organizer.getFullName());
            msg.setSenderRole("EVENT_MANAGEMENT");
        }
        msg.setMessageText(text);
        msg.setAttachmentUrl(str(body.get("attachmentUrl")));
        msg.setSentAt(LocalDateTime.now());
        ProductionCoordinationMessage saved = coordMsgRepo.save(msg);

        if (company != null) {
            vendorNotificationRepo.save(new VendorNotification(
                    req.getEventManager(),
                    "Message from " + company.getCompanyName() + " (" + req.getRequestCode() + ")",
                    text,
                    "CASTING_COORDINATION_MSG",
                    req.getId()
            ));
        } else {
            companyNotificationService.notifyCompany(req.getCompany().getId(), req.getCompany().getCompanyEmail(),
                    "Message from Event Manager (" + req.getRequestCode() + ")",
                    organizer.getFullName() + ": " + text);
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
        UserAccount castingUser = resolveCastingUserAccount(company);
        Map<String, Object> payload = new LinkedHashMap<>(body);
        Long projectId = parseLong(body.get("projectId"));
        if (projectId != null) {
            projectRepo.findByIdAndCompanyId(projectId, company.getId()).ifPresent(p -> {
                payload.putIfAbsent("eventName", p.getProjectTitle());
                if (!notBlank(str(payload.get("eventDate"))) && p.getShootingStartDate() != null) {
                    payload.put("eventDate", p.getShootingStartDate().toString());
                }
            });
        }
        if (!notBlank(str(payload.get("eventDate")))) {
            payload.put("eventDate", LocalDate.now().plusDays(7).toString());
        }
        return categoryVendorService.sendServiceVendorEnquiry(castingUser, vendorId, payload);
    }

    @Transactional
    public List<Map<String, Object>> listVendorBookings(CastingCompany company) {
        return categoryVendorService.listOrganizerServiceBookings(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVendorQuotations(CastingCompany company) {
        return categoryVendorService.listOrganizerServiceQuotations(resolveCastingUserAccount(company));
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
    public List<Map<String, Object>> listVendorPayments(CastingCompany company) {
        UserAccount castingUser = resolveCastingUserAccount(company);
        return platformPaymentService.listForUser(castingUser, null, null).stream()
                .filter(p -> "CATEGORY_VENDOR_BOOKING".equalsIgnoreCase(String.valueOf(p.get("relatedModule"))))
                .toList();
    }

    @Transactional
    public Map<String, Object> recordVendorPayment(CastingCompany company, Long paymentId, Map<String, Object> body) {
        UserAccount castingUser = resolveCastingUserAccount(company);
        Map<String, Object> updated = platformPaymentService.updatePaymentStatus(castingUser, paymentId, body);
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
        UserAccount castingUser = resolveCastingUserAccount(company);
        Map<String, Object> payload = new LinkedHashMap<>(body);
        Long projectId = parseLong(body.get("projectId"));
        if (projectId != null) {
            projectRepo.findByIdAndCompanyId(projectId, company.getId()).ifPresent(p -> {
                payload.putIfAbsent("eventName", p.getProjectTitle());
                payload.putIfAbsent("eventType", nonBlank(p.getProjectType(), "Film Shoot"));
                if (!notBlank(str(payload.get("eventDate"))) && p.getShootingStartDate() != null) {
                    payload.put("eventDate", p.getShootingStartDate().toString());
                }
            });
        }
        payload.putIfAbsent("customerName", company.getCompanyName());
        payload.putIfAbsent("customerEmail", company.getCompanyEmail());
        payload.putIfAbsent("customerMobile", company.getContactNumber());
        payload.putIfAbsent("requestingModule", "CASTING");
        if (!notBlank(str(payload.get("eventDate")))) {
            payload.put("eventDate", LocalDate.now().plusDays(7).toString());
        }
        return venueManagementService.submitPublicEnquiry(venueId, castingUser, payload);
    }

    @Transactional
    public List<Map<String, Object>> listVenueEnquiries(CastingCompany company) {
        return venueManagementService.listRequesterEnquiries(resolveCastingUserAccount(company));
    }

    @Transactional
    public List<Map<String, Object>> listVenueQuotations(CastingCompany company) {
        return venueManagementService.listOrganizerQuotations(resolveCastingUserAccount(company));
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
    public List<Map<String, Object>> listVenueBookings(CastingCompany company) {
        return venueManagementService.listOrganizerBookings(resolveCastingUserAccount(company));
    }

    @Transactional
    public Map<String, Object> confirmVenueBooking(CastingCompany company, Long bookingId) {
        return venueManagementService.confirmVenueBookingByOrganizer(resolveCastingUserAccount(company), bookingId);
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
        r.setReviewerCompanyId(company.getId());
        r.setReviewerCompanyName(company.getCompanyName());
        r.setRating(rating);
        r.setCommentText(comment);
        r.setCreatedAt(LocalDateTime.now());
        PartnerWorkReview saved = partnerReviewRepo.save(r);

        vendorNotificationRepo.save(new VendorNotification(
                partner,
                "New Casting Rating & Review",
                company.getCompanyName() + (rating != null ? " rated '" + workTitle + "' " + rating + "★" : " commented on '" + workTitle + "'")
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

    @Transactional
    public List<Map<String, Object>> listUnifiedContacts(CastingCompany company, String roleFilter, String q) {
        UserAccount castingUser = resolveCastingUserAccount(company);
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
                .filter(u -> !u.getId().equals(castingUser.getId()) && !u.isSuspended())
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
    public List<Map<String, Object>> getUnifiedConversation(CastingCompany company, Long partnerId) {
        return sharedPlatformService.getConversationWith(resolveCastingUserAccount(company), partnerId);
    }

    @Transactional
    public Map<String, Object> sendUnifiedMessage(CastingCompany company, Long partnerId, Map<String, Object> body) {
        return sharedPlatformService.sendMessageTo(resolveCastingUserAccount(company), partnerId, body);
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
                if (r.getCompany() != null) {
                    companyNotificationService.notifyCompany(r.getCompany().getId(), r.getCompany().getCompanyEmail(),
                            "Booking Completed (Date Expired): " + r.getRequestCode(),
                            "Booking " + r.getRequestCode() + " automatically marked COMPLETED after " + end + ". The slot is now open.");
                }
                if (r.getEventManager() != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            r.getEventManager(),
                            "Slot Auto-Completed (" + r.getRequestCode() + ")",
                            "Booking " + r.getRequestCode() + " expired after " + end + " and was automatically marked COMPLETED. The slot is now available.",
                            "CASTING_COORDINATION_COMPLETED",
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
        UserAccount m = r.getEventManager();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", r.getId());
        out.put("requestCode", r.getRequestCode());
        out.put("projectId", p != null ? p.getId() : null);
        out.put("projectTitle", p != null ? p.getProjectTitle() : "");
        out.put("companyId", c != null ? c.getId() : null);
        out.put("companyName", c != null ? c.getCompanyName() : "");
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
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        UserAccount castingUser = resolveCastingUserAccount(req.getCompany());
        return createCoordinationContractInternal(organizer, req, castingUser, body);
    }

    @Transactional
    public Map<String, Object> createCoordinationContractAsCompany(CastingCompany company, Long requestId, Map<String, Object> body) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        UserAccount actor = resolveCastingUserAccount(company);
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
        Map<String, Object> cBody = new LinkedHashMap<>();
        cBody.put("secondPartyId", counterparty.getId());
        cBody.put("contractType", "CASTING_EVENT_COORDINATION");
        cBody.put("relatedModule", "EVENT_COORDINATION");
        cBody.put("relatedRecordId", req.getId());
        cBody.put("serviceDetails", nonBlank(req.getTitle(), "Event Coordination") + " (" + req.getRequestCode() + ")");
        cBody.put("agreedAmount", req.getGrandTotal());
        if (req.getShootingStartDate() != null) cBody.put("startDate", req.getShootingStartDate().toString());
        if (req.getShootingEndDate() != null) cBody.put("endDate", req.getShootingEndDate().toString());
        String customTerms = body != null ? str(body.get("termsAndConditions")) : "";
        String defaultTerms = "Standard Casting & Event Management Coordination Contract. Grand Total: ₹"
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
        ProductionCoordinationRequest req = coordRepo.findByIdAndEventManagerId(requestId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        return signCoordinationContractInternal(organizer, req);
    }

    @Transactional
    public Map<String, Object> signCoordinationContractAsCompany(CastingCompany company, Long requestId) {
        ProductionCoordinationRequest req = coordRepo.findByIdAndCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coordination request not found."));
        UserAccount actor = resolveCastingUserAccount(company);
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
