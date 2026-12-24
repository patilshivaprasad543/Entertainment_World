package com.talentplatform.brand.onsite.controller;

import com.talentplatform.brand.onsite.service.OnsiteProjectService;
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
@RequestMapping("/api/v1/brand/{brandId}/onsite")
public class OnsiteBrandController {

    private final WorkspaceAccessService accessService;
    private final OnsiteProjectService service;
    private final FileStorageService fileStorage;

    public OnsiteBrandController(WorkspaceAccessService accessService, OnsiteProjectService service, FileStorageService fileStorage) {
        this.accessService = accessService;
        this.service = service;
        this.fileStorage = fileStorage;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(@PathVariable("brandId") Long brandId, @RequestParam("file") MultipartFile file, HttpServletRequest req) {
        accessService.requireAccess(req, brandId);
        String url = fileStorage.store(file, "onsite");
        return Map.of("url", url != null ? url : "");
    }

    @GetMapping("/projects")
    public List<Map<String, Object>> listProjects(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "includeArchived", required = false, defaultValue = "false") boolean includeArchived,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandProjects(m.brand().getId(), includeArchived);
    }

    @PostMapping("/projects")
    public ResponseEntity<Map<String, Object>> createProject(@PathVariable("brandId") Long brandId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createProject(m.brand(), body));
    }

    @PutMapping("/projects/{projectId}")
    public Map<String, Object> updateProject(@PathVariable("brandId") Long brandId, @PathVariable("projectId") Long projectId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.updateProject(m.brand(), projectId, body);
    }

    @PostMapping("/projects/{projectId}/duplicate")
    public ResponseEntity<Map<String, Object>> duplicateProject(@PathVariable("brandId") Long brandId, @PathVariable("projectId") Long projectId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.duplicateProject(m.brand(), projectId));
    }

    @PostMapping("/projects/{projectId}/archive")
    public Map<String, Object> archiveProject(@PathVariable("brandId") Long brandId, @PathVariable("projectId") Long projectId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.archiveProject(m.brand(), projectId);
    }

    @PostMapping("/projects/{projectId}/reschedule")
    public Map<String, Object> reschedule(
            @PathVariable("brandId") Long brandId,
            @PathVariable("projectId") Long projectId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        LocalDate newDate = body.get("shootDate") != null && !body.get("shootDate").toString().isBlank() ? LocalDate.parse(body.get("shootDate").toString()) : null;
        String slot = body.get("timeSlot") != null ? body.get("timeSlot").toString() : "";
        return service.rescheduleProject(m.brand(), projectId, newDate, slot);
    }

    @GetMapping("/influencers")
    public List<Map<String, Object>> searchInfluencers(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "categories", required = false) String categories,
            @RequestParam(value = "genders", required = false) String genders,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "followerMin", required = false) Long followerMin,
            @RequestParam(value = "followerMax", required = false) Long followerMax,
            @RequestParam(value = "minEngagement", required = false) BigDecimal minEngagement,
            @RequestParam(value = "language", required = false) String language,
            @RequestParam(value = "verifiedOnly", required = false, defaultValue = "false") boolean verifiedOnly,
            @RequestParam(value = "priceMax", required = false) BigDecimal priceMax,
            @RequestParam(value = "minRating", required = false) Double minRating,
            @RequestParam(value = "sortBy", required = false, defaultValue = "FOLLOWERS") String sortBy,
            HttpServletRequest req
    ) {
        accessService.requireAccess(req, brandId);
        return service.searchInfluencers(projectId, q, categories, genders, city, followerMin, followerMax, minEngagement, language, verifiedOnly, priceMax, minRating, sortBy);
    }

    @PostMapping("/projects/{projectId}/invite-bulk")
    public Map<String, Object> bulkInvite(@PathVariable("brandId") Long brandId, @PathVariable("projectId") Long projectId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.bulkInvite(m.brand(), projectId, body);
    }

    @GetMapping("/invitations")
    public List<Map<String, Object>> listInvitations(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "projectId", required = false) Long projectId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandInvitations(m.brand().getId(), projectId);
    }

    @PostMapping("/invitations/{invitationId}/{action}")
    public Map<String, Object> updateInvitation(@PathVariable("brandId") Long brandId, @PathVariable("invitationId") Long invitationId, @PathVariable("action") String action, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.updateInvitationStatusByBrand(m.brand(), invitationId, action);
    }

    @GetMapping("/agreements")
    public List<Map<String, Object>> listAgreements(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandAgreements(m.brand().getId());
    }

    @PostMapping("/agreements/{agreementId}/accept")
    public Map<String, Object> acceptAgreement(@PathVariable("brandId") Long brandId, @PathVariable("agreementId") Long agreementId, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        String sigName = body != null && body.get("signatureName") != null ? body.get("signatureName").toString() : m.brand().getBrandName();
        String sigData = body != null && body.get("signatureData") != null ? body.get("signatureData").toString() : null;
        return service.acceptAgreement(agreementId, "BRAND", m.brand().getId(), m.user().getEmail(), sigName, sigData);
    }

    @GetMapping("/submissions")
    public List<Map<String, Object>> listSubmissions(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandSubmissions(m.brand().getId());
    }

    @PostMapping("/submissions/{submissionId}/{action}")
    public Map<String, Object> reviewSubmission(
            @PathVariable("brandId") Long brandId,
            @PathVariable("submissionId") Long submissionId,
            @PathVariable("action") String action,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String feedback = body != null && body.get("feedback") != null ? body.get("feedback").toString() : "";
        boolean rights = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("usageRightsConfirmed", true)));
        return service.reviewSubmission(m.brand(), submissionId, action, feedback, rights);
    }

    @GetMapping("/payments")
    public List<Map<String, Object>> listPayments(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandPayments(m.brand().getId());
    }

    @PostMapping("/payments/{paymentId}/mark-paid")
    public Map<String, Object> markPaid(@PathVariable("brandId") Long brandId, @PathVariable("paymentId") Long paymentId, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        String ref = body != null && body.get("paymentRef") != null ? body.get("paymentRef").toString() : "";
        return service.markPaymentPaid(m.brand(), paymentId, ref);
    }

    @GetMapping("/projects/{projectId}/messages")
    public List<Map<String, Object>> messages(@PathVariable("brandId") Long brandId, @PathVariable("projectId") Long projectId, HttpServletRequest req) {
        accessService.requireAccess(req, brandId);
        return service.listMessages(projectId);
    }

    @PostMapping("/projects/{projectId}/messages")
    public Map<String, Object> sendMessage(@PathVariable("brandId") Long brandId, @PathVariable("projectId") Long projectId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        Long rec = body.get("recipientTalentId") != null && !body.get("recipientTalentId").toString().isBlank() ? Long.parseLong(body.get("recipientTalentId").toString()) : null;
        boolean ann = Boolean.parseBoolean(String.valueOf(body.getOrDefault("announcement", false)));
        return service.addMessage(projectId, rec, "BRAND", m.brand().getBrandName(), String.valueOf(body.getOrDefault("body", "")), ann);
    }

    @PostMapping("/projects/{projectId}/review")
    public Map<String, Object> review(@PathVariable("brandId") Long brandId, @PathVariable("projectId") Long projectId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        Long invId = body.get("invitationId") != null ? Long.parseLong(body.get("invitationId").toString()) : null;
        Long talentId = body.get("talentId") != null ? Long.parseLong(body.get("talentId").toString()) : 0L;
        Integer rating = body.get("rating") != null ? Integer.parseInt(body.get("rating").toString()) : 5;
        String comment = body.get("comment") != null ? body.get("comment").toString() : "";
        return service.addReview(projectId, invId, "BRAND", m.brand().getId(), "INFLUENCER", talentId, rating, comment);
    }

    @GetMapping("/analytics")
    public Map<String, Object> analytics(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.getBrandAnalytics(m.brand().getId());
    }
}
