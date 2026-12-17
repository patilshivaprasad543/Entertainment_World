package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.EventProfessionalIntegrationService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class EventProfessionalIntegrationController {

    private final SessionAuthService sessionAuthService;
    private final EventProfessionalIntegrationService integrationService;

    public EventProfessionalIntegrationController(
            SessionAuthService sessionAuthService,
            EventProfessionalIntegrationService integrationService) {
        this.sessionAuthService = sessionAuthService;
        this.integrationService = integrationService;
    }

    // ==================== EVENT ORGANIZER ENDPOINTS ====================

    @GetMapping("/api/organizer/events/opportunities")
    public List<Map<String, Object>> listOrganizerOpportunities(
            HttpServletRequest request,
            @RequestParam(required = false) Long eventId) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.listOrganizerOpportunities(org, eventId);
    }

    @PostMapping("/api/organizer/events/opportunities")
    public Map<String, Object> createOpportunity(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.createOpportunity(org, body);
    }

    @PatchMapping("/api/organizer/events/opportunities/{id}/status")
    public Map<String, Object> updateOpportunityStatus(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.updateOpportunityStatus(org, id, String.valueOf(body.getOrDefault("status", "")));
    }

    @GetMapping("/api/organizer/events/professionals/discover")
    public List<Map<String, Object>> discoverProfessionals(
            HttpServletRequest request,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer minExperience,
            @RequestParam(required = false) Boolean verifiedOnly) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.discoverProfessionals(category, city, q, minExperience, verifiedOnly);
    }

    @GetMapping("/api/organizer/events/applications")
    public List<Map<String, Object>> listOrganizerApplications(
            HttpServletRequest request,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) Long opportunityId) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.listOrganizerApplications(org, eventId, opportunityId);
    }

    @PatchMapping("/api/organizer/events/applications/{id}/status")
    public Map<String, Object> updateApplicationStatus(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.updateApplicationStatus(org, id, body);
    }

    @PostMapping("/api/organizer/events/bookings/{bookingId}/contract")
    public Map<String, Object> createBookingContract(
            HttpServletRequest request,
            @PathVariable("bookingId") Long bookingId,
            @RequestBody Map<String, Object> body) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.createBookingContract(org, bookingId, body);
    }

    @PatchMapping("/api/organizer/events/bookings/{bookingId}/lifecycle")
    public Map<String, Object> updateOrganizerBookingLifecycle(
            HttpServletRequest request,
            @PathVariable("bookingId") Long bookingId,
            @RequestBody Map<String, Object> body) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.updateOrganizerBookingLifecycle(org, bookingId, body);
    }

    @GetMapping("/api/organizer/events/payments")
    public Map<String, Object> listOrganizerEventPayments(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.listOrganizerEventPayments(org);
    }

    @PostMapping("/api/organizer/events/payments")
    public Map<String, Object> createOrganizerEventPayment(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.createOrganizerEventPayment(org, body);
    }

    @PutMapping("/api/organizer/events/payments/{id}")
    public Map<String, Object> updateOrganizerEventPayment(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.updateOrganizerEventPayment(org, id, body);
    }

    @DeleteMapping("/api/organizer/events/payments/{id}")
    public Map<String, Object> deleteOrganizerEventPayment(
            HttpServletRequest request,
            @PathVariable Long id) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return integrationService.deleteOrganizerEventPayment(org, id);
    }

    // ==================== PROFESSIONAL (ACTOR) ENDPOINTS ====================

    @GetMapping("/api/professional/events/summary")
    public Map<String, Object> getProfessionalEventsSummary(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.getProfessionalEventsSummary(prof);
    }

    @GetMapping("/api/professional/events/opportunities")
    public List<Map<String, Object>> listPublishedOpportunities(
            HttpServletRequest request,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String q) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.listPublishedOpportunities(prof, category, city, q);
    }

    @PostMapping("/api/professional/events/opportunities/{id}/apply")
    public Map<String, Object> applyToOpportunity(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.applyToOpportunity(prof, id, body);
    }

    @GetMapping("/api/professional/events/applications")
    public List<Map<String, Object>> listMyApplications(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.listMyApplications(prof);
    }

    @PostMapping("/api/professional/events/applications/{id}/withdraw")
    public Map<String, Object> withdrawApplication(
            HttpServletRequest request,
            @PathVariable("id") Long id) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.withdrawApplication(prof, id);
    }

    @GetMapping("/api/professional/events/invitations")
    public List<Map<String, Object>> listProfessionalInvitations(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.listProfessionalInvitations(prof);
    }

    @PostMapping("/api/professional/events/invitations/{bookingId}/respond")
    public Map<String, Object> respondToInvitation(
            HttpServletRequest request,
            @PathVariable("bookingId") Long bookingId,
            @RequestBody Map<String, Object> body) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.respondToInvitation(prof, bookingId, body);
    }

    @GetMapping("/api/professional/events/assignments")
    public Map<String, Object> listProfessionalAssignments(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.listProfessionalAssignments(prof);
    }

    @GetMapping("/api/professional/events/contracts")
    public List<Map<String, Object>> listProfessionalEventContracts(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.listProfessionalEventContracts(prof);
    }

    @GetMapping("/api/professional/events/notifications")
    public List<Map<String, Object>> listProfessionalEventNotifications(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.listProfessionalEventNotifications(prof);
    }

    @GetMapping("/api/professional/events/payments")
    public List<Map<String, Object>> listProfessionalEventPayments(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return integrationService.listProfessionalEventPayments(prof);
    }
}
