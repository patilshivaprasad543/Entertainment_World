package com.example.demo.controller;

import com.example.demo.dto.VendorDtos.ServiceDto;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.AuditLogService;
import com.example.demo.service.MultiCategoryVendorService;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.VendorPortalService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/vendors")
public class AdminVendorController {

    private final SessionAuthService sessionAuthService;
    private final VendorPortalService vendorPortalService;
    private final com.example.demo.repository.VenueRepository venueRepository;
    private final UserAccountRepository userAccountRepository;
    private final MultiCategoryVendorService multiCategoryVendorService;
    private final AuditLogService auditLogService;

    public AdminVendorController(
            SessionAuthService sessionAuthService,
            VendorPortalService vendorPortalService,
            com.example.demo.repository.VenueRepository venueRepository,
            UserAccountRepository userAccountRepository,
            MultiCategoryVendorService multiCategoryVendorService,
            AuditLogService auditLogService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.vendorPortalService = vendorPortalService;
        this.venueRepository = venueRepository;
        this.userAccountRepository = userAccountRepository;
        this.multiCategoryVendorService = multiCategoryVendorService;
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public List<Map<String, Object>> listVendors(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return vendorPortalService.listAllVendorsForAdmin();
    }

    @GetMapping("/statistics")
    public Map<String, Object> statistics(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return vendorPortalService.getAdminVendorStatistics();
    }

    @PostMapping("/{id}/suspend")
    public Map<String, Object> suspendVendor(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        Map<String, Object> res = vendorPortalService.setVendorSuspended(id, true);
        auditLogService.record(admin, "ACCOUNT_SUSPENDED", "ADMIN_VENDORS", id, "ACTIVE", "SUSPENDED",
                "Admin suspended vendor account #" + id);
        return res;
    }

    @PostMapping("/{id}/reactivate")
    public Map<String, Object> reactivateVendor(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        Map<String, Object> res = vendorPortalService.setVendorSuspended(id, false);
        auditLogService.record(admin, "ACCOUNT_REACTIVATED", "ADMIN_VENDORS", id, "SUSPENDED", "ACTIVE",
                "Admin reactivated vendor account #" + id);
        return res;
    }

    @GetMapping("/services")
    public List<ServiceDto> listAllServices(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return vendorPortalService.listAllServicesForAdmin();
    }

    @PostMapping("/services/{serviceId}/flag")
    public ServiceDto flagService(
            @PathVariable("serviceId") Long serviceId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        String reason = body == null ? "Flagged by Admin" : body.getOrDefault("reason", "Flagged by Admin");
        return vendorPortalService.flagService(serviceId, true, reason);
    }

    @PostMapping("/services/{serviceId}/unflag")
    public ServiceDto unflagService(@PathVariable("serviceId") Long serviceId, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return vendorPortalService.flagService(serviceId, false, null);
    }

    @GetMapping("/venues")
    public List<Map<String, Object>> listAllVenues(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return venueRepository.findAll().stream().map(v -> {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", v.getId());
            m.put("venueName", v.getVenueName());
            m.put("venueType", v.getVenueType());
            m.put("city", v.getCity());
            m.put("pricePerDay", v.getPricePerDay());
            m.put("vendorEmail", v.getVendor() != null ? v.getVendor().getEmail() : "");
            m.put("active", v.isActive());
            m.put("flagged", v.isFlagged());
            return m;
        }).toList();
    }

    @PostMapping("/venues/{venueId}/flag")
    public Map<String, Object> flagVenue(
            @PathVariable("venueId") Long venueId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        var venue = venueRepository.findById(venueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found."));
        venue.setFlagged(true);
        venueRepository.save(venue);
        return Map.of("id", venue.getId(), "flagged", venue.isFlagged());
    }

    @PostMapping("/venues/{venueId}/unflag")
    public Map<String, Object> unflagVenue(
            @PathVariable("venueId") Long venueId,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        var venue = venueRepository.findById(venueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found."));
        venue.setFlagged(false);
        venueRepository.save(venue);
        return Map.of("id", venue.getId(), "flagged", venue.isFlagged());
    }

    @GetMapping("/{id}/categories")
    public List<Map<String, Object>> listVendorCategories(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        UserAccount vendor = userAccountRepository.findById(id)
                .filter(u -> u.getRole() == UserRole.VENDOR)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found."));
        return multiCategoryVendorService.listCategoriesForAdmin(vendor);
    }

    @PatchMapping("/categories/{categoryId}/status")
    public Map<String, Object> moderateVendorCategory(
            @PathVariable("categoryId") Long categoryId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        VerificationStatus st = null;
        if (body.get("verificationStatus") != null && !String.valueOf(body.get("verificationStatus")).isBlank()) {
            st = VerificationStatus.valueOf(String.valueOf(body.get("verificationStatus")).trim().toUpperCase());
        }
        Boolean active = body.get("active") != null ? Boolean.parseBoolean(String.valueOf(body.get("active"))) : null;
        String reason = body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        Map<String, Object> updated = multiCategoryVendorService.adminModerateCategory(categoryId, st, active, reason);
        auditLogService.record(admin, "VENDOR_CATEGORY_MODERATED", "ADMIN_VENDORS", categoryId,
                null, String.valueOf(updated.get("verificationStatus")), "Moderated category #" + categoryId);
        return updated;
    }
}
