package com.talentplatform.brand.controller;

import com.example.demo.service.BrandPromotionService;
import com.example.demo.service.InfluencerBrandPromotionService;
import com.talentplatform.brand.enums.WorkspaceRole;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/brand/{brandId}/promotions")
public class BrandPromotionController {

    private final WorkspaceAccessService accessService;
    private final BrandPromotionService brandPromotionService;
    private final InfluencerBrandPromotionService influencerPromotionService;

    public BrandPromotionController(
            WorkspaceAccessService accessService,
            BrandPromotionService brandPromotionService,
            InfluencerBrandPromotionService influencerPromotionService
    ) {
        this.accessService = accessService;
        this.brandPromotionService = brandPromotionService;
        this.influencerPromotionService = influencerPromotionService;
    }

    @GetMapping("/creators")
    public List<Map<String, Object>> listCreators(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "q", required = false, defaultValue = "") String q,
            @RequestParam(value = "niche", required = false, defaultValue = "") String niche,
            @RequestParam(value = "followerTier", required = false, defaultValue = "ALL") String followerTier,
            @RequestParam(value = "language", required = false, defaultValue = "") String language,
            @RequestParam(value = "professionalType", required = false, defaultValue = "ALL") String professionalType,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return brandPromotionService.listCreators(q, niche, followerTier, language, professionalType);
    }

    // ==================== INFLUENCER CONTENT REVIEWS & PAYOUTS ====================

    @GetMapping("/content/summary")
    public Map<String, Object> contentSummary(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return influencerPromotionService.getBrandContentSummary(brandId);
    }

    @GetMapping("/content")
    public List<Map<String, Object>> listBrandContent(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "status", required = false, defaultValue = "ALL") String status,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return influencerPromotionService.listBrandSubmittedPromotions(brandId, status);
    }

    @PostMapping("/content/{promoId}/approve")
    public Map<String, Object> approveContent(
            @PathVariable("brandId") Long brandId,
            @PathVariable("promoId") Long promoId,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        return influencerPromotionService.approveByBrand(brandId, promoId, membership.user());
    }

    @PostMapping("/content/{promoId}/request-changes")
    public Map<String, Object> requestContentChanges(
            @PathVariable("brandId") Long brandId,
            @PathVariable("promoId") Long promoId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        String feedback = body != null ? body.getOrDefault("feedback", body.getOrDefault("notes", "")) : "";
        return influencerPromotionService.requestChangesByBrand(brandId, promoId, membership.user(), feedback);
    }

    @PostMapping("/content/{promoId}/reject")
    public Map<String, Object> rejectContent(
            @PathVariable("brandId") Long brandId,
            @PathVariable("promoId") Long promoId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        String reason = body != null ? body.getOrDefault("reason", body.getOrDefault("feedback", "")) : "";
        return influencerPromotionService.rejectByBrand(brandId, promoId, membership.user(), reason);
    }

    @PostMapping("/content/{promoId}/release-payout")
    public Map<String, Object> releaseContentPayout(
            @PathVariable("brandId") Long brandId,
            @PathVariable("promoId") Long promoId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        return influencerPromotionService.releasePayoutByBrand(brandId, promoId, membership.user(), body != null ? body : Map.of());
    }

    @GetMapping("/past-collaborators")
    public List<Map<String, Object>> pastCollaborators(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return influencerPromotionService.getPastCollaboratorsForBrand(brandId);
    }

    @GetMapping("/reviews/eligible")
    public List<Map<String, Object>> eligibleReviews(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return influencerPromotionService.getEligibleCollaborationsToReview(brandId);
    }

    @GetMapping("/invoices")
    public List<Map<String, Object>> promotionInvoices(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return influencerPromotionService.getBrandPromotionInvoices(brandId);
    }

    @GetMapping("/analytics")
    public Map<String, Object> promotionAnalytics(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return influencerPromotionService.getBrandPromotionAnalytics(brandId);
    }

    @GetMapping("/requests")
    public List<Map<String, Object>> listRequests(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId);
        return brandPromotionService.listBrandRequests(brandId);
    }

    @PostMapping("/requests")
    public ResponseEntity<Map<String, Object>> sendRequest(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        return ResponseEntity.status(HttpStatus.CREATED).body(brandPromotionService.sendPromotionRequest(brandId, body));
    }

    @PostMapping("/requests/{id}/request-revision")
    public Map<String, Object> requestRevision(
            @PathVariable("brandId") Long brandId,
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        String notes = body != null ? body.getOrDefault("revisionNotes", body.getOrDefault("notes", "")) : "";
        return brandPromotionService.requestRevision(brandId, id, notes);
    }

    @PostMapping("/requests/{id}/approve-release")
    public Map<String, Object> approveAndRelease(
            @PathVariable("brandId") Long brandId,
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        return brandPromotionService.approveAndReleasePayment(brandId, id, body != null ? body : Map.of());
    }

    @PostMapping("/requests/{id}/complete")
    public Map<String, Object> complete(
            @PathVariable("brandId") Long brandId,
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.ADMIN);
        return brandPromotionService.logReachAndComplete(brandId, id, body != null ? body : Map.of());
    }
}
