package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CastingPortalBridgeService;
import com.example.demo.service.FundraisingComplianceService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for Section 42 private placement compliance, Super Admin KYC & Pitch Profile
 * moderation, Deal Room audit trails, Q&A + meeting scheduling, strict bank-matched escrow
 * transfers, PAS-3 allotment proofs, Cap Table, and Share Allotment Certificates.
 */
@RestController
public class FundraisingComplianceController {

    private final FundraisingComplianceService complianceService;
    private final SessionAuthService sessionAuthService;
    private final CastingPortalBridgeService castingPortalBridgeService;
    private final SessionAuthHelper authHelper;
    private final FileStorageService fileStorageService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.InvestorWorkspaceService investorWorkspaceService;

    public FundraisingComplianceController(
            FundraisingComplianceService complianceService,
            SessionAuthService sessionAuthService,
            CastingPortalBridgeService castingPortalBridgeService,
            SessionAuthHelper authHelper,
            FileStorageService fileStorageService
    ) {
        this.complianceService = complianceService;
        this.sessionAuthService = sessionAuthService;
        this.castingPortalBridgeService = castingPortalBridgeService;
        this.authHelper = authHelper;
        this.fileStorageService = fileStorageService;
    }

    // ==================== SUPER ADMIN COMPLIANCE & KYC QUEUE ====================

    @GetMapping("/api/admin/compliance/queue")
    public Map<String, Object> getAdminComplianceQueue(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return complianceService.getAdminComplianceQueue();
    }

    @PostMapping("/api/admin/compliance/investor-kyc/{investorProfileId}/approve")
    public Map<String, Object> approveInvestorKyc(
            @PathVariable Long investorProfileId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String remarks = body != null ? body.get("remarks") : "";
        return complianceService.reviewInvestorKyc(investorProfileId, true, remarks, admin.getEmail());
    }

    @PostMapping("/api/admin/compliance/investor-kyc/{investorProfileId}/reject")
    public Map<String, Object> rejectInvestorKyc(
            @PathVariable Long investorProfileId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String remarks = body != null ? body.get("remarks") : "";
        return complianceService.reviewInvestorKyc(investorProfileId, false, remarks, admin.getEmail());
    }

    @PostMapping("/api/admin/compliance/pitch-profiles/{pitchProfileId}/approve")
    public Map<String, Object> approvePitchProfile(
            @PathVariable Long pitchProfileId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String remarks = body != null ? body.get("remarks") : "";
        return complianceService.reviewPitchProfile(pitchProfileId, true, remarks, admin.getEmail());
    }

    @PostMapping("/api/admin/compliance/pitch-profiles/{pitchProfileId}/reject")
    public Map<String, Object> rejectPitchProfile(
            @PathVariable Long pitchProfileId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String remarks = body != null ? body.get("remarks") : "";
        return complianceService.reviewPitchProfile(pitchProfileId, false, remarks, admin.getEmail());
    }

    // ==================== CASTING COMPANY COMPLIANCE, DEAL ROOM & ALLOTMENT ====================

    @PostMapping(value = "/api/dashboard/investments/compliance-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadCompanyComplianceFile(
            HttpServletRequest request,
            HttpSession session,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "docType", defaultValue = "compliance") String docType
    ) {
        requireCastingCompany(request, session);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please attach a file.");
        }
        String url = fileStorageService.store(file, "fundraising-compliance");
        return Map.of("url", url, "docType", docType, "fileName", file.getOriginalFilename() == null ? "document" : file.getOriginalFilename());
    }

    @GetMapping("/api/dashboard/investments/pitch-profile")
    public Map<String, Object> getCompanyPitchProfile(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return complianceService.getCompanyPitchProfileSummary(company);
    }

    @PostMapping("/api/dashboard/investments/pitch-profile")
    public Map<String, Object> submitCompanyPitchProfile(
            HttpServletRequest request,
            HttpSession session,
            @RequestBody Map<String, Object> body
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return complianceService.submitCompanyPitchProfile(company, body);
    }

    @PostMapping("/api/dashboard/investments/deals/{dealOrReqId}/unlock-deal-room")
    public Map<String, Object> unlockDealRoomAndIssueOffer(
            HttpServletRequest request,
            HttpSession session,
            @PathVariable Long dealOrReqId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return complianceService.unlockDealRoomAndIssueOffer(company, dealOrReqId, body != null ? body : Map.of());
    }

    @GetMapping("/api/dashboard/investments/deals/{dealOrReqId}/audit-logs")
    public List<Map<String, Object>> listCompanyAuditLogs(
            HttpServletRequest request,
            HttpSession session,
            @PathVariable Long dealOrReqId
    ) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return complianceService.listAuditLogsForCompany(company, dealOrReqId);
    }

    @GetMapping("/api/dashboard/investments/deals/{dealOrReqId}/qa")
    public List<Map<String, Object>> listCompanyQaMessages(
            HttpServletRequest request,
            HttpSession session,
            @PathVariable Long dealOrReqId
    ) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return complianceService.listQaMessages(null, company, dealOrReqId);
    }

    @PostMapping("/api/dashboard/investments/deals/{dealOrReqId}/qa")
    public ResponseEntity<Map<String, Object>> postCompanyQaOrScheduleCall(
            HttpServletRequest request,
            HttpSession session,
            @PathVariable Long dealOrReqId,
            @RequestBody Map<String, Object> body
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(complianceService.postQaOrScheduleCall(null, company, dealOrReqId, body));
    }

    @PostMapping("/api/dashboard/investments/deals/{dealOrReqId}/confirm-receipt")
    public Map<String, Object> confirmFundsReceipt(
            HttpServletRequest request,
            HttpSession session,
            @PathVariable Long dealOrReqId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return complianceService.confirmFundsReceipt(company, dealOrReqId, body != null ? body : Map.of());
    }

    @PostMapping("/api/dashboard/investments/deals/{dealOrReqId}/allotment-proof")
    public Map<String, Object> uploadAllotmentProof(
            HttpServletRequest request,
            HttpSession session,
            @PathVariable Long dealOrReqId,
            @RequestBody Map<String, Object> body
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return complianceService.uploadAllotmentProof(company, dealOrReqId, body);
    }

    @PostMapping("/api/dashboard/investments/deals/{dealOrReqId}/withdraw-refund")
    public Map<String, Object> companyWithdrawOrRefund(
            HttpServletRequest request,
            HttpSession session,
            @PathVariable Long dealOrReqId,
            @RequestBody Map<String, Object> body
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return complianceService.withdrawOrRefundDeal(null, company, dealOrReqId, body);
    }

    @GetMapping("/api/dashboard/investments/escrow-transactions")
    public List<Map<String, Object>> listCompanyEscrowTransactions(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return complianceService.listCompanyEscrowTransactions(company);
    }

    @GetMapping("/api/dashboard/investments/cap-table")
    public Map<String, Object> getCompanyCapTable(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return complianceService.getCompanyCapTable(company);
    }

    private CastingCompany requireCastingCompany(HttpServletRequest request, HttpSession session) {
        return requireCastingCompany(request, session, true);
    }

    private CastingCompany requireCastingCompany(HttpServletRequest request, HttpSession session, boolean requirePaidPass) {
        CastingCompany c;
        if (session != null && SessionAuthHelper.ROLE_COMPANY.equals(session.getAttribute(SessionAuthHelper.SESSION_ROLE))) {
            c = requirePaidPass ? authHelper.requirePaidDashboardCompany(session) : authHelper.requireDashboardCompany(session);
            authHelper.requireTeamPermission(session, "INVESTOR_MODULE");
            return c;
        }
        UserAccount castingUser = sessionAuthService.requireUser(request, UserRole.CASTING);
        c = castingPortalBridgeService.resolveOrCreateCastingCompany(castingUser);
        if (requirePaidPass) {
            authHelper.assertActivePass(c);
        }
        return c;
    }

    private void requirePaidInvestorIfPresent(UserAccount investorUser) {
        if (investorWorkspaceService != null) {
            investorWorkspaceService.requirePaidInvestorPass(investorUser,
                    "Take a subscription pass inside your dashboard to send requests or access deal room actions.");
        }
    }

    // ==================== INVESTOR DEAL ROOM, AUDIT, Q&A, ESCROW & CERTIFICATE ====================

    @PostMapping(value = "/api/investor/compliance-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadInvestorComplianceFile(
            HttpServletRequest request,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "docType", defaultValue = "receipt") String docType
    ) {
        sessionAuthService.requireUser(request, UserRole.INVESTOR);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please attach a file.");
        }
        String url = fileStorageService.store(file, "investor-compliance");
        return Map.of("url", url, "docType", docType, "fileName", file.getOriginalFilename() == null ? "document" : file.getOriginalFilename());
    }

    @GetMapping("/api/investor/watermark-context")
    public Map<String, Object> getWatermarkContext(HttpServletRequest request) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return complianceService.getWatermarkContext(investorUser, request);
    }

    @PostMapping("/api/investor/deals/{dealOrReqId}/audit")
    public ResponseEntity<Map<String, Object>> recordDealRoomAudit(
            HttpServletRequest request,
            @PathVariable Long dealOrReqId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        requirePaidInvestorIfPresent(investorUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(complianceService.recordAuditEvent(investorUser, dealOrReqId, request, body));
    }

    @GetMapping("/api/investor/deals/{dealOrReqId}/qa")
    public List<Map<String, Object>> listInvestorQaMessages(
            HttpServletRequest request,
            @PathVariable Long dealOrReqId
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return complianceService.listQaMessages(investorUser, null, dealOrReqId);
    }

    @PostMapping("/api/investor/deals/{dealOrReqId}/qa")
    public ResponseEntity<Map<String, Object>> postInvestorQaOrScheduleCall(
            HttpServletRequest request,
            @PathVariable Long dealOrReqId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        requirePaidInvestorIfPresent(investorUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(complianceService.postQaOrScheduleCall(investorUser, null, dealOrReqId, body));
    }

    @PostMapping("/api/investor/deals/{dealOrReqId}/escrow-payment")
    public ResponseEntity<Map<String, Object>> submitInvestorEscrowPayment(
            HttpServletRequest request,
            @PathVariable Long dealOrReqId,
            @RequestBody Map<String, Object> body
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        requirePaidInvestorIfPresent(investorUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(complianceService.submitEscrowPayment(investorUser, dealOrReqId, request, body));
    }

    @PostMapping("/api/investor/deals/{dealOrReqId}/withdraw")
    public Map<String, Object> withdrawDealAsInvestor(
            HttpServletRequest request,
            @PathVariable Long dealOrReqId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        requirePaidInvestorIfPresent(investorUser);
        Map<String, Object> payload = new LinkedHashMap<>(body != null ? body : Map.of());
        payload.put("action", "WITHDRAW");
        return complianceService.withdrawOrRefundDeal(investorUser, null, dealOrReqId, payload);
    }

    @GetMapping("/api/investor/transactions")
    public List<Map<String, Object>> listInvestorTransactions(HttpServletRequest request) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return complianceService.listInvestorTransactions(investorUser);
    }

    @GetMapping(value = "/api/investor/transactions/export", produces = "text/csv")
    public ResponseEntity<byte[]> exportInvestorTransactionsCsv(HttpServletRequest request) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        List<Map<String, Object>> txs = complianceService.listInvestorTransactions(investorUser);
        StringBuilder sb = new StringBuilder();
        sb.append("Channel,Module,Project,Studio,UTR / Payment ID,Remitter Last4,IFSC,Amount INR,Status,Receipt URL,Refund UTR,Created At\n");
        for (Map<String, Object> t : txs) {
            sb.append(csvCell(t.get("paymentChannel"))).append(',')
              .append(csvCell(t.get("moduleType"))).append(',')
              .append(csvCell(t.get("projectTitle"))).append(',')
              .append(csvCell(t.get("companyName"))).append(',')
              .append(csvCell(t.get("transactionReferenceUtr"))).append(',')
              .append(csvCell(t.get("remitterBankAccountLast4"))).append(',')
              .append(csvCell(t.get("remitterIfsc"))).append(',')
              .append(csvCell(t.get("amountPaid"))).append(',')
              .append(csvCell(t.get("status"))).append(',')
              .append(csvCell(t.get("bankReceiptUrl"))).append(',')
              .append(csvCell(t.get("refundUtrNumber"))).append(',')
              .append(csvCell(t.get("createdAt"))).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"investor_transaction_history.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping(value = "/api/investor/transactions/razorpay/{txId}/receipt", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> downloadRazorpayReceiptHtml(
            HttpServletRequest request,
            @PathVariable Long txId,
            @RequestParam(value = "download", defaultValue = "false") boolean download
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        Map<String, Object> r = complianceService.getRazorpayReceiptSummary(investorUser, txId);
        String html = """
                <!DOCTYPE html>
                <html lang="en"><head><meta charset="UTF-8"><title>Razorpay Payment Receipt</title>
                <style>body{font-family:Arial,sans-serif;background:#faf8f5;padding:32px;color:#111827;}
                .card{max-width:680px;margin:0 auto;background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:28px;}
                h1{color:#6d28d9;margin:0 0 6px;font-size:21px;} table{width:100%%;border-collapse:collapse;margin-top:14px;}
                td{padding:8px 10px;border-bottom:1px solid #f1f5f9;font-size:13.5px;} td.k{font-weight:bold;color:#475569;width:38%%;}
                </style></head><body><div class="card">
                <h1>Entertainment World — Razorpay Payment Receipt</h1>
                <p style="color:#64748b;font-size:13px;">Verified Transaction Reference &amp; Audit Summary</p>
                <table>
                <tr><td class="k">Internal Ref</td><td>%s</td></tr>
                <tr><td class="k">Razorpay Payment ID</td><td>%s</td></tr>
                <tr><td class="k">Razorpay Order ID</td><td>%s</td></tr>
                <tr><td class="k">Module / Purpose</td><td>%s</td></tr>
                <tr><td class="k">Payer</td><td>%s (%s)</td></tr>
                <tr><td class="k">Amount</td><td>%s %s</td></tr>
                <tr><td class="k">Status</td><td>%s</td></tr>
                <tr><td class="k">Timestamp</td><td>%s</td></tr>
                </table></div></body></html>
                """.formatted(
                escHtml(r.get("internalTxnRef")),
                escHtml(r.get("razorpayPaymentId")),
                escHtml(r.get("razorpayOrderId")),
                escHtml(r.get("moduleType")),
                escHtml(r.get("payerName")), escHtml(r.get("payerEmail")),
                escHtml(r.get("currency")), escHtml(r.get("amountInr")),
                escHtml(r.get("status")),
                escHtml(r.get("paidAt"))
        );
        String disp = download ? "attachment" : "inline";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disp + "; filename=\"Razorpay_Receipt_" + txId + ".html\"")
                .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                .body(html.getBytes(StandardCharsets.UTF_8));
    }

    private static String csvCell(Object val) {
        String s = String.valueOf(val == null ? "" : val).replace("\"", "\"\"");
        return "\"" + s + "\"";
    }

    @GetMapping("/api/investor/deals/{dealOrReqId}/allotment-certificate")
    public Map<String, Object> getAllotmentCertificate(
            HttpServletRequest request,
            @PathVariable Long dealOrReqId
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return complianceService.getShareAllotmentCertificateSummary(investorUser, dealOrReqId);
    }

    @GetMapping(value = "/api/investor/deals/{dealOrReqId}/allotment-certificate/download", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> downloadAllotmentCertificateHtml(
            HttpServletRequest request,
            @PathVariable Long dealOrReqId
    ) {
        UserAccount investorUser = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        Map<String, Object> cert = complianceService.getShareAllotmentCertificateSummary(investorUser, dealOrReqId);
        String html = renderCertificateHtml(cert);
        String safeCode = String.valueOf(cert.getOrDefault("certificateNumber", "Certificate")).replaceAll("[^a-zA-Z0-9_-]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Share_Allotment_" + safeCode + ".html\"")
                .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                .body(html.getBytes(StandardCharsets.UTF_8));
    }

    private static String renderCertificateHtml(Map<String, Object> cert) {
        return """
                <!DOCTYPE html>
                <html lang="en"><head><meta charset="UTF-8"><title>Official Share Allotment Certificate</title>
                <style>body{font-family:Georgia,serif;background:#faf8f5;padding:36px;color:#111827;}
                .card{max-width:780px;margin:0 auto;background:#fff;border:3px double #9f1239;border-radius:14px;padding:34px;box-shadow:0 16px 40px rgba(0,0,0,0.08);}
                h1{color:#9f1239;margin:0 0 6px;font-size:24px;} .sub{color:#475569;font-size:13px;margin-bottom:22px;}
                table{width:100%%;border-collapse:collapse;margin-top:14px;} td{padding:9px 10px;border-bottom:1px solid #e2e8f0;font-size:14px;}
                td.k{font-weight:bold;color:#334155;width:36%%;} .seal{margin-top:24px;padding:12px 16px;background:#ecfdf5;border:1px solid #a7f3d0;border-radius:10px;color:#065f46;font-size:13px;}
                </style></head><body><div class="card">
                <h1>Official Share Allotment &amp; Investment Summary Certificate</h1>
                <div class="sub">Companies Act, 2013 — Section 42 Private Placement Allotment Record · Entertainment World</div>
                <table>
                <tr><td class="k">Certificate Number</td><td>%s</td></tr>
                <tr><td class="k">Issuing Production Studio</td><td>%s (%s)</td></tr>
                <tr><td class="k">Project Title</td><td>%s</td></tr>
                <tr><td class="k">Allottee / Investor</td><td>%s %s</td></tr>
                <tr><td class="k">Verified PAN / CIN</td><td>%s</td></tr>
                <tr><td class="k">Verified Remitter Bank</td><td>Account ending in %s</td></tr>
                <tr><td class="k">Allotted Investment Capital</td><td>INR %s</td></tr>
                <tr><td class="k">Equity / Revenue Share</td><td>%s%%</td></tr>
                <tr><td class="k">UTR Settlement Reference</td><td>%s</td></tr>
                <tr><td class="k">Allotment Date</td><td>%s</td></tr>
                </table>
                <div class="seal"><strong>Status: SHARES ALLOTTED (PAS-3 Verified)</strong><br/>PAS-3 Proof: %s<br/>Signed Certificate Document: %s</div>
                </div></body></html>
                """.formatted(
                escHtml(cert.get("certificateNumber")),
                escHtml(cert.get("companyName")), escHtml(cert.get("companyCity")),
                escHtml(cert.get("projectTitle")),
                escHtml(cert.get("investorName")),
                String.valueOf(cert.getOrDefault("investorFirm", "")).isBlank() ? "" : "(" + escHtml(cert.get("investorFirm")) + ")",
                escHtml(cert.get("panOrCin")),
                escHtml(cert.get("registeredBankAccountLast4")),
                escHtml(cert.get("investedAmount")),
                escHtml(cert.get("equityOrSharePercent")),
                escHtml(cert.get("utrReference")),
                escHtml(cert.get("issuedAt")),
                escHtml(cert.get("pas3FilingUrl")),
                escHtml(cert.get("shareCertificateUrl"))
        );
    }

    private static String escHtml(Object val) {
        return String.valueOf(val == null ? "" : val)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
