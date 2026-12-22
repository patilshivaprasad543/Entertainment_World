package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.AdminActionLogRepository;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/production-houses")
public class AdminProductionHouseController {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final AdminActionLogRepository actionLogRepo;
    private final NotificationRepository notifRepo;

    public AdminProductionHouseController(
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService,
            AdminActionLogRepository actionLogRepo,
            NotificationRepository notifRepo
    ) {
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.actionLogRepo = actionLogRepo;
        this.notifRepo = notifRepo;
    }

    @GetMapping
    public List<Map<String, Object>> listApplications(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return verificationService.listApplicationsForAdmin(status, city, dateFrom, dateTo, q);
    }

    @GetMapping("/{id}")
    public Map<String, Object> getApplicationDetail(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return verificationService.getApplicationDetailForAdmin(id);
    }

    @GetMapping("/{id}/documents/{docId}")
    public ResponseEntity<Resource> viewOrDownloadDocument(
            @PathVariable("id") Long id,
            @PathVariable("docId") Long docId,
            @RequestParam(defaultValue = "false") boolean download,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        ProductionHouseVerificationService.DocumentResource docRes =
                verificationService.loadDocumentForAdmin(id, docId);
        MediaType mt;
        try {
            mt = MediaType.parseMediaType(docRes.document().getContentType());
        } catch (Exception ignored) {
            mt = MediaType.APPLICATION_OCTET_STREAM;
        }
        String disp = (download ? "attachment" : "inline") + "; filename=\"" + docRes.document().getOriginalFileName().replace("\"", "_") + "\"";
        return ResponseEntity.ok()
                .contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, disp)
                .body(docRes.resource());
    }

    @PostMapping("/{id}/decision")
    public Map<String, Object> decide(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String action = body != null ? body.get("action") : "";
        String note = body != null ? (body.get("note") != null ? body.get("note") : body.get("reason")) : "";
        return verificationService.updateApplicationStatus(admin, id, action, note);
    }

    @GetMapping("/notifications")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> adminNotifications(HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return notifRepo.findByRecipientUserIdAndRecipientRoleOrderByCreatedAtDescIdDesc(admin.getId(), "ADMIN").stream().map(n -> Map.<String, Object>of(
                "id", n.getId(),
                "title", n.getTitle(),
                "message", n.getMessage(),
                "type", n.getType(),
                "referenceId", n.getReferenceId() == null ? 0L : n.getReferenceId(),
                "readFlag", n.isReadFlag(),
                "createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : ""
        )).toList();
    }

    @GetMapping("/action-logs")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> recentActionLogs(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return actionLogRepo.findTop100ByOrderByActionAtDescIdDesc().stream().map(l -> {
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("productionHouseId", l.getProductionHouse() != null ? l.getProductionHouse().getId() : null);
            m.put("companyName", l.getProductionHouse() != null ? l.getProductionHouse().getCompanyName() : "Production House");
            m.put("adminName", l.getAdminName() != null ? l.getAdminName() : "Admin");
            m.put("action", l.getAction());
            m.put("previousStatus", l.getPreviousStatus() == null ? "" : l.getPreviousStatus());
            m.put("newStatus", l.getNewStatus());
            m.put("noteOrReason", l.getNoteOrReason() == null ? "" : l.getNoteOrReason());
            m.put("actionAt", l.getActionAt() != null ? l.getActionAt().toString() : "");
            return m;
        }).toList();
    }
}
