package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.InvestorWorkspaceService;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SubscriptionService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.PaymentInvoice;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.PaymentInvoiceRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.SubscriptionPayment;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.SubscriptionPaymentRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
public class AdminGovernanceController {

    private final SessionAuthService sessionAuthService;
    private final UserAccountRepository userAccountRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final SubscriptionPaymentRepository castingPaymentRepository;
    private final CastingCompanyRepository castingCompanyRepository;
    private final PaymentInvoiceRepository brandInvoiceRepository;
    private final BrandProfileRepository brandProfileRepository;
    private final VendorInvoiceRepository vendorInvoiceRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final PlatformAnnouncementRepository announcementRepository;
    private final PlatformSettingRepository settingRepository;
    private final PortalBridgeService portalBridgeService;
    private final SubscriptionService subscriptionService;
    private final InvestorWorkspaceService investorWorkspaceService;
    private final boolean mailEnabled;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionHouseRepository productionHouseRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.AdminMonitoringService adminMonitoringService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    public AdminGovernanceController(
            SessionAuthService sessionAuthService,
            UserAccountRepository userAccountRepository,
            UserSubscriptionRepository userSubscriptionRepository,
            SubscriptionPaymentRepository castingPaymentRepository,
            CastingCompanyRepository castingCompanyRepository,
            PaymentInvoiceRepository brandInvoiceRepository,
            BrandProfileRepository brandProfileRepository,
            VendorInvoiceRepository vendorInvoiceRepository,
            SupportTicketRepository supportTicketRepository,
            PlatformAnnouncementRepository announcementRepository,
            PlatformSettingRepository settingRepository,
            PortalBridgeService portalBridgeService,
            SubscriptionService subscriptionService,
            InvestorWorkspaceService investorWorkspaceService,
            @Value("${app.mail.enabled:false}") boolean mailEnabled
    ) {
        this.sessionAuthService = sessionAuthService;
        this.userAccountRepository = userAccountRepository;
        this.userSubscriptionRepository = userSubscriptionRepository;
        this.castingPaymentRepository = castingPaymentRepository;
        this.castingCompanyRepository = castingCompanyRepository;
        this.brandInvoiceRepository = brandInvoiceRepository;
        this.brandProfileRepository = brandProfileRepository;
        this.vendorInvoiceRepository = vendorInvoiceRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.announcementRepository = announcementRepository;
        this.settingRepository = settingRepository;
        this.portalBridgeService = portalBridgeService;
        this.subscriptionService = subscriptionService;
        this.investorWorkspaceService = investorWorkspaceService;
        this.mailEnabled = mailEnabled;
    }

    @GetMapping("/api/admin/users")
    public List<Map<String, Object>> listAllUsers(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        List<UserRole> roles = List.of(
                UserRole.ACTOR, UserRole.INFLUENCER, UserRole.CASTING, UserRole.PRODUCTION_HOUSE,
                UserRole.BRAND, UserRole.EVENT_MANAGEMENT, UserRole.VENDOR, UserRole.USER, UserRole.INVESTOR
        );
        return userAccountRepository.findByRoleInOrderByIdDesc(roles).stream()
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.getId());
                    m.put("fullName", u.getFullName());
                    m.put("email", u.getEmail());
                    m.put("role", u.getRole().name());
                    m.put("roleDisplayName", u.getRole().getDisplayName());
                    m.put("organizationName", u.getOrganizationName() == null ? "" : u.getOrganizationName());
                    m.put("city", u.getCity() == null ? "" : u.getCity());
                    m.put("phone", u.getPhone() == null ? "" : u.getPhone());
                    m.put("verificationStatus", u.getVerificationStatus() == null ? VerificationStatus.APPROVED.name() : u.getVerificationStatus().name());
                    m.put("suspended", u.isSuspended());
                    m.put("active", !u.isSuspended());
                    boolean isProOrUser = u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER || u.getRole() == UserRole.USER;
                    String docFile = !isProOrUser && u.getDocumentFileName() != null ? u.getDocumentFileName().trim() : "";
                    m.put("documentType", !isProOrUser && u.getDocumentType() != null ? u.getDocumentType() : "");
                    m.put("documentNumber", !isProOrUser && u.getDocumentNumber() != null ? u.getDocumentNumber() : "");
                    m.put("documentFileName", docFile);
                    m.put("documentUrl", !docFile.isEmpty() ? ("/api/admin/verifications/" + u.getId() + "/document") : "");
                    return m;
                })
                .toList();
    }

    @PostMapping("/api/admin/users/{id}/suspend")
    public Map<String, Object> suspendUser(@PathVariable("id") Long id, HttpServletRequest request) {
        return toggleUserSuspension(id, true, request);
    }

    @PostMapping("/api/admin/users/{id}/reactivate")
    public Map<String, Object> reactivateUser(@PathVariable("id") Long id, HttpServletRequest request) {
        return toggleUserSuspension(id, false, request);
    }

    @DeleteMapping("/api/admin/users/{id}")
    public Map<String, Object> deleteUser(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        if (adminMonitoringService != null) {
            return adminMonitoringService.deleteUserAccount(admin, id);
        }
        UserAccount user = userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot delete administrator account.");
        }
        userAccountRepository.delete(user);
        return Map.of("deleted", true, "id", id);
    }

    private Map<String, Object> toggleUserSuspension(Long id, boolean suspend, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        UserAccount user = userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot suspend administrator account.");
        }
        user.setSuspended(suspend);
        UserAccount saved = userAccountRepository.save(user);
        if (saved.getRole() == UserRole.CASTING) {
            portalBridgeService.syncCastingCompanySuspension(saved, suspend);
        } else if (saved.getRole() == UserRole.PRODUCTION_HOUSE && productionHouseRepository != null) {
            productionHouseRepository.findByUserAccountId(saved.getId()).ifPresent(ph -> {
                ph.setSuspended(suspend);
                ph.setUpdatedAt(LocalDateTime.now());
                productionHouseRepository.save(ph);
            });
        }
        return Map.of("id", saved.getId(), "suspended", saved.isSuspended(), "active", !saved.isSuspended());
    }

    @GetMapping("/api/admin/overview-metrics")
    public Map<String, Object> unifiedOverviewMetrics(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        List<UserAccount> accounts = userAccountRepository.findAll().stream()
                .filter(u -> u.getRole() != UserRole.ADMIN)
                .toList();
        long pendingUsers = accounts.stream()
                .filter(u -> u.getRole() != UserRole.ACTOR && u.getRole() != UserRole.INFLUENCER && u.getRole() != UserRole.USER)
                .filter(u -> u.getVerificationStatus() == VerificationStatus.PENDING)
                .count();
        long approvedPartners = accounts.stream()
                .filter(u -> u.getRole() != UserRole.ACTOR && u.getRole() != UserRole.INFLUENCER)
                .filter(u -> u.getVerificationStatus() == VerificationStatus.APPROVED && !u.isSuspended())
                .count();

        Map<String, Object> subAnalytics = subscriptionService.adminSubscriptionAnalytics();
        BigDecimal userSubRevenue = new BigDecimal(String.valueOf(subAnalytics.getOrDefault("totalRevenue", BigDecimal.ZERO)));
        BigDecimal castingRevenue = castingPaymentRepository.findAll().stream()
                .map(SubscriptionPayment::getTotalPaidInr)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalRevenue = userSubRevenue.add(castingRevenue);

        long openTickets = supportTicketRepository.findAll().stream()
                .filter(t -> !"RESOLVED".equalsIgnoreCase(t.getStatus()))
                .count();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalUsers", accounts.size());
        res.put("pendingVerifications", pendingUsers);
        res.put("approvedPartners", approvedPartners);
        res.put("totalRevenue", totalRevenue);
        res.put("openComplaints", openTickets);
        res.put("castingCompaniesTotal", castingCompanyRepository.count());
        res.put("activeSubscriptions", subAnalytics.getOrDefault("activeSubscriptions", 0));
        return res;
    }

    @GetMapping("/api/admin/payments")
    public List<Map<String, Object>> listAllPayments(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        List<Map<String, Object>> rows = new ArrayList<>();

        userSubscriptionRepository.findAllByOrderByIdDesc().stream()
                .filter(s -> s.getTotalPaid() != null && s.getTotalPaid().compareTo(BigDecimal.ZERO) > 0)
                .forEach(s -> {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("id", "SUB-" + s.getId());
                    r.put("subscriberName", s.getUser().getOrganizationName() != null && !s.getUser().getOrganizationName().isBlank()
                            ? s.getUser().getOrganizationName() : s.getUser().getFullName());
                    r.put("email", s.getUser().getEmail());
                    r.put("portal", s.getPlan().getDashboardRole().getDisplayName());
                    r.put("plan", s.getPlan().getPlanName() + " (" + s.getBillingCycle() + ")");
                    r.put("planTier", s.getPlan().getTier());
                    r.put("amount", s.getTotalPaid());
                    r.put("date", s.getCreatedAt() != null ? s.getCreatedAt().toLocalDate().toString() : "");
                    r.put("method", "Subscription");
                    r.put("invoice", s.getInvoiceNumber());
                    r.put("status", s.getStatus());
                    rows.add(r);
                });

        Map<Long, CastingCompany> companiesById = castingCompanyRepository.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        castingPaymentRepository.findAll().forEach(p -> {
            CastingCompany c = companiesById.get(p.getCompanyId());
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", "CPAY-" + p.getId());
            r.put("subscriberName", c != null ? c.getCompanyName() : "Casting Studio #" + p.getCompanyId());
            r.put("email", c != null ? c.getCompanyEmail() : "");
            r.put("portal", "Casting Productions");
            r.put("plan", p.getPassName());
            r.put("planTier", p.getPassCode());
            r.put("amount", p.getTotalPaidInr());
            r.put("date", p.getPaidAt() != null ? p.getPaidAt().toLocalDate().toString() : "");
            r.put("method", p.getPaymentMethod());
            r.put("invoice", p.getTransactionRef());
            r.put("status", p.getPaymentStatus());
            rows.add(r);
        });

        Map<Long, BrandProfile> brandsById = brandProfileRepository.findAll().stream()
                .collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
        brandInvoiceRepository.findAll().forEach(inv -> {
            BrandProfile b = brandsById.get(inv.getBrandId());
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", "BRINV-" + inv.getId());
            r.put("subscriberName", b != null ? b.getBrandName() : "Brand #" + inv.getBrandId());
            r.put("email", b != null && b.getAccountEmail() != null ? b.getAccountEmail() : "");
            r.put("portal", "Brand Promotions");
            r.put("plan", "Brand Collaboration Invoice");
            r.put("planTier", b != null && b.getPlanType() != null ? b.getPlanType().name() : "BRAND");
            r.put("amount", inv.getTotalAmount());
            r.put("date", inv.getCreatedAt() != null ? inv.getCreatedAt().toLocalDate().toString() : "");
            r.put("method", "Invoice");
            r.put("invoice", inv.getInvoiceNumber());
            r.put("status", inv.getStatus());
            rows.add(r);
        });

        vendorInvoiceRepository.findAll().forEach(vInv -> {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", "VINV-" + vInv.getId());
            r.put("subscriberName", vInv.getVendorCompanyName());
            r.put("email", vInv.getVendorEmail());
            r.put("portal", "Vendors Management");
            r.put("plan", vInv.getServiceDescription());
            r.put("planTier", "SERVICE");
            r.put("amount", vInv.getTotalAmount());
            r.put("date", vInv.getInvoiceDate() != null ? vInv.getInvoiceDate().toString() : "");
            r.put("method", "Vendor Invoice");
            r.put("invoice", vInv.getInvoiceNumber());
            r.put("status", vInv.getPaymentStatus().name());
            rows.add(r);
        });

        rows.sort((a, b) -> String.valueOf(b.get("date")).compareTo(String.valueOf(a.get("date"))));
        return rows;
    }

    @GetMapping("/api/admin/fundraising-requests")
    public List<Map<String, Object>> listFundraisingRequests(
            @RequestParam(required = false) String status,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return investorWorkspaceService.listAdminFundraisingRequests(status);
    }

    @PostMapping("/api/admin/fundraising-requests/{id}/approve")
    public Map<String, Object> approveFundraisingRequest(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String remarks = body != null ? body.get("remarks") : "";
        return investorWorkspaceService.reviewFundraisingRequest(admin, id, true, remarks);
    }

    @PostMapping("/api/admin/fundraising-requests/{id}/reject")
    public Map<String, Object> rejectFundraisingRequest(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String remarks = body != null ? body.get("remarks") : "";
        return investorWorkspaceService.reviewFundraisingRequest(admin, id, false, remarks);
    }

    @GetMapping("/api/admin/announcements")
    public List<PlatformAnnouncement> listAnnouncementsAdmin(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return announcementRepository.findAllByOrderByCreatedAtDescIdDesc();
    }

    @PostMapping("/api/admin/announcements")
    public PlatformAnnouncement createAnnouncement(@RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        String title = body.getOrDefault("title", "").trim();
        String message = body.getOrDefault("message", "").trim();
        String rawTarget = body.getOrDefault("targetRole", body.getOrDefault("audience", "ALL")).trim();
        if (title.isEmpty() || message.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title and message are required.");
        }
        String canonicalRole = resolveCanonicalTargetRole(rawTarget);
        if (canonicalRole == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid target portal: " + rawTarget);
        }
        PlatformAnnouncement a = new PlatformAnnouncement();
        a.setTitle(title);
        a.setTargetRole(canonicalRole);
        a.setAudience(audienceDisplayLabel(canonicalRole));
        a.setMessage(message);
        a.setCreatedByEmail(admin.getEmail());
        a.setCreatedAt(LocalDateTime.now());
        a.setActive(true);
        PlatformAnnouncement saved = announcementRepository.save(a);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyAdminAnnouncementToTargets(saved);
        }
        return saved;
    }

    @DeleteMapping("/api/admin/announcements/{id}")
    public Map<String, Boolean> deleteAnnouncement(@PathVariable("id") Long id, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        announcementRepository.deleteById(id);
        return Map.of("deleted", true);
    }

    @GetMapping("/api/platform/announcements")
    public List<PlatformAnnouncement> listActiveAnnouncements(
            @RequestParam(value = "role", required = false) String requestedRole,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        UserRole effectiveRole = user.getRole();
        if (effectiveRole == UserRole.ADMIN) {
            if (requestedRole != null && !requestedRole.isBlank()) {
                try {
                    UserRole preview = UserRole.valueOf(resolveCanonicalTargetRole(requestedRole));
                    return announcementRepository.findByActiveTrueOrderByCreatedAtDescIdDesc().stream()
                            .filter(a -> matchesAudienceForRole(a, preview))
                            .toList();
                } catch (IllegalArgumentException ignored) {}
            }
            return announcementRepository.findByActiveTrueOrderByCreatedAtDescIdDesc();
        }
        return announcementRepository.findByActiveTrueOrderByCreatedAtDescIdDesc().stream()
                .filter(a -> matchesAudienceForRole(a, effectiveRole))
                .toList();
    }

    public static String resolveCanonicalTargetRole(String raw) {
        if (raw == null || raw.isBlank()) return "ALL";
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "ALL", "ALL USERS", "ALL PORTALS", "ALL PORTALS (EVERYONE)" -> "ALL";
            case "USER", "USERS", "USERS & AUDIENCE", "USERS & AUDIENCE PORTAL", "AUDIENCE" -> "USER";
            case "ACTOR", "ACTORS", "PROFESSIONALS (ACTORS)", "PROFESSIONALS (ACTORS) PORTAL", "PROFESSIONALS" -> "ACTOR";
            case "ACTOR,USER", "USER,ACTOR", "PRO_USER", "PROFESSIONALS & USERS", "PROFESSIONALS & USERS PORTAL" -> "ACTOR,USER";
            case "INFLUENCER", "INFLUENCERS", "INFLUENCERS & CREATORS", "INFLUENCERS & CREATORS PORTAL", "CREATORS" -> "INFLUENCER";
            case "CASTING", "CASTING & PRODUCTION", "CASTING & PRODUCTIONS", "CASTING & PRODUCTIONS PORTAL", "CASTING PRODUCTIONS" -> "CASTING";
            case "PRODUCTION_HOUSE", "PRODUCTION HOUSE", "PRODUCTION HOUSES", "PRODUCTION HOUSE PORTAL" -> "PRODUCTION_HOUSE";
            case "BRAND", "BRANDS", "BRAND PROMOTIONS", "BRAND PROMOTIONS PORTAL" -> "BRAND";
            case "EVENT_MANAGEMENT", "EVENT MANAGEMENT", "EVENT MANAGEMENT PORTAL", "EVENTS" -> "EVENT_MANAGEMENT";
            case "BRANDS & EVENT MANAGEMENT" -> "BRAND,EVENT_MANAGEMENT";
            case "VENDOR", "VENDORS", "VENDORS MANAGEMENT", "VENDORS MANAGEMENT PORTAL" -> "VENDOR";
            case "INVESTOR", "INVESTORS", "INVESTORS PORTAL" -> "INVESTOR";
            default -> {
                try {
                    yield UserRole.valueOf(upper).name();
                } catch (IllegalArgumentException ex) {
                    yield null;
                }
            }
        };
    }

    public static String audienceDisplayLabel(String canonicalRole) {
        if (canonicalRole == null || canonicalRole.isBlank()) return "All Portals";
        return switch (canonicalRole.trim().toUpperCase(Locale.ROOT)) {
            case "ALL" -> "All Portals";
            case "USER" -> "Users & Audience";
            case "ACTOR" -> "Professionals (Actors)";
            case "ACTOR,USER", "USER,ACTOR" -> "Professionals & Users";
            case "INFLUENCER" -> "Influencers & Creators";
            case "CASTING" -> "Casting & Productions";
            case "PRODUCTION_HOUSE" -> "Production House";
            case "BRAND" -> "Brand Promotions";
            case "EVENT_MANAGEMENT" -> "Event Management";
            case "BRAND,EVENT_MANAGEMENT" -> "Brands & Event Management";
            case "VENDOR" -> "Vendors Management";
            case "INVESTOR" -> "Investors";
            default -> canonicalRole;
        };
    }

    public static boolean matchesAudienceForRole(PlatformAnnouncement a, UserRole viewerRole) {
        if (a == null || !a.isActive() || viewerRole == null) return false;
        String raw = (a.getTargetRole() != null && !a.getTargetRole().isBlank())
                ? a.getTargetRole()
                : resolveCanonicalTargetRole(a.getAudience());
        if (raw == null || raw.isBlank()) return false;
        if ("ALL".equalsIgnoreCase(raw)) return true;
        for (String token : raw.split(",")) {
            if (viewerRole.name().equalsIgnoreCase(token.trim())) {
                return true;
            }
        }
        return false;
    }

    @GetMapping("/api/admin/settings")
    public Map<String, Object> getSettings(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return buildSettingsMap();
    }

    @PutMapping("/api/admin/settings")
    public Map<String, Object> updateSettings(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        saveBoolSetting("docGateEnabled", body.get("docGateEnabled"));
        saveBoolSetting("emailDispatchEnabled", body.get("emailDispatchEnabled"));
        saveBoolSetting("maintenanceBanner", body.get("maintenanceBanner"));
        return buildSettingsMap();
    }

    @GetMapping("/api/public/platform-status")
    public Map<String, Object> publicStatus() {
        return Map.of("maintenanceBanner", readBoolSetting("maintenanceBanner", false));
    }

    private void saveBoolSetting(String key, Object value) {
        if (value == null) return;
        PlatformSetting setting = settingRepository.findById(key)
                .orElseGet(() -> new PlatformSetting(key, "true"));
        setting.setSettingValue(String.valueOf(Boolean.parseBoolean(String.valueOf(value))));
        setting.setUpdatedAt(LocalDateTime.now());
        settingRepository.save(setting);
    }

    private boolean readBoolSetting(String key, boolean fallback) {
        return settingRepository.findById(key)
                .map(s -> Boolean.parseBoolean(s.getSettingValue()))
                .orElse(fallback);
    }

    private Map<String, Object> buildSettingsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("docGateEnabled", readBoolSetting("docGateEnabled", true));
        m.put("emailDispatchEnabled", readBoolSetting("emailDispatchEnabled", mailEnabled));
        m.put("maintenanceBanner", readBoolSetting("maintenanceBanner", false));
        m.put("mailConfigured", mailEnabled);
        return m;
    }
}
