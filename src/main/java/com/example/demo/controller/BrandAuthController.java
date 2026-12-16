package com.example.demo.controller;

import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.LoginRequest;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.EmailOtpService;
import com.example.demo.service.RoleAuthService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/brands")
public class BrandAuthController {

    private final RoleAuthService roleAuthService;
    private final UserAccountRepository accounts;
    private final BrandProfileRepository brandProfiles;
    private final EmailOtpService emailOtpService;

    public BrandAuthController(RoleAuthService roleAuthService, UserAccountRepository accounts, BrandProfileRepository brandProfiles, EmailOtpService emailOtpService) {
        this.roleAuthService = roleAuthService;
        this.accounts = accounts;
        this.brandProfiles = brandProfiles;
        this.emailOtpService = emailOtpService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return roleAuthService.login(UserRole.BRAND, request);
    }

    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AuthResponse> register(
            @RequestParam("fullName") String fullName,
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "address", required = false) String address,
            @RequestParam("organizationName") String organizationName,
            @RequestParam("documentType") String documentType,
            @RequestParam("documentNumber") String documentNumber,
            @RequestParam("documentFile") MultipartFile documentFile,
            @RequestParam(value = "referralCode", required = false) String referralCode
    ) {
        ResponseEntity<AuthResponse> res = roleAuthService.registerWithDocuments(
                UserRole.BRAND, fullName, email, password, organizationName, documentType, documentNumber, documentFile, referralCode, phone);
        if (res.getStatusCode().is2xxSuccessful() && email != null && !email.isBlank()) {
            String normEmail = email.trim().toLowerCase();
            if (brandProfiles.findByAccountEmailIgnoreCase(normEmail).isEmpty()) {
                BrandProfile profile = new BrandProfile();
                profile.setAccountEmail(normEmail);
                profile.setBrandName(organizationName != null ? organizationName.trim() : "");
                if (address != null && !address.isBlank()) {
                    profile.setPermanentAddress(address.trim());
                }
                brandProfiles.save(profile);
            }
        }
        return res;
    }

    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthResponse> register(@RequestBody Map<String, String> request) {
        String fullName = request.getOrDefault("fullName", "").trim();
        String email = request.getOrDefault("email", "").trim().toLowerCase();
        String password = request.getOrDefault("password", "");
        String organization = request.getOrDefault("organizationName", "").trim();
        String address = request.getOrDefault("address", "").trim();
        if (fullName.isBlank() || email.isBlank() || password.length() < 6 || organization.isBlank() || address.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contact name, company name, address, valid email, and a password of at least 6 characters are required.");
        if (accounts.existsByEmailAndRole(email, UserRole.BRAND))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A Brand account with this email already exists.");
        emailOtpService.consumeVerifiedEmailOtp(email, UserRole.BRAND);
        UserAccount account = new UserAccount(fullName, email, password, UserRole.BRAND);
        account.setOrganizationName(organization);
        account.setEmailVerified(true);
        account.setEmailVerifiedAt(java.time.LocalDateTime.now());
        account.setVerificationStatus(VerificationStatus.PENDING);
        UserAccount saved = accounts.save(account);
        BrandProfile profile = new BrandProfile(); profile.setAccountEmail(email); profile.setBrandName(organization); profile.setPermanentAddress(address); brandProfiles.save(profile);
        emailOtpService.notifyAdminsOfNewRegistration(saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(true, "Brand registration submitted! Your email is verified and your account is waiting for Admin approval.", fullName, email, "BRAND", null, null, null, null, null, null, "/brand/onboarding"));
    }
}
