package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.WorkspaceRole;
import com.talentplatform.brand.model.BrandWorkspaceSopRule;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.repository.BrandWorkspaceSopRuleRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import com.talentplatform.brand.service.BrandProfessionalContractService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import com.talentplatform.brand.service.WorkspaceAuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
public class BrandProfessionalContractController {

    private final BrandProfessionalContractService contractService;
    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;

    @Autowired(required = false)
    private BrandWorkspaceSopRuleRepository sopRuleRepo;
    @Autowired(required = false)
    private BrandProfessionalContractRepository contractRepo;
    @Autowired(required = false)
    private NotificationRepository brandNotifRepo;
    @Autowired(required = false)
    private WorkspaceAuditService auditService;

    public BrandProfessionalContractController(
            BrandProfessionalContractService contractService,
            WorkspaceAccessService accessService,
            SessionAuthService sessionAuthService
    ) {
        this.contractService = contractService;
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
    }

    // ==================== BRAND / COMPANY ENDPOINTS ====================

    @GetMapping("/api/v1/brand/{brandId}/contracts")
    public Map<String, Object> listForBrand(
            @PathVariable("brandId") Long brandId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        return contractService.listForBrand(brandId, status, q);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts")
    public Map<String, Object> createForBrand(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.FINANCE_MANAGER);
        boolean sendImmediately = Boolean.TRUE.equals(body.get("sendNow"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("sendNow")));
        if (sendImmediately) {
            BigDecimal amt = parseAmt(body.get("paymentAmount"));
            enforceFinancialSop(brandId, member, amt, "Contract draft '" + body.getOrDefault("title", "Contract") + "'");
        }
        return contractService.createOrSave(brandId, body, sendImmediately);
    }

    @PutMapping("/api/v1/brand/{brandId}/contracts/{contractId}")
    public Map<String, Object> updateForBrand(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.FINANCE_MANAGER);
        boolean sendImmediately = Boolean.TRUE.equals(body.get("sendNow"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("sendNow")));
        if (sendImmediately) {
            BigDecimal amt = parseAmt(body.get("paymentAmount"));
            enforceFinancialSop(brandId, member, amt, "Contract #" + contractId);
        }
        return contractService.updateContract(brandId, contractId, body, sendImmediately);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/send")
    public Map<String, Object> sendToProfessional(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.FINANCE_MANAGER);
        if (contractRepo != null) {
            contractRepo.findByIdAndBrandId(contractId, brandId).ifPresent(c ->
                    enforceFinancialSop(brandId, member, c.getPaymentAmount(), "Contract '" + c.getTitle() + "'"));
        }
        return contractService.sendToProfessional(brandId, contractId);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/countersign")
    public Map<String, Object> countersign(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.APPROVER, WorkspaceRole.FINANCE_MANAGER);
        String signerName = body != null && body.get("signerName") != null
                ? String.valueOf(body.get("signerName"))
                : member.user().getFullName();
        String sigType = body != null && body.get("signatureType") != null ? String.valueOf(body.get("signatureType")) : null;
        String sigData = body != null && body.get("signatureData") != null ? String.valueOf(body.get("signatureData")) : null;
        Map<String, Object> res = contractService.countersign(brandId, contractId, signerName, sigType, sigData);
        if (auditService != null) {
            auditService.record(brandId, member.user(), member.role(), "CONTRACT_APPROVED", "CONTRACT", contractId,
                    "Countersigned and activated contract #" + contractId + " (" + res.getOrDefault("title", "") + ").");
        }
        return res;
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/cash-paid")
    public Map<String, Object> confirmCashPaidByBrand(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.APPROVER, WorkspaceRole.FINANCE_MANAGER, WorkspaceRole.CAMPAIGN_MANAGER);
        BigDecimal amt = body != null ? parseAmt(body.get("amount")) : BigDecimal.ZERO;
        if (amt.compareTo(BigDecimal.ZERO) <= 0) amt = null;
        String note = body != null && body.get("note") != null ? String.valueOf(body.get("note")) : "";
        return contractService.confirmCashPaidByBrand(brandId, contractId, member.user(), amt, note);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/online-payment-complete")
    public Map<String, Object> completeOnlinePaymentForContract(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.APPROVER, WorkspaceRole.FINANCE_MANAGER, WorkspaceRole.CAMPAIGN_MANAGER);
        return contractService.completeOnlineRazorpayPayment(brandId, contractId, member.user(), body);
    }

    private void enforceFinancialSop(Long brandId, WorkspaceAccessService.WorkspaceMembership member, BigDecimal amount, String label) {
        if (sopRuleRepo == null || amount == null) return;
        BrandWorkspaceSopRule rule = sopRuleRepo.findByBrandId(brandId).orElse(null);
        if (rule == null || !rule.isRequireFinancialApproval() || rule.getFinancialApprovalThresholdInr() == null) return;
        if (amount.compareTo(rule.getFinancialApprovalThresholdInr()) <= 0) return;

        boolean hasApprovalAuthority = member.role() == WorkspaceRole.ADMIN
                || member.role() == WorkspaceRole.FINANCE_MANAGER
                || accessService.hasModulePermission(member, "CONTRACTS", "approve")
                || accessService.hasModulePermission(member, "BILLING_GST", "approve");
        if (!hasApprovalAuthority) {
            if (brandNotifRepo != null) {
                Notification n = new Notification();
                n.setBrandId(brandId);
                n.setType("SOP_APPROVAL_REQUIRED");
                n.setMessage("SOP Guardrail: " + member.user().getFullName() + " attempted to send " + label
                        + " (₹" + amount + "), exceeding ₹" + rule.getFinancialApprovalThresholdInr() + ". Admin or Finance approval required.");
                n.setRead(false);
                brandNotifRepo.save(n);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SOP Guardrail: Contracts above ₹" + rule.getFinancialApprovalThresholdInr()
                            + " require Admin or Finance approval before sending.");
        }
    }

    private static BigDecimal parseAmt(Object raw) {
        if (raw == null || String.valueOf(raw).isBlank()) return BigDecimal.ZERO;
        try { return new BigDecimal(String.valueOf(raw).trim()); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/renew")
    public Map<String, Object> renewContract(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER);
        LocalDate newEndDate = body.get("endDate") != null && !String.valueOf(body.get("endDate")).isBlank()
                ? LocalDate.parse(String.valueOf(body.get("endDate")).trim())
                : null;
        BigDecimal newAmount = body.get("paymentAmount") != null && !String.valueOf(body.get("paymentAmount")).isBlank()
                ? new BigDecimal(String.valueOf(body.get("paymentAmount")).trim())
                : null;
        return contractService.renewContract(brandId, contractId, newEndDate, newAmount);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/cancel")
    public Map<String, Object> cancelContract(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.CAMPAIGN_MANAGER);
        String actor = member.user() != null ? member.user().getFullName() : "Brand Admin";
        return contractService.cancelContract(brandId, contractId, actor);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/ai-draft-clause")
    public Map<String, String> aiDraftClause(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        String prompt = body.get("prompt") == null ? "" : String.valueOf(body.get("prompt"));
        String templateType = body.get("templateType") == null ? "SERVICE_AGREEMENT" : String.valueOf(body.get("templateType"));
        String title = body.get("title") == null ? "" : String.valueOf(body.get("title"));
        return Map.of("clause", contractService.draftClause(brandId, prompt, templateType, title));
    }

    @GetMapping("/api/v1/brand/{brandId}/contracts/{contractId}/pdf")
    public ResponseEntity<byte[]> downloadBrandPdf(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        byte[] pdf = contractService.generatePdfForBrand(brandId, contractId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"brand-contract-" + contractId + ".pdf\"")
                .body(pdf);
    }

    // ==================== PROFESSIONAL ENDPOINTS ====================

    @GetMapping("/api/professional/brand-contracts")
    public List<Map<String, Object>> listForProfessional(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return contractService.listForProfessional(user);
    }

    @PostMapping("/api/professional/brand-contracts/{contractId}/sign")
    public Map<String, Object> signForProfessional(
            @PathVariable("contractId") Long contractId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String sigType = body.get("signatureType") == null ? "TYPED" : String.valueOf(body.get("signatureType"));
        String sigData = body.get("signatureData") == null ? "" : String.valueOf(body.get("signatureData"));
        return contractService.acceptAndSignByProfessional(user, contractId, sigType, sigData);
    }

    @PostMapping("/api/professional/brand-contracts/{contractId}/cash-paid")
    public Map<String, Object> confirmCashPaidByProfessional(
            @PathVariable("contractId") Long contractId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String note = body != null && body.get("note") != null ? String.valueOf(body.get("note")) : "";
        return contractService.confirmCashPaidByProfessional(user, contractId, note);
    }

    @PostMapping("/api/professional/brand-contracts/{contractId}/request-changes")
    public Map<String, Object> requestChanges(
            @PathVariable("contractId") Long contractId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String comment = body.get("comment") == null ? "" : String.valueOf(body.get("comment"));
        return contractService.requestChangesByProfessional(user, contractId, comment);
    }

    @GetMapping("/api/professional/brand-contracts/{contractId}/pdf")
    public ResponseEntity<byte[]> downloadProfessionalPdf(
            @PathVariable("contractId") Long contractId,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        byte[] pdf = contractService.generatePdfForProfessional(user, contractId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"contract-" + contractId + ".pdf\"")
                .body(pdf);
    }
}
