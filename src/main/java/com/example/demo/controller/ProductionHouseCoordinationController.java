package com.example.demo.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CastingCoordinationService;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Production House Event & Vendor Coordination API.
 * Mirrors CastingCoordinationController using the exact same shared coordination services
 * with strict Production House authentication, tenant scoping, and approval gating.
 */
@RestController
@RequestMapping("/api/production-house")
public class ProductionHouseCoordinationController {

    private final CastingCoordinationService coordService;
    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final FileStorageService fileStorage;

    public ProductionHouseCoordinationController(
            CastingCoordinationService coordService,
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService,
            FileStorageService fileStorage
    ) {
        this.coordService = coordService;
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.fileStorage = fileStorage;
    }

    private ProductionHouse requireProductionHouse(HttpServletRequest request, boolean requireApproved) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return requireApproved
                ? verificationService.requireApprovedProductionHouse(user)
                : verificationService.requireForUser(user);
    }

    // ==================== EVENT MANAGER COORDINATION ====================

    @GetMapping("/event-coordination/managers")
    public List<Map<String, Object>> searchEventManagers(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "city", required = false) String city,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.searchEventManagers(q, city);
    }

    @GetMapping("/event-coordination/hosted-events")
    public List<Map<String, Object>> listHostedEvents(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "eventType", required = false) String eventType,
            @RequestParam(name = "companyUserId", required = false) Long companyUserId,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.listHostedEvents(q, city, eventType, companyUserId);
    }

    @GetMapping("/event-coordination/hosted-events/{eventId}/availability")
    public List<Map<String, Object>> getHostedEventAvailability(
            @PathVariable("eventId") Long eventId,
            @RequestParam(name = "start", required = false) LocalDate start,
            @RequestParam(name = "end", required = false) LocalDate end,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.getHostedEventAvailability(eventId, start, end);
    }

    @GetMapping("/event-coordination/requests")
    public List<Map<String, Object>> listEventRequests(
            @RequestParam(name = "projectId", required = false) Long projectId,
            @RequestParam(name = "status", required = false) String status,
            HttpServletRequest request
    ) {
        return coordService.listCompanyEventRequests(requireProductionHouse(request, false), projectId, status);
    }

    @PostMapping("/event-coordination/requests")
    public ResponseEntity<Map<String, Object>> createEventRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.createEventCoordinationRequest(requireProductionHouse(request, true), body));
    }

    @PatchMapping("/event-coordination/requests/{id}/status")
    public Map<String, Object> updateEventRequestStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return coordService.updateEventRequestStatusAsCompany(requireProductionHouse(request, true), id, body);
    }

    @PostMapping("/event-coordination/requests/{id}/contract")
    public Map<String, Object> createEventCoordinationContract(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        return coordService.createCoordinationContractAsCompany(requireProductionHouse(request, true), id, body);
    }

    @PostMapping("/event-coordination/requests/{id}/contract/sign")
    public Map<String, Object> signEventCoordinationContract(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        return coordService.signCoordinationContractAsCompany(requireProductionHouse(request, true), id);
    }

    @PostMapping("/event-coordination/requests/{id}/pay-advance")
    public Map<String, Object> payEventCoordinationAdvance(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return coordService.payEventRequestAdvanceAsCompany(requireProductionHouse(request, true), id, body);
    }

    @PostMapping(value = "/event-coordination/requests/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadEventCoordinationDoc(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        return coordService.uploadCoordinationDocument(requireProductionHouse(request, true), null, id, file);
    }

    @GetMapping("/event-coordination/requests/{id}/messages")
    public List<Map<String, Object>> listEventMessages(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        return coordService.listCoordinationMessages(requireProductionHouse(request, false), null, id);
    }

    @PostMapping("/event-coordination/requests/{id}/messages")
    public Map<String, Object> postEventMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        return coordService.postCoordinationMessage(requireProductionHouse(request, true), null, id, body);
    }

    // ==================== VENDOR COORDINATION ====================

    @GetMapping("/vendor-coordination/vendors")
    public List<Map<String, Object>> searchVendors(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.searchVendors(category, city, maxPrice, q);
    }

    @GetMapping("/vendor-coordination/vendors/{vendorId}/availability")
    public List<Map<String, Object>> getServiceVendorAvailability(
            @PathVariable("vendorId") Long vendorId,
            @RequestParam(name = "start", required = false) LocalDate start,
            @RequestParam(name = "end", required = false) LocalDate end,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.getServiceVendorAvailability(vendorId, start, end);
    }

    @GetMapping("/vendor-coordination/services")
    public List<Map<String, Object>> listVendorServices(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "companyUserId", required = false) Long companyUserId,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.listVendorServices(category, city, maxPrice, companyUserId, q);
    }

    @PostMapping("/vendor-coordination/enquiries/{vendorId}")
    public ResponseEntity<Map<String, Object>> sendVendorEnquiry(
            @PathVariable("vendorId") Long vendorId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.sendVendorEnquiry(requireProductionHouse(request, true), vendorId, body));
    }

    @GetMapping("/vendor-coordination/bookings")
    public List<Map<String, Object>> listVendorBookings(HttpServletRequest request) {
        return coordService.listVendorBookings(requireProductionHouse(request, false));
    }

    @GetMapping("/vendor-coordination/quotations")
    public List<Map<String, Object>> listVendorQuotations(HttpServletRequest request) {
        return coordService.listVendorQuotations(requireProductionHouse(request, false));
    }

    @PostMapping("/vendor-coordination/quotations/{id}/respond")
    public Map<String, Object> respondVendorQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return coordService.respondVendorQuotation(requireProductionHouse(request, true), id, body);
    }

    @GetMapping("/vendor-coordination/payments")
    public List<Map<String, Object>> listVendorPayments(HttpServletRequest request) {
        return coordService.listVendorPayments(requireProductionHouse(request, false));
    }

    @PostMapping("/vendor-coordination/payments/{id}/pay")
    public Map<String, Object> recordVendorPayment(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return coordService.recordVendorPayment(requireProductionHouse(request, true), id, body);
    }

    // ==================== VENUE VENDOR COORDINATION ====================

    @GetMapping("/vendor-coordination/venues")
    public List<Map<String, Object>> searchVenues(
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "venueType", required = false) String venueType,
            @RequestParam(name = "guests", required = false) Integer guests,
            @RequestParam(name = "maxBudget", required = false) BigDecimal maxBudget,
            @RequestParam(name = "query", required = false) String query,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.searchVenues(city, venueType, guests, maxBudget, query);
    }

    @PostMapping("/vendor-coordination/venues/{venueId}/enquiries")
    public ResponseEntity<Map<String, Object>> sendVenueEnquiry(
            @PathVariable("venueId") Long venueId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.sendVenueEnquiry(requireProductionHouse(request, true), venueId, body));
    }

    @GetMapping("/vendor-coordination/venues/enquiries")
    public List<Map<String, Object>> listVenueEnquiries(HttpServletRequest request) {
        return coordService.listVenueEnquiries(requireProductionHouse(request, false));
    }

    @GetMapping("/vendor-coordination/venues/quotations")
    public List<Map<String, Object>> listVenueQuotations(HttpServletRequest request) {
        return coordService.listVenueQuotations(requireProductionHouse(request, false));
    }

    @PostMapping("/vendor-coordination/venues/quotations/{id}/respond")
    public Map<String, Object> respondVenueQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        String action = String.valueOf(body.getOrDefault("action", ""));
        BigDecimal counter = body.get("counterOfferAmount") != null && !String.valueOf(body.get("counterOfferAmount")).isBlank()
                ? new BigDecimal(String.valueOf(body.get("counterOfferAmount")))
                : null;
        String note = body.get("note") != null ? String.valueOf(body.get("note")) : null;
        BigDecimal advancePaid = body.get("advancePaidAmount") != null && !String.valueOf(body.get("advancePaidAmount")).isBlank()
                ? new BigDecimal(String.valueOf(body.get("advancePaidAmount")))
                : (body.get("paidAmount") != null && !String.valueOf(body.get("paidAmount")).isBlank()
                        ? new BigDecimal(String.valueOf(body.get("paidAmount"))) : null);
        String paymentMethod = body.get("paymentMethod") != null ? String.valueOf(body.get("paymentMethod")) : null;
        return coordService.respondVenueQuotation(
                requireProductionHouse(request, true), id, action, counter, note, advancePaid, paymentMethod);
    }

    @GetMapping("/vendor-coordination/venues/bookings")
    public List<Map<String, Object>> listVenueBookings(HttpServletRequest request) {
        return coordService.listVenueBookings(requireProductionHouse(request, false));
    }

    @PostMapping("/vendor-coordination/venues/bookings/{id}/confirm")
    public Map<String, Object> confirmVenueBooking(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        return coordService.confirmVenueBooking(requireProductionHouse(request, true), id);
    }

    // ==================== PARTNER SHOWCASE, WORKS PORTFOLIO & RATINGS ====================

    @GetMapping("/partners/{partnerUserId}/works")
    public Map<String, Object> getPartnerWorks(
            @PathVariable("partnerUserId") Long partnerUserId,
            @RequestParam(name = "partnerType", required = false) String partnerType,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, false);
        return coordService.getPartnerProfileAndWorks(partnerUserId, partnerType);
    }

    @PostMapping("/partners/{partnerUserId}/works/reviews")
    public ResponseEntity<Map<String, Object>> submitPartnerReview(
            @PathVariable("partnerUserId") Long partnerUserId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.submitPartnerWorkReview(requireProductionHouse(request, true), partnerUserId, body));
    }

    // ==================== UNIFIED COMMUNICATIONS ====================

    @GetMapping("/comms/contacts")
    public List<Map<String, Object>> listCommsContacts(
            @RequestParam(name = "role", required = false) String role,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        return coordService.listUnifiedContacts(requireProductionHouse(request, false), role, q);
    }

    @GetMapping("/comms/conversations")
    public List<Map<String, Object>> listCommsConversations(HttpServletRequest request) {
        return coordService.listUnifiedConversations(requireProductionHouse(request, false));
    }

    @GetMapping("/comms/threads/{partnerId}")
    public List<Map<String, Object>> getCommsThread(
            @PathVariable("partnerId") Long partnerId,
            HttpServletRequest request
    ) {
        return coordService.getUnifiedConversation(requireProductionHouse(request, false), partnerId);
    }

    @PostMapping("/comms/threads/{partnerId}")
    public Map<String, Object> sendCommsMessage(
            @PathVariable("partnerId") Long partnerId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return coordService.sendUnifiedMessage(requireProductionHouse(request, true), partnerId, body);
    }

    @PostMapping(value = "/comms/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> uploadCommsAttachment(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        requireProductionHouse(request, true);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a file.");
        }
        String sub = file.getContentType() != null && file.getContentType().startsWith("video/") ? "videos"
                : (file.getContentType() != null && file.getContentType().startsWith("image/") ? "photos" : "docs");
        String url = fileStorage.store(file, sub);
        return Map.of("url", url, "fileName", file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename());
    }
}
