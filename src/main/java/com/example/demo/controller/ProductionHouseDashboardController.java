package com.example.demo.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.FaceRequestExtendedService;
import com.example.demo.service.FaceRequestMessagingService;
import com.example.demo.service.FaceRequestWorkflowService;
import com.example.demo.service.ProductionHouseFundraisingService;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.util.*;

@RestController
public class ProductionHouseDashboardController {

    private final SessionAuthService sessionAuthService;
    private final FaceRequestWorkflowService workflowService;
    private final FaceRequestExtendedService extendedService;
    private final FaceRequestMessagingService messagingService;
    private final ProductionHouseVerificationService verificationService;
    private final ProductionHouseFundraisingService fundraisingService;
    private final FileStorageService fileStorageService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.SubscriptionService subscriptionService;

    public ProductionHouseDashboardController(
            SessionAuthService sessionAuthService,
            FaceRequestWorkflowService workflowService,
            FaceRequestExtendedService extendedService,
            FaceRequestMessagingService messagingService,
            ProductionHouseVerificationService verificationService,
            ProductionHouseFundraisingService fundraisingService,
            FileStorageService fileStorageService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.workflowService = workflowService;
        this.extendedService = extendedService;
        this.messagingService = messagingService;
        this.verificationService = verificationService;
        this.fundraisingService = fundraisingService;
        this.fileStorageService = fileStorageService;
    }

    // ==================== PRODUCTION HOUSE MOVIE PROJECTS ====================

    private void enforceProjectLimit(UserAccount user, ProductionHouse ph) {
        if (user.getRole() == UserRole.ADMIN) return;
    if (subscriptionService == null) return;
        com.example.demo.model.UserSubscription active = subscriptionService.requireActiveProductionHouseSubscription(user, "create a Movie Project");
        Integer limit = active.getPlan() != null ? active.getPlan().getUsageLimit() : null;
        if (limit != null && limit >= 0) {
            int currentCount = fundraisingService.listProjects(ph).size();
            if (currentCount >= limit) {
                throw new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.PAYMENT_REQUIRED,
                        "Your " + active.getPlan().getPlanName() + " plan allows up to " + limit + " active Movie Project(s). Upgrade your Subscription Pass to add more."
                );
            }
        }
    }

    private void enforceFaceRequestLimit(UserAccount user) {
        if (user.getRole() == UserRole.ADMIN) return;
    if (subscriptionService == null) return;
        com.example.demo.model.UserSubscription active = subscriptionService.requireActiveProductionHouseSubscription(user, "send a Face Request");
        Integer limit = active.getPlan() != null ? active.getPlan().getProjectApplicationsLimit() : null;
        if (limit != null && limit >= 0) {
            int currentCount = workflowService.listProductionHouseRequests(user, null).size();
            if (currentCount >= limit) {
                throw new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.PAYMENT_REQUIRED,
                        "Your " + active.getPlan().getPlanName() + " plan allows up to " + limit + " Face Request(s). Upgrade your Subscription Pass to send more."
                );
            }
        }
    }

    @GetMapping("/api/production-house/projects")
    public List<Map<String, Object>> listMyProjects(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return fundraisingService.listProjects(ph);
    }

    @PostMapping(value = "/api/production-house/projects", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> createProjectJson(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireApprovedProductionHouse(user);
        enforceProjectLimit(user, ph);
        return ResponseEntity.status(HttpStatus.CREATED).body(fundraisingService.createProject(ph, body));
    }

    @PostMapping(value = "/api/production-house/projects", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> createProjectMultipart(
            @RequestParam Map<String, String> params,
            @RequestParam(value = "posterFile", required = false) MultipartFile posterFile,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireApprovedProductionHouse(user);
        enforceProjectLimit(user, ph);
        Map<String, Object> body = new LinkedHashMap<>(params);
        if (posterFile != null && !posterFile.isEmpty()) {
            body.put("posterUrl", fileStorageService.store(posterFile, "posters"));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(fundraisingService.createProject(ph, body));
    }

    @PutMapping("/api/production-house/projects/{id}")
    public Map<String, Object> updateProject(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireApprovedProductionHouse(user);
        return fundraisingService.updateProject(ph, id, body);
    }

    @PatchMapping("/api/production-house/projects/{id}/status")
    public Map<String, Object> updateProjectStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireApprovedProductionHouse(user);
        return fundraisingService.updateProjectStatus(ph, id, body != null ? body.get("status") : "ACTIVE");
    }

    @DeleteMapping("/api/production-house/projects/{id}")
    public Map<String, Object> deleteProject(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireApprovedProductionHouse(user);
        return fundraisingService.deleteProject(ph, id);
    }

    @GetMapping("/api/production-house/overview")
    public Map<String, Object> overview(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.getProductionHouseOverview(user);
    }

    @PostMapping(value = "/api/production-house/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> updateProfileMultipart(
            @RequestParam Map<String, String> params,
            @RequestParam(value = "logoFile", required = false) MultipartFile logoFile,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return verificationService.updateProfile(user, params, logoFile);
    }

    @PostMapping(value = "/api/production-house/profile", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> updateProfileJson(
            @RequestBody Map<String, String> params,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return verificationService.updateProfile(user, params, null);
    }

    @GetMapping("/api/production-house/followers")
    public Map<String, Object> followers(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return verificationService.getSocialGraph(user);
    }

    @PostMapping("/api/production-house/followers/requests/{requestId}/respond")
    public Map<String, Object> respondFollowRequest(
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return verificationService.respondToFollowRequest(user, requestId, body != null ? body.get("action") : "");
    }

    @PostMapping(value = "/api/production-house/reels", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public List<Map<String, Object>> addReelMultipart(
            @RequestParam("title") String title,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "videoUrl", required = false) String videoUrl,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return verificationService.addShowreel(user, title, category, description, videoUrl, videoFile);
    }

    @DeleteMapping("/api/production-house/reels/{index}")
    public List<Map<String, Object>> deleteReel(@PathVariable("index") int index, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return verificationService.deleteShowreel(user, index);
    }

    @GetMapping("/api/production-house/casting-companies")
    public List<Map<String, Object>> findCastingCompanies(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String minExperienceYears,
            @RequestParam(required = false) String workType,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.findCastingCompanies(q, city, language, minExperienceYears, workType);
    }

    @GetMapping("/api/production-house/casting-companies/{id}")
    public Map<String, Object> getCastingCompanyProfile(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.getCastingCompanyProfile(id);
    }

    @GetMapping("/api/production-house/face-requests")
    public List<Map<String, Object>> listMyFaceRequests(
            @RequestParam(required = false) String status,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.listProductionHouseRequests(user, status);
    }

    @PostMapping(value = "/api/production-house/face-requests", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Map<String, Object>>> createFaceRequestJson(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        verificationService.requireApprovedProductionHouse(user);
        enforceFaceRequestLimit(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.createFaceRequests(user, body, List.of()));
    }

    @PostMapping(value = "/api/production-house/face-requests", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<Map<String, Object>>> createFaceRequestMultipart(
            @RequestParam Map<String, String> params,
            @RequestParam(value = "referenceFiles", required = false) List<MultipartFile> referenceFiles,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        verificationService.requireApprovedProductionHouse(user);
        enforceFaceRequestLimit(user);
        Map<String, Object> payload = new LinkedHashMap<>(params);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.createFaceRequests(user, payload, referenceFiles));
    }

    @PutMapping("/api/production-house/face-requests/{id}")
    public Map<String, Object> updateFaceRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.updateFaceRequestByProductionHouse(user, id, body);
    }

    @GetMapping("/api/production-house/shortlisted-profiles")
    public List<Map<String, Object>> listShortlistedProfiles(
            @RequestParam(required = false) Long requestId,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.listSharedProfilesForProductionHouse(user, requestId);
    }

    @PostMapping("/api/production-house/shortlisted-profiles/{id}/decision")
    public Map<String, Object> decideProfile(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.decideShortlistedProfile(
                user, id, body != null ? body.get("decision") : "", body != null ? body.get("note") : null);
    }

    @PostMapping("/api/production-house/face-requests/{id}/request-more")
    public Map<String, Object> requestMoreProfiles(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.requestMoreProfilesForRequest(user, id, body != null ? body.get("note") : null);
    }

    @PostMapping("/api/production-house/face-requests/{id}/complete")
    public Map<String, Object> markCompleted(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.markCompletedByProductionHouse(user, id);
    }

    @PostMapping("/api/production-house/face-requests/{id}/confirmed-list")
    public Map<String, Object> sendConfirmedList(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return extendedService.sendConfirmedListToCastingCompany(user, id, body);
    }

    @GetMapping("/api/production-house/messages/inbox")
    public Map<String, Object> messageInbox(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return messagingService.listInboxForProductionHouse(user, q, status);
    }

    @GetMapping("/api/production-house/face-requests/{id}/messages")
    public List<Map<String, Object>> listMessages(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return messagingService.listMessagesForProductionHouse(user, id);
    }

    @PostMapping(value = "/api/production-house/face-requests/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> postMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messagingService.postMessageFromProductionHouse(user, id, body, null));
    }

    @PostMapping(value = "/api/production-house/face-requests/{id}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> postMessageMultipart(
            @PathVariable("id") Long id,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "attachmentFile", required = false) MultipartFile attachmentFile,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messagingService.postMessageFromProductionHouse(user, id, new LinkedHashMap<>(params), attachmentFile));
    }

    @GetMapping("/api/production-house/notifications")
    public List<Map<String, Object>> notifications(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.listProductionHouseNotifications(user);
    }

    @PostMapping("/api/production-house/notifications/read-all")
    public Map<String, Object> markNotificationsRead(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return workflowService.markAllProductionHouseNotificationsRead(user);
    }

    @GetMapping("/api/face-requests/files/{fileName}")
    public ResponseEntity<Resource> viewReferenceFile(@PathVariable("fileName") String fileName, HttpServletRequest request) {
        // Require authenticated session (Production House, Casting Company, or Admin)
        if (request.getSession(false) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Resource res = workflowService.loadReferenceFile(fileName);
        MediaType mt = MediaType.APPLICATION_OCTET_STREAM;
        try {
            String ct = Files.probeContentType(res.getFile().toPath());
            if (ct != null) mt = MediaType.parseMediaType(ct);
        } catch (Exception ignored) {}
        return ResponseEntity.ok().contentType(mt).body(res);
    }
}
