package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.service.AutoMatchedPromotionService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
public class AutoMatchedPromotionController {

    private final AutoMatchedPromotionService service;
    private final SessionAuthService sessionAuthService;

    public AutoMatchedPromotionController(AutoMatchedPromotionService service, SessionAuthService sessionAuthService) {
        this.service = service;
        this.sessionAuthService = sessionAuthService;
    }

    // ==================== PRODUCTION HOUSE ENDPOINTS ====================

    @PostMapping(value = "/api/production-house/promo-posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> createPost(
            @RequestParam("movieTitle") String movieTitle,
            @RequestParam(value = "promotionStage", defaultValue = "Teaser Launch") String promotionStage,
            @RequestParam(value = "eventDate", required = false) String eventDate,
            @RequestParam(value = "eventTime", required = false) String eventTime,
            @RequestParam(value = "venue", required = false) String venue,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "minFollowers", defaultValue = "0") int minFollowers,
            @RequestParam(value = "minAvgLikes", defaultValue = "0") int minAvgLikes,
            @RequestParam(value = "minPosts", defaultValue = "0") int minPosts,
            @RequestParam(value = "targetLanguage", required = false) String targetLanguage,
            @RequestParam(value = "targetRole", defaultValue = "ALL") String targetRole,
            @RequestParam(value = "poster", required = false) MultipartFile poster,
            @RequestParam(value = "eventPhotos", required = false) List<MultipartFile> eventPhotos,
            HttpServletRequest request,
            HttpSession session
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        return service.createAndPublishPost(
                user, movieTitle, promotionStage, eventDate, eventTime, venue, description,
                minFollowers, minAvgLikes, minPosts, targetLanguage, targetRole, poster, eventPhotos
        );
    }

    @GetMapping("/api/production-house/promo-posts")
    public List<Map<String, Object>> listPhPosts(HttpServletRequest request, HttpSession session) {
        UserAccount user = sessionAuthService.requireUser(request);
        return service.listPostsForPh(user);
    }

    @PatchMapping("/api/production-house/promo-posts/{postId}/status")
    public Map<String, Object> updatePostStatus(
            @PathVariable("postId") Long postId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        return service.updatePostStatus(user, postId, body != null ? body.get("status") : "PUBLISHED");
    }

    @GetMapping("/api/production-house/promo-posts/incoming-requests")
    public List<Map<String, Object>> listIncoming(
            @RequestParam(value = "postId", required = false) Long postId,
            HttpServletRequest request,
            HttpSession session
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        return service.listIncomingApplicationsForPh(user, postId);
    }

    @PostMapping("/api/production-house/promo-posts/applications/{appId}/confirm")
    public Map<String, Object> confirmApp(@PathVariable("appId") Long appId, HttpServletRequest request, HttpSession session) {
        return service.confirmApplication(sessionAuthService.requireUser(request), appId);
    }

    @PostMapping("/api/production-house/promo-posts/applications/{appId}/decline")
    public Map<String, Object> declineApp(@PathVariable("appId") Long appId, HttpServletRequest request, HttpSession session) {
        return service.declineApplication(sessionAuthService.requireUser(request), appId);
    }

    @GetMapping("/api/production-house/promo-posts/confirmed")
    public List<Map<String, Object>> listConfirmedPh(HttpServletRequest request, HttpSession session) {
        return service.listConfirmedForPh(sessionAuthService.requireUser(request));
    }

    @PostMapping("/api/production-house/promo-posts/applications/{appId}/lock-fee")
    public Map<String, Object> lockFee(
            @PathVariable("appId") Long appId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        BigDecimal amt = body != null && body.get("amountInr") != null
                ? new BigDecimal(String.valueOf(body.get("amountInr")))
                : BigDecimal.ZERO;
        return service.lockAgreedFee(sessionAuthService.requireUser(request), appId, amt);
    }

    @PostMapping("/api/production-house/promo-posts/applications/{appId}/razorpay-order")
    public Map<String, Object> createOrder(@PathVariable("appId") Long appId, HttpServletRequest request, HttpSession session) {
        return service.createRazorpayOrder(sessionAuthService.requireUser(request), appId);
    }

    @PostMapping("/api/production-house/promo-posts/applications/{appId}/verify-payment")
    public Map<String, Object> verifyPayment(
            @PathVariable("appId") Long appId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return service.verifyRazorpayPayment(sessionAuthService.requireUser(request), appId, body != null ? body : Map.of());
    }

    @PostMapping("/api/production-house/promo-posts/applications/{appId}/release-payout")
    public Map<String, Object> releasePayout(@PathVariable("appId") Long appId, HttpServletRequest request, HttpSession session) {
        return service.approveAndReleasePayout(sessionAuthService.requireUser(request), appId);
    }

    // ==================== PROFESSIONAL (ACTOR/INFLUENCER) ENDPOINTS ====================

    @GetMapping("/api/professional/promo-posts/published")
    public List<Map<String, Object>> listPublished(HttpServletRequest request, HttpSession session) {
        return service.listPublishedRequestsForProfessional(sessionAuthService.requireUser(request));
    }

    @PostMapping("/api/professional/promo-posts/{postId}/apply")
    public Map<String, Object> apply(
            @PathVariable("postId") Long postId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        String pitch = body != null ? body.getOrDefault("pitchNote", "") : "";
        return service.applyToPost(sessionAuthService.requireUser(request), postId, pitch);
    }

    @GetMapping("/api/professional/promo-posts/confirmed")
    public List<Map<String, Object>> listConfirmedProf(HttpServletRequest request, HttpSession session) {
        return service.listConfirmedForProfessional(sessionAuthService.requireUser(request));
    }

    @PostMapping("/api/professional/promo-posts/applications/{appId}/submit-proof")
    public Map<String, Object> submitProof(
            @PathVariable("appId") Long appId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        return service.submitProofLink(sessionAuthService.requireUser(request), appId, body != null ? body.get("proofUrl") : "");
    }

    // ==================== SHARED AGREEMENT & MESSAGING ====================

    @PostMapping("/api/promo-posts/applications/{appId}/sign-agreement")
    public Map<String, Object> signAgreement(@PathVariable("appId") Long appId, HttpServletRequest request, HttpSession session) {
        return service.signAgreement(sessionAuthService.requireUser(request), appId);
    }

    @GetMapping("/api/promo-posts/applications/{appId}/messages")
    public List<Map<String, Object>> listMessages(
            @PathVariable("appId") Long appId,
            @RequestParam(value = "threadType", defaultValue = "DISCUSSION") String threadType,
            HttpServletRequest request,
            HttpSession session
    ) {
        return service.listMessages(sessionAuthService.requireUser(request), appId, threadType);
    }

    @PostMapping("/api/promo-posts/applications/{appId}/messages")
    public Map<String, Object> sendMessage(
            @PathVariable("appId") Long appId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        String tt = body != null ? body.getOrDefault("threadType", "DISCUSSION") : "DISCUSSION";
        String msg = body != null ? body.getOrDefault("body", "") : "";
        return service.sendMessage(sessionAuthService.requireUser(request), appId, tt, msg);
    }
}
