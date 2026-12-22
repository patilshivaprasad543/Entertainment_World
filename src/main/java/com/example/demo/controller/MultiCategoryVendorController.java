package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.MultiCategoryVendorService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/vendor/multi")
public class MultiCategoryVendorController {

    private final SessionAuthService sessionAuthService;
    private final MultiCategoryVendorService multiService;

    public MultiCategoryVendorController(
            SessionAuthService sessionAuthService,
            MultiCategoryVendorService multiService) {
        this.sessionAuthService = sessionAuthService;
        this.multiService = multiService;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview(
            @RequestParam(name = "range", defaultValue = "30d") String range,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.getUnifiedOverview(vendor, range);
    }

    @GetMapping("/categories")
    public List<Map<String, Object>> listCategories(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.listCategories(vendor);
    }

    @PostMapping("/categories")
    public ResponseEntity<Map<String, Object>> addCategory(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(multiService.addCategory(vendor, body));
    }

    @PutMapping("/categories/{id}")
    public Map<String, Object> updateCategory(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.updateCategory(vendor, id, body);
    }

    @PatchMapping("/categories/{id}/toggle")
    public Map<String, Object> toggleCategory(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.toggleCategory(vendor, id);
    }

    @GetMapping("/listings")
    public List<Map<String, Object>> listListings(
            @RequestParam(name = "categoryKey", required = false) String categoryKey,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.listListings(vendor, categoryKey);
    }

    @PostMapping("/listings")
    public ResponseEntity<Map<String, Object>> createListing(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(multiService.createListing(vendor, body));
    }

    @PutMapping("/listings/{id}")
    public Map<String, Object> updateListing(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.updateListing(vendor, id, body);
    }

    @DeleteMapping("/listings/{id}")
    public Map<String, Object> deleteListing(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.deleteListing(vendor, id);
    }

    @PostMapping(value = "/listings/{id}/photos", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadListingPhotos(
            @PathVariable("id") Long id,
            @RequestParam(value = "files", required = false) List<org.springframework.web.multipart.MultipartFile> files,
            @RequestParam(value = "file", required = false) org.springframework.web.multipart.MultipartFile singleFile,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        List<org.springframework.web.multipart.MultipartFile> combined = new java.util.ArrayList<>();
        if (files != null) combined.addAll(files);
        if (singleFile != null && !singleFile.isEmpty()) combined.add(singleFile);
        return multiService.uploadListingPhotos(vendor, id, combined);
    }

    @GetMapping("/inventory")
    public List<Map<String, Object>> listInventory(
            @RequestParam(name = "categoryKey", required = false) String categoryKey,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.listInventory(vendor, categoryKey);
    }

    @PostMapping("/inventory")
    public ResponseEntity<Map<String, Object>> createInventory(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(multiService.saveInventory(vendor, null, body));
    }

    @PutMapping("/inventory/{id}")
    public Map<String, Object> updateInventory(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.saveInventory(vendor, id, body);
    }

    @DeleteMapping("/inventory/{id}")
    public Map<String, Object> deleteInventory(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.deleteInventory(vendor, id);
    }

    @GetMapping("/bookings")
    public List<Map<String, Object>> listBookings(
            @RequestParam(name = "categoryKey", required = false) String categoryKey,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "paymentStatus", required = false) String paymentStatus,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "requesterRole", required = false) String requesterRole,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.listUnifiedBookings(vendor, categoryKey, status, paymentStatus, q, requesterRole);
    }

    @PatchMapping("/bookings/{source}/{id}/status")
    public Map<String, Object> updateBookingStatus(
            @PathVariable("source") String source,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        String status = body != null && body.get("status") != null ? String.valueOf(body.get("status")) : "";
        return multiService.updateUnifiedBookingStatus(vendor, source, id, status);
    }

    @PostMapping("/bookings/{source}/{id}/raise-balance")
    public Map<String, Object> raiseBookingBalance(
            @PathVariable("source") String source,
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.raiseUnifiedBookingBalance(vendor, source, id, body);
    }

    @GetMapping("/profile")
    public Map<String, Object> getProfile(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.getProfile(vendor);
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.updateProfile(vendor, body);
    }

    @GetMapping("/reviews")
    public List<Map<String, Object>> listReviews(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.listReviews(vendor);
    }

    @GetMapping("/quotations")
    public List<Map<String, Object>> listQuotations(
            @RequestParam(name = "categoryKey", required = false) String categoryKey,
            @RequestParam(name = "requesterRole", required = false) String requesterRole,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.listUnifiedQuotations(vendor, categoryKey, requesterRole);
    }

    @GetMapping("/analytics")
    public Map<String, Object> analytics(
            @RequestParam(name = "range", defaultValue = "30d") String range,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return multiService.getAnalytics(vendor, range);
    }

    @GetMapping(value = "/analytics/export", produces = "text/csv")
    public ResponseEntity<String> exportAnalyticsCsv(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        String csv = multiService.exportAnalyticsCsv(vendor);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"vendor-analytics.csv\"")
                .body(csv);
    }
}
