package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CastingPortalBridgeService;
import com.example.demo.service.CategoryVendorService;
import com.example.demo.service.PlatformContractService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
public class CastingPortalIntegrationController {

    private final CastingPortalBridgeService bridgeService;
    private final PlatformContractService contractService;
    private final CategoryVendorService categoryVendorService;
    private final SessionAuthService sessionAuthService;

    public CastingPortalIntegrationController(
            CastingPortalBridgeService bridgeService,
            PlatformContractService contractService,
            CategoryVendorService categoryVendorService,
            SessionAuthService sessionAuthService
    ) {
        this.bridgeService = bridgeService;
        this.contractService = contractService;
        this.categoryVendorService = categoryVendorService;
        this.sessionAuthService = sessionAuthService;
    }

    // ==================== CASTING COMPANY PORTAL APIs ====================

    @GetMapping("/api/casting/portal/overview")
    public Map<String, Object> castingOverview(HttpServletRequest request) {
        return bridgeService.getCastingOverview(sessionAuthService.requireUser(request, UserRole.CASTING));
    }

    @GetMapping("/api/casting/portal/projects")
    public List<Map<String, Object>> listCastingProjects(HttpServletRequest request) {
        return bridgeService.listCompanyProjects(sessionAuthService.requireUser(request, UserRole.CASTING));
    }

    @PostMapping("/api/casting/portal/projects")
    public ResponseEntity<Map<String, Object>> createCastingProject(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.CASTING);
        throw new org.springframework.web.server.ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Casting Companies cannot create movie projects. Projects come from accepted Production House Face Requests."
        );
    }

    @PutMapping("/api/casting/portal/projects/{id}")
    public Map<String, Object> updateCastingProject(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return bridgeService.saveProject(sessionAuthService.requireUser(request, UserRole.CASTING), id, body);
    }

    @PatchMapping("/api/casting/portal/projects/{id}/status")
    public Map<String, Object> updateCastingProjectStatus(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        return bridgeService.updateProjectStatus(sessionAuthService.requireUser(request, UserRole.CASTING), id, body.get("status"));
    }

    @GetMapping("/api/casting/portal/professionals")
    public List<Map<String, Object>> searchProfessionals(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "skills", required = false) String skills,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.CASTING);
        return bridgeService.searchProfessionals(category, skills, city, q);
    }

    @GetMapping("/api/casting/portal/applications")
    public List<Map<String, Object>> listCastingApplications(@RequestParam(name = "projectId", required = false) Long projectId, HttpServletRequest request) {
        return bridgeService.listCompanyApplications(sessionAuthService.requireUser(request, UserRole.CASTING), projectId);
    }

    @PatchMapping("/api/casting/portal/applications/{id}/status")
    public Map<String, Object> updateApplicationStatus(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        return bridgeService.updateApplicationStatus(sessionAuthService.requireUser(request, UserRole.CASTING), id, body.get("status"), body.get("reason"));
    }

    @GetMapping("/api/casting/portal/auditions")
    public List<Map<String, Object>> listCastingAuditions(HttpServletRequest request) {
        return bridgeService.listCompanyAuditions(sessionAuthService.requireUser(request, UserRole.CASTING));
    }

    @PostMapping("/api/casting/portal/auditions")
    public ResponseEntity<Map<String, Object>> scheduleAudition(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bridgeService.scheduleAudition(sessionAuthService.requireUser(request, UserRole.CASTING), body));
    }

    @PatchMapping("/api/casting/portal/auditions/{id}")
    public Map<String, Object> updateAudition(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return bridgeService.updateAudition(sessionAuthService.requireUser(request, UserRole.CASTING), id, body);
    }

    @PostMapping("/api/casting/portal/select")
    public Map<String, Object> finalizeSelection(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return bridgeService.finalizeSelectionAndContract(sessionAuthService.requireUser(request, UserRole.CASTING), body);
    }

    @GetMapping("/api/casting/portal/contracts")
    public List<Map<String, Object>> listCastingContracts(HttpServletRequest request) {
        UserAccount castingUser = sessionAuthService.requireUser(request, UserRole.CASTING);
        return contractService.listForUser(castingUser, null, null);
    }

    @GetMapping("/api/casting/portal/notifications")
    public List<Map<String, Object>> listCastingNotifications(HttpServletRequest request) {
        return bridgeService.listMyNotifications(sessionAuthService.requireUser(request, UserRole.CASTING));
    }

    @PostMapping("/api/casting/portal/notifications/{id}/read")
    public Map<String, Boolean> markCastingNotifRead(@PathVariable("id") Long id, HttpServletRequest request) {
        bridgeService.markNotificationRead(sessionAuthService.requireUser(request, UserRole.CASTING), id);
        return Map.of("read", true);
    }

    // ==================== CASTING <-> VENDOR DISCOVERY & ENQUIRY ====================

    @GetMapping("/api/casting/portal/vendors/search")
    public List<Map<String, Object>> searchVendorsForCasting(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.CASTING);
        return categoryVendorService.searchServiceVendorsForOrganizer(category, city, maxPrice, q);
    }

    @PostMapping("/api/casting/portal/vendors/{vendorId}/enquiry")
    public ResponseEntity<Map<String, Object>> sendVendorEnquiryFromCasting(
            @PathVariable("vendorId") Long vendorId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount castingUser = sessionAuthService.requireUser(request, UserRole.CASTING);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryVendorService.sendServiceVendorEnquiry(castingUser, vendorId, body));
    }

    @GetMapping("/api/casting/portal/vendors/bookings")
    public List<Map<String, Object>> listCastingVendorBookings(HttpServletRequest request) {
        return categoryVendorService.listOrganizerServiceBookings(sessionAuthService.requireUser(request, UserRole.CASTING));
    }

    @GetMapping("/api/casting/portal/vendors/quotations")
    public List<Map<String, Object>> listCastingVendorQuotations(HttpServletRequest request) {
        return categoryVendorService.listOrganizerServiceQuotations(sessionAuthService.requireUser(request, UserRole.CASTING));
    }

    @PostMapping("/api/casting/portal/vendors/quotations/{id}/respond")
    public Map<String, Object> respondCastingVendorQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return categoryVendorService.respondToServiceQuotation(
                sessionAuthService.requireUser(request, UserRole.CASTING), id, body);
    }

    @GetMapping("/api/casting/portal/vendors/bookings/{bookingId}/messages")
    public List<Map<String, Object>> listCastingVendorBookingMessages(
            @PathVariable("bookingId") Long bookingId,
            HttpServletRequest request
    ) {
        return categoryVendorService.listBookingMessages(
                sessionAuthService.requireUser(request, UserRole.CASTING), bookingId);
    }

    @PostMapping("/api/casting/portal/vendors/bookings/{bookingId}/messages")
    public ResponseEntity<Map<String, Object>> sendCastingVendorBookingMessage(
            @PathVariable("bookingId") Long bookingId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryVendorService.sendBookingMessage(
                        sessionAuthService.requireUser(request, UserRole.CASTING), bookingId, body.get("message")));
    }

    // ==================== PROFESSIONAL (ACTOR) CASTING APIs ====================

    @GetMapping("/api/professional/casting/opportunities")
    public List<Map<String, Object>> listOpportunities(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "location", required = false) String location,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return bridgeService.listPublishedOpportunities(category, location, q);
    }

    @PostMapping("/api/professional/casting/apply")
    public ResponseEntity<Map<String, Object>> applyToCasting(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        Object pidRaw = body.get("projectId");
        if (pidRaw == null || String.valueOf(pidRaw).isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "projectId is required."));
        }
        Long projectId = Long.valueOf(String.valueOf(pidRaw));
        Long actingReqId = body.get("actingRequirementId") == null || String.valueOf(body.get("actingRequirementId")).isBlank()
                ? null : Long.valueOf(String.valueOf(body.get("actingRequirementId")));
        String cover = body.get("coverMessage") == null ? null : String.valueOf(body.get("coverMessage"));
        return ResponseEntity.status(HttpStatus.CREATED).body(bridgeService.applyToProject(actor, projectId, actingReqId, cover));
    }

    @GetMapping("/api/professional/casting/applications")
    public List<Map<String, Object>> myCastingApplications(HttpServletRequest request) {
        return bridgeService.listMyApplications(sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER));
    }

    @GetMapping("/api/professional/casting/auditions")
    public List<Map<String, Object>> myAuditions(HttpServletRequest request) {
        return bridgeService.listMyAuditions(sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER));
    }

    @PostMapping("/api/professional/casting/auditions/{id}/respond")
    public Map<String, Object> respondToAudition(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        return bridgeService.respondToAudition(sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER), id, body.get("action"), body.get("reason"));
    }

    @GetMapping("/api/professional/casting/contracts")
    public List<Map<String, Object>> myContracts(HttpServletRequest request) {
        return contractService.listForUser(sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER), null, null);
    }

    @GetMapping("/api/professional/casting/notifications")
    public List<Map<String, Object>> myNotifications(HttpServletRequest request) {
        return bridgeService.listMyNotifications(sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER));
    }

    @PostMapping("/api/professional/casting/notifications/{id}/read")
    public Map<String, Boolean> markProfessionalNotifRead(@PathVariable("id") Long id, HttpServletRequest request) {
        bridgeService.markNotificationRead(sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER), id);
        return Map.of("read", true);
    }
}
