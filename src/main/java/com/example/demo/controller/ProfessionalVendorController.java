package com.example.demo.controller;

import com.example.demo.model.SavedWishlistItem;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.SavedWishlistItemRepository;
import com.example.demo.service.CategoryVendorService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/professional/vendors")
public class ProfessionalVendorController {

    private final CategoryVendorService categoryVendorService;
    private final SavedWishlistItemRepository wishlistRepository;
    private final SessionAuthService sessionAuthService;

    public ProfessionalVendorController(
            CategoryVendorService categoryVendorService,
            SavedWishlistItemRepository wishlistRepository,
            SessionAuthService sessionAuthService
    ) {
        this.categoryVendorService = categoryVendorService;
        this.wishlistRepository = wishlistRepository;
        this.sessionAuthService = sessionAuthService;
    }

    @GetMapping("/search")
    public List<Map<String, Object>> search(
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return categoryVendorService.searchServiceVendorsForOrganizer(category, city, maxPrice, q);
    }

    @PostMapping("/{vendorId}/enquiry")
    public ResponseEntity<Map<String, Object>> sendEnquiry(
            @PathVariable("vendorId") Long vendorId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        Map<String, Object> safeBody = new java.util.LinkedHashMap<>(body);
        safeBody.remove("eventId"); // Professionals do not link Event Organizer events
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryVendorService.sendServiceVendorEnquiry(actor, vendorId, safeBody));
    }

    @GetMapping("/enquiries")
    public List<Map<String, Object>> myEnquiries(HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return categoryVendorService.listOrganizerServiceBookings(actor);
    }

    @GetMapping("/quotations")
    public List<Map<String, Object>> myQuotations(HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return categoryVendorService.listOrganizerServiceQuotations(actor);
    }

    @PostMapping("/quotations/{id}/respond")
    public Map<String, Object> respondQuotation(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return categoryVendorService.respondToServiceQuotation(actor, id, body);
    }

    @GetMapping("/bookings/{bookingId}/messages")
    public List<Map<String, Object>> bookingMessages(
            @PathVariable("bookingId") Long bookingId,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return categoryVendorService.listBookingMessages(actor, bookingId);
    }

    @PostMapping("/bookings/{bookingId}/messages")
    public ResponseEntity<Map<String, Object>> sendBookingMessage(
            @PathVariable("bookingId") Long bookingId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryVendorService.sendBookingMessage(actor, bookingId, body.get("message")));
    }

    @PostMapping("/wishlist")
    public ResponseEntity<SavedWishlistItem> shortlistVendor(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount actor = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        Long targetId = Long.valueOf(String.valueOf(body.get("targetId")));
        if (wishlistRepository.existsByUserAndItemTypeAndTargetId(actor, "SERVICE_VENDOR", targetId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vendor already shortlisted.");
        }
        SavedWishlistItem item = new SavedWishlistItem();
        item.setUser(actor);
        item.setItemType("SERVICE_VENDOR");
        item.setTargetId(targetId);
        item.setTitle(String.valueOf(body.getOrDefault("title", "Service Vendor")));
        item.setSubtitle(String.valueOf(body.getOrDefault("subtitle", "")));
        item.setCreatedAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(wishlistRepository.save(item));
    }
}
