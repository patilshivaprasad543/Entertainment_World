package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.service.CreatorCampaignService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class CreatorCampaignController {

    private final SessionAuthService sessionAuthService;
    private final WorkspaceAccessService accessService;
    private final PortalBridgeService portalBridgeService;
    private final CreatorCampaignService service;

    public CreatorCampaignController(
            SessionAuthService sessionAuthService,
            WorkspaceAccessService accessService,
            PortalBridgeService portalBridgeService,
            CreatorCampaignService service
    ) {
        this.sessionAuthService = sessionAuthService;
        this.accessService = accessService;
        this.portalBridgeService = portalBridgeService;
        this.service = service;
    }

    private UserAccount requireCreator(HttpServletRequest request) {
        return sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
    }

    private Long requireBrandId(HttpServletRequest request) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandProfile profile = accessService.findWorkspaceForUser(brandUser)
                .orElseGet(() -> portalBridgeService.ensureBrandProfileForUser(brandUser));
        return profile.getId();
    }

    // --- Creator Endpoints ---

    @GetMapping("/api/creator/campaigns/summary")
    public Map<String, Object> summary(HttpServletRequest request) {
        return service.getCreatorSummary(requireCreator(request));
    }

    @GetMapping("/api/creator/campaigns/discover")
    public List<Map<String, Object>> discover(
            HttpServletRequest request,
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "executionMode", required = false) String executionMode,
            @RequestParam(value = "compensationType", required = false) String compensationType,
            @RequestParam(value = "sort", required = false) String sort
    ) {
        return service.discoverCampaigns(requireCreator(request), q, category, executionMode, compensationType, sort);
    }

    @GetMapping("/api/creator/campaigns/{id}")
    public Map<String, Object> brief(@PathVariable("id") Long id, HttpServletRequest request) {
        return service.getCampaignBrief(requireCreator(request), id);
    }

    @PostMapping("/api/creator/campaigns/{id}/apply")
    public Map<String, Object> apply(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return service.applyToCampaign(requireCreator(request), id, body);
    }

    @GetMapping("/api/creator/applications")
    public List<Map<String, Object>> myApplications(HttpServletRequest request) {
        return service.listCreatorApplications(requireCreator(request));
    }

    @GetMapping("/api/creator/applications/{id}/messages")
    public List<Map<String, Object>> applicationMessages(@PathVariable("id") Long id, HttpServletRequest request) {
        return service.listApplicationMessages(requireCreator(request), id, false);
    }

    @PostMapping("/api/creator/applications/{id}/messages")
    public Map<String, Object> postMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return service.postApplicationMessage(requireCreator(request), id, body);
    }

    @PostMapping("/api/creator/applications/{id}/sign-agreement")
    public Map<String, Object> signAgreement(@PathVariable("id") Long id, HttpServletRequest request) {
        return service.signAgreement(requireCreator(request), id);
    }

    @PostMapping("/api/creator/applications/{id}/submissions")
    public Map<String, Object> submitDraft(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return service.submitDraft(requireCreator(request), id, body);
    }

    @PostMapping("/api/creator/submissions/{id}/live-link")
    public Map<String, Object> submitLiveLink(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return service.submitLiveLink(requireCreator(request), id, body);
    }

    @GetMapping("/api/creator/payouts")
    public List<Map<String, Object>> payouts(HttpServletRequest request) {
        return service.listCreatorPayouts(requireCreator(request));
    }

    // --- Brand Sync Endpoints ---

    @GetMapping("/api/brand/creator-campaigns")
    public Map<String, Object> brandWorkspace(HttpServletRequest request) {
        return service.getBrandCampaignWorkspace(requireBrandId(request));
    }

    @PatchMapping("/api/brand/applications/{id}/status")
    public Map<String, Object> updateApplicationStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return service.updateApplicationStatusByBrand(requireBrandId(request), id, body);
    }

    @PatchMapping("/api/brand/submissions/{id}/review")
    public Map<String, Object> reviewSubmission(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        return service.reviewSubmissionByBrand(requireBrandId(request), id, body);
    }

    @PatchMapping("/api/brand/payouts/{id}/pay")
    public Map<String, Object> markPayoutPaid(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        return service.markPayoutPaidByBrand(requireBrandId(request), id, body != null ? body : Map.of());
    }
}
