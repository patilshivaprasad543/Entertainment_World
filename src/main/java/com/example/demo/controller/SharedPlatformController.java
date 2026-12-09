package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SharedPlatformService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/platform")
public class SharedPlatformController {

    private final SessionAuthService sessionAuthService;
    private final SharedPlatformService sharedService;

    public SharedPlatformController(SessionAuthService sessionAuthService, SharedPlatformService sharedService) {
        this.sessionAuthService = sessionAuthService;
        this.sharedService = sharedService;
    }

    // ==================== REVIEWS & RATINGS ====================

    @GetMapping("/reviews")
    public Map<String, Object> listReviews(
            HttpServletRequest request,
            @RequestParam("targetType") String targetType,
            @RequestParam("targetId") Long targetId) {
        sessionAuthService.requireUser(request);
        return sharedService.listReviews(targetType, targetId);
    }

    @GetMapping("/reviews/my")
    public List<Map<String, Object>> listMyReviews(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.listMyReviews(user);
    }

    @PostMapping("/reviews")
    public Map<String, Object> submitReview(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.submitReview(user, body);
    }

    // ==================== PROFILE & ACCOUNT PREFERENCES ====================

    @GetMapping("/profile")
    public Map<String, Object> getOwnProfile(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.getOwnProfile(user);
    }

    @PutMapping("/profile")
    public Map<String, Object> updateOwnProfile(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.updateOwnProfile(user, body);
    }
}
