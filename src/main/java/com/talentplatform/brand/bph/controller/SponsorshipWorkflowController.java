package com.talentplatform.brand.bph.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.bph.service.SponsorshipWorkflowService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class SponsorshipWorkflowController {

    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final SponsorshipWorkflowService service;
    private final FileStorageService fileStorage;

    public SponsorshipWorkflowController(
            WorkspaceAccessService accessService,
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService,
            SponsorshipWorkflowService service,
            FileStorageService fileStorage
    ) {
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.service = service;
        this.fileStorage = fileStorage;
    }

    // ==================== BRAND ENDPOINTS ====================

    @GetMapping("/api/v1/brand/{brandId}/sponsorship-opportunities")
    public List<Map<String, Object>> opportunities(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "format", required = false) String format,
            @RequestParam(value = "genre", required = false) String genre,
            @RequestParam(value = "language", required = false) String language,
            @RequestParam(value = "releaseWindow", required = false) String releaseWindow,
            @RequestParam(value = "maxBudget", required = false) BigDecimal maxBudget,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.listOpportunities(m.brand(), format, genre, language, releaseWindow, maxBudget);
    }

    @PostMapping("/api/v1/brand/{brandId}/sponsorship-requests")
    public ResponseEntity<Map<String, Object>> createRequest(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createSponsorshipRequest(m.brand(), body));
    }

    @GetMapping("/api/v1/brand/{brandId}/sponsorship-briefs")
    public List<Map<String, Object>> listBriefs(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandBriefs(m.brand().getId());
    }

    @PostMapping("/api/v1/brand/{brandId}/sponsorship-briefs")
    public ResponseEntity<Map<String, Object>> createBrief(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createBrief(m.brand(), body));
    }

    @GetMapping({"/api/v1/brand/{brandId}/sponsorship-briefs/{briefId}/pitches", "/api/v1/brand/{brandId}/briefs/{briefId}/pitches"})
    public List<Map<String, Object>> briefPitches(
            @PathVariable("brandId") Long brandId,
            @PathVariable("briefId") Long briefId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.listPitchesForBrief(m.brand().getId(), briefId);
    }

    @PatchMapping("/api/v1/brand/{brandId}/pitches/{pitchId}/accept")
    public Map<String, Object> acceptPitch(
            @PathVariable("brandId") Long brandId,
            @PathVariable("pitchId") Long pitchId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.acceptPitch(m.brand(), pitchId);
    }

    @PatchMapping("/api/v1/brand/{brandId}/pitches/{pitchId}/decline")
    public Map<String, Object> declinePitch(
            @PathVariable("brandId") Long brandId,
            @PathVariable("pitchId") Long pitchId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.declinePitch(m.brand().getId(), pitchId);
    }

    @GetMapping({"/api/v1/brand/{brandId}/sponsorship-deals", "/api/v1/brand/{brandId}/deals"})
    public List<Map<String, Object>> listDeals(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandDeals(m.brand().getId());
    }

    @PostMapping("/api/v1/brand/{brandId}/deals/{dealId}/sign")
    public Map<String, Object> signDeal(
            @PathVariable("brandId") Long brandId,
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String sigName = body != null && body.get("signatureName") != null ? body.get("signatureName").toString() : m.brand().getBrandName();
        String sigData = body != null && body.get("signatureData") != null ? body.get("signatureData").toString() : null;
        return service.signDeal(dealId, "BRAND", m.brand().getId(), sigName, sigData);
    }

    @PostMapping("/api/v1/brand/{brandId}/deals/{dealId}/payments/online")
    public Map<String, Object> payOnline(
            @PathVariable("brandId") Long brandId,
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.recordOnlinePayment(m.brand().getId(), dealId, body != null ? body : Map.of());
    }

    @PostMapping("/api/v1/brand/{brandId}/deals/{dealId}/payments/offline")
    public Map<String, Object> payOffline(
            @PathVariable("brandId") Long brandId,
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.submitOfflinePayment(m.brand().getId(), dealId, body);
    }

    @RequestMapping(value = "/api/v1/brand/{brandId}/deals/{dealId}/brand-assets", method = {RequestMethod.POST, RequestMethod.PATCH})
    public Map<String, Object> updateBrandAssets(
            @PathVariable("brandId") Long brandId,
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.updateBrandAssets(m.brand().getId(), dealId, body != null ? body : Map.of());
    }

    @PostMapping("/api/v1/brand/{brandId}/deals/{dealId}/deliverable/approve")
    public Map<String, Object> approveDeliverable(
            @PathVariable("brandId") Long brandId,
            @PathVariable("dealId") Long dealId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return service.approveDeliverable(m.brand().getId(), dealId);
    }

    @PostMapping("/api/v1/brand/{brandId}/deals/{dealId}/deliverable/revision")
    public Map<String, Object> requestRevision(
            @PathVariable("brandId") Long brandId,
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String fb = body != null && body.get("feedback") != null ? body.get("feedback").toString() : "";
        return service.requestRevision(m.brand().getId(), dealId, fb);
    }

    @GetMapping("/api/v1/brand/{brandId}/sponsorship-payments")
    public List<Map<String, Object>> listPayments(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandPayments(m.brand().getId());
    }

    @GetMapping({"/api/v1/brand/{brandId}/transactions", "/api/v1/brand/{brandId}/sponsorship-transactions"})
    public List<Map<String, Object>> listBrandTransactions(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listBrandTransactions(m.brand().getId());
    }

    @PostMapping(value = "/api/v1/brand/{brandId}/sponsorship-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadReceipt(
            @PathVariable("brandId") Long brandId,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest req
    ) {
        accessService.requireAccess(req, brandId);
        String url = fileStorage.store(file, "sponsorship");
        return Map.of("url", url != null ? url : "");
    }

    // ==================== PRODUCTION HOUSE SYNC ENDPOINTS ====================

    private ProductionHouse requirePh(HttpServletRequest req) {
        UserAccount user = sessionAuthService.requireUser(req, UserRole.PRODUCTION_HOUSE);
        return verificationService.requireForUser(user);
    }

    @GetMapping({"/api/production-house/sponsorship/briefs", "/api/v1/production/{productionId}/brand-briefs"})
    public List<Map<String, Object>> phOpenBriefs(
            @PathVariable(value = "productionId", required = false) Long productionId,
            HttpServletRequest req
    ) {
        requirePh(req);
        return service.listOpenBriefsForPh();
    }

    @PostMapping({"/api/production-house/sponsorship/briefs/{briefId}/pitches", "/api/v1/production/{productionId}/brand-briefs/{briefId}/pitch"})
    public ResponseEntity<Map<String, Object>> phSubmitPitch(
            @PathVariable(value = "productionId", required = false) Long productionId,
            @PathVariable("briefId") Long briefId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.submitPhPitch(ph, briefId, body));
    }

    @GetMapping({"/api/production-house/sponsorship/deals", "/api/v1/production/{productionId}/sponsorship-requests", "/api/v1/production/{productionId}/deals"})
    public List<Map<String, Object>> phDeals(
            @PathVariable(value = "productionId", required = false) Long productionId,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.listPhDeals(ph.getId());
    }

    @GetMapping({"/api/production-house/sponsorship/deals/{dealId}/agreement", "/api/v1/production/{productionId}/deals/{dealId}/agreement"})
    public Map<String, Object> phDealAgreement(
            @PathVariable(value = "productionId", required = false) Long productionId,
            @PathVariable("dealId") Long dealId,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.listPhDeals(ph.getId()).stream()
                .filter(d -> String.valueOf(d.get("id")).equals(String.valueOf(dealId)))
                .findFirst()
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
    }

    @PostMapping("/api/production-house/sponsorship/deals/{dealId}/{action}")
    public Map<String, Object> phRespondDeal(
            @PathVariable("dealId") Long dealId,
            @PathVariable("action") String action,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.phRespondDeal(ph, dealId, action);
    }

    @PostMapping({"/api/production-house/sponsorship/deals/{dealId}/sign", "/api/v1/production/{productionId}/deals/{dealId}/sign"})
    public Map<String, Object> phSignDeal(
            @PathVariable(value = "productionId", required = false) Long productionId,
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String sigName = body != null && body.get("signatureName") != null ? body.get("signatureName").toString() : ph.getCompanyName();
        String sigData = body != null && body.get("signatureData") != null ? body.get("signatureData").toString() : null;
        return service.signDeal(dealId, "PRODUCTION_HOUSE", ph.getId(), sigName, sigData);
    }

    @RequestMapping(
            value = {"/api/production-house/sponsorship/deals/{dealId}/payments/{paymentId}/confirm", "/api/v1/production/{productionId}/deals/{dealId}/payments/{paymentId}/confirm", "/api/v1/deals/{dealId}/payments/{paymentId}/confirm"},
            method = {RequestMethod.POST, RequestMethod.PATCH}
    )
    public Map<String, Object> phConfirmPayment(
            @PathVariable(value = "productionId", required = false) Long productionId,
            @PathVariable("dealId") Long dealId,
            @PathVariable("paymentId") Long paymentId,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.phConfirmOfflinePayment(ph, dealId, paymentId);
    }

    @RequestMapping(
            value = {"/api/production-house/sponsorship/deals/{dealId}/payments/{paymentId}/dispute", "/api/v1/deals/{dealId}/payments/{paymentId}/dispute"},
            method = {RequestMethod.POST, RequestMethod.PATCH}
    )
    public Map<String, Object> phDisputePayment(
            @PathVariable("dealId") Long dealId,
            @PathVariable("paymentId") Long paymentId,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.phDisputeOfflinePayment(ph, dealId, paymentId);
    }

    @GetMapping({"/api/v1/production/{productionId}/transactions", "/api/v1/production/{productionId}/sponsorship-transactions"})
    public List<Map<String, Object>> listPhTransactions(
            @PathVariable("productionId") Long productionId,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.listPhTransactions(ph.getId());
    }

    @PostMapping({"/api/production-house/sponsorship/deals/{dealId}/deliverable/submit", "/api/v1/production/{productionId}/deals/{dealId}/deliverables"})
    public Map<String, Object> phSubmitDeliverable(
            @PathVariable(value = "productionId", required = false) Long productionId,
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.phSubmitDeliverable(ph, dealId, body);
    }

    // ==================== UNIFIED /api/v1/deals/{dealId}/... ENDPOINTS ====================

    @PostMapping("/api/v1/deals/{dealId}/sign")
    public Map<String, Object> unifiedSignDeal(
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        String role = req.getHeader("X-EW-Portal-Role");
        String sigName = body != null && body.get("signatureName") != null ? body.get("signatureName").toString() : null;
        String sigData = body != null && body.get("signatureData") != null ? body.get("signatureData").toString() : null;
        if ("PRODUCTION_HOUSE".equalsIgnoreCase(role)) {
            ProductionHouse ph = requirePh(req);
            return service.signDeal(dealId, "PRODUCTION_HOUSE", ph.getId(), sigName != null ? sigName : ph.getCompanyName(), sigData);
        }
        Long brandId = body != null && body.get("brandId") != null ? Long.parseLong(body.get("brandId").toString()) : service.getDealBrandId(dealId);
        var m = accessService.requireAccess(req, brandId);
        return service.signDeal(dealId, "BRAND", m.brand().getId(), sigName != null ? sigName : m.brand().getBrandName(), sigData);
    }

    @PostMapping("/api/v1/deals/{dealId}/payments/online")
    public Map<String, Object> unifiedPayOnline(
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        Long brandId = body != null && body.get("brandId") != null ? Long.parseLong(body.get("brandId").toString()) : service.getDealBrandId(dealId);
        var m = accessService.requireAccess(req, brandId);
        return service.recordOnlinePayment(m.brand().getId(), dealId, body != null ? body : Map.of());
    }

    @PostMapping("/api/v1/deals/{dealId}/payments/offline")
    public Map<String, Object> unifiedPayOffline(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        Long brandId = body.get("brandId") != null ? Long.parseLong(body.get("brandId").toString()) : service.getDealBrandId(dealId);
        var m = accessService.requireAccess(req, brandId);
        return service.submitOfflinePayment(m.brand().getId(), dealId, body);
    }

    @PatchMapping("/api/v1/deals/{dealId}/payments/confirm")
    public Map<String, Object> unifiedConfirmPayment(
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        Long paymentId = body != null && body.get("paymentId") != null ? Long.parseLong(body.get("paymentId").toString()) : null;
        if (paymentId == null) {
            return service.phConfirmLatestOfflinePayment(ph, dealId);
        }
        return service.phConfirmOfflinePayment(ph, dealId, paymentId);
    }

    @PostMapping("/api/v1/deals/{dealId}/deliverables")
    public Map<String, Object> unifiedSubmitDeliverable(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        return service.phSubmitDeliverable(ph, dealId, body);
    }

    @PatchMapping("/api/v1/deals/{dealId}/deliverables/approve")
    public Map<String, Object> unifiedApproveDeliverable(
            @PathVariable("dealId") Long dealId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        Long brandId = body != null && body.get("brandId") != null ? Long.parseLong(body.get("brandId").toString()) : service.getDealBrandId(dealId);
        var m = accessService.requireAccess(req, brandId);
        return service.approveDeliverable(m.brand().getId(), dealId);
    }
}
