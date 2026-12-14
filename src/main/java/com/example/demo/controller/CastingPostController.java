package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.service.CastingPostService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CastingPostController {

    private final CastingPostService castingPostService;
    private final SessionAuthHelper authHelper;
    private final SessionAuthService sessionAuthService;

    public CastingPostController(CastingPostService castingPostService,
                                 SessionAuthHelper authHelper,
                                 SessionAuthService sessionAuthService) {
        this.castingPostService = castingPostService;
        this.authHelper = authHelper;
        this.sessionAuthService = sessionAuthService;
    }

    // ==================== CASTING STUDIO POST MANAGEMENT ====================

    @GetMapping("/dashboard/casting-posts")
    public List<Map<String, Object>> listPosts(HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return castingPostService.listPostsForCompany(company);
    }

    @PostMapping("/dashboard/casting-posts")
    public ResponseEntity<Map<String, Object>> createPost(
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return ResponseEntity.status(HttpStatus.CREATED).body(castingPostService.createPost(company, body));
    }

    @PutMapping("/dashboard/casting-posts/{id}")
    public Map<String, Object> updatePost(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return castingPostService.updatePost(company, id, body);
    }

    @PostMapping(value = "/dashboard/casting-posts/{id}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadMedia(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return castingPostService.uploadPostMedia(company, id, file);
    }

    @PostMapping(value = "/dashboard/casting-posts/{id}/background", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadBackground(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return castingPostService.uploadPostBackground(company, id, file);
    }

    @PostMapping("/dashboard/casting-posts/{id}/broadcast")
    public Map<String, Object> broadcastPost(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        String targets = body != null ? body.get("targetDashboards") : null;
        return castingPostService.broadcastPost(company, id, targets);
    }

    @PatchMapping("/dashboard/casting-posts/{id}/pin")
    public Map<String, Object> togglePin(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        return castingPostService.togglePinPost(company, id);
    }

    @DeleteMapping("/dashboard/casting-posts/{id}")
    public Map<String, Boolean> deletePost(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        castingPostService.deletePost(company, id);
        return Map.of("deleted", true);
    }

    // ==================== CROSS-DASHBOARD PROMOTIONAL FEED ====================

    @GetMapping("/platform/casting-posts")
    public List<Map<String, Object>> listPlatformCastingPosts(
            @RequestParam(value = "role", required = false) String role,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        return castingPostService.listPromotionalPostsForDashboard(user, role);
    }

    @PostMapping("/platform/casting-posts/{id}/like")
    public Map<String, Object> likePlatformCastingPost(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request);
        return castingPostService.likePost(id);
    }

    @PostMapping("/platform/casting-posts/{id}/comment")
    public Map<String, Object> commentPlatformCastingPost(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        return castingPostService.commentPost(user.getFullName(), id, body.get("comment"));
    }

    @PostMapping("/platform/casting-posts/{id}/review")
    public Map<String, Object> reviewPlatformCastingPost(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        Integer rating = body.get("rating") instanceof Number n ? n.intValue() : null;
        String comment = body.get("comment") != null ? String.valueOf(body.get("comment")) : null;
        return castingPostService.reviewPost(user.getFullName(), id, rating, comment);
    }
}
