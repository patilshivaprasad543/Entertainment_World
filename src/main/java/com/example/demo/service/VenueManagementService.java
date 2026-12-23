package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.util.DateRangeHelper;
import com.example.demo.util.DateRangeHelper.DateRange;
import com.example.demo.util.SimplePdfGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class VenueManagementService {

    public static final Path VENUE_MEDIA_DIR = Paths.get("uploads", "venue-media").toAbsolutePath().normalize();

    private static final Set<String> ALLOWED_PHOTO_EXT = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final Set<String> ALLOWED_VIDEO_EXT = Set.of("mp4", "webm", "mov");
    private static final long MAX_PHOTO_BYTES = 10L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 50L * 1024 * 1024;

    private final VenueRepository venueRepository;
    private final VenueMediaRepository mediaRepository;
    private final VenueAvailabilityRepository availabilityRepository;
    private final VenueEnquiryRepository enquiryRepository;
    private final VenueQuotationRepository quotationRepository;
    private final VenueBookingRepository bookingRepository;
    private final VendorLocationRepository locationRepository;
    private final VendorTeamMemberRepository teamRepository;
    private final VendorProfileRepository profileRepository;
    private final VendorNotificationRepository notificationRepository;
    private final SubscriptionService subscriptionService;
    private final BookingReviewRepository reviewRepository;
    private final EventPaymentRecordRepository paymentRecordRepository;
    private final EventRepository eventRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PartnerWorkReviewRepository partnerWorkReviewRepository;

    public VenueManagementService(
            VenueRepository venueRepository,
            VenueMediaRepository mediaRepository,
            VenueAvailabilityRepository availabilityRepository,
            VenueEnquiryRepository enquiryRepository,
            VenueQuotationRepository quotationRepository,
            VenueBookingRepository bookingRepository,
            VendorLocationRepository locationRepository,
            VendorTeamMemberRepository teamRepository,
            VendorProfileRepository profileRepository,
            VendorNotificationRepository notificationRepository,
            SubscriptionService subscriptionService,
            BookingReviewRepository reviewRepository,
            EventPaymentRecordRepository paymentRecordRepository,
            EventRepository eventRepository
    ) {
        this.venueRepository = venueRepository;
        this.mediaRepository = mediaRepository;
        this.availabilityRepository = availabilityRepository;
        this.enquiryRepository = enquiryRepository;
        this.quotationRepository = quotationRepository;
        this.bookingRepository = bookingRepository;
        this.locationRepository = locationRepository;
        this.teamRepository = teamRepository;
        this.profileRepository = profileRepository;
        this.notificationRepository = notificationRepository;
        this.subscriptionService = subscriptionService;
        this.reviewRepository = reviewRepository;
        this.paymentRecordRepository = paymentRecordRepository;
        this.eventRepository = eventRepository;
    }

    // ==================== SUBSCRIPTION LIMITS ====================

    public record PlanLimits(
            String tier,
            String planName,
            int maxVenues,
            int maxPhotosPerVenue,
            int maxTeamAccounts,
            int maxLocations,
            boolean allow360Tour,
            boolean allowAdvancedBooking,
            boolean allowMultipleLocations,
            boolean allowReportExport,
            String analyticsLevel,
            String status,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public PlanLimits getVendorPlanLimits(UserAccount vendor) {
        UserSubscription sub = subscriptionService.ensureActiveOrDefaultFree(vendor);
        SubscriptionPlan plan = sub != null ? sub.getPlan() : null;
        String tier = plan != null && plan.getTier() != null ? plan.getTier().toUpperCase(Locale.ROOT) : "FREE";
        String planName = plan != null && plan.getPlanName() != null ? plan.getPlanName() : "Vendors Basic";
        String status = sub != null ? sub.getStatus() : "ACTIVE";
        LocalDate start = sub != null ? sub.getStartDate() : LocalDate.now();
        LocalDate end = sub != null ? sub.getEndDate() : LocalDate.now().plusDays(30);

        PlanLimits defaults = switch (tier) {
            case "PRO" -> new PlanLimits(tier, planName, 10, 50, 10, 10, true, true, true, true, "DETAILED", status, start, end);
            case "PREMIUM" -> new PlanLimits(tier, planName, 3, 20, 3, 3, true, true, true, false, "DETAILED", status, start, end);
            default -> new PlanLimits("FREE", planName, 1, 5, 1, 0, false, false, false, false, "BASIC", status, start, end);
        };
        if (plan == null) {
            return defaults;
        }
        int maxVenues = plan.getUsageLimit() == null ? defaults.maxVenues()
                : (plan.getUsageLimit() < 0 ? Integer.MAX_VALUE : plan.getUsageLimit());
        int maxTeam = plan.getTeamAccountsLimit() == null ? defaults.maxTeamAccounts()
                : (plan.getTeamAccountsLimit() < 0 ? Integer.MAX_VALUE : plan.getTeamAccountsLimit());
        boolean allowMultiLoc = plan.getTeamAccountsLimit() != null ? maxTeam > 1 : defaults.allowMultipleLocations();
        String featLow = plan.getFeaturesSummary() != null ? plan.getFeaturesSummary().toLowerCase(Locale.ROOT) : "";
        boolean hasCustomFeats = !featLow.isBlank();
        boolean allow360 = hasCustomFeats ? featLow.contains("360") : defaults.allow360Tour();
        boolean allowExport = hasCustomFeats ? featLow.contains("report export") : defaults.allowReportExport();
        return new PlanLimits(
                tier,
                planName,
                maxVenues,
                defaults.maxPhotosPerVenue(),
                maxTeam,
                defaults.maxLocations(),
                allow360,
                defaults.allowAdvancedBooking(),
                allowMultiLoc,
                allowExport,
                defaults.analyticsLevel(),
                status,
                start,
                end
        );
    }

    // ==================== DASHBOARD OVERVIEW ====================

    @Transactional
    public Map<String, Object> getDashboardOverview(UserAccount vendor) {
        PlanLimits limits = getVendorPlanLimits(vendor);
        List<Venue> venues = venueRepository.findByVendorOrderByIdDesc(vendor);
        long totalVenues = venues.size();
        long activeVenues = venues.stream().filter(Venue::isActive).count();

        List<VenueEnquiry> enquiries = enquiryRepository.findByVendorOrderByIdDesc(vendor);
        long pendingEnquiries = enquiries.stream()
                .filter(e -> "NEW".equals(e.getStatus()) || "UNDER_REVIEW".equals(e.getStatus()))
                .count();

        List<VenueBooking> bookings = bookingRepository.findByVendorOrderByIdDesc(vendor);
        long confirmedBookings = bookings.stream().filter(b -> "CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus())).count();
        long pendingBookings = bookings.stream().filter(b -> "PENDING".equals(b.getStatus())).count();

        BigDecimal totalRevenue = bookings.stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))
                .map(b -> b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Available venues: active venues that are not booked today
        LocalDate today = LocalDate.now();
        long availableToday = venues.stream()
                .filter(Venue::isActive)
                .filter(v -> !bookingRepository.existsByVenueAndEventDateAndStatus(v, today, "CONFIRMED"))
                .count();

        long castingRequestsCount = enquiries.stream().filter(e -> "CASTING".equalsIgnoreCase(resolveEnquiryModule(e))).count()
                + bookings.stream().filter(b -> "CASTING".equalsIgnoreCase(resolveBookingModule(b))).count();
        long productionRequestsCount = enquiries.stream().filter(e -> "PRODUCTION_HOUSE".equalsIgnoreCase(resolveEnquiryModule(e))).count()
                + bookings.stream().filter(b -> "PRODUCTION_HOUSE".equalsIgnoreCase(resolveBookingModule(b))).count();

        List<Map<String, Object>> recentEnquiries = enquiries.stream().limit(5).map(this::toEnquiryMap).toList();
        List<Map<String, Object>> upcomingBookings = bookings.stream()
                .filter(b -> b.getEventDate() != null && !b.getEventDate().isBefore(today) && ("CONFIRMED".equals(b.getStatus()) || "PENDING".equals(b.getStatus())))
                .sorted(Comparator.comparing(VenueBooking::getEventDate))
                .limit(5)
                .map(this::toBookingMap)
                .toList();
        List<Map<String, Object>> recentNotifications = notificationRepository.findByRecipientOrderByCreatedAtDesc(vendor).stream()
                .limit(6)
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("title", n.getTitle());
                    m.put("message", n.getMessage());
                    m.put("type", n.getType());
                    m.put("read", n.isReadFlag());
                    m.put("createdAt", n.getCreatedAt());
                    return m;
                }).toList();

        Map<String, Long> bookingStatusCounts = new LinkedHashMap<>();
        bookingStatusCounts.put("PENDING", bookings.stream().filter(b -> "PENDING".equals(b.getStatus())).count());
        bookingStatusCounts.put("CONFIRMED", bookings.stream().filter(b -> "CONFIRMED".equals(b.getStatus())).count());
        bookingStatusCounts.put("COMPLETED", bookings.stream().filter(b -> "COMPLETED".equals(b.getStatus())).count());
        bookingStatusCounts.put("REJECTED", bookings.stream().filter(b -> "REJECTED".equals(b.getStatus())).count());
        bookingStatusCounts.put("CANCELLED", bookings.stream().filter(b -> "CANCELLED".equals(b.getStatus())).count());

        // Monthly revenue (last 6 months)
        List<Map<String, Object>> monthlyRevenue = buildMonthlyRevenue(bookings, 6);
        List<Map<String, Object>> venuePerformance = buildVenuePerformance(venues, enquiries, bookings);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalVenues", totalVenues);
        res.put("activeVenues", activeVenues);
        res.put("availableVenues", availableToday);
        res.put("pendingEnquiries", pendingEnquiries);
        res.put("confirmedBookings", confirmedBookings);
        res.put("pendingBookings", pendingBookings);
        res.put("totalRevenue", totalRevenue);
        res.put("castingRequestsCount", castingRequestsCount);
        res.put("productionRequestsCount", productionRequestsCount);
        res.put("currentPlan", limits.planName());
        res.put("planLimits", limits);
        res.put("recentEnquiries", recentEnquiries);
        res.put("upcomingBookings", upcomingBookings);
        res.put("recentActivities", recentNotifications);
        res.put("bookingStatusOverview", bookingStatusCounts);
        res.put("monthlyRevenueChart", monthlyRevenue);
        res.put("venuePerformanceChart", venuePerformance);
        return res;
    }

    // ==================== VENUES CRUD ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorVenues(UserAccount vendor) {
        return venueRepository.findByVendorOrderByIdDesc(vendor).stream()
                .map(v -> toVenueMap(v, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getVendorVenue(UserAccount vendor, Long id) {
        Venue venue = requireOwnedVenue(vendor, id);
        return toVenueMap(venue, true);
    }

    @Transactional
    public Map<String, Object> createVenue(UserAccount vendor, Map<String, Object> body) {
        PlanLimits limits = getVendorPlanLimits(vendor);
        long count = venueRepository.countByVendor(vendor);
        if (count >= limits.maxVenues()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Venue listing limit reached (" + count + "/" + limits.maxVenues() + ") for your " + limits.planName() + ". Please upgrade your subscription plan.");
        }

        Venue v = new Venue();
        v.setVendor(vendor);
        applyVenueFields(v, body);
        v.setActive(true);
        v.setCreatedAt(LocalDateTime.now());
        v.setUpdatedAt(LocalDateTime.now());
        Venue saved = venueRepository.save(v);
        return toVenueMap(saved, true);
    }

    @Transactional
    public Map<String, Object> updateVenue(UserAccount vendor, Long id, Map<String, Object> body) {
        Venue v = requireOwnedVenue(vendor, id);
        applyVenueFields(v, body);
        v.setUpdatedAt(LocalDateTime.now());
        return toVenueMap(venueRepository.save(v), true);
    }

    @Transactional
    public Map<String, Object> saveVenueCustomerInfo(UserAccount vendor, Long id, Map<String, Object> body) {
        Venue v = requireOwnedVenue(vendor, id);
        v.setCustomerUpdateInfoJson(VendorClientInfoHelper.serializeCustomerInfo(body));
        v.setUpdatedAt(LocalDateTime.now());
        return toVenueMap(venueRepository.save(v), true);
    }

    @Transactional
    public Map<String, Object> toggleVenueStatus(UserAccount vendor, Long id, boolean active) {
        Venue v = requireOwnedVenue(vendor, id);
        v.setActive(active);
        v.setUpdatedAt(LocalDateTime.now());
        return toVenueMap(venueRepository.save(v), true);
    }

    @Transactional
    public void deleteVenue(UserAccount vendor, Long id) {
        Venue v = requireOwnedVenue(vendor, id);
        bookingRepository.deleteByVenue(v);
        quotationRepository.deleteByVenue(v);
        enquiryRepository.deleteByVenue(v);
        availabilityRepository.deleteByVenue(v);
        mediaRepository.deleteByVenue(v);
        venueRepository.delete(v);
    }

    // ==================== PRICING MANAGEMENT ====================

    @Transactional
    public Map<String, Object> updateVenuePricing(UserAccount vendor, Long id, Map<String, Object> body) {
        Venue v = requireOwnedVenue(vendor, id);
        if (body.containsKey("pricePerDay")) v.setPricePerDay(toDecimal(body.get("pricePerDay"), v.getPricePerDay()));
        if (body.containsKey("pricePerHour")) v.setPricePerHour(toDecimal(body.get("pricePerHour"), BigDecimal.ZERO));
        if (body.containsKey("weekdayPrice")) v.setWeekdayPrice(toDecimal(body.get("weekdayPrice"), BigDecimal.ZERO));
        if (body.containsKey("weekendPrice")) v.setWeekendPrice(toDecimal(body.get("weekendPrice"), BigDecimal.ZERO));
        if (body.containsKey("seasonalPrice")) v.setSeasonalPrice(toDecimal(body.get("seasonalPrice"), BigDecimal.ZERO));
        if (body.containsKey("specialEventPrice")) v.setSpecialEventPrice(toDecimal(body.get("specialEventPrice"), BigDecimal.ZERO));
        if (body.containsKey("additionalCharges")) v.setAdditionalCharges(toDecimal(body.get("additionalCharges"), BigDecimal.ZERO));
        if (body.containsKey("decorationCharges")) v.setDecorationCharges(toDecimal(body.get("decorationCharges"), BigDecimal.ZERO));
        if (body.containsKey("cateringCharges")) v.setCateringCharges(toDecimal(body.get("cateringCharges"), BigDecimal.ZERO));
        if (body.containsKey("advanceAmount")) v.setAdvanceAmount(toDecimal(body.get("advanceAmount"), BigDecimal.ZERO));
        v.setUpdatedAt(LocalDateTime.now());
        return toVenueMap(venueRepository.save(v), true);
    }

    // ==================== GALLERY & 360 TOUR MEDIA ====================

    public List<Map<String, Object>> listVenueMedia(UserAccount vendor, Long venueId) {
        Venue venue = requireOwnedVenue(vendor, venueId);
        return mediaRepository.findByVenueOrderByIdDesc(venue).stream()
                .map(this::toMediaMap)
                .toList();
    }

    public List<Map<String, Object>> listAll360Tours(UserAccount vendor) {
        return mediaRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(m -> "TOUR_360".equals(m.getMediaType()))
                .map(this::toMediaMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> uploadVenueMedia(UserAccount vendor, Long venueId, String mediaTypeRaw, String title, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Empty file upload is not allowed.");
        }
        Venue venue = requireOwnedVenue(vendor, venueId);
        PlanLimits limits = getVendorPlanLimits(vendor);

        String mediaType = mediaTypeRaw == null ? "PHOTO" : mediaTypeRaw.trim().toUpperCase();
        if (!Set.of("PHOTO", "VIDEO", "TOUR_360").contains(mediaType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid media type. Use PHOTO, VIDEO, or TOUR_360.");
        }

        if ("TOUR_360".equals(mediaType) && !limits.allow360Tour()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "360° Venue Tour requires a Premium (₹999) or Pro (₹2,499) subscription plan.");
        }

        String originalName = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String ext = getExtension(originalName);

        if ("VIDEO".equals(mediaType)) {
            if (!ALLOWED_VIDEO_EXT.contains(ext)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Allowed video types: mp4, webm, mov.");
            }
            if (file.getSize() > MAX_VIDEO_BYTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Video size exceeds 50 MB limit.");
            }
        } else {
            if (!ALLOWED_PHOTO_EXT.contains(ext)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Allowed image types: jpg, jpeg, png, webp, gif.");
            }
            if (file.getSize() > MAX_PHOTO_BYTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image size exceeds 10 MB limit.");
            }
            if ("PHOTO".equals(mediaType)) {
                long photoCount = mediaRepository.countByVenueAndMediaType(venue, "PHOTO");
                if (photoCount >= limits.maxPhotosPerVenue()) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Photo limit reached (" + photoCount + "/" + limits.maxPhotosPerVenue() + " per venue) on " + limits.planName() + ". Please upgrade your plan.");
                }
            }
        }

        try {
            String storedName = storeFile(file, VENUE_MEDIA_DIR);
            VenueMedia media = new VenueMedia();
            media.setVenue(venue);
            media.setVendor(vendor);
            media.setMediaType(mediaType);
            media.setFileName(storedName);
            media.setOriginalName(originalName);
            media.setContentType(file.getContentType());
            media.setFileSize(file.getSize());
            media.setTitle(trimOrNull(title) != null ? title.trim() : originalName);
            media.setCreatedAt(LocalDateTime.now());

            // Auto-set first photo as cover if none exists
            if ("PHOTO".equals(mediaType) && (venue.getCoverImageFileName() == null || venue.getCoverImageFileName().isBlank())) {
                media.setCover(true);
                venue.setCoverImageFileName(storedName);
                venueRepository.save(venue);
            }

            return toMediaMap(mediaRepository.save(media));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store uploaded media.");
        }
    }

    @Transactional
    public Map<String, Object> setCoverMedia(UserAccount vendor, Long venueId, Long mediaId) {
        Venue venue = requireOwnedVenue(vendor, venueId);
        VenueMedia media = mediaRepository.findByIdAndVendor(mediaId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media item not found."));
        if (!media.getVenue().getId().equals(venue.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Media does not belong to this venue.");
        }

        mediaRepository.findByVenueOrderByIdDesc(venue).forEach(m -> {
            if (m.isCover()) {
                m.setCover(false);
                mediaRepository.save(m);
            }
        });
        media.setCover(true);
        venue.setCoverImageFileName(media.getFileName());
        venueRepository.save(venue);
        return toMediaMap(mediaRepository.save(media));
    }

    @Transactional
    public void deleteVenueMedia(UserAccount vendor, Long mediaId) {
        VenueMedia media = mediaRepository.findByIdAndVendor(mediaId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media item not found."));
        Venue venue = media.getVenue();
        if (media.isCover() && venue.getCoverImageFileName() != null && venue.getCoverImageFileName().equals(media.getFileName())) {
            venue.setCoverImageFileName(null);
            venueRepository.save(venue);
        }
        mediaRepository.delete(media);
    }

    // ==================== AVAILABILITY CALENDAR ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getVenueAvailability(Long venueId, LocalDate start, LocalDate end) {
        Venue venue = venueRepository.findById(venueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found."));
        LocalDate from = start != null ? start : LocalDate.now().withDayOfMonth(1);
        LocalDate to = end != null ? end : from.plusMonths(3);
        Map<LocalDate, Map<String, Object>> byDate = new LinkedHashMap<>();
        for (VenueAvailability a : availabilityRepository.findByVenueAndAvailabilityDateBetweenOrderByAvailabilityDateAsc(venue, from, to)) {
            byDate.put(a.getAvailabilityDate(), toAvailabilityMap(a));
        }
        for (VenueBooking b : bookingRepository.findByVenueOrderByIdDesc(venue)) {
            String st = b.getStatus() == null ? "" : b.getStatus().toUpperCase(Locale.ROOT);
            if (!"CONFIRMED".equals(st) && !"IN_PROGRESS".equals(st)) continue;
            for (DateRange dr : DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEventEndDate())) {
                LocalDate cur = dr.startDate().isBefore(from) ? from : dr.startDate();
                LocalDate limit = dr.effectiveEnd().isAfter(to) ? to : dr.effectiveEnd();
                while (!cur.isAfter(limit)) {
                    Map<String, Object> existing = byDate.get(cur);
                    if (existing == null || !"BOOKED".equalsIgnoreCase(String.valueOf(existing.get("status")))) {
                        Map<String, Object> entry = new LinkedHashMap<>();
                        entry.put("venueId", venue.getId());
                        entry.put("date", cur.toString());
                        entry.put("status", "BOOKED");
                        entry.put("note", "Booked (" + b.getBookingCode() + ")");
                        entry.put("bookingId", b.getId());
                        byDate.put(cur, entry);
                    }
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
    public Map<String, Object> setVenueDateStatus(UserAccount vendor, Long venueId, LocalDate date, String statusRaw, String note) {
        Venue venue = requireOwnedVenue(vendor, venueId);
        if (date == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date is required.");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Availability can only be set from today's date onwards.");
        }
        String status = statusRaw == null ? "BLOCKED" : statusRaw.trim().toUpperCase();
        if (!Set.of("AVAILABLE", "BLOCKED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Manual status must be AVAILABLE or BLOCKED.");
        }
        if (bookingRepository.existsByVenueAndEventDateAndStatus(venue, date, "CONFIRMED")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot override date " + date + ": a confirmed booking already exists.");
        }

        VenueAvailability avail = availabilityRepository.findByVenueAndAvailabilityDate(venue, date)
                .orElseGet(VenueAvailability::new);
        avail.setVenue(venue);
        avail.setAvailabilityDate(date);
        avail.setStatus(status);
        avail.setNote(trimOrNull(note));
        avail.setUpdatedAt(LocalDateTime.now());
        return toAvailabilityMap(availabilityRepository.save(avail));
    }

    // ==================== BOOKING ENQUIRIES ====================

    @Transactional
    public Map<String, Object> submitPublicEnquiry(Long venueId, UserAccount requester, Map<String, Object> body) {
        Venue venue = venueRepository.findById(venueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found."));
        if (!venue.isActive() || venue.isFlagged()
                || venue.getVendor() == null
                || venue.getVendor().isSuspended()
                || venue.getVendor().getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Venue is currently unavailable for enquiries.");
        }
        String customerName = str(body.get("customerName"));
        String customerEmail = str(body.get("customerEmail"));
        LocalDate eventDate = parseDate(body.get("eventDate"));
        LocalDate eventEndDate = parseDate(body.get("eventEndDate"));
        List<DateRange> ranges;
        try {
            ranges = DateRangeHelper.parseFromBody(body.get("dateRanges"), eventDate, eventEndDate);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        if (eventDate == null && !ranges.isEmpty()) {
            eventDate = DateRangeHelper.minStart(ranges, null);
        }
        if (!isNotBlank(customerName) && requester != null) customerName = requester.getFullName();
        if (!isNotBlank(customerEmail) && requester != null) customerEmail = requester.getEmail();

        if (!isNotBlank(customerName) || !isNotBlank(customerEmail) || eventDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Customer name, email, and event date are required.");
        }
        for (DateRange dr : ranges) {
            if (dr.startDate().isBefore(LocalDate.now())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event date (" + dr.startDate() + ") cannot be in the past.");
            }
        }

        VenueEnquiry enq = new VenueEnquiry();
        enq.setEnquiryCode("ENQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        enq.setVenue(venue);
        enq.setVendor(venue.getVendor());
        enq.setRequester(requester);
        enq.setRequestingModule(requester != null ? requester.getRole().name() : strOrDefault(body.get("requestingModule"), "PUBLIC"));
        enq.setEventId(toLong(body.get("eventId")));
        enq.setEventName(trimOrNull(str(body.get("eventName"))));
        enq.setCustomerName(customerName.trim());
        enq.setCustomerEmail(customerEmail.trim());
        enq.setCustomerMobile(trimOrNull(str(body.get("customerMobile"))));
        enq.setEventType(strOrDefault(body.get("eventType"), "Event"));
        enq.setEventDate(DateRangeHelper.minStart(ranges, eventDate));
        enq.setEventEndDate(!ranges.isEmpty() ? DateRangeHelper.maxEnd(ranges, eventEndDate) : eventEndDate);
        enq.setDateRangesJson(DateRangeHelper.toJson(ranges));
        enq.setEventTime(trimOrNull(str(body.get("eventTime"))));
        enq.setMeetingScheduledAt(parseDateTime(body.get("meetingScheduledAt")));
        enq.setMeetingLinkOrPlace(trimOrNull(str(body.get("meetingLinkOrPlace"))));
        enq.setGuestCount(toInt(body.get("guestCount"), 100));
        enq.setBudget(toDecimal(body.get("budget"), venue.getPricePerDay()));
        enq.setMessage(trimOrNull(str(body.get("message"))));
        enq.setStatus("NEW");
        enq.setCreatedAt(LocalDateTime.now());
        enq.setUpdatedAt(LocalDateTime.now());

        VenueEnquiry saved = enquiryRepository.save(enq);

        // Notify vendor
        boolean isPhReq = "PRODUCTION_HOUSE".equalsIgnoreCase(saved.getRequestingModule());
        boolean isCastingReq = "CASTING".equalsIgnoreCase(saved.getRequestingModule());
        String venTitle = isPhReq
                ? "New Production Venue Request (" + saved.getEnquiryCode() + ")"
                : (isCastingReq ? "New Casting Venue Request (" + saved.getEnquiryCode() + ")" : "New Venue Enquiry (" + saved.getEnquiryCode() + ")");
        String senderLabel = isPhReq ? " (Production Company)" : (isCastingReq ? " (Casting Company)" : "");
        notificationRepository.save(new VendorNotification(
                venue.getVendor(),
                venTitle,
                saved.getCustomerName() + senderLabel + " enquired for " + venue.getVenueName() + " on " + saved.getEventDate(),
                "ENQUIRY_NEW",
                saved.getId()
        ));
        if (requester != null) {
            notificationRepository.save(new VendorNotification(
                    requester,
                    "Enquiry Sent (" + saved.getEnquiryCode() + ")",
                    "Your enquiry for " + venue.getVenueName() + " on " + saved.getEventDate() + " was received.",
                    "ENQUIRY_SENT",
                    saved.getId()
            ));
        }
        return toEnquiryMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorEnquiries(UserAccount vendor) {
        return listVendorEnquiries(vendor, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorEnquiries(UserAccount vendor, String requesterRole) {
        return enquiryRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(e -> matchesRequesterRole(resolveEnquiryModule(e), requesterRole))
                .map(this::toEnquiryMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRequesterEnquiries(UserAccount requester) {
        return enquiryRepository.findByRequesterOrderByIdDesc(requester).stream()
                .map(this::toEnquiryMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOrganizerQuotations(UserAccount organizer) {
        return quotationRepository.findByEnquiryRequesterOrderByIdDesc(organizer).stream()
                .map(this::toQuotationMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOrganizerBookings(UserAccount organizer) {
        return bookingRepository.findByRequesterOrderByIdDesc(organizer).stream()
                .map(this::toBookingMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorReviews(UserAccount vendor) {
        List<Long> venueIds = venueRepository.findByVendorOrderByIdDesc(vendor).stream().map(Venue::getId).toList();
        if (venueIds.isEmpty()) return List.of();
        return reviewRepository.findByTargetTypeAndTargetIdInOrderByIdDesc("VENUE", venueIds).stream()
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("venueId", r.getTargetId());
                    m.put("reviewerName", r.getReviewer() != null && r.getReviewer().getFullName() != null ? r.getReviewer().getFullName() : "Anonymous");
                    m.put("rating", r.getRating());
                    m.put("title", r.getTitle() == null ? "" : r.getTitle());
                    m.put("description", r.getDescription() == null ? "" : r.getDescription());
                    m.put("createdAt", String.valueOf(r.getCreatedAt()));
                    return m;
                })
                .toList();
    }

    @Transactional
    public Map<String, Object> respondToVenueQuotation(UserAccount organizer, Long quotationId, String actionRaw, BigDecimal counterOffer, String note) {
        return respondToVenueQuotation(organizer, quotationId, actionRaw, counterOffer, note, null, null);
    }

    @Transactional
    public Map<String, Object> respondToVenueQuotation(
            UserAccount organizer,
            Long quotationId,
            String actionRaw,
            BigDecimal counterOffer,
            String note,
            BigDecimal advancePaidAmount,
            String paymentMethod
    ) {
        VenueQuotation q = quotationRepository.findById(quotationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found."));
        if (q.getEnquiry() == null || q.getEnquiry().getRequester() == null
                || !q.getEnquiry().getRequester().getId().equals(organizer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this quotation.");
        }
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase();
        if ("HOLD".equals(action) || "ON_HOLD".equals(action)) {
            q.setStatus("ON_HOLD");
            q.setOrganizerNote(isNotBlank(note) ? note.trim() : "Placed on Hold by Client");
            q.setUpdatedAt(LocalDateTime.now());
            VenueQuotation saved = quotationRepository.save(q);
            bookingRepository.findByVendorOrderByIdDesc(q.getVendor()).stream()
                    .filter(b -> b.getQuotation() != null && Objects.equals(b.getQuotation().getId(), q.getId()))
                    .findFirst()
                    .ifPresent(b -> {
                        b.setStatus("ON_HOLD");
                        b.setUpdatedAt(LocalDateTime.now());
                        bookingRepository.save(b);
                    });
            notificationRepository.save(new VendorNotification(
                    saved.getVendor(),
                    "Venue Quotation Placed on Hold (" + saved.getQuotationCode() + ")",
                    organizer.getFullName() + " placed quotation " + saved.getQuotationCode() + " for " + saved.getVenue().getVenueName() + " on HOLD."
                            + (isNotBlank(note) ? " Note: " + note.trim() : ""),
                    "QUOTATION_ON_HOLD",
                    saved.getId()
            ));
            return Map.of("quotation", toQuotationMap(saved));
        } else if ("ACCEPT".equals(action) || "ACCEPTED".equals(action) || "CONFIRM".equals(action) || "CONFIRM_AND_PAY".equals(action) || "PAY_ADVANCE".equals(action)) {
            BigDecimal payNow = advancePaidAmount != null ? advancePaidAmount.max(BigDecimal.ZERO) : BigDecimal.ZERO;
            String method = isNotBlank(paymentMethod) ? paymentMethod.trim().toUpperCase() : (payNow.compareTo(BigDecimal.ZERO) > 0 ? "UPI" : "MANUAL_RECORD");

            q.setStatus("ACCEPTED");
            q.setOrganizerNote(trimOrNull(note));
            q.setUpdatedAt(LocalDateTime.now());
            VenueQuotation saved = quotationRepository.save(q);

            VenueBooking existingBooking = bookingRepository.findByVendorOrderByIdDesc(q.getVendor()).stream()
                    .filter(b -> b.getQuotation() != null && Objects.equals(b.getQuotation().getId(), q.getId()))
                    .findFirst().orElse(null);
            VenueBooking booking = existingBooking != null ? existingBooking : createPendingBookingFromQuotation(saved);

            BigDecimal existingPaid = booking.getAdvancePaid() != null && existingBooking != null && !"PENDING".equalsIgnoreCase(booking.getPaymentStatus())
                    ? booking.getAdvancePaid()
                    : BigDecimal.ZERO;
            BigDecimal totalAmt = saved.getTotalAmount() != null ? saved.getTotalAmount() : BigDecimal.ZERO;
            BigDecimal cumulativePaid = payNow.compareTo(BigDecimal.ZERO) > 0
                    ? existingPaid.add(payNow)
                    : (existingBooking != null ? existingPaid : BigDecimal.ZERO);
            if (cumulativePaid.compareTo(totalAmt) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment cannot exceed total amount (₹" + totalAmt + ").");
            }
            String payStatus = totalAmt.compareTo(BigDecimal.ZERO) > 0 && cumulativePaid.compareTo(totalAmt) >= 0
                    ? "PAID"
                    : (cumulativePaid.compareTo(BigDecimal.ZERO) > 0 ? "PARTIALLY_PAID" : "PENDING");
            booking.setAdvancePaid(cumulativePaid);
            booking.setPaymentStatus(payStatus);
            booking.setStatus(payNow.compareTo(BigDecimal.ZERO) > 0 || "CONFIRM_AND_PAY".equals(action) || "CONFIRMED".equalsIgnoreCase(booking.getStatus()) ? "CONFIRMED" : "PENDING");
            booking.setUpdatedAt(LocalDateTime.now());
            booking = bookingRepository.save(booking);
            syncAvailabilityWithBooking(booking);

            final String bCode = booking.getBookingCode();
            EventPaymentRecord pr = paymentRecordRepository.findByOrganizerOrderByIdDesc(organizer).stream()
                    .filter(rec -> bCode.equalsIgnoreCase(rec.getBookingReference()))
                    .findFirst().orElse(null);
            if (pr == null) {
                pr = new EventPaymentRecord();
                pr.setOrganizer(organizer);
                if (saved.getEnquiry().getEventId() != null) {
                    eventRepository.findById(saved.getEnquiry().getEventId()).ifPresent(pr::setEvent);
                }
                pr.setBookingReference(bCode);
                pr.setPayeeName(saved.getVenue().getVenueName());
                pr.setPayeeType("VENUE");
                pr.setBookingAmount(totalAmt);
                pr.setAdvanceAmount(saved.getAdvanceAmount());
                pr.setContractStatus("SIGNED");
                pr.setCreatedAt(LocalDateTime.now());
            }
            pr.setPaidAmount(cumulativePaid);
            pr.setRemainingBalance(totalAmt.subtract(cumulativePaid).max(BigDecimal.ZERO));
            pr.setPaymentStatus(payStatus);
            pr.setPaymentMode(method);
            pr.setUpdatedAt(LocalDateTime.now());
            paymentRecordRepository.save(pr);

            String nTitle = payNow.compareTo(BigDecimal.ZERO) > 0
                    ? "Venue Booking Confirmed & Payment Received (" + saved.getQuotationCode() + ")"
                    : "Quotation Accepted (" + saved.getQuotationCode() + ")";
            String nMsg = payNow.compareTo(BigDecimal.ZERO) > 0
                    ? organizer.getFullName() + " confirmed " + saved.getVenue().getVenueName() + " & paid ₹" + payNow + " via " + method + "."
                    : organizer.getFullName() + " accepted your quotation for " + saved.getVenue().getVenueName() + ". Booking " + booking.getBookingCode() + " is ready.";
            notificationRepository.save(new VendorNotification(
                    saved.getVendor(),
                    nTitle,
                    nMsg,
                    "QUOTATION_ACCEPTED",
                    saved.getId()
            ));
            return Map.of("quotation", toQuotationMap(saved), "booking", toBookingMap(booking));
        } else if ("REJECT".equals(action) || "REJECTED".equals(action) || "DECLINE".equals(action)) {
            q.setStatus("REJECTED");
            q.setOrganizerNote(trimOrNull(note));
            q.setUpdatedAt(LocalDateTime.now());
            VenueQuotation saved = quotationRepository.save(q);
            if (saved.getVendor() != null) {
                notificationRepository.save(new VendorNotification(
                        saved.getVendor(),
                        "Quotation Declined (" + saved.getQuotationCode() + ")",
                        organizer.getFullName() + " declined the quotation for " + saved.getVenue().getVenueName(),
                        "QUOTATION_REJECTED",
                        saved.getId()
                ));
            }
            return Map.of("quotation", toQuotationMap(saved));
        } else if ("COUNTEROFFER".equals(action)) {
            q.setCounterOfferAmount(counterOffer);
            q.setOrganizerNote(trimOrNull(note));
            q.setUpdatedAt(LocalDateTime.now());
            notificationRepository.save(new VendorNotification(
                    q.getVendor(),
                    "Counteroffer on " + q.getQuotationCode(),
                    organizer.getFullName() + " proposed INR " + counterOffer + " for " + q.getVenue().getVenueName(),
                    "QUOTATION_COUNTEROFFER",
                    q.getId()
            ));
            return Map.of("quotation", toQuotationMap(quotationRepository.save(q)));
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT, CONFIRM_AND_PAY, HOLD, REJECT, or COUNTEROFFER.");
    }

    @Transactional
    public Map<String, Object> confirmVenueBookingByOrganizer(UserAccount organizer, Long bookingId) {
        return confirmVenueBookingByOrganizer(organizer, bookingId, null);
    }

    @Transactional
    public Map<String, Object> confirmVenueBookingByOrganizer(UserAccount organizer, Long bookingId, Map<String, Object> body) {
        VenueBooking b = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        if (b.getRequester() == null || !b.getRequester().getId().equals(organizer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        ensureDateAvailableForConfirmation(b.getVenue(), b.getEventDate(), b.getId());

        BigDecimal totalAmt = b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal existingPaid = b.getAdvancePaid() != null && !"PENDING".equalsIgnoreCase(b.getPaymentStatus())
                ? b.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal payNow = BigDecimal.ZERO;
        if (body != null) {
            Object raw = body.get("advancePaidAmount") != null ? body.get("advancePaidAmount") : body.get("paidAmount");
            if (raw != null && !String.valueOf(raw).isBlank()) {
                payNow = new BigDecimal(String.valueOf(raw)).max(BigDecimal.ZERO);
            }
        }
        BigDecimal cumulativePaid = payNow.compareTo(BigDecimal.ZERO) > 0 ? existingPaid.add(payNow) : existingPaid;
        if (totalAmt.compareTo(BigDecimal.ZERO) > 0 && cumulativePaid.compareTo(totalAmt) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Advance payment cannot exceed total amount (₹" + totalAmt + ").");
        }
        String payStatus = totalAmt.compareTo(BigDecimal.ZERO) > 0 && cumulativePaid.compareTo(totalAmt) >= 0
                ? "PAID"
                : (cumulativePaid.compareTo(BigDecimal.ZERO) > 0 ? "PARTIALLY_PAID" : "ADVANCE_PAID");

        b.setStatus("CONFIRMED");
        if (payNow.compareTo(BigDecimal.ZERO) > 0) {
            b.setAdvancePaid(cumulativePaid);
        }
        b.setPaymentStatus(payStatus);
        b.setUpdatedAt(LocalDateTime.now());
        b.setHistoryLog((b.getHistoryLog() == null ? "" : b.getHistoryLog() + "\n") + LocalDateTime.now() + " - CONFIRMED by Organizer"
                + (payNow.compareTo(BigDecimal.ZERO) > 0 ? " (Advance ₹" + payNow + ")" : ""));
        VenueBooking saved = bookingRepository.save(b);
        syncAvailabilityWithBooking(saved);

        if (payNow.compareTo(BigDecimal.ZERO) > 0) {
            String method = body != null && body.get("paymentMethod") != null && !String.valueOf(body.get("paymentMethod")).isBlank()
                    ? String.valueOf(body.get("paymentMethod")).trim().toUpperCase() : "UPI";
            final String bCode = saved.getBookingCode();
            EventPaymentRecord pr = paymentRecordRepository.findByOrganizerOrderByIdDesc(organizer).stream()
                    .filter(rec -> bCode.equalsIgnoreCase(rec.getBookingReference()))
                    .findFirst().orElse(null);
            if (pr == null) {
                pr = new EventPaymentRecord();
                pr.setOrganizer(organizer);
                if (saved.getEventId() != null) {
                    eventRepository.findById(saved.getEventId()).ifPresent(pr::setEvent);
                }
                pr.setBookingReference(bCode);
                pr.setPayeeName(saved.getVenue().getVenueName());
                pr.setPayeeType("VENUE");
                pr.setBookingAmount(totalAmt);
                pr.setAdvanceAmount(payNow);
                pr.setContractStatus("SIGNED");
                pr.setCreatedAt(LocalDateTime.now());
            }
            pr.setPaidAmount(cumulativePaid);
            pr.setRemainingBalance(totalAmt.subtract(cumulativePaid).max(BigDecimal.ZERO));
            pr.setPaymentStatus(payStatus);
            pr.setPaymentMode(method);
            pr.setUpdatedAt(LocalDateTime.now());
            paymentRecordRepository.save(pr);
        }

        notificationRepository.save(new VendorNotification(
                saved.getVendor(),
                "Venue Booking CONFIRMED (" + saved.getBookingCode() + ")",
                organizer.getFullName() + " confirmed booking for " + saved.getVenue().getVenueName() + " on " + saved.getEventDate()
                        + (payNow.compareTo(BigDecimal.ZERO) > 0 ? " (Advance ₹" + payNow + " paid)" : ""),
                "BOOKING_CONFIRMED",
                saved.getId()
        ));
        notificationRepository.save(new VendorNotification(
                organizer,
                "Venue Booking CONFIRMED (" + saved.getBookingCode() + ")",
                "Your booking for " + saved.getVenue().getVenueName() + " on " + saved.getEventDate() + " is confirmed.",
                "BOOKING_CONFIRMED",
                saved.getId()
        ));
        return toBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> raiseVenueBookingBalance(UserAccount vendor, Long bookingId, Map<String, Object> body) {
        VenueBooking b = bookingRepository.findByIdAndVendor(bookingId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
        String st = b.getStatus() == null ? "" : b.getStatus().toUpperCase();
        if (!Set.of("CONFIRMED", "IN_PROGRESS").contains(st)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Balance can only be raised for CONFIRMED or IN_PROGRESS venue bookings.");
        }
        BigDecimal total = b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = b.getAdvancePaid() != null && !"PENDING".equalsIgnoreCase(b.getPaymentStatus()) ? b.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal remaining = total.subtract(paid).max(BigDecimal.ZERO);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No remaining balance on this venue booking.");
        }
        b.setPaymentStatus("BALANCE_REQUESTED");
        b.setUpdatedAt(LocalDateTime.now());
        b.setHistoryLog((b.getHistoryLog() == null ? "" : b.getHistoryLog() + "\n") + LocalDateTime.now() + " - Balance ₹" + remaining + " raised by Vendor");
        VenueBooking saved = bookingRepository.save(b);

        if (saved.getRequester() != null) {
            notificationRepository.save(new VendorNotification(
                    saved.getRequester(),
                    "Balance Payment Requested (" + saved.getBookingCode() + ")",
                    vendor.getFullName() + " raised a balance request of ₹" + remaining + " for " + saved.getVenue().getVenueName() + ". Pay balance to mark booking COMPLETED.",
                    "BALANCE_REQUESTED",
                    saved.getId()
            ));
        }
        return toBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> payVenueBookingBalance(UserAccount organizer, Long bookingId, Map<String, Object> body) {
        VenueBooking b = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
        if (b.getRequester() == null || !b.getRequester().getId().equals(organizer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        BigDecimal total = b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = b.getAdvancePaid() != null && !"PENDING".equalsIgnoreCase(b.getPaymentStatus()) ? b.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal remaining = total.subtract(paid).max(BigDecimal.ZERO);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            b.setPaymentStatus("PAID");
            b.setStatus("COMPLETED");
            b.setUpdatedAt(LocalDateTime.now());
            return toBookingMap(bookingRepository.save(b));
        }
        BigDecimal payNow = remaining;
        if (body != null && body.get("amount") != null && !String.valueOf(body.get("amount")).isBlank()) {
            payNow = new BigDecimal(String.valueOf(body.get("amount"))).max(BigDecimal.ZERO);
        }
        if (payNow.compareTo(BigDecimal.ZERO) <= 0 || payNow.compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Balance payment must be between ₹1 and ₹" + remaining + ".");
        }
        BigDecimal newPaid = paid.add(payNow);
        boolean fullyPaid = newPaid.compareTo(total) >= 0;
        String payStatus = fullyPaid ? "PAID" : "PARTIALLY_PAID";
        String method = body != null && body.get("paymentMethod") != null && !String.valueOf(body.get("paymentMethod")).isBlank()
                ? String.valueOf(body.get("paymentMethod")).trim().toUpperCase() : "UPI";

        b.setAdvancePaid(newPaid);
        b.setPaymentStatus(payStatus);
        if (fullyPaid) {
            b.setStatus("COMPLETED");
        }
        b.setUpdatedAt(LocalDateTime.now());
        b.setHistoryLog((b.getHistoryLog() == null ? "" : b.getHistoryLog() + "\n") + LocalDateTime.now() + " - Balance ₹" + payNow + " paid via " + method);
        VenueBooking saved = bookingRepository.save(b);

        final String bCode = saved.getBookingCode();
        EventPaymentRecord pr = paymentRecordRepository.findByOrganizerOrderByIdDesc(organizer).stream()
                .filter(rec -> bCode.equalsIgnoreCase(rec.getBookingReference()))
                .findFirst().orElse(null);
        if (pr == null) {
            pr = new EventPaymentRecord();
            pr.setOrganizer(organizer);
            if (saved.getEventId() != null) {
                eventRepository.findById(saved.getEventId()).ifPresent(pr::setEvent);
            }
            pr.setBookingReference(bCode);
            pr.setPayeeName(saved.getVenue().getVenueName());
            pr.setPayeeType("VENUE");
            pr.setBookingAmount(total);
            pr.setAdvanceAmount(paid);
            pr.setContractStatus("SIGNED");
            pr.setCreatedAt(LocalDateTime.now());
        }
        pr.setPaidAmount(newPaid);
        pr.setRemainingBalance(total.subtract(newPaid).max(BigDecimal.ZERO));
        pr.setPaymentStatus(payStatus);
        pr.setPaymentMode(method);
        pr.setUpdatedAt(LocalDateTime.now());
        paymentRecordRepository.save(pr);

        notificationRepository.save(new VendorNotification(
                saved.getVendor(),
                (fullyPaid ? "Balance Paid & Venue Booking Completed (" : "Balance Payment Received (") + saved.getBookingCode() + ")",
                organizer.getFullName() + " paid ₹" + payNow + " via " + method + (fullyPaid ? ". Booking is now COMPLETED!" : "."),
                fullyPaid ? "BOOKING_COMPLETED" : "BALANCE_PAID",
                saved.getId()
        ));
        notificationRepository.save(new VendorNotification(
                organizer,
                (fullyPaid ? "Venue Booking Completed (" : "Balance Payment Recorded (") + saved.getBookingCode() + ")",
                "₹" + payNow + " balance payment recorded." + (fullyPaid ? " You can now submit your Review & Rating!" : ""),
                fullyPaid ? "BOOKING_COMPLETED" : "BALANCE_PAID",
                saved.getId()
        ));
        return toBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> submitVenueBookingReview(UserAccount organizer, Long bookingId, Map<String, Object> body) {
        VenueBooking b = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
        if (b.getRequester() == null || !b.getRequester().getId().equals(organizer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        if (!"COMPLETED".equalsIgnoreCase(b.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reviews can only be submitted for COMPLETED venue bookings.");
        }
        if (reviewRepository.existsByReviewerAndTargetTypeAndBookingId(organizer, "VENUE", bookingId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this venue booking.");
        }
        int rating = body.get("rating") instanceof Number n ? n.intValue() : 5;
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }
        BookingReview r = new BookingReview();
        r.setReviewer(organizer);
        r.setTargetType("VENUE");
        r.setTargetId(b.getVenue().getId());
        r.setBookingId(bookingId);
        r.setRating(rating);
        String title = body.get("title") != null ? String.valueOf(body.get("title")).trim() : "";
        r.setTitle(title.isEmpty() ? "Venue Review" : title);
        r.setDescription(body.get("description") != null ? String.valueOf(body.get("description")) : "");
        r.setCreatedAt(LocalDateTime.now());
        BookingReview saved = reviewRepository.save(r);

        notificationRepository.save(new VendorNotification(
                b.getVendor(),
                "New " + rating + "★ Venue Review Received",
                organizer.getFullName() + " reviewed " + b.getVenue().getVenueName() + " (" + b.getBookingCode() + ").",
                "NEW_REVIEW",
                saved.getId()
        ));
        return Map.of("id", saved.getId(), "rating", saved.getRating(), "title", saved.getTitle());
    }

    @Transactional
    public Map<String, Object> updateEnquiryStatus(UserAccount vendor, Long enquiryId, String statusRaw) {
        VenueEnquiry enq = enquiryRepository.findByIdAndVendor(enquiryId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found."));
        String status = statusRaw == null ? "" : statusRaw.trim().toUpperCase();
        if (!Set.of("NEW", "UNDER_REVIEW", "QUOTATION_SENT", "ACCEPTED", "REJECTED", "EXPIRED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid enquiry status.");
        }
        String prev = enq.getStatus() == null ? "NEW" : enq.getStatus().toUpperCase();
        if (!status.equals(prev) && Set.of("ACCEPTED", "REJECTED", "EXPIRED").contains(prev)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enquiry is already " + prev + " and cannot transition to " + status + ".");
        }
        enq.setStatus(status);
        enq.setUpdatedAt(LocalDateTime.now());
        VenueEnquiry saved = enquiryRepository.save(enq);

        if ("ACCEPTED".equals(status)) {
            boolean alreadyHasBooking = bookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .anyMatch(b -> b.getHistoryLog() != null && saved.getEnquiryCode() != null
                            && b.getHistoryLog().contains(saved.getEnquiryCode()));
            if (!alreadyHasBooking) {
                createPendingBookingFromEnquiry(saved);
            }
        }
        return toEnquiryMap(saved);
    }

    // ==================== QUOTATIONS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorQuotations(UserAccount vendor) {
        return listVendorQuotations(vendor, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorQuotations(UserAccount vendor, String requesterRole) {
        return quotationRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(q -> matchesRequesterRole(q.getEnquiry() != null ? resolveEnquiryModule(q.getEnquiry()) : "PUBLIC", requesterRole))
                .map(this::toQuotationMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> saveQuotation(UserAccount vendor, Long quotationId, Map<String, Object> body) {
        VenueQuotation q = quotationId != null
                ? quotationRepository.findByIdAndVendor(quotationId, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found."))
                : new VenueQuotation();

        Long venueId = toLong(body.get("venueId"));
        Venue venue = venueId != null ? requireOwnedVenue(vendor, venueId) : q.getVenue();
        if (venue == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Venue is required.");
        }

        Long enquiryId = toLong(body.get("enquiryId"));
        if (enquiryId != null) {
            VenueEnquiry enq = enquiryRepository.findByIdAndVendor(enquiryId, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found."));
            q.setEnquiry(enq);
        }

        if (q.getQuotationCode() == null) {
            q.setQuotationCode("QTN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            q.setCreatedAt(LocalDateTime.now());
        }
        q.setVendor(vendor);
        q.setVenue(venue);
        q.setCustomerName(strOrDefault(body.get("customerName"), q.getEnquiry() != null ? q.getEnquiry().getCustomerName() : "Customer"));
        q.setCustomerEmail(strOrDefault(body.get("customerEmail"), q.getEnquiry() != null ? q.getEnquiry().getCustomerEmail() : ""));
        q.setCustomerMobile(trimOrNull(str(body.get("customerMobile"))));
        LocalDate eventDate = parseDate(body.get("eventDate"));
        if (eventDate == null && q.getEnquiry() != null) eventDate = q.getEnquiry().getEventDate();
        if (eventDate == null) eventDate = LocalDate.now().plusDays(7);
        q.setEventDate(eventDate);

        BigDecimal rental = toDecimal(body.get("venueRentalPrice"), venue.getPricePerDay());
        BigDecimal additional = toDecimal(body.get("additionalCharges"), BigDecimal.ZERO);
        BigDecimal decor = toDecimal(body.get("decorationCharges"), BigDecimal.ZERO);
        BigDecimal catering = toDecimal(body.get("cateringCharges"), BigDecimal.ZERO);
        BigDecimal discount = toDecimal(body.get("discount"), BigDecimal.ZERO);
        BigDecimal tax = toDecimal(body.get("taxAmount"), BigDecimal.ZERO);
        BigDecimal advance = toDecimal(body.get("advanceAmount"), BigDecimal.ZERO);

        BigDecimal total = rental.add(additional).add(decor).add(catering).subtract(discount).add(tax).max(BigDecimal.ZERO);
        BigDecimal remaining = total.subtract(advance).max(BigDecimal.ZERO);

        q.setVenueRentalPrice(rental);
        q.setAdditionalCharges(additional);
        q.setDecorationCharges(decor);
        q.setCateringCharges(catering);
        q.setDiscount(discount);
        q.setTaxAmount(tax);
        q.setTotalAmount(total);
        q.setAdvanceAmount(advance);
        q.setRemainingAmount(remaining);
        LocalDate validUntil = parseDate(body.get("validUntil"));
        q.setValidUntil(validUntil != null ? validUntil : LocalDate.now().plusDays(14));
        q.setTermsAndConditions(trimOrNull(str(body.get("termsAndConditions"))));
        if (body.containsKey("status")) {
            String st = str(body.get("status")).toUpperCase();
            if (Set.of("DRAFT", "SENT", "ACCEPTED", "REJECTED", "EXPIRED").contains(st)) {
                q.setStatus(st);
            }
        }
        q.setUpdatedAt(LocalDateTime.now());

        VenueQuotation saved = quotationRepository.save(q);
        if ("SENT".equals(saved.getStatus()) && saved.getEnquiry() != null) {
            VenueEnquiry enq = saved.getEnquiry();
            enq.setStatus("QUOTATION_SENT");
            enq.setUpdatedAt(LocalDateTime.now());
            enquiryRepository.save(enq);
            if (enq.getRequester() != null) {
                notificationRepository.save(new VendorNotification(
                        enq.getRequester(),
                        "Quotation Received (" + saved.getQuotationCode() + ")",
                        "Quotation of INR " + saved.getTotalAmount() + " sent for " + venue.getVenueName(),
                        "QUOTATION_SENT",
                        saved.getId()
                ));
            }
        }
        return toQuotationMap(saved);
    }

    @Transactional
    public Map<String, Object> updateQuotationStatus(UserAccount vendor, Long quotationId, String statusRaw) {
        VenueQuotation q = quotationRepository.findByIdAndVendor(quotationId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found."));
        String st = statusRaw == null ? "" : statusRaw.trim().toUpperCase();
        if (!Set.of("DRAFT", "SENT", "ACCEPTED", "REJECTED", "EXPIRED").contains(st)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid quotation status.");
        }
        String prev = q.getStatus() == null ? "DRAFT" : q.getStatus().toUpperCase();
        if (!st.equals(prev) && Set.of("ACCEPTED", "REJECTED", "EXPIRED").contains(prev)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Quotation is already " + prev + " and cannot transition to " + st + ".");
        }
        q.setStatus(st);
        q.setUpdatedAt(LocalDateTime.now());
        VenueQuotation saved = quotationRepository.save(q);

        if ("SENT".equals(st) && saved.getEnquiry() != null) {
            VenueEnquiry enq = saved.getEnquiry();
            enq.setStatus("QUOTATION_SENT");
            enq.setUpdatedAt(LocalDateTime.now());
            enquiryRepository.save(enq);
            if (enq.getRequester() != null) {
                notificationRepository.save(new VendorNotification(
                        enq.getRequester(),
                        "Quotation Received (" + saved.getQuotationCode() + ")",
                        "Quotation of INR " + saved.getTotalAmount() + " sent for " + saved.getVenue().getVenueName(),
                        "QUOTATION_SENT",
                        saved.getId()
                ));
            }
        } else if ("ACCEPTED".equals(st)) {
            boolean alreadyHasBooking = bookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .anyMatch(b -> b.getQuotation() != null && Objects.equals(b.getQuotation().getId(), saved.getId()));
            if (!alreadyHasBooking) {
                createPendingBookingFromQuotation(saved);
            }
            notificationRepository.save(new VendorNotification(
                    vendor,
                    "Quotation Accepted (" + saved.getQuotationCode() + ")",
                    saved.getCustomerName() + " accepted the quotation for " + saved.getVenue().getVenueName(),
                    "QUOTATION_ACCEPTED",
                    saved.getId()
            ));
        }
        return toQuotationMap(saved);
    }

    @Transactional(readOnly = true)
    public byte[] generateQuotationPdf(UserAccount vendor, Long quotationId) {
        VenueQuotation q = quotationRepository.findByIdAndVendor(quotationId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found."));
        String qMod = q.getEnquiry() != null ? resolveEnquiryModule(q.getEnquiry()) : "PUBLIC";
        String clientType = "PRODUCTION_HOUSE".equalsIgnoreCase(qMod)
                ? "Production Company (Verified Production Company)"
                : ("CASTING".equalsIgnoreCase(qMod) ? "Casting Company (Verified Casting Company)" : requesterTypeLabel(qMod));
        List<String> lines = List.of(
                "Quotation Code: " + q.getQuotationCode(),
                "Status: " + q.getStatus(),
                "Client Type: " + clientType,
                "Venue: " + q.getVenue().getVenueName() + " (" + q.getVenue().getCity() + ")",
                "Customer: " + q.getCustomerName() + " | " + q.getCustomerEmail(),
                "Event Date: " + q.getEventDate(),
                "Valid Until: " + (q.getValidUntil() != null ? q.getValidUntil() : "N/A"),
                "----------------------------------------",
                "Venue Rental Price: INR " + q.getVenueRentalPrice(),
                "Additional Charges: INR " + q.getAdditionalCharges(),
                "Decoration Charges: INR " + q.getDecorationCharges(),
                "Catering Charges: INR " + q.getCateringCharges(),
                "Discount: INR " + q.getDiscount(),
                "Tax: INR " + q.getTaxAmount(),
                "Total Amount: INR " + q.getTotalAmount(),
                "Advance Amount: INR " + q.getAdvanceAmount(),
                "Remaining Amount: INR " + q.getRemainingAmount(),
                "Terms: " + (q.getTermsAndConditions() != null ? q.getTermsAndConditions() : "Standard venue terms apply.")
        );
        return SimplePdfGenerator.buildSimplePdf("Entertainment World - Venue Quotation", lines);
    }

    // ==================== VENUE BOOKINGS ====================

    public List<Map<String, Object>> listVendorBookings(UserAccount vendor) {
        return listVendorBookings(vendor, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorBookings(UserAccount vendor, String requesterRole) {
        return bookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(b -> matchesRequesterRole(resolveBookingModule(b), requesterRole))
                .map(this::toBookingMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> createBooking(UserAccount vendor, Map<String, Object> body) {
        Long venueId = toLong(body.get("venueId"));
        Venue venue = requireOwnedVenue(vendor, venueId);
        LocalDate eventDate = parseDate(body.get("eventDate"));
        if (eventDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event date is required.");
        }
        String targetStatus = strOrDefault(body.get("status"), "PENDING").toUpperCase();
        if ("CONFIRMED".equals(targetStatus)) {
            ensureDateAvailableForConfirmation(venue, eventDate, null);
        }

        VenueBooking b = new VenueBooking();
        b.setBookingCode("VBK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        b.setVenue(venue);
        b.setVendor(vendor);
        b.setCustomerName(strOrDefault(body.get("customerName"), "Walk-in Customer"));
        b.setCustomerEmail(strOrDefault(body.get("customerEmail"), ""));
        b.setCustomerMobile(trimOrNull(str(body.get("customerMobile"))));
        b.setEventType(strOrDefault(body.get("eventType"), "Event"));
        b.setEventDate(eventDate);
        b.setGuestCount(toInt(body.get("guestCount"), venue.getSeatingCapacity()));
        BigDecimal total = toDecimal(body.get("totalAmount"), venue.getPricePerDay());
        BigDecimal adv = toDecimal(body.get("advancePaid"), BigDecimal.ZERO);
        b.setTotalAmount(total);
        b.setAdvancePaid(adv);
        b.setPaymentStatus(adv.compareTo(total) >= 0 && total.compareTo(BigDecimal.ZERO) > 0 ? "PAID" : (adv.compareTo(BigDecimal.ZERO) > 0 ? "PARTIAL" : "PENDING"));
        b.setStatus(targetStatus);
        b.setNotes(trimOrNull(str(body.get("notes"))));
        b.setCreatedAt(LocalDateTime.now());
        b.setUpdatedAt(LocalDateTime.now());
        b.setHistoryLog(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + " - Created as " + targetStatus);

        VenueBooking saved = bookingRepository.save(b);
        syncAvailabilityWithBooking(saved);
        return toBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> updateBookingStatus(UserAccount vendor, Long bookingId, String statusRaw, String note) {
        VenueBooking b = bookingRepository.findByIdAndVendor(bookingId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        String target = statusRaw == null ? "" : statusRaw.trim().toUpperCase();
        if (!Set.of("PENDING", "CONFIRMED", "REJECTED", "CANCELLED", "COMPLETED").contains(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid booking status.");
        }
        String currentStatus = b.getStatus() == null ? "PENDING" : b.getStatus().toUpperCase();
        if (!target.equals(currentStatus) && Set.of("COMPLETED", "CANCELLED", "REJECTED").contains(currentStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Booking is already " + currentStatus + " and cannot transition to " + target + ".");
        }

        if ("CONFIRMED".equals(target) && !"CONFIRMED".equals(currentStatus)) {
            List<DateRange> ranges = DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEventEndDate());
            if (ranges.isEmpty() && b.getEventDate() != null) {
                ensureDateAvailableForConfirmation(b.getVenue(), b.getEventDate(), b.getId());
            } else {
                for (DateRange dr : ranges) {
                    LocalDate cur = dr.startDate();
                    LocalDate end = dr.effectiveEnd();
                    while (!cur.isAfter(end)) {
                        ensureDateAvailableForConfirmation(b.getVenue(), cur, b.getId());
                        cur = cur.plusDays(1);
                    }
                }
            }
        }

        b.setStatus(target);
        b.setUpdatedAt(LocalDateTime.now());
        String entry = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + " - " + target
                + (isNotBlank(note) ? " (" + note.trim() + ")" : "");
        b.setHistoryLog(b.getHistoryLog() == null ? entry : b.getHistoryLog() + "\n" + entry);
        VenueBooking saved = bookingRepository.save(b);

        syncAvailabilityWithBooking(saved);

        // Notifications
        String notifType = "BOOKING_" + target;
        notificationRepository.save(new VendorNotification(
                vendor,
                "Booking " + target + " (" + saved.getBookingCode() + ")",
                saved.getVenue().getVenueName() + " on " + saved.getEventDate() + " is now " + target,
                notifType,
                saved.getId()
        ));
        if (saved.getRequester() != null) {
            notificationRepository.save(new VendorNotification(
                    saved.getRequester(),
                    "Venue Booking " + target + " (" + saved.getBookingCode() + ")",
                    saved.getVenue().getVenueName() + " on " + saved.getEventDate() + " was marked " + target,
                    notifType,
                    saved.getId()
            ));
        }
        return toBookingMap(saved);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOrPrepareBookingInvoice(UserAccount vendor, Long bookingId) {
        VenueBooking b = bookingRepository.findByIdAndVendor(bookingId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
        BigDecimal total = b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount();
        BigDecimal paid = b.getAdvancePaid() == null ? BigDecimal.ZERO : b.getAdvancePaid();
        String bMod = resolveBookingModule(b);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("bookingId", b.getId());
        m.put("bookingCode", b.getBookingCode());
        m.put("invoiceNumber", "INV-" + b.getBookingCode());
        m.put("requestingModule", bMod);
        m.put("requesterTypeLabel", requesterTypeLabel(bMod));
        m.put("requesterVerifiedBadge", requesterVerifiedBadge(bMod));
        m.put("totalAmount", total);
        m.put("paidAmount", paid);
        m.put("paymentStatus", b.getPaymentStatus());
        m.put("pdfUrl", "/api/vendor/bookings/" + b.getId() + "/invoice/pdf");
        return m;
    }

    @Transactional(readOnly = true)
    public byte[] generateBookingInvoicePdf(UserAccount vendor, Long bookingId) {
        VenueBooking b = bookingRepository.findByIdAndVendor(bookingId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
        String bMod = resolveBookingModule(b);
        String clientType = "PRODUCTION_HOUSE".equalsIgnoreCase(bMod)
                ? "Production Company (Verified Production Company)"
                : ("CASTING".equalsIgnoreCase(bMod) ? "Casting Company (Verified Casting Company)" : requesterTypeLabel(bMod));
        BigDecimal total = b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount();
        BigDecimal paid = b.getAdvancePaid() == null ? BigDecimal.ZERO : b.getAdvancePaid();
        return SimplePdfGenerator.buildSimplePdf("Entertainment World - Venue Booking Invoice", List.of(
                "Invoice Number: INV-" + b.getBookingCode(),
                "Booking Code: " + b.getBookingCode(),
                "Client Type: " + clientType,
                "Customer: " + b.getCustomerName() + " (" + (b.getCustomerEmail() == null ? "" : b.getCustomerEmail()) + ")",
                "Venue: " + (b.getVenue() != null ? b.getVenue().getVenueName() : ""),
                "Event Date: " + (b.getEventDate() != null ? b.getEventDate().toString() : ""),
                "Total Amount: INR " + total,
                "Paid Amount: INR " + paid,
                "Payment Status: " + b.getPaymentStatus()
        ));
    }

    @Transactional
    public Map<String, Object> recordVenueBookingRazorpayPayment(UserAccount vendor, Long bookingId, BigDecimal amountInr, String paymentId) {
        VenueBooking b = bookingRepository.findByIdAndVendor(bookingId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
        BigDecimal total = b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount();
        BigDecimal currentPaid = b.getAdvancePaid() == null ? BigDecimal.ZERO : b.getAdvancePaid();
        BigDecimal added = amountInr == null ? BigDecimal.ZERO : amountInr;
        BigDecimal updatedPaid = currentPaid.add(added);
        if (total.compareTo(BigDecimal.ZERO) > 0 && updatedPaid.compareTo(total) > 0) {
            updatedPaid = total;
        }
        b.setAdvancePaid(updatedPaid);
        b.setPaymentStatus(total.compareTo(BigDecimal.ZERO) > 0 && updatedPaid.compareTo(total) >= 0 ? "PAID" : (updatedPaid.compareTo(BigDecimal.ZERO) > 0 ? "PARTIAL" : "PENDING"));
        if ("PENDING".equalsIgnoreCase(b.getStatus())) {
            b.setStatus("CONFIRMED");
        }
        b.setUpdatedAt(LocalDateTime.now());
        String entry = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + " - Razorpay Payment " + paymentId + " (INR " + added + ")";
        b.setHistoryLog(b.getHistoryLog() == null ? entry : b.getHistoryLog() + "\n" + entry);
        VenueBooking saved = bookingRepository.save(b);
        syncAvailabilityWithBooking(saved);
        notificationRepository.save(new VendorNotification(
                vendor,
                "Venue Booking Paid (" + saved.getBookingCode() + ")",
                "Razorpay payment " + paymentId + " verified for " + saved.getVenue().getVenueName() + ".",
                "BOOKING_PAID",
                saved.getId()
        ));
        if (saved.getRequester() != null) {
            notificationRepository.save(new VendorNotification(
                    saved.getRequester(),
                    "Venue Payment Verified (" + saved.getBookingCode() + ")",
                    "Payment " + paymentId + " verified for " + saved.getVenue().getVenueName() + ".",
                    "BOOKING_PAID",
                    saved.getId()
            ));
        }
        return toBookingMap(saved);
    }

    // ==================== MULTIPLE LOCATIONS ====================

    public List<Map<String, Object>> listLocations(UserAccount vendor) {
        return locationRepository.findByVendorOrderByIdDesc(vendor).stream()
                .map(this::toLocationMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> saveLocation(UserAccount vendor, Long id, Map<String, Object> body) {
        PlanLimits limits = getVendorPlanLimits(vendor);
        if (id == null) {
            if (!limits.allowMultipleLocations()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Multiple Location Management requires a Premium (₹999) or Pro (₹2,499) plan.");
            }
            long count = locationRepository.countByVendor(vendor);
            if (count >= limits.maxLocations()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Location limit reached (" + count + "/" + limits.maxLocations() + ") on " + limits.planName());
            }
        }
        VendorLocation loc = id != null
                ? locationRepository.findByIdAndVendor(id, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Location not found."))
                : new VendorLocation();
        loc.setVendor(vendor);
        loc.setLocationName(strOrDefault(body.get("locationName"), "Branch Location"));
        loc.setBranchCode(trimOrNull(str(body.get("branchCode"))));
        loc.setAddress(trimOrNull(str(body.get("address"))));
        loc.setCity(strOrDefault(body.get("city"), ""));
        loc.setState(trimOrNull(str(body.get("state"))));
        loc.setCountry(strOrDefault(body.get("country"), "India"));
        loc.setPincode(trimOrNull(str(body.get("pincode"))));
        loc.setContactPerson(trimOrNull(str(body.get("contactPerson"))));
        loc.setContactPhone(trimOrNull(str(body.get("contactPhone"))));
        loc.setLinkedVenueId(toLong(body.get("linkedVenueId")));
        if (loc.getCreatedAt() == null) loc.setCreatedAt(LocalDateTime.now());
        return toLocationMap(locationRepository.save(loc));
    }

    @Transactional
    public void deleteLocation(UserAccount vendor, Long id) {
        VendorLocation loc = locationRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Location not found."));
        locationRepository.delete(loc);
    }

    // ==================== TEAM MANAGEMENT ====================

    public List<Map<String, Object>> listTeamMembers(UserAccount vendor) {
        return teamRepository.findByVendorOrderByIdDesc(vendor).stream()
                .map(this::toTeamMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> saveTeamMember(UserAccount vendor, Long id, Map<String, Object> body) {
        PlanLimits limits = getVendorPlanLimits(vendor);
        if (id == null) {
            long count = teamRepository.countByVendor(vendor);
            if (count >= limits.maxTeamAccounts()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Team member limit reached (" + count + "/" + limits.maxTeamAccounts() + ") for your " + limits.planName() + ". Please upgrade your subscription.");
            }
        }
        VendorTeamMember m = id != null
                ? teamRepository.findByIdAndVendor(id, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."))
                : new VendorTeamMember();
        m.setVendor(vendor);
        m.setFullName(strOrDefault(body.get("fullName"), "Team Member"));
        m.setEmail(strOrDefault(body.get("email"), ""));
        m.setPhone(trimOrNull(str(body.get("phone"))));
        String role = strOrDefault(body.get("role"), "STAFF").toUpperCase();
        if (!Set.of("OWNER", "MANAGER", "BOOKING_MANAGER", "STAFF").contains(role)) role = "STAFF";
        m.setRole(role);
        m.setPermissions(strOrDefault(body.get("permissions"), "VENUES,CALENDAR,ENQUIRIES,BOOKINGS"));
        if (m.getInvitedAt() == null) m.setInvitedAt(LocalDateTime.now());
        m.setUpdatedAt(LocalDateTime.now());
        return toTeamMap(teamRepository.save(m));
    }

    @Transactional
    public Map<String, Object> toggleTeamMember(UserAccount vendor, Long id) {
        VendorTeamMember m = teamRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        m.setActive(!m.isActive());
        m.setUpdatedAt(LocalDateTime.now());
        return toTeamMap(teamRepository.save(m));
    }

    @Transactional
    public void deleteTeamMember(UserAccount vendor, Long id) {
        VendorTeamMember m = teamRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        teamRepository.delete(m);
    }

    // ==================== ANALYTICS ====================

    @Transactional
    public Map<String, Object> getAnalytics(UserAccount vendor, String range, LocalDate fromDate, LocalDate toDate) {
        LocalDate end = toDate != null ? toDate : LocalDate.now();
        LocalDate start = fromDate != null ? fromDate : switch (range == null ? "30d" : range.toLowerCase()) {
            case "7d" -> end.minusDays(7);
            case "3m" -> end.minusMonths(3);
            case "6m" -> end.minusMonths(6);
            default -> end.minusDays(30);
        };

        List<VenueEnquiry> enquiries = enquiryRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(e -> e.getCreatedAt() != null && !e.getCreatedAt().toLocalDate().isBefore(start) && !e.getCreatedAt().toLocalDate().isAfter(end))
                .toList();
        List<VenueBooking> bookings = bookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(b -> b.getCreatedAt() != null && !b.getCreatedAt().toLocalDate().isBefore(start) && !b.getCreatedAt().toLocalDate().isAfter(end))
                .toList();

        long totalEnq = enquiries.size();
        long confirmed = bookings.stream().filter(b -> "CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus())).count();
        long rejected = bookings.stream().filter(b -> "REJECTED".equals(b.getStatus())).count();
        long cancelled = bookings.stream().filter(b -> "CANCELLED".equals(b.getStatus())).count();

        double conversionRate = totalEnq == 0 ? 0.0 : BigDecimal.valueOf((confirmed * 100.0) / totalEnq)
                .setScale(1, RoundingMode.HALF_UP).doubleValue();

        BigDecimal revenue = bookings.stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))
                .map(b -> b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        PlanLimits limits = getVendorPlanLimits(vendor);
        boolean detailed = "DETAILED".equalsIgnoreCase(limits.analyticsLevel());

        List<Venue> venues = venueRepository.findByVendorOrderByIdDesc(vendor);
        List<Map<String, Object>> venuePerf = detailed ? buildVenuePerformance(venues, enquiries, bookings) : List.of();
        String mostPopular = detailed
                ? venuePerf.stream()
                        .max(Comparator.comparingLong(m -> ((Number) m.get("bookings")).longValue()))
                        .map(m -> (String) m.get("venueName"))
                        .orElse("N/A")
                : "Upgrade to Premium";

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("startDate", start);
        res.put("endDate", end);
        res.put("totalEnquiries", totalEnq);
        res.put("confirmedBookings", confirmed);
        res.put("rejectedBookings", rejected);
        res.put("cancelledBookings", cancelled);
        res.put("conversionRate", detailed ? conversionRate : 0.0);
        res.put("totalRevenue", revenue);
        res.put("mostPopularVenue", mostPopular);
        res.put("monthlyTrends", detailed ? buildMonthlyRevenue(bookings, 6) : List.of());
        res.put("venuePerformance", venuePerf);
        res.put("analyticsLevel", limits.analyticsLevel());
        res.put("allowReportExport", limits.allowReportExport());
        return res;
    }

    @Transactional
    public String exportAnalyticsCsv(UserAccount vendor, String range, LocalDate from, LocalDate to) {
        PlanLimits limits = getVendorPlanLimits(vendor);
        if (!limits.allowReportExport()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Report Export requires the Vendors Pro (₹2,499) subscription plan.");
        }
        Map<String, Object> analytics = getAnalytics(vendor, range, from, to);
        StringBuilder csv = new StringBuilder();
        csv.append("Metric,Value\n");
        csv.append("Plan,").append(limits.planName()).append("\n");
        csv.append("Date Range,").append(analytics.get("startDate")).append(" to ").append(analytics.get("endDate")).append("\n");
        csv.append("Total Enquiries,").append(analytics.get("totalEnquiries")).append("\n");
        csv.append("Confirmed Bookings,").append(analytics.get("confirmedBookings")).append("\n");
        csv.append("Rejected Bookings,").append(analytics.get("rejectedBookings")).append("\n");
        csv.append("Cancelled Bookings,").append(analytics.get("cancelledBookings")).append("\n");
        csv.append("Conversion Rate (%),").append(analytics.get("conversionRate")).append("\n");
        csv.append("Total Revenue (INR),").append(analytics.get("totalRevenue")).append("\n");
        csv.append("Most Popular Venue,\"").append(String.valueOf(analytics.get("mostPopularVenue")).replace("\"", "\"\"")).append("\"\n\n");
        csv.append("Venue,Enquiries,Bookings,Revenue\n");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> perf = (List<Map<String, Object>>) analytics.get("venuePerformance");
        if (perf != null) {
            for (Map<String, Object> row : perf) {
                csv.append("\"").append(String.valueOf(row.get("venueName")).replace("\"", "\"\"")).append("\",")
                        .append(row.get("enquiries")).append(",")
                        .append(row.get("bookings")).append(",")
                        .append(row.get("revenue")).append("\n");
            }
        }
        return csv.toString();
    }

    // ==================== PUBLIC VENUE SEARCH ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchPublicVenues(String city, String venueType, Integer guests, BigDecimal maxBudget, String query) {
        return venueRepository.findByActiveTrueAndFlaggedFalseOrderByIdDesc().stream()
                .filter(v -> v.getVendor().getVerificationStatus() == VerificationStatus.APPROVED && !v.getVendor().isSuspended())
                .filter(v -> !isNotBlank(city) || (v.getCity() != null && v.getCity().toLowerCase().contains(city.trim().toLowerCase())))
                .filter(v -> !isNotBlank(venueType) || (v.getVenueType() != null && v.getVenueType().equalsIgnoreCase(venueType.trim())))
                .filter(v -> guests == null || (v.getMaxCapacity() != null && v.getMaxCapacity() >= guests))
                .filter(v -> maxBudget == null || (v.getPricePerDay() != null && v.getPricePerDay().compareTo(maxBudget) <= 0))
                .filter(v -> !isNotBlank(query) || matchesQuery(v, query.trim().toLowerCase()))
                .map(v -> toPublicVenueMap(v))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPublicVenueDetail(Long id) {
        Venue v = venueRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found."));
        if (!v.isActive() || v.isFlagged()
                || v.getVendor() == null
                || v.getVendor().isSuspended()
                || v.getVendor().getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue is not available.");
        }
        return toPublicVenueMap(v);
    }

    // ==================== HELPERS ====================

    private Venue requireOwnedVenue(UserAccount vendor, Long venueId) {
        if (venueId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Venue ID is required.");
        }
        return venueRepository.findByIdAndVendor(venueId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found or access denied."));
    }

    private void ensureDateAvailableForConfirmation(Venue venue, LocalDate date, Long currentBookingId) {
        if (date == null) return;
        boolean alreadyConfirmed = bookingRepository.findByVenueOrderByIdDesc(venue).stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus())
                        && (currentBookingId == null || !b.getId().equals(currentBookingId)))
                .anyMatch(b -> {
                    List<DateRange> ranges = DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEventEndDate());
                    if (ranges.isEmpty()) {
                        return date.equals(b.getEventDate());
                    }
                    return ranges.stream().anyMatch(dr -> !date.isBefore(dr.startDate()) && !date.isAfter(dr.effectiveEnd()));
                });
        if (alreadyConfirmed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Overlap prevented: " + venue.getVenueName() + " is already CONFIRMED for " + date + ".");
        }
        Optional<VenueAvailability> avail = availabilityRepository.findByVenueAndAvailabilityDate(venue, date);
        if (avail.isPresent() && "BLOCKED".equals(avail.get().getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Date " + date + " is manually BLOCKED for " + venue.getVenueName() + ".");
        }
    }

    private void syncAvailabilityWithBooking(VenueBooking b) {
        for (DateRange dr : DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEventEndDate())) {
            LocalDate cur = dr.startDate();
            LocalDate end = dr.effectiveEnd();
            while (!cur.isAfter(end)) {
                VenueAvailability avail = availabilityRepository.findByVenueAndAvailabilityDate(b.getVenue(), cur)
                        .orElseGet(VenueAvailability::new);
                avail.setVenue(b.getVenue());
                avail.setAvailabilityDate(cur);
                avail.setBookingId(b.getId());
                avail.setUpdatedAt(LocalDateTime.now());
                if ("CONFIRMED".equals(b.getStatus())) {
                    avail.setStatus("BOOKED");
                    avail.setNote("Confirmed: " + b.getBookingCode() + " (" + b.getCustomerName() + ")");
                } else if ("PENDING".equals(b.getStatus())) {
                    avail.setStatus("PENDING");
                    avail.setNote("Pending: " + b.getBookingCode());
                } else {
                    avail.setStatus("AVAILABLE");
                    avail.setBookingId(null);
                    avail.setNote("Released from " + b.getBookingCode());
                }
                availabilityRepository.save(avail);
                cur = cur.plusDays(1);
            }
        }
    }

    private VenueBooking createPendingBookingFromEnquiry(VenueEnquiry enq) {
        VenueBooking b = new VenueBooking();
        b.setBookingCode("VBK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        b.setVenue(enq.getVenue());
        b.setVendor(enq.getVendor());
        b.setRequester(enq.getRequester());
        b.setEventId(enq.getEventId());
        b.setEventName(enq.getEventName());
        b.setEventTime(enq.getEventTime());
        b.setCustomerName(enq.getCustomerName());
        b.setCustomerEmail(enq.getCustomerEmail());
        b.setCustomerMobile(enq.getCustomerMobile());
        b.setEventType(enq.getEventType());
        b.setEventDate(enq.getEventDate());
        b.setEventEndDate(enq.getEventEndDate());
        b.setDateRangesJson(enq.getDateRangesJson());
        b.setGuestCount(enq.getGuestCount());
        b.setTotalAmount(enq.getBudget() != null ? enq.getBudget() : enq.getVenue().getPricePerDay());
        b.setStatus("PENDING");
        b.setCreatedAt(LocalDateTime.now());
        b.setUpdatedAt(LocalDateTime.now());
        b.setHistoryLog("Created from Enquiry " + enq.getEnquiryCode());
        VenueBooking saved = bookingRepository.save(b);
        syncAvailabilityWithBooking(saved);
        return saved;
    }

    private VenueBooking createPendingBookingFromQuotation(VenueQuotation q) {
        VenueBooking b = new VenueBooking();
        b.setBookingCode("VBK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        b.setVenue(q.getVenue());
        b.setVendor(q.getVendor());
        b.setRequester(q.getEnquiry() != null ? q.getEnquiry().getRequester() : null);
        b.setQuotation(q);
        if (q.getEnquiry() != null) {
            b.setEventId(q.getEnquiry().getEventId());
            b.setEventName(q.getEnquiry().getEventName());
            b.setEventTime(q.getEnquiry().getEventTime());
            b.setEventEndDate(q.getEnquiry().getEventEndDate());
            b.setDateRangesJson(q.getEnquiry().getDateRangesJson());
        }
        b.setCustomerName(q.getCustomerName());
        b.setCustomerEmail(q.getCustomerEmail());
        b.setCustomerMobile(q.getCustomerMobile());
        b.setEventType(q.getEnquiry() != null ? q.getEnquiry().getEventType() : "Event");
        b.setEventDate(q.getEventDate());
        b.setGuestCount(q.getEnquiry() != null ? q.getEnquiry().getGuestCount() : q.getVenue().getSeatingCapacity());
        b.setTotalAmount(q.getTotalAmount());
        b.setAdvancePaid(q.getAdvanceAmount());
        b.setStatus("PENDING");
        b.setCreatedAt(LocalDateTime.now());
        b.setUpdatedAt(LocalDateTime.now());
        b.setHistoryLog("Created from accepted Quotation " + q.getQuotationCode());
        VenueBooking saved = bookingRepository.save(b);
        syncAvailabilityWithBooking(saved);
        return saved;
    }

    private void applyVenueFields(Venue v, Map<String, Object> body) {
        String name = str(body.get("venueName"));
        String type = str(body.get("venueType"));
        String description = str(body.get("description"));
        String country = str(body.get("country"));
        String state = str(body.get("state"));
        String city = str(body.get("city"));
        String areaLocality = str(body.get("areaLocality"));
        String address = str(body.get("address"));
        String pincode = str(body.get("pincode"));
        String mapLink = str(body.get("mapLink"));
        String countryCode = str(body.get("contactCountryCode"));
        String contactNumber = str(body.get("contactNumber"));
        String venueCategory = str(body.get("venueCategory"));

        if (!isNotBlank(name) || !isNotBlank(type) || !isNotBlank(description)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Venue Name, Venue Type, and Venue Description are required.");
        }
        if (!isNotBlank(country) || !isNotBlank(state) || !isNotBlank(city)
                || !isNotBlank(areaLocality) || !isNotBlank(address) || !isNotBlank(pincode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All location fields (Country, State, City, Area/Locality, Complete Address, PIN Code) are required.");
        }
        if (!isNotBlank(mapLink)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google Maps Location URL is required.");
        }
        if (!isValidMapsUrl(mapLink.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid Google Maps URL (starting with http:// or https://).");
        }
        if (!isValidPostalCode(country.trim(), pincode.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid PIN / Postal Code format for " + country.trim() + ".");
        }
        String digitsOnlyPhone = contactNumber == null ? "" : contactNumber.replaceAll("[\\s\\-()]", "");
        if (!isNotBlank(countryCode) || !digitsOnlyPhone.matches("^[0-9]{7,15}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid Country Code and Contact Phone Number (7-15 digits) are required.");
        }
        if (!isNotBlank(venueCategory) || !(venueCategory.trim().equalsIgnoreCase("Indoor") || venueCategory.trim().equalsIgnoreCase("Outdoor"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Venue Category must be Indoor or Outdoor.");
        }

        v.setVenueName(name.trim());
        v.setVenueType(type.trim());
        v.setDescription(description.trim());
        v.setOwnerName(trimOrNull(str(body.get("ownerName"))));
        v.setContactCountryCode(countryCode.trim());
        v.setContactNumber(digitsOnlyPhone);
        v.setEmail(trimOrNull(str(body.get("email"))));
        v.setAddress(address.trim());
        v.setAreaLocality(areaLocality.trim());
        v.setCity(city.trim());
        v.setState(state.trim());
        v.setCountry(country.trim());
        v.setPincode(pincode.trim());
        v.setMapLink(mapLink.trim());
        v.setVenueCategory(venueCategory.trim().equalsIgnoreCase("Outdoor") ? "Outdoor" : "Indoor");

        v.setMinCapacity(toInt(body.get("minCapacity"), 50));
        v.setMaxCapacity(toInt(body.get("maxCapacity"), 500));
        v.setSeatingCapacity(toInt(body.get("seatingCapacity"), 350));
        v.setFloatingCapacity(toInt(body.get("floatingCapacity"), 500));

        v.setParking(toBool(body.get("parking"), true));
        v.setAirConditioning(toBool(body.get("airConditioning"), true));
        v.setCateringArea(toBool(body.get("cateringArea"), true));
        v.setStage(toBool(body.get("stage"), true));
        v.setDiningArea(toBool(body.get("diningArea"), true));
        v.setDecoration(toBool(body.get("decoration"), false));
        v.setPowerBackup(toBool(body.get("powerBackup"), true));
        v.setWifi(toBool(body.get("wifi"), true));
        v.setChangingRooms(toBool(body.get("changingRooms"), true));
        v.setSecurity(toBool(body.get("security"), true));
        v.setGenerator(toBool(body.get("generator"), true));
        v.setOtherFacilities(trimOrNull(str(body.get("otherFacilities"))));

        v.setPricePerDay(toDecimal(body.get("pricePerDay"), new BigDecimal("50000.00")));
        v.setPricePerHour(toDecimal(body.get("pricePerHour"), BigDecimal.ZERO));
        v.setWeekdayPrice(toDecimal(body.get("weekdayPrice"), v.getPricePerDay()));
        v.setWeekendPrice(toDecimal(body.get("weekendPrice"), v.getPricePerDay()));
        v.setAdvanceAmount(toDecimal(body.get("advanceAmount"), BigDecimal.ZERO));
        Object rawInfo = body.get("customerUpdateInfo");
        if (rawInfo instanceof Map<?, ?> infoMap) {
            @SuppressWarnings("unchecked")
            Map<String, Object> castMap = (Map<String, Object>) infoMap;
            v.setCustomerUpdateInfoJson(VendorClientInfoHelper.serializeCustomerInfo(castMap));
        }
    }

    private static boolean isValidMapsUrl(String url) {
        return url.matches("^https?://.+");
    }

    private static boolean isValidPostalCode(String country, String code) {
        return switch (country.toLowerCase()) {
            case "india" -> code.matches("^[1-9][0-9]{5}$");
            case "united states", "usa" -> code.matches("^\\d{5}(-\\d{4})?$");
            case "united kingdom", "uk" -> code.matches("^[A-Za-z0-9\\s-]{3,10}$");
            case "canada" -> code.matches("^[A-Za-z]\\d[A-Za-z][ -]?\\d[A-Za-z]\\d$");
            case "australia" -> code.matches("^\\d{4}$");
            default -> code.matches("^[A-Za-z0-9\\s-]{3,12}$");
        };
    }

    private List<Map<String, Object>> buildMonthlyRevenue(List<VenueBooking> bookings, int months) {
        YearMonth now = YearMonth.now();
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            long count = bookings.stream()
                    .filter(b -> ("CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))
                            && b.getEventDate() != null && YearMonth.from(b.getEventDate()).equals(ym))
                    .count();
            BigDecimal rev = bookings.stream()
                    .filter(b -> ("CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))
                            && b.getEventDate() != null && YearMonth.from(b.getEventDate()).equals(ym))
                    .map(b -> b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("month", ym.toString());
            m.put("bookings", count);
            m.put("revenue", rev);
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> buildVenuePerformance(List<Venue> venues, List<VenueEnquiry> enquiries, List<VenueBooking> bookings) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Venue v : venues) {
            long enqCount = enquiries.stream().filter(e -> e.getVenue().getId().equals(v.getId())).count();
            long bookCount = bookings.stream().filter(b -> b.getVenue().getId().equals(v.getId()) && ("CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))).count();
            BigDecimal rev = bookings.stream()
                    .filter(b -> b.getVenue().getId().equals(v.getId()) && ("CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus())))
                    .map(b -> b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("venueId", v.getId());
            m.put("venueName", v.getVenueName());
            m.put("enquiries", enqCount);
            m.put("bookings", bookCount);
            m.put("revenue", rev);
            list.add(m);
        }
        return list;
    }

    public List<String> getVenuePhotoUrls(Venue v) {
        if (v == null) return List.of();
        List<String> urls = mediaRepository.findByVenueOrderByIdDesc(v).stream()
                .filter(vm -> "PHOTO".equalsIgnoreCase(vm.getMediaType()))
                .map(vm -> "/api/public/venues/media/" + vm.getFileName())
                .toList();
        if (urls.isEmpty() && isNotBlank(v.getCoverImageFileName())) {
            return List.of("/api/public/venues/media/" + v.getCoverImageFileName());
        }
        return urls;
    }

    public List<String> getVenueVideoUrls(Venue v) {
        if (v == null) return List.of();
        return mediaRepository.findByVenueOrderByIdDesc(v).stream()
                .filter(vm -> "VIDEO".equalsIgnoreCase(vm.getMediaType()))
                .map(vm -> "/api/public/venues/media/" + vm.getFileName())
                .toList();
    }

    private Map<String, Object> toVenueMap(Venue v, boolean includeMedia) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", v.getId());
        m.put("vendorId", v.getVendor().getId());
        m.put("venueName", v.getVenueName());
        m.put("venueType", v.getVenueType());
        m.put("description", v.getDescription());
        m.put("ownerName", v.getOwnerName());
        m.put("contactCountryCode", v.getContactCountryCode());
        m.put("contactNumber", v.getContactNumber());
        m.put("venueCategory", v.getVenueCategory());
        m.put("email", v.getEmail());
        m.put("address", v.getAddress());
        m.put("areaLocality", v.getAreaLocality());
        m.put("city", v.getCity());
        m.put("state", v.getState());
        m.put("country", v.getCountry());
        m.put("pincode", v.getPincode());
        m.put("mapLink", v.getMapLink());
        m.put("minCapacity", v.getMinCapacity());
        m.put("maxCapacity", v.getMaxCapacity());
        m.put("seatingCapacity", v.getSeatingCapacity());
        m.put("floatingCapacity", v.getFloatingCapacity());
        m.put("parking", v.isParking());
        m.put("airConditioning", v.isAirConditioning());
        m.put("cateringArea", v.isCateringArea());
        m.put("stage", v.isStage());
        m.put("diningArea", v.isDiningArea());
        m.put("decoration", v.isDecoration());
        m.put("powerBackup", v.isPowerBackup());
        m.put("wifi", v.isWifi());
        m.put("changingRooms", v.isChangingRooms());
        m.put("security", v.isSecurity());
        m.put("generator", v.isGenerator());
        m.put("otherFacilities", v.getOtherFacilities());
        m.put("pricePerDay", v.getPricePerDay());
        m.put("pricePerHour", v.getPricePerHour());
        m.put("weekdayPrice", v.getWeekdayPrice());
        m.put("weekendPrice", v.getWeekendPrice());
        m.put("seasonalPrice", v.getSeasonalPrice());
        m.put("specialEventPrice", v.getSpecialEventPrice());
        m.put("additionalCharges", v.getAdditionalCharges());
        m.put("decorationCharges", v.getDecorationCharges());
        m.put("cateringCharges", v.getCateringCharges());
        m.put("advanceAmount", v.getAdvanceAmount());
        m.put("coverImageUrl", isNotBlank(v.getCoverImageFileName()) ? "/api/public/venues/media/" + v.getCoverImageFileName() : null);
        m.put("active", v.isActive());
        m.put("flagged", v.isFlagged());
        m.put("customerUpdateInfo", VendorClientInfoHelper.extractVenueInfo(v));
        if (includeMedia) {
            List<VenueMedia> mediaRows = mediaRepository.findByVenueOrderByIdDesc(v);
            List<Map<String, Object>> mediaMaps = mediaRows.stream().map(this::toMediaMap).toList();
            m.put("media", mediaMaps);
            List<String> photoUrls = mediaRows.stream()
                    .filter(vm -> "PHOTO".equalsIgnoreCase(vm.getMediaType()))
                    .map(vm -> "/api/public/venues/media/" + vm.getFileName())
                    .toList();
            if (photoUrls.isEmpty() && isNotBlank(v.getCoverImageFileName())) {
                photoUrls = List.of("/api/public/venues/media/" + v.getCoverImageFileName());
            }
            List<String> videoUrls = mediaRows.stream()
                    .filter(vm -> "VIDEO".equalsIgnoreCase(vm.getMediaType()))
                    .map(vm -> "/api/public/venues/media/" + vm.getFileName())
                    .toList();
            m.put("photos", photoUrls);
            m.put("videos", videoUrls);
        } else {
            m.put("photos", isNotBlank(v.getCoverImageFileName()) ? List.of("/api/public/venues/media/" + v.getCoverImageFileName()) : List.of());
            m.put("videos", List.of());
        }
        return m;
    }

    private Map<String, Object> toPublicVenueMap(Venue v) {
        Map<String, Object> m = toVenueMap(v, true);
        // Strip sensitive vendor personal info on public endpoint
        m.remove("email");
        m.remove("contactNumber");
        String company = profileRepository.findByUserAccount(v.getVendor())
                .map(VendorProfile::getCompanyName)
                .orElse(v.getVendor().getOrganizationName() != null ? v.getVendor().getOrganizationName() : "Verified Venue Partner");
        m.put("vendorCompanyName", company);
        List<Integer> ratingScores = new ArrayList<>();
        if (partnerWorkReviewRepository != null && v.getVendor() != null) {
            partnerWorkReviewRepository.findByPartnerUserIdOrderByCreatedAtDescIdDesc(v.getVendor().getId()).stream()
                    .filter(r -> r.getRating() != null
                            && "VENUE".equalsIgnoreCase(r.getWorkType())
                            && Objects.equals(v.getId(), r.getWorkId()))
                    .map(PartnerWorkReview::getRating)
                    .forEach(ratingScores::add);
        }
        if (reviewRepository != null) {
            reviewRepository.findByTargetTypeAndTargetIdOrderByIdDesc("VENUE", v.getId()).stream()
                    .map(BookingReview::getRating)
                    .filter(Objects::nonNull)
                    .forEach(ratingScores::add);
        }
        double avgRating = ratingScores.isEmpty() ? 0.0
                : Math.round(ratingScores.stream().mapToInt(Integer::intValue).average().orElse(0.0) * 10.0) / 10.0;
        m.put("avgRating", avgRating);
        m.put("ratingCount", ratingScores.size());
        return m;
    }

    private Map<String, Object> toMediaMap(VenueMedia vm) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", vm.getId());
        m.put("venueId", vm.getVenue().getId());
        m.put("venueName", vm.getVenue().getVenueName());
        m.put("mediaType", vm.getMediaType());
        m.put("url", "/api/public/venues/media/" + vm.getFileName());
        m.put("originalName", vm.getOriginalName());
        m.put("title", vm.getTitle());
        m.put("fileSize", vm.getFileSize());
        m.put("cover", vm.isCover());
        m.put("createdAt", vm.getCreatedAt());
        return m;
    }

    private Map<String, Object> toAvailabilityMap(VenueAvailability a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("venueId", a.getVenue().getId());
        m.put("date", a.getAvailabilityDate().toString());
        m.put("status", a.getStatus());
        m.put("note", a.getNote());
        m.put("bookingId", a.getBookingId());
        return m;
    }

    private Map<String, Object> toEnquiryMap(VenueEnquiry e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("enquiryCode", e.getEnquiryCode());
        m.put("venueId", e.getVenue().getId());
        m.put("venueName", e.getVenue().getVenueName());
        m.put("eventId", e.getEventId());
        m.put("eventName", e.getEventName());
        String enqMod = resolveEnquiryModule(e);
        m.put("requestingModule", enqMod);
        m.put("requesterRole", enqMod);
        m.put("requesterUserId", e.getRequester() != null ? e.getRequester().getId() : null);
        m.put("requesterTypeLabel", requesterTypeLabel(enqMod));
        m.put("requesterVerifiedBadge", requesterVerifiedBadge(enqMod));
        m.put("requesterVerified", e.getRequester() != null && e.getRequester().getVerificationStatus() == VerificationStatus.APPROVED);
        m.put("customerName", e.getCustomerName());
        m.put("customerEmail", e.getCustomerEmail());
        m.put("customerMobile", e.getCustomerMobile());
        m.put("eventType", e.getEventType());
        m.put("eventDate", e.getEventDate() != null ? e.getEventDate().toString() : null);
        m.put("eventEndDate", e.getEventEndDate() != null ? e.getEventEndDate().toString() : null);
        List<DateRange> enqRanges = DateRangeHelper.parseJson(e.getDateRangesJson(), e.getEventDate(), e.getEventEndDate());
        m.put("dateRanges", DateRangeHelper.toMapList(enqRanges));
        m.put("dateRangesSummary", DateRangeHelper.formatSummary(enqRanges));
        m.put("eventTime", e.getEventTime());
        m.put("meetingScheduledAt", e.getMeetingScheduledAt() != null ? e.getMeetingScheduledAt().toString() : null);
        m.put("meetingLinkOrPlace", e.getMeetingLinkOrPlace());
        m.put("guestCount", e.getGuestCount());
        m.put("budget", e.getBudget());
        m.put("message", e.getMessage());
        m.put("status", e.getStatus());
        m.put("createdAt", e.getCreatedAt());
        return m;
    }

    private Map<String, Object> toQuotationMap(VenueQuotation q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("quotationCode", q.getQuotationCode());
        m.put("venueId", q.getVenue().getId());
        m.put("venueName", q.getVenue().getVenueName());
        m.put("enquiryId", q.getEnquiry() != null ? q.getEnquiry().getId() : null);
        String qMod = q.getEnquiry() != null ? resolveEnquiryModule(q.getEnquiry()) : "PUBLIC";
        m.put("requestingModule", qMod);
        m.put("requesterRole", qMod);
        m.put("requesterTypeLabel", requesterTypeLabel(qMod));
        m.put("requesterVerifiedBadge", requesterVerifiedBadge(qMod));
        m.put("customerName", q.getCustomerName());
        m.put("customerEmail", q.getCustomerEmail());
        m.put("customerMobile", q.getCustomerMobile());
        m.put("eventDate", q.getEventDate() != null ? q.getEventDate().toString() : null);
        m.put("venueRentalPrice", q.getVenueRentalPrice());
        m.put("additionalCharges", q.getAdditionalCharges());
        m.put("decorationCharges", q.getDecorationCharges());
        m.put("cateringCharges", q.getCateringCharges());
        m.put("discount", q.getDiscount());
        m.put("taxAmount", q.getTaxAmount());
        m.put("totalAmount", q.getTotalAmount());
        m.put("advanceAmount", q.getAdvanceAmount());
        m.put("remainingAmount", q.getRemainingAmount());
        m.put("validUntil", q.getValidUntil() != null ? q.getValidUntil().toString() : null);
        m.put("termsAndConditions", q.getTermsAndConditions());
        m.put("status", q.getStatus());
        VenueBooking linkedVb = q.getVendor() != null ? bookingRepository.findByVendorOrderByIdDesc(q.getVendor()).stream()
                .filter(b -> b.getQuotation() != null && Objects.equals(b.getQuotation().getId(), q.getId()))
                .findFirst().orElse(null) : null;
        BigDecimal totalAmt = q.getTotalAmount() != null ? q.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paidAmt = linkedVb != null && linkedVb.getAdvancePaid() != null ? linkedVb.getAdvancePaid() : BigDecimal.ZERO;
        String payStatus = linkedVb != null && isNotBlank(linkedVb.getPaymentStatus()) ? linkedVb.getPaymentStatus() : "PENDING";
        m.put("paidAmount", paidAmt);
        m.put("pendingAmount", totalAmt.subtract(paidAmt).max(BigDecimal.ZERO));
        m.put("paymentStatus", payStatus);
        m.put("bookingId", linkedVb != null ? linkedVb.getId() : null);
        m.put("pdfUrl", "/api/vendor/quotations/" + q.getId() + "/pdf");
        return m;
    }

    private Map<String, Object> toBookingMap(VenueBooking b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("bookingCode", b.getBookingCode());
        m.put("venueId", b.getVenue().getId());
        m.put("venueName", b.getVenue().getVenueName());
        m.put("venueCity", b.getVenue().getCity());
        String bMod = resolveBookingModule(b);
        m.put("requestingModule", bMod);
        m.put("requesterRole", bMod);
        m.put("requesterUserId", b.getRequester() != null ? b.getRequester().getId() : null);
        m.put("requesterTypeLabel", requesterTypeLabel(bMod));
        m.put("requesterVerifiedBadge", requesterVerifiedBadge(bMod));
        m.put("requesterVerified", b.getRequester() != null && b.getRequester().getVerificationStatus() == VerificationStatus.APPROVED);
        m.put("customerName", b.getCustomerName());
        m.put("customerEmail", b.getCustomerEmail());
        m.put("customerMobile", b.getCustomerMobile());
        m.put("eventType", b.getEventType());
        m.put("eventId", b.getEventId());
        m.put("eventName", b.getEventName());
        m.put("eventTime", b.getEventTime());
        m.put("eventDate", b.getEventDate() != null ? b.getEventDate().toString() : null);
        m.put("eventEndDate", b.getEventEndDate() != null ? b.getEventEndDate().toString() : null);
        List<DateRange> bkRanges = DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEventEndDate());
        m.put("dateRanges", DateRangeHelper.toMapList(bkRanges));
        m.put("dateRangesSummary", DateRangeHelper.formatSummary(bkRanges));
        m.put("guestCount", b.getGuestCount());
        BigDecimal totalAmt = b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paidAmt = b.getAdvancePaid() != null && !"PENDING".equalsIgnoreCase(b.getPaymentStatus()) ? b.getAdvancePaid() : BigDecimal.ZERO;
        m.put("totalAmount", b.getTotalAmount());
        m.put("advancePaid", b.getAdvancePaid());
        m.put("advanceAmount", b.getQuotation() != null ? b.getQuotation().getAdvanceAmount() : b.getAdvancePaid());
        m.put("remainingBalance", totalAmt.subtract(paidAmt).max(BigDecimal.ZERO));
        m.put("quotationId", b.getQuotation() != null ? b.getQuotation().getId() : null);
        m.put("paymentStatus", b.getPaymentStatus());
        m.put("status", b.getStatus());
        m.put("reviewed", b.getRequester() != null && b.getId() != null
                && reviewRepository.existsByReviewerAndTargetTypeAndBookingId(b.getRequester(), "VENUE", b.getId()));
        m.put("notes", b.getNotes());
        m.put("historyLog", b.getHistoryLog());
        m.put("createdAt", b.getCreatedAt());
        return m;
    }

    private Map<String, Object> toLocationMap(VendorLocation l) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", l.getId());
        m.put("locationName", l.getLocationName());
        m.put("branchCode", l.getBranchCode());
        m.put("address", l.getAddress());
        m.put("city", l.getCity());
        m.put("state", l.getState());
        m.put("country", l.getCountry());
        m.put("pincode", l.getPincode());
        m.put("contactPerson", l.getContactPerson());
        m.put("contactPhone", l.getContactPhone());
        m.put("linkedVenueId", l.getLinkedVenueId());
        m.put("active", l.isActive());
        return m;
    }

    private Map<String, Object> toTeamMap(VendorTeamMember t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("fullName", t.getFullName());
        m.put("email", t.getEmail());
        m.put("phone", t.getPhone());
        m.put("role", t.getRole());
        m.put("permissions", t.getPermissions());
        m.put("active", t.isActive());
        m.put("invitedAt", t.getInvitedAt());
        return m;
    }

    private boolean matchesQuery(Venue v, String q) {
        return (v.getVenueName() != null && v.getVenueName().toLowerCase().contains(q))
                || (v.getVenueType() != null && v.getVenueType().toLowerCase().contains(q))
                || (v.getCity() != null && v.getCity().toLowerCase().contains(q))
                || (v.getDescription() != null && v.getDescription().toLowerCase().contains(q));
    }

    private static String storeFile(MultipartFile file, Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        String original = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String safeName = UUID.randomUUID() + "_" + original.replaceAll("[^a-zA-Z0-9._-]", "_");
        Files.copy(file.getInputStream(), targetDir.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
        return safeName;
    }

    private static String getExtension(String name) {
        int idx = name.lastIndexOf('.');
        return idx >= 0 && idx < name.length() - 1 ? name.substring(idx + 1).toLowerCase() : "";
    }

    private static String resolveEnquiryModule(VenueEnquiry e) {
        if (e == null) return "PUBLIC";
        if (isNotBlank(e.getRequestingModule())) return e.getRequestingModule().trim().toUpperCase(Locale.ROOT);
        if (e.getRequester() != null && e.getRequester().getRole() != null) return e.getRequester().getRole().name();
        return "PUBLIC";
    }

    private static String resolveBookingModule(VenueBooking b) {
        if (b == null) return "PUBLIC";
        if (b.getRequester() != null && b.getRequester().getRole() != null) return b.getRequester().getRole().name();
        if (b.getQuotation() != null && b.getQuotation().getEnquiry() != null) return resolveEnquiryModule(b.getQuotation().getEnquiry());
        return "PUBLIC";
    }

    private static boolean matchesRequesterRole(String actualRole, String filter) {
        if (!isNotBlank(filter) || "ALL".equalsIgnoreCase(filter)) return true;
        String f = filter.trim().toUpperCase(Locale.ROOT);
        if ("GENERAL".equals(f) || "NON_PRODUCTION".equals(f)) {
            return !"PRODUCTION_HOUSE".equalsIgnoreCase(actualRole);
        }
        return f.equalsIgnoreCase(actualRole);
    }

    private static String requesterTypeLabel(String role) {
        if ("PRODUCTION_HOUSE".equalsIgnoreCase(role)) return "Production Company";
        if ("CASTING".equalsIgnoreCase(role)) return "Casting Company";
        if ("EVENT_MANAGEMENT".equalsIgnoreCase(role)) return "Event Organizer";
        return "Client";
    }

    private static String requesterVerifiedBadge(String role) {
        if ("PRODUCTION_HOUSE".equalsIgnoreCase(role)) return "Verified Production Company";
        if ("CASTING".equalsIgnoreCase(role)) return "Verified Casting Company";
        return "Verified Partner";
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String strOrDefault(Object o, String def) {
        String s = str(o);
        return isNotBlank(s) ? s.trim() : def;
    }
    private static boolean isNotBlank(String s) { return s != null && !s.trim().isEmpty(); }
    private static String trimOrNull(String s) { return isNotBlank(s) ? s.trim() : null; }
    private static Integer toInt(Object o, Integer def) {
        if (o == null || String.valueOf(o).isBlank()) return def;
        return Integer.parseInt(String.valueOf(o).trim());
    }
    private static Long toLong(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        return Long.parseLong(String.valueOf(o).trim());
    }
    private static BigDecimal toDecimal(Object o, BigDecimal def) {
        if (o == null || String.valueOf(o).isBlank()) return def;
        return new BigDecimal(String.valueOf(o).trim());
    }
    private static boolean toBool(Object o, boolean def) {
        if (o == null) return def;
        if (o instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(o));
    }
    private static LocalDate parseDate(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        return LocalDate.parse(String.valueOf(o).trim());
    }
    private static LocalDateTime parseDateTime(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        String s = String.valueOf(o).trim();
        if (s.length() == 16) s += ":00";
        return LocalDateTime.parse(s);
    }
}
