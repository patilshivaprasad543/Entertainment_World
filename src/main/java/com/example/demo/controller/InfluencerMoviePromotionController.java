package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.MoviePromotionService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/influencer/movie-promotions", "/api/professional/movie-promotions"})
public class InfluencerMoviePromotionController {

    private final SessionAuthService sessionAuthService;
    private final MoviePromotionService moviePromotionService;

    public InfluencerMoviePromotionController(
            SessionAuthService sessionAuthService,
            MoviePromotionService moviePromotionService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.moviePromotionService = moviePromotionService;
    }

    @GetMapping
    public List<Map<String, Object>> listMyMoviePromotions(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return moviePromotionService.listInfluencerRequests(user);
    }

    @PostMapping("/{id}/respond")
    public Map<String, Object> respond(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return moviePromotionService.respondAsInfluencer(user, id, body.getOrDefault("action", body.getOrDefault("status", "")));
    }

    @PostMapping("/{id}/submit-deliverable")
    public Map<String, Object> submitDeliverable(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return moviePromotionService.submitDeliverableAsInfluencer(user, id, body);
    }

    @DeleteMapping("/{id}/video")
    public Map<String, Object> deletePromotionVideo(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.INFLUENCER, UserRole.ACTOR, UserRole.USER);
        return moviePromotionService.deletePromotionVideoAsInfluencer(user, id);
    }
}
