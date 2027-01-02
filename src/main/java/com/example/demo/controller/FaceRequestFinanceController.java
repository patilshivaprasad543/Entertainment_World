package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.*;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

@RestController
public class FaceRequestFinanceController {

    private final SessionAuthService sessionAuthService;
    private final SessionAuthHelper authHelper;
    private final ProductionHouseVerificationService phVerificationService;
    private final FaceRequestFinanceService financeService;
    private final FaceRequestDocumentPdfService pdfService;
    private final SensitiveFieldCryptoService cryptoService;
    private final FaceRequestRepository faceRequestRepo;
    private final PaymentRequestRepository paymentRequestRepo;
    private final RazorpayPaymentTransactionRepository razorpayTxRepo;
    private final InvoiceRepository invoiceRepo;
    private final CreditNoteRepository creditNoteRepo;
    private final PaymentAdviceRepository adviceRepo;
    private final RefundRepository refundRepo;
    private final LedgerEntryRepository ledgerRepo;
    private final ActorPaymentRepository actorPaymentRepo;
    private final DisputeRepository disputeRepo;
    private final FaceRequestSampleFinanceSeeder sampleSeeder;
    private final FaceRequestMessagingService messagingService;

    public FaceRequestFinanceController(
            SessionAuthService sessionAuthService,
            SessionAuthHelper authHelper,
            ProductionHouseVerificationService phVerificationService,
            FaceRequestFinanceService financeService,
            FaceRequestDocumentPdfService pdfService,
            SensitiveFieldCryptoService cryptoService,
            FaceRequestRepository faceRequestRepo,
            PaymentRequestRepository paymentRequestRepo,
            RazorpayPaymentTransactionRepository razorpayTxRepo,
            InvoiceRepository invoiceRepo,
            CreditNoteRepository creditNoteRepo,
            PaymentAdviceRepository adviceRepo,
            RefundRepository refundRepo,
            LedgerEntryRepository ledgerRepo,
            ActorPaymentRepository actorPaymentRepo,
            DisputeRepository disputeRepo,
            FaceRequestSampleFinanceSeeder sampleSeeder,
            FaceRequestMessagingService messagingService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.authHelper = authHelper;
        this.phVerificationService = phVerificationService;
        this.financeService = financeService;
        this.pdfService = pdfService;
        this.cryptoService = cryptoService;
        this.faceRequestRepo = faceRequestRepo;
        this.paymentRequestRepo = paymentRequestRepo;
        this.razorpayTxRepo = razorpayTxRepo;
        this.invoiceRepo = invoiceRepo;
        this.creditNoteRepo = creditNoteRepo;
        this.adviceRepo = adviceRepo;
        this.refundRepo = refundRepo;
        this.ledgerRepo = ledgerRepo;
        this.actorPaymentRepo = actorPaymentRepo;
        this.disputeRepo = disputeRepo;
        this.sampleSeeder = sampleSeeder;
        this.messagingService = messagingService;
    }

    // ==================== PRODUCTION HOUSE ENDPOINTS ====================

    @GetMapping("/api/production-house/face-requests/{id}/finance")
    public Map<String, Object> phFaceRequestFinance(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return financeService.getFaceRequestFinanceForProductionHouse(user, id);
    }

    @PostMapping("/api/production-house/face-requests/{id}/agreement/accept")
    public Map<String, Object> phAcceptAgreement(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return financeService.acceptAgreementAsProductionHouse(user, id);
    }

    @GetMapping("/api/production-house/face-requests/{id}/agreement/pdf")
    public ResponseEntity<byte[]> phAgreementPdf(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        FaceRequest fr = financeService.requireFaceRequestForUserOrAdmin(id, user, null);
        Agreement agr = financeService.getOrInitAgreementEntity(fr);
        return pdfResponse(pdfService.buildAgreementPdf(agr, fr), agr.getAgreementCode() + ".pdf");
    }

    @PostMapping("/api/production-house/face-requests/{id}/final-select")
    public Map<String, Object> phSubmitFinalSelect(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return financeService.submitFinalSelectedList(user, id, body);
    }

    @PostMapping(value = "/api/production-house/payment-requests/{prId}/offline", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> phSubmitOfflineMultipart(
            @PathVariable("prId") Long prId,
            @RequestParam("method") String method,
            @RequestParam("referenceNo") String referenceNo,
            @RequestParam(value = "note", required = false) String note,
            @RequestParam(value = "receiptFile", required = false) MultipartFile receiptFile,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return financeService.submitOfflinePayment(user, prId, method, referenceNo, note, receiptFile);
    }

    @PostMapping(value = "/api/production-house/payment-requests/{prId}/offline", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> phSubmitOfflineJson(
            @PathVariable("prId") Long prId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return financeService.submitOfflinePayment(
                user, prId,
                body != null ? body.get("method") : "BANK_TRANSFER",
                body != null ? body.get("referenceNo") : "",
                body != null ? body.get("note") : null,
                null
        );
    }

    @PostMapping("/api/production-house/face-requests/{id}/cancel")
    public Map<String, Object> phCancelRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(user);
        financeService.requireFaceRequestForUserOrAdmin(id, user, null);
        BigDecimal overrideRefund = parseDecimal(body != null ? body.get("refundAmount") : null);
        return financeService.cancelFaceRequestWithRefund(
                id, "PRODUCTION_HOUSE", user.getId(), ph.getCompanyName(),
                body != null ? str(body.get("reason")) : null,
                overrideRefund, body != null ? str(body.get("manualRefundReference")) : null
        );
    }

    @GetMapping("/api/production-house/face-requests/{id}/ledger/export")
    public ResponseEntity<byte[]> phExportLedger(
            @PathVariable("id") Long id,
            @RequestParam(defaultValue = "pdf") String format,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        FaceRequest fr = financeService.requireFaceRequestForUserOrAdmin(id, user, null);
        return buildLedgerExportResponse(fr, format);
    }

    @PostMapping(value = "/api/production-house/face-requests/{id}/disputes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> phRaiseDisputeMultipart(
            @PathVariable("id") Long id,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        financeService.requireFaceRequestForUserOrAdmin(id, user, null);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.raiseDispute(id, "PRODUCTION_HOUSE", user.getId(), ph.getCompanyName(), new LinkedHashMap<>(params), attachment));
    }

    @PostMapping(value = "/api/production-house/face-requests/{id}/disputes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> phRaiseDisputeJson(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        financeService.requireFaceRequestForUserOrAdmin(id, user, null);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.raiseDispute(id, "PRODUCTION_HOUSE", user.getId(), ph.getCompanyName(), body, null));
    }

    @PostMapping(value = "/api/production-house/disputes/{disputeId}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> phPostDisputeMsgMultipart(
            @PathVariable("disputeId") Long disputeId,
            @RequestParam("body") String body,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        Dispute d = disputeRepo.findById(disputeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dispute not found."));
        financeService.requireFaceRequestForUserOrAdmin(d.getFaceRequestId(), user, null);
        return financeService.postDisputeMessage(disputeId, "PRODUCTION_HOUSE", user.getId(), ph.getCompanyName(), body, attachment);
    }

    @PostMapping(value = "/api/production-house/disputes/{disputeId}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> phPostDisputeMsgJson(
            @PathVariable("disputeId") Long disputeId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        Dispute d = disputeRepo.findById(disputeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dispute not found."));
        financeService.requireFaceRequestForUserOrAdmin(d.getFaceRequestId(), user, null);
        return financeService.postDisputeMessage(disputeId, "PRODUCTION_HOUSE", user.getId(), ph.getCompanyName(), body != null ? body.get("body") : "", null);
    }

    // Production House Transaction History, Exports, Invoices, Receipts, Credit Notes, ZIP
    @GetMapping("/api/production-house/transactions")
    public Map<String, Object> phTransactions(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long faceRequestId,
            @RequestParam(required = false) Long castingCompanyId,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "dateTime") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return financeService.getProductionHouseTransactionHistory(
                user, dateFrom, dateTo, status, faceRequestId, castingCompanyId, paymentMethod,
                minAmount, maxAmount, q, sortBy, sortDir, page, size
        );
    }

    @GetMapping("/api/production-house/transactions/{txKey}")
    public Map<String, Object> phTransactionDetail(@PathVariable("txKey") String txKey, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return financeService.getTransactionDetailForProductionHouse(user, txKey);
    }

    @GetMapping("/api/production-house/transactions/export")
    @SuppressWarnings("unchecked")
    public ResponseEntity<byte[]> phExportTransactions(
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long faceRequestId,
            @RequestParam(required = false) Long castingCompanyId,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "dateTime") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        Map<String, Object> res = financeService.getProductionHouseTransactionHistory(
                user, dateFrom, dateTo, status, faceRequestId, castingCompanyId, paymentMethod,
                minAmount, maxAmount, q, sortBy, sortDir, 0, 200
        );
        List<Map<String, Object>> rows = (List<Map<String, Object>>) res.getOrDefault("allFiltered", res.get("items"));
        Map<String, Object> summary = (Map<String, Object>) res.get("summary");

        if ("pdf".equalsIgnoreCase(format)) {
            return pdfResponse(pdfService.buildTransactionHistoryPdf(ph.getCompanyName(), summary, rows), "transaction-history.pdf");
        }
        StringBuilder csv = new StringBuilder("DateTime,TransactionRef,Type,FaceRequest,Project,CastingCompany,RazorpayOrderId,RazorpayPaymentId,Method,AmountINR,Status,InvoiceNumber\n");
        for (Map<String, Object> r : rows) {
            csv.append(csvCell(r.get("dateTime"))).append(',')
               .append(csvCell(r.get("transactionRef"))).append(',')
               .append(csvCell(r.get("transactionType"))).append(',')
               .append(csvCell(r.get("requestCode"))).append(',')
               .append(csvCell(r.get("projectName"))).append(',')
               .append(csvCell(r.get("castingCompanyName"))).append(',')
               .append(csvCell(r.get("razorpayOrderId"))).append(',')
               .append(csvCell(r.get("razorpayPaymentId"))).append(',')
               .append(csvCell(r.get("paymentMethod"))).append(',')
               .append(csvCell(r.get("amount"))).append(',')
               .append(csvCell(r.get("status"))).append(',')
               .append(csvCell(r.get("invoiceNumber"))).append('\n');
        }
        return csvResponse(csv.toString().getBytes(StandardCharsets.UTF_8), "transaction-history.csv");
    }

    @GetMapping("/api/production-house/transactions/{txKey}/receipt-pdf")
    public ResponseEntity<byte[]> phPaymentReceiptPdf(@PathVariable("txKey") String txKey, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        Map<String, Object> detail = financeService.getTransactionDetailForProductionHouse(user, txKey);
        @SuppressWarnings("unchecked")
        Map<String, Object> prMap = (Map<String, Object>) detail.get("paymentRequest");
        String upperKey = txKey.toUpperCase(Locale.ROOT);
        if (upperKey.startsWith("PP-") || upperKey.startsWith("EP-")) {
            byte[] pdf = com.example.demo.util.SimplePdfGenerator.buildSimplePdf(
                    "Entertainment World - Production Company Payment Receipt",
                    List.of(
                            "Receipt Key: " + txKey,
                            "Production Company: " + ph.getCompanyName(),
                            "Reference: " + String.valueOf(prMap.getOrDefault("paymentRequestCode", txKey)),
                            "Payee / Partner: " + String.valueOf(prMap.getOrDefault("partnerName", "Partner")),
                            "Total Amount: INR " + String.valueOf(prMap.getOrDefault("totalPayableAmount", "0.00")),
                            "Paid Amount: INR " + String.valueOf(prMap.getOrDefault("paidAmount", "0.00")),
                            "Status: " + String.valueOf(prMap.getOrDefault("status", "PAID")),
                            "Details: " + String.valueOf(prMap.getOrDefault("description", ""))
                    )
            );
            return pdfResponse(pdf, "payment-receipt-" + txKey + ".pdf");
        }
        Long prId = Long.parseLong(String.valueOf(prMap.get("id")));
        PaymentRequest pr = paymentRequestRepo.findById(prId).orElseThrow();
        FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId()).orElseThrow();
        RazorpayPaymentTransaction rzpTx = null;
        if (txKey.toUpperCase(Locale.ROOT).startsWith("RZP-")) {
            rzpTx = razorpayTxRepo.findById(Long.parseLong(txKey.split("-", 2)[1])).orElse(null);
        }
        return pdfResponse(
                pdfService.buildPaymentReceiptPdf(txKey, pr, rzpTx, fr, ph, fr.getCastingCompany().getCompanyName()),
                "payment-receipt-" + txKey + ".pdf"
        );
    }

    @GetMapping("/api/production-house/invoices/{invoiceId}/pdf")
    public ResponseEntity<byte[]> phInvoicePdf(@PathVariable("invoiceId") Long invoiceId, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        Invoice inv = invoiceRepo.findById(invoiceId)
                .filter(i -> Objects.equals(i.getProductionHouseId(), ph.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        FaceRequest fr = faceRequestRepo.findById(inv.getFaceRequestId()).orElse(null);
        return pdfResponse(pdfService.buildInvoicePdf(inv, fr), inv.getInvoiceNumber() + ".pdf");
    }

    @GetMapping("/api/production-house/invoices/export-zip")
    public ResponseEntity<byte[]> phInvoicesZip(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        LocalDate from = parseDate(dateFrom);
        LocalDate to = parseDate(dateTo);
        List<Invoice> invoices = invoiceRepo.findByProductionHouseIdOrderByIssuedAtDescIdDesc(ph.getId()).stream()
                .filter(i -> from == null || !i.getIssuedAt().toLocalDate().isBefore(from))
                .filter(i -> to == null || !i.getIssuedAt().toLocalDate().isAfter(to))
                .toList();
        if (invoices.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No invoices found for the selected date range.");
        }
        Map<Long, FaceRequest> frMap = new HashMap<>();
        faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).forEach(f -> frMap.put(f.getId(), f));
        byte[] zipBytes = pdfService.buildInvoicesZip(invoices, frMap);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"invoices-archive.zip\"")
                .body(zipBytes);
    }

    @GetMapping("/api/production-house/credit-notes/{creditNoteId}/pdf")
    public ResponseEntity<byte[]> phCreditNotePdf(@PathVariable("creditNoteId") Long creditNoteId, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        CreditNote cn = creditNoteRepo.findById(creditNoteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Credit Note not found."));
        FaceRequest fr = faceRequestRepo.findById(cn.getFaceRequestId())
                .filter(f -> Objects.equals(f.getProductionHouse().getId(), ph.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied."));
        Refund r = refundRepo.findById(cn.getRefundId()).orElse(null);
        return pdfResponse(pdfService.buildCreditNotePdf(cn, r, fr, ph, fr.getCastingCompany().getCompanyName()), cn.getCreditNoteNumber() + ".pdf");
    }

    @GetMapping("/api/production-house/payment-advices/{adviceId}/pdf")
    public ResponseEntity<byte[]> phPaymentAdvicePdf(@PathVariable("adviceId") Long adviceId, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        PaymentAdvice pa = adviceRepo.findById(adviceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Advice not found."));
        FaceRequest fr = faceRequestRepo.findById(pa.getFaceRequestId())
                .filter(f -> Objects.equals(f.getProductionHouse().getId(), ph.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied."));
        return pdfResponse(pdfService.buildPaymentAdvicePdf(pa, fr, fr.getCastingCompany().getCompanyName()), pa.getAdviceNumber() + ".pdf");
    }

    @GetMapping("/api/production-house/secure-receipts/{fileName}")
    public ResponseEntity<Resource> phSecureReceipt(@PathVariable("fileName") String fileName, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = phVerificationService.requireForUser(user);
        boolean allowed = paymentRequestRepo.findByProductionHouseIdOrderByIdDesc(ph.getId()).stream()
                .anyMatch(p -> fileName.equals(p.getOfflineReceiptPath()))
                || faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).stream()
                .anyMatch(fr -> actorPaymentRepo.findByFaceRequestIdOrderByIdAsc(fr.getId()).stream()
                        .anyMatch(ap -> fileName.equals(ap.getEncryptedReceiptPath())));
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Receipt access denied.");
        return decryptedResourceResponse(fileName);
    }

    // ==================== CASTING COMPANY ENDPOINTS ====================

    @GetMapping("/api/dashboard/face-requests/{id}/finance")
    public Map<String, Object> ccFaceRequestFinance(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        return financeService.getFaceRequestFinanceForCastingCompany(cc, id);
    }

    @PostMapping("/api/dashboard/face-requests/{id}/agreement/accept")
    public Map<String, Object> ccAcceptAgreement(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        return financeService.acceptAgreementAsCastingCompany(cc, id);
    }

    @GetMapping("/api/dashboard/face-requests/{id}/agreement/pdf")
    public ResponseEntity<byte[]> ccAgreementPdf(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        FaceRequest fr = financeService.requireFaceRequestForUserOrAdmin(id, null, cc);
        Agreement agr = financeService.getOrInitAgreementEntity(fr);
        return pdfResponse(pdfService.buildAgreementPdf(agr, fr), agr.getAgreementCode() + ".pdf");
    }

    @PostMapping("/api/dashboard/face-requests/{id}/payment-request")
    public ResponseEntity<Map<String, Object>> ccSendPaymentRequest(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        return ResponseEntity.status(HttpStatus.CREATED).body(financeService.sendPaymentRequest(cc, id, body));
    }

    @PostMapping("/api/dashboard/face-requests/payment-requests/{prId}/confirm-receipt")
    public Map<String, Object> ccConfirmReceipt(@PathVariable("prId") Long prId, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        return financeService.confirmPaymentReceipt(cc, prId);
    }

    @PostMapping(value = "/api/dashboard/face-requests/actor-payments/{apId}/pay", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> ccPayActorMultipart(
            @PathVariable("apId") Long apId,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "receiptFile", required = false) MultipartFile receiptFile,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        return financeService.recordActorPayment(cc, apId, new LinkedHashMap<>(params), receiptFile);
    }

    @PostMapping(value = "/api/dashboard/face-requests/actor-payments/{apId}/pay", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> ccPayActorJson(
            @PathVariable("apId") Long apId,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        return financeService.recordActorPayment(cc, apId, body, null);
    }

    @PostMapping("/api/dashboard/face-requests/actor-payments/{apId}/dropout")
    public Map<String, Object> ccActorDropout(
            @PathVariable("apId") Long apId,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        return financeService.handleActorDropout(cc, apId, body);
    }

    @PostMapping("/api/dashboard/face-requests/{id}/cancel")
    public Map<String, Object> ccCancelRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        financeService.requireFaceRequestForUserOrAdmin(id, null, cc);
        return financeService.cancelFaceRequestWithRefund(
                id, "CASTING_COMPANY", cc.getId(), cc.getCompanyName(),
                body != null ? str(body.get("reason")) : null,
                parseDecimal(body != null ? body.get("refundAmount") : null),
                body != null ? str(body.get("manualRefundReference")) : null
        );
    }

    @PostMapping("/api/dashboard/face-requests/payment-requests/{prId}/refund")
    public Map<String, Object> ccProcessRefund(
            @PathVariable("prId") Long prId,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        PaymentRequest pr = paymentRequestRepo.findById(prId)
                .filter(p -> Objects.equals(p.getCastingCompanyId(), cc.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request not found."));
        return financeService.processManualOrPartialRefund(pr.getId(), "CASTING_COMPANY", cc.getId(), cc.getCompanyName(), body);
    }

    @PostMapping("/api/dashboard/face-requests/{id}/ledger/adjustment")
    public Map<String, Object> ccLedgerAdjustment(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        financeService.requireFaceRequestForUserOrAdmin(id, null, cc);
        return financeService.addLedgerAdjustment(id, "CASTING_COMPANY", cc.getId(), cc.getCompanyName(), body);
    }

    @GetMapping("/api/dashboard/face-requests/{id}/ledger/export")
    public ResponseEntity<byte[]> ccExportLedger(
            @PathVariable("id") Long id,
            @RequestParam(defaultValue = "pdf") String format,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        FaceRequest fr = financeService.requireFaceRequestForUserOrAdmin(id, null, cc);
        return buildLedgerExportResponse(fr, format);
    }

    @GetMapping("/api/dashboard/face-requests/invoices/{invoiceId}/pdf")
    public ResponseEntity<byte[]> ccInvoicePdf(@PathVariable("invoiceId") Long invoiceId, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        Invoice inv = invoiceRepo.findById(invoiceId)
                .filter(i -> Objects.equals(i.getCastingCompanyId(), cc.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        FaceRequest fr = faceRequestRepo.findById(inv.getFaceRequestId()).orElse(null);
        return pdfResponse(pdfService.buildInvoicePdf(inv, fr), inv.getInvoiceNumber() + ".pdf");
    }

    @GetMapping("/api/dashboard/face-requests/credit-notes/{creditNoteId}/pdf")
    public ResponseEntity<byte[]> ccCreditNotePdf(@PathVariable("creditNoteId") Long creditNoteId, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        CreditNote cn = creditNoteRepo.findById(creditNoteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Credit Note not found."));
        FaceRequest fr = faceRequestRepo.findById(cn.getFaceRequestId())
                .filter(f -> Objects.equals(f.getCastingCompany().getId(), cc.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied."));
        Refund r = refundRepo.findById(cn.getRefundId()).orElse(null);
        return pdfResponse(pdfService.buildCreditNotePdf(cn, r, fr, fr.getProductionHouse(), cc.getCompanyName()), cn.getCreditNoteNumber() + ".pdf");
    }

    @GetMapping("/api/dashboard/face-requests/payment-advices/{adviceId}/pdf")
    public ResponseEntity<byte[]> ccPaymentAdvicePdf(@PathVariable("adviceId") Long adviceId, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        PaymentAdvice pa = adviceRepo.findById(adviceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Advice not found."));
        FaceRequest fr = faceRequestRepo.findById(pa.getFaceRequestId())
                .filter(f -> Objects.equals(f.getCastingCompany().getId(), cc.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied."));
        return pdfResponse(pdfService.buildPaymentAdvicePdf(pa, fr, cc.getCompanyName()), pa.getAdviceNumber() + ".pdf");
    }

    @PostMapping("/api/dashboard/face-requests/{id}/disputes")
    public ResponseEntity<Map<String, Object>> ccRaiseDispute(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        financeService.requireFaceRequestForUserOrAdmin(id, null, cc);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.raiseDispute(id, "CASTING_COMPANY", cc.getId(), cc.getCompanyName(), body, null));
    }

    @PostMapping("/api/dashboard/face-requests/disputes/{disputeId}/messages")
    public Map<String, Object> ccPostDisputeMsg(
            @PathVariable("disputeId") Long disputeId,
            @RequestBody Map<String, String> body,
            HttpSession session
    ) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        Dispute d = disputeRepo.findById(disputeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dispute not found."));
        financeService.requireFaceRequestForUserOrAdmin(d.getFaceRequestId(), null, cc);
        return financeService.postDisputeMessage(disputeId, "CASTING_COMPANY", cc.getId(), cc.getCompanyName(), body != null ? body.get("body") : "", null);
    }

    @GetMapping("/api/dashboard/face-requests/secure-receipts/{fileName}")
    public ResponseEntity<Resource> ccSecureReceipt(@PathVariable("fileName") String fileName, HttpSession session) {
        CastingCompany cc = authHelper.requireDashboardCompany(session);
        boolean allowed = paymentRequestRepo.findByCastingCompanyIdOrderByIdDesc(cc.getId()).stream()
                .anyMatch(p -> fileName.equals(p.getOfflineReceiptPath()))
                || actorPaymentRepo.findByCastingCompanyIdOrderByDueAtAscIdDesc(cc.getId()).stream()
                .anyMatch(ap -> fileName.equals(ap.getEncryptedReceiptPath()));
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Receipt access denied.");
        return decryptedResourceResponse(fileName);
    }

    // ==================== ACTOR ENDPOINTS ====================

    @GetMapping("/api/professionals/workspace/payout-profile")
    public Map<String, Object> actorGetPayoutProfile(HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return financeService.getActorPayoutProfile(actor);
    }

    @PutMapping("/api/professionals/workspace/payout-profile")
    public Map<String, Object> actorSavePayoutProfile(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return financeService.saveActorPayoutProfile(actor, body);
    }

    @GetMapping("/api/professionals/workspace/face-request-payments")
    public Map<String, Object> actorFaceRequestPayments(HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return financeService.getActorFaceRequestPortalData(actor);
    }

    @PostMapping("/api/professionals/workspace/face-request-offers/{spId}/respond")
    public Map<String, Object> actorRespondBookingOffer(
            @PathVariable("spId") Long spId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return financeService.respondToBookingOfferAsActor(
                actor, spId, body != null ? body.get("action") : "ACCEPT", body != null ? body.get("note") : null);
    }

    @PostMapping("/api/professionals/workspace/face-request-payments/{apId}/confirm")
    public Map<String, Object> actorConfirmPayment(
            @PathVariable("apId") Long apId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        boolean received = body == null || body.get("received") == null || Boolean.parseBoolean(String.valueOf(body.get("received")));
        return financeService.confirmActorPaymentReceipt(actor, apId, received, body != null ? str(body.get("note")) : null);
    }

    @GetMapping("/api/professionals/workspace/face-request-payments/advice/{adviceId}/pdf")
    public ResponseEntity<byte[]> actorPaymentAdvicePdf(@PathVariable("adviceId") Long adviceId, HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        List<Long> artistIds = financeService.findArtistIdsForUser(actor);
        PaymentAdvice pa = adviceRepo.findById(adviceId)
                .filter(a -> artistIds.contains(a.getArtistId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Payment Advice not found."));
        FaceRequest fr = faceRequestRepo.findById(pa.getFaceRequestId()).orElse(null);
        String ccName = fr != null ? fr.getCastingCompany().getCompanyName() : "Casting Studio";
        return pdfResponse(pdfService.buildPaymentAdvicePdf(pa, fr, ccName), pa.getAdviceNumber() + ".pdf");
    }

    @GetMapping("/api/professionals/workspace/face-request-payments/receipt/{fileName}")
    public ResponseEntity<Resource> actorSecureReceipt(@PathVariable("fileName") String fileName, HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        List<Long> artistIds = financeService.findArtistIdsForUser(actor);
        boolean allowed = !artistIds.isEmpty() && actorPaymentRepo.findByArtistIdInOrderByIdDesc(artistIds).stream()
                .anyMatch(ap -> fileName.equals(ap.getEncryptedReceiptPath()));
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Receipt access denied.");
        return decryptedResourceResponse(fileName);
    }

    // ==================== ADMIN ENDPOINTS ====================

    @GetMapping("/api/admin/face-request-finance/overview")
    public Map<String, Object> adminOverview(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.getAdminFinanceDashboard();
    }

    @GetMapping("/api/admin/face-request-finance/tax-settings")
    public Map<String, Object> adminGetTaxSettings(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.getTaxSettings();
    }

    @PutMapping("/api/admin/face-request-finance/tax-settings")
    public Map<String, Object> adminUpdateTaxSettings(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.updateTaxSettings(admin, body);
    }

    @GetMapping("/api/admin/face-request-finance/agreement-templates")
    public List<Map<String, Object>> adminListTemplates(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.listAgreementTemplates();
    }

    @PostMapping("/api/admin/face-request-finance/agreement-templates")
    public ResponseEntity<Map<String, Object>> adminCreateTemplate(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return ResponseEntity.status(HttpStatus.CREATED).body(financeService.saveAgreementTemplate(admin, null, body));
    }

    @PutMapping("/api/admin/face-request-finance/agreement-templates/{id}")
    public Map<String, Object> adminUpdateTemplate(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.saveAgreementTemplate(admin, id, body);
    }

    @PostMapping("/api/admin/face-request-finance/check-overdue")
    public Map<String, Object> adminCheckOverdue(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        int escalated = financeService.checkAndEscalateOverdueActorPayments();
        return Map.of("escalatedCount", escalated);
    }

    @GetMapping("/api/admin/face-request-finance/face-requests/{id}/ledger")
    public Map<String, Object> adminGetLedger(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.getFaceRequestLedger(id);
    }

    @GetMapping("/api/admin/face-request-finance/face-requests/{id}/messages")
    public List<Map<String, Object>> adminGetRequestMessages(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return messagingService.listAllThreadsForAdminDispute(id);
    }

    @GetMapping("/api/admin/face-request-finance/face-requests/{id}/ledger/export")
    public ResponseEntity<byte[]> adminExportLedger(
            @PathVariable("id") Long id,
            @RequestParam(defaultValue = "pdf") String format,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        FaceRequest fr = faceRequestRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return buildLedgerExportResponse(fr, format);
    }

    @PostMapping("/api/admin/face-request-finance/disputes/{disputeId}/resolve")
    public Map<String, Object> adminResolveDispute(
            @PathVariable("disputeId") Long disputeId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.resolveDisputeAsAdmin(admin, disputeId,
                body != null ? body.get("status") : "RESOLVED",
                body != null ? body.get("resolutionNote") : null);
    }

    @PostMapping("/api/admin/face-request-finance/disputes/{disputeId}/messages")
    public Map<String, Object> adminPostDisputeMsg(
            @PathVariable("disputeId") Long disputeId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return financeService.postDisputeMessage(disputeId, "ADMIN", admin.getId(), admin.getFullName(),
                body != null ? body.get("body") : "", null);
    }

    @GetMapping("/api/admin/face-request-finance/monthly-summary")
    public ResponseEntity<?> adminMonthlySummary(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(defaultValue = "json") String format,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        LocalDate now = LocalDate.now();
        int y = year != null ? year : now.getYear();
        int m = month != null && month >= 1 && month <= 12 ? month : now.getMonthValue();
        Map<String, Object> report = financeService.buildMonthlyAccountantSummary(y, m);
        if ("pdf".equalsIgnoreCase(format)) {
            return pdfResponse(pdfService.buildMonthlyTaxSummaryPdf(y, m, report), "monthly-tax-summary-" + y + "-" + m + ".pdf");
        }
        if ("csv".equalsIgnoreCase(format)) {
            String csv = "Metric,Value\n"
                    + "Period," + y + "-" + String.format("%02d", m) + "\n"
                    + "Invoices Count," + report.get("invoiceCount") + "\n"
                    + "Actor Advances Pass-Through INR," + report.get("totalAdvancesPassThroughInr") + "\n"
                    + "Service Fee INR," + report.get("totalServiceFeeInr") + "\n"
                    + "CGST Collected INR," + report.get("totalCgstInr") + "\n"
                    + "SGST Collected INR," + report.get("totalSgstInr") + "\n"
                    + "IGST Collected INR," + report.get("totalIgstInr") + "\n"
                    + "Total GST INR," + report.get("totalGstInr") + "\n"
                    + "Total Invoiced INR," + report.get("totalInvoicedInr") + "\n"
                    + "Actor Payments Count," + report.get("actorPaymentsCount") + "\n"
                    + "Actor Gross Paid INR," + report.get("totalActorGrossInr") + "\n"
                    + "TDS Deducted INR," + report.get("totalTdsDeductedInr") + "\n"
                    + "Actor Net Paid INR," + report.get("totalActorNetPaidInr") + "\n"
                    + "Total Refunded INR," + report.get("totalRefundedInr") + "\n";
            return csvResponse(csv.getBytes(StandardCharsets.UTF_8), "monthly-tax-summary-" + y + "-" + m + ".csv");
        }
        return ResponseEntity.ok(report);
    }

    @GetMapping("/api/admin/face-request-finance/invoices/{invoiceId}/pdf")
    public ResponseEntity<byte[]> adminInvoicePdf(@PathVariable("invoiceId") Long invoiceId, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        Invoice inv = invoiceRepo.findById(invoiceId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        FaceRequest fr = faceRequestRepo.findById(inv.getFaceRequestId()).orElse(null);
        return pdfResponse(pdfService.buildInvoicePdf(inv, fr), inv.getInvoiceNumber() + ".pdf");
    }

    @GetMapping("/api/admin/face-request-finance/credit-notes/{creditNoteId}/pdf")
    public ResponseEntity<byte[]> adminCreditNotePdf(@PathVariable("creditNoteId") Long creditNoteId, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        CreditNote cn = creditNoteRepo.findById(creditNoteId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Credit Note not found."));
        FaceRequest fr = faceRequestRepo.findById(cn.getFaceRequestId()).orElse(null);
        Refund r = refundRepo.findById(cn.getRefundId()).orElse(null);
        return pdfResponse(pdfService.buildCreditNotePdf(cn, r, fr, fr != null ? fr.getProductionHouse() : null,
                fr != null ? fr.getCastingCompany().getCompanyName() : "Casting Studio"), cn.getCreditNoteNumber() + ".pdf");
    }

    @GetMapping("/api/admin/face-request-finance/secure-receipts/{fileName}")
    public ResponseEntity<Resource> adminSecureReceipt(@PathVariable("fileName") String fileName, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return decryptedResourceResponse(fileName);
    }

    @PostMapping("/api/admin/face-request-finance/seed-sample")
    public Map<String, Object> adminSeedSampleData(
            @RequestParam(required = false) String suffix,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return sampleSeeder.seedSampleData(suffix);
    }

    // ==================== HELPERS ====================

    @SuppressWarnings("unchecked")
    private ResponseEntity<byte[]> buildLedgerExportResponse(FaceRequest fr, String format) {
        Map<String, Object> ledger = financeService.getFaceRequestLedger(fr.getId());
        Map<String, Object> summary = (Map<String, Object>) ledger.get("summary");
        List<LedgerEntry> entries = ledgerRepo.findByFaceRequestIdOrderByCreatedAtAscIdAsc(fr.getId());
        if ("csv".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder("CreatedAt,EntryCode,Type,Direction,Party,Reference,GrossINR,TdsINR,GstINR,NetINR,Reason\n");
            for (LedgerEntry e : entries) {
                sb.append(csvCell(e.getCreatedAt())).append(',')
                  .append(csvCell(e.getEntryCode())).append(',')
                  .append(csvCell(e.getEntryType())).append(',')
                  .append(csvCell(e.getDirection())).append(',')
                  .append(csvCell(e.getPartyName())).append(',')
                  .append(csvCell(e.getReferenceCode())).append(',')
                  .append(csvCell(e.getGrossAmount())).append(',')
                  .append(csvCell(e.getTdsAmount())).append(',')
                  .append(csvCell(e.getGstAmount())).append(',')
                  .append(csvCell(e.getNetAmount())).append(',')
                  .append(csvCell(e.getReason())).append('\n');
            }
            return csvResponse(sb.toString().getBytes(StandardCharsets.UTF_8), "ledger-" + fr.getRequestCode() + ".csv");
        }
        return pdfResponse(pdfService.buildLedgerPdf(fr, summary, entries), "ledger-" + fr.getRequestCode() + ".pdf");
    }

    private ResponseEntity<Resource> decryptedResourceResponse(String fileName) {
        SensitiveFieldCryptoService.DecryptedFile df = cryptoService.loadDecryptedReceipt(fileName);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(df.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + df.downloadFileName() + "\"")
                .body(df.resource());
    }

    private static ResponseEntity<byte[]> pdfResponse(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename.replace("\"", "_") + "\"")
                .body(bytes);
    }

    private static ResponseEntity<byte[]> csvResponse(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename.replace("\"", "_") + "\"")
                .body(bytes);
    }

    private static String csvCell(Object v) {
        String s = v == null ? "" : String.valueOf(v);
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String str(Object v) { return v == null ? null : String.valueOf(v); }
    private static BigDecimal parseDecimal(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try { return new BigDecimal(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }
    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.trim()); } catch (Exception e) { return null; }
    }
}
