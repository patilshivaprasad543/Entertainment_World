package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.SuperAdmin;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.SuperAdminRepository;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lists available authentication modules and manages server-side session checks/logout.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final SessionAuthService sessionAuthService;
    private final PortalBridgeService portalBridgeService;
    private final SuperAdminRepository superAdminRepository;
    private final CastingCompanyRepository castingCompanyRepository;

    public AuthController(
            SessionAuthService sessionAuthService,
            PortalBridgeService portalBridgeService,
            SuperAdminRepository superAdminRepository,
            CastingCompanyRepository castingCompanyRepository
    ) {
        this.sessionAuthService = sessionAuthService;
        this.portalBridgeService = portalBridgeService;
        this.superAdminRepository = superAdminRepository;
        this.castingCompanyRepository = castingCompanyRepository;
    }

    @GetMapping("/modules")
    public List<Map<String, String>> listModules() {
        return Arrays.stream(UserRole.values())
                .map(role -> Map.of(
                        "role", role.name(),
                        "displayName", role.getDisplayName(),
                        "dashboardUrl", role.getDashboardUrl()
                ))
                .toList();
    }

    @GetMapping("/session")
    public ResponseEntity<Map<String, Object>> currentSession(
            HttpServletRequest request,
            @org.springframework.web.bind.annotation.RequestParam(value = "role", required = false) String requestedRole) {
        java.util.Optional<UserAccount> current = (requestedRole != null && !requestedRole.isBlank())
                ? sessionAuthService.getCurrentUserForPortal(request, requestedRole)
                : sessionAuthService.getCurrentUser(request);
        if (current.isPresent()) {
            return ResponseEntity.ok(portalBridgeService.toSessionUserMap(current.get()));
        }

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object portalRole = session.getAttribute(SessionAuthHelper.SESSION_ROLE);
            Object portalId = session.getAttribute(SessionAuthHelper.SESSION_USER_ID);
            if (SessionAuthHelper.ROLE_ADMIN.equals(portalRole) && portalId instanceof Long adminId) {
                SuperAdmin admin = superAdminRepository.findById(adminId).filter(SuperAdmin::isActive).orElse(null);
                if (admin != null) {
                    portalBridgeService.establishUnifiedSessionFromAdmin(request, admin, null);
                    return sessionAuthService.getCurrentUser(request)
                            .map(u -> ResponseEntity.ok(portalBridgeService.toSessionUserMap(u)))
                            .orElseGet(() -> {
                                Map<String, Object> m = new LinkedHashMap<>();
                                m.put("id", admin.getId());
                                m.put("fullName", admin.getFullName());
                                m.put("email", admin.getEmail());
                                m.put("role", UserRole.ADMIN.name());
                                m.put("displayName", UserRole.ADMIN.getDisplayName());
                                m.put("dashboardUrl", UserRole.ADMIN.getDashboardUrl());
                                return ResponseEntity.ok(m);
                            });
                }
            }
            if (SessionAuthHelper.ROLE_COMPANY.equals(portalRole) && portalId instanceof Long companyId) {
                CastingCompany company = castingCompanyRepository.findById(companyId).orElse(null);
                if (company != null) {
                    portalBridgeService.establishUnifiedSessionFromCompany(request, company, null);
                    return sessionAuthService.getCurrentUser(request)
                            .map(u -> ResponseEntity.ok(portalBridgeService.toSessionUserMap(u)))
                            .orElse(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
                }
            }
        }

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request) {
        sessionAuthService.clearSession(request);
        return ResponseEntity.ok(Map.of("success", true, "message", "Signed out cleanly"));
    }
}
