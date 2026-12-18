package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.BrandPromotionService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/influencer/brand-promotions", "/api/professional/brand-promotions"})
public class CreatorBrandPromotionController {

    private final SessionAuthService sessionAuthService;
    private final BrandPromotionService brandPromotionService;

    public CreatorBrandPromotionController(
            SessionAuthService sessionAuthService,
            BrandPromotionService brandPromotionService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.brandPromotionService = brandPromotionService;
    }

    @GetMapping
    public List<Map<String, Object>> listMyBrandPromotions(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return brandPromotionService.listCreatorRequests(user);
    }

    @PostMapping("/{id}/respond")
    public Map<String, Object> respond(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return brandPromotionService.respondAsCreator(user, id, body.getOrDefault("action", body.getOrDefault("status", "")));
    }

    @PostMapping("/{id}/submit-deliverable")
    public Map<String, Object> submitDeliverable(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return brandPromotionService.submitDeliverableAsCreator(user, id, body);
    }

    @DeleteMapping("/{id}/video")
    public Map<String, Object> deletePromotionVideo(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return brandPromotionService.deletePromotionVideoAsCreator(user, id);
    }
}
