package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CastingPortalBridgeService;
import com.example.demo.service.MoviePromotionService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard/movie-promotions")
public class CastingMoviePromotionController {

    private final SessionAuthHelper authHelper;
    private final SessionAuthService sessionAuthService;
    private final CastingPortalBridgeService castingPortalBridgeService;
    private final MoviePromotionService moviePromotionService;

    public CastingMoviePromotionController(
            SessionAuthHelper authHelper,
            SessionAuthService sessionAuthService,
            CastingPortalBridgeService castingPortalBridgeService,
            MoviePromotionService moviePromotionService
    ) {
        this.authHelper = authHelper;
        this.sessionAuthService = sessionAuthService;
        this.castingPortalBridgeService = castingPortalBridgeService;
        this.moviePromotionService = moviePromotionService;
    }

    @GetMapping("/influencers")
    public List<Map<String, Object>> influencers(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String niche,
            @RequestParam(required = false) String followerTier,
            @RequestParam(required = false) BigDecimal minEngagement,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String professionalType,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session, false);
        List<Map<String, Object>> list = moviePromotionService.listInfluencers(q, niche, followerTier, minEngagement, language, professionalType);
        boolean isPh = sessionAuthService.getCurrentUser(request)
                .map(u -> u.getRole() == UserRole.PRODUCTION_HOUSE || u.getRole() == UserRole.ADMIN).orElse(false);
        if (!isPh && !authHelper.hasActivePass(company)) {
            return list.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return list;
    }

    @GetMapping("/campaigns")
    public List<Map<String, Object>> campaigns(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return moviePromotionService.listCompanyCampaigns(company);
    }

    @PostMapping("/campaigns")
    public ResponseEntity<Map<String, Object>> createCampaign(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return ResponseEntity.status(HttpStatus.CREATED).body(moviePromotionService.createCampaign(company, body));
    }

    @PostMapping("/campaigns/{campaignId}/invite")
    public ResponseEntity<Map<String, Object>> inviteToCampaign(
            @PathVariable("campaignId") Long campaignId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return ResponseEntity.status(HttpStatus.CREATED).body(moviePromotionService.inviteInfluencersToCampaign(company, campaignId, body));
    }

    @GetMapping("/requests")
    public List<Map<String, Object>> requests(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        List<Map<String, Object>> list = moviePromotionService.listCompanyRequests(company);
        if (!authHelper.hasActivePass(company)) {
            return list.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return list;
    }

    @PostMapping("/requests")
    public ResponseEntity<Map<String, Object>> sendRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return ResponseEntity.status(HttpStatus.CREATED).body(moviePromotionService.sendPromotionRequest(company, body));
    }

    @DeleteMapping("/requests/{id}")
    public Map<String, Object> undoRequest(
            @PathVariable("id") Long id,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return moviePromotionService.undoPromotionRequest(company, id);
    }

    @PostMapping("/requests/{id}/request-revision")
    public Map<String, Object> requestRevision(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        String notes = body != null ? body.getOrDefault("revisionNotes", body.getOrDefault("notes", "")) : "";
        return moviePromotionService.requestRevision(company, id, notes);
    }

    @PostMapping("/requests/{id}/approve-release")
    public Map<String, Object> approveAndRelease(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return moviePromotionService.approveAndReleasePayment(company, id, body != null ? body : Map.of());
    }

    @PostMapping("/requests/{id}/log-reach")
    public Map<String, Object> logReach(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return moviePromotionService.logReachAndComplete(company, id, body != null ? body : Map.of());
    }

    private CastingCompany requireCastingCompany(HttpServletRequest request, HttpSession session) {
        return requireCastingCompany(request, session, true);
    }

    private CastingCompany requireCastingCompany(HttpServletRequest request, HttpSession session, boolean requirePaidPass) {
        CastingCompany c;
        // Support Production House users reusing the exact Movie Promotion / Influencer module
        UserAccount phUser = sessionAuthService.getCurrentUser(request)
                .filter(u -> u.getRole() == UserRole.PRODUCTION_HOUSE || u.getRole() == UserRole.ADMIN)
                .orElse(null);
        if (phUser != null) {
            return castingPortalBridgeService.resolveOrCreateCastingCompany(phUser);
        }
        if (session != null && SessionAuthHelper.ROLE_COMPANY.equals(session.getAttribute(SessionAuthHelper.SESSION_ROLE))) {
            c = requirePaidPass ? authHelper.requirePaidDashboardCompany(session) : authHelper.requireDashboardCompany(session);
            authHelper.requireCompanyOwner(session);
            return c;
        }
        UserAccount castingUser = sessionAuthService.requireUser(request, UserRole.CASTING);
        c = castingPortalBridgeService.resolveOrCreateCastingCompany(castingUser);
        if (requirePaidPass) {
            authHelper.assertActivePass(c);
        }
        return c;
    }
}
