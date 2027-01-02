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
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        boolean acceptAntiBypass = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("acceptAntiBypass", "true")));
        return contactReleaseService.requestConsentsForSelected(user, faceRequestId, acceptAntiBypass);
    }

    @PostMapping("/api/ph/contact-release/confirmed/{shortlistedProfileId}/revert")
    public Map<String, Object> revertConfirmedToShortlist(
            HttpServletRequest request,
            @PathVariable Long shortlistedProfileId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.revertConfirmationToShortlist(user, shortlistedProfileId);
    }

    @GetMapping("/api/ph/contact-release/released-contacts")
    public List<Map<String, Object>> listReleasedContacts(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.listReleasedContactsForProductionHouse(user, faceRequestId);
    }

    @GetMapping("/api/ph/contact-release/offers")
    public List<Map<String, Object>> listPhOffers(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.listOffersForProductionHouse(user, faceRequestId);
    }

    @PostMapping("/api/ph/contact-release/offers")
    public Map<String, Object> saveOffer(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body,
            @RequestParam(defaultValue = "false") boolean sendNow
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.saveOfferLetter(user, body, sendNow);
    }

    @GetMapping("/api/ph/contact-release/offers/{offerId}/pdf")
    public ResponseEntity<byte[]> downloadOfferPdfPh(HttpServletRequest request, @PathVariable Long offerId) {
        sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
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
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.recordDirectActorPayment(user, body);
    }

    @GetMapping("/api/ph/contact-release/direct-payments")
    public List<Map<String, Object>> listPhDirectPayments(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.listDirectActorPaymentsForPh(user, faceRequestId);
    }

    @GetMapping("/api/ph/contact-release/chat/{shortlistedProfileId}")
    public List<Map<String, Object>> listPhActorMessages(
            HttpServletRequest request,
            @PathVariable Long shortlistedProfileId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.listPcActorMessagesForPh(user, shortlistedProfileId);
    }

    @PostMapping("/api/ph/contact-release/chat/{shortlistedProfileId}")
    public Map<String, Object> sendPhActorMessage(
            HttpServletRequest request,
            @PathVariable Long shortlistedProfileId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.sendPcActorMessageFromPh(user, shortlistedProfileId, String.valueOf(body.getOrDefault("body", "")));
    }

    @GetMapping("/api/ph/contact-release/schedules")
    public List<Map<String, Object>> listPhSchedules(
            HttpServletRequest request,
            @RequestParam(required = false) Long faceRequestId
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.listShootSchedulesForProductionHouse(user, faceRequestId);
    }

    @PostMapping("/api/ph/contact-release/schedules")
    public Map<String, Object> scheduleShoot(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return contactReleaseService.scheduleActorShoot(user, body);
    }

    @PostMapping("/api/ph/contact-release/schedules/{attendanceId}/attendance")
    public Map<String, Object> markAttendance(
            HttpServletRequest request,
            @PathVariable Long attendanceId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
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

    // ==================== AUDITION TAPE UPLOAD (CC -> PC) ====================

    private static final java.nio.file.Path AUDITION_TAPES_DIR = java.nio.file.Paths.get("uploads", "audition-tapes").toAbsolutePath().normalize();
    private static final java.util.Set<String> ALLOWED_VIDEO_EXT = java.util.Set.of("mp4", "webm", "mov", "m4v");

    @PostMapping(value = "/api/dashboard/face-requests/upload-audition-tape", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadAuditionTape(
            HttpSession session,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file
    ) {
        authHelper.requireApprovedActiveCompany(session);
        if (file == null || file.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Please choose an audition tape video file.");
        }
        String orig = file.getOriginalFilename() == null ? "tape.mp4" : file.getOriginalFilename();
        String ext = orig.contains(".") ? orig.substring(orig.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT) : "mp4";
        if (!ALLOWED_VIDEO_EXT.contains(ext)) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Allowed video formats: MP4, WebM, MOV, M4V.");
        }
        if (file.getSize() > 100L * 1024L * 1024L) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Video file must be under 100 MB.");
        }
        try {
            java.nio.file.Files.createDirectories(AUDITION_TAPES_DIR);
            String storedName = "tape-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "." + ext;
            java.nio.file.Path dest = AUDITION_TAPES_DIR.resolve(storedName).normalize();
            if (!dest.startsWith(AUDITION_TAPES_DIR)) {
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid file path.");
            }
            java.nio.file.Files.copy(file.getInputStream(), dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return Map.of("auditionVideoUrl", "/api/face-request-tapes/" + storedName, "fileName", storedName);
        } catch (java.io.IOException ex) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Unable to save audition tape video.");
        }
    }

    @GetMapping("/api/face-request-tapes/{fileName}")
    public ResponseEntity<org.springframework.core.io.Resource> streamAuditionTape(@PathVariable String fileName) {
        if (fileName == null || fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid file name.");
        }
        try {
            java.nio.file.Path p = AUDITION_TAPES_DIR.resolve(fileName).normalize();
            if (!p.startsWith(AUDITION_TAPES_DIR) || !java.nio.file.Files.exists(p)) {
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Audition tape not found.");
            }
            String contentType = fileName.endsWith(".webm") ? "video/webm" : (fileName.endsWith(".mov") ? "video/quicktime" : "video/mp4");
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                    .body(new org.springframework.core.io.UrlResource(p.toUri()));
        } catch (java.io.IOException ex) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read audition tape.");
        }
    }

    // ==================== ADMIN ENDPOINTS ====================

    @GetMapping("/api/admin/contact-release/anomalies")
    public List<Map<String, Object>> listAdminAnomalies(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return contactReleaseService.listFlaggedPcAnomalies();
    }
}
