package com.talentplatform.brand.bph.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.bph.service.PromotionAgreementService;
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
public class PromotionAgreementController {

    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final PromotionAgreementService service;
    private final FileStorageService fileStorage;

    public PromotionAgreementController(WorkspaceAccessService accessService,
                                        SessionAuthService sessionAuthService,
                                        ProductionHouseVerificationService verificationService,
                                        PromotionAgreementService service,
                                        FileStorageService fileStorage) {
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.service = service;
        this.fileStorage = fileStorage;
    }

    private ProductionHouse requirePh(HttpServletRequest req) {
        UserAccount user = sessionAuthService.requireUser(req, UserRole.PRODUCTION_HOUSE);
        return verificationService.requireForUser(user);
    }

    // ==================== BRAND DASHBOARD (EW-PRM-XXXX) ====================

    @GetMapping("/api/v1/brand/{brandId}/promotion-agreements")
    public List<Map<String, Object>> listBrandAgreements(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listForBrand(m.brand());
    }

    @GetMapping("/api/v1/brand/{brandId}/promotion-agreements/production-houses")
    public List<Map<String, Object>> listProductionHouses(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "q", required = false, defaultValue = "") String q,
            HttpServletRequest req
    ) {
        accessService.requireAccess(req, brandId);
        return service.listProductionHousesDirectory(q);
    }

    @PostMapping("/api/v1/brand/{brandId}/promotion-agreements")
    public ResponseEntity<Map<String, Object>> createAgreement(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createAgreement(m.brand(), body));
    }

    @PostMapping("/api/v1/brand/{brandId}/promotion-agreements/{agreementCode}/countersign")
    public Map<String, Object> brandCountersign(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String signer = body != null && body.get("signerName") != null ? String.valueOf(body.get("signerName")).trim() : m.brand().getBrandName();
        return service.countersignByBrand(m.brand(), agreementCode, signer);
    }

    @PostMapping("/api/v1/brand/{brandId}/promotion-agreements/{agreementCode}/review-video")
    public Map<String, Object> reviewVideo(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String action = body != null && body.get("action") != null ? String.valueOf(body.get("action")) : "";
        String feedback = body != null && body.get("feedback") != null ? String.valueOf(body.get("feedback")) : "";
        boolean addToLibrary = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("addToPromoLibrary", false)));
        return service.reviewVideoDraft(m.brand(), agreementCode, action, feedback, addToLibrary);
    }

    @PostMapping("/api/v1/brand/{brandId}/promotion-agreements/{agreementCode}/advance")
    public Map<String, Object> recordAdvance(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        BigDecimal amt = null;
        if (body != null && body.get("amount") != null && !String.valueOf(body.get("amount")).isBlank()) {
            try { amt = new BigDecimal(String.valueOf(body.get("amount")).replace(",", "").trim()); } catch (Exception ignored) {}
        }
        String ref = body != null && body.get("paymentRef") != null ? String.valueOf(body.get("paymentRef")) : "";
        return service.recordAdvancePayment(m.brand(), agreementCode, amt, ref);
    }

    @PostMapping("/api/v1/brand/{brandId}/promotion-agreements/{agreementCode}/settle")
    public Map<String, Object> settle(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String mode = body != null && body.get("mode") != null ? String.valueOf(body.get("mode")) : "";
        String ref = body != null && body.get("paymentRef") != null ? String.valueOf(body.get("paymentRef")) : "";
        return service.settleAgreement(m.brand(), agreementCode, mode, ref);
    }

    @PostMapping("/api/v1/brand/{brandId}/promotion-agreements/{agreementCode}/rate")
    public Map<String, Object> rate(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        int rating = body != null && body.get("rating") != null ? Integer.parseInt(String.valueOf(body.get("rating"))) : 5;
        String feedback = body != null && body.get("feedback") != null ? String.valueOf(body.get("feedback")) : "";
        return service.rateProductionHouse(m.brand(), agreementCode, rating, feedback);
    }

    // ==================== PRODUCTION DASHBOARD (EW-PRM-XXXX) ====================

    @GetMapping("/api/production-house/promotion-agreements")
    public List<Map<String, Object>> listPhAgreements(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return service.listForProductionHouse(ph);
    }

    @PostMapping("/api/production-house/promotion-agreements/{agreementCode}/sign")
    public Map<String, Object> phSign(
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String signer = body != null && body.get("signerName") != null ? String.valueOf(body.get("signerName")).trim() : ph.getCompanyName();
        return service.signByProductionHouse(ph, agreementCode, signer);
    }

    @PostMapping("/api/production-house/promotion-agreements/{agreementCode}/upload-video")
    public Map<String, Object> phUploadVideoUrl(
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String url = body != null && body.get("videoUrl") != null ? String.valueOf(body.get("videoUrl")) : "";
        String notes = body != null && body.get("versionNotes") != null ? String.valueOf(body.get("versionNotes")) : "";
        boolean isFinal = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("isFinal", false)));
        return service.uploadVideoDraft(ph, agreementCode, url, notes, isFinal);
    }

    @PostMapping(value = "/api/production-house/promotion-agreements/{agreementCode}/upload-video-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> phUploadVideoFile(
            @PathVariable("agreementCode") String agreementCode,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "versionNotes", required = false, defaultValue = "") String versionNotes,
            @RequestParam(value = "isFinal", required = false, defaultValue = "false") boolean isFinal,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        String url = fileStorage.store(file, "prm-videos");
        return service.uploadVideoDraft(ph, agreementCode, url, versionNotes, isFinal);
    }
}
