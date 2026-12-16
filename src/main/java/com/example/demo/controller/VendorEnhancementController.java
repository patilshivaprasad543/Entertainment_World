package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.VendorEnhancementService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/vendor/multi")
public class VendorEnhancementController {

    private final SessionAuthService sessionAuthService;
    private final VendorEnhancementService enhancementService;

    public VendorEnhancementController(
            SessionAuthService sessionAuthService,
            VendorEnhancementService enhancementService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.enhancementService = enhancementService;
    }

    // 1. Combo Package Builder
    @GetMapping("/combos")
    public List<Map<String, Object>> listCombos(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.listCombos(vendor);
    }

    @PostMapping("/combos")
    public ResponseEntity<Map<String, Object>> saveCombo(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(enhancementService.saveCombo(vendor, body));
    }

    @PatchMapping("/combos/{id}/toggle")
    public Map<String, Object> toggleCombo(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.toggleCombo(vendor, id);
    }

    @DeleteMapping("/combos/{id}")
    public Map<String, Boolean> deleteCombo(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        enhancementService.deleteCombo(vendor, id);
        return Map.of("deleted", true);
    }

    // 2. Digital Agreements & E-Sign PDF
    @GetMapping("/agreements")
    public List<Map<String, Object>> listAgreements(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.listVendorAgreements(vendor);
    }

    @PostMapping("/agreements/generate")
    public ResponseEntity<Map<String, Object>> generateAgreement(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(enhancementService.generateAgreement(vendor, body));
    }

    @PostMapping("/agreements/{id}/sign")
    public Map<String, Object> signAgreement(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.signAgreementAsVendor(vendor, id);
    }

    @GetMapping("/agreements/{id}/pdf")
    public ResponseEntity<byte[]> agreementPdf(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request);
        byte[] pdf = enhancementService.generateAgreementPdf(actor, id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=agreement-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    // 3. Booking Staff Assignment & Event-Day Checklist
    @GetMapping("/bookings/{source}/{id}/execution")
    public Map<String, Object> getExecution(
            @PathVariable("source") String source,
            @PathVariable("id") Long id,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.getExecution(vendor, source, id);
    }

    @PostMapping("/bookings/{source}/{id}/execution")
    public Map<String, Object> saveExecution(
            @PathVariable("source") String source,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.saveExecution(vendor, source, id, body);
    }

    // 4. Inventory Shortage & Overbooking Alerts
    @GetMapping("/inventory/alerts")
    public List<Map<String, Object>> inventoryAlerts(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.getInventoryAlerts(vendor);
    }

    // 5. Coupons & Seasonal Pricing Rules
    @GetMapping("/offers")
    public List<Map<String, Object>> listOffers(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.listOffers(vendor);
    }

    @PostMapping("/offers")
    public ResponseEntity<Map<String, Object>> saveOffer(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(enhancementService.saveOffer(vendor, body));
    }

    @PatchMapping("/offers/{id}/toggle")
    public Map<String, Object> toggleOffer(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.toggleOffer(vendor, id);
    }

    @DeleteMapping("/offers/{id}")
    public Map<String, Boolean> deleteOffer(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        enhancementService.deleteOffer(vendor, id);
        return Map.of("deleted", true);
    }

    // 6. Review Reply
    @PostMapping("/reviews/{reviewId}/reply")
    public Map<String, Object> replyToReview(
            @PathVariable("reviewId") Long reviewId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return enhancementService.replyToReview(vendor, reviewId, body != null ? body.get("reply") : "");
    }
}
