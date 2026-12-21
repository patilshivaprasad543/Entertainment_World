package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CastingCoordinationService;
import com.example.demo.service.CastingPortalBridgeService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class CastingCoordinationController {

    private final CastingCoordinationService coordService;
    private final SessionAuthHelper authHelper;
    private final SessionAuthService sessionAuthService;
    private final CastingPortalBridgeService bridgeService;
    private final FileStorageService fileStorage;

    public CastingCoordinationController(
            CastingCoordinationService coordService,
            SessionAuthHelper authHelper,
            SessionAuthService sessionAuthService,
            CastingPortalBridgeService bridgeService,
            FileStorageService fileStorage
    ) {
        this.coordService = coordService;
        this.authHelper = authHelper;
        this.sessionAuthService = sessionAuthService;
        this.bridgeService = bridgeService;
        this.fileStorage = fileStorage;
    }

    // ==================== EVENT MANAGER COORDINATION ====================

    @GetMapping("/event-coordination/managers")
    public List<Map<String, Object>> searchEventManagers(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "city", required = false) String city,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "EVENT_MODULE");
        return coordService.searchEventManagers(q, city);
    }

    @GetMapping("/event-coordination/hosted-events")
    public List<Map<String, Object>> listHostedEvents(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "eventType", required = false) String eventType,
            @RequestParam(name = "companyUserId", required = false) Long companyUserId,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "EVENT_MODULE");
        return coordService.listHostedEvents(q, city, eventType, companyUserId);
    }

    @GetMapping("/event-coordination/hosted-events/{eventId}/availability")
    public List<Map<String, Object>> getHostedEventAvailability(
            @PathVariable("eventId") Long eventId,
            @RequestParam(name = "start", required = false) java.time.LocalDate start,
            @RequestParam(name = "end", required = false) java.time.LocalDate end,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "EVENT_MODULE");
        return coordService.getHostedEventAvailability(eventId, start, end);
    }

    @GetMapping("/event-coordination/requests")
    public List<Map<String, Object>> listEventRequests(
            @RequestParam(name = "projectId", required = false) Long projectId,
            @RequestParam(name = "status", required = false) String status,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.listCompanyEventRequests(requireCastingCompanyWithPerm(request, session, false, "EVENT_MODULE"), projectId, status);
    }

    @PostMapping("/event-coordination/requests")
    public ResponseEntity<Map<String, Object>> createEventRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.createEventCoordinationRequest(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE"), body));
    }

    @PatchMapping("/event-coordination/requests/{id}/status")
    public Map<String, Object> updateEventRequestStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.updateEventRequestStatusAsCompany(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE"), id, body);
    }

    @PostMapping("/event-coordination/requests/{id}/contract")
    public Map<String, Object> createEventCoordinationContract(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.createCoordinationContractAsCompany(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE"), id, body);
    }

    @PostMapping("/event-coordination/requests/{id}/contract/sign")
    public Map<String, Object> signEventCoordinationContract(
            @PathVariable("id") Long id,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.signCoordinationContractAsCompany(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE"), id);
    }

    @PostMapping("/event-coordination/requests/{id}/pay-advance")
    public Map<String, Object> payEventCoordinationAdvance(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.payEventRequestAdvanceAsCompany(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE"), id, body);
    }

    @PostMapping(value = "/event-coordination/requests/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadEventCoordinationDoc(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.uploadCoordinationDocument(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE"), null, id, file);
    }

    @GetMapping("/event-coordination/requests/{id}/messages")
    public List<Map<String, Object>> listEventMessages(
            @PathVariable("id") Long id,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.listCoordinationMessages(requireCastingCompanyWithPerm(request, session, false, "EVENT_MODULE"), null, id);
    }

    @PostMapping("/event-coordination/requests/{id}/messages")
    public Map<String, Object> postEventMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.postCoordinationMessage(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE"), null, id, body);
    }

    // ==================== VENDOR COORDINATION ====================

    @GetMapping("/vendor-coordination/vendors")
    public List<Map<String, Object>> searchVendors(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE");
        return coordService.searchVendors(category, city, maxPrice, q);
    }

    @GetMapping("/vendor-coordination/vendors/{vendorId}/availability")
    public List<Map<String, Object>> getServiceVendorAvailability(
            @PathVariable("vendorId") Long vendorId,
            @RequestParam(name = "start", required = false) java.time.LocalDate start,
            @RequestParam(name = "end", required = false) java.time.LocalDate end,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE");
        return coordService.getServiceVendorAvailability(vendorId, start, end);
    }

    @GetMapping("/vendor-coordination/services")
    public List<Map<String, Object>> listVendorServices(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "companyUserId", required = false) Long companyUserId,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE");
        return coordService.listVendorServices(category, city, maxPrice, companyUserId, q);
    }

    @PostMapping("/vendor-coordination/enquiries/{vendorId}")
    public ResponseEntity<Map<String, Object>> sendVendorEnquiry(
            @PathVariable("vendorId") Long vendorId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.sendVendorEnquiry(requireCastingCompanyWithPerm(request, session, "VENDOR_MODULE"), vendorId, body));
    }

    @GetMapping("/vendor-coordination/bookings")
    public List<Map<String, Object>> listVendorBookings(HttpServletRequest request, HttpSession session) {
        return coordService.listVendorBookings(requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE"));
    }

    @GetMapping("/vendor-coordination/quotations")
    public List<Map<String, Object>> listVendorQuotations(HttpServletRequest request, HttpSession session) {
        return coordService.listVendorQuotations(requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE"));
    }

    @PostMapping("/vendor-coordination/quotations/{id}/respond")
    public Map<String, Object> respondVendorQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.respondVendorQuotation(requireCastingCompanyWithPerm(request, session, "VENDOR_MODULE"), id, body);
    }

    @GetMapping("/vendor-coordination/payments")
    public List<Map<String, Object>> listVendorPayments(HttpServletRequest request, HttpSession session) {
        return coordService.listVendorPayments(requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE"));
    }

    @PostMapping("/vendor-coordination/payments/{id}/pay")
    public Map<String, Object> recordVendorPayment(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.recordVendorPayment(requireCastingCompanyWithPerm(request, session, "VENDOR_MODULE"), id, body);
    }

    // ==================== VENUE VENDOR COORDINATION ====================

    @GetMapping("/vendor-coordination/venues")
    public List<Map<String, Object>> searchVenues(
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "venueType", required = false) String venueType,
            @RequestParam(name = "guests", required = false) Integer guests,
            @RequestParam(name = "maxBudget", required = false) BigDecimal maxBudget,
            @RequestParam(name = "query", required = false) String query,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE");
        return coordService.searchVenues(city, venueType, guests, maxBudget, query);
    }

    @PostMapping("/vendor-coordination/venues/{venueId}/enquiries")
    public ResponseEntity<Map<String, Object>> sendVenueEnquiry(
            @PathVariable("venueId") Long venueId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.sendVenueEnquiry(requireCastingCompanyWithPerm(request, session, "VENDOR_MODULE"), venueId, body));
    }

    @GetMapping("/vendor-coordination/venues/enquiries")
    public List<Map<String, Object>> listVenueEnquiries(HttpServletRequest request, HttpSession session) {
        return coordService.listVenueEnquiries(requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE"));
    }

    @GetMapping("/vendor-coordination/venues/quotations")
    public List<Map<String, Object>> listVenueQuotations(HttpServletRequest request, HttpSession session) {
        return coordService.listVenueQuotations(requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE"));
    }

    @PostMapping("/vendor-coordination/venues/quotations/{id}/respond")
    public Map<String, Object> respondVenueQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        String action = body.get("action") == null ? "" : String.valueOf(body.get("action"));
        BigDecimal counter = body.get("counterOfferAmount") == null || String.valueOf(body.get("counterOfferAmount")).isBlank()
                ? null : new BigDecimal(String.valueOf(body.get("counterOfferAmount")));
        BigDecimal advancePaid = body.get("advancePaidAmount") == null || String.valueOf(body.get("advancePaidAmount")).isBlank()
                ? null : new BigDecimal(String.valueOf(body.get("advancePaidAmount")));
        String paymentMethod = body.get("paymentMethod") == null ? null : String.valueOf(body.get("paymentMethod"));
        String note = body.get("note") == null ? null : String.valueOf(body.get("note"));
        return coordService.respondVenueQuotation(
                requireCastingCompanyWithPerm(request, session, "VENDOR_MODULE"), id, action, counter, note, advancePaid, paymentMethod);
    }

    @GetMapping("/vendor-coordination/venues/bookings")
    public List<Map<String, Object>> listVenueBookings(HttpServletRequest request, HttpSession session) {
        return coordService.listVenueBookings(requireCastingCompanyWithPerm(request, session, false, "VENDOR_MODULE"));
    }

    @PostMapping("/vendor-coordination/venues/bookings/{id}/confirm")
    public Map<String, Object> confirmVenueBooking(
            @PathVariable("id") Long id,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.confirmVenueBooking(requireCastingCompanyWithPerm(request, session, "VENDOR_MODULE"), id);
    }

    // ==================== PARTNER COMPANY PROFILES, WORKS & RATINGS ====================

    @GetMapping("/partners/{partnerUserId}/works")
    public Map<String, Object> getPartnerWorks(
            @PathVariable("partnerUserId") Long partnerUserId,
            @RequestParam(name = "partnerType", required = false) String partnerType,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingCompanyWithPerm(request, session, false, "EVENT_MODULE", "VENDOR_MODULE");
        return coordService.getPartnerProfileAndWorks(partnerUserId, partnerType);
    }

    @PostMapping("/partners/{partnerUserId}/works/reviews")
    public ResponseEntity<Map<String, Object>> submitPartnerReview(
            @PathVariable("partnerUserId") Long partnerUserId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coordService.submitPartnerWorkReview(requireCastingCompanyWithPerm(request, session, "EVENT_MODULE", "VENDOR_MODULE"), partnerUserId, body));
    }

    // ==================== CENTRALIZED COMMUNICATION CENTER ====================

    @GetMapping("/comms/contacts")
    public List<Map<String, Object>> listCommsContacts(
            @RequestParam(name = "role", required = false) String role,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany c = requireCastingMemberOrCompany(request, session, false);
        List<Map<String, Object>> list = coordService.listUnifiedContacts(c, role, q);
        if (!authHelper.hasActivePass(c)) {
            return list.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return list;
    }

    @GetMapping("/comms/conversations")
    public List<Map<String, Object>> listCommsConversations(HttpServletRequest request, HttpSession session) {
        return coordService.listUnifiedConversations(requireCastingMemberOrCompany(request, session, false));
    }

    @GetMapping("/comms/threads/{partnerId}")
    public List<Map<String, Object>> getCommsThread(
            @PathVariable("partnerId") Long partnerId,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.getUnifiedConversation(requireCastingMemberOrCompany(request, session, false), partnerId);
    }

    @PostMapping("/comms/threads/{partnerId}")
    public Map<String, Object> sendCommsMessage(
            @PathVariable("partnerId") Long partnerId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return coordService.sendUnifiedMessage(requireCastingMemberOrCompany(request, session), partnerId, body);
    }

    @PostMapping(value = "/comms/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> uploadCommsAttachment(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireCastingMemberOrCompany(request, session);
        String url = fileStorage.store(file, "docs");
        Map<String, String> out = new LinkedHashMap<>();
        out.put("url", url);
        out.put("fileName", file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment");
        return out;
    }

    private CastingCompany requireCastingMemberOrCompany(HttpServletRequest request, HttpSession session) {
        return requireCastingMemberOrCompany(request, session, true);
    }

    private CastingCompany requireCastingMemberOrCompany(HttpServletRequest request, HttpSession session, boolean requirePaidPass) {
        CastingCompany c;
        if (session != null && SessionAuthHelper.ROLE_COMPANY.equals(session.getAttribute(SessionAuthHelper.SESSION_ROLE))) {
            c = requirePaidPass ? authHelper.requirePaidDashboardCompany(session) : authHelper.requireDashboardCompany(session);
            return c;
        }
        UserAccount castingUser = sessionAuthService.requireUser(request, UserRole.CASTING);
        c = bridgeService.resolveOrCreateCastingCompany(castingUser);
        if (requirePaidPass) {
            authHelper.assertActivePass(c);
        }
        return c;
    }

    private CastingCompany requireCastingCompanyWithPerm(HttpServletRequest request, HttpSession session, String... anyPermissions) {
        return requireCastingCompanyWithPerm(request, session, true, anyPermissions);
    }

    private CastingCompany requireCastingCompanyWithPerm(HttpServletRequest request, HttpSession session, boolean requirePaidPass, String... anyPermissions) {
        CastingCompany c = requireCastingMemberOrCompany(request, session, requirePaidPass);
        authHelper.requireTeamPermission(session, anyPermissions);
        return c;
    }
}
