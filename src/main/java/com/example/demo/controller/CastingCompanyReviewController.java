package com.example.demo.controller;

import com.example.demo.service.CastingCompanyReviewService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class CastingCompanyReviewController {

    private final CastingCompanyReviewService reviewService;
    private final SessionAuthHelper authHelper;

    public CastingCompanyReviewController(CastingCompanyReviewService reviewService,
                                        SessionAuthHelper authHelper) {
        this.reviewService = reviewService;
        this.authHelper = authHelper;
    }

    // ==================== PUBLIC LANDING PAGE (READ-ONLY SHOWCASE FOR NEW VISITORS) ====================

    @GetMapping("/public/casting-reviews")
    public Map<String, Object> listPublicReviews(@RequestParam(value = "q", required = false) String q) {
        return reviewService.getPublicWebsiteReviews(q);
    }

    // ==================== STUDIO DASHBOARD WEBSITE REVIEWS ====================

    @GetMapping("/dashboard/company-reviews")
    public Map<String, Object> getStudioWorkspace(HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return reviewService.getStudioWebsiteReviewWorkspace(company);
    }

    @PostMapping("/dashboard/company-reviews")
    public ResponseEntity<Map<String, Object>> createReview(
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.createWebsiteReview(company, body));
    }

    @PutMapping("/dashboard/company-reviews/{id}")
    public Map<String, Object> updateReview(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return reviewService.updateWebsiteReview(company, id, body);
    }

    @PatchMapping("/dashboard/company-reviews/{id}/publish")
    public Map<String, Object> togglePublished(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return reviewService.togglePublished(company, id);
    }

    @DeleteMapping("/dashboard/company-reviews/{id}")
    public Map<String, Boolean> deleteReview(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        reviewService.deleteWebsiteReview(company, id);
        return Map.of("deleted", true);
    }
}
