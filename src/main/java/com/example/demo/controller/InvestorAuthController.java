package com.example.demo.controller;

import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.LoginRequest;
import com.example.demo.model.UserRole;
import com.example.demo.service.RoleAuthService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/auth/investors")
public class InvestorAuthController {

    private final RoleAuthService roleAuthService;

    public InvestorAuthController(RoleAuthService roleAuthService) {
        this.roleAuthService = roleAuthService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return roleAuthService.login(UserRole.INVESTOR, request);
    }

    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AuthResponse> registerMultipart(
            @RequestParam("fullName") String fullName,
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String firmName,
            @RequestParam(required = false) String minTicketSize,
            @RequestParam(required = false) String maxTicketSize,
            @RequestParam(required = false) String preferredGenres,
            @RequestParam(required = false) String investmentModel,
            @RequestParam(required = false) String bio,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String documentType,
            @RequestParam(required = false) String documentNumber,
            @RequestParam(required = false) MultipartFile documentFile,
            @RequestParam(required = false) String referralCode,
            @RequestParam(required = false) String companyName,
            @RequestParam(required = false) String companyRegNumber,
            @RequestParam(required = false) String companyPan,
            @RequestParam(required = false) String companyGstNumber
    ) {
        return roleAuthService.registerInvestor(
                fullName, email, password, firmName, minTicketSize, maxTicketSize,
                preferredGenres, investmentModel, bio, city, documentType, documentNumber, documentFile, referralCode, phone,
                companyName, companyRegNumber, companyPan, companyGstNumber
        );
    }
}
