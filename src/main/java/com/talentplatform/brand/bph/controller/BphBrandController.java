package com.talentplatform.brand.bph.controller;

import com.talentplatform.brand.bph.service.BphPromotionService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/brand/{brandId}/bph")
public class BphBrandController {

    private final WorkspaceAccessService accessService;
    private final BphPromotionService service;
    private final FileStorageService fileStorage;

    public BphBrandController(WorkspaceAccessService accessService,
                              BphPromotionService service,
                              FileStorageService fileStorage) {
        this.accessService = accessService;
        this.service = service;
        this.fileStorage = fileStorage;
    }

    @GetMapping("/summary")
    public Map<String, Object> summary(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.getBrandSummary(m.brand().getId());
    }

    @GetMapping("/production-houses")
    public List<Map<String, Object>> listProductionHouses(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "city", required = false, defaultValue = "") String city,
            @RequestParam(value = "q", required = false, defaultValue = "") String q,
            HttpServletRequest req
    ) {
        accessService.requireAccess(req, brandId);
        return service.listProductionHouses(city, q);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadFile(
            @PathVariable("brandId") Long brandId,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest req
    ) {
        accessService.requireAccess(req, brandId);
        String url = fileStorage.store(file, "bph");
        return Map.of("url", url != null ? url : "");
    }

    // ---- Promotion Requests ----

    @GetMapping("/requests")
    public List<Map<String, Object>> listRequests(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "platform", required = false) String platform,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "budgetMax", required = false) BigDecimal budgetMax,
            @RequestParam(value = "deadlineBefore", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadlineBefore,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandRequests(m.brand().getId(), status, platform, city, budgetMax, deadlineBefore);
    }

    @GetMapping("/requests/{requestId}")
    public Map<String, Object> getRequestDetail(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.getRequestDetail(requestId, "BRAND", m.brand().getId());
    }

    @PostMapping("/requests")
    public ResponseEntity<Map<String, Object>> createRequest(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createRequest(m.brand(), body));
    }

    @PutMapping("/requests/{requestId}")
    public Map<String, Object> updateRequest(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.updateRequest(m.brand(), requestId, body);
    }

    @PostMapping("/requests/{requestId}/publish")
    public Map<String, Object> publishRequest(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.publishRequest(m.brand(), requestId);
    }

    @PostMapping("/requests/{requestId}/invite")
    public Map<String, Object> inviteProductionHouse(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        Long phId = Long.parseLong(String.valueOf(body.get("productionHouseId")));
        String message = body.get("message") != null ? body.get("message").toString() : "";
        return service.inviteProductionHouse(m.brand(), requestId, phId, message);
    }

    @GetMapping("/invitations")
    public List<Map<String, Object>> listInvitations(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandInvitations(m.brand().getId());
    }

    // ---- Proposals ----

    @GetMapping("/proposals")
    public List<Map<String, Object>> listProposals(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandProposals(m.brand().getId());
    }

    @PostMapping("/proposals/{proposalId}/{action}")
    public Map<String, Object> proposalAction(
            @PathVariable("brandId") Long brandId,
            @PathVariable("proposalId") Long proposalId,
            @PathVariable("action") String action,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.brandProposalAction(m.brand(), proposalId, action, body != null ? body : Map.of());
    }

    // ---- Pitches (Production House -> Brand) ----

    @GetMapping("/pitches")
    public List<Map<String, Object>> listPitches(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandPitches(m.brand().getId());
    }

    @PostMapping("/pitches/{pitchId}/{action}")
    public Map<String, Object> respondPitch(
            @PathVariable("brandId") Long brandId,
            @PathVariable("pitchId") Long pitchId,
            @PathVariable("action") String action,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.respondToPitch(m.brand(), pitchId, action, body != null ? body : Map.of());
    }

    // ---- Agreements ----

    @GetMapping("/agreements")
    public List<Map<String, Object>> listAgreements(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandAgreements(m.brand().getId());
    }

    @PostMapping("/requests/{requestId}/agreement/accept")
    public Map<String, Object> acceptAgreement(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String actor = m.user().getFullName() != null && !m.user().getFullName().isBlank()
                ? m.user().getFullName() : m.brand().getBrandName();
        String sigName = body != null && body.get("signatureName") != null ? body.get("signatureName").toString() : null;
        String sigData = body != null && body.get("signatureData") != null ? body.get("signatureData").toString() : null;
        return service.acceptAgreement(requestId, "BRAND", m.brand().getId(), actor, sigName, sigData);
    }

    // ---- Payments & Deliverables ----

    @PostMapping("/requests/{requestId}/advance/pay")
    public Map<String, Object> payAdvance(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String ref = body != null && body.get("paymentRef") != null ? body.get("paymentRef").toString() : "";
        return service.payAdvanceMilestone(m.brand(), requestId, ref);
    }

    @GetMapping("/payments")
    public List<Map<String, Object>> listPayments(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandPayments(m.brand().getId());
    }

    @PostMapping("/milestones/{milestoneId}/{action}")
    public Map<String, Object> reviewMilestone(
            @PathVariable("brandId") Long brandId,
            @PathVariable("milestoneId") Long milestoneId,
            @PathVariable("action") String action,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String feedback = body != null && body.get("feedback") != null ? body.get("feedback").toString() : "";
        String paymentRef = body != null && body.get("paymentRef") != null ? body.get("paymentRef").toString() : null;
        return service.reviewMilestone(m.brand(), milestoneId, action, feedback, paymentRef);
    }

    // ---- Status / Review / Chat / Notifications ----

    @PostMapping("/requests/{requestId}/status/{action}")
    public Map<String, Object> updateStatus(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @PathVariable("action") String action,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String reason = body != null && body.get("reason") != null ? body.get("reason").toString() : "";
        return service.updateSpecialStatus(requestId, "BRAND", m.brand().getId(), action, reason);
    }

    @PostMapping("/requests/{requestId}/review")
    public Map<String, Object> review(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        Integer rating = body.get("rating") != null ? Integer.parseInt(body.get("rating").toString()) : 5;
        String comment = body.get("comment") != null ? body.get("comment").toString() : "";
        return service.submitReview(requestId, "BRAND", m.brand().getId(), rating, comment);
    }

    @GetMapping("/requests/{requestId}/messages")
    public List<Map<String, Object>> getMessages(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.getMessagesAndMarkRead(requestId, "BRAND", m.brand().getId());
    }

    @PostMapping("/requests/{requestId}/messages")
    public Map<String, Object> sendMessage(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String text = body != null && body.get("body") != null ? body.get("body").toString() : "";
        String name = m.brand().getBrandName() != null ? m.brand().getBrandName() : m.user().getFullName();
        return service.sendMessage(requestId, "BRAND", m.brand().getId(), name, m.user().getEmail(), text);
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> notifications(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listNotifications("BRAND", m.brand().getId());
    }

    @PostMapping("/notifications/read")
    public Map<String, Object> markNotificationsRead(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        service.markNotificationsRead("BRAND", m.brand().getId());
        return Map.of("ok", true);
    }
}
