package in.sp.main.controller;

import com.example.demo.model.RazorpayPaymentTransaction;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.RazorpayPaymentTransactionRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.CastingLiveStatsService;
import com.example.demo.service.CastingPortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SubscriptionService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.SubscriptionPass;
import in.sp.main.entity.SubscriptionPayment;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.SubscriptionPassRepository;
import in.sp.main.repository.SubscriptionPaymentRepository;
import in.sp.main.service.NotificationService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Handles the 3 Subscription Passes pricing, checkout, and quota activation
 * strictly after Super Admin approval.
 */
@RestController
@RequestMapping("/api/subscription")
public class SubscriptionController {

    private final SubscriptionPassRepository passRepo;
    private final SubscriptionPaymentRepository paymentRepo;
    private final CastingCompanyRepository companyRepo;
    private final SessionAuthHelper authHelper;
    private final NotificationService notificationService;
    private final RazorpayPaymentTransactionRepository razorpayTxRepo;
    private final CastingLiveStatsService castingLiveStatsService;

    @Autowired(required = false)
    private com.example.demo.repository.SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @Autowired(required = false)
    private UserAccountRepository userAccountRepository;

    @Lazy
    @Autowired(required = false)
    private CastingPortalBridgeService castingPortalBridgeService;

    @Lazy
    @Autowired(required = false)
    private SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionPassRepository passRepo,
                                  SubscriptionPaymentRepository paymentRepo,
                                  CastingCompanyRepository companyRepo,
                                  SessionAuthHelper authHelper,
                                  NotificationService notificationService,
                                  RazorpayPaymentTransactionRepository razorpayTxRepo,
                                  CastingLiveStatsService castingLiveStatsService) {
        this.passRepo = passRepo;
        this.paymentRepo = paymentRepo;
        this.companyRepo = companyRepo;
        this.authHelper = authHelper;
        this.notificationService = notificationService;
        this.razorpayTxRepo = razorpayTxRepo;
        this.castingLiveStatsService = castingLiveStatsService;
    }

    private CastingCompany resolveApprovedCompany(HttpServletRequest request, HttpSession session) {
        if (session != null
                && SessionAuthHelper.ROLE_COMPANY.equals(session.getAttribute(SessionAuthHelper.SESSION_ROLE))) {
            return authHelper.requireApprovedActiveCompany(session);
        }
        if (request != null && sessionAuthService != null) {
            UserAccount castingUser = sessionAuthService.getCurrentUser(request)
                    .filter(u -> u.getRole() == UserRole.CASTING)
                    .orElse(null);
            if (castingUser == null) {
                HttpSession existing = request.getSession(false);
                Object cidObj = existing != null
                        ? existing.getAttribute(SessionAuthService.SESSION_ROLE_PREFIX + UserRole.CASTING.name())
                        : null;
                if (cidObj instanceof Number cidNum && userAccountRepository != null) {
                    castingUser = userAccountRepository.findById(cidNum.longValue())
                            .filter(u -> u.getRole() == UserRole.CASTING)
                            .orElse(null);
                }
            }
            if (castingUser != null) {
                if (castingUser.isSuspended()) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is suspended by Super Admin");
                }
                CastingCompany company = castingPortalBridgeService != null
                        ? castingPortalBridgeService.resolveOrCreateCastingCompany(castingUser)
                        : companyRepo.findByCompanyEmailIgnoreCase(castingUser.getEmail()).orElse(null);
                if (company == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Casting Company authentication required");
                }
                if ("Suspended".equalsIgnoreCase(company.getAccountSuspension())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is suspended by Super Admin");
                }
                if (!"Approved".equalsIgnoreCase(company.getAccountStatus())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Company is awaiting Super Admin approval");
                }
                authHelper.establishCompanySession(request.getSession(true), company);
                return company;
            }
        }
        return authHelper.requireApprovedActiveCompany(session);
    }

    @GetMapping("/passes")
    public ResponseEntity<?> getPassesForCompany(HttpServletRequest request, HttpSession session) {
        CastingCompany company = resolveApprovedCompany(request, session);
        List<Map<String, Object>> livePasses = passRepo.findAllByOrderByDisplayOrderAsc().stream()
                .map(pass -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id", pass.getId());
                    m.put("passCode", pass.getPassCode());
                    m.put("passName", pass.getPassName());
                    m.put("subtitle", pass.getSubtitle());
                    m.put("badgeText", pass.getBadgeText());
                    m.put("basePriceInr", pass.getBasePriceInr());
                    m.put("defaultMonths", pass.getDefaultMonths());
                    m.put("contactViewsLimit", pass.getContactViewsLimit());
                    m.put("contactViewsLabel", pass.getContactViewsLabel());
                    m.put("portfolioViewsLimit", pass.getPortfolioViewsLimit());
                    m.put("portfolioViewsLabel", pass.getPortfolioViewsLabel());
                    m.put("inviteAuditionLimit", pass.getInviteAuditionLimit());
                    m.put("zeroCommission", pass.isZeroCommission());
                    m.put("organiseFolders", pass.isOrganiseFolders());
                    m.put("socialShare", pass.isSocialShare());
                    m.put("projectPromotionQuota", pass.getProjectPromotionQuota());
                    m.put("projectPromotionLabel", pass.getProjectPromotionLabel());
                    m.put("callbackSupport", pass.getCallbackSupport());
                    m.put("displayOrder", pass.getDisplayOrder());
                    m.put("active", true);
                    m.put("features", java.util.List.of());
                    if (subscriptionPlanRepository != null) {
                        String tier = switch (String.valueOf(pass.getPassCode())) {
                            case "PASS_1_CONTACT" -> "FREE";
                            case "PASS_2_PROMOTION" -> "PREMIUM";
                            case "PASS_3_SUBSCRIPTION" -> "PRO";
                            default -> null;
                        };
                        if (tier != null) {
                            subscriptionPlanRepository.findByDashboardRoleAndTier(com.example.demo.model.UserRole.CASTING, tier)
                                    .ifPresent(plan -> {
                                        m.put("active", plan.isActive());
                                        m.put("planTier", tier);
                                        if (plan.getPlanName() != null && !plan.getPlanName().isBlank()) {
                                            m.put("passName", plan.getPlanName());
                                        }
                                        m.put("auditionPostsLimit", plan.getUsageLimit());
                                        m.put("teamAccountsLimit", plan.getTeamAccountsLimit());
                                        if (plan.getFeaturesSummary() != null && !plan.getFeaturesSummary().isBlank()) {
                                            m.put("features", java.util.Arrays.stream(plan.getFeaturesSummary().split("\\|"))
                                                    .map(String::trim).filter(s -> !s.isEmpty()).toList());
                                        }
                                    });
                        }
                    }
                    return m;
                })
                .filter(m -> Boolean.TRUE.equals(m.get("active")))
                .toList();
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                .body(Map.of(
                        "company", authHelper.toSafeCompanyMap(company),
                        "passes", livePasses,
                        "payments", paymentRepo.findByCompanyIdOrderByPaidAtDesc(company.getId()),
                        "liveStats", castingLiveStatsService.getCastingLiveStats()
                ));
    }

    @PostMapping("/checkout")
    public ResponseEntity<?> checkout(@RequestBody Map<String, Object> body, HttpServletRequest request, HttpSession session) {
        CastingCompany company = resolveApprovedCompany(request, session);
        authHelper.requireCompanyOwner(session);

        String passCode = String.valueOf(body.getOrDefault("passCode", ""));
        String razorpayPaymentId = String.valueOf(body.getOrDefault("razorpayPaymentId",
                body.getOrDefault("paymentReference", ""))).trim();
        int months = Integer.parseInt(String.valueOf(body.getOrDefault("durationMonths", 1)));
        if (months != 1 && months != 3 && months != 6 && months != 12) {
            months = 1;
        }

        SubscriptionPass pass = passRepo.findByPassCode(passCode)
                .orElseThrow(() -> new IllegalArgumentException("Unknown subscription pass: " + passCode));

        BigDecimal[] breakdown = computePassBreakdown(pass, months);
        BigDecimal totalPaid = breakdown[2];
        if (totalPaid.compareTo(BigDecimal.ZERO) > 0) {
            if (razorpayPaymentId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Subscription pass checkout requires verified Razorpay payment.");
            }
            RazorpayPaymentTransaction tx = razorpayTxRepo.findByRazorpayPaymentId(razorpayPaymentId)
                    .filter(t -> "PAID".equalsIgnoreCase(t.getStatus()))
                    .filter(t -> t.getPayerCompanyId() == null || t.getPayerCompanyId().equals(company.getId()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                            "Unverified Razorpay payment reference."));
            if (tx.getAmountInr() == null || tx.getAmountInr().compareTo(totalPaid) < 0) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Verified payment amount does not match pass total.");
            }
        }

        return ResponseEntity.ok(activatePassForCompany(company, pass, months, "RAZORPAY", razorpayPaymentId));
    }

    public BigDecimal[] computePassBreakdown(SubscriptionPass pass, int months) {
        int m = (months == 1 || months == 3 || months == 6 || months == 12) ? months : 1;
        BigDecimal monthlyBase = BigDecimal.valueOf(pass.getBasePriceInr())
                .divide(BigDecimal.valueOf(Math.max(1, pass.getDefaultMonths())), 2, RoundingMode.HALF_UP);
        BigDecimal discountFactor = switch (m) {
            case 6 -> new BigDecimal("0.90");
            case 12 -> new BigDecimal("0.80");
            default -> BigDecimal.ONE;
        };
        BigDecimal baseAmount = (m == pass.getDefaultMonths())
                ? BigDecimal.valueOf(pass.getBasePriceInr()).setScale(2, RoundingMode.HALF_UP)
                : monthlyBase.multiply(BigDecimal.valueOf(m)).multiply(discountFactor).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gstAmount = baseAmount.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPaid = baseAmount.add(gstAmount);
        return new BigDecimal[]{baseAmount, gstAmount, totalPaid};
    }

    public Map<String, Object> activatePassForCompany(
            CastingCompany company,
            SubscriptionPass pass,
            int months,
            String paymentMethod,
            String verifiedPaymentRef
    ) {
        int m = (months == 1 || months == 3 || months == 6 || months == 12) ? months : 1;
        BigDecimal[] breakdown = computePassBreakdown(pass, m);
        BigDecimal baseAmount = breakdown[0];
        BigDecimal gstAmount = breakdown[1];
        BigDecimal totalPaid = breakdown[2];

        LocalDate validFrom = LocalDate.now();
        LocalDate validUntil = validFrom.plusMonths(m);
        String txnRef = (verifiedPaymentRef != null && !verifiedPaymentRef.isBlank())
                ? verifiedPaymentRef.trim()
                : "EW-TXN-" + validFrom.toString().replace("-", "") + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        SubscriptionPayment existing = paymentRepo.findByTransactionRef(txnRef).orElse(null);
        SubscriptionPayment payment;
        CastingCompany saved;
        if (existing != null) {
            payment = existing;
            saved = company;
        } else {
            payment = new SubscriptionPayment();
            payment.setCompanyId(company.getId());
            payment.setPassCode(pass.getPassCode());
            payment.setPassName(pass.getPassName());
            payment.setDurationMonths(m);
            payment.setBaseAmountInr(baseAmount);
            payment.setGstAmountInr(gstAmount);
            payment.setTotalPaidInr(totalPaid);
            payment.setPaymentMethod(paymentMethod != null && !paymentMethod.isBlank() ? paymentMethod : "RAZORPAY");
            payment.setTransactionRef(txnRef);
            payment.setPaymentStatus("PAID");
            payment.setValidFrom(validFrom);
            payment.setValidUntil(validUntil);
            paymentRepo.save(payment);

            int multiplier = Math.max(1, m / Math.max(1, pass.getDefaultMonths()));
            company.setActivePassCode(pass.getPassCode());
            company.setActivePassName(pass.getPassName());
            company.setSubscriptionActive(true);
            company.setSubscriptionExpiry(validUntil);
            company.setContactViewsTotal(company.getContactViewsTotal() + pass.getContactViewsLimit() * multiplier);
            if (pass.getPortfolioViewsLimit() < 0) {
                company.setPortfolioViewsTotal(-1);
            } else if (company.getPortfolioViewsTotal() >= 0) {
                company.setPortfolioViewsTotal(company.getPortfolioViewsTotal() + pass.getPortfolioViewsLimit() * multiplier);
            }
            company.setAuditionInvitesTotal(company.getAuditionInvitesTotal() + pass.getInviteAuditionLimit() * multiplier);
            company.setProjectPromotionsRemaining(company.getProjectPromotionsRemaining() + pass.getProjectPromotionQuota() * multiplier);
            saved = companyRepo.save(company);

            notificationService.notifyCompany(saved.getId(), saved.getCompanyEmail(),
                    pass.getPassName() + " Activated",
                    "Payment " + txnRef + " (Rs. " + totalPaid + ") succeeded via Razorpay. Your Recruiter Dashboard is now unlocked until " + validUntil + ".");
        }

        if (subscriptionService != null && saved.getCompanyEmail() != null) {
            subscriptionService.syncUserSubscriptionFromCastingPass(
                    saved.getCompanyEmail(),
                    pass.getPassCode(),
                    m,
                    baseAmount,
                    gstAmount,
                    totalPaid,
                    txnRef,
                    validFrom,
                    validUntil
            );
        }

        return Map.of(
                "message", "Pass activated! Redirecting to your Entertainment World Recruiter Dashboard.",
                "payment", payment,
                "company", authHelper.toSafeCompanyMap(saved),
                "redirectTarget", "/dashboard.html"
        );
    }
}
