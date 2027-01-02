package com.example.demo.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.InvestorConnectionService;
import com.example.demo.service.MainProductionHouseService;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
public class InvestorConnectionController {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final InvestorConnectionService connectionService;
    private final MainProductionHouseService mainPhService;

    public InvestorConnectionController(
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService,
            InvestorConnectionService connectionService,
            MainProductionHouseService mainPhService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.connectionService = connectionService;
        this.mainPhService = mainPhService;
    }

    // ==================== INVESTOR SIDE ====================

    @GetMapping("/api/investor/connections/production-houses")
    public List<Map<String, Object>> browseProductionHouses(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String stage,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return connectionService.browseVerifiedProductionHousesAndProjects(q, genre, stage);
    }

    @GetMapping("/api/investor/connections")
    public List<Map<String, Object>> listInvestorConnections(HttpServletRequest request) {
        UserAccount investor = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return connectionService.listForInvestor(investor);
    }

    @PostMapping("/api/investor/connections")
    public ResponseEntity<Map<String, Object>> createInvestorRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount investor = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(connectionService.createInvestorToPhRequest(investor, body != null ? body : Map.of()));
    }

    @PostMapping("/api/investor/connections/{id}/respond")
    public Map<String, Object> respondAsInvestor(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount investor = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return connectionService.respondAsInvestor(
                investor, id, body != null ? body.get("action") : "", body != null ? body.get("note") : "");
    }

    @PostMapping("/api/investor/connections/{id}/complete")
    public Map<String, Object> completeAsInvestor(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount investor = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return connectionService.markCompleteAsInvestor(investor, id);
    }

    @GetMapping("/api/investor/connections/{id}/messages")
    public List<Map<String, Object>> listInvestorMessages(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount investor = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        return connectionService.listMessagesForInvestor(investor, id);
    }

    @PostMapping("/api/investor/connections/{id}/messages")
    public ResponseEntity<Map<String, Object>> postInvestorMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount investor = sessionAuthService.requireUser(request, UserRole.INVESTOR);
        String text = body != null ? body.getOrDefault("messageText", body.get("body")) : "";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(connectionService.postMessageAsInvestor(investor, id, text));
    }

    // ==================== PRODUCTION HOUSE SIDE ====================

    @GetMapping("/api/production-house/investor-connections/investors")
    public List<Map<String, Object>> browseInvestors(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) BigDecimal minTicket,
            @RequestParam(required = false) BigDecimal maxTicket,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        mainPhService.assertMainProductionHouse(ph);
        return connectionService.browseVerifiedInvestors(q, genre, city, minTicket, maxTicket);
    }

    @GetMapping("/api/production-house/investor-connections")
    public List<Map<String, Object>> listPhConnections(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        mainPhService.assertMainProductionHouse(ph);
        return connectionService.listForProductionHouse(ph);
    }

    @PostMapping("/api/production-house/investor-connections")
    public ResponseEntity<Map<String, Object>> createPhRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireApprovedProductionHouse(user);
        mainPhService.assertMainProductionHouse(ph);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(connectionService.createPhToInvestorRequest(ph, body != null ? body : Map.of()));
    }

    @PostMapping("/api/production-house/investor-connections/{id}/respond")
    public Map<String, Object> respondAsPh(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        mainPhService.assertMainProductionHouse(ph);
        return connectionService.respondAsProductionHouse(
                ph, id, body != null ? body.get("action") : "", body != null ? body.get("note") : "");
    }

    @PostMapping("/api/production-house/investor-connections/{id}/complete")
    public Map<String, Object> completeAsPh(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        mainPhService.assertMainProductionHouse(ph);
        return connectionService.markCompleteAsProductionHouse(ph, id);
    }

    @GetMapping("/api/production-house/investor-connections/{id}/messages")
    public List<Map<String, Object>> listPhMessages(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        mainPhService.assertMainProductionHouse(ph);
        return connectionService.listMessagesForPh(ph, id);
    }

    @PostMapping("/api/production-house/investor-connections/{id}/messages")
    public ResponseEntity<Map<String, Object>> postPhMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        mainPhService.assertMainProductionHouse(ph);
        String text = body != null ? body.getOrDefault("messageText", body.get("body")) : "";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(connectionService.postMessageAsPh(ph, user, id, text));
    }
}
