package com.talentplatform.brand.bph.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.bph.service.BphPromotionService;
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
@RequestMapping("/api/production-house/bph")
public class BphProductionHouseController {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final BphPromotionService service;
    private final FileStorageService fileStorage;

    public BphProductionHouseController(SessionAuthService sessionAuthService,
                                        ProductionHouseVerificationService verificationService,
                                        BphPromotionService service,
                                        FileStorageService fileStorage) {
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.service = service;
        this.fileStorage = fileStorage;
    }

    private ProductionHouse requirePh(HttpServletRequest req) {
        UserAccount user = sessionAuthService.requireUser(req, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return verificationService.requireForUser(user);
    }

    @GetMapping("/summary")
    public Map<String, Object> summary(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.getPhSummary(ph.getId());
    }

    @GetMapping("/brands")
    public List<Map<String, Object>> listBrands(
            @RequestParam(value = "q", required = false, defaultValue = "") String q,
            HttpServletRequest req
    ) {
        requirePh(req);
        return service.listBrands(q);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadFile(@RequestParam("file") MultipartFile file, HttpServletRequest req) {
        requirePh(req);
        String url = fileStorage.store(file, "bph");
        return Map.of("url", url != null ? url : "");
    }

    // ---- Find Requests & Invitations ----

    @GetMapping("/requests")
    public List<Map<String, Object>> findRequests(
            @RequestParam(value = "platform", required = false) String platform,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "budgetMin", required = false) BigDecimal budgetMin,
            @RequestParam(value = "budgetMax", required = false) BigDecimal budgetMax,
            @RequestParam(value = "deadlineBefore", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadlineBefore,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.listMarketplaceRequests(ph.getId(), platform, city, budgetMin, budgetMax, deadlineBefore);
    }

    @GetMapping("/requests/{requestId}")
    public Map<String, Object> getRequestDetail(@PathVariable("requestId") Long requestId, HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.getRequestDetail(requestId, "PRODUCTION_HOUSE", ph.getId());
    }

    @GetMapping("/invitations")
    public List<Map<String, Object>> listInvitations(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listPhInvitations(ph.getId());
    }

    // ---- Pitches ----

    @GetMapping("/pitches")
    public List<Map<String, Object>> listPitches(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listPhPitches(ph.getId());
    }

    @PostMapping("/pitches")
    public ResponseEntity<Map<String, Object>> submitPitch(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.submitPitch(ph, body));
    }

    // ---- Proposals ----

    @GetMapping("/proposals")
    public List<Map<String, Object>> listProposals(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listPhProposals(ph.getId());
    }

    @PostMapping("/requests/{requestId}/proposals")
    public ResponseEntity<Map<String, Object>> submitProposal(
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.submitProposal(ph, requestId, body));
    }

    // ---- Active Work & Execution ----

    @GetMapping("/active-work")
    public List<Map<String, Object>> activeWork(
            @RequestParam(value = "status", required = false) String status,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.listPhActiveWork(ph.getId(), status);
    }

    @PostMapping("/requests/{requestId}/start-production")
    public Map<String, Object> startProduction(@PathVariable("requestId") Long requestId, HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.startProduction(ph, requestId);
    }

    // ---- Agreements ----

    @GetMapping("/agreements")
    public List<Map<String, Object>> listAgreements(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listPhAgreements(ph.getId());
    }

    @PostMapping("/requests/{requestId}/agreement/accept")
    public Map<String, Object> acceptAgreement(
            @PathVariable("requestId") Long requestId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String sigName = body != null && body.get("signatureName") != null ? body.get("signatureName").toString() : null;
        String sigData = body != null && body.get("signatureData") != null ? body.get("signatureData").toString() : null;
        return service.acceptAgreement(requestId, "PRODUCTION_HOUSE", ph.getId(), ph.getCompanyName(), sigName, sigData);
    }

    // ---- Deliverables & Payments ----

    @PostMapping("/milestones/{milestoneId}/upload")
    public Map<String, Object> uploadDraft(
            @PathVariable("milestoneId") Long milestoneId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String url = body != null && body.get("fileUrl") != null ? body.get("fileUrl").toString() : "";
        String notes = body != null && body.get("notes") != null ? body.get("notes").toString() : "";
        boolean isFinal = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("isFinal", false)));
        return service.uploadMilestoneDraft(ph, milestoneId, url, notes, isFinal);
    }

    @GetMapping("/payments")
    public List<Map<String, Object>> listPayments(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listPhPayments(ph.getId());
    }

    @GetMapping("/portfolio")
    public List<Map<String, Object>> listPortfolio(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listPhPortfolio(ph.getId());
    }

    // ---- Status / Review / Chat / Notifications ----

    @PostMapping("/requests/{requestId}/status/{action}")
    public Map<String, Object> updateStatus(
            @PathVariable("requestId") Long requestId,
            @PathVariable("action") String action,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String reason = body != null && body.get("reason") != null ? body.get("reason").toString() : "";
        return service.updateSpecialStatus(requestId, "PRODUCTION_HOUSE", ph.getId(), action, reason);
    }

    @PostMapping("/requests/{requestId}/review")
    public Map<String, Object> review(
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        Integer rating = body.get("rating") != null ? Integer.parseInt(body.get("rating").toString()) : 5;
        String comment = body.get("comment") != null ? body.get("comment").toString() : "";
        return service.submitReview(requestId, "PRODUCTION_HOUSE", ph.getId(), rating, comment);
    }

    @GetMapping("/requests/{requestId}/messages")
    public List<Map<String, Object>> getMessages(@PathVariable("requestId") Long requestId, HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.getMessagesAndMarkRead(requestId, "PRODUCTION_HOUSE", ph.getId());
    }

    @PostMapping("/requests/{requestId}/messages")
    public Map<String, Object> sendMessage(
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String text = body != null && body.get("body") != null ? body.get("body").toString() : "";
        return service.sendMessage(requestId, "PRODUCTION_HOUSE", ph.getId(), ph.getCompanyName(), ph.getOfficialEmail(), text);
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> notifications(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listNotifications("PRODUCTION_HOUSE", ph.getId());
    }

    @PostMapping("/notifications/read")
    public Map<String, Object> markNotificationsRead(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        service.markNotificationsRead("PRODUCTION_HOUSE", ph.getId());
        return Map.of("ok", true);
    }
}
