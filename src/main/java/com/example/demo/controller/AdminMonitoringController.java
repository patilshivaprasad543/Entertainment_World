package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.AdminMonitoringService;
import com.example.demo.service.PlatformContractService;
import com.example.demo.service.PlatformPaymentService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/monitoring")
public class AdminMonitoringController {

    private final AdminMonitoringService monitoringService;
    private final PlatformContractService contractService;
    private final PlatformPaymentService paymentService;
    private final SessionAuthService sessionAuthService;

    public AdminMonitoringController(
            AdminMonitoringService monitoringService,
            PlatformContractService contractService,
            PlatformPaymentService paymentService,
            SessionAuthService sessionAuthService
    ) {
        this.monitoringService = monitoringService;
        this.contractService = contractService;
        this.paymentService = paymentService;
        this.sessionAuthService = sessionAuthService;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.getOverview();
    }

    @GetMapping("/users")
    public List<Map<String, Object>> users(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String verificationStatus,
            @RequestParam(required = false) String accountStatus,
            @RequestParam(required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.listUsers(role, verificationStatus, accountStatus, q);
    }

    @GetMapping("/accounts/activity")
    public Map<String, Object> accountActivity(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String email,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.getAccountActivity(userId, email);
    }

    @PostMapping("/users/{id}/status")
    public Map<String, Object> updateUserStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.updateUserStatus(admin, id, body.get("action"), body.get("reason"));
    }

    @DeleteMapping("/users/{id}")
    public Map<String, Object> deleteUser(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.deleteUserAccount(admin, id);
    }

    @GetMapping("/events")
    public List<Map<String, Object>> events(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.listEvents(status, eventType, q);
    }

    @PostMapping("/events/{id}/suspend")
    public Map<String, Object> suspendEvent(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.suspendEvent(admin, id, body != null ? body.get("reason") : null);
    }

    @PostMapping("/events/{id}/status")
    public Map<String, Object> moderateEvent(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.moderateEvent(admin, id, body.get("action"), body.get("reason"));
    }

    @GetMapping("/casting")
    public Map<String, Object> casting(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.getCastingMonitoring();
    }

    @GetMapping("/brands")
    public Map<String, Object> brands(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.getBrandsMonitoring();
    }

    @PostMapping("/casting/projects/{id}/status")
    public Map<String, Object> moderateCastingProject(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.updateCastingProjectModeration(admin, id, body.get("action"), body.get("reason"));
    }

    @PostMapping("/brands/campaigns/{id}/status")
    public Map<String, Object> moderateBrandCampaign(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.updateBrandCampaignModeration(admin, id, body.get("action"), body.get("reason"));
    }

    @GetMapping("/vendors")
    public Map<String, Object> vendors(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.getVendorsMonitoring();
    }

    @PostMapping("/vendors/venues/{id}/status")
    public Map<String, Object> moderateVenue(@PathVariable("id") Long id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.updateVenueModeration(admin, id, body.get("action"), body.get("reason"));
    }

    @GetMapping("/enquiries")
    public List<Map<String, Object>> enquiries(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.listEnquiries();
    }

    @GetMapping("/quotations")
    public List<Map<String, Object>> quotations(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.listQuotations();
    }

    @GetMapping("/bookings")
    public List<Map<String, Object>> bookings(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.listBookings();
    }

    @GetMapping("/contracts")
    public List<Map<String, Object>> contracts(HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        List<Map<String, Object>> platformContracts = contractService.listForUser(admin, null, null);
        return monitoringService.listAllContractsAndAgreements(platformContracts);
    }

    @GetMapping("/payments")
    public List<Map<String, Object>> payments(HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return paymentService.listForUser(admin, null, null);
    }

    @GetMapping("/razorpay-transactions")
    public List<Map<String, Object>> razorpayTransactions(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.listRazorpayTransactions();
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> notifications(HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.listNotifications(admin);
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String, Object> markNotificationRead(@PathVariable Long id, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        monitoringService.markNotificationRead(admin, id);
        return Map.of("ok", true);
    }

    @PostMapping("/notifications/read-all")
    public Map<String, Object> markAllNotificationsRead(HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        int count = monitoringService.markAllNotificationsRead(admin);
        return Map.of("ok", true, "updated", count);
    }

    @DeleteMapping("/notifications")
    public Map<String, Object> deleteAllNotifications(HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        int count = monitoringService.deleteAllNotifications(admin);
        return Map.of("ok", true, "deleted", count);
    }

    @GetMapping("/reports")
    public Map<String, Object> reports(@RequestParam(required = false) String role, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return monitoringService.getReports(role);
    }
}
