package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.InfluencerBrandPromotionService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/influencer/promotions")
public class InfluencerBrandPromotionController {

    private final SessionAuthService sessionAuthService;
    private final InfluencerBrandPromotionService service;

    public InfluencerBrandPromotionController(
            SessionAuthService sessionAuthService,
            InfluencerBrandPromotionService service
    ) {
        this.sessionAuthService = sessionAuthService;
        this.service = service;
    }

    private UserAccount requireCreator(HttpServletRequest request) {
        return sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR);
    }

    @GetMapping("/summary")
    public Map<String, Object> summary(HttpServletRequest request) {
        return service.getDashboardSummary(requireCreator(request));
    }

    @GetMapping("/campaigns")
    public List<Map<String, Object>> linkedCampaigns(HttpServletRequest request) {
        return service.listLinkedCampaignOptions(requireCreator(request));
    }

    @GetMapping
    public List<Map<String, Object>> list(
            HttpServletRequest request,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "platform", required = false) String platform
    ) {
        return service.listPromotions(requireCreator(request), status, platform);
    }

    @PostMapping
    public Map<String, Object> create(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        return service.createPromotion(requireCreator(request), body);
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body
    ) {
        return service.updatePromotion(requireCreator(request), id, body);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(HttpServletRequest request, @PathVariable("id") Long id) {
        return service.deletePromotion(requireCreator(request), id);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(
            HttpServletRequest request,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "kind", required = false, defaultValue = "media") String kind
    ) {
        requireCreator(request);
        return service.uploadMedia(file, kind);
    }

    @PostMapping("/{id}/submit")
    public Map<String, Object> submitForApproval(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        return service.submitForApproval(requireCreator(request), id, body);
    }

    @PostMapping("/{id}/schedule")
    public Map<String, Object> schedule(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body
    ) {
        String scheduledAt = body.get("scheduledAt") == null ? "" : String.valueOf(body.get("scheduledAt"));
        return service.schedulePromotion(requireCreator(request), id, scheduledAt);
    }

    @PostMapping("/{id}/publish")
    public Map<String, Object> publish(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body
    ) {
        String livePostUrl = body.get("livePostUrl") == null ? "" : String.valueOf(body.get("livePostUrl"));
        return service.markPublished(requireCreator(request), id, livePostUrl);
    }

    @PutMapping("/{id}/metrics")
    public Map<String, Object> updateMetrics(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body
    ) {
        return service.updateMetrics(requireCreator(request), id, body);
    }

    @GetMapping("/handles")
    public List<Map<String, Object>> listHandles(HttpServletRequest request) {
        return service.listHandles(requireCreator(request));
    }

    @PostMapping("/handles")
    public Map<String, Object> createHandle(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        return service.saveHandle(requireCreator(request), null, body);
    }

    @PutMapping("/handles/{id}")
    public Map<String, Object> updateHandle(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body
    ) {
        return service.saveHandle(requireCreator(request), id, body);
    }

    @DeleteMapping("/handles/{id}")
    public Map<String, Object> deleteHandle(HttpServletRequest request, @PathVariable("id") Long id) {
        return service.deleteHandle(requireCreator(request), id);
    }

    @GetMapping("/handles/oauth-status")
    public Map<String, Object> oauthStatus(
            HttpServletRequest request,
            @RequestParam(value = "platform", required = false, defaultValue = "INSTAGRAM") String platform
    ) {
        requireCreator(request);
        return service.getOAuthHookStatus(platform);
    }

    @GetMapping("/analytics")
    public Map<String, Object> analytics(HttpServletRequest request) {
        return service.getAnalytics(requireCreator(request));
    }

    @GetMapping("/earnings")
    public Map<String, Object> earnings(HttpServletRequest request) {
        return service.getEarnings(requireCreator(request));
    }
}
