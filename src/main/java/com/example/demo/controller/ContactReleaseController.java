package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.ContactReleaseService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for the Contact Release Fee & Direct PC -> Actor Lifecycle:
 *   - Actor Consent (Allow / Decline)
 *   - Contact Release Payment Request (per consenting candidate + GST)
 *   - Per-candidate Released Contacts
 *   - Versioned Offer Letters (+ PDF & auto-expiry)
 *   - Direct PC -> Actor Advance & Balance payments (manual + TDS)
 *   - Shoot Schedule & Attendance (reusing ProductionScheduleItem)
 *   - CC view-only status (zero salary/payment amounts)
 *   - Admin anomaly flags
 */
@RestController
public class ContactReleaseController {

    private final ContactReleaseService contactReleaseService;
    private final SessionAuthService sessionAuthService;
    private final SessionAuthHelper authHelper;

    public ContactReleaseController(
            ContactReleaseService contactReleaseService,
            SessionAuthService sessionAuthService,
            SessionAuthHelper authHelper
    ) {
        this.contactReleaseService = contactReleaseService;
        this.sessionAuthService = sessionAuthService;
        this.authHelper = authHelper;
    }

    // ==================== PRODUCTION HOUSE ENDPOINTS ====================

    @PostMapping("/api/ph/contact-release/{faceRequestId}/request-consents")
    public Map<String, Object> requestConsents(
            HttpServletRequest request,
            @PathVariable Long faceRequestId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        boolean acceptAntiBypass = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("acceptAntiBypass", "true")));
        return contactReleaseService.requestConsentsForSelected(user, faceRequestId, acceptAntiBypass);
    }

    @GetMapping("/api/ph/contact-release/released-contacts")
    public List<Map<String, Object>> listReleasedContacts(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.listReleasedContactsForProductionHouse(user, faceRequestId);
    }

    @GetMapping("/api/ph/contact-release/offers")
    public List<Map<String, Object>> listPhOffers(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.listOffersForProductionHouse(user, faceRequestId);
    }

    @PostMapping("/api/ph/contact-release/offers")
    public Map<String, Object> saveOffer(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body,
            @RequestParam(defaultValue = "false") boolean sendNow
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.saveOfferLetter(user, body, sendNow);
    }

    @GetMapping("/api/ph/contact-release/offers/{offerId}/pdf")
    public ResponseEntity<byte[]> downloadOfferPdfPh(HttpServletRequest request, @PathVariable Long offerId) {
        sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        byte[] pdf = contactReleaseService.buildOfferPdf(offerId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=offer-" + offerId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/api/ph/contact-release/direct-payments")
    public Map<String, Object> recordDirectPayment(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.recordDirectActorPayment(user, body);
    }

    @GetMapping("/api/ph/contact-release/direct-payments")
    public List<Map<String, Object>> listPhDirectPayments(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.listDirectActorPaymentsForPh(user, faceRequestId);
    }

    @GetMapping("/api/ph/contact-release/chat/{shortlistedProfileId}")
    public List<Map<String, Object>> listPhActorMessages(
            HttpServletRequest request,
            @PathVariable Long shortlistedProfileId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.listPcActorMessagesForPh(user, shortlistedProfileId);
    }

    @PostMapping("/api/ph/contact-release/chat/{shortlistedProfileId}")
    public Map<String, Object> sendPhActorMessage(
            HttpServletRequest request,
            @PathVariable Long shortlistedProfileId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.sendPcActorMessageFromPh(user, shortlistedProfileId, String.valueOf(body.getOrDefault("body", "")));
    }

    @GetMapping("/api/ph/contact-release/schedules")
    public List<Map<String, Object>> listPhSchedules(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.listShootSchedulesForProductionHouse(user, faceRequestId);
    }

    @PostMapping("/api/ph/contact-release/schedules")
    public Map<String, Object> scheduleShoot(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return contactReleaseService.scheduleActorShoot(user, body);
    }

    @PostMapping("/api/ph/contact-release/schedules/{attendanceId}/attendance")
    public Map<String, Object> markAttendance(
            HttpServletRequest request,
            @PathVariable Long attendanceId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        String status = body.get("attendanceStatus") != null ? String.valueOf(body.get("attendanceStatus")) : "JOINED";
        String stage = body.get("bookingStage") != null ? String.valueOf(body.get("bookingStage")) : null;
        String notes = body.get("notes") != null ? String.valueOf(body.get("notes")) : null;
        return contactReleaseService.markShootAttendance(user, attendanceId, status, stage, notes);
    }

    // ==================== CASTING COMPANY ENDPOINTS ====================

    @PostMapping("/api/casting/contact-release/{shortlistedProfileId}/request-consent")
    public Map<String, Object> requestConsentFromCc(
            HttpSession session,
            @PathVariable Long shortlistedProfileId
    ) {
        CastingCompany cc = authHelper.requireApprovedActiveCompany(session);
        return contactReleaseService.requestConsentFromCastingCompany(cc, shortlistedProfileId);
    }

    @GetMapping("/api/casting/contact-release/selected")
    public List<Map<String, Object>> listCcSelected(
            HttpSession session,
            @RequestParam(required = false) Long faceRequestId
    ) {
        CastingCompany cc = authHelper.requireApprovedActiveCompany(session);
        return contactReleaseService.listSelectedByProductionForCastingCompany(cc, faceRequestId);
    }

    @PostMapping("/api/casting/contact-release/{faceRequestId}/payment-request")
    @SuppressWarnings("unchecked")
    public Map<String, Object> sendContactReleasePaymentRequest(
            HttpSession session,
            @PathVariable Long faceRequestId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        CastingCompany cc = authHelper.requireApprovedActiveCompany(session);
        List<Long> profileIds = null;
        Integer dueDays = null;
        if (body != null) {
            Object rawIds = body.get("shortlistedProfileIds");
            if (rawIds instanceof List<?> list) {
                profileIds = list.stream().map(x -> Long.parseLong(String.valueOf(x))).toList();
            }
            if (body.get("dueDays") != null) {
                try { dueDays = Integer.parseInt(String.valueOf(body.get("dueDays"))); } catch (Exception ignored) {}
            }
        }
        return contactReleaseService.sendContactReleasePaymentRequest(cc, faceRequestId, profileIds, dueDays);
    }

    @GetMapping("/api/casting/contact-release/follow-up-statuses")
    public List<Map<String, Object>> listCcFollowUpStatuses(
            HttpSession session,
            @RequestParam(required = false) Long faceRequestId
    ) {
        CastingCompany cc = authHelper.requireApprovedActiveCompany(session);
        return contactReleaseService.listCcFollowUpStatuses(cc, faceRequestId);
    }

    // ==================== ACTOR / PROFESSIONAL ENDPOINTS ====================

    @GetMapping("/api/actor/contact-release/consents")
    public List<Map<String, Object>> listActorConsents(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        return contactReleaseService.listConsentsForActor(user);
    }

    @PostMapping("/api/actor/contact-release/consents/{consentId}/respond")
    public Map<String, Object> respondActorConsent(
            HttpServletRequest request,
            @PathVariable Long consentId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        String decision = body.get("decision") != null ? String.valueOf(body.get("decision")) : "";
        String note = body.get("actorNote") != null ? String.valueOf(body.get("actorNote")) : null;
        return contactReleaseService.respondConsent(user, consentId, decision, note);
    }

    @GetMapping("/api/actor/contact-release/offers")
    public List<Map<String, Object>> listActorOffers(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        return contactReleaseService.listOffersForActor(user);
    }

    @PostMapping("/api/actor/contact-release/offers/{offerId}/respond")
    public Map<String, Object> respondActorOffer(
            HttpServletRequest request,
            @PathVariable Long offerId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        String decision = body.get("decision") != null ? String.valueOf(body.get("decision")) : "";
        String comment = body.get("comment") != null ? String.valueOf(body.get("comment")) : null;
        return contactReleaseService.respondToOffer(user, offerId, decision, comment);
    }

    @GetMapping("/api/actor/contact-release/offers/{offerId}/pdf")
    public ResponseEntity<byte[]> downloadOfferPdfActor(HttpServletRequest request, @PathVariable Long offerId) {
        sessionAuthService.requireUser(request, UserRole.ACTOR);
        byte[] pdf = contactReleaseService.buildOfferPdf(offerId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=offer-" + offerId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/api/actor/contact-release/schedules")
    public List<Map<String, Object>> listActorSchedules(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        return contactReleaseService.listShootSchedulesForActor(user);
    }

    @PostMapping("/api/actor/contact-release/schedules/{attendanceId}/confirm")
    public Map<String, Object> confirmActorSchedule(
            HttpServletRequest request,
            @PathVariable Long attendanceId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        return contactReleaseService.confirmShootSchedule(user, attendanceId);
    }

    @GetMapping("/api/actor/contact-release/direct-payments")
    public List<Map<String, Object>> listActorDirectPayments(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        return contactReleaseService.listDirectActorPaymentsForActor(user);
    }

    @PostMapping("/api/actor/contact-release/direct-payments/{paymentId}/confirm")
    public Map<String, Object> confirmActorDirectPayment(
            HttpServletRequest request,
            @PathVariable Long paymentId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        boolean received = Boolean.parseBoolean(String.valueOf(body.getOrDefault("received", "true")));
        String note = body.get("note") != null ? String.valueOf(body.get("note")) : "";
        return contactReleaseService.confirmDirectActorPayment(user, paymentId, received, note);
    }

    @GetMapping("/api/actor/contact-release/chat/{shortlistedProfileId}")
    public List<Map<String, Object>> listActorPcMessages(
            HttpServletRequest request,
            @PathVariable Long shortlistedProfileId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        return contactReleaseService.listPcActorMessagesForActor(user, shortlistedProfileId);
    }

    @PostMapping("/api/actor/contact-release/chat/{shortlistedProfileId}")
    public Map<String, Object> sendActorPcMessage(
            HttpServletRequest request,
            @PathVariable Long shortlistedProfileId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR);
        return contactReleaseService.sendPcActorMessageFromActor(user, shortlistedProfileId, String.valueOf(body.getOrDefault("body", "")));
    }

    // ==================== ADMIN ENDPOINTS ====================

    @GetMapping("/api/admin/contact-release/anomalies")
    public List<Map<String, Object>> listAdminAnomalies(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return contactReleaseService.listFlaggedPcAnomalies();
    }
}
