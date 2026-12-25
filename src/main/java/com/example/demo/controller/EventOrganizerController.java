package com.example.demo.controller;

import com.example.demo.model.SavedWishlistItem;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CastingCoordinationService;
import com.example.demo.service.CategoryVendorService;
import com.example.demo.service.EventManagementService;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SubscriptionService;
import com.example.demo.service.VendorPortalService;
import com.example.demo.service.VenueManagementService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class EventOrganizerController {

    private final SessionAuthService sessionAuthService;
    private final EventManagementService eventService;
    private final VenueManagementService venueService;
    private final VendorPortalService vendorPortalService;
    private final SubscriptionService subscriptionService;
    private final CategoryVendorService categoryVendorService;
    private final CastingCoordinationService castingCoordinationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.UserAudienceBookingRepository audienceBookingRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.VendorNotificationRepository vendorNotificationRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.VendorEnhancementService vendorEnhancementService;

    public EventOrganizerController(
            SessionAuthService sessionAuthService,
            EventManagementService eventService,
            VenueManagementService venueService,
            VendorPortalService vendorPortalService,
            SubscriptionService subscriptionService,
            CategoryVendorService categoryVendorService,
            CastingCoordinationService castingCoordinationService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.eventService = eventService;
        this.venueService = venueService;
        this.vendorPortalService = vendorPortalService;
        this.subscriptionService = subscriptionService;
        this.categoryVendorService = categoryVendorService;
        this.castingCoordinationService = castingCoordinationService;
    }

    // ==================== DASHBOARD & PROFILE ====================

    @GetMapping("/organizer/dashboard")
    public Map<String, Object> dashboard(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.getDashboardHome(org);
    }

    @GetMapping("/organizer/profile")
    public Map<String, Object> getProfile(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.getProfile(org);
    }

    @PutMapping("/organizer/profile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.updateProfile(org, body);
    }

    @PostMapping(value = "/organizer/profile/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadMedia(
            @RequestParam(name = "kind", defaultValue = "LOGO") String kind,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.uploadProfileMedia(org, kind, file);
    }

    @GetMapping("/organizer/media/{fileName}")
    public ResponseEntity<Resource> serveMedia(@PathVariable("fileName") String fileName) throws IOException {
        Path file = EventManagementService.ORG_MEDIA_DIR.resolve(fileName).normalize();
        if (!file.startsWith(EventManagementService.ORG_MEDIA_DIR) || !Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        String ct = Files.probeContentType(file);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, ct != null ? ct : MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .body(new UrlResource(file.toUri()));
    }

    // ==================== EVENT POSTS ====================

    @GetMapping("/organizer/posts")
    public List<Map<String, Object>> listPosts(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listPosts();
    }

    @PostMapping("/organizer/posts")
    public ResponseEntity<Map<String, Object>> createPost(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createPost(org, body));
    }

    @PostMapping(value = "/organizer/posts/{id}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadPostMedia(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.uploadPostMedia(org, id, file);
    }

    @PostMapping(value = "/organizer/posts/{id}/background", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadPostBackground(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.uploadPostBackground(org, id, file);
    }

    @PostMapping("/organizer/posts/{id}/like")
    public Map<String, Object> likePost(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.likePost(org, id);
    }

    @PostMapping("/organizer/posts/{id}/comment")
    public Map<String, Object> commentPost(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.commentPost(org, id, body.get("comment"));
    }

    @PostMapping("/organizer/posts/{id}/review")
    public Map<String, Object> reviewPost(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Integer rating = body.get("rating") instanceof Number n ? n.intValue() : null;
        String comment = body.get("comment") != null ? String.valueOf(body.get("comment")) : null;
        return eventService.reviewPost(org, id, rating, comment);
    }

    @DeleteMapping("/organizer/posts/{id}")
    public Map<String, Boolean> deletePost(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        eventService.deletePost(org, id);
        return Map.of("deleted", true);
    }

    @PostMapping("/organizer/posts/{id}/broadcast")
    public Map<String, Object> broadcastPost(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        String targets = body != null ? body.get("targetDashboards") : null;
        return eventService.broadcastPost(org, id, targets);
    }

    @PatchMapping("/organizer/posts/{id}/pin")
    public Map<String, Object> togglePinPost(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.togglePinPost(org, id);
    }

    @GetMapping("/platform/event-posts")
    public List<Map<String, Object>> listPromotionalEventPosts(
            @RequestParam(value = "role", required = false) String role,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        return eventService.listPromotionalPostsForDashboard(user, role);
    }

    @PostMapping("/platform/event-posts/{id}/like")
    public Map<String, Object> likePromotionalEventPost(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return eventService.likePost(user, id);
    }

    @PostMapping("/platform/event-posts/{id}/comment")
    public Map<String, Object> commentPromotionalEventPost(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        return eventService.commentPost(user, id, body.get("comment"));
    }

    @PostMapping("/platform/event-posts/{id}/review")
    public Map<String, Object> reviewPromotionalEventPost(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        Integer rating = body.get("rating") instanceof Number n ? n.intValue() : null;
        String comment = body.get("comment") != null ? String.valueOf(body.get("comment")) : null;
        return eventService.reviewPost(user, id, rating, comment);
    }

    // ==================== EVENTS CRUD ====================

    @GetMapping("/events")
    public List<Map<String, Object>> listEvents(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listEvents(org);
    }

    @GetMapping("/events/{id}")
    public Map<String, Object> eventDetails(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Map<String, Object> det = new java.util.LinkedHashMap<>(eventService.getEventFullDetails(org, id));
        det.put("serviceVendorBookings", categoryVendorService.listServiceBookingsByEvent(id));
        return det;
    }

    @PostMapping("/events")
    public ResponseEntity<Map<String, Object>> createEvent(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.saveEvent(org, null, body));
    }

    @PutMapping("/events/{id}")
    public Map<String, Object> updateEvent(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.saveEvent(org, id, body);
    }

    @PutMapping("/events/{id}/customer-info")
    public Map<String, Object> updateEventCustomerInfo(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.saveEventCustomerInfo(org, id, body);
    }

    @PostMapping(value = "/events/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadEventPhotos(
            @PathVariable("id") Long id,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "file", required = false) MultipartFile singleFile,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        List<MultipartFile> combined = new java.util.ArrayList<>();
        if (files != null) combined.addAll(files);
        if (singleFile != null && !singleFile.isEmpty()) combined.add(singleFile);
        return eventService.uploadEventPhotos(org, id, combined);
    }

    @DeleteMapping("/events/{id}/photos/{fileName}")
    public Map<String, Object> deleteEventPhoto(
            @PathVariable("id") Long id,
            @PathVariable("fileName") String fileName,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.deleteEventPhoto(org, id, fileName);
    }

    @PostMapping(value = "/events/{id}/videos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadEventVideos(
            @PathVariable("id") Long id,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "file", required = false) MultipartFile singleFile,
            @RequestParam(value = "videoUrl", required = false) String videoUrl,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        List<MultipartFile> combined = new java.util.ArrayList<>();
        if (files != null) combined.addAll(files);
        if (singleFile != null && !singleFile.isEmpty()) combined.add(singleFile);
        return eventService.uploadEventVideos(org, id, combined, videoUrl);
    }

    @DeleteMapping("/events/{id}/videos")
    public Map<String, Object> deleteEventVideo(
            @PathVariable("id") Long id,
            @RequestParam("target") String target,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.deleteEventVideo(org, id, target);
    }

    @PatchMapping("/events/{id}/status")
    public Map<String, Object> updateEventStatus(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.updateEventStatus(org, id, body.get("status"), body.get("reason"));
    }

    @PostMapping("/events/{id}/passes/publish")
    public Map<String, Object> publishEventPasses(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        throw new org.springframework.web.server.ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Organizer Passes workflow is disabled."
        );
    }

    @DeleteMapping("/events/{id}")
    public Map<String, Boolean> deleteEvent(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        eventService.deleteDraftEvent(org, id);
        return Map.of("deleted", true);
    }

    // ==================== PROFESSIONALS, SHORTLIST & BOOKINGS ====================

    @GetMapping("/organizer/professionals")
    public List<Map<String, Object>> searchProfessionals(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "query", required = false) String query,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.searchProfessionals(category, city, query);
    }

    @GetMapping("/organizer/professionals/{id}/availability")
    public Map<String, Object> checkProfessionalAvailability(
            @PathVariable("id") Long id,
            @RequestParam("date") String date,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.checkProfessionalAvailability(org, id, date);
    }

    @GetMapping("/organizer/professionals/{id}/availability/range")
    public List<Map<String, Object>> checkProfessionalAvailabilityRange(
            @PathVariable("id") Long id,
            @RequestParam(name = "start", required = false) String start,
            @RequestParam(name = "end", required = false) String end,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        java.time.LocalDate s = (start != null && !start.isBlank()) ? java.time.LocalDate.parse(start.trim()) : null;
        java.time.LocalDate e = (end != null && !end.isBlank()) ? java.time.LocalDate.parse(end.trim()) : null;
        return eventService.checkProfessionalAvailabilityRange(org, id, s, e);
    }

    @GetMapping("/organizer/shortlist")
    public List<Map<String, Object>> listShortlist(@RequestParam(name = "eventId", required = false) Long eventId, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listShortlist(org, eventId);
    }

    @PostMapping("/organizer/shortlist")
    public ResponseEntity<Map<String, Object>> addShortlist(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.addToShortlist(org, body));
    }

    @DeleteMapping("/organizer/shortlist/{id}")
    public Map<String, Boolean> removeShortlist(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        eventService.removeShortlist(org, id);
        return Map.of("deleted", true);
    }

    @GetMapping("/organizer/bookings")
    public List<Map<String, Object>> listProfBookings(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listProfBookings(org);
    }

    @PostMapping("/organizer/bookings")
    public ResponseEntity<Map<String, Object>> createProfBooking(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createProfBooking(org, body));
    }

    @PatchMapping("/organizer/bookings/{id}")
    public Map<String, Object> updateProfBooking(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.updateProfBookingStatus(org, id, body);
    }

    @PostMapping("/organizer/bookings/{id}/mutual-connect")
    public Map<String, Object> mutualConnectProfBooking(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.mutualConnectForProfBooking(org, id);
    }

    // ==================== VENUE SEARCH, ENQUIRY, QUOTATION & BOOKING INTEGRATION ====================

    @GetMapping("/organizer/venues/search")
    public List<Map<String, Object>> searchVenues(
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "venueType", required = false) String venueType,
            @RequestParam(name = "guests", required = false) Integer guests,
            @RequestParam(name = "maxBudget", required = false) BigDecimal maxBudget,
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "venueCategory", required = false) String venueCategory,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        List<Map<String, Object>> res = venueService.searchPublicVenues(city, venueType, guests, maxBudget, query);
        if (venueCategory != null && !venueCategory.isBlank()) {
            return res.stream().filter(v -> venueCategory.equalsIgnoreCase(String.valueOf(v.get("venueCategory")))).toList();
        }
        return res;
    }

    @PostMapping("/organizer/venues/{venueId}/enquiries")
    public ResponseEntity<Map<String, Object>> sendVenueEnquiry(
            @PathVariable("venueId") Long venueId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.submitPublicEnquiry(venueId, org, body));
    }

    @GetMapping("/organizer/venues/enquiries")
    public List<Map<String, Object>> myVenueEnquiries(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return venueService.listRequesterEnquiries(org);
    }

    @GetMapping("/organizer/venues/quotations")
    public List<Map<String, Object>> myVenueQuotations(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return venueService.listOrganizerQuotations(org);
    }

    @PostMapping("/organizer/venues/quotations/{id}/respond")
    public Map<String, Object> respondToQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        String action = body.get("action") == null ? "" : String.valueOf(body.get("action"));
        BigDecimal counter = body.get("counterOfferAmount") == null || String.valueOf(body.get("counterOfferAmount")).isBlank()
                ? null : new BigDecimal(String.valueOf(body.get("counterOfferAmount")));
        String note = body.get("note") == null ? null : String.valueOf(body.get("note"));
        BigDecimal advancePaidAmount = body.get("advancePaidAmount") == null || String.valueOf(body.get("advancePaidAmount")).isBlank()
                ? null : new BigDecimal(String.valueOf(body.get("advancePaidAmount")));
        String paymentMethod = body.get("paymentMethod") == null ? null : String.valueOf(body.get("paymentMethod"));
        return venueService.respondToVenueQuotation(org, id, action, counter, note, advancePaidAmount, paymentMethod);
    }

    @GetMapping("/organizer/venues/bookings")
    public List<Map<String, Object>> myVenueBookings(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return venueService.listOrganizerBookings(org);
    }

    @PostMapping("/organizer/venues/bookings/{id}/confirm")
    public Map<String, Object> confirmVenueBooking(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return venueService.confirmVenueBookingByOrganizer(org, id, body);
    }

    @PostMapping("/organizer/venues/bookings/{id}/pay-balance")
    public Map<String, Object> payVenueBookingBalance(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return venueService.payVenueBookingBalance(org, id, body);
    }

    @PostMapping("/organizer/venues/bookings/{id}/review")
    public ResponseEntity<Map<String, Object>> reviewVenueBooking(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.submitVenueBookingReview(org, id, body));
    }

    // ==================== SERVICE VENDORS DISCOVERY, ENQUIRIES, QUOTATIONS, BOOKINGS ====================

    @GetMapping("/organizer/service-vendors/search")
    public List<Map<String, Object>> searchServiceVendors(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.searchServiceVendorsForOrganizer(category, city, maxPrice, q);
    }

    @GetMapping("/organizer/service-vendors/{vendorId}/availability")
    public List<Map<String, Object>> serviceVendorAvailability(
            @PathVariable("vendorId") Long vendorId,
            @RequestParam(name = "start", required = false) java.time.LocalDate start,
            @RequestParam(name = "end", required = false) java.time.LocalDate end,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.getVendorAvailabilityForPublic(vendorId, start, end);
    }

    @PostMapping("/organizer/service-vendors/{vendorId}/enquiries")
    public ResponseEntity<Map<String, Object>> sendServiceVendorEnquiry(
            @PathVariable("vendorId") Long vendorId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.sendServiceVendorEnquiry(org, vendorId, body));
    }

    @GetMapping("/organizer/service-vendors/bookings")
    public List<Map<String, Object>> myServiceVendorBookings(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.listOrganizerServiceBookings(org);
    }

    @GetMapping("/organizer/events/{eventId}/vendor-summary")
    public Map<String, Object> eventVendorSummary(@PathVariable("eventId") Long eventId, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.getEventVendorSummary(org, eventId);
    }

    @GetMapping("/organizer/service-vendors/quotations")
    public List<Map<String, Object>> myServiceVendorQuotations(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.listOrganizerServiceQuotations(org);
    }

    @PostMapping("/organizer/service-vendors/quotations/{id}/respond")
    public Map<String, Object> respondServiceQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.respondToServiceQuotation(org, id, body);
    }

    @GetMapping("/organizer/service-vendors/bookings/{bookingId}/messages")
    public List<Map<String, Object>> serviceBookingMessages(@PathVariable("bookingId") Long bookingId, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.listBookingMessages(org, bookingId);
    }

    @PostMapping("/organizer/service-vendors/bookings/{bookingId}/messages")
    public ResponseEntity<Map<String, Object>> sendServiceBookingMessage(
            @PathVariable("bookingId") Long bookingId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.sendBookingMessage(org, bookingId, body.get("message")));
    }

    @PostMapping("/organizer/service-vendors/bookings/{bookingId}/pay-advance")
    public Map<String, Object> payServiceBookingAdvance(
            @PathVariable("bookingId") Long bookingId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.payServiceBookingAdvance(org, bookingId, body);
    }

    @PostMapping("/organizer/service-vendors/bookings/{bookingId}/pay-balance")
    public Map<String, Object> payServiceBookingBalance(
            @PathVariable("bookingId") Long bookingId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return categoryVendorService.payServiceBookingBalance(org, bookingId, body);
    }

    @PostMapping("/organizer/service-vendors/bookings/{bookingId}/review")
    public ResponseEntity<Map<String, Object>> reviewServiceBooking(
            @PathVariable("bookingId") Long bookingId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.submitServiceVendorReview(org, bookingId, body));
    }

    @GetMapping("/organizer/service-vendors/{vendorId}/combos")
    public List<Map<String, Object>> listVendorCombosForOrganizer(
            @PathVariable("vendorId") Long vendorId,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return vendorEnhancementService.listPublicCombosForVendor(vendorId);
    }

    @GetMapping("/organizer/service-vendors/{vendorId}/offers")
    public Map<String, Object> previewVendorOffersForOrganizer(
            @PathVariable("vendorId") Long vendorId,
            @RequestParam(name = "couponCode", required = false) String couponCode,
            @RequestParam(name = "eventDate", required = false) java.time.LocalDate eventDate,
            @RequestParam(name = "baseAmount", required = false) BigDecimal baseAmount,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return vendorEnhancementService.previewOffersAndPrice(vendorId, couponCode, eventDate, baseAmount);
    }

    @GetMapping("/organizer/vendor-agreements")
    public List<Map<String, Object>> listOrganizerVendorAgreements(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return vendorEnhancementService.listClientAgreements(org);
    }

    @PostMapping("/organizer/vendor-agreements/{id}/sign")
    public Map<String, Object> signOrganizerVendorAgreement(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return vendorEnhancementService.signAgreementAsClient(org, id);
    }

    // ==================== WISHLIST, TEAM BUILDER, BUDGET, SCHEDULE ====================

    @PostMapping("/organizer/wishlist")
    public SavedWishlistItem addWishlist(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.addWishlistWithLimit(org, body);
    }

    @GetMapping("/organizer/team/{eventId}")
    public List<Map<String, Object>> listEventTeam(@PathVariable("eventId") Long eventId, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listEventTeam(org, eventId);
    }

    @PostMapping("/organizer/team/{eventId}")
    public ResponseEntity<Map<String, Object>> addEventTeam(@PathVariable("eventId") Long eventId, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.addEventTeamMember(org, eventId, body));
    }

    @DeleteMapping("/organizer/team/member/{id}")
    public Map<String, Boolean> removeEventTeam(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        eventService.removeEventTeamMember(org, id);
        return Map.of("deleted", true);
    }

    @GetMapping("/organizer/budget/{eventId}")
    public Map<String, Object> getBudget(@PathVariable("eventId") Long eventId, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.getBudgetPlanner(org, eventId);
    }

    @PostMapping("/organizer/budget/{eventId}")
    public ResponseEntity<Map<String, Object>> addExpense(@PathVariable("eventId") Long eventId, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.saveExpense(org, eventId, null, body));
    }

    @DeleteMapping("/organizer/budget/expense/{id}")
    public Map<String, Boolean> deleteExpense(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        eventService.deleteExpense(org, id);
        return Map.of("deleted", true);
    }

    @GetMapping("/organizer/schedule/{eventId}")
    public List<Map<String, Object>> getSchedule(@PathVariable("eventId") Long eventId, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listSchedule(org, eventId);
    }

    @PostMapping("/organizer/schedule/{eventId}")
    public ResponseEntity<Map<String, Object>> addSchedule(@PathVariable("eventId") Long eventId, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.saveScheduleItem(org, eventId, null, body));
    }

    @DeleteMapping("/organizer/schedule/item/{id}")
    public Map<String, Boolean> deleteSchedule(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        eventService.deleteScheduleItem(org, id);
        return Map.of("deleted", true);
    }

    // ==================== REVIEWS, PAYMENTS, REPORTS, TEAM ACCOUNTS, NOTIFICATIONS ====================

    @GetMapping("/organizer/reviews")
    public List<Map<String, Object>> listReviews(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listMyReviews(org);
    }

    @PostMapping("/organizer/reviews")
    public ResponseEntity<Map<String, Object>> submitReview(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.submitReview(org, body));
    }

    @GetMapping("/organizer/payments")
    public List<Map<String, Object>> listPayments(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listPayments(org);
    }

    @PostMapping("/organizer/payments")
    public Map<String, Object> recordPayment(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.recordPayment(org, body);
    }

    @GetMapping("/organizer/reports")
    public Map<String, Object> reports(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.getReports(org);
    }

    @GetMapping("/organizer/subscription")
    public Map<String, Object> subscription(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Map<String, Object> data = subscriptionService.getMySubscriptionDashboard(org);
        data.put("limits", eventService.getPlanLimits(org));
        return data;
    }

    @GetMapping("/organizer/team-accounts")
    public List<Map<String, Object>> listTeamAccounts(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listTeamAccounts(org);
    }

    @PostMapping("/organizer/team-accounts")
    public ResponseEntity<Map<String, Object>> addTeamAccount(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.addTeamAccount(org, body));
    }

    @DeleteMapping("/organizer/team-accounts/{id}")
    public Map<String, Boolean> deleteTeamAccount(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        eventService.deleteTeamAccount(org, id);
        return Map.of("deleted", true);
    }

    @GetMapping("/organizer/notifications")
    public Object notifications(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return vendorPortalService.listNotifications(org);
    }

    @PostMapping("/organizer/notifications/{id}/read")
    public Map<String, Boolean> markNotifRead(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        vendorPortalService.markNotificationRead(org, id);
        return Map.of("read", true);
    }

    @PostMapping("/organizer/notifications/read-all")
    public Map<String, Object> markAllNotifsRead(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        int count = vendorPortalService.markAllNotificationsRead(org);
        return Map.of("readAll", true, "markedRead", count);
    }

    @DeleteMapping("/organizer/notifications")
    public Map<String, Object> deleteAllNotifs(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        int count = vendorPortalService.deleteAllNotifications(org);
        return Map.of("deletedAll", true, "deleted", count);
    }

    // ==================== CASTING STUDIO & PRODUCTION HOUSE COORDINATION REQUESTS ====================

    @GetMapping("/organizer/casting-requests")
    public List<Map<String, Object>> listCastingRequests(
            @RequestParam(name = "requesterRole", required = false, defaultValue = "CASTING") String requesterRole,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.listOrganizerEventRequests(org, requesterRole);
    }

    @PostMapping("/organizer/casting-requests/{id}/respond")
    public Map<String, Object> respondCastingRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.respondEventRequestAsOrganizer(org, id, "CASTING", body);
    }

    @PostMapping("/organizer/casting-requests/{id}/quote")
    public Map<String, Object> sendCastingRequestQuote(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.sendEventQuoteAsOrganizer(org, id, "CASTING", body);
    }

    @PostMapping("/organizer/casting-requests/{id}/contract")
    public Map<String, Object> createCastingRequestContract(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.createCoordinationContractAsOrganizer(org, id, "CASTING", body);
    }

    @PostMapping("/organizer/casting-requests/{id}/contract/sign")
    public Map<String, Object> signCastingRequestContract(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.signCoordinationContractAsOrganizer(org, id, "CASTING");
    }

    @PostMapping("/organizer/casting-requests/{id}/cancel")
    public Map<String, Object> cancelCastingRequest(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        if (body != null) payload.putAll(body);
        payload.put("action", "CANCELLED");
        return castingCoordinationService.respondEventRequestAsOrganizer(org, id, "CASTING", payload);
    }

    @PostMapping("/organizer/casting-requests/{id}/complete")
    public Map<String, Object> completeCastingRequest(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        if (body != null) payload.putAll(body);
        payload.put("action", "COMPLETED");
        return castingCoordinationService.respondEventRequestAsOrganizer(org, id, "CASTING", payload);
    }

    @DeleteMapping("/organizer/casting-requests/{id}")
    public Map<String, Object> deleteCastingRequest(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.deleteEventRequestAsOrganizer(org, id, "CASTING");
    }

    @GetMapping("/organizer/casting-requests/{id}/messages")
    public List<Map<String, Object>> listCastingRequestMessages(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.listCoordinationMessagesAsOrganizer(org, id, "CASTING");
    }

    @PostMapping("/organizer/casting-requests/{id}/messages")
    public Map<String, Object> postCastingRequestMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.postCoordinationMessageAsOrganizer(org, id, "CASTING", body);
    }

    @PostMapping(value = "/organizer/casting-requests/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadCastingRequestDoc(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.uploadCoordinationDocumentAsOrganizer(org, id, "CASTING", file);
    }

    // ---- Production Company Coordination Requests (Strictly Scoped to PRODUCTION_HOUSE) ----

    @GetMapping("/organizer/production-requests")
    public List<Map<String, Object>> listProductionRequests(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.listOrganizerEventRequests(org, "PRODUCTION_HOUSE");
    }

    @PostMapping("/organizer/production-requests/{id}/respond")
    public Map<String, Object> respondProductionRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.respondEventRequestAsOrganizer(org, id, "PRODUCTION_HOUSE", body);
    }

    @PostMapping("/organizer/production-requests/{id}/quote")
    public Map<String, Object> sendProductionRequestQuote(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.sendEventQuoteAsOrganizer(org, id, "PRODUCTION_HOUSE", body);
    }

    @PostMapping("/organizer/production-requests/{id}/contract")
    public Map<String, Object> createProductionRequestContract(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.createCoordinationContractAsOrganizer(org, id, "PRODUCTION_HOUSE", body);
    }

    @PostMapping("/organizer/production-requests/{id}/contract/sign")
    public Map<String, Object> signProductionRequestContract(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.signCoordinationContractAsOrganizer(org, id, "PRODUCTION_HOUSE");
    }

    @PostMapping("/organizer/production-requests/{id}/cancel")
    public Map<String, Object> cancelProductionRequest(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        if (body != null) payload.putAll(body);
        payload.put("action", "CANCELLED");
        return castingCoordinationService.respondEventRequestAsOrganizer(org, id, "PRODUCTION_HOUSE", payload);
    }

    @PostMapping("/organizer/production-requests/{id}/complete")
    public Map<String, Object> completeProductionRequest(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        if (body != null) payload.putAll(body);
        payload.put("action", "COMPLETED");
        return castingCoordinationService.respondEventRequestAsOrganizer(org, id, "PRODUCTION_HOUSE", payload);
    }

    @DeleteMapping("/organizer/production-requests/{id}")
    public Map<String, Object> deleteProductionRequest(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.deleteEventRequestAsOrganizer(org, id, "PRODUCTION_HOUSE");
    }

    @GetMapping("/organizer/production-requests/{id}/messages")
    public List<Map<String, Object>> listProductionRequestMessages(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.listCoordinationMessagesAsOrganizer(org, id, "PRODUCTION_HOUSE");
    }

    @PostMapping("/organizer/production-requests/{id}/messages")
    public Map<String, Object> postProductionRequestMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.postCoordinationMessageAsOrganizer(org, id, "PRODUCTION_HOUSE", body);
    }

    @PostMapping(value = "/organizer/production-requests/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadProductionRequestDoc(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return castingCoordinationService.uploadCoordinationDocumentAsOrganizer(org, id, "PRODUCTION_HOUSE", file);
    }

    @GetMapping("/organizer/client-enquiries")
    public List<Map<String, Object>> listClientEnquiries(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.listClientEnquiries(org);
    }

    @PostMapping("/organizer/client-enquiries/{id}/contract")
    public Map<String, Object> createClientEnquiryContract(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.createClientEnquiryContract(org, id, body);
    }

    @PostMapping("/organizer/client-enquiries/{id}/contract/sign")
    public Map<String, Object> signClientEnquiryContract(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return eventService.signClientEnquiryContract(org, id);
    }

    @PatchMapping("/organizer/client-enquiries/{id}")
    public Map<String, Object> updateClientEnquiryStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        if (audienceBookingRepository == null) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry repository unavailable.");
        }
        com.example.demo.model.UserAudienceBooking booking = audienceBookingRepository.findById(id)
                .filter(b -> "MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()) && org.getId().equals(b.getTargetId()))
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Client enquiry not found."));
        String nextStatus = body != null && body.get("status") != null ? body.get("status").trim().toUpperCase(java.util.Locale.ROOT) : "REVIEWED";
        booking.setStatus(nextStatus);
        com.example.demo.model.UserAudienceBooking saved = audienceBookingRepository.save(booking);
        if (vendorNotificationRepository != null && saved.getUserAccount() != null) {
            vendorNotificationRepository.save(new com.example.demo.model.VendorNotification(
                    saved.getUserAccount(),
                    "Enquiry Update: " + saved.getBookingCode(),
                    "Your enquiry (" + saved.getTitle() + ") was marked " + nextStatus + " by " + org.getFullName() + ".",
                    "USER_BOOKING",
                    saved.getId()
            ));
        }
        return Map.of("id", saved.getId(), "status", saved.getStatus());
    }
}
