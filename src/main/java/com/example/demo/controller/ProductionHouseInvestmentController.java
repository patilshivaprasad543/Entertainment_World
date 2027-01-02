package com.example.demo.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.*;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/production-house/investments")
public class ProductionHouseInvestmentController {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final ProductionHouseFundraisingService fundraisingService;
    private final InvestorWorkspaceService investorWorkspaceService;
    private final FundraisingComplianceService complianceService;
    private final FileStorageService fileStorageService;
    private final MainProductionHouseService mainPhService;

    public ProductionHouseInvestmentController(
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService,
            ProductionHouseFundraisingService fundraisingService,
            InvestorWorkspaceService investorWorkspaceService,
            FundraisingComplianceService complianceService,
            FileStorageService fileStorageService,
            MainProductionHouseService mainPhService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.fundraisingService = fundraisingService;
        this.investorWorkspaceService = investorWorkspaceService;
        this.complianceService = complianceService;
        this.fileStorageService = fileStorageService;
        this.mainPhService = mainPhService;
    }

    private ProductionHouse requireApprovedPh(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        if (user.getRole() == UserRole.ADMIN) {
            return mainPhService.ensureMainProductionHouse(user);
        }
        ProductionHouse ph = verificationService.requireApprovedProductionHouse(user);
        mainPhService.assertMainProductionHouse(ph);
        return ph;
    }

    @GetMapping("/projects")
    public List<Map<String, Object>> listProjects(HttpServletRequest request) {
        return fundraisingService.listProjects(requireApprovedPh(request));
    }

    @PostMapping("/projects")
    public ResponseEntity<Map<String, Object>> createProject(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fundraisingService.createProject(requireApprovedPh(request), body));
    }

    @GetMapping("/investors")
    public List<Map<String, Object>> browseInvestors(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String investmentModel,
            @RequestParam(required = false) BigDecimal minTicket,
            @RequestParam(required = false) BigDecimal maxTicket,
            HttpServletRequest request
    ) {
        requireApprovedPh(request);
        return investorWorkspaceService.browseInvestors(q, genre, investmentModel, minTicket, maxTicket);
    }

    @GetMapping("/fundraising-requests")
    public List<Map<String, Object>> listFundraisingRequests(HttpServletRequest request) {
        return fundraisingService.listFundraisingRequests(requireApprovedPh(request));
    }

    @PostMapping("/fundraising-requests")
    public ResponseEntity<Map<String, Object>> submitFundraisingRequest(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fundraisingService.submitFundraisingRequest(requireApprovedPh(request), body));
    }

    @PostMapping(value = "/compliance-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadComplianceFile(
            HttpServletRequest request,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "docType", defaultValue = "compliance") String docType
    ) {
        requireApprovedPh(request);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please attach a file.");
        }
        String url = fileStorageService.store(file, "fundraising-compliance");
        return Map.of("url", url, "docType", docType, "fileName", file.getOriginalFilename() == null ? "document" : file.getOriginalFilename());
    }

    @GetMapping("/pitch-profile")
    public Map<String, Object> getPitchProfile(HttpServletRequest request) {
        return complianceService.getProductionHousePitchProfileSummary(requireApprovedPh(request));
    }

    @PostMapping("/pitch-profile")
    public Map<String, Object> submitPitchProfile(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return complianceService.submitProductionHousePitchProfile(requireApprovedPh(request), body);
    }

    @GetMapping("/requests")
    public List<Map<String, Object>> listRequests(HttpServletRequest request) {
        return fundraisingService.listRequests(requireApprovedPh(request));
    }

    @PostMapping("/requests")
    public ResponseEntity<Map<String, Object>> sendDirectPitch(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fundraisingService.sendDirectPitch(requireApprovedPh(request), body));
    }

    @PostMapping("/requests/{id}/respond")
    public Map<String, Object> respondToIncomingRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        return fundraisingService.respondToIncomingRequest(
                requireApprovedPh(request), id, body != null ? body.get("action") : "", body != null ? body.get("note") : "");
    }

    @GetMapping("/deals")
    public List<Map<String, Object>> listDeals(HttpServletRequest request) {
        return fundraisingService.listDeals(requireApprovedPh(request));
    }

    @GetMapping("/deals/{dealId}/messages")
    public List<Map<String, Object>> dealMessages(@PathVariable("dealId") Long dealId, HttpServletRequest request) {
        return fundraisingService.listDealMessages(requireApprovedPh(request), dealId);
    }

    @PostMapping("/deals/{dealId}/messages")
    public Map<String, Object> postDealMessage(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        String msgText = body != null ? (body.get("messageText") != null ? body.get("messageText") : body.get("body")) : "";
        return fundraisingService.postDealMessage(requireApprovedPh(request), dealId, msgText);
    }

    @PostMapping("/deals/{dealId}/term-sheet")
    public Map<String, Object> sendTermSheet(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return fundraisingService.sendTermSheet(requireApprovedPh(request), dealId, body);
    }

    @PostMapping("/deals/{dealOrReqId}/unlock-deal-room")
    public Map<String, Object> unlockDealRoom(
            @PathVariable("dealOrReqId") Long dealOrReqId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        return complianceService.unlockDealRoomAndIssueOfferForPh(requireApprovedPh(request), dealOrReqId, body != null ? body : Map.of());
    }

    @GetMapping("/deals/{dealOrReqId}/audit-logs")
    public List<Map<String, Object>> listAuditLogs(@PathVariable("dealOrReqId") Long dealOrReqId, HttpServletRequest request) {
        return complianceService.listAuditLogsForPh(requireApprovedPh(request), dealOrReqId);
    }

    @GetMapping("/deals/{dealOrReqId}/qa")
    public List<Map<String, Object>> listQa(@PathVariable("dealOrReqId") Long dealOrReqId, HttpServletRequest request) {
        return complianceService.listQaMessagesForPh(requireApprovedPh(request), dealOrReqId);
    }

    @PostMapping("/deals/{dealOrReqId}/qa")
    public ResponseEntity<Map<String, Object>> postQa(
            @PathVariable("dealOrReqId") Long dealOrReqId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(complianceService.postQaOrScheduleCallForPh(requireApprovedPh(request), dealOrReqId, body));
    }

    @PostMapping("/deals/{dealOrReqId}/confirm-receipt")
    public Map<String, Object> confirmFundsReceipt(
            @PathVariable("dealOrReqId") Long dealOrReqId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        return complianceService.confirmFundsReceiptForPh(requireApprovedPh(request), dealOrReqId, body != null ? body : Map.of());
    }

    @PostMapping("/deals/{dealOrReqId}/allotment-proof")
    public Map<String, Object> uploadAllotmentProof(
            @PathVariable("dealOrReqId") Long dealOrReqId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return complianceService.uploadAllotmentProofForPh(requireApprovedPh(request), dealOrReqId, body);
    }

    @PostMapping("/deals/{dealOrReqId}/withdraw-refund")
    public Map<String, Object> withdrawOrRefund(
            @PathVariable("dealOrReqId") Long dealOrReqId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return complianceService.withdrawOrRefundDealForPh(requireApprovedPh(request), dealOrReqId, body);
    }

    @GetMapping("/escrow-transactions")
    public List<Map<String, Object>> escrowTransactions(HttpServletRequest request) {
        return complianceService.listPhEscrowTransactions(requireApprovedPh(request));
    }

    @GetMapping("/cap-table")
    public Map<String, Object> capTable(HttpServletRequest request) {
        return complianceService.getPhCapTable(requireApprovedPh(request));
    }

    @GetMapping("/payouts")
    public List<Map<String, Object>> listPayouts(HttpServletRequest request) {
        return fundraisingService.listPayouts(requireApprovedPh(request));
    }

    @PostMapping("/deals/{dealId}/payouts")
    public ResponseEntity<Map<String, Object>> recordPayout(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fundraisingService.recordPayoutDistribution(requireApprovedPh(request), dealId, body));
    }

    @PostMapping("/deals/{dealId}/tranches/{trancheId}/submit-proof")
    public Map<String, Object> submitTrancheProof(
            @PathVariable("dealId") Long dealId,
            @PathVariable("trancheId") String trancheId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return investorWorkspaceService.submitTrancheProofAsProductionHouse(requireApprovedPh(request), dealId, trancheId, body);
    }

    @GetMapping("/projects/{projectId}/budget-breakdown")
    public Map<String, Object> projectBudgetBreakdown(
            @PathVariable("projectId") Long projectId,
            HttpServletRequest request
    ) {
        return fundraisingService.getProjectBudgetBreakdown(requireApprovedPh(request), projectId);
    }
}
