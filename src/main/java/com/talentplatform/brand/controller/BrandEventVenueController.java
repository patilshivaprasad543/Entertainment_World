package com.talentplatform.brand.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.SessionAuthService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.EventVenueEnquiry;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.EventVenueEnquiryRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
public class BrandEventVenueController {

    private static final List<String> DEFAULT_SPECIALTIES = List.of(
            "Product Launch", "Expo", "Pop-Up Store", "Influencer Mixer", "Corporate Summit"
    );

    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;
    private final UserAccountRepository userAccountRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final VenueRepository venueRepository;
    private final VenueBookingRepository venueBookingRepository;
    private final NetworkConnectionRepository networkConnectionRepository;
    private final EventVenueEnquiryRepository enquiryRepository;
    private final VendorNotificationRepository vendorNotificationRepository;
    private final NotificationRepository brandNotificationRepository;
    private final BrandProfileRepository brandProfileRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.EventAgreementService eventAgreementService;

    public BrandEventVenueController(
            WorkspaceAccessService accessService,
            SessionAuthService sessionAuthService,
            UserAccountRepository userAccountRepository,
            OrganizerProfileRepository organizerProfileRepository,
            VenueRepository venueRepository,
            VenueBookingRepository venueBookingRepository,
            NetworkConnectionRepository networkConnectionRepository,
            EventVenueEnquiryRepository enquiryRepository,
            VendorNotificationRepository vendorNotificationRepository,
            NotificationRepository brandNotificationRepository,
            BrandProfileRepository brandProfileRepository
    ) {
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
        this.userAccountRepository = userAccountRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.venueRepository = venueRepository;
        this.venueBookingRepository = venueBookingRepository;
        this.networkConnectionRepository = networkConnectionRepository;
        this.enquiryRepository = enquiryRepository;
        this.vendorNotificationRepository = vendorNotificationRepository;
        this.brandNotificationRepository = brandNotificationRepository;
        this.brandProfileRepository = brandProfileRepository;
    }

    @GetMapping("/api/v1/brand/{brandId}/events-venues/companies")
    public List<Map<String, Object>> discoverEventCompanies(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "city", required = false) String cityFilter,
            @RequestParam(value = "specialty", required = false) String specialtyFilter,
            HttpServletRequest request
    ) {
        var membership = accessService.requireAccess(request, brandId);
        UserAccount brandUser = membership.user();

        List<UserAccount> organizers = userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.EVENT_MANAGEMENT));
        Map<Long, OrganizerProfile> profileByUserId = organizerProfileRepository.findAll().stream()
                .filter(p -> p.getUserAccount() != null && p.getUserAccount().getId() != null)
                .collect(Collectors.toMap(p -> p.getUserAccount().getId(), p -> p, (a, b) -> a));

        List<Venue> activeVenues = venueRepository.findByActiveTrueAndFlaggedFalseOrderByIdDesc();
        List<VenueBooking> allBookings = venueBookingRepository.findAll();

        String qLower = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String cityLower = cityFilter == null ? "" : cityFilter.trim().toLowerCase(Locale.ROOT);
        String specLower = specialtyFilter == null ? "" : specialtyFilter.trim().toLowerCase(Locale.ROOT);

        List<Map<String, Object>> results = new ArrayList<>();
        for (UserAccount org : organizers) {
            OrganizerProfile prof = profileByUserId.get(org.getId());
            String companyName = firstNonBlank(
                    prof != null ? prof.getCompanyName() : null,
                    org.getOrganizationName(),
                    org.getFullName(),
                    "Event Management Partner"
            );
            String companyEmail = firstNonBlank(
                    prof != null ? prof.getEmail() : null,
                    org.getEmail(),
                    ""
            );
            if (companyEmail.isBlank()) continue;

            String city = prof != null && isNotBlank(prof.getCity()) ? prof.getCity().trim() : "";
            String area = prof != null && isNotBlank(prof.getArea()) ? prof.getArea().trim() : "";
            String state = prof != null && isNotBlank(prof.getState()) ? prof.getState().trim() : "";
            String serviceAreas = buildServiceAreas(city, area, state);
            String rawSpec = prof != null && isNotBlank(prof.getSpecialization()) ? prof.getSpecialization().trim() : "";
            List<String> specialties = parseSpecialties(rawSpec);

            // Match venues in organizer's city/area or previously booked by this organizer
            Set<Long> bookedVenueIds = allBookings.stream()
                    .filter(b -> b.getRequester() != null && Objects.equals(b.getRequester().getId(), org.getId()) && b.getVenue() != null)
                    .map(b -> b.getVenue().getId())
                    .collect(Collectors.toSet());

            List<Venue> matchingVenues = activeVenues.stream()
                    .filter(v -> bookedVenueIds.contains(v.getId())
                            || (!city.isBlank() && city.equalsIgnoreCase(nullSafe(v.getCity())))
                            || (!area.isBlank() && area.equalsIgnoreCase(nullSafe(v.getAreaLocality()))))
                    .toList();

            if (matchingVenues.isEmpty() && city.isBlank()) {
                matchingVenues = activeVenues.stream().limit(6).toList();
            }

            List<Map<String, Object>> listedVenues = matchingVenues.stream()
                    .limit(12)
                    .map(v -> {
                        Map<String, Object> vm = new LinkedHashMap<>();
                        vm.put("venueName", v.getVenueName());
                        vm.put("city", nullSafe(v.getCity()));
                        vm.put("areaLocality", nullSafe(v.getAreaLocality()));
                        vm.put("venueCategory", nullSafe(v.getVenueCategory()));
                        vm.put("maxCapacity", v.getMaxCapacity());
                        vm.put("pricePerDay", v.getPricePerDay());
                        return vm;
                    })
                    .toList();

            boolean connected = networkConnectionRepository.existsAcceptedBetween(brandUser, org)
                    || enquiryRepository.existsByBrandIdAndEventCompanyEmailIgnoreCase(brandId, companyEmail);

            // Apply search & pill filters
            if (!qLower.isEmpty()) {
                String haystack = (companyName + " " + companyEmail + " " + serviceAreas + " " + rawSpec + " " + String.join(" ", specialties)
                        + " " + listedVenues.stream().map(v -> v.get("venueName") + " " + v.get("city") + " " + v.get("areaLocality") + " " + v.get("venueCategory")).collect(Collectors.joining(" ")))
                        .toLowerCase(Locale.ROOT);
                if (!matchesWithCityAliases(haystack, qLower)) continue;
            }
            if (!cityLower.isEmpty()) {
                String locStack = (serviceAreas + " " + listedVenues.stream().map(v -> v.get("city") + " " + v.get("areaLocality")).collect(Collectors.joining(" ")))
                        .toLowerCase(Locale.ROOT);
                if (!matchesWithCityAliases(locStack, cityLower)) continue;
            }
            if (!specLower.isEmpty()) {
                String specStack = (rawSpec + " " + String.join(" ", specialties)
                        + " " + listedVenues.stream().map(v -> String.valueOf(v.getOrDefault("venueCategory", ""))).collect(Collectors.joining(" ")))
                        .toLowerCase(Locale.ROOT);
                if (!specStack.contains(specLower)) continue;
            }

            Map<String, Object> card = new LinkedHashMap<>();
            // Strictly identify companies by company_name and company_email — NO database IDs exposed
            String companyPhone = firstNonBlank(
                    prof != null ? prof.getContactNumber() : null,
                    org.getPhone(),
                    ""
            );
            List<EventVenueEnquiry> companyEnquiries = enquiryRepository.findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(companyEmail);
            List<Integer> ratings = companyEnquiries.stream()
                    .map(EventVenueEnquiry::getRating)
                    .filter(Objects::nonNull)
                    .toList();
            double avgRating = ratings.isEmpty() ? 0.0
                    : Math.round(ratings.stream().mapToInt(Integer::intValue).average().orElse(0.0) * 10.0) / 10.0;

            card.put("company_name", companyName);
            card.put("company_email", companyEmail);
            card.put("company_phone", companyPhone);
            card.put("city", city);
            card.put("area", area);
            card.put("state", state);
            card.put("serviceAreas", serviceAreas.isBlank() ? "Pan-India" : serviceAreas);
            card.put("specialties", specialties);
            card.put("availableVenuesCount", matchingVenues.size());
            card.put("listedVenues", listedVenues);
            card.put("connectionStatus", connected ? "Connected" : "New Partner");
            card.put("averageRating", avgRating);
            card.put("ratingCount", ratings.size());
            card.put("aboutUs", prof != null && isNotBlank(prof.getAboutUs()) ? prof.getAboutUs() : "Full-service event production, venue sourcing & brand activation partner.");
            card.put("bio", prof != null ? nullSafe(prof.getBio()) : "");
            card.put("address", prof != null ? nullSafe(prof.getAddress()) : "");
            card.put("website", prof != null ? nullSafe(prof.getWebsite()) : "");
            card.put("socialLinks", prof != null ? nullSafe(prof.getSocialLinks()) : "");
            card.put("logoUrl", prof != null && isNotBlank(prof.getLogoFileName()) ? "/api/organizer/media/" + prof.getLogoFileName() : "");
            card.put("budgetMin", prof != null ? prof.getBudgetMin() : null);
            card.put("budgetMax", prof != null ? prof.getBudgetMax() : null);
            List<Map<String, Object>> recentReviews = companyEnquiries.stream()
                    .filter(ce -> ce.getRating() != null)
                    .limit(5)
                    .map(ce -> {
                        Map<String, Object> rm = new LinkedHashMap<>();
                        rm.put("brandName", ce.getBrandName());
                        rm.put("rating", ce.getRating());
                        rm.put("feedback", nullSafe(ce.getFeedback()));
                        rm.put("ratedAt", ce.getRatedAt() != null ? ce.getRatedAt().toString() : "");
                        return rm;
                    })
                    .toList();
            card.put("recentReviews", recentReviews);
            results.add(card);
        }
        return results;
    }

    @GetMapping("/api/v1/brand/{brandId}/events-venues/enquiries")
    public List<Map<String, Object>> listBrandEnquiries(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        return enquiryRepository.findByBrandIdOrderByCreatedAtDesc(brandId).stream()
                .map(this::toEnquiryMap)
                .toList();
    }

    @PostMapping("/api/v1/brand/{brandId}/events-venues/enquiries")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> submitEnquiry(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        var membership = accessService.requireAccess(request, brandId);
        BrandProfile brand = membership.brand();
        UserAccount brandUser = membership.user();

        String companyName = str(body.get("eventCompanyName"));
        String companyEmail = str(body.get("eventCompanyEmail"));
        String serviceType = str(body.get("serviceType"));
        if (companyName.isBlank() || companyEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected Event Company name and email are required.");
        }
        if (serviceType.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select what you need from this company.");
        }

        EventVenueEnquiry enquiry = new EventVenueEnquiry();
        enquiry.setEnquiryCode(generateEnquiryCode());
        enquiry.setBrandId(brandId);
        enquiry.setBrandName(firstNonBlank(brand.getBrandName(), brandUser.getOrganizationName(), brandUser.getFullName(), "Brand Partner"));
        enquiry.setBrandEmail(firstNonBlank(brand.getAccountEmail(), brandUser.getEmail(), ""));
        enquiry.setBrandPhone(trimToNull(brandUser.getPhone()));
        enquiry.setBrandContactPerson(trimToNull(brand.getContactPerson()));
        enquiry.setEventCompanyName(companyName);
        enquiry.setEventCompanyEmail(companyEmail);
        String resolvedCity = trimToNull(str(body.get("eventCompanyCity")));
        if (resolvedCity == null) {
            resolvedCity = resolveOrganizerAccountByEmail(companyEmail)
                    .flatMap(organizerProfileRepository::findByUserAccount)
                    .map(OrganizerProfile::getCity)
                    .filter(BrandEventVenueController::isNotBlank)
                    .orElse(null);
        }
        enquiry.setEventCompanyCity(resolvedCity);
        enquiry.setServiceType(serviceType);
        enquiry.setSelectedVenueName(trimToNull(str(body.get("selectedVenueName"))));
        enquiry.setEventTypes(joinListOrString(body.get("eventTypes")));
        enquiry.setPlaceLocality(trimToNull(str(body.get("placeLocality"))));
        LocalDate parsedStart = parseDate(str(body.get("startDate")));
        LocalDate parsedEnd = parseDate(str(body.get("endDate")));
        if (parsedStart != null && parsedStart.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past dates are blocked. Start Date must be today or later.");
        }
        if (parsedStart != null && parsedEnd != null && parsedEnd.isBefore(parsedStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End Date cannot be earlier than Start Date.");
        }
        enquiry.setStartDate(parsedStart);
        enquiry.setEndDate(parsedEnd);
        enquiry.setStartTime(trimToNull(str(body.get("startTime"))));
        enquiry.setEndTime(trimToNull(str(body.get("endTime"))));
        enquiry.setSetupBufferHours(trimToNull(str(body.get("setupBufferHours"))));
        enquiry.setBudgetAmount(parseDecimal(body.get("budgetAmount")));
        enquiry.setCurrency(firstNonBlank(str(body.get("currency")), "INR"));
        enquiry.setRateUnit(firstNonBlank(str(body.get("rateUnit")), "Full Event"));
        enquiry.setExpectedGuests(parseInteger(body.get("expectedGuests")));
        enquiry.setSupportNeeded(joinListOrString(body.get("supportNeeded")));
        enquiry.setAttachedPromoVideosJson(serializePromoVideos(body.get("attachedPromoVideos")));
        enquiry.setAdditionalNotes(trimToNull(str(body.get("additionalNotes"))));
        enquiry.setStatus("Enquiry Sent");
        enquiry.setCreatedAt(LocalDateTime.now());
        enquiry.setUpdatedAt(LocalDateTime.now());

        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        // Trigger real-time notification in Event Management Dashboard
        resolveOrganizerAccountByEmail(companyEmail).ifPresent(orgAccount -> {
            String msg = String.format("%s sent a %s enquiry (%s) for %s%s.",
                    saved.getBrandName(),
                    saved.getServiceType(),
                    saved.getEnquiryCode(),
                    saved.getPlaceLocality() != null ? saved.getPlaceLocality() : "your venue/event services",
                    saved.getStartDate() != null ? " on " + saved.getStartDate() : "");
            vendorNotificationRepository.save(new VendorNotification(
                    orgAccount,
                    "New Brand Event & Venue Enquiry",
                    msg,
                    "BRAND_EVENT_ENQUIRY",
                    saved.getId()
            ));
        });

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/v1/brand/{brandId}/events-venues/enquiries/{enquiryCode}/approve")
    @Transactional
    public Map<String, Object> approveBooking(
            @PathVariable("brandId") Long brandId,
            @PathVariable("enquiryCode") String enquiryCode,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        EventVenueEnquiry enquiry = enquiryRepository.findByBrandIdAndEnquiryCode(brandId, enquiryCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found."));
        if ("Declined".equalsIgnoreCase(enquiry.getStatus()) || "Cancelled".equalsIgnoreCase(enquiry.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot approve a declined or cancelled enquiry.");
        }
        enquiry.setStatus("Booked");
        enquiry.setApprovedAt(LocalDateTime.now());
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        resolveOrganizerAccountByEmail(saved.getEventCompanyEmail()).ifPresent(orgAccount -> {
            vendorNotificationRepository.save(new VendorNotification(
                    orgAccount,
                    "Brand Approved Booking",
                    saved.getBrandName() + " approved booking for enquiry " + saved.getEnquiryCode() + ".",
                    "BRAND_EVENT_ENQUIRY_APPROVED",
                    saved.getId()
            ));
        });

        Map<String, Object> out = toEnquiryMap(saved);
        if (eventAgreementService != null) {
            var agr = eventAgreementService.autoCreateFromEnquiry(saved);
            if (agr != null) out.put("agreementCode", agr.getAgreementCode());
        }
        return out;
    }

    @PostMapping("/api/v1/brand/{brandId}/events-venues/enquiries/{enquiryCode}/complete")
    @Transactional
    public Map<String, Object> brandCompleteEnquiry(
            @PathVariable("brandId") Long brandId,
            @PathVariable("enquiryCode") String enquiryCode,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        EventVenueEnquiry enquiry = enquiryRepository.findByBrandIdAndEnquiryCode(brandId, enquiryCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found."));
        String st = enquiry.getStatus() == null ? "" : enquiry.getStatus().toLowerCase(Locale.ROOT);
        if (st.contains("declined") || st.contains("cancelled")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot complete a cancelled or declined enquiry.");
        }
        enquiry.setStatus("Completed");
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        resolveOrganizerAccountByEmail(saved.getEventCompanyEmail()).ifPresent(orgAccount -> {
            vendorNotificationRepository.save(new VendorNotification(
                    orgAccount,
                    "Brand Marked Event Completed",
                    saved.getBrandName() + " marked enquiry " + saved.getEnquiryCode() + " as Completed.",
                    "BRAND_EVENT_ENQUIRY_COMPLETED",
                    saved.getId()
            ));
        });

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/v1/brand/{brandId}/events-venues/enquiries/{enquiryCode}/cancel")
    @Transactional
    public Map<String, Object> brandCancelEnquiry(
            @PathVariable("brandId") Long brandId,
            @PathVariable("enquiryCode") String enquiryCode,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        EventVenueEnquiry enquiry = enquiryRepository.findByBrandIdAndEnquiryCode(brandId, enquiryCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found."));
        String st = enquiry.getStatus() == null ? "" : enquiry.getStatus().toLowerCase(Locale.ROOT);
        if (st.equals("completed")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot cancel a completed event.");
        }
        enquiry.setStatus("Cancelled");
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        resolveOrganizerAccountByEmail(saved.getEventCompanyEmail()).ifPresent(orgAccount -> {
            vendorNotificationRepository.save(new VendorNotification(
                    orgAccount,
                    "Brand Cancelled Enquiry",
                    saved.getBrandName() + " cancelled enquiry " + saved.getEnquiryCode() + ".",
                    "BRAND_EVENT_ENQUIRY_CANCELLED",
                    saved.getId()
            ));
        });

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/v1/brand/{brandId}/events-venues/enquiries/{enquiryCode}/rate")
    @Transactional
    public Map<String, Object> rateCompletedEnquiry(
            @PathVariable("brandId") Long brandId,
            @PathVariable("enquiryCode") String enquiryCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        EventVenueEnquiry enquiry = enquiryRepository.findByBrandIdAndEnquiryCode(brandId, enquiryCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found."));
        if (!"Completed".equalsIgnoreCase(enquiry.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating & feedback is only available after the event is marked Completed.");
        }
        Integer rating = parseInteger(body.get("rating"));
        if (rating == null || rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide a star rating between 1 and 5.");
        }
        String feedback = trimToNull(str(body.get("feedback")));
        enquiry.setRating(rating);
        enquiry.setFeedback(feedback);
        enquiry.setRatedAt(LocalDateTime.now());
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        resolveOrganizerAccountByEmail(saved.getEventCompanyEmail()).ifPresent(orgAccount -> {
            vendorNotificationRepository.save(new VendorNotification(
                    orgAccount,
                    "New Brand Rating & Feedback",
                    saved.getBrandName() + " rated " + saved.getEnquiryCode() + " " + rating + "/5 stars.",
                    "BRAND_EVENT_ENQUIRY_RATED",
                    saved.getId()
            ));
        });

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/v1/brand/{brandId}/events-venues/enquiries/{enquiryCode}/negotiate")
    @Transactional
    public Map<String, Object> brandNegotiateEnquiry(
            @PathVariable("brandId") Long brandId,
            @PathVariable("enquiryCode") String enquiryCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        EventVenueEnquiry enquiry = enquiryRepository.findByBrandIdAndEnquiryCode(brandId, enquiryCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found."));
        if ("Declined".equalsIgnoreCase(enquiry.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot negotiate a declined enquiry.");
        }
        BigDecimal counterAmount = parseDecimal(body.get("budgetAmount"));
        if (counterAmount != null && counterAmount.compareTo(BigDecimal.ZERO) > 0) {
            enquiry.setBudgetAmount(counterAmount);
        }
        String note = trimToNull(str(body.get("notes")));
        if (note != null) {
            String prev = enquiry.getQuoteNotes() != null ? enquiry.getQuoteNotes() + " | " : "";
            enquiry.setQuoteNotes(prev + "Brand Counter: " + note);
        }
        enquiry.setStatus("Negotiation Requested");
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        resolveOrganizerAccountByEmail(saved.getEventCompanyEmail()).ifPresent(orgAccount -> {
            vendorNotificationRepository.save(new VendorNotification(
                    orgAccount,
                    "Brand Requested Negotiation",
                    saved.getBrandName() + " sent a negotiation counter-offer for " + saved.getEnquiryCode() + ".",
                    "BRAND_EVENT_ENQUIRY_NEGOTIATE",
                    saved.getId()
            ));
        });

        return toEnquiryMap(saved);
    }

    // ==================== EVENT MANAGEMENT DASHBOARD ENDPOINTS ====================

    @GetMapping("/api/organizer/brand-enquiries")
    public List<Map<String, Object>> listOrganizerBrandEnquiries(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Set<String> emails = resolveOrganizerEmails(org);
        List<EventVenueEnquiry> list = enquiryRepository.findAll().stream()
                .filter(e -> e.getEventCompanyEmail() != null && emails.contains(e.getEventCompanyEmail().trim().toLowerCase(Locale.ROOT)))
                .sorted(Comparator.comparing(EventVenueEnquiry::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        return list.stream().map(this::toEnquiryMap).toList();
    }

    @PostMapping("/api/organizer/brand-enquiries/{enquiryCode}/quote")
    @Transactional
    public Map<String, Object> sendQuoteToBrand(
            @PathVariable("enquiryCode") String enquiryCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventVenueEnquiry enquiry = requireOrganizerEnquiry(org, enquiryCode);

        BigDecimal quoteAmount = parseDecimal(body.get("quoteAmount"));
        if (quoteAmount == null || quoteAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid positive quote amount.");
        }
        String quoteUnit = firstNonBlank(str(body.get("quoteUnit")), enquiry.getRateUnit(), "Full Event");
        String quoteNotes = trimToNull(str(body.get("quoteNotes")));

        enquiry.setQuoteAmount(quoteAmount);
        enquiry.setQuoteUnit(quoteUnit);
        enquiry.setQuoteNotes(quoteNotes);
        enquiry.setQuotedAt(LocalDateTime.now());
        enquiry.setUpdatedAt(LocalDateTime.now());
        enquiry.setStatus("Quote Received");
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        Notification brandNotif = new Notification();
        brandNotif.setBrandId(saved.getBrandId());
        brandNotif.setType("EVENT_VENUE_QUOTE");
        brandNotif.setMessage(String.format("%s sent a quote of %s %s (%s) for enquiry %s.",
                saved.getEventCompanyName(), saved.getCurrency(), quoteAmount.toPlainString(), quoteUnit, saved.getEnquiryCode()));
        brandNotificationRepository.save(brandNotif);

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/organizer/brand-enquiries/{enquiryCode}/accept")
    @Transactional
    public Map<String, Object> acceptBrandEnquiry(
            @PathVariable("enquiryCode") String enquiryCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventVenueEnquiry enquiry = requireOrganizerEnquiry(org, enquiryCode);
        if ("Declined".equalsIgnoreCase(enquiry.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot accept a declined enquiry.");
        }
        enquiry.setStatus("Accepted");
        if (enquiry.getQuoteAmount() == null && enquiry.getBudgetAmount() != null) {
            enquiry.setQuoteAmount(enquiry.getBudgetAmount());
            enquiry.setQuoteUnit(enquiry.getRateUnit());
        }
        if (body != null && isNotBlank(str(body.get("quoteNotes")))) {
            enquiry.setQuoteNotes(str(body.get("quoteNotes")));
        }
        enquiry.setQuotedAt(LocalDateTime.now());
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        Notification brandNotif = new Notification();
        brandNotif.setBrandId(saved.getBrandId());
        brandNotif.setType("EVENT_VENUE_ACCEPTED");
        brandNotif.setMessage(saved.getEventCompanyName() + " accepted your Event & Venue enquiry " + saved.getEnquiryCode() + ".");
        brandNotificationRepository.save(brandNotif);

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/organizer/brand-enquiries/{enquiryCode}/negotiate")
    @Transactional
    public Map<String, Object> negotiateBrandEnquiry(
            @PathVariable("enquiryCode") String enquiryCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventVenueEnquiry enquiry = requireOrganizerEnquiry(org, enquiryCode);
        BigDecimal counterAmount = parseDecimal(body.get("quoteAmount"));
        if (counterAmount == null || counterAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid positive counter-offer amount.");
        }
        String quoteUnit = firstNonBlank(str(body.get("quoteUnit")), enquiry.getRateUnit(), "Full Event");
        String quoteNotes = trimToNull(str(body.get("quoteNotes")));

        enquiry.setQuoteAmount(counterAmount);
        enquiry.setQuoteUnit(quoteUnit);
        enquiry.setQuoteNotes(quoteNotes);
        enquiry.setQuotedAt(LocalDateTime.now());
        enquiry.setUpdatedAt(LocalDateTime.now());
        enquiry.setStatus("Negotiating");
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        Notification brandNotif = new Notification();
        brandNotif.setBrandId(saved.getBrandId());
        brandNotif.setType("EVENT_VENUE_NEGOTIATE");
        brandNotif.setMessage(String.format("%s sent a negotiation offer of %s %s (%s) for enquiry %s.",
                saved.getEventCompanyName(), saved.getCurrency(), counterAmount.toPlainString(), quoteUnit, saved.getEnquiryCode()));
        brandNotificationRepository.save(brandNotif);

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/organizer/brand-enquiries/{enquiryCode}/complete")
    @Transactional
    public Map<String, Object> completeBrandEnquiry(
            @PathVariable("enquiryCode") String enquiryCode,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventVenueEnquiry enquiry = requireOrganizerEnquiry(org, enquiryCode);
        enquiry.setStatus("Completed");
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        Notification brandNotif = new Notification();
        brandNotif.setBrandId(saved.getBrandId());
        brandNotif.setType("EVENT_VENUE_COMPLETED");
        brandNotif.setMessage(saved.getEventCompanyName() + " marked enquiry " + saved.getEnquiryCode() + " as Completed. You can now Rate & Review.");
        brandNotificationRepository.save(brandNotif);

        return toEnquiryMap(saved);
    }

    @PostMapping("/api/organizer/brand-enquiries/{enquiryCode}/decline")
    @Transactional
    public Map<String, Object> declineBrandEnquiry(
            @PathVariable("enquiryCode") String enquiryCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventVenueEnquiry enquiry = requireOrganizerEnquiry(org, enquiryCode);
        enquiry.setStatus("Declined");
        if (body != null && isNotBlank(str(body.get("quoteNotes")))) {
            enquiry.setQuoteNotes(str(body.get("quoteNotes")));
        }
        enquiry.setUpdatedAt(LocalDateTime.now());
        EventVenueEnquiry saved = enquiryRepository.save(enquiry);

        Notification brandNotif = new Notification();
        brandNotif.setBrandId(saved.getBrandId());
        brandNotif.setType("EVENT_VENUE_DECLINED");
        brandNotif.setMessage(saved.getEventCompanyName() + " declined enquiry " + saved.getEnquiryCode() + ".");
        brandNotificationRepository.save(brandNotif);

        return toEnquiryMap(saved);
    }

    // ==================== HELPERS ====================

    private EventVenueEnquiry requireOrganizerEnquiry(UserAccount org, String enquiryCode) {
        EventVenueEnquiry enquiry = enquiryRepository.findByEnquiryCode(enquiryCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand enquiry not found."));
        Set<String> emails = resolveOrganizerEmails(org);
        if (enquiry.getEventCompanyEmail() == null || !emails.contains(enquiry.getEventCompanyEmail().trim().toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to update this enquiry.");
        }
        return enquiry;
    }

    private Set<String> resolveOrganizerEmails(UserAccount org) {
        Set<String> emails = new HashSet<>();
        if (org.getEmail() != null && !org.getEmail().isBlank()) {
            emails.add(org.getEmail().trim().toLowerCase(Locale.ROOT));
        }
        organizerProfileRepository.findByUserAccount(org).ifPresent(p -> {
            if (p.getEmail() != null && !p.getEmail().isBlank()) {
                emails.add(p.getEmail().trim().toLowerCase(Locale.ROOT));
            }
        });
        return emails;
    }

    private Optional<UserAccount> resolveOrganizerAccountByEmail(String companyEmail) {
        if (companyEmail == null || companyEmail.isBlank()) return Optional.empty();
        Optional<UserAccount> direct = userAccountRepository.findByEmailAndRole(companyEmail.trim(), UserRole.EVENT_MANAGEMENT);
        if (direct.isPresent()) return direct;
        return organizerProfileRepository.findAll().stream()
                .filter(p -> p.getEmail() != null && p.getEmail().equalsIgnoreCase(companyEmail.trim()) && p.getUserAccount() != null)
                .map(OrganizerProfile::getUserAccount)
                .findFirst();
    }

    private Map<String, Object> toEnquiryMap(EventVenueEnquiry e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enquiryCode", e.getEnquiryCode());
        m.put("brandName", e.getBrandName());
        m.put("brandEmail", e.getBrandEmail());
        m.put("brandPhone", nullSafe(e.getBrandPhone()));
        m.put("brandContactPerson", nullSafe(e.getBrandContactPerson()));
        BrandProfile bp = e.getBrandId() != null ? brandProfileRepository.findById(e.getBrandId()).orElse(null) : null;
        if (bp == null && isNotBlank(e.getBrandEmail())) {
            bp = brandProfileRepository.findByAccountEmailIgnoreCase(e.getBrandEmail()).orElse(null);
        }
        Map<String, Object> brandProfileMap = new LinkedHashMap<>();
        brandProfileMap.put("brandName", firstNonBlank(bp != null ? bp.getBrandName() : null, e.getBrandName()));
        brandProfileMap.put("email", firstNonBlank(bp != null ? bp.getAccountEmail() : null, e.getBrandEmail()));
        brandProfileMap.put("phone", nullSafe(e.getBrandPhone()));
        brandProfileMap.put("contactPerson", firstNonBlank(bp != null ? bp.getContactPerson() : null, e.getBrandContactPerson()));
        brandProfileMap.put("contactDesignation", bp != null ? nullSafe(bp.getContactDesignation()) : "");
        brandProfileMap.put("legalEntityName", bp != null ? nullSafe(bp.getLegalEntityName()) : "");
        brandProfileMap.put("companyType", bp != null ? nullSafe(bp.getCompanyType()) : "");
        brandProfileMap.put("industryCategory", bp != null ? nullSafe(bp.getIndustryCategory()) : "");
        brandProfileMap.put("establishedYear", bp != null ? bp.getEstablishedYear() : null);
        brandProfileMap.put("aboutCompany", bp != null ? nullSafe(bp.getAboutCompany()) : "");
        brandProfileMap.put("websiteUrl", bp != null ? nullSafe(bp.getWebsiteUrl()) : "");
        brandProfileMap.put("instagramHandle", bp != null ? nullSafe(bp.getInstagramHandle()) : "");
        brandProfileMap.put("gstin", bp != null ? nullSafe(bp.getGstin()) : "");
        brandProfileMap.put("address", bp != null ? firstNonBlank(bp.getPermanentAddress(), bp.getBillingAddress()) : "");
        brandProfileMap.put("logoUrl", bp != null ? nullSafe(bp.getLogoUrl()) : "");
        m.put("brandProfile", brandProfileMap);
        m.put("company_name", e.getEventCompanyName());
        m.put("company_email", e.getEventCompanyEmail());
        m.put("company_city", nullSafe(e.getEventCompanyCity()));
        List<Integer> compRatings = enquiryRepository.findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(e.getEventCompanyEmail()).stream()
                .map(EventVenueEnquiry::getRating)
                .filter(Objects::nonNull)
                .toList();
        double compAvg = compRatings.isEmpty() ? 0.0
                : Math.round(compRatings.stream().mapToInt(Integer::intValue).average().orElse(0.0) * 10.0) / 10.0;
        m.put("companyAverageRating", compAvg);
        m.put("companyRatingCount", compRatings.size());
        m.put("rating", e.getRating());
        m.put("feedback", nullSafe(e.getFeedback()));
        m.put("ratedAt", e.getRatedAt() != null ? e.getRatedAt().toString() : "");
        m.put("serviceType", e.getServiceType());
        m.put("selectedVenueName", nullSafe(e.getSelectedVenueName()));
        m.put("eventTypes", splitCsv(e.getEventTypes()));
        m.put("placeLocality", nullSafe(e.getPlaceLocality()));
        m.put("startDate", e.getStartDate() != null ? e.getStartDate().toString() : "");
        m.put("endDate", e.getEndDate() != null ? e.getEndDate().toString() : "");
        m.put("startTime", nullSafe(e.getStartTime()));
        m.put("endTime", nullSafe(e.getEndTime()));
        m.put("setupBufferHours", nullSafe(e.getSetupBufferHours()));
        m.put("budgetAmount", e.getBudgetAmount());
        m.put("currency", nullSafe(e.getCurrency()));
        m.put("rateUnit", nullSafe(e.getRateUnit()));
        m.put("expectedGuests", e.getExpectedGuests());
        m.put("supportNeeded", splitCsv(e.getSupportNeeded()));
        m.put("attachedPromoVideos", parsePromoVideos(e.getAttachedPromoVideosJson()));
        m.put("additionalNotes", nullSafe(e.getAdditionalNotes()));
        m.put("status", e.getStatus());
        m.put("quoteAmount", e.getQuoteAmount());
        m.put("quoteUnit", nullSafe(e.getQuoteUnit()));
        m.put("quoteNotes", nullSafe(e.getQuoteNotes()));
        m.put("quotedAt", e.getQuotedAt() != null ? e.getQuotedAt().toString() : "");
        m.put("approvedAt", e.getApprovedAt() != null ? e.getApprovedAt().toString() : "");
        m.put("createdAt", e.getCreatedAt() != null ? e.getCreatedAt().toString() : "");
        return m;
    }

    private String generateEnquiryCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String rand = UUID.randomUUID().toString().replace("-", "").substring(0, 5).toUpperCase(Locale.ROOT);
        return "EVE-" + datePart + "-" + rand;
    }

    private List<String> parseSpecialties(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_SPECIALTIES;
        }
        List<String> list = Arrays.stream(raw.split("[,;|]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        return list.isEmpty() ? DEFAULT_SPECIALTIES : list;
    }

    private String buildServiceAreas(String city, String area, String state) {
        List<String> parts = new ArrayList<>();
        if (!area.isBlank()) parts.add(area);
        if (!city.isBlank()) parts.add(city);
        if (!state.isBlank()) parts.add(state);
        return String.join(", ", parts);
    }

    private boolean matchesWithCityAliases(String haystackLower, String needleLower) {
        if (haystackLower.contains(needleLower)) return true;
        if ("bengaluru".equals(needleLower) || "bangalore".equals(needleLower)) {
            return haystackLower.contains("bengaluru") || haystackLower.contains("bangalore");
        }
        if ("delhi ncr".equals(needleLower) || "delhi".equals(needleLower)) {
            return haystackLower.contains("delhi") || haystackLower.contains("noida")
                    || haystackLower.contains("gurugram") || haystackLower.contains("gurgaon");
        }
        if ("mumbai".equals(needleLower) || "bombay".equals(needleLower)) {
            return haystackLower.contains("mumbai") || haystackLower.contains("bombay");
        }
        if ("chennai".equals(needleLower) || "madras".equals(needleLower)) {
            return haystackLower.contains("chennai") || haystackLower.contains("madras");
        }
        return false;
    }

    private String joinListOrString(Object val) {
        if (val == null) return null;
        if (val instanceof Collection<?> col) {
            String joined = col.stream().map(String::valueOf).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.joining(", "));
            return joined.isEmpty() ? null : joined;
        }
        return trimToNull(String.valueOf(val));
    }

    private List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String serializePromoVideos(Object val) {
        if (val == null) return "[]";
        try {
            return objectMapper.writeValueAsString(val);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private List<Map<String, Object>> parsePromoVideos(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private BigDecimal parseDecimal(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        if (s.isEmpty()) return null;
        try {
            return new BigDecimal(s);
        } catch (Exception ex) {
            return null;
        }
    }

    private Integer parseInteger(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        if (s.isEmpty()) return null;
        try {
            return Integer.parseInt(s);
        } catch (Exception ex) {
            return null;
        }
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nullSafe(String s) { return s == null ? "" : s; }
    private static boolean isNotBlank(String s) { return s != null && !s.isBlank(); }
    private static String trimToNull(String s) { return (s == null || s.isBlank()) ? null : s.trim(); }
    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return "";
    }
}
