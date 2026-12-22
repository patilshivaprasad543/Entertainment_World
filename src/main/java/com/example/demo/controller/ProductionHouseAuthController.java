package com.example.demo.controller;

import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.LoginRequest;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.RoleAuthService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/production-house")
public class ProductionHouseAuthController {

    private final RoleAuthService roleAuthService;
    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;

    public ProductionHouseAuthController(
            RoleAuthService roleAuthService,
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService
    ) {
        this.roleAuthService = roleAuthService;
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return roleAuthService.login(UserRole.PRODUCTION_HOUSE, request);
    }

    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> register(
            @RequestParam Map<String, String> params,
            @RequestParam("companyRegCert") MultipartFile companyRegCert,
            @RequestParam("gstOrPan") MultipartFile gstOrPan,
            @RequestParam(value = "addressProof", required = false) MultipartFile addressProof,
            @RequestParam(value = "associationCard", required = false) MultipartFile associationCard,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(verificationService.registerProductionHouse(
                        params, companyRegCert, gstOrPan, addressProof, associationCard, request));
    }

    @PostMapping(value = "/resubmit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> resubmit(
            @RequestParam Map<String, String> params,
            @RequestParam(value = "companyRegCert", required = false) MultipartFile companyRegCert,
            @RequestParam(value = "gstOrPan", required = false) MultipartFile gstOrPan,
            @RequestParam(value = "addressProof", required = false) MultipartFile addressProof,
            @RequestParam(value = "associationCard", required = false) MultipartFile associationCard,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        return verificationService.resubmitApplication(
                user, params, companyRegCert, gstOrPan, addressProof, associationCard);
    }
}
