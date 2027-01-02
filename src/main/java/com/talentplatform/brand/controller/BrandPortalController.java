package com.talentplatform.brand.controller;

import com.example.demo.model.RazorpayPaymentTransaction;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.RazorpayPaymentTransactionRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.HireRequestStatus;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.enums.WorkspaceRole;
import com.talentplatform.brand.service.WorkspaceAccessService;
import com.talentplatform.brand.service.WorkspaceAuditService;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import com.talentplatform.brand.service.SubscriptionGuardService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;

@RestController
@RequestMapping("/api/v1/brand")
public class BrandPortalController {
    private final BrandProfileRepository brands;
    private final TalentProfileRepository talents;
    private final CampaignRepository campaigns;
    private final WishlistItemRepository wishlists;
    private final HireRequestRepository requests;
    private final TeamMemberRepository members;
    private final InfluencerTeamSquadRepository squads;
    private final TalentReviewRepository reviews;
    private final NotificationRepository notifications;
    private final ChatMessageRepository messages;
    private final PaymentInvoiceRepository invoices;
    private final BrandCampaignPitchRepository pitches;
    private final SubscriptionGuardService guard;
    private final SessionAuthService sessionAuthService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.PlatformContractService platformContractService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.PlatformContractRepository platformContractRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.PlatformPaymentService platformPaymentService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.PlatformPaymentRecordRepository platformPaymentRecordRepository;
    private final UserAccountRepository userAccountRepository;
    private final PortalBridgeService portalBridgeService;
    private final VendorNotificationRepository vendorNotificationRepository;
    private final RazorpayPaymentTransactionRepository razorpayTransactionRepository;
    private final WorkspaceAccessService accessService;
    private final WorkspaceAuditService auditService;

    @Autowired(required = false)
    private com.example.demo.repository.ChatMessageRepository platformChatRepo;

    @Autowired(required = false)
    private com.example.demo.repository.NetworkConnectionRepository networkConnectionRepo;

    @Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.talentplatform.brand.service.ProductSeedingShipmentService shipmentService;

    @Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.talentplatform.brand.service.BrandProfessionalContractService contractService;

    @Autowired(required = false)
    private com.example.demo.repository.InfluencerBrandPromotionRepository influencerBrandPromotionRepo;

    @Autowired(required = false)
    private com.example.demo.repository.BrandPromotionRequestRepository brandPromoRequestRepo;

    @Autowired(required = false)
    private com.example.demo.service.ProfessionalAvailabilitySyncService availabilitySyncService;

    @Autowired(required = false)
    private com.talentplatform.brand.service.CampaignPromotionSyncService campaignPromotionSyncService;

    public BrandPortalController(BrandProfileRepository brands, TalentProfileRepository talents,
            CampaignRepository campaigns, WishlistItemRepository wishlists, HireRequestRepository requests,
            TeamMemberRepository members, InfluencerTeamSquadRepository squads, TalentReviewRepository reviews,
            NotificationRepository notifications, ChatMessageRepository messages, PaymentInvoiceRepository invoices,
            BrandCampaignPitchRepository pitches, SubscriptionGuardService guard, SessionAuthService sessionAuthService,
            UserAccountRepository userAccountRepository, PortalBridgeService portalBridgeService,
            VendorNotificationRepository vendorNotificationRepository,
            RazorpayPaymentTransactionRepository razorpayTransactionRepository,
            WorkspaceAccessService accessService,
            WorkspaceAuditService auditService) {
        this.brands = brands;
        this.talents = talents;
        this.campaigns = campaigns;
        this.wishlists = wishlists;
        this.requests = requests;
        this.members = members;
        this.squads = squads;
        this.reviews = reviews;
        this.notifications = notifications;
        this.messages = messages;
        this.invoices = invoices;
        this.pitches = pitches;
        this.guard = guard;
        this.sessionAuthService = sessionAuthService;
        this.userAccountRepository = userAccountRepository;
        this.portalBridgeService = portalBridgeService;
        this.vendorNotificationRepository = vendorNotificationRepository;
        this.razorpayTransactionRepository = razorpayTransactionRepository;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private in.sp.main.service.PasswordService passwordService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.WorkspaceJwtService workspaceJwtService;

    @PostMapping("/auth/sign-in")
    public Map<String, Object> signIn(@RequestBody Map<String, String> credentials, HttpServletRequest httpRequest) {
        String email = credentials.getOrDefault("email", "").trim().toLowerCase(Locale.ROOT);
        String password = credentials.getOrDefault("password", "");
        if (email.isBlank() || password.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and password are required.");
        }

        UserAccount user = userAccountRepository.findByEmailAndRole(email, UserRole.BRAND)
                .filter(u -> password.equals(u.getPassword())
                        || (passwordService != null && passwordService.matches(password, u.getPassword())))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials for Brand Promotions."));
        if (user.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is currently suspended by Admin.");
        }
        if (user.getVerificationStatus() == VerificationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your brand verification is still pending Admin approval.");
        }
        if (user.getVerificationStatus() == VerificationStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your brand verification request was rejected by Admin.");
        }

        String requestedRole = credentials.getOrDefault("role", credentials.getOrDefault("workspaceRole", "")).trim();
        String requestedName = credentials.getOrDefault("teamName", credentials.getOrDefault("fullName", "")).trim();

        BrandProfile profile = accessService.findWorkspaceForUser(user).orElseGet(() -> {
            BrandProfile created = portalBridgeService.ensureBrandProfileForUser(user);
            accessService.ensureOwnerAdminSeat(created, user);
            return created;
        });
        var membership = accessService.requireAccessForUser(user, profile.getId());
        WorkspaceRole effectiveRole = membership.role();
        if (!requestedRole.isBlank()) {
            WorkspaceRole reqRole = WorkspaceRole.fromString(requestedRole);
            String allowedRaw = membership.member() != null ? membership.member().getAllowedRoles() : null;
            boolean roleAllowed = reqRole == membership.role();
            if (!roleAllowed && allowedRaw != null && !allowedRaw.isBlank()) {
                for (String token : allowedRaw.split(",")) {
                    if (reqRole.name().equalsIgnoreCase(token.trim())) {
                        roleAllowed = true;
                        break;
                    }
                }
            }
            if (!roleAllowed) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Role mismatch: " + reqRole.name() + " is not enabled for this team account.");
            }
            effectiveRole = reqRole;
        }
        if (!requestedName.isBlank() && user.getFullName() != null && !user.getFullName().isBlank()
                && !requestedName.equalsIgnoreCase(user.getFullName().trim())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Team / member name does not match this workspace account.");
        }

        portalBridgeService.establishUnifiedSession(httpRequest, user, password);
        var effectiveMembership = new WorkspaceAccessService.WorkspaceMembership(
                user,
                membership.brand(),
                effectiveRole,
                membership.member()
        );
        Map<String, Object> summary = toBrandSessionSummary(profile, effectiveMembership, user, accessService.countAdminSeats(profile.getId()));
        if (workspaceJwtService != null) {
            String jwt = workspaceJwtService.issueToken(user.getId(), user.getEmail(), profile.getId(), effectiveRole.name());
            summary.put("token", jwt);
            summary.put("accessToken", jwt);
        }
        PortalBridgeService.populateReferralFields(user, userAccountRepository, summary);
        return summary;
    }

    @GetMapping("/me")
    public Map<String, Object> currentBrand(HttpServletRequest httpRequest) {
        UserAccount user = sessionAuthService.requireUser(httpRequest, UserRole.BRAND);
        BrandProfile profile = accessService.findWorkspaceForUser(user).orElseGet(() -> {
            BrandProfile created = portalBridgeService.ensureBrandProfileForUser(user);
            accessService.ensureOwnerAdminSeat(created, user);
            return created;
        });
        var membership = accessService.requireAccessForUser(user, profile.getId());
        Map<String, Object> summary = toBrandSessionSummary(profile, membership, user, accessService.countAdminSeats(profile.getId()));
        if (workspaceJwtService != null) {
            String jwt = workspaceJwtService.issueToken(user.getId(), user.getEmail(), profile.getId(), membership.role().name());
            summary.put("token", jwt);
            summary.put("accessToken", jwt);
        }
        PortalBridgeService.populateReferralFields(user, userAccountRepository, summary);
        return summary;
    }

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @GetMapping("/{brandId}/profile")
    public BrandProfile getProfile(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        return requireOwnedBrand(brandId, httpRequest);
    }

    @PostMapping("/{brandId}/logo/upload")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> uploadLogo(@PathVariable("brandId") Long brandId,
                                          @RequestParam("file") MultipartFile file,
                                          HttpServletRequest httpRequest) {
        BrandProfile profile = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.ADMIN).brand();
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select an image file to upload.");
        }
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "logo.png";
        String lower = originalName.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") || lower.endsWith(".gif"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PNG, JPG, JPEG, WEBP, or GIF images are allowed.");
        }
        String safeName = originalName.replaceAll("[^A-Za-z0-9._-]", "_");
        String storedName = UUID.randomUUID().toString().substring(0, 8) + "_" + safeName;
        try {
            Path dir = Paths.get(uploadDir, "brand-logos").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store brand logo image.");
        }
        String url = "/uploads/brand-logos/" + storedName;
        profile.setLogoUrl(url);
        brands.save(profile);
        return Map.of("logoUrl", url);
    }

    @PutMapping("/{brandId}/profile")
    public BrandProfile saveProfile(@PathVariable("brandId") Long brandId, @RequestBody BrandProfile incoming, HttpServletRequest httpRequest) {
        var membership = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.ADMIN);
        BrandProfile profile = membership.brand();
        if (incoming.getBrandName() == null || incoming.getBrandName().isBlank()
                || incoming.getCompanyType() == null || incoming.getCompanyType().isBlank()
                || incoming.getIndustryCategory() == null || incoming.getIndustryCategory().isBlank()
                || incoming.getLogoUrl() == null || incoming.getLogoUrl().isBlank()
                || incoming.getPermanentAddress() == null || incoming.getPermanentAddress().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Company name, company type, industry, company logo URL, and permanent address are required.");
        }
        profile.setBrandName(incoming.getBrandName());
        profile.setContactPerson(incoming.getContactPerson());
        profile.setGstin(incoming.getGstin());
        profile.setLegalEntityName(incoming.getLegalEntityName());
        profile.setLogoUrl(incoming.getLogoUrl());
        profile.setCompanyType(incoming.getCompanyType());
        profile.setEstablishedYear(incoming.getEstablishedYear());
        profile.setIndustryCategory(incoming.getIndustryCategory());
        profile.setAboutCompany(incoming.getAboutCompany());
        profile.setWebsiteUrl(incoming.getWebsiteUrl());
        profile.setContactPerson(incoming.getContactPerson());
        profile.setContactDesignation(incoming.getContactDesignation());
        profile.setInstagramHandle(incoming.getInstagramHandle());
        profile.setGstin(incoming.getGstin());
        profile.setBillingCountry(incoming.getBillingCountry());
        profile.setBillingState(incoming.getBillingState());
        profile.setBillingAddress(incoming.getBillingAddress());
        profile.setPermanentAddress(incoming.getPermanentAddress());
        profile.setProfileComplete(true);
        return brands.save(profile);
    }

    @GetMapping("/plans")
    public List<Map<String, Object>> plans() {
        return Arrays.stream(PlanType.values())
                .filter(p -> p != PlanType.PREMIUM_1499 && p != PlanType.PRO_3999)
                .map(p -> {
                    var dbOpt = guard.resolveDbPlan(p);
                    int monthlyPrice = dbOpt.map(d -> d.getMonthlyPrice() != null ? d.getMonthlyPrice().intValue() : p.getMonthlyPriceInr())
                            .orElse(p.getMonthlyPriceInr());
                    int annualPrice = dbOpt.map(d -> d.getAnnualPrice() != null ? d.getAnnualPrice().intValue() : p.getAnnualPriceInr())
                            .orElse(p.getAnnualPriceInr());
                    int activeCampaigns = dbOpt.map(d -> d.getUsageLimit() == null ? p.getActiveCampaignLimit()
                                    : (d.getUsageLimit() < 0 || d.getUsageLimit() >= 999999 ? Integer.MAX_VALUE : d.getUsageLimit()))
                            .orElse(p.getActiveCampaignLimit());
                    int teamSeats = dbOpt.map(d -> d.getTeamAccountsLimit() == null ? p.getTeamSeatsLimit()
                                    : (d.getTeamAccountsLimit() < 0 || d.getTeamAccountsLimit() >= 999999 ? Integer.MAX_VALUE : d.getTeamAccountsLimit()))
                            .orElse(p.getTeamSeatsLimit());
                    boolean active = dbOpt.map(com.example.demo.model.SubscriptionPlan::isActive).orElse(true);

                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("code", p.name());
                    row.put("planName", dbOpt.map(com.example.demo.model.SubscriptionPlan::getPlanName).orElse(p.name()));
                    row.put("active", active);
                    row.put("monthlyPriceInr", monthlyPrice);
                    row.put("annualPriceInr", annualPrice);
                    row.put("activeCampaigns", limitValue(activeCampaigns));
                    row.put("teamSeats", limitValue(teamSeats));
                    row.put("contactUnlocksPerMonth", limitValue(p.getContactUnlocksPerMonth()));
                    row.put("bookingCommissionPercent", p.getBookingCommissionPercent());
                    row.put("metrics", p.getMetricsLabel());
                    row.put("adsPlan", p.isAdsPlan());
                    row.put("advancedSearch", p.hasAdvancedSearch());
                    row.put("detailedAnalytics", p.hasDetailedAnalytics());
                    row.put("teamBuilder", p.canBuildTeams());
                    row.put("reportExport", p.canExportReports());
                    row.put("aiMatches", limitValue(p.getAiMatchesPerCampaign()));
                    return row;
                })
                .filter(row -> Boolean.TRUE.equals(row.get("active")))
                .toList();
    }

    private static Object limitValue(int value) {
        return value >= Integer.MAX_VALUE ? "Unlimited" : value;
    }

    @PutMapping("/{brandId}/subscription")
    public BrandProfile changePlan(@PathVariable("brandId") Long brandId, @RequestBody Map<String, String> request, HttpServletRequest httpRequest) {
        var membership = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.ADMIN);
        BrandProfile profile = membership.brand();
        String rawPlan = request.getOrDefault("planType", request.get("subscriptionTier"));
        if (rawPlan == null || rawPlan.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown subscription plan.");
        }
        PlanType plan;
        try {
            plan = PlanType.valueOf(rawPlan.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown subscription plan: " + rawPlan);
        }
        if (plan == PlanType.STARTER) plan = PlanType.BASIC;
        if (plan == PlanType.PRO) plan = PlanType.PRO_3999;
        PlanType currentPlan = profile.getSubscriptionTier() != null ? profile.getSubscriptionTier() : PlanType.FREE;
        if (profile.isSubscriptionSelected()
                && profile.getSubscriptionLockedUntil() != null
                && java.time.LocalDateTime.now().isBefore(profile.getSubscriptionLockedUntil())
                && plan.getMonthlyPriceInr() <= currentPlan.getMonthlyPriceInr()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your current plan is locked until " + profile.getSubscriptionLockedUntil().toLocalDate()
                            + ". Only upgrades to a higher subscription plan are allowed.");
        }
        String rzpPayId = request.getOrDefault("razorpayPaymentId", "").trim();
        if (plan.getMonthlyPriceInr() > 0) {
            if (rzpPayId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Paid Brand Promotion plans require verified Razorpay Checkout payment.");
            }
            RazorpayPaymentTransaction tx = razorpayTransactionRepository.findByRazorpayPaymentId(rzpPayId)
                    .filter(t -> "PAID".equalsIgnoreCase(t.getStatus()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                            "Unverified Razorpay payment reference."));
            String normReqCycle = com.example.demo.service.SubscriptionService.normalizeBillingCycle(request.getOrDefault("billingCycle", "MONTHLY"));
            BigDecimal base;
            if ("QUARTERLY".equals(normReqCycle) || "HALF_YEARLY".equals(normReqCycle) || "ANNUAL".equals(normReqCycle)) {
                if ("ANNUAL".equals(normReqCycle)
                        && (plan == PlanType.BRAND_STARTER || plan == PlanType.BRAND_GROWTH || plan == PlanType.BRAND_AGENCY)
                        && plan.getAnnualPriceInr() > 0) {
                    base = BigDecimal.valueOf(plan.getAnnualPriceInr());
                } else {
                    base = com.example.demo.service.SubscriptionService.computeCyclePrice(BigDecimal.valueOf(plan.getMonthlyPriceInr()), normReqCycle);
                }
            } else {
                base = BigDecimal.valueOf(plan.getMonthlyPriceInr());
            }
            if (tx.getAmountInr() == null || tx.getAmountInr().compareTo(base) < 0) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Verified payment amount is insufficient for this plan.");
            }
        }
        profile.setPlanType(plan);
        String normCycle = com.example.demo.service.SubscriptionService.normalizeBillingCycle(request.getOrDefault("billingCycle", "MONTHLY"));
        profile.setBillingCycle(normCycle);
        profile.setSubscriptionSelected(true);
        int lockMonths = switch (normCycle) {
            case "QUARTERLY" -> 3;
            case "HALF_YEARLY" -> 6;
            case "ANNUAL" -> 12;
            default -> 1;
        };
        profile.setSubscriptionLockedUntil(java.time.LocalDateTime.now().plusMonths(lockMonths));
        return brands.save(profile);
    }

    public static PlanType parsePlanType(String rawPlan) {
        String norm = rawPlan == null ? "" : rawPlan.trim().toUpperCase(Locale.ROOT);
        return switch (norm) {
            case "FREE" -> PlanType.FREE;
            case "BASIC" -> PlanType.BASIC;
            case "PREMIUM", "PREMIUM_1499" -> PlanType.PREMIUM_1499;
            case "PRO_3999", "BRAND_PRO" -> PlanType.PRO_3999;
            case "STARTER" -> PlanType.STARTER;
            case "PRO" -> PlanType.PRO;
            case "ENTERPRISE" -> PlanType.ENTERPRISE;
            case "BRAND_STARTER" -> PlanType.BRAND_STARTER;
            case "BRAND_GROWTH" -> PlanType.BRAND_GROWTH;
            case "BRAND_AGENCY" -> PlanType.BRAND_AGENCY;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown subscription plan: " + rawPlan);
        };
    }

    @GetMapping("/{brandId}/talents")
    public List<TalentProfile> searchTalents(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest,
            @RequestParam(value = "category", required = false) String category, @RequestParam(value = "gender", required = false) String gender,
            @RequestParam(value = "specialty", required = false) String specialty,
            @RequestParam(value = "contractType", required = false) String contractType, @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "language", required = false) String language, @RequestParam(value = "minBudget", required = false) BigDecimal minBudget,
            @RequestParam(value = "maxBudget", required = false) BigDecimal maxBudget, @RequestParam(value = "verified", required = false) Boolean verified,
            @RequestParam(value = "q", required = false) String q) {
        requireOwnedBrand(brandId, httpRequest);
        if (city != null || language != null || minBudget != null || maxBudget != null || verified != null) {
            guard.requireAdvancedSearch(brandId);
        }
        Specification<TalentProfile> spec = (root, query, cb) -> cb.conjunction();
        spec = spec.and(contains("category", category)).and(contains("specialty", specialty)).and(contains("gender", gender)).and(contains("contractTypes", contractType))
                .and(contains("city", city)).and(contains("languages", language)).and(contains("fullName", q));
        if (minBudget != null) spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("baseRate"), minBudget));
        if (maxBudget != null) spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("baseRate"), maxBudget));
        if (verified != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("verified"), verified));
        List<TalentProfile> result = talents.findAll(spec);
        enrichTalentsAvailability(result);
        return result;
    }

    @GetMapping("/{brandId}/ai-matches")
    public List<TalentProfile> aiMatches(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        int limit = guard.aiMatchLimit(brandId);
        if (limit == 0) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "AI matching is available on Premium and Pro.");
        List<TalentProfile> ranked = talents.findAll(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.DESC, "averageRating"));
        List<TalentProfile> sliced = limit == Integer.MAX_VALUE ? ranked : ranked.stream().limit(limit).toList();
        enrichTalentsAvailability(sliced);
        return sliced;
    }

    @GetMapping("/{brandId}/talents/{talentId}/availability")
    @Transactional
    public Map<String, Object> checkTalentAvailability(
            @PathVariable("brandId") Long brandId,
            @PathVariable("talentId") Long talentId,
            @RequestParam(value = "date", required = false) String dateStr,
            @RequestParam(value = "start", required = false) String startStr,
            @RequestParam(value = "end", required = false) String endStr,
            HttpServletRequest httpRequest
    ) {
        requireOwnedBrand(brandId, httpRequest);
        TalentProfile talent = talents.findById(talentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Talent not found."));
        UserAccount prof = resolveTalentUser(talentId);
        if (prof == null) {
            return Map.of(
                    "talentId", talentId,
                    "professionalName", talent.getFullName() == null ? "Creator" : talent.getFullName(),
                    "available", true,
                    "status", "AVAILABLE",
                    "reason", "Creator calendar has no conflicts.",
                    "availabilityDates", List.of()
            );
        }
        if (dateStr != null && !dateStr.isBlank()) {
            java.time.LocalDate targetDate = java.time.LocalDate.parse(dateStr.trim());
            Map<String, Object> res = new LinkedHashMap<>(availabilitySyncService != null
                    ? availabilitySyncService.checkAvailabilityOnDate(prof, targetDate)
                    : Map.of("available", true, "status", "AVAILABLE"));
            res.put("talentId", talentId);
            return res;
        }
        java.time.LocalDate from = (startStr != null && !startStr.isBlank())
                ? java.time.LocalDate.parse(startStr.trim()) : java.time.LocalDate.now().withDayOfMonth(1);
        java.time.LocalDate to = (endStr != null && !endStr.isBlank())
                ? java.time.LocalDate.parse(endStr.trim()) : from.plusMonths(3);
        List<Map<String, Object>> dates = availabilitySyncService != null
                ? availabilitySyncService.syncAndListForRange(prof, from, to)
                : List.of();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("talentId", talentId);
        out.put("professionalId", prof.getId());
        out.put("professionalName", prof.getFullName());
        out.put("availabilityLabel", prof.getAvailabilityLabel() == null ? "" : prof.getAvailabilityLabel());
        out.put("availabilityDates", dates);
        return out;
    }

    @GetMapping("/{brandId}/talents/{talentId}/availability/range")
    @Transactional
    public List<Map<String, Object>> listTalentAvailabilityRange(
            @PathVariable("brandId") Long brandId,
            @PathVariable("talentId") Long talentId,
            @RequestParam(value = "start", required = false) String startStr,
            @RequestParam(value = "end", required = false) String endStr,
            HttpServletRequest httpRequest
    ) {
        requireOwnedBrand(brandId, httpRequest);
        UserAccount prof = resolveTalentUser(talentId);
        if (prof == null || availabilitySyncService == null) return List.of();
        java.time.LocalDate from = (startStr != null && !startStr.isBlank())
                ? java.time.LocalDate.parse(startStr.trim()) : java.time.LocalDate.now().withDayOfMonth(1);
        java.time.LocalDate to = (endStr != null && !endStr.isBlank())
                ? java.time.LocalDate.parse(endStr.trim()) : from.plusMonths(2);
        return availabilitySyncService.syncAndListForRange(prof, from, to);
    }

    private void enrichTalentsAvailability(List<TalentProfile> list) {
        if (list == null || list.isEmpty() || availabilitySyncService == null) return;
        java.time.LocalDate from = java.time.LocalDate.now();
        java.time.LocalDate to = from.plusMonths(3);
        for (TalentProfile tp : list) {
            UserAccount prof = resolveTalentUser(tp.getId());
            if (prof == null) continue;
            List<Map<String, Object>> entries = availabilitySyncService.syncAndListForRange(prof, from, to);
            tp.setAvailabilityLabel(prof.getAvailabilityLabel());
            tp.setAvailabilityDates(entries);
        }
    }

    private Specification<TalentProfile> contains(String field, String value) {
        if (value == null || value.isBlank()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> cb.like(cb.lower(root.get(field)), "%" + value.toLowerCase(Locale.ROOT) + "%");
    }

    @GetMapping("/{brandId}/campaigns")
    public List<Campaign> campaigns(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        var membership = accessService.requireAccess(httpRequest, brandId);
        return accessService.filterCampaignsForMember(membership, campaigns.findByBrandId(brandId));
    }

    @PostMapping("/{brandId}/campaigns")
    public Campaign createCampaign(@PathVariable("brandId") Long brandId, @RequestBody Campaign campaign, HttpServletRequest httpRequest) {
        var membership = accessService.requireModulePermission(httpRequest, brandId, "CAMPAIGN_POST", "edit");
        guard.requireCampaignSlot(brandId);
        campaign.setBrandId(brandId);
        if (campaign.getTargetGender() == null || campaign.getTargetGender().isBlank()) {
            campaign.setTargetGender(Campaign.inferEffectiveTargetGender(campaign));
        } else {
            campaign.setTargetGender(Campaign.normalizeTargetGender(campaign.getTargetGender()));
        }
        if (campaign.getStatus() == null || campaign.getStatus().isBlank() || "DRAFT".equalsIgnoreCase(campaign.getStatus())) {
            campaign.setStatus("ACTIVE");
        }
        if (campaign.getPublishedAt() == null) {
            campaign.setPublishedAt(java.time.LocalDateTime.now());
        }
        Campaign saved = campaigns.save(campaign);
        auditService.record(brandId, membership.user(), membership.role(), "BRIEF_CREATED", "CAMPAIGN", saved.getId(),
                "Created campaign draft '" + saved.getTitle() + "'.");
        return saved;
    }

    @PutMapping("/{brandId}/campaigns/{campaignId}")
    public Campaign updateCampaign(@PathVariable("brandId") Long brandId, @PathVariable("campaignId") Long campaignId, @RequestBody Campaign incoming, HttpServletRequest httpRequest) {
        var membership = accessService.requireModulePermission(httpRequest, brandId, "CAMPAIGN_POST", "edit");
        Campaign campaign = campaigns.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project post not found."));
        if (!Objects.equals(campaign.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if ("COMPLETED_PAID".equalsIgnoreCase(campaign.getStatus())
                || "COMPLETED".equalsIgnoreCase(campaign.getStatus())
                || "CANCELLED".equalsIgnoreCase(campaign.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Completed or Cancelled campaigns cannot be edited directly.");
        }
        campaign.setTitle(incoming.getTitle());
        campaign.setShootType(incoming.getShootType());
        campaign.setShootCity(incoming.getShootCity());
        campaign.setLocation(incoming.getShootCity());
        campaign.setLocationPinUrl(incoming.getLocationPinUrl());
        campaign.setCallSheetNotes(incoming.getCallSheetNotes());
        campaign.setBudgetPerTalent(incoming.getBudgetPerTalent());
        campaign.setDeliverables(incoming.getDeliverables());
        campaign.setProfessionalTypes(incoming.getProfessionalTypes());
        campaign.setContractDuration(incoming.getContractDuration());
        campaign.setStartDate(incoming.getStartDate());
        campaign.setEndDate(incoming.getEndDate());
        campaign.setApplicationInstructions(incoming.getApplicationInstructions());
        campaign.setUsageRightsDuration(incoming.getUsageRightsDuration());
        campaign.setProductShippingRequired(incoming.isProductShippingRequired());
        campaign.setBrief(incoming.getBrief());
        campaign.setBackgroundImageUrl(incoming.getBackgroundImageUrl());
        campaign.setBackgroundAttachment(incoming.getBackgroundAttachment());
        campaign.setOverlayDarkness(incoming.getOverlayDarkness());
        campaign.setBackgroundType(incoming.getBackgroundType());
        campaign.setBackgroundValue(incoming.getBackgroundValue());
        campaign.setOverlayOpacity(incoming.getOverlayOpacity());
        campaign.setLayoutTemplate(incoming.getLayoutTemplate());
        campaign.setTextTheme(incoming.getTextTheme());
        campaign.setBackgroundPosition(incoming.getBackgroundPosition());
        campaign.setBackgroundZoom(incoming.getBackgroundZoom());
        if (incoming.getExecutionMode() != null && !incoming.getExecutionMode().isBlank()) {
            campaign.setExecutionMode(incoming.getExecutionMode());
        }
        campaign.setExecutionModeCustom(incoming.getExecutionModeCustom());
        campaign.setIncludeLocationPin(incoming.isIncludeLocationPin());
        campaign.setRequireVideoSubmission(incoming.isRequireVideoSubmission());
        if (incoming.getTargetGender() == null || incoming.getTargetGender().isBlank()) {
            campaign.setTargetGender(Campaign.inferEffectiveTargetGender(campaign));
        } else {
            campaign.setTargetGender(Campaign.normalizeTargetGender(incoming.getTargetGender()));
        }
        Campaign saved = campaigns.save(campaign);
        syncProfessionalsForCampaign(brandId, saved.getId());
        return saved;
    }

    @PostMapping("/{brandId}/campaigns/{campaignId}/cancel")
    public Campaign cancelCampaign(@PathVariable("brandId") Long brandId, @PathVariable("campaignId") Long campaignId, HttpServletRequest httpRequest) {
        var membership = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.ADMIN, WorkspaceRole.CAMPAIGN_MANAGER);
        Campaign campaign = campaigns.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (!Objects.equals(campaign.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (campaign.isDisputeFrozen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Campaign cancellation is frozen until the active dispute is resolved.");
        }
        campaign.setStatus("CANCELLED");
        Campaign saved = campaigns.save(campaign);
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.closePendingForCancelledCampaign(saved.getId(), brandId);
        }
        syncProfessionalsForCampaign(brandId, saved.getId());
        auditService.record(brandId, membership.user(), membership.role(), "CAMPAIGN_CANCELLED", "CAMPAIGN", saved.getId(),
                "Cancelled campaign '" + saved.getTitle() + "'.");
        return saved;
    }

    private void syncProfessionalsForCampaign(Long brandId, Long campaignId) {
        if (availabilitySyncService == null || campaignId == null) return;
        for (HireRequest hr : requests.findByBrandId(brandId)) {
            if (Objects.equals(hr.getCampaignId(), campaignId) && hr.getTalentId() != null) {
                availabilitySyncService.syncForTalentId(hr.getTalentId());
            }
        }
        for (BrandCampaignPitch p : pitches.findByBrandIdOrderByCreatedAtDesc(brandId)) {
            if (Objects.equals(p.getCampaignId(), campaignId) && p.getApplicantUserId() != null) {
                availabilitySyncService.syncForUserId(p.getApplicantUserId());
            }
        }
    }

    @GetMapping("/{brandId}/wishlist")
    public List<WishlistItem> wishlist(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        return wishlists.findByBrandId(brandId);
    }

    @PostMapping("/{brandId}/wishlist")
    public WishlistItem addWishlist(@PathVariable("brandId") Long brandId, @RequestBody WishlistItem item, HttpServletRequest httpRequest) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.TALENT_SCOUT, WorkspaceRole.ADMIN);
        if (!talents.existsById(item.getTalentId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Talent not found.");
        String folder = item.getFolderName() == null || item.getFolderName().isBlank() ? "My shortlist" : item.getFolderName();
        if (wishlists.existsByBrandIdAndTalentIdAndFolderName(brandId, item.getTalentId(), folder))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Talent is already in this shortlist.");
        item.setBrandId(brandId);
        item.setFolderName(folder);
        return wishlists.save(item);
    }

    @DeleteMapping("/{brandId}/wishlist/{itemId}")
    public void removeWishlist(@PathVariable("brandId") Long brandId, @PathVariable("itemId") Long itemId, HttpServletRequest httpRequest) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER, WorkspaceRole.TALENT_SCOUT, WorkspaceRole.ADMIN);
        WishlistItem item = wishlists.findById(itemId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!Objects.equals(item.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        wishlists.delete(item);
    }

    @GetMapping("/{brandId}/requests")
    public List<HireRequest> requests(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        return requests.findByBrandId(brandId);
    }

    @PostMapping("/{brandId}/requests")
    public HireRequest sendRequest(@PathVariable("brandId") Long brandId, @RequestBody HireRequest request, HttpServletRequest httpRequest) {
        BrandProfile brand = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN).brand();
        if (brand.getPlanType() == PlanType.FREE && !brand.isSubscriptionSelected()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Please select a subscription plan to invite creators to a project.");
        }
        guard.requireFeature(brandId, "PROJECT_POST");
        TalentProfile talent = talents.findById(request.getTalentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Talent not found."));
        UserAccount brandUser = resolveBrandUser(brand);
        UserAccount talentUser = resolveTalentUser(talent.getId());
        if (isBlockedBetween(brandUser, talentUser)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot send invitation because communication is blocked between these accounts.");
        }
        request.setBrandId(brandId);
        request.setStatus(HireRequestStatus.PENDING_RESPONSE);
        if (request.getCampaignId() != null) {
            campaigns.findById(request.getCampaignId()).ifPresent(c -> {
                if (request.getCampaignTitle() == null || request.getCampaignTitle().isBlank()) {
                    request.setCampaignTitle(c.getTitle());
                }
                if (request.getBudget() == null && c.getBudgetPerTalent() != null) {
                    request.setBudget(c.getBudgetPerTalent());
                }
                if (request.getWorkMode() == null || request.getWorkMode().isBlank()) {
                    request.setWorkMode(c.getShootCity() != null && !c.getShootCity().isBlank() ? c.getShootCity() : "Remote");
                }
                if (request.getDeliverables() == null || request.getDeliverables().isBlank()) {
                    request.setDeliverables(c.getDeliverables());
                }
                if (c.isProductShippingRequired()) request.setRequiresPhysicalShipment(true);
            });
        }
        if (request.getCampaignTitle() == null || request.getCampaignTitle().isBlank()) {
            request.setCampaignTitle("Brand Collaboration");
        } else {
            request.setCampaignTitle(request.getCampaignTitle().trim());
        }
        // Prevent duplicate active invitations for the same professional and project
        boolean dupExists = requests.findByBrandId(brandId).stream()
                .filter(existing -> Objects.equals(existing.getTalentId(), request.getTalentId()))
                .filter(existing -> existing.getStatus() == HireRequestStatus.PENDING_RESPONSE
                        || existing.getStatus() == HireRequestStatus.NEGOTIATING)
                .anyMatch(existing -> (request.getCampaignId() != null && Objects.equals(existing.getCampaignId(), request.getCampaignId()))
                        || (existing.getCampaignTitle() != null && existing.getCampaignTitle().equalsIgnoreCase(request.getCampaignTitle())));
        if (dupExists) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An active invitation already exists for this professional and project.");
        }
        if (request.getWorkMode() == null || request.getWorkMode().isBlank()) {
            request.setWorkMode("Remote");
        } else {
            request.setWorkMode(request.getWorkMode().trim());
        }
        if (request.getDeliverables() != null) {
            request.setDeliverables(request.getDeliverables().trim());
        }
        String cat = request.getCollaborationCategory() != null ? request.getCollaborationCategory().trim().toUpperCase(Locale.ROOT) : "";
        request.setCollaborationCategory(cat.isBlank() ? null : cat);
        String payStruct = request.getPaymentStructure() != null ? request.getPaymentStructure().trim().toUpperCase(Locale.ROOT) : "";
        request.setPaymentStructure(payStruct.isBlank() ? null : payStruct);
        if ("PRODUCT_BARTER".equals(payStruct)) {
            request.setBudget(BigDecimal.ZERO);
        }
        if ("PRODUCT_LAUNCH".equals(cat) || "PRODUCT_REVIEW".equals(cat)
                || "PRODUCT_BARTER".equals(payStruct) || "HYBRID_CASH_PRODUCT".equals(payStruct)) {
            request.setRequiresPhysicalShipment(true);
        }
        HireRequest saved = requests.save(request);
        if (saved.isRequiresPhysicalShipment() && shipmentService != null) {
            shipmentService.ensureForInvitation(saved, brand, talent);
        }

        if (talent.getAccountEmail() != null && !talent.getAccountEmail().isBlank()) {
            final HireRequest finalSaved = saved;
            userAccountRepository.findByEmailAndRole(talent.getAccountEmail().trim().toLowerCase(Locale.ROOT), UserRole.ACTOR)
                    .or(() -> userAccountRepository.findByEmailAndRole(talent.getAccountEmail().trim().toLowerCase(Locale.ROOT), UserRole.INFLUENCER))
                    .ifPresent(profUser -> {
                        if (brandUser != null) {
                            ensureAcceptedNetworkConnection(brandUser, profUser);
                        }
                        vendorNotificationRepository.save(new VendorNotification(
                                profUser,
                                "Brand Collaboration Request",
                                brand.getBrandName() + " invited you to collaborate" +
                                        (finalSaved.getCampaignTitle() != null ? " on " + finalSaved.getCampaignTitle() : "") + ".",
                                "BRAND_INVITATION",
                                finalSaved.getId()
                        ));
                    });
        }
        return saved;
    }

    @PatchMapping("/{brandId}/requests/{requestId}/{action}")
    public HireRequest updateRequest(@PathVariable("brandId") Long brandId, @PathVariable("requestId") Long requestId, @PathVariable("action") String action, HttpServletRequest httpRequest) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN);
        HireRequest request = requests.findById(requestId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!Objects.equals(request.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (request.getCampaignId() != null) {
            Campaign linkedCampaign = campaigns.findById(request.getCampaignId()).orElse(null);
            if (linkedCampaign != null && linkedCampaign.isDisputeFrozen()
                    && ("decline".equalsIgnoreCase(action) || "complete".equalsIgnoreCase(action) || "approve".equalsIgnoreCase(action))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Campaign cancellation and payout actions are frozen while a dispute is active.");
            }
        }
        HireRequestStatus status = switch (action.toLowerCase(Locale.ROOT)) {
            case "accept" -> HireRequestStatus.ACCEPTED;
            case "decline" -> HireRequestStatus.DECLINED;
            case "withdraw" -> HireRequestStatus.AUTO_WITHDRAWN;
            case "escrow" -> HireRequestStatus.HIRED_IN_ESCROW;
            case "complete", "approve" -> HireRequestStatus.COMPLETED;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown request action.");
        };
        request.setStatus(status);
        HireRequest saved = requests.save(request);
        UserAccount talentUser = resolveTalentUser(saved.getTalentId());
        if (talentUser != null && (status == HireRequestStatus.ACCEPTED || status == HireRequestStatus.DECLINED)) {
            vendorNotificationRepository.save(new VendorNotification(
                    talentUser,
                    "Brand Invitation " + status.name(),
                    "Brand updated your collaboration request" + (saved.getCampaignTitle() != null ? " (" + saved.getCampaignTitle() + ")" : "")
                            + " to " + status.name()
                            + (status == HireRequestStatus.ACCEPTED && saved.getNegotiatedPrice() != null
                                ? " at ₹" + saved.getNegotiatedPrice().toPlainString() : "") + ".",
                    "BRAND_INVITATION_" + status.name(),
                    saved.getId()
            ));
        }
        if (status == HireRequestStatus.ACCEPTED && saved.getContractId() == null && contractService != null) {
            try {
                Long autoCtrId = contractService.ensureContractForAcceptedInvitation(saved);
                if (autoCtrId != null) {
                    saved.setContractId(autoCtrId);
                    saved.setContractRequired(true);
                    tools.jackson.databind.ObjectMapper jm = new tools.jackson.databind.ObjectMapper();
                    Map<String, Object> wfMap = (saved.getWorkflowStateJson() != null && !saved.getWorkflowStateJson().isBlank())
                            ? jm.readValue(saved.getWorkflowStateJson(), new tools.jackson.core.type.TypeReference<Map<String, Object>>() {})
                            : new LinkedHashMap<>();
                    wfMap.put("contractId", autoCtrId);
                    wfMap.put("contractStatus", "PENDING_SIGNATURE");
                    wfMap.put("contractSigned", false);
                    saved.setWorkflowStateJson(jm.writeValueAsString(wfMap));
                    saved = requests.save(saved);
                }
            } catch (Exception ignored) {}
        }
        if (shipmentService != null && (status == HireRequestStatus.ACCEPTED || status == HireRequestStatus.HIRED_IN_ESCROW)) {
            shipmentService.unlockForAcceptedInvitation(saved);
        }
        if (availabilitySyncService != null && talentUser != null) {
            availabilitySyncService.syncForUser(talentUser);
        }
        return saved;
    }

    @PutMapping("/{brandId}/requests/{requestId}")
    public HireRequest updatePendingInvitation(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN);
        HireRequest req = requests.findById(requestId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        if (!Objects.equals(req.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (req.getStatus() != HireRequestStatus.PENDING_RESPONSE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending invitations can be edited before the professional responds.");
        }
        if (body.get("campaignId") != null && !String.valueOf(body.get("campaignId")).isBlank()) {
            try { req.setCampaignId(Long.valueOf(String.valueOf(body.get("campaignId")))); } catch (Exception ignored) {}
        }
        if (body.get("campaignTitle") != null && !String.valueOf(body.get("campaignTitle")).isBlank()) {
            req.setCampaignTitle(String.valueOf(body.get("campaignTitle")).trim());
        }
        if (body.get("message") != null) req.setMessage(String.valueOf(body.get("message")).trim());
        if (body.get("deliverables") != null) req.setDeliverables(String.valueOf(body.get("deliverables")).trim());
        if (body.get("workMode") != null) req.setWorkMode(String.valueOf(body.get("workMode")).trim());
        if (body.get("collaborationCategory") != null) req.setCollaborationCategory(String.valueOf(body.get("collaborationCategory")).trim());
        if (body.get("paymentStructure") != null) req.setPaymentStructure(String.valueOf(body.get("paymentStructure")).trim());
        if (body.containsKey("contractRequired")) req.setContractRequired(Boolean.parseBoolean(String.valueOf(body.get("contractRequired"))));
        if (body.containsKey("requiresPhysicalShipment")) req.setRequiresPhysicalShipment(Boolean.parseBoolean(String.valueOf(body.get("requiresPhysicalShipment"))));
        if (body.get("categoryDetailsJson") != null) req.setCategoryDetailsJson(String.valueOf(body.get("categoryDetailsJson")));
        if (body.get("workflowStateJson") != null) req.setWorkflowStateJson(String.valueOf(body.get("workflowStateJson")));
        if (body.get("budget") != null && !String.valueOf(body.get("budget")).isBlank()) {
            try { req.setBudget(new BigDecimal(String.valueOf(body.get("budget")).replace(",", "").trim())); } catch (Exception ignored) {}
        }
        return requests.save(req);
    }

    @PutMapping("/{brandId}/requests/{requestId}/draft")
    public HireRequest attachDraft(@PathVariable("brandId") Long brandId, @PathVariable("requestId") Long requestId, @RequestBody Map<String, String> body, HttpServletRequest httpRequest) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN);
        HireRequest request = requests.findById(requestId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!Objects.equals(request.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (request.getStatus() != HireRequestStatus.HIRED_IN_ESCROW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft review is available after escrow is locked.");
        }
        request.setDraftUrl(body.get("draftUrl"));
        return requests.save(request);
    }

    @PatchMapping("/{brandId}/requests/{requestId}/workflow")
    public Map<String, Object> updateRequestWorkflow(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN, WorkspaceRole.FINANCE_MANAGER);
        HireRequest request = requests.findById(requestId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!Objects.equals(request.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);

        if (body.containsKey("workflowStateJson")) {
            Object rawWf = body.get("workflowStateJson");
            request.setWorkflowStateJson(rawWf != null ? String.valueOf(rawWf) : null);
        }
        if (body.containsKey("draftUrl")) {
            Object rawDraft = body.get("draftUrl");
            request.setDraftUrl(rawDraft != null ? String.valueOf(rawDraft) : null);
        }
        if (body.containsKey("contractId") && body.get("contractId") instanceof Number n) {
            request.setContractId(n.longValue());
        }
        String nextStatus = body.get("status") != null ? String.valueOf(body.get("status")).trim().toUpperCase(Locale.ROOT) : "";
        if (!nextStatus.isBlank()) {
            try {
                request.setStatus(HireRequestStatus.valueOf(nextStatus));
            } catch (IllegalArgumentException ignored) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status: " + nextStatus);
            }
        }

        // Auto-transition to COMPLETED when payment is released/paid, or when draft is approved on a barter/zero-budget deal
        String wfRaw = request.getWorkflowStateJson();
        if (wfRaw != null && !wfRaw.isBlank()) {
            String wfUpper = wfRaw.toUpperCase(Locale.ROOT).replace(" ", "");
            boolean payDone = wfUpper.contains("\"PAYOUTRELEASED\":TRUE")
                    || wfUpper.contains("\"PAYMENTSTATUS\":\"PAID\"")
                    || wfUpper.contains("\"PAYMENTSTATUS\":\"RELEASED\"");
            boolean draftApproved = wfUpper.contains("\"DRAFTSTATUS\":\"APPROVED\"")
                    || wfUpper.contains("\"DRAFTAPPROVED\":TRUE");
            boolean isZeroOrBarter = "PRODUCT_BARTER".equalsIgnoreCase(request.getPaymentStructure())
                    || (request.getAgreedBudget() != null && request.getAgreedBudget().compareTo(BigDecimal.ZERO) <= 0);
            if ((payDone || (draftApproved && isZeroOrBarter)) && request.getStatus() != HireRequestStatus.COMPLETED) {
                request.setStatus(HireRequestStatus.COMPLETED);
            }
        }

        HireRequest saved = requests.save(request);

        PaymentInvoice createdInvoice = null;
        String razorpayPaymentId = body.get("razorpayPaymentId") != null ? String.valueOf(body.get("razorpayPaymentId")).trim() : "";
        boolean createInvoice = Boolean.TRUE.equals(body.get("createGstInvoice"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("createGstInvoice")));
        boolean queueBilling = Boolean.TRUE.equals(body.get("queueBillingPayout"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("queueBillingPayout")));
        if (createInvoice || queueBilling) {
            BigDecimal subtotal = BigDecimal.ZERO;
            if (body.get("payoutAmount") != null) {
                try {
                    subtotal = new BigDecimal(String.valueOf(body.get("payoutAmount")).trim());
                } catch (NumberFormatException ignored) {}
            } else if (saved.getNegotiatedPrice() != null && saved.getNegotiatedPrice().compareTo(BigDecimal.ZERO) > 0) {
                subtotal = saved.getNegotiatedPrice();
            } else if (saved.getBudget() != null) {
                subtotal = saved.getBudget();
            }
            if (subtotal.compareTo(BigDecimal.ZERO) > 0) {
                PaymentInvoice inv = new PaymentInvoice();
                inv.setBrandId(brandId);
                inv.setInvoiceNumber("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                inv.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
                boolean gstApplicable = !body.containsKey("gstApplicable")
                        || Boolean.TRUE.equals(body.get("gstApplicable"))
                        || "true".equalsIgnoreCase(String.valueOf(body.get("gstApplicable")));
                inv.setGstAmount(gstApplicable
                        ? subtotal.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                inv.setTdsAmount(subtotal.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP));
                inv.setTotalAmount(inv.getSubtotal().add(inv.getGstAmount()).subtract(inv.getTdsAmount()));
                if (!razorpayPaymentId.isBlank()) {
                    inv.setStatus("PAID");
                } else if (queueBilling && !createInvoice) {
                    inv.setStatus("PENDING");
                }
                createdInvoice = invoices.save(inv);

                if (createInvoice && platformPaymentRecordRepository != null) {
                    try {
                        BrandProfile brand = brands.findById(brandId).orElse(null);
                        UserAccount brandUser = brand != null ? resolveBrandUser(brand) : null;
                        UserAccount talentUser = resolveTalentUser(saved.getTalentId());
                        if (brandUser != null && talentUser != null) {
                            com.example.demo.model.PlatformPaymentRecord rec = new com.example.demo.model.PlatformPaymentRecord();
                            rec.setPayer(brandUser);
                            rec.setReceiver(talentUser);
                            rec.setRelatedModule("BRAND_INVITATION");
                            rec.setRelatedRecordId(saved.getId());
                            rec.setTotalAmount(inv.getSubtotal());
                            rec.setAdvanceAmount(BigDecimal.ZERO);
                            rec.setPaidAmount(inv.getSubtotal());
                            rec.setPendingAmount(BigDecimal.ZERO);
                            rec.setPaymentStatus("PAID");
                            rec.setPaymentMethod(razorpayPaymentId.isBlank() ? "ESCROW" : "RAZORPAY");
                            String txRef = razorpayPaymentId.isBlank() ? inv.getInvoiceNumber() : razorpayPaymentId;
                            if (txRef.length() > 40) txRef = txRef.substring(0, 40);
                            rec.setTransactionReference(txRef);
                            rec.setDescription((saved.getCampaignTitle() != null ? saved.getCampaignTitle() : "Brand Collaboration")
                                    + " · Base ₹" + inv.getSubtotal().toPlainString()
                                    + " + 18% GST ₹" + inv.getGstAmount().toPlainString()
                                    + (razorpayPaymentId.isBlank() ? "" : " · Razorpay: " + razorpayPaymentId));
                            rec.setPaymentDate(java.time.LocalDate.now());
                            java.time.LocalDateTime nowTs = java.time.LocalDateTime.now();
                            rec.setCreatedAt(nowTs);
                            rec.setUpdatedAt(nowTs);
                            platformPaymentRecordRepository.save(rec);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        if (shipmentService != null && (saved.getStatus() == HireRequestStatus.ACCEPTED || saved.getStatus() == HireRequestStatus.HIRED_IN_ESCROW)) {
            shipmentService.unlockForAcceptedInvitation(saved);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("request", saved);
        if (createdInvoice != null) {
            out.put("invoice", createdInvoice);
        }
        return out;
    }

    @GetMapping("/{brandId}/team-members")
    public List<TeamMember> teamMembers(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        var membership = accessService.requireAccess(httpRequest, brandId);
        List<TeamMember> all = members.findByBrandIdOrderByCreatedAtAscIdAsc(brandId);
        if (membership.role() == WorkspaceRole.ADMIN) {
            return all;
        }
        Long uid = membership.user().getId();
        String email = membership.user().getEmail();
        return all.stream()
                .filter(m -> Objects.equals(m.getUserId(), uid)
                        || (email != null && email.equalsIgnoreCase(m.getEmail())))
                .toList();
    }

    @PostMapping("/{brandId}/team-members")
    public TeamMember addTeamMember(@PathVariable("brandId") Long brandId, @RequestBody TeamMember member, HttpServletRequest httpRequest) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.ADMIN);
        guard.requireTeamSeat(brandId);
        WorkspaceRole targetRole = WorkspaceRole.fromString(member.getRole());
        accessService.enforceAdminSeatLimit(brandId, targetRole, null);
        member.setBrandId(brandId);
        member.setRole(targetRole.name());
        return members.save(member);
    }

    @GetMapping("/{brandId}/squads")
    public List<InfluencerTeamSquad> squads(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        guard.requireTeamBuilder(brandId);
        return squads.findByBrandId(brandId);
    }

    @PostMapping("/{brandId}/squads")
    public InfluencerTeamSquad createSquad(@PathVariable("brandId") Long brandId, @RequestBody InfluencerTeamSquad squad, HttpServletRequest httpRequest) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN);
        guard.requireTeamBuilder(brandId);
        BigDecimal combined = BigDecimal.ZERO;
        if (squad.getTalentIds() != null && !squad.getTalentIds().isBlank()) {
            for (String rawId : squad.getTalentIds().split(",")) {
                try {
                    combined = combined.add(talents.findById(Long.valueOf(rawId.trim())).orElseThrow().getBaseRate());
                } catch (Exception ex) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Squad contains an unknown talent id.");
                }
            }
        }
        squad.setCombinedBudget(combined);
        squad.setBrandId(brandId);
        return squads.save(squad);
    }

    @PostMapping("/{brandId}/reviews")
    public TalentReview addReview(@PathVariable("brandId") Long brandId, @RequestBody TalentReview review, HttpServletRequest httpRequest) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN);

        validateRating(review.getOverallRating());
        if (review.getQualityRating() == 0) review.setQualityRating(review.getOverallRating());
        if (review.getPunctualityRating() == 0) review.setPunctualityRating(review.getOverallRating());
        if (review.getCommunicationRating() == 0) review.setCommunicationRating(review.getOverallRating());
        validateRating(review.getQualityRating());
        validateRating(review.getPunctualityRating());
        validateRating(review.getCommunicationRating());

        if (review.getBrandPromotionId() != null) {
            Long promoId = review.getBrandPromotionId();
            if (reviews.existsByBrandPromotionId(promoId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This brand promotion already has a review.");
            }
            Long resolvedInfluencerId = null;
            Long resolvedTalentId = null;
            String resolvedTitle = review.getCollaborationTitle();

            com.example.demo.model.InfluencerBrandPromotion ibp = influencerBrandPromotionRepo != null
                    ? influencerBrandPromotionRepo.findById(promoId).orElse(null)
                    : null;
            if (ibp != null) {
                boolean hasPaid = platformPaymentRecordRepository != null && platformPaymentRecordRepository
                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("BRAND_PROMOTION_CONTENT", ibp.getId())
                        .stream().anyMatch(rec -> "PAID".equalsIgnoreCase(rec.getPaymentStatus()));
                boolean isDone = "COMPLETED".equalsIgnoreCase(ibp.getStatus()) || hasPaid;
                if (!isDone) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only completed or paid brand promotions can be reviewed.");
                }
                resolvedInfluencerId = ibp.getInfluencerId();
                if (resolvedTitle == null || resolvedTitle.isBlank()) {
                    resolvedTitle = ibp.getTitle();
                }
                if (resolvedInfluencerId != null) {
                    UserAccount infUser = userAccountRepository.findById(resolvedInfluencerId).orElse(null);
                    if (infUser != null && infUser.getEmail() != null) {
                        resolvedTalentId = talents.findByAccountEmailIgnoreCase(infUser.getEmail().trim())
                                .map(TalentProfile::getId).orElse(null);
                    }
                }
            } else if (brandPromoRequestRepo != null) {
                com.example.demo.model.BrandPromotionRequest bpr = brandPromoRequestRepo.findByIdAndBrandId(promoId, brandId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion not found."));
                String st = String.valueOf(bpr.getStatus()).toUpperCase();
                String ps = String.valueOf(bpr.getPaymentStatus()).toUpperCase();
                boolean isDone = "COMPLETED".equals(st) || "RELEASED".equals(ps) || "PAID".equals(ps) || "BARTER_CONFIRMED".equals(ps);
                if (!isDone) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only completed or paid brand promotions can be reviewed.");
                }
                resolvedInfluencerId = bpr.getInfluencerId();
                resolvedTalentId = bpr.getTalentProfileId();
                if (resolvedTitle == null || resolvedTitle.isBlank()) {
                    resolvedTitle = bpr.getCampaignTitle();
                }
            } else {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion not found.");
            }

            review.setBrandId(brandId);
            review.setHireRequestId(null);
            review.setBrandPromotionId(promoId);
            review.setInfluencerId(resolvedInfluencerId);
            review.setTalentId(resolvedTalentId);
            review.setCollaborationTitle(resolvedTitle != null ? resolvedTitle : ("Brand Promotion #" + promoId));
            review.setCollaborationType("BRAND_PROMOTION");

            if (resolvedTalentId != null) {
                talents.findById(resolvedTalentId).ifPresent(talent -> {
                    int oldCount = talent.getTotalReviews() == null ? 0 : talent.getTotalReviews();
                    double oldAverage = talent.getAverageRating() == null ? 0 : talent.getAverageRating();
                    talent.setAverageRating(((oldAverage * oldCount) + review.getOverallRating()) / (oldCount + 1));
                    talent.setTotalReviews(oldCount + 1);
                    talents.save(talent);
                });
            }
            return reviews.save(review);
        }

        HireRequest request = requests.findById(review.getHireRequestId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hire request not found."));
        if (!Objects.equals(request.getBrandId(), brandId) || request.getStatus() != HireRequestStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only completed hires can be reviewed by the hiring brand.");
        }
        if (reviews.existsByHireRequestId(request.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This hire already has a review.");
        }
        review.setBrandId(brandId);
        review.setTalentId(request.getTalentId());
        review.setCampaignId(request.getCampaignId());
        review.setCollaborationType(review.getCollaborationType() != null ? review.getCollaborationType() : "CAMPAIGN");
        if (review.getCollaborationTitle() == null || review.getCollaborationTitle().isBlank()) {
            String title = request.getCampaignId() != null
                    ? campaigns.findById(request.getCampaignId()).map(Campaign::getTitle).orElse("Campaign #" + request.getCampaignId())
                    : "Campaign Collaboration #" + request.getId();
            review.setCollaborationTitle(title);
        }
        TalentProfile talent = talents.findById(request.getTalentId()).orElseThrow();
        int oldCount = talent.getTotalReviews() == null ? 0 : talent.getTotalReviews();
        double oldAverage = talent.getAverageRating() == null ? 0 : talent.getAverageRating();
        talent.setAverageRating(((oldAverage * oldCount) + review.getOverallRating()) / (oldCount + 1));
        talent.setTotalReviews(oldCount + 1);
        talents.save(talent);
        return reviews.save(review);
    }

    private void validateRating(int rating) {
        if (rating < 1 || rating > 5) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ratings must be between 1 and 5.");
    }

    @PutMapping("/{brandId}/reviews/{reviewId}")
    public TalentReview updateReview(
            @PathVariable("brandId") Long brandId,
            @PathVariable("reviewId") Long reviewId,
            @RequestBody TalentReview updated,
            HttpServletRequest httpRequest
    ) {
        accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN);
        TalentReview existing = reviews.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found."));
        if (!Objects.equals(existing.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot edit another brand's review.");
        }
        validateRating(updated.getOverallRating());
        existing.setOverallRating(updated.getOverallRating());
        existing.setQualityRating(updated.getQualityRating() > 0 ? updated.getQualityRating() : updated.getOverallRating());
        existing.setPunctualityRating(updated.getPunctualityRating() > 0 ? updated.getPunctualityRating() : updated.getOverallRating());
        existing.setCommunicationRating(updated.getCommunicationRating() > 0 ? updated.getCommunicationRating() : updated.getOverallRating());
        existing.setReviewComment(updated.getReviewComment());
        existing.setWouldHireAgain(updated.isWouldHireAgain());
        return reviews.save(existing);
    }

    @GetMapping("/{brandId}/reviews")
    public List<TalentReview> reviews(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        return reviews.findByBrandId(brandId);
    }

    @PatchMapping("/{brandId}/notifications/{notificationId}/read")
    public Notification markNotificationRead(@PathVariable("brandId") Long brandId, @PathVariable("notificationId") Long notificationId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        Notification notification = notifications.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (!Objects.equals(notification.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        notification.setRead(true);
        return notifications.save(notification);
    }

    @PatchMapping("/{brandId}/notifications/read-all")
    public Map<String, Object> markAllNotificationsRead(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        List<Notification> unread = notifications.findByBrandIdOrderByCreatedAtDesc(brandId).stream()
                .filter(n -> !n.isRead())
                .toList();
        if (!unread.isEmpty()) {
            unread.forEach(n -> n.setRead(true));
            notifications.saveAll(unread);
        }
        return Map.of("markedRead", unread.size(), "unreadCount", 0);
    }

    @GetMapping("/{brandId}/notifications")
    public List<Notification> notifications(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        return notifications.findByBrandIdOrderByCreatedAtDesc(brandId);
    }

    @GetMapping("/{brandId}/chat/{talentId}")
    public List<ChatMessage> chat(@PathVariable("brandId") Long brandId, @PathVariable("talentId") Long talentId, HttpServletRequest httpRequest) {
        BrandProfile brandProfile = requireOwnedBrand(brandId, httpRequest);
        List<ChatMessage> list = new ArrayList<>(messages.findByBrandIdAndTalentIdOrderBySentAtAsc(brandId, talentId));
        if (platformChatRepo != null) {
            UserAccount brandUser = resolveBrandUser(brandProfile);
            UserAccount talentUser = resolveTalentUser(talentId);
            if (brandUser != null && talentUser != null) {
                for (com.example.demo.model.ChatMessage pm : platformChatRepo.findConversation(brandUser, talentUser)) {
                    if (pm.getSender() != null && pm.getSender().getId().equals(talentUser.getId())) {
                        ChatMessage reply = new ChatMessage();
                        reply.setBrandId(brandId);
                        reply.setTalentId(talentId);
                        reply.setSenderType("TALENT");
                        reply.setMessage(pm.getMessageText());
                        reply.setSentAt(pm.getSentAt());
                        list.add(reply);
                    }
                }
                list.sort(Comparator.comparing(ChatMessage::getSentAt, Comparator.nullsLast(Comparator.naturalOrder())));
            }
        }
        return list;
    }

    @PostMapping("/{brandId}/chat/{talentId}")
    public ChatMessage sendMessage(@PathVariable("brandId") Long brandId, @PathVariable("talentId") Long talentId, @RequestBody ChatMessage message, HttpServletRequest httpRequest) {
        BrandProfile brandProfile = accessService.requireAccess(httpRequest, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN).brand();
        UserAccount brandUser = resolveBrandUser(brandProfile);
        UserAccount talentUser = resolveTalentUser(talentId);
        if (isBlockedBetween(brandUser, talentUser)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Messaging is blocked between these accounts.");
        }
        message.setBrandId(brandId);
        message.setTalentId(talentId);
        message.setSenderType("BRAND");
        ChatMessage saved = messages.save(message);

        if (brandUser != null && talentUser != null) {
            ensureAcceptedNetworkConnection(brandUser, talentUser);
            if (platformChatRepo != null) {
                com.example.demo.model.ChatMessage pm = new com.example.demo.model.ChatMessage();
                pm.setSender(brandUser);
                pm.setRecipient(talentUser);
                pm.setContextType("BRAND_COLLAB");
                pm.setMessageText(saved.getMessage());
                pm.setSentAt(saved.getSentAt() != null ? saved.getSentAt() : java.time.LocalDateTime.now());
                platformChatRepo.save(pm);
            }
            String preview = saved.getMessage() == null ? "" : saved.getMessage();
            vendorNotificationRepository.save(new VendorNotification(
                    talentUser,
                    "New Message from " + (brandProfile.getBrandName() != null ? brandProfile.getBrandName() : brandUser.getFullName()),
                    preview.length() > 100 ? preview.substring(0, 100) + "..." : preview,
                    "NEW_MESSAGE",
                    brandUser.getId()
            ));
        }
        return saved;
    }

    private UserAccount resolveBrandUser(BrandProfile brand) {
        if (brand == null || brand.getAccountEmail() == null) return null;
        String email = brand.getAccountEmail().trim().toLowerCase(Locale.ROOT);
        return userAccountRepository.findByEmailAndRole(email, UserRole.BRAND)
                .or(() -> userAccountRepository.findByEmailAndRole(brand.getAccountEmail(), UserRole.BRAND))
                .orElse(null);
    }

    private UserAccount resolveTalentUser(Long talentId) {
        if (talentId == null) return null;
        return talents.findById(talentId)
                .map(TalentProfile::getAccountEmail)
                .filter(e -> e != null && !e.isBlank())
                .flatMap(email -> {
                    String norm = email.trim().toLowerCase(Locale.ROOT);
                    return userAccountRepository.findByEmailAndRole(norm, UserRole.ACTOR)
                            .or(() -> userAccountRepository.findByEmailAndRole(norm, UserRole.INFLUENCER));
                })
                .orElse(null);
    }

    @GetMapping("/{brandId}/blocked-talents")
    public Map<Long, Map<String, Boolean>> getBlockedTalents(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        BrandProfile brandProfile = requireOwnedBrand(brandId, httpRequest);
        UserAccount brandUser = resolveBrandUser(brandProfile);
        Map<Long, Map<String, Boolean>> out = new LinkedHashMap<>();
        if (brandUser == null || networkConnectionRepo == null) return out;
        for (TalentProfile tp : talents.findAll()) {
            UserAccount tu = resolveTalentUser(tp.getId());
            if (tu == null) continue;
            List<com.example.demo.model.NetworkConnection> between = networkConnectionRepo.findBetweenUsers(brandUser, tu);
            com.example.demo.model.NetworkConnection blk = between.stream()
                    .filter(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()))
                    .findFirst().orElse(null);
            if (blk != null) {
                boolean byMe = blk.getRequester() != null && blk.getRequester().getId().equals(brandUser.getId());
                out.put(tp.getId(), Map.of("blocked", true, "blockedByMe", byMe, "blockedByOther", !byMe));
            }
        }
        return out;
    }

    @PostMapping("/{brandId}/talents/{talentId}/block")
    public Map<String, Object> blockTalent(@PathVariable("brandId") Long brandId, @PathVariable("talentId") Long talentId, HttpServletRequest httpRequest) {
        BrandProfile brandProfile = requireOwnedBrand(brandId, httpRequest);
        UserAccount brandUser = resolveBrandUser(brandProfile);
        UserAccount talentUser = resolveTalentUser(talentId);
        if (brandUser == null || talentUser == null || networkConnectionRepo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator account not found.");
        }
        List<com.example.demo.model.NetworkConnection> between = networkConnectionRepo.findBetweenUsers(brandUser, talentUser);
        com.example.demo.model.NetworkConnection nc = between.isEmpty() ? new com.example.demo.model.NetworkConnection() : between.get(0);
        nc.setRequester(brandUser);
        nc.setRecipient(talentUser);
        nc.setStatus("BLOCKED");
        nc.setRespondedAt(java.time.LocalDateTime.now());
        networkConnectionRepo.save(nc);
        return Map.of("blocked", true, "blockedByMe", true, "blockedByOther", false, "talentId", talentId);
    }

    @PostMapping("/{brandId}/talents/{talentId}/unblock")
    public Map<String, Object> unblockTalent(@PathVariable("brandId") Long brandId, @PathVariable("talentId") Long talentId, HttpServletRequest httpRequest) {
        BrandProfile brandProfile = requireOwnedBrand(brandId, httpRequest);
        UserAccount brandUser = resolveBrandUser(brandProfile);
        UserAccount talentUser = resolveTalentUser(talentId);
        if (brandUser == null || talentUser == null || networkConnectionRepo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator account not found.");
        }
        List<com.example.demo.model.NetworkConnection> between = networkConnectionRepo.findBetweenUsers(brandUser, talentUser);
        com.example.demo.model.NetworkConnection blk = between.stream()
                .filter(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()))
                .findFirst().orElse(null);
        if (blk != null) {
            if (blk.getRequester() == null || !blk.getRequester().getId().equals(brandUser.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the account that blocked can unblock.");
            }
            blk.setStatus("ACCEPTED");
            blk.setRespondedAt(java.time.LocalDateTime.now());
            networkConnectionRepo.save(blk);
        }
        return Map.of("blocked", false, "blockedByMe", false, "blockedByOther", false, "talentId", talentId);
    }

    private boolean isBlockedBetween(UserAccount a, UserAccount b) {
        if (networkConnectionRepo == null || a == null || b == null) return false;
        return networkConnectionRepo.findBetweenUsers(a, b).stream()
                .anyMatch(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()));
    }

    private void ensureAcceptedNetworkConnection(UserAccount a, UserAccount b) {
        if (networkConnectionRepo == null || a == null || b == null) return;
        if (networkConnectionRepo.existsAcceptedBetween(a, b)) return;
        List<com.example.demo.model.NetworkConnection> existing = networkConnectionRepo.findBetweenUsers(a, b);
        if (!existing.isEmpty()) {
            com.example.demo.model.NetworkConnection nc = existing.get(0);
            if ("BLOCKED".equalsIgnoreCase(nc.getStatus())) return;
            nc.setStatus("ACCEPTED");
            nc.setRespondedAt(java.time.LocalDateTime.now());
            networkConnectionRepo.save(nc);
            return;
        }
        com.example.demo.model.NetworkConnection nc = new com.example.demo.model.NetworkConnection();
        nc.setRequester(a);
        nc.setRecipient(b);
        nc.setStatus("ACCEPTED");
        nc.setCreatedAt(java.time.LocalDateTime.now());
        nc.setRespondedAt(java.time.LocalDateTime.now());
        networkConnectionRepo.save(nc);
    }

    @PatchMapping("/{brandId}/invoices/{invoiceId}/paid")
    public PaymentInvoice recordInvoicePayment(
            @PathVariable("brandId") Long brandId,
            @PathVariable("invoiceId") Long invoiceId,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest httpRequest
    ) {
        accessService.requireModulePermission(httpRequest, brandId, "BILLING_GST", "edit");
        PaymentInvoice invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        if (!Objects.equals(invoice.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (invoice.getTotalAmount() != null && invoice.getTotalAmount().compareTo(BigDecimal.ZERO) > 0) {
            String rzpPayId = body != null ? body.getOrDefault("razorpayPaymentId", "").trim() : "";
            if (rzpPayId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Invoice settlement requires Razorpay Checkout payment verification.");
            }
            razorpayTransactionRepository.findByRazorpayPaymentId(rzpPayId)
                    .filter(t -> "PAID".equalsIgnoreCase(t.getStatus()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                            "Unverified Razorpay payment reference."));
        }
        invoice.setStatus("PAID");
        return invoices.save(invoice);
    }

    @GetMapping("/{brandId}/invoices")
    public List<PaymentInvoice> invoices(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        accessService.requireModulePermission(httpRequest, brandId, "BILLING_GST", "view");
        return invoices.findByBrandIdOrderByCreatedAtDesc(brandId);
    }

    @PostMapping("/{brandId}/invoices")
    public PaymentInvoice createInvoice(@PathVariable("brandId") Long brandId, @RequestBody Map<String, BigDecimal> body, HttpServletRequest httpRequest) {
        accessService.requireModulePermission(httpRequest, brandId, "BILLING_GST", "edit");
        BigDecimal subtotal = Optional.ofNullable(body.get("subtotal")).orElse(BigDecimal.ZERO);
        if (subtotal.signum() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subtotal cannot be negative.");
        PaymentInvoice invoice = new PaymentInvoice();
        invoice.setBrandId(brandId);
        invoice.setInvoiceNumber("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        invoice.setSubtotal(subtotal);
        invoice.setGstAmount(subtotal.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP));
        invoice.setTdsAmount(subtotal.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP));
        invoice.setTotalAmount(subtotal.add(invoice.getGstAmount()).subtract(invoice.getTdsAmount()));
        return invoices.save(invoice);
    }

    @GetMapping("/{brandId}/pitches")
    public List<BrandCampaignPitch> listPitches(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        return pitches.findByBrandIdOrderByCreatedAtDesc(brandId);
    }

    @PatchMapping("/{brandId}/pitches/{pitchId}/status")
    public BrandCampaignPitch updatePitchStatus(@PathVariable("brandId") Long brandId, @PathVariable("pitchId") Long pitchId,
            @RequestBody Map<String, String> body, HttpServletRequest httpRequest) {
        requireOwnedBrand(brandId, httpRequest);
        BrandCampaignPitch pitch = pitches.findById(pitchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pitch not found."));
        if (!Objects.equals(pitch.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        String status = body.getOrDefault("status", "SHORTLISTED").trim().toUpperCase(Locale.ROOT);
        if (!List.of("SUBMITTED", "PENDING", "SHORTLISTED", "ACCEPTED", "HIRED", "DECLINED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pitch status.");
        }
        if ((pitch.getQuoteInr() == null || pitch.getQuoteInr().compareTo(java.math.BigDecimal.ZERO) <= 0)
                && pitch.getCampaignId() != null) {
            campaigns.findById(pitch.getCampaignId())
                    .map(Campaign::getBudgetPerTalent)
                    .filter(b -> b != null && b.compareTo(java.math.BigDecimal.ZERO) > 0)
                    .ifPresent(pitch::setQuoteInr);
        }
        pitch.setStatus(status);
        BrandCampaignPitch saved = pitches.save(pitch);
        UserAccount brandUser = sessionAuthService.requireUser(httpRequest);
        Campaign linkedCampaign = saved.getCampaignId() != null ? campaigns.findById(saved.getCampaignId()).orElse(null) : null;
        BrandProfile brandProfile = brands.findById(brandId).orElse(null);
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.syncPromoPostRequestFromPitch(saved, linkedCampaign, brandUser);
        }
        if (("ACCEPTED".equals(status) || "HIRED".equals(status)) && saved.getApplicantUserId() != null) {
            if (contractService != null) {
                try {
                    contractService.ensureContractForAcceptedPitch(saved, linkedCampaign, brandUser);
                } catch (Exception ignored) {}
            }
            if (campaignPromotionSyncService != null) {
                campaignPromotionSyncService.ensurePromotionRequestForHiredPitch(saved, linkedCampaign, brandProfile, brandUser);
            }
            Long recId = saved.getCampaignId() != null ? saved.getCampaignId() : saved.getId();
            java.math.BigDecimal agreed = saved.getQuoteInr() != null ? saved.getQuoteInr() : java.math.BigDecimal.ZERO;
            String title = saved.getCampaignTitle() != null ? saved.getCampaignTitle() : "Brand Campaign Collaboration";
            if (platformContractService != null && platformContractRepository != null) {
                boolean hasContract = platformContractRepository.findByPartyId(saved.getApplicantUserId()).stream()
                        .anyMatch(c -> "BRAND_EVENT_COLLAB".equalsIgnoreCase(c.getRelatedModule())
                                && Objects.equals(c.getRelatedRecordId(), recId)
                                && c.getFirstParty() != null && Objects.equals(c.getFirstParty().getId(), brandUser.getId()));
                if (!hasContract) {
                    Map<String, Object> cPayload = new LinkedHashMap<>();
                    cPayload.put("secondPartyId", saved.getApplicantUserId());
                    cPayload.put("relatedModule", "BRAND_EVENT_COLLAB");
                    cPayload.put("relatedRecordId", recId);
                    cPayload.put("contractType", "BRAND_EVENT_COLLAB");
                    cPayload.put("serviceDetails", title);
                    cPayload.put("agreedAmount", agreed);
                    cPayload.put("termsAndConditions", "Brand & Event Promotion Collaboration Agreement.");
                    cPayload.put("contractStatus", "SENT");
                    platformContractService.createContract(brandUser, cPayload);
                }
            }
        }
        if (saved.getApplicantUserId() != null) {
            userAccountRepository.findById(saved.getApplicantUserId()).ifPresent(applicant -> {
                if (availabilitySyncService != null) {
                    availabilitySyncService.syncForUser(applicant);
                }
                vendorNotificationRepository.save(new VendorNotification(
                        applicant,
                        "Brand Pitch " + status,
                        "Your pitch for \"" + (saved.getCampaignTitle() != null ? saved.getCampaignTitle() : "Brand Campaign")
                                + "\" was marked " + status + ".",
                        "BRAND_PITCH_" + status,
                        saved.getId()
                ));
            });
        }
        return saved;
    }

    @GetMapping("/{brandId}/overview")
    public Map<String, Object> overview(@PathVariable("brandId") Long brandId, HttpServletRequest httpRequest) {
        var membership = accessService.requireAccess(httpRequest, brandId);
        BrandProfile profile = membership.brand();
        Map<String, Object> map = new LinkedHashMap<>();
        PlanType effective = profile.getPlanType() != null ? profile.getPlanType() : PlanType.FREE;
        map.put("activeCampaigns", campaigns.countByBrandIdAndStatus(brandId, "ACTIVE"));
        map.put("campaignLimit", guard.resolveCampaignLimit(profile));
        map.put("promoVideoLimit", effective.getEffectivePromoVideoLimit(profile.getBillingCycle()));
        map.put("teamSeatsLimit", guard.resolveTeamSeatsLimit(profile));
        map.put("pendingRequests", requests.countByBrandIdAndStatus(brandId, HireRequestStatus.PENDING_RESPONSE));
        map.put("wishlistedTalent", wishlists.findByBrandId(brandId).size());
        if (accessService.hasModulePermission(membership, "BILLING_GST", "view")) {
            map.put("walletBalanceInr", 0);
        }
        map.put("planType", effective.name());
        map.put("subscriptionTier", profile.getSubscriptionTier() != null ? profile.getSubscriptionTier().name() : effective.name());
        map.put("billingCycle", profile.getBillingCycle());
        map.put("isProfileComplete", profile.isProfileComplete());
        map.put("profileComplete", profile.isProfileComplete());
        map.put("subscriptionSelected", profile.isSubscriptionSelected());
        map.put("subscriptionLockedUntil", profile.getSubscriptionLockedUntil());
        map.put("industryCategory", profile.getIndustryCategory());
        map.put("logoUrl", profile.getLogoUrl());
        map.put("unreadNotifications", notifications.findByBrandIdOrderByCreatedAtDesc(brandId).stream().filter(n -> !n.isRead()).count());
        map.put("messageCount", messages.countByBrandId(brandId));
        map.put("pendingPitches", pitches.countByBrandIdAndStatus(brandId, "PENDING"));
        map.put("featureFlags", featureFlagsFor(effective, guard.allowsTeams(profile)));
        map.put("teamSeatsLimit", guard.resolveTeamSeatsLimit(profile));
        return map;
    }

    private BrandProfile requireOwnedBrand(Long brandId, HttpServletRequest request) {
        return accessService.requireAccess(request, brandId).brand();
    }

    private static Map<String, Boolean> featureFlagsFor(PlanType plan) {
        PlanType effective = plan != null ? plan : PlanType.FREE;
        return featureFlagsFor(effective, effective.allowsFeature("TEAMS"));
    }

    private static Map<String, Boolean> featureFlagsFor(PlanType plan, boolean allowTeams) {
        PlanType effective = plan != null ? plan : PlanType.FREE;
        Map<String, Boolean> flags = new LinkedHashMap<>();
        flags.put("FIND_CREATORS", true);
        flags.put("WISHLISTED", true);
        flags.put("PROJECT_POST", true);
        flags.put("MESSAGES", true);
        flags.put("REQUEST_ALERTS", true);
        flags.put("TEAMS", allowTeams);
        flags.put("CREATOR_REVIEW", effective.canBuildTeams());
        flags.put("INFLUENCER_TEAM_BUILDER", effective.canBuildTeams() || allowTeams);
        return flags;
    }

    private static Map<String, Object> toBrandSessionSummary(BrandProfile profile,
                                                             WorkspaceAccessService.WorkspaceMembership membership,
                                                             UserAccount user,
                                                             long adminSeatsUsed) {
        PlanType plan = profile.getPlanType() != null ? profile.getPlanType() : PlanType.FREE;
        WorkspaceRole role = membership != null && membership.role() != null ? membership.role() : WorkspaceRole.VIEWER;
        TeamMember tm = membership != null ? membership.member() : null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("brandId", profile.getId());
        m.put("brandName", profile.getBrandName());
        m.put("accountEmail", profile.getAccountEmail());
        m.put("actorUserId", user != null ? user.getId() : null);
        m.put("actorEmail", user != null ? user.getEmail() : profile.getAccountEmail());
        m.put("actorName", user != null ? user.getFullName() : profile.getBrandName());
        m.put("workspaceRole", role.name());
        m.put("permissions", WorkspaceAccessService.resolveEffectivePermissions(tm, role));
        m.put("campaignScope", tm != null && tm.getCampaignScope() != null ? tm.getCampaignScope() : "ALL");
        m.put("assignedCampaignIds", tm != null && tm.getAssignedCampaignIds() != null ? tm.getAssignedCampaignIds() : "");
        m.put("accessExpiresAt", tm != null ? tm.getAccessExpiresAt() : null);
        m.put("adminSeatsUsed", adminSeatsUsed);
        m.put("maxAdminSeats", WorkspaceAccessService.MAX_ADMIN_SEATS);
        m.put("planType", plan.name());
        m.put("subscriptionTier", profile.getSubscriptionTier() != null ? profile.getSubscriptionTier().name() : plan.name());
        m.put("billingCycle", profile.getBillingCycle());
        m.put("isProfileComplete", profile.isProfileComplete());
        m.put("profileComplete", profile.isProfileComplete());
        m.put("subscriptionSelected", profile.isSubscriptionSelected());
        m.put("subscriptionLockedUntil", profile.getSubscriptionLockedUntil());
        m.put("industryCategory", profile.getIndustryCategory());
        m.put("logoUrl", profile.getLogoUrl());
        m.put("featureFlags", featureFlagsFor(plan));
        return m;
    }
}
