package com.example.demo.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.ActorConnectionService;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ActorConnectionController {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final ActorConnectionService actorConnectionService;

    public ActorConnectionController(
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService,
            ActorConnectionService actorConnectionService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.actorConnectionService = actorConnectionService;
    }

    // ==================== PRODUCTION HOUSE SIDE ====================

    @GetMapping("/api/production-house/actor-connections/actors")
    public List<Map<String, Object>> exploreActors(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String roleType,
            @RequestParam(required = false) Integer minAge,
            @RequestParam(required = false) Integer maxAge,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String experience,
            @RequestParam(required = false) Boolean verified,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        verificationService.requireForUser(user);
        return actorConnectionService.exploreActors(q, roleType, minAge, maxAge, language, location, experience, verified);
    }

    @GetMapping("/api/production-house/actor-connections")
    public List<Map<String, Object>> listPhActorConnections(
            @RequestParam(required = false) String status,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return actorConnectionService.listForProductionHouse(ph, status);
    }

    @GetMapping("/api/production-house/actor-connections/confirmed")
    public List<Map<String, Object>> listConfirmedActors(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return actorConnectionService.listForProductionHouse(ph, "HIRED");
    }

    @PostMapping("/api/production-house/actor-connections")
    public ResponseEntity<Map<String, Object>> sendConnectionRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(actorConnectionService.sendConnectionRequest(ph, body != null ? body : Map.of()));
    }

    @PostMapping("/api/production-house/actor-connections/{id}/audition")
    public Map<String, Object> scheduleAudition(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return actorConnectionService.scheduleAudition(ph, id, body != null ? body : Map.of());
    }

    @PostMapping("/api/production-house/actor-connections/{id}/decision")
    public Map<String, Object> decideAfterAudition(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return actorConnectionService.decideAfterAudition(
                ph, id, body != null ? body.get("decision") : "", body != null ? body.get("note") : "");
    }

    // ==================== ACTOR / PROFESSIONAL SIDE ====================

    @GetMapping("/api/actor/connections")
    public List<Map<String, Object>> listActorConnections(HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return actorConnectionService.listForActor(actor);
    }

    @PostMapping("/api/actor/connections/{id}/respond")
    public Map<String, Object> respondAsActor(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return actorConnectionService.respondAsActor(
                actor, id, body != null ? body.get("action") : "", body != null ? body.get("note") : "");
    }
}
