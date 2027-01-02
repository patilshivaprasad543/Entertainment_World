package com.example.demo.mainph.controller;

import com.example.demo.mainph.entity.*;
import com.example.demo.mainph.service.MainPhInvestorWorkflowService;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for the full Main Production House Investor lifecycle.
 * Strictly enforced:
 * - /api/admin/main-ph/deals/** -> ADMIN only (403 for all others via RoleAccessBoundaryFilter + SessionAuthService)
 * - /api/investor/main-ph/**    -> INVESTOR only (strictly connected to Main PH, KYC-checked on creation)
 */
@RestController
public class MainPhInvestorController {

    private final SessionAuthService sessionAuthService;
    private final MainPhInvestorWorkflowService workflowService;

    public MainPhInvestorController(SessionAuthService sessionAuthService, MainPhInvestorWorkflowService workflowService) {
        this.sessionAuthService = sessionAuthService;
        this.workflowService = workflowService;
    }

    // ==================== INVESTOR SIDE ====================

    @GetMapping("/api/investor/main-ph/movies")
    public List<Map<String, Object>> listOpenMovies(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.listOpenMainPhMovies();
    }

    @PostMapping("/api/investor/main-ph/deals/posted-movie")
    public ResponseEntity<Map<String, Object>> startPostedMovieDeal(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        Long projectId = Long.parseLong(String.valueOf(body.get("projectId")));
        BigDecimal amount = new BigDecimal(String.valueOf(body.get("amount")));
        String msg = body.get("message") != null ? String.valueOf(body.get("message")) : "";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.createPostedMovieRequest(inv, projectId, amount, msg));
    }

    @PostMapping("/api/investor/main-ph/deals/requirement")
    public ResponseEntity<Map<String, Object>> startRequirementDeal(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.createRequirementRequest(inv, body));
    }

    @GetMapping("/api/investor/main-ph/deals")
    public List<Map<String, Object>> listMyDeals(HttpServletRequest request) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.listDealsForInvestor(inv);
    }

    @GetMapping("/api/investor/main-ph/deals/{dealId}")
    public Map<String, Object> getInvestorDealDetail(@PathVariable Long dealId, HttpServletRequest request) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.getDealDetail(inv, dealId);
    }

    @PostMapping("/api/investor/main-ph/deals/{dealId}/offers/{offerId}/respond")
    public Map<String, Object> respondOffer(
            @PathVariable Long dealId,
            @PathVariable Long offerId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.respondToPrivateOffer(inv, dealId, offerId, body.get("action"), body.get("note"));
    }

    @PostMapping("/api/investor/main-ph/deals/{dealId}/agreements/{ver}/approve")
    public MainPhAgreementVersion investorApproveAgreement(
            @PathVariable Long dealId,
            @PathVariable int ver,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.approveAgreementVersion(inv, dealId, ver);
    }

    @PostMapping("/api/investor/main-ph/deals/{dealId}/agreements/{ver}/sign")
    public Map<String, Object> investorSignAgreement(
            @PathVariable Long dealId,
            @PathVariable int ver,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.signAgreementVersion(inv, dealId, ver);
    }

    @PostMapping(value = "/api/investor/main-ph/deals/{dealId}/payments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadPaymentProof(
            @PathVariable Long dealId,
            @RequestParam("amount") BigDecimal amount,
            @RequestParam("bankReferenceUtr") String utr,
            @RequestParam(value = "proofFile", required = false) MultipartFile proofFile,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.submitBankPayment(inv, dealId, amount, utr, proofFile);
    }

    @PostMapping("/api/investor/main-ph/deals/{dealId}/payouts/{payoutId}/confirm")
    public Map<String, Object> confirmPayout(
            @PathVariable Long dealId,
            @PathVariable Long payoutId,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.confirmPayout(inv, dealId, payoutId);
    }

    @PostMapping("/api/investor/main-ph/deals/{dealId}/messages")
    public MainPhDealMessage investorPostMessage(
            @PathVariable Long dealId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.postMessage(inv, dealId, body.get("messageText"));
    }

    @PostMapping(value = "/api/investor/main-ph/deals/{dealId}/messages/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MainPhDealMessage investorPostMessageWithFile(
            @PathVariable Long dealId,
            @RequestParam(value = "messageText", required = false) String messageText,
            @RequestParam(value = "file", required = false) MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount inv = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return workflowService.postMessageWithAttachment(inv, dealId, messageText, file);
    }

    // ==================== ADMIN (MAIN PH) SIDE ====================

    @PostMapping("/api/admin/main-ph/movies/{projectId}/open-investment")
    public Map<String, Object> toggleOpenForInvestment(
            @PathVariable Long projectId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        boolean open = Boolean.TRUE.equals(body.get("open")) || "true".equalsIgnoreCase(String.valueOf(body.get("open")));
        BigDecimal goal = body.get("fundingGoal") != null ? new BigDecimal(String.valueOf(body.get("fundingGoal"))) : null;
        return workflowService.toggleMovieOpenForInvestment(admin, projectId, open, goal);
    }

    @GetMapping("/api/admin/main-ph/deals")
    public List<Map<String, Object>> listAdminDeals(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.listDealsForAdmin();
    }

    @GetMapping("/api/admin/main-ph/deals/{dealId}")
    public Map<String, Object> getAdminDealDetail(@PathVariable Long dealId, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.getDealDetail(admin, dealId);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/approve")
    public Map<String, Object> adminApproveDeal(
            @PathVariable Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        BigDecimal amt = body.get("approvedAmount") != null ? new BigDecimal(String.valueOf(body.get("approvedAmount"))) : null;
        BigDecimal pool = body.get("investorPoolPercent") != null ? new BigDecimal(String.valueOf(body.get("investorPoolPercent"))) : null;
        String note = body.get("note") != null ? String.valueOf(body.get("note")) : "";
        return workflowService.adminApprove(admin, dealId, amt, pool, note);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/offers")
    public Map<String, Object> adminSendPrivateOffer(
            @PathVariable Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        Long projectId = Long.parseLong(String.valueOf(body.get("projectId")));
        BigDecimal amt = body.get("offeredAmount") != null ? new BigDecimal(String.valueOf(body.get("offeredAmount"))) : null;
        BigDecimal pool = body.get("investorPoolPercent") != null ? new BigDecimal(String.valueOf(body.get("investorPoolPercent"))) : null;
        String notes = body.get("offerNotes") != null ? String.valueOf(body.get("offerNotes")) : "";
        return workflowService.sendPrivateOffer(admin, dealId, projectId, amt, pool, notes);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/status")
    public Map<String, Object> adminAdvanceStatus(
            @PathVariable Long dealId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        MainPhDealStatus target = MainPhDealStatus.valueOf(body.get("status").trim().toUpperCase());
        return workflowService.advanceStatus(admin, dealId, target, body.get("note"));
    }

    @GetMapping("/api/admin/main-ph/agreement-template")
    public MainPhAgreementTemplate getTemplate(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.getActiveTemplate();
    }

    @PutMapping("/api/admin/main-ph/agreement-template")
    public MainPhAgreementTemplate updateTemplate(@RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.updateTemplate(admin, body.get("title"), body.get("templateBody"));
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/agreements")
    public MainPhAgreementVersion createAgreementVersion(
            @PathVariable Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.createAgreementVersion(admin, dealId, body);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/agreements/{ver}/approve")
    public MainPhAgreementVersion adminApproveAgreement(
            @PathVariable Long dealId,
            @PathVariable int ver,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.approveAgreementVersion(admin, dealId, ver);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/agreements/{ver}/sign")
    public Map<String, Object> adminSignAgreement(
            @PathVariable Long dealId,
            @PathVariable int ver,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.signAgreementVersion(admin, dealId, ver);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/payments/{paymentId}/verify")
    public Map<String, Object> verifyPayment(
            @PathVariable Long dealId,
            @PathVariable Long paymentId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        boolean verified = Boolean.TRUE.equals(body.get("verified")) || "true".equalsIgnoreCase(String.valueOf(body.get("verified")));
        String note = body.get("note") != null ? String.valueOf(body.get("note")) : "";
        return workflowService.verifyBankPayment(admin, dealId, paymentId, verified, note);
    }

    @GetMapping("/api/main-ph/deals/{dealId}/payments/{paymentId}/proof")
    public ResponseEntity<Resource> downloadPaymentProof(
            @PathVariable Long dealId,
            @PathVariable Long paymentId,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ADMIN, UserRole.INVESTOR);
        Resource res = workflowService.downloadPaymentProof(actor, dealId, paymentId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payment-proof-" + paymentId + "\"")
                .body(res);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/ledger")
    public MainPhLedgerEntry addLedger(
            @PathVariable Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.addLedgerEntry(
                admin,
                dealId,
                String.valueOf(body.get("entryType")),
                String.valueOf(body.get("category")),
                new BigDecimal(String.valueOf(body.get("amount"))),
                body.get("description") != null ? String.valueOf(body.get("description")) : ""
        );
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/payouts")
    public Map<String, Object> recordPayout(
            @PathVariable Long dealId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.recordPayout(admin, dealId, body.get("bankReferenceUtr"), body.get("notes"));
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/messages")
    public MainPhDealMessage adminPostMessage(
            @PathVariable Long dealId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.postMessage(admin, dealId, body.get("messageText"));
    }

    @PostMapping(value = "/api/admin/main-ph/deals/{dealId}/messages/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MainPhDealMessage adminPostMessageWithFile(
            @PathVariable Long dealId,
            @RequestParam(value = "messageText", required = false) String messageText,
            @RequestParam(value = "file", required = false) MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return workflowService.postMessageWithAttachment(admin, dealId, messageText, file);
    }

    @PostMapping("/api/admin/main-ph/deals/{dealId}/decline")
    public Map<String, Object> adminDeclineDeal(
            @PathVariable Long dealId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String note = body != null ? body.get("note") : "";
        return workflowService.adminDecline(admin, dealId, note);
    }

    @GetMapping("/api/main-ph/deals/{dealId}/messages/{messageId}/attachment")
    public ResponseEntity<Resource> downloadChatAttachment(
            @PathVariable Long dealId,
            @PathVariable Long messageId,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ADMIN, UserRole.INVESTOR);
        MainPhDealMessage msg = workflowService.getAuthorizedMessage(actor, dealId, messageId);
        Resource res = workflowService.downloadMessageAttachment(actor, dealId, messageId);
        String fileName = msg.getAttachmentName() != null ? msg.getAttachmentName() : "attachment";
        String ct = msg.getAttachmentContentType() != null && !msg.getAttachmentContentType().isBlank()
                ? msg.getAttachmentContentType()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, ct)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .body(res);
    }
}
