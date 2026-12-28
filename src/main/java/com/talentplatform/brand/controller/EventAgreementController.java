package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.service.EventAgreementService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
public class EventAgreementController {

    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;
    private final EventAgreementService service;
    private final FileStorageService fileStorage;

    public EventAgreementController(WorkspaceAccessService accessService,
                                    SessionAuthService sessionAuthService,
                                    EventAgreementService service,
                                    FileStorageService fileStorage) {
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
        this.service = service;
        this.fileStorage = fileStorage;
    }

    // ==================== BRAND DASHBOARD (EW-EVT-XXXX) ====================

    @GetMapping("/api/v1/brand/{brandId}/event-agreements")
    public List<Map<String, Object>> listBrandEventAgreements(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        return service.listForBrand(m.brand());
    }

    @PostMapping("/api/v1/brand/{brandId}/event-agreements/{agreementCode}/countersign")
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

    @PostMapping("/api/v1/brand/{brandId}/event-agreements/{agreementCode}/review-proof")
    public Map<String, Object> reviewProof(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String action = body != null && body.get("action") != null ? String.valueOf(body.get("action")) : "";
        String feedback = body != null && body.get("feedback") != null ? String.valueOf(body.get("feedback")) : "";
        return service.reviewExecutionProof(m.brand(), agreementCode, action, feedback);
    }

    @PostMapping("/api/v1/brand/{brandId}/event-agreements/{agreementCode}/pay-razorpay")
    public Map<String, Object> payRazorpay(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String plan = body != null && body.get("plan") != null ? String.valueOf(body.get("plan")) : "FULL";
        String gstType = body != null && body.get("gstType") != null ? String.valueOf(body.get("gstType")) : "CGST_SGST";
        String ref = body != null && body.get("paymentRef") != null ? String.valueOf(body.get("paymentRef")) : "";
        return service.payWithRazorpay(m.brand(), agreementCode, plan, gstType, ref);
    }

    @PostMapping("/api/v1/brand/{brandId}/event-agreements/{agreementCode}/pay-offline")
    public Map<String, Object> payOffline(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        String mode = body != null && body.get("mode") != null ? String.valueOf(body.get("mode")) : "MUTUAL_CASH";
        String ref = body != null && body.get("paymentRef") != null ? String.valueOf(body.get("paymentRef")) : "";
        return service.recordOfflinePayment(m.brand(), agreementCode, mode, ref);
    }

    @PostMapping("/api/v1/brand/{brandId}/event-agreements/{agreementCode}/rate")
    public Map<String, Object> rate(
            @PathVariable("brandId") Long brandId,
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        int rating = body != null && body.get("rating") != null ? Integer.parseInt(String.valueOf(body.get("rating"))) : 5;
        String feedback = body != null && body.get("feedback") != null ? String.valueOf(body.get("feedback")) : "";
        return service.rateEventCompany(m.brand(), agreementCode, rating, feedback);
    }

    // ==================== EVENT MANAGEMENT DASHBOARD (EW-EVT-XXXX) ====================

    @GetMapping("/api/organizer/event-agreements")
    public List<Map<String, Object>> listOrganizerEventAgreements(HttpServletRequest req) {
        UserAccount org = sessionAuthService.requireUser(req, UserRole.EVENT_MANAGEMENT);
        return service.listForOrganizer(org);
    }

    @PostMapping("/api/organizer/event-agreements/{agreementCode}/sign")
    public Map<String, Object> organizerSign(
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        UserAccount org = sessionAuthService.requireUser(req, UserRole.EVENT_MANAGEMENT);
        String signer = body != null && body.get("signerName") != null ? String.valueOf(body.get("signerName")).trim() : org.getFullName();
        return service.signByEventCompany(org, agreementCode, signer);
    }

    @PostMapping("/api/organizer/event-agreements/{agreementCode}/upload-proof")
    public Map<String, Object> organizerUploadProofUrl(
            @PathVariable("agreementCode") String agreementCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        UserAccount org = sessionAuthService.requireUser(req, UserRole.EVENT_MANAGEMENT);
        String url = body != null && body.get("proofMediaUrl") != null ? String.valueOf(body.get("proofMediaUrl")) : "";
        String notes = body != null && body.get("proofNotes") != null ? String.valueOf(body.get("proofNotes")) : "";
        return service.uploadExecutionProof(org, agreementCode, url, notes);
    }

    @PostMapping(value = "/api/organizer/event-agreements/{agreementCode}/upload-proof-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> organizerUploadProofFile(
            @PathVariable("agreementCode") String agreementCode,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "proofNotes", required = false, defaultValue = "") String proofNotes,
            HttpServletRequest req
    ) {
        UserAccount org = sessionAuthService.requireUser(req, UserRole.EVENT_MANAGEMENT);
        String url = fileStorage.store(file, "evt-proofs");
        return service.uploadExecutionProof(org, agreementCode, url, proofNotes);
    }

    @PostMapping("/api/organizer/event-agreements/{agreementCode}/confirm-offline-payment")
    public Map<String, Object> organizerConfirmOfflinePayment(
            @PathVariable("agreementCode") String agreementCode,
            HttpServletRequest req
    ) {
        UserAccount org = sessionAuthService.requireUser(req, UserRole.EVENT_MANAGEMENT);
        return service.confirmOfflinePaymentReceived(org, agreementCode);
    }
}
