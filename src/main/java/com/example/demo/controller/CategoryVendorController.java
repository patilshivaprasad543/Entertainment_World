package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CategoryVendorService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/category-vendors")
public class CategoryVendorController {

    private final SessionAuthService sessionAuthService;
    private final CategoryVendorService categoryVendorService;

    public CategoryVendorController(SessionAuthService sessionAuthService, CategoryVendorService categoryVendorService) {
        this.sessionAuthService = sessionAuthService;
        this.categoryVendorService = categoryVendorService;
    }

    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> register() {
        return ResponseEntity.status(HttpStatus.GONE).body(Map.of(
                "success", false,
                "message", "Obsolete category-vendor registration is disabled. Use common vendor registration at /vendors-login.html (/api/auth/vendors/register).",
                "redirectUrl", "/vendors-login.html"
        ));
    }

    @GetMapping("/logo/{fileName}")
    public ResponseEntity<Resource> getLogo(@PathVariable("fileName") String fileName) throws IOException {
        return serveFile(CategoryVendorService.CAT_LOGO_DIR, fileName);
    }

    @GetMapping("/media/{fileName}")
    public ResponseEntity<Resource> getServiceMedia(@PathVariable("fileName") String fileName) throws IOException {
        return serveFile(CategoryVendorService.CAT_SERVICE_MEDIA_DIR, fileName);
    }

    @GetMapping("/documents/file/{fileName}")
    public ResponseEntity<Resource> getDoc(@PathVariable("fileName") String fileName) throws IOException {
        return serveFile(CategoryVendorService.CAT_DOC_DIR, fileName);
    }

    private ResponseEntity<Resource> serveFile(Path dir, String fileName) throws IOException {
        Path file = dir.resolve(fileName).normalize();
        if (!file.startsWith(dir) || !Files.exists(file)) return ResponseEntity.notFound().build();
        String ct = Files.probeContentType(file);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, ct != null ? ct : MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .body(new UrlResource(file.toUri()));
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(@RequestParam(name = "range", defaultValue = "30d") String range, HttpServletRequest request) {
        return categoryVendorService.getDashboard(sessionAuthService.requireUser(request, UserRole.VENDOR), range);
    }

    @GetMapping("/profile")
    public Map<String, Object> getProfile(HttpServletRequest request) {
        return categoryVendorService.getProfile(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return categoryVendorService.updateProfile(sessionAuthService.requireUser(request, UserRole.VENDOR), body);
    }

    @PostMapping(value = "/profile/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadMedia(@RequestParam(name = "kind", defaultValue = "LOGO") String kind, @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        return categoryVendorService.uploadProfileImage(sessionAuthService.requireUser(request, UserRole.VENDOR), kind, file);
    }

    @PostMapping("/account/password")
    public Map<String, Object> changePassword(@RequestBody Map<String, String> body, HttpServletRequest request) {
        return categoryVendorService.changePassword(sessionAuthService.requireUser(request, UserRole.VENDOR), body.get("currentPassword"), body.get("newPassword"));
    }

    @GetMapping("/services")
    public List<Map<String, Object>> listServices(HttpServletRequest request) {
        return categoryVendorService.listServices(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping("/services")
    public ResponseEntity<Map<String, Object>> createService(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.saveService(sessionAuthService.requireUser(request, UserRole.VENDOR), null, body));
    }

    @PutMapping("/services/{id}")
    public Map<String, Object> updateService(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return categoryVendorService.saveService(sessionAuthService.requireUser(request, UserRole.VENDOR), id, body);
    }

    @PutMapping("/services/{id}/customer-info")
    public Map<String, Object> updateServiceCustomerInfo(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return categoryVendorService.saveServiceCustomerInfo(sessionAuthService.requireUser(request, UserRole.VENDOR), id, body);
    }

    @PostMapping(value = "/services/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadServicePhotos(
            @PathVariable("id") Long id,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "file", required = false) MultipartFile singleFile,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        List<MultipartFile> combined = new ArrayList<>();
        if (files != null) combined.addAll(files);
        if (singleFile != null && !singleFile.isEmpty()) combined.add(singleFile);
        return categoryVendorService.uploadServicePhotos(vendor, id, combined);
    }

    @DeleteMapping("/services/{id}/photos/{fileName}")
    public Map<String, Object> deleteServicePhoto(@PathVariable("id") Long id, @PathVariable("fileName") String fileName, HttpServletRequest request) {
        return categoryVendorService.deleteServicePhoto(sessionAuthService.requireUser(request, UserRole.VENDOR), id, fileName);
    }

    @PostMapping(value = "/services/{id}/videos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadServiceVideos(
            @PathVariable("id") Long id,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "file", required = false) MultipartFile singleFile,
            @RequestParam(value = "videoUrl", required = false) String videoUrl,
            HttpServletRequest request
    ) {
        UserAccount vendor = sessionAuthService.requireUser(request, UserRole.VENDOR);
        List<MultipartFile> combined = new ArrayList<>();
        if (files != null) combined.addAll(files);
        if (singleFile != null && !singleFile.isEmpty()) combined.add(singleFile);
        return categoryVendorService.uploadServiceVideos(vendor, id, combined, videoUrl);
    }

    @DeleteMapping("/services/{id}/videos")
    public Map<String, Object> deleteServiceVideo(@PathVariable("id") Long id, @RequestParam("target") String target, HttpServletRequest request) {
        return categoryVendorService.deleteServiceVideo(sessionAuthService.requireUser(request, UserRole.VENDOR), id, target);
    }

    @PatchMapping("/services/{id}/toggle")
    public Map<String, Object> toggleService(@PathVariable("id") Long id, HttpServletRequest request) {
        return categoryVendorService.toggleService(sessionAuthService.requireUser(request, UserRole.VENDOR), id);
    }

    @DeleteMapping("/services/{id}")
    public Map<String, Boolean> deleteService(@PathVariable("id") Long id, HttpServletRequest request) {
        categoryVendorService.deleteService(sessionAuthService.requireUser(request, UserRole.VENDOR), id);
        return Map.of("deleted", true);
    }

    @GetMapping("/bookings")
    public List<Map<String, Object>> listBookings(HttpServletRequest request) {
        return categoryVendorService.listBookings(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping("/bookings")
    public ResponseEntity<Map<String, Object>> createBooking(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.createBookingOrEnquiry(sessionAuthService.requireUser(request, UserRole.VENDOR), body));
    }

    @PatchMapping("/bookings/{id}")
    public Map<String, Object> updateBooking(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return categoryVendorService.updateBookingStatus(sessionAuthService.requireUser(request, UserRole.VENDOR), id, body);
    }

    @GetMapping("/quotations")
    public List<Map<String, Object>> listQuotations(HttpServletRequest request) {
        return categoryVendorService.listQuotations(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping("/quotations")
    public ResponseEntity<Map<String, Object>> createQuotation(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.saveQuotation(sessionAuthService.requireUser(request, UserRole.VENDOR), null, body));
    }

    @PutMapping("/quotations/{id}")
    public Map<String, Object> updateQuotation(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return categoryVendorService.saveQuotation(sessionAuthService.requireUser(request, UserRole.VENDOR), id, body);
    }

    @GetMapping("/quotations/{id}/pdf")
    public ResponseEntity<byte[]> quotationPdf(@PathVariable("id") Long id, HttpServletRequest request) {
        byte[] pdf = categoryVendorService.generateQuotationPdf(sessionAuthService.requireUser(request, UserRole.VENDOR), id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"quotation-" + id + ".pdf\"").body(pdf);
    }

    @GetMapping("/projects")
    public List<Map<String, Object>> listProjects(HttpServletRequest request) {
        return categoryVendorService.listProjects(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping("/projects")
    public ResponseEntity<Map<String, Object>> createProject(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.saveProject(sessionAuthService.requireUser(request, UserRole.VENDOR), null, body));
    }

    @PutMapping("/projects/{id}")
    public Map<String, Object> updateProject(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return categoryVendorService.saveProject(sessionAuthService.requireUser(request, UserRole.VENDOR), id, body);
    }

    @GetMapping("/invoices")
    public List<Map<String, Object>> listInvoices(
            @RequestParam(name = "requesterRole", required = false) String requesterRole,
            HttpServletRequest request
    ) {
        return categoryVendorService.listInvoices(sessionAuthService.requireUser(request, UserRole.VENDOR), requesterRole);
    }

    @PostMapping("/invoices")
    public ResponseEntity<Map<String, Object>> createInvoice(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.saveInvoice(sessionAuthService.requireUser(request, UserRole.VENDOR), null, body));
    }

    @GetMapping("/invoices/{id}/pdf")
    public ResponseEntity<byte[]> invoicePdf(@PathVariable("id") Long id, HttpServletRequest request) {
        byte[] pdf = categoryVendorService.generateInvoicePdf(sessionAuthService.requireUser(request, UserRole.VENDOR), id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"invoice-" + id + ".pdf\"").body(pdf);
    }

    @GetMapping("/documents")
    public List<Map<String, Object>> listDocuments(HttpServletRequest request) {
        return categoryVendorService.listDocuments(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadDocument(
            @RequestParam("title") String title, @RequestParam("docType") String docType,
            @RequestParam(name = "expiryDate", required = false) String expiryDate, @RequestParam("file") MultipartFile file, HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.uploadDocument(
                sessionAuthService.requireUser(request, UserRole.VENDOR), title, docType, expiryDate, file));
    }

    @DeleteMapping("/documents/{id}")
    public Map<String, Boolean> deleteDocument(@PathVariable("id") Long id, HttpServletRequest request) {
        categoryVendorService.deleteDocument(sessionAuthService.requireUser(request, UserRole.VENDOR), id);
        return Map.of("deleted", true);
    }

    @GetMapping("/team")
    public List<Map<String, Object>> listTeam(HttpServletRequest request) {
        return categoryVendorService.listTeam(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping("/team")
    public ResponseEntity<Map<String, Object>> addTeam(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.saveTeamMember(sessionAuthService.requireUser(request, UserRole.VENDOR), body));
    }

    @DeleteMapping("/team/{id}")
    public Map<String, Boolean> deleteTeam(@PathVariable("id") Long id, HttpServletRequest request) {
        categoryVendorService.deleteTeamMember(sessionAuthService.requireUser(request, UserRole.VENDOR), id);
        return Map.of("deleted", true);
    }

    @GetMapping("/clients")
    public List<Map<String, Object>> listClients(HttpServletRequest request) {
        return categoryVendorService.listClients(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping("/clients")
    public ResponseEntity<Map<String, Object>> saveClient(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryVendorService.saveClient(sessionAuthService.requireUser(request, UserRole.VENDOR), body));
    }

    @GetMapping("/availability")
    public List<Map<String, Object>> listAvailability(HttpServletRequest request) {
        return categoryVendorService.listAvailability(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PutMapping("/availability")
    public Map<String, Object> setAvailability(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String dateRaw = body != null ? body.get("date") : null;
        if (dateRaw == null || dateRaw.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Date is required (YYYY-MM-DD).");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(dateRaw.trim());
        } catch (Exception ex) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date format. Expected YYYY-MM-DD.");
        }
        return categoryVendorService.setAvailability(sessionAuthService.requireUser(request, UserRole.VENDOR),
                date, body.get("status"), body.get("note"));
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> notifications(HttpServletRequest request) {
        return categoryVendorService.listVendorNotifications(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String, Boolean> markNotificationRead(@PathVariable("id") Long id, HttpServletRequest request) {
        categoryVendorService.markVendorNotificationRead(sessionAuthService.requireUser(request, UserRole.VENDOR), id);
        return Map.of("read", true);
    }

    @GetMapping("/reviews")
    public List<Map<String, Object>> reviews(HttpServletRequest request) {
        return categoryVendorService.listVendorReviews(sessionAuthService.requireUser(request, UserRole.VENDOR));
    }

    @GetMapping("/bookings/{bookingId}/messages")
    public List<Map<String, Object>> bookingMessages(@PathVariable("bookingId") Long bookingId, HttpServletRequest request) {
        return categoryVendorService.listBookingMessages(sessionAuthService.requireUser(request, UserRole.VENDOR), bookingId);
    }

    @PostMapping("/bookings/{bookingId}/messages")
    public ResponseEntity<Map<String, Object>> sendBookingMessage(@PathVariable("bookingId") Long bookingId, @RequestBody Map<String, String> body, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                categoryVendorService.sendBookingMessage(sessionAuthService.requireUser(request, UserRole.VENDOR), bookingId, body.get("message")));
    }
}
