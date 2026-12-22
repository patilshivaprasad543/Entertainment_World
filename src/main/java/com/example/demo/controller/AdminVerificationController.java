package com.example.demo.controller;

import com.example.demo.dto.VerificationItemDto;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.AuditLogService;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.RoleAuthService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/verifications")
public class AdminVerificationController {

    private static final List<UserRole> VERIFIABLE_ROLES =
            List.of(UserRole.ACTOR, UserRole.VENDOR, UserRole.EVENT_MANAGEMENT, UserRole.CASTING, UserRole.PRODUCTION_HOUSE, UserRole.BRAND, UserRole.INVESTOR);

    private final SessionAuthService sessionAuthService;
    private final UserAccountRepository userAccountRepository;
    private final PortalBridgeService portalBridgeService;
    private final AuditLogService auditLogService;
    private final com.example.demo.service.EmailOtpService emailOtpService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.ProductionHouseRepository productionHouseRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.VerificationDocumentRepository phDocRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.ProductionHouseVerificationService phVerificationService;

    public AdminVerificationController(
            SessionAuthService sessionAuthService,
            UserAccountRepository userAccountRepository,
            PortalBridgeService portalBridgeService,
            AuditLogService auditLogService,
            com.example.demo.service.EmailOtpService emailOtpService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.userAccountRepository = userAccountRepository;
        this.portalBridgeService = portalBridgeService;
        this.auditLogService = auditLogService;
        this.emailOtpService = emailOtpService;
    }

    @GetMapping
    public List<VerificationItemDto> listVerifications(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return userAccountRepository.findByRoleInOrderByIdDesc(VERIFIABLE_ROLES)
                .stream()
                .map(user -> new VerificationItemDto(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getRole().name(),
                        user.getRole().getDisplayName(),
                        user.getOrganizationName(),
                        user.getDocumentType(),
                        user.getDocumentNumber(),
                        user.getDocumentFileName(),
                        user.getVerificationStatus() == null
                                ? VerificationStatus.APPROVED.name()
                                : user.getVerificationStatus().name(),
                        user.getPhone(),
                        user.getCity(),
                        user.getPortfolioOrBio()
                ))
                .toList();
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<Map<String, String>> approve(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return updateStatus(id, VerificationStatus.APPROVED, "Account approved. User can now log in.", null, admin);
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<Map<String, String>> reject(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String reason = body == null ? null : body.get("reason");
        return updateStatus(id, VerificationStatus.REJECTED, "Account verification rejected.", reason, admin);
    }

    @GetMapping("/{id}/document")
    public ResponseEntity<Resource> viewDocument(@PathVariable("id") Long id, HttpServletRequest request) throws IOException {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        UserAccount user = userAccountRepository.findById(id).orElse(null);
        if (user == null) {
            return ResponseEntity.notFound().build();
        }
        if (user.getRole() == UserRole.PRODUCTION_HOUSE && productionHouseRepository != null && phDocRepository != null && phVerificationService != null) {
            var phOpt = productionHouseRepository.findByUserAccountId(user.getId());
            if (phOpt.isPresent()) {
                var docs = phDocRepository.findByProductionHouseIdOrderByIdAsc(phOpt.get().getId());
                if (!docs.isEmpty()) {
                    var docRes = phVerificationService.loadDocumentForAdmin(phOpt.get().getId(), docs.get(0).getId());
                    MediaType mt;
                    try { mt = MediaType.parseMediaType(docRes.document().getContentType()); }
                    catch (Exception ignored) { mt = MediaType.APPLICATION_OCTET_STREAM; }
                    return ResponseEntity.ok()
                            .contentType(mt)
                            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + docRes.document().getOriginalFileName().replace("\"", "_") + "\"")
                            .body(docRes.resource());
                }
            }
        }
        if (user.getDocumentFileName() == null) {
            return ResponseEntity.notFound().build();
        }

        Path filePath = RoleAuthService.UPLOAD_DIR.resolve(user.getDocumentFileName()).normalize();
        if (!filePath.startsWith(RoleAuthService.UPLOAD_DIR) || !Files.exists(filePath)) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = new UrlResource(filePath.toUri());
        String contentType = Files.probeContentType(filePath);
        MediaType mediaType = contentType != null ? MediaType.parseMediaType(contentType) : MediaType.APPLICATION_OCTET_STREAM;

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + user.getDocumentFileName() + "\"")
                .body(resource);
    }

    private ResponseEntity<Map<String, String>> updateStatus(
            Long id, VerificationStatus status, String message, String reason, UserAccount admin) {
        return userAccountRepository.findById(id)
                .map(user -> {
                    String prev = user.getVerificationStatus() == null ? "PENDING" : user.getVerificationStatus().name();
                    user.setVerificationStatus(status);
                    user.setVerifiedAt(java.time.LocalDateTime.now());
                    user.setVerifiedBy(admin.getFullName());
                    user.setRejectionReason(status == VerificationStatus.REJECTED && reason != null && !reason.isBlank()
                            ? reason.trim() : null);
                    UserAccount saved = userAccountRepository.save(user);
                    auditLogService.record(admin, "VERIFICATION_" + status.name(), "ADMIN_VERIFICATION",
                            saved.getId(), prev, status.name(),
                            "Admin updated verification for " + saved.getEmail() + " (" + saved.getRole() + ")"
                                    + (saved.getRejectionReason() != null ? " Reason: " + saved.getRejectionReason() : ""));
                    if (saved.getRole() == UserRole.CASTING) {
                        portalBridgeService.syncCastingCompanyApproval(saved, status, admin.getFullName());
                    } else if (saved.getRole() == UserRole.INVESTOR) {
                        portalBridgeService.syncInvestorVerification(saved);
                    } else if (saved.getRole() == UserRole.PRODUCTION_HOUSE && productionHouseRepository != null && phVerificationService != null) {
                        productionHouseRepository.findByUserAccountId(saved.getId()).ifPresent(ph ->
                                phVerificationService.updateApplicationStatus(
                                        admin, ph.getId(),
                                        status == VerificationStatus.APPROVED ? "APPROVE" : "REJECT",
                                        reason != null ? reason : "Updated via Admin Verification Queue"));
                    }
                    emailOtpService.sendApprovalDecisionEmail(saved, status == VerificationStatus.APPROVED, saved.getRejectionReason());
                    return ResponseEntity.ok(Map.of("message", message, "status", status.name()));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
