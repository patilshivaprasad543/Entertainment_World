package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CategoryVendorService;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SubscriptionService;
import com.example.demo.service.VenueManagementService;
import com.example.demo.service.VendorPortalService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/vendor")
public class VendorVenueController {

    private final SessionAuthService sessionAuthService;
    private final VenueManagementService venueService;
    private final VendorPortalService vendorPortalService;
    private final SubscriptionService subscriptionService;
    private final CategoryVendorService categoryVendorService;

    public VendorVenueController(
            SessionAuthService sessionAuthService,
            VenueManagementService venueService,
            VendorPortalService vendorPortalService,
            SubscriptionService subscriptionService,
            CategoryVendorService categoryVendorService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.venueService = venueService;
        this.vendorPortalService = vendorPortalService;
        this.subscriptionService = subscriptionService;
        this.categoryVendorService = categoryVendorService;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        Map<String, Object> out = venueService.getDashboardOverview(vendor);
        long venCasting = out.get("castingRequestsCount") instanceof Number n ? n.longValue() : 0L;
        long venProd = out.get("productionRequestsCount") instanceof Number n ? n.longValue() : 0L;
        out.put("castingRequestsCount", venCasting + categoryVendorService.countVendorRequestsByModule(vendor, "CASTING"));
        out.put("productionRequestsCount", venProd + categoryVendorService.countVendorRequestsByModule(vendor, "PRODUCTION_HOUSE"));
        return out;
    }

    @GetMapping("/category-profile")
    public Map<String, Object> getCategoryProfile(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return categoryVendorService.getOrEmptyCategorySelection(vendor);
    }

    @PutMapping("/category-profile")
    public Map<String, Object> saveCategoryProfile(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        String cat = body != null && body.get("vendorCategory") != null ? String.valueOf(body.get("vendorCategory")) : "";
        String details = body != null && body.get("categoryDetailsJson") != null ? String.valueOf(body.get("categoryDetailsJson")) : "{}";
        return categoryVendorService.saveCategorySelection(vendor, cat, details);
    }

    @GetMapping("/profile")
    public Object getProfile(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return vendorPortalService.getOrCreateProfile(vendor);
    }

    // ==================== VENUES ====================

    @GetMapping("/venues")
    public List<Map<String, Object>> listVenues(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listVendorVenues(vendor);
    }

    @GetMapping("/venues/{id}")
    public Map<String, Object> getVenue(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.getVendorVenue(vendor, id);
    }

    @PostMapping("/venues")
    public ResponseEntity<Map<String, Object>> createVenue(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.createVenue(vendor, body));
    }

    @PutMapping("/venues/{id}")
    public Map<String, Object> updateVenue(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.updateVenue(vendor, id, body);
    }

    @PutMapping("/venues/{id}/customer-info")
    public Map<String, Object> updateVenueCustomerInfo(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.saveVenueCustomerInfo(vendor, id, body);
    }

    @PatchMapping("/venues/{id}/status")
    public Map<String, Object> toggleVenueStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Boolean> body,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        boolean active = Boolean.TRUE.equals(body.get("active"));
        return venueService.toggleVenueStatus(vendor, id, active);
    }

    @DeleteMapping("/venues/{id}")
    public ResponseEntity<Map<String, Boolean>> deleteVenue(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        venueService.deleteVenue(vendor, id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ==================== PRICING ====================

    @PutMapping("/venues/{id}/pricing")
    public Map<String, Object> updatePricing(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.updateVenuePricing(vendor, id, body);
    }

    // ==================== MEDIA & 360 TOUR ====================

    @GetMapping("/venues/{id}/media")
    public List<Map<String, Object>> listMedia(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listVenueMedia(vendor, id);
    }

    @PostMapping(value = "/venues/{id}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadMedia(
            @PathVariable("id") Long id,
            @RequestParam(name = "mediaType", defaultValue = "PHOTO") String mediaType,
            @RequestParam(name = "title", required = false) String title,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(venueService.uploadVenueMedia(vendor, id, mediaType, title, file));
    }

    @PatchMapping("/venues/{id}/media/{mediaId}/cover")
    public Map<String, Object> setCover(@PathVariable("id") Long id, @PathVariable("mediaId") Long mediaId, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.setCoverMedia(vendor, id, mediaId);
    }

    @DeleteMapping("/venues/media/{mediaId}")
    public ResponseEntity<Map<String, Boolean>> deleteMedia(@PathVariable("mediaId") Long mediaId, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        venueService.deleteVenueMedia(vendor, mediaId);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    @GetMapping("/tours-360")
    public List<Map<String, Object>> list360Tours(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listAll360Tours(vendor);
    }

    // ==================== AVAILABILITY CALENDAR ====================

    @GetMapping("/venues/{id}/availability")
    public List<Map<String, Object>> getAvailability(
            @PathVariable("id") Long id,
            @RequestParam(name = "start", required = false) LocalDate start,
            @RequestParam(name = "end", required = false) LocalDate end,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.getVenueAvailability(id, start, end);
    }

    @PutMapping("/venues/{id}/availability")
    public Map<String, Object> setAvailability(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        LocalDate date = LocalDate.parse(body.get("date"));
        return venueService.setVenueDateStatus(vendor, id, date, body.get("status"), body.get("note"));
    }

    // ==================== ENQUIRIES ====================

    @GetMapping("/enquiries")
    public List<Map<String, Object>> listEnquiries(
            @RequestParam(name = "requesterRole", required = false) String requesterRole,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listVendorEnquiries(vendor, requesterRole);
    }

    @PatchMapping("/enquiries/{id}")
    public Map<String, Object> updateEnquiryStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.updateEnquiryStatus(vendor, id, body.get("status"));
    }

    // ==================== QUOTATIONS ====================

    @GetMapping("/quotations")
    public List<Map<String, Object>> listQuotations(
            @RequestParam(name = "requesterRole", required = false) String requesterRole,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listVendorQuotations(vendor, requesterRole);
    }

    @PostMapping("/quotations")
    public ResponseEntity<Map<String, Object>> createQuotation(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.saveQuotation(vendor, null, body));
    }

    @PutMapping("/quotations/{id}")
    public Map<String, Object> updateQuotation(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.saveQuotation(vendor, id, body);
    }

    @PatchMapping("/quotations/{id}/status")
    public Map<String, Object> updateQuotationStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.updateQuotationStatus(vendor, id, body.get("status"));
    }

    @GetMapping("/quotations/{id}/pdf")
    public ResponseEntity<byte[]> downloadQuotationPdf(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        byte[] pdf = venueService.generateQuotationPdf(vendor, id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"quotation-" + id + ".pdf\"")
                .body(pdf);
    }

    // ==================== VENUE BOOKINGS ====================

    @GetMapping("/bookings")
    public List<Map<String, Object>> listBookings(
            @RequestParam(name = "requesterRole", required = false) String requesterRole,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listVendorBookings(vendor, requesterRole);
    }

    @PostMapping("/bookings")
    public ResponseEntity<Map<String, Object>> createBooking(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.createBooking(vendor, body));
    }

    @PatchMapping("/bookings/{id}")
    public Map<String, Object> updateBookingStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.updateBookingStatus(vendor, id, body.get("status"), body.get("note"));
    }

    @PostMapping("/bookings/{id}/invoice")
    public Map<String, Object> prepareBookingInvoice(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.getOrPrepareBookingInvoice(vendor, id);
    }

    @GetMapping("/bookings/{id}/invoice/pdf")
    public ResponseEntity<byte[]> downloadBookingInvoicePdf(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        byte[] pdf = venueService.generateBookingInvoicePdf(vendor, id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"venue-invoice-" + id + ".pdf\"")
                .body(pdf);
    }

    // ==================== MULTIPLE LOCATIONS ====================

    @GetMapping("/locations")
    public List<Map<String, Object>> listLocations(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listLocations(vendor);
    }

    @PostMapping("/locations")
    public ResponseEntity<Map<String, Object>> createLocation(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.saveLocation(vendor, null, body));
    }

    @PutMapping("/locations/{id}")
    public Map<String, Object> updateLocation(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.saveLocation(vendor, id, body);
    }

    @DeleteMapping("/locations/{id}")
    public ResponseEntity<Map<String, Boolean>> deleteLocation(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        venueService.deleteLocation(vendor, id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ==================== TEAM MANAGEMENT ====================

    @GetMapping("/team")
    public List<Map<String, Object>> listTeam(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listTeamMembers(vendor);
    }

    @PostMapping("/team")
    public ResponseEntity<Map<String, Object>> addTeamMember(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.saveTeamMember(vendor, null, body));
    }

    @PutMapping("/team/{id}")
    public Map<String, Object> updateTeamMember(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.saveTeamMember(vendor, id, body);
    }

    @PatchMapping("/team/{id}/toggle")
    public Map<String, Object> toggleTeamMember(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.toggleTeamMember(vendor, id);
    }

    @DeleteMapping("/team/{id}")
    public ResponseEntity<Map<String, Boolean>> deleteTeamMember(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        venueService.deleteTeamMember(vendor, id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ==================== ANALYTICS & SUBSCRIPTIONS ====================

    @GetMapping("/analytics")
    public Map<String, Object> analytics(
            @RequestParam(name = "range", defaultValue = "30d") String range,
            @RequestParam(name = "from", required = false) LocalDate from,
            @RequestParam(name = "to", required = false) LocalDate to,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.getAnalytics(vendor, range, from, to);
    }

    @GetMapping(value = "/analytics/export", produces = "text/csv")
    public ResponseEntity<String> exportAnalytics(
            @RequestParam(name = "range", defaultValue = "30d") String range,
            @RequestParam(name = "from", required = false) LocalDate from,
            @RequestParam(name = "to", required = false) LocalDate to,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        String csv = venueService.exportAnalyticsCsv(vendor, range, from, to);
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"vendor-analytics-report.csv\"")
                .body(csv);
    }

    @GetMapping("/subscriptions")
    public Map<String, Object> subscriptions(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        Map<String, Object> data = subscriptionService.getMySubscriptionDashboard(vendor);
        data.put("limits", venueService.getVendorPlanLimits(vendor));
        return data;
    }

    @GetMapping("/notifications")
    public Object notifications(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return vendorPortalService.listNotifications(vendor);
    }

    @GetMapping("/reviews")
    public List<Map<String, Object>> reviews(HttpServletRequest request) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        return venueService.listVendorReviews(vendor);
    }
}
