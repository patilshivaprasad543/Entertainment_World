package com.example.demo.controller;

import com.example.demo.model.PlatformCommission;
import com.example.demo.model.SupportTicket;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.SupportTicketRepository;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SubscriptionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminSubscriptionController {

    private final SessionAuthService sessionAuthService;
    private final SubscriptionService subscriptionService;
    private final SupportTicketRepository supportTicketRepository;

    @Autowired(required = false)
    private com.example.demo.service.SharedPlatformService sharedPlatformService;

    public AdminSubscriptionController(
            SessionAuthService sessionAuthService,
            SubscriptionService subscriptionService,
            SupportTicketRepository supportTicketRepository
    ) {
        this.sessionAuthService = sessionAuthService;
        this.subscriptionService = subscriptionService;
        this.supportTicketRepository = supportTicketRepository;
    }

    @GetMapping("/subscriptions/plans")
    public List<Map<String, Object>> listPlans(HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return subscriptionService.adminListAllPlans();
    }

    @PostMapping("/subscriptions/plans")
    public Map<String, Object> createPlan(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return subscriptionService.adminSavePlan(null, body);
    }

    @PutMapping("/subscriptions/plans/{id}")
    public Map<String, Object> updatePlan(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return subscriptionService.adminSavePlan(id, body);
    }

    @PatchMapping("/subscriptions/plans/{id}/toggle")
    public Map<String, Object> togglePlan(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return subscriptionService.adminTogglePlan(id);
    }

    @GetMapping("/subscriptions/users")
    public List<Map<String, Object>> listUserSubscriptions(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return subscriptionService.adminListUserSubscriptions();
    }

    @GetMapping("/subscriptions/commissions")
    public List<PlatformCommission> listCommissions(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return subscriptionService.adminListCommissions();
    }

    @PutMapping("/subscriptions/commissions/{id}")
    public PlatformCommission updateCommission(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        BigDecimal pct = body.get("commissionPercent") == null ? null : new BigDecimal(String.valueOf(body.get("commissionPercent")));
        String desc = body.get("description") == null ? null : String.valueOf(body.get("description"));
        return subscriptionService.adminUpdateCommission(id, pct, desc);
    }

    @GetMapping("/subscriptions/analytics")
    public Map<String, Object> analytics(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return subscriptionService.adminSubscriptionAnalytics();
    }

    @GetMapping("/support-tickets")
    public List<Map<String, Object>> listSupportTickets(HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        if (sharedPlatformService != null) {
            return sharedPlatformService.listSupportTickets(admin, null, null);
        }
        return supportTicketRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(t -> Map.<String, Object>of(
                        "id", t.getId(),
                        "ticketCode", t.getTicketCode() != null ? t.getTicketCode() : ("TKT-" + t.getId()),
                        "userName", t.getUser().getFullName(),
                        "userRole", t.getUser().getRole().getDisplayName(),
                        "subject", t.getSubject(),
                        "description", t.getDescription(),
                        "status", t.getStatus(),
                        "adminResponse", t.getAdminResponse() == null ? "" : t.getAdminResponse(),
                        "createdAt", String.valueOf(t.getCreatedAt())
                ))
                .toList();
    }

    @PostMapping("/support-tickets/{id}/resolve")
    public Object resolveTicket(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String resp = body == null ? "Resolved by Super Admin"
                : body.getOrDefault("response", body.getOrDefault("adminResponse", "Resolved by Super Admin"));
        if (sharedPlatformService != null) {
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("status", "RESOLVED");
            payload.put("adminResponse", resp);
            return sharedPlatformService.updateTicketStatus(admin, id, payload);
        }
        SupportTicket ticket = supportTicketRepository.findById(id).orElseThrow();
        ticket.setStatus("RESOLVED");
        ticket.setAdminResponse(resp);
        ticket.setUpdatedAt(java.time.LocalDateTime.now());
        return supportTicketRepository.save(ticket);
    }
            }
