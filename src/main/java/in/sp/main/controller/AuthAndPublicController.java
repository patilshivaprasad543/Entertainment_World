package in.sp.main.controller;

import com.example.demo.service.CastingLiveStatsService;
import com.example.demo.service.PortalBridgeService;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.SuperAdmin;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.SubscriptionPassRepository;
import in.sp.main.repository.SuperAdminRepository;
import in.sp.main.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * Handles public landing data, Casting Company registration with KYC document uploads,
 * and unified session login/logout for both Casting Companies and Super Admins.
 */
@RestController
@RequestMapping("/api")
public class AuthAndPublicController {

    private final CastingCompanyRepository companyRepo;
    private final SuperAdminRepository adminRepo;
    private final SubscriptionPassRepository passRepo;
    private final ArtistProfileRepository artistRepo;
    private final FileStorageService fileStorage;
    private final PasswordService passwordService;
    private final NotificationService notificationService;
    private final DataSeedService seedService;
    private final SessionAuthHelper authHelper;
    private final PortalBridgeService portalBridgeService;
    private final CastingMediaJsonHelper mediaJsonHelper;
    private final com.example.demo.service.EmailOtpService emailOtpService;
    private final CastingLiveStatsService castingLiveStatsService;

    public AuthAndPublicController(CastingCompanyRepository companyRepo,
                                   SuperAdminRepository adminRepo,
                                   SubscriptionPassRepository passRepo,
                                   ArtistProfileRepository artistRepo,
                                   FileStorageService fileStorage,
                                   PasswordService passwordService,
                                   NotificationService notificationService,
                                   DataSeedService seedService,
                                   SessionAuthHelper authHelper,
                                   PortalBridgeService portalBridgeService,
                                   CastingMediaJsonHelper mediaJsonHelper,
                                   com.example.demo.service.EmailOtpService emailOtpService,
                                   CastingLiveStatsService castingLiveStatsService) {
        this.companyRepo = companyRepo;
        this.adminRepo = adminRepo;
        this.passRepo = passRepo;
        this.artistRepo = artistRepo;
        this.fileStorage = fileStorage;
        this.passwordService = passwordService;
        this.notificationService = notificationService;
        this.seedService = seedService;
        this.authHelper = authHelper;
        this.portalBridgeService = portalBridgeService;
        this.mediaJsonHelper = mediaJsonHelper;
        this.emailOtpService = emailOtpService;
        this.castingLiveStatsService = castingLiveStatsService;
    }

    @GetMapping("/public/casting-live-stats")
    public ResponseEntity<?> getCastingLiveStats() {
        return ResponseEntity.ok(castingLiveStatsService.getCastingLiveStats());
    }

    @GetMapping("/public/passes")
    public ResponseEntity<?> getPublicPasses() {
        return ResponseEntity.ok(passRepo.findAllByOrderByDisplayOrderAsc());
    }

    @GetMapping("/public/landing-data")
    public ResponseEntity<?> getLandingData() {
        List<ArtistProfile> artists = artistRepo.findAll();
        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        for (ArtistProfile a : artists) {
            categoryCounts.merge(a.getCategory(), 1L, Long::sum);
        }
        List<Map<String, Object>> approvedStudios = companyRepo.findAll().stream()
                .filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus())
                        && !"Suspended".equalsIgnoreCase(c.getAccountSuspension()))
                .limit(12)
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("companyName", c.getCompanyName());
                    m.put("organizationType", c.getOrganizationType() == null ? "Casting Studio" : c.getOrganizationType());
                    m.put("city", c.getCity() == null ? "" : c.getCity());
                    m.put("verifiedBadge", c.isVerifiedBadge());
                    return m;
                }).toList();
        Map<String, Object> liveStats = castingLiveStatsService.getCastingLiveStats();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("passes", passRepo.findAllByOrderByDisplayOrderAsc());
        out.put("categoryCounts", categoryCounts);
        out.put("artistsCount", liveStats.get("actorsRegisteredCount"));
        out.put("approvedStudiosCount", liveStats.get("approvedStudiosCount"));
        out.put("liveStats", liveStats);
        out.put("approvedStudios", approvedStudios);
        out.put("featuredArtists", artists.stream().limit(8).map(a -> Map.of(
                "id", a.getId(),
                "fullName", a.getFullName(),
                "category", a.getCategory(),
                "city", a.getCity(),
                "avatarUrl", a.getAvatarUrl() == null ? "" : a.getAvatarUrl(),
                "hasVideo", a.isHasVideo(),
                "videoTitle", a.getVideoTitle() == null ? "" : a.getVideoTitle(),
                "videoUrl", a.getVideoUrl() == null ? "" : a.getVideoUrl()
        )).toList());
        return ResponseEntity.ok(out);
    }

    @PostMapping(value = "/auth/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public ResponseEntity<?> registerCastingCompany(
            @RequestParam String representativeName,
            @RequestParam String companyName,
            @RequestParam String companyEmail,
            @RequestParam String contactNumber,
            @RequestParam String password,
            @RequestParam String confirmPassword,
            @RequestParam(required = false) String website,
            @RequestParam String companyAddress,
            @RequestParam String city,
            @RequestParam String state,
            @RequestParam String country,
            @RequestParam(required = false) Integer yearEstablished,
            @RequestParam String companyDescription,
            @RequestParam(required = false) String gstNumber,
            @RequestParam(required = false) String panNumber,
            @RequestParam(required = false) String organizationType,
            @RequestParam(required = false) String talentSought,
            @RequestParam(required = false) String projectTypesInterest,
            @RequestParam(defaultValue = "false") boolean termsAccepted,
            @RequestParam("companyLogo") MultipartFile companyLogo,
            @RequestParam(value = "gstCertificate", required = false) MultipartFile gstCertificate,
            @RequestParam(value = "companyRegistrationCertificate", required = false) MultipartFile companyRegistrationCertificate,
            @RequestParam(value = "panDocument", required = false) MultipartFile panDocument,
            @RequestParam(value = "businessAddressProof", required = false) MultipartFile businessAddressProof,
            @RequestParam(value = "authorizationLetter", required = false) MultipartFile authorizationLetter,
            @RequestParam(required = false) String referralCode,
            HttpSession session,
            HttpServletRequest request
    ) {
        if (!termsAccepted) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please accept the Terms & Conditions and Privacy Policy."));
        }
        String cleanRep = trimToNull(representativeName, 150);
        String cleanCompany = trimToNull(companyName, 200);
        String cleanEmail = companyEmail == null ? "" : companyEmail.trim().toLowerCase(Locale.ROOT);
        String cleanPhone = trimToNull(contactNumber, 40);
        String cleanAddress = trimToNull(companyAddress, 600);
        String cleanCity = trimToNull(city, 120);
        String cleanState = trimToNull(state, 120);
        String cleanCountry = trimToNull(country, 120);
        String cleanDesc = trimOrNull(companyDescription);

        if (cleanRep == null || cleanCompany == null || cleanEmail.isBlank() || !cleanEmail.contains("@")
                || cleanPhone == null || cleanAddress == null || cleanCity == null
                || cleanState == null || cleanCountry == null || cleanDesc == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please fill in all required company and representative fields."));
        }
        if (cleanEmail.length() > 160) {
            return ResponseEntity.badRequest().body(Map.of("error", "Company email must be 160 characters or fewer."));
        }
        int maxYear = java.time.LocalDate.now().getYear() + 1;
        if (yearEstablished != null && (yearEstablished < 1900 || yearEstablished > maxYear)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Year established must be between 1900 and " + maxYear + "."));
        }
        if (password == null || password.length() < 8) {
            return ResponseEntity.badRequest().body(Map.of("error", "Password must contain at least 8 characters."));
        }
        if (!password.equals(confirmPassword)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Password and Confirm Password do not match."));
        }
        if (companyLogo == null || companyLogo.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Company logo is required."));
        }
        if (companyRepo.existsByCompanyEmailIgnoreCase(cleanEmail) ||
                adminRepo.findByEmailIgnoreCase(cleanEmail).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "An account with this business email already exists."));
        }
        com.example.demo.model.UserAccount referrer;
        try {
            referrer = portalBridgeService.resolveValidReferrer(referralCode);
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getReason() != null ? ex.getReason() : "Invalid referral code."));
        }

        // Validate OTP before writing files or saving so failed attempts never burn a verified OTP
        emailOtpService.assertVerifiedEmailOtp(cleanEmail, com.example.demo.model.UserRole.CASTING);

        CastingCompany c = new CastingCompany();
        c.setRepresentativeName(cleanRep);
        c.setPasswordHash(passwordService.hash(password));
        c.setOrganizationType(trimToNull(organizationType, 120));
        c.setTalentSought(trimToNull(talentSought, 160));
        c.setProjectTypesInterest(trimToNull(projectTypesInterest, 180));
        c.setCompanyName(cleanCompany);
        c.setCompanyLogoPath(trimToNull(fileStorage.store(companyLogo, "logos"), 500));
        c.setCompanyEmail(cleanEmail);
        c.setContactNumber(cleanPhone);
        c.setWebsite(trimToNull(website, 300));
        c.setCompanyAddress(cleanAddress);
        c.setCity(cleanCity);
        c.setState(cleanState);
        c.setCountry(cleanCountry);
        c.setYearEstablished(yearEstablished);
        c.setCompanyDescription(cleanDesc);
        c.setGstNumber(trimToNull(gstNumber, 40));
        c.setPanNumber(trimToNull(panNumber, 30));
        c.setTermsAccepted(true);

        if (gstCertificate != null && !gstCertificate.isEmpty()) {
            c.setGstCertificatePath(trimToNull(fileStorage.store(gstCertificate, "docs"), 500));
        }
        if (companyRegistrationCertificate != null && !companyRegistrationCertificate.isEmpty()) {
            c.setCompanyRegistrationCertificatePath(trimToNull(fileStorage.store(companyRegistrationCertificate, "docs"), 500));
        }
        if (panDocument != null && !panDocument.isEmpty()) {
            c.setPanDocumentPath(trimToNull(fileStorage.store(panDocument, "docs"), 500));
        }
        if (businessAddressProof != null && !businessAddressProof.isEmpty()) {
            c.setBusinessAddressProofPath(trimToNull(fileStorage.store(businessAddressProof, "docs"), 500));
        }
        if (authorizationLetter != null && !authorizationLetter.isEmpty()) {
            c.setAuthorizationLetterPath(trimToNull(fileStorage.store(authorizationLetter, "docs"), 500));
        }

        // Strict initial verification state awaiting Super Admin
        c.setAccountStatus("Pending");
        c.setEmailVerification("Verified");
        c.setMobileVerification("Not verified");
        c.setDocumentVerification("Pending");
        c.setAccountSuspension("Active");
        c.setVerifiedBadge(false);
        c.setSubscriptionActive(false);
        c.setShowreelVideosJson("[]");
        c.setPortfolioPhotosJson(mediaJsonHelper.toPhotosJson(
                c.getCompanyLogoPath() != null && !c.getCompanyLogoPath().isBlank() ? List.of(c.getCompanyLogoPath()) : List.of()));

        CastingCompany saved = companyRepo.save(c);
        seedService.createDefaultFolders(saved.getId());
        com.example.demo.model.UserAccount castingAccount = portalBridgeService.syncUserAccountFromCastingCompany(saved, password);
        portalBridgeService.applyValidatedReferral(castingAccount, referrer);
        emailOtpService.consumeVerifiedEmailOtp(cleanEmail, com.example.demo.model.UserRole.CASTING);
        emailOtpService.notifyAdminsOfNewRegistration(castingAccount);
        notificationService.notifyCompany(saved.getId(), saved.getCompanyEmail(),
                "Registration Submitted for Verification",
                "Welcome to Entertainment World! Your casting company request has been submitted for verification.");

        // Sign the newly registered company into both the Legacy Status session and Unified Portal session
        authHelper.establishCompanySession(session, saved);
        if (request != null) {
            portalBridgeService.establishUnifiedSessionFromCompany(request, saved, password);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Registration submitted! Your company details are under verification review.",
                "company", authHelper.toSafeCompanyMap(saved),
                "redirectTarget", "/company-status.html"
        ));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body, HttpSession session, HttpServletRequest request) {
        String email = body.getOrDefault("email", "").trim();
        String password = body.getOrDefault("password", "");
        String portal = body.getOrDefault("portal", "AUTO"); // AUTO, ADMIN, COMPANY

        if (email.isBlank() || password.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email and password are required."));
        }

        if (!"COMPANY".equalsIgnoreCase(portal)) {
            Optional<SuperAdmin> adminOpt = adminRepo.findByEmailIgnoreCase(email);
            if (adminOpt.isPresent()) {
                SuperAdmin admin = adminOpt.get();
                if (!admin.isActive() || !passwordService.matches(password, admin.getPasswordHash())) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("error", "Invalid Super Admin credentials."));
                }
                portalBridgeService.establishUnifiedSessionFromAdmin(request, admin, password);
                return ResponseEntity.ok(Map.of(
                        "role", SessionAuthHelper.ROLE_ADMIN,
                        "admin", authHelper.toSafeAdminMap(admin),
                        "redirectTarget", "/admin/dashboard.html"
                ));
            }
            if ("ADMIN".equalsIgnoreCase(portal)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid Super Admin credentials."));
            }
        }

        Optional<CastingCompany> companyOpt = companyRepo.findByCompanyEmailIgnoreCase(email);
        if (companyOpt.isEmpty() || !passwordService.matches(password, companyOpt.get().getPasswordHash())) {
            Optional<com.example.demo.model.UserAccount> castingUserOpt =
                    portalBridgeService.findAuthenticatedCastingUser(email, password);
            if (castingUserOpt.isEmpty()) {
                PortalBridgeService.TeamMemberLoginResult teamResult =
                        portalBridgeService.authenticateCastingTeamMember(email, password);
                if (teamResult != null) {
                    if (!teamResult.authenticated()) {
                        return ResponseEntity.status(teamResult.errorStatus())
                                .body(Map.of("error", teamResult.errorMessage()));
                    }
                    portalBridgeService.establishUnifiedSessionFromTeamMember(request, teamResult.company(), teamResult.member());
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("role", SessionAuthHelper.ROLE_COMPANY);
                    out.put("company", authHelper.toSafeCompanyMap(teamResult.company()));
                    out.put("teamMember", authHelper.toSafeTeamMemberMap(teamResult.member()));
                    out.put("redirectTarget", authHelper.computeRedirectTarget(teamResult.company()));
                    return ResponseEntity.ok(out);
                }
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid business email / Login ID or password."));
            }
            com.example.demo.model.UserAccount castingUser = castingUserOpt.get();
            if (castingUser.isSuspended()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Your account has been suspended by Admin."));
            }
            if (castingUser.getVerificationStatus() == com.example.demo.model.VerificationStatus.REJECTED) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Your verification request was rejected by Admin."));
            }
            String redirectTarget = portalBridgeService.establishUnifiedSession(request, castingUser, password);
            CastingCompany bridgedCompany = companyRepo.findByCompanyEmailIgnoreCase(email.trim().toLowerCase())
                    .orElseGet(() -> portalBridgeService.ensureCastingCompanyForUser(castingUser, password));
            return ResponseEntity.ok(Map.of(
                    "role", SessionAuthHelper.ROLE_COMPANY,
                    "company", authHelper.toSafeCompanyMap(bridgedCompany),
                    "redirectTarget", redirectTarget
            ));
        }

        CastingCompany company = companyOpt.get();
        authHelper.clearTeamMemberSession(request.getSession(true));
        portalBridgeService.establishUnifiedSessionFromCompany(request, company, password);

        return ResponseEntity.ok(Map.of(
                "role", SessionAuthHelper.ROLE_COMPANY,
                "company", authHelper.toSafeCompanyMap(company),
                "redirectTarget", authHelper.computeRedirectTarget(company)
        ));
    }

    @GetMapping("/auth/me")
    public ResponseEntity<?> currentSession(HttpSession session) {
        Object role = session.getAttribute(SessionAuthHelper.SESSION_ROLE);
        Object id = session.getAttribute(SessionAuthHelper.SESSION_USER_ID);
        if (SessionAuthHelper.ROLE_ADMIN.equals(role) && id instanceof Long adminId) {
            return adminRepo.findById(adminId)
                    .<ResponseEntity<?>>map(a -> ResponseEntity.ok(Map.of(
                            "authenticated", true,
                            "role", SessionAuthHelper.ROLE_ADMIN,
                            "admin", authHelper.toSafeAdminMap(a),
                            "redirectTarget", "/admin/dashboard.html"
                    )))
                    .orElse(ResponseEntity.ok(Map.of("authenticated", false)));
        }
        if (SessionAuthHelper.ROLE_COMPANY.equals(role) && id instanceof Long companyId) {
            return companyRepo.findById(companyId)
                    .<ResponseEntity<?>>map(c -> {
                        Map<String, Object> out = new LinkedHashMap<>();
                        out.put("authenticated", true);
                        out.put("role", SessionAuthHelper.ROLE_COMPANY);
                        out.put("company", authHelper.toSafeCompanyMap(c));
                        Map<String, Object> tm = authHelper.resolveSessionTeamMemberMap(session);
                        if (tm != null) {
                            out.put("teamMember", tm);
                        }
                        out.put("redirectTarget", authHelper.computeRedirectTarget(c));
                        return ResponseEntity.ok(out);
                    })
                    .orElse(ResponseEntity.ok(Map.of("authenticated", false)));
        }
        return ResponseEntity.ok(Map.of("authenticated", false));
    }

    private String trimOrNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private String trimToNull(String val, int maxLen) {
        String trimmed = trimOrNull(val);
        if (trimmed == null) return null;
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }
}
