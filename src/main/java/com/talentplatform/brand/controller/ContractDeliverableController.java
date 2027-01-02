package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.WorkspaceRole;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.service.ContractDeliverableService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
public class ContractDeliverableController {

    private final ContractDeliverableService deliverableService;
    private final BrandProfessionalContractRepository contractRepo;
    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;

    public ContractDeliverableController(
            ContractDeliverableService deliverableService,
            BrandProfessionalContractRepository contractRepo,
            WorkspaceAccessService accessService,
            SessionAuthService sessionAuthService
    ) {
        this.deliverableService = deliverableService;
        this.contractRepo = contractRepo;
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
    }

    // ==================== BRAND ENDPOINTS ====================

    @GetMapping("/api/v1/brand/{brandId}/contracts/{contractId}/deliverables")
    public Map<String, Object> listForBrand(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        BrandProfessionalContract c = contractRepo.findByIdAndBrandId(contractId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        return deliverableService.listForContract(c);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/deliverables")
    public Map<String, Object> addDeliverable(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER);
        return deliverableService.addDeliverable(brandId, contractId, body);
    }

    @PostMapping("/api/v1/brand/{brandId}/contracts/{contractId}/deliverables/{delivId}/review")
    public Map<String, Object> reviewDeliverable(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @PathVariable("delivId") Long delivId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        var member = accessService.requireAccess(request, brandId,
                WorkspaceRole.ADMIN, WorkspaceRole.APPROVER, WorkspaceRole.CONTENT_REVIEWER, WorkspaceRole.CAMPAIGN_MANAGER);
        String reviewer = member.user() != null ? member.user().getFullName() : "Brand Reviewer";
        return deliverableService.reviewDeliverableWithRole(brandId, contractId, delivId, reviewer, member.role().name(), body);
    }

    // ==================== PROFESSIONAL ENDPOINTS ====================

    @GetMapping("/api/professional/brand-contracts/{contractId}/deliverables")
    public Map<String, Object> listForProfessional(
            @PathVariable("contractId") Long contractId,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        BrandProfessionalContract c = contractRepo.findById(contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        boolean matchesId = user.getId() != null && user.getId().equals(c.getProfessionalUserId());
        boolean matchesEmail = user.getEmail() != null && c.getProfessionalEmail() != null
                && user.getEmail().trim().equalsIgnoreCase(c.getProfessionalEmail().trim());
        if (!matchesId && !matchesEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        return deliverableService.listForContract(c);
    }

    @PostMapping("/api/professional/brand-contracts/{contractId}/deliverables/{delivId}/submit")
    public Map<String, Object> submitDraftJson(
            @PathVariable("contractId") Long contractId,
            @PathVariable("delivId") Long delivId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        java.util.List<String> urls = new java.util.ArrayList<>();
        Object listObj = body.get("draftMediaUrls");
        if (listObj instanceof java.util.Collection<?> col) {
            for (Object item : col) {
                if (item != null && !String.valueOf(item).isBlank()) urls.add(String.valueOf(item).trim());
            }
        }
        String singleUrl = body.get("draftMediaUrl") == null ? "" : String.valueOf(body.get("draftMediaUrl")).trim();
        if (!singleUrl.isEmpty()) urls.add(singleUrl);
        String caption = body.get("captionText") == null ? null : String.valueOf(body.get("captionText"));
        String notes = body.get("creatorNotes") == null ? null : String.valueOf(body.get("creatorNotes"));
        boolean replaceAll = Boolean.TRUE.equals(body.get("replaceAll"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("replaceAll")));
        return deliverableService.submitDraftItems(user, contractId, delivId, urls, caption, notes, null, replaceAll);
    }

    @PostMapping(value = "/api/professional/brand-contracts/{contractId}/deliverables/{delivId}/submit-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> submitDraftUpload(
            @PathVariable("contractId") Long contractId,
            @PathVariable("delivId") Long delivId,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "files", required = false) MultipartFile[] files,
            @RequestParam(value = "draftMediaUrls", required = false) String draftMediaUrls,
            @RequestParam(value = "captionText", required = false) String caption,
            @RequestParam(value = "creatorNotes", required = false) String notes,
            @RequestParam(value = "replaceAll", required = false, defaultValue = "false") boolean replaceAll,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        java.util.List<MultipartFile> allFiles = new java.util.ArrayList<>();
        if (files != null) {
            for (MultipartFile f : files) if (f != null && !f.isEmpty()) allFiles.add(f);
        }
        if (file != null && !file.isEmpty()) allFiles.add(file);
        java.util.List<String> urls = (draftMediaUrls == null || draftMediaUrls.isBlank())
                ? java.util.List.of()
                : java.util.List.of(draftMediaUrls);
        return deliverableService.submitDraftItems(
                user, contractId, delivId, urls, caption, notes, allFiles.toArray(new MultipartFile[0]), replaceAll);
    }

    @PostMapping("/api/professional/brand-contracts/{contractId}/deliverables/{delivId}/remove-item")
    public Map<String, Object> removeDraftItem(
            @PathVariable("contractId") Long contractId,
            @PathVariable("delivId") Long delivId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        int idx = 1;
        try { idx = Integer.parseInt(String.valueOf(body.getOrDefault("index", "1"))); } catch (NumberFormatException ignored) {}
        return deliverableService.removeSubmittedItem(user, contractId, delivId, idx);
    }
}
