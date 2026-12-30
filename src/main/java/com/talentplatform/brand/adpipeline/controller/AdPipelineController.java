package com.talentplatform.brand.adpipeline.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.adpipeline.model.AdCampaignRequest;
import com.talentplatform.brand.adpipeline.model.AdRateCard;
import com.talentplatform.brand.adpipeline.service.AdPipelineService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class AdPipelineController {

    private final AdPipelineService adPipelineService;
    private final SessionAuthService sessionAuthService;
    private final WorkspaceAccessService accessService;
    private final BrandProfileRepository brandProfileRepository;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public AdPipelineController(AdPipelineService adPipelineService,
                                SessionAuthService sessionAuthService,
                                WorkspaceAccessService accessService,
                                BrandProfileRepository brandProfileRepository) {
        this.adPipelineService = adPipelineService;
        this.sessionAuthService = sessionAuthService;
        this.accessService = accessService;
        this.brandProfileRepository = brandProfileRepository;
    }

    // ==================== SHARED REAL-TIME RATE CARD ENDPOINTS ====================

    @GetMapping("/api/ads/rate-card")
    public Map<String, Object> getSharedRateCard() {
        return adPipelineService.toRateCardResponse(adPipelineService.getOrCreateRateCard());
    }

    @PostMapping("/api/ads/rate-card")
    public Map<String, Object> saveSharedRateCard(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String name = admin.getFullName() != null && !admin.getFullName().isBlank() ? admin.getFullName() : admin.getEmail();
        return adPipelineService.toRateCardResponse(adPipelineService.updateRateCard(body, name));
    }

    // ==================== ADMIN ENDPOINTS ====================

    @GetMapping("/api/admin/ad-pipeline/rate-card")
    public Map<String, Object> getAdminRateCard(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return adPipelineService.toRateCardResponse(adPipelineService.getOrCreateRateCard());
    }

    @PutMapping("/api/admin/ad-pipeline/rate-card")
    public Map<String, Object> updateAdminRateCard(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String name = admin.getFullName() != null && !admin.getFullName().isBlank() ? admin.getFullName() : admin.getEmail();
        return adPipelineService.toRateCardResponse(adPipelineService.updateRateCard(body, name));
    }

    @GetMapping("/api/admin/ad-pipeline/overview")
    public Map<String, Object> getAdminOverview(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return adPipelineService.getAdminOverview();
    }

    @GetMapping("/api/admin/ad-pipeline/requests")
    public List<java.util.Map<String, Object>> listAdminRequests(@RequestParam(required = false, defaultValue = "ALL") String status,
                                                                 HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        List<AdCampaignRequest> list = adPipelineService.listAdminRequests(status);
        Map<Long, BrandProfile> brands = new java.util.HashMap<>();
        brandProfileRepository.findAll().forEach(bp -> {
            if (bp.getId() != null) brands.put(bp.getId(), bp);
        });
        return list.stream().map(r -> {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("requestCode", r.getRequestCode());
            m.put("brandId", r.getBrandId());
            m.put("brandCompanyName", r.getBrandCompanyName());
            m.put("brandEmail", r.getBrandEmail());
            BrandProfile bp = r.getBrandId() != null ? brands.get(r.getBrandId()) : null;
            m.put("brandLogoUrl", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
            m.put("brandAbout", bp != null && bp.getAboutCompany() != null ? bp.getAboutCompany() : "");
            m.put("brandIndustry", bp != null && bp.getIndustryCategory() != null ? bp.getIndustryCategory() : "");
            m.put("campaignTitle", r.getCampaignTitle());
            m.put("adChannel", r.getAdChannel());
            m.put("placementSlot", r.getPlacementSlot());
            m.put("billingModel", r.getBillingModel());
            m.put("preferredTimeShift", r.getPreferredTimeShift());
            m.put("targetImpressions", r.getTargetImpressions());
            m.put("quantity", r.getQuantity());
            m.put("startDate", r.getStartDate());
            m.put("endDate", r.getEndDate());
            m.put("durationSeconds", r.getDurationSeconds());
            m.put("unitRateInr", r.getUnitRateInr());
            m.put("baseAmountInr", r.getBaseAmountInr());
            m.put("adminQuotedPriceInr", r.getAdminQuotedPriceInr());
            m.put("includeGst", r.getIncludeGst());
            m.put("gstAmountInr", r.getGstAmountInr());
            m.put("totalFeeInr", r.getTotalFeeInr());
            m.put("mediaUrl", r.getMediaUrl());
            m.put("ctaText", r.getCtaText());
            m.put("destinationUrl", r.getDestinationUrl());
            m.put("status", r.getStatus());
            m.put("rejectionReason", r.getRejectionReason());
            m.put("impressions", r.getImpressions());
            m.put("completedViews", r.getCompletedViews());
            m.put("clicks", r.getClicks());
            m.put("razorpayPaymentId", r.getRazorpayPaymentId());
            m.put("razorpayOrderId", r.getRazorpayOrderId());
            m.put("brandGstin", r.getBrandGstin());
            m.put("paidAt", r.getPaidAt());
            m.put("quotedAt", r.getQuotedAt());
            m.put("createdAt", r.getCreatedAt());
            m.put("updatedAt", r.getUpdatedAt());
            return m;
        }).toList();
    }

    @PostMapping("/api/admin/ad-pipeline/requests/{id}/approve")
    public AdCampaignRequest approveRequest(@PathVariable("id") Long id,
                                            @RequestBody(required = false) Map<String, Object> body,
                                            HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return adPipelineService.approveAndSendQuote(id, body);
    }

    @PostMapping("/api/admin/ad-pipeline/requests/{id}/reject")
    public AdCampaignRequest rejectRequest(@PathVariable("id") Long id,
                                           @RequestBody Map<String, String> body,
                                           HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        String reason = body == null ? "" : body.getOrDefault("reason", "");
        return adPipelineService.rejectRequest(id, reason);
    }

    // ==================== BRAND ENDPOINTS ====================

    private BrandProfile requireBrand(HttpServletRequest request, Long brandId) {
        try {
            return accessService.requireModulePermission(request, brandId, "CAMPAIGN_POST", "view").brand();
        } catch (Exception ex) {
            UserAccount user = sessionAuthService.requireUser(request, UserRole.BRAND);
            return brandProfileRepository.findById(brandId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand profile not found for user " + user.getEmail()));
        }
    }

    @GetMapping("/api/v1/brand/{brandId}/ad-pipeline/rate-card")
    public Map<String, Object> getBrandRateCard(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        requireBrand(request, brandId);
        return adPipelineService.toRateCardResponse(adPipelineService.getOrCreateRateCard());
    }

    @GetMapping("/api/v1/brand/{brandId}/ad-pipeline/requests")
    public List<AdCampaignRequest> listBrandRequests(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        requireBrand(request, brandId);
        return adPipelineService.listBrandRequests(brandId);
    }

    @GetMapping("/api/v1/brand/{brandId}/ad-pipeline/kpis")
    public Map<String, Object> getBrandKpis(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        requireBrand(request, brandId);
        return adPipelineService.getBrandKpis(brandId);
    }

    @PostMapping("/api/v1/brand/{brandId}/ad-pipeline/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public AdCampaignRequest submitBrandRequest(@PathVariable("brandId") Long brandId,
                                                @RequestBody Map<String, Object> body,
                                                HttpServletRequest request) {
        BrandProfile brand = requireBrand(request, brandId);
        return adPipelineService.submitRequest(brand, body);
    }

    @PostMapping("/api/v1/brand/{brandId}/ad-pipeline/upload")
    public Map<String, String> uploadCreative(@PathVariable("brandId") Long brandId,
                                              @RequestParam("file") MultipartFile file,
                                              HttpServletRequest request) {
        requireBrand(request, brandId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select an image or MP4 video file.");
        }
        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "creative.bin";
        String safe = original.replaceAll("[^A-Za-z0-9._-]", "_");
        String stored = UUID.randomUUID().toString().substring(0, 8) + "_" + safe;
        try {
            Path dir = Paths.get(uploadDir, "ad-pipeline").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Path target = dir.resolve(stored);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return Map.of("url", "/uploads/ad-pipeline/" + stored, "fileName", stored);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save creative file: " + ex.getMessage());
        }
    }

    @PostMapping("/api/v1/brand/{brandId}/ad-pipeline/requests/{id}/razorpay-confirm")
    public AdCampaignRequest confirmRazorpayPayment(@PathVariable("brandId") Long brandId,
                                                      @PathVariable("id") Long id,
                                                      @RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest request) {
        requireBrand(request, brandId);
        return adPipelineService.confirmRazorpayPayment(brandId, id, body);
    }

    @PostMapping("/api/v1/brand/{brandId}/ad-pipeline/requests/{id}/pay-confirm")
    public AdCampaignRequest payAndGoLive(@PathVariable("brandId") Long brandId,
                                          @PathVariable("id") Long id,
                                          HttpServletRequest request) {
        requireBrand(request, brandId);
        return adPipelineService.payAndGoLive(brandId, id);
    }

    @PostMapping("/api/v1/brand/{brandId}/ad-pipeline/requests/{id}/pause")
    public AdCampaignRequest pauseBrandRequest(@PathVariable("brandId") Long brandId,
                                               @PathVariable("id") Long id,
                                               HttpServletRequest request) {
        requireBrand(request, brandId);
        return adPipelineService.setPausedByBrand(brandId, id, true);
    }

    @PostMapping("/api/v1/brand/{brandId}/ad-pipeline/requests/{id}/renew")
    @ResponseStatus(HttpStatus.CREATED)
    public AdCampaignRequest renewBrandRequest(@PathVariable("brandId") Long brandId,
                                               @PathVariable("id") Long id,
                                               @RequestBody Map<String, Object> body,
                                               HttpServletRequest request) {
        BrandProfile brand = requireBrand(request, brandId);
        return adPipelineService.renewRequest(brand, id, body);
    }

    @PostMapping("/api/v1/brand/{brandId}/ad-pipeline/requests/{id}/resume")
    public AdCampaignRequest resumeBrandRequest(@PathVariable("brandId") Long brandId,
                                                @PathVariable("id") Long id,
                                                HttpServletRequest request) {
        requireBrand(request, brandId);
        return adPipelineService.setPausedByBrand(brandId, id, false);
    }

    // ==================== PUBLIC AD SERVING & TRACKING ====================

    @GetMapping("/api/public/ads/rate-card")
    public Map<String, Object> getPublicRateCard() {
        return adPipelineService.toRateCardResponse(adPipelineService.getOrCreateRateCard());
    }

    @GetMapping("/api/public/ads/serve")
    public List<Map<String, Object>> serveAds(@RequestParam(required = false) String channel,
                                              @RequestParam(required = false) String slot,
                                              @RequestParam(required = false, defaultValue = "6") int limit) {
        return adPipelineService.serveActiveAds(channel, slot, limit);
    }

    @PostMapping("/api/public/ads/{id}/track")
    public Map<String, Object> trackAdEvent(@PathVariable("id") Long id, @RequestBody Map<String, String> body) {
        String event = body == null ? "" : body.getOrDefault("event", "");
        return adPipelineService.trackEvent(id, event);
    }
}
