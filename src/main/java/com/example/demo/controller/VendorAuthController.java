package com.example.demo.controller;

import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.LoginRequest;
import com.example.demo.model.UserRole;
import com.example.demo.service.RoleAuthService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/auth/vendors")
public class VendorAuthController {

    private final RoleAuthService roleAuthService;

    public VendorAuthController(RoleAuthService roleAuthService) {
        this.roleAuthService = roleAuthService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return roleAuthService.login(UserRole.VENDOR, request);
    }

    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AuthResponse> register(
            @RequestParam("fullName") String fullName,
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            @RequestParam("organizationName") String organizationName,
            @RequestParam(name = "designation", required = false) String designation,
            @RequestParam(name = "phone", required = false) String phone,
            @RequestParam(name = "alternatePhone", required = false) String alternatePhone,
            @RequestParam(name = "yearsInBusiness", required = false) Integer yearsInBusiness,
            @RequestParam(name = "venuesManaged", required = false) Integer venuesManaged,
            @RequestParam(name = "country", required = false) String country,
            @RequestParam(name = "state", required = false) String state,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "area", required = false) String area,
            @RequestParam(name = "address", required = false) String address,
            @RequestParam(name = "pincode", required = false) String pincode,
            @RequestParam(name = "websiteUrl", required = false) String websiteUrl,
            @RequestParam(name = "bio", required = false) String bio,
            @RequestParam(name = "aboutUs", required = false) String aboutUs,
            @RequestParam("documentType") String documentType,
            @RequestParam("documentNumber") String documentNumber,
            @RequestParam("documentFile") MultipartFile documentFile,
            @RequestParam(name = "logoFile", required = false) MultipartFile logoFile,
            @RequestParam(name = "coverFile", required = false) MultipartFile coverFile,
            @RequestParam(name = "acceptedTerms", defaultValue = "false") boolean acceptedTerms,
            @RequestParam(name = "acceptedPrivacyPolicy", defaultValue = "false") boolean acceptedPrivacyPolicy,
            @RequestParam(name = "referralCode", required = false) String referralCode,
            @RequestParam(name = "selectedCategories", required = false) String selectedCategories,
            @RequestParam(name = "categoryDetailsJson", required = false) String categoryDetailsJson
    ) {
        return roleAuthService.registerVendorWithProfile(
                fullName, email, password, organizationName,
                designation, phone, alternatePhone, yearsInBusiness, venuesManaged,
                country, state, city, pincode, websiteUrl, bio, aboutUs,
                documentType, documentNumber, documentFile, logoFile, coverFile,
                acceptedTerms, acceptedPrivacyPolicy, referralCode, selectedCategories, categoryDetailsJson,
                area, address
        );
    }
}
