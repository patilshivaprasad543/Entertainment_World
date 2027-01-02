package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SubscriptionService {

    private final SubscriptionPlanRepository planRepository;
    private final UserSubscriptionRepository subscriptionRepository;
    private final PlatformCommissionRepository commissionRepository;
    private final VendorNotificationRepository notificationRepository;
    private final RazorpayPaymentTransactionRepository razorpayTransactionRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private in.sp.main.repository.SubscriptionPassRepository castingPassRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserDashboardFlowService userDashboardFlowService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private in.sp.main.repository.CastingCompanyRepository castingCompanyRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private in.sp.main.repository.SubscriptionPaymentRepository castingPaymentRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserAccountRepository userAccountRepository;

    public SubscriptionService(
            SubscriptionPlanRepository planRepository,
            UserSubscriptionRepository subscriptionRepository,
            PlatformCommissionRepository commissionRepository,
            VendorNotificationRepository notificationRepository,
            RazorpayPaymentTransactionRepository razorpayTransactionRepository
    ) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.commissionRepository = commissionRepository;
        this.notificationRepository = notificationRepository;
        this.razorpayTransactionRepository = razorpayTransactionRepository;
    }

    private static boolean isRemovedAudienceVipPlan(SubscriptionPlan p) {
        if (p == null || p.getDashboardRole() != UserRole.USER) return false;
        String tier = p.getTier() == null ? "" : p.getTier().trim().toUpperCase(Locale.ROOT);
        String name = p.getPlanName() == null ? "" : p.getPlanName().trim();
        return "VIP".equals(tier) || "Audience VIP Pro".equalsIgnoreCase(name);
    }

    public List<Map<String, Object>> getPublicPlans(UserRole role) {
        List<SubscriptionPlan> plans = (role == null
                ? planRepository.findByOrderByDashboardRoleAscMonthlyPriceAsc().stream()
                    .filter(p -> p.isActive() && p.isVisible()).toList()
                : planRepository.findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(role));
        return plans.stream()
                .filter(p -> !isRemovedAudienceVipPlan(p))
                .map(this::toPlanMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> getMySubscriptionDashboard(UserAccount user) {
        UserSubscription active = ensureActiveOrDefaultFree(user);
        UserRole effectiveRole = effectivePlanRole(user.getRole());
        List<Map<String, Object>> available = getPublicPlans(effectiveRole);
        List<Map<String, Object>> history = subscriptionRepository.findByUserOrderByIdDesc(user).stream()
                .map(this::toSubscriptionMap)
                .toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("role", user.getRole().name());
        res.put("roleDisplayName", user.getRole().getDisplayName());
        res.put("activeSubscription", active == null ? null : toSubscriptionMap(active));
        res.put("availablePlans", available);
        res.put("history", history);
        return res;
    }

    public static String normalizeBillingCycle(String raw) {
        if (raw == null) return "MONTHLY";
        String c = raw.trim().toUpperCase(Locale.ROOT);
        if ("QUARTERLY".equals(c) || "3_MONTHS".equals(c) || "3MONTHS".equals(c)) return "QUARTERLY";
        if ("HALF_YEARLY".equals(c) || "6_MONTHS".equals(c) || "6MONTHS".equals(c)) return "HALF_YEARLY";
        if ("ANNUAL".equals(c) || "YEARLY".equals(c) || "12_MONTHS".equals(c) || "12MONTHS".equals(c)) return "ANNUAL";
        return "MONTHLY";
    }

    public static BigDecimal computeCyclePrice(BigDecimal monthlyPrice, String cycle) {
        BigDecimal monthly = monthlyPrice == null ? BigDecimal.ZERO : monthlyPrice;
        return switch (normalizeBillingCycle(cycle)) {
            case "QUARTERLY" -> monthly.multiply(BigDecimal.valueOf(3))
                    .multiply(new BigDecimal("0.95")).setScale(2, RoundingMode.HALF_UP);
            case "HALF_YEARLY" -> monthly.multiply(BigDecimal.valueOf(6))
                    .multiply(new BigDecimal("0.90")).setScale(2, RoundingMode.HALF_UP);
            case "ANNUAL" -> monthly.multiply(BigDecimal.valueOf(12))
                    .multiply(new BigDecimal("0.80")).setScale(2, RoundingMode.HALF_UP);
            default -> monthly.setScale(2, RoundingMode.HALF_UP);
        };
    }

    public static int cycleDurationDays(String cycle, int defaultDays) {
        return switch (normalizeBillingCycle(cycle)) {
            case "QUARTERLY" -> 90;
            case "HALF_YEARLY" -> 180;
            case "ANNUAL" -> 365;
            default -> defaultDays;
        };
    }

    @Transactional
    public Map<String, Object> subscribe(UserAccount user, Long planId, String billingCycleRaw, String paymentRefRaw) {
        SubscriptionPlan plan = resolveAndValidatePlan(user, planId);
        String cycle = normalizeBillingCycle(billingCycleRaw);
        BigDecimal baseAmount = "ANNUAL".equals(cycle) && plan.getAnnualPrice() != null
                ? plan.getAnnualPrice()
                : computeCyclePrice(plan.getMonthlyPrice(), cycle);
        BigDecimal taxPct = plan.getTaxPercent() == null ? new BigDecimal("18.00") : plan.getTaxPercent();
        BigDecimal tax = baseAmount.multiply(taxPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal total = baseAmount.add(tax);

        if (total.compareTo(BigDecimal.ZERO) > 0) {
            if (paymentRefRaw == null || paymentRefRaw.isBlank()) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Paid subscription requires Razorpay checkout verification.");
            }
            RazorpayPaymentTransaction verifiedTx = razorpayTransactionRepository.findByRazorpayPaymentId(paymentRefRaw.trim())
                    .filter(tx -> "PAID".equalsIgnoreCase(tx.getStatus()))
                    .filter(tx -> tx.getPayerUserId() == null || Objects.equals(tx.getPayerUserId(), user.getId()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                            "Unverified payment reference. Complete Razorpay checkout first."));
            if (verifiedTx.getAmountInr() == null || verifiedTx.getAmountInr().compareTo(total) < 0) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Verified payment amount is lower than subscription total.");
            }
        }

        return activateSubscriptionInternal(user, plan, cycle, baseAmount, tax, total,
                total.compareTo(BigDecimal.ZERO) == 0 ? "FREE_TIER" : paymentRefRaw.trim());
    }

    @Transactional
    public Map<String, Object> activateVerifiedSubscription(UserAccount user, Long planId, String billingCycleRaw, String razorpayPaymentId) {
        SubscriptionPlan plan = resolveAndValidatePlan(user, planId);
        String cycle = normalizeBillingCycle(billingCycleRaw);
        BigDecimal baseAmount = "ANNUAL".equals(cycle) && plan.getAnnualPrice() != null
                ? plan.getAnnualPrice()
                : computeCyclePrice(plan.getMonthlyPrice(), cycle);
        BigDecimal taxPct = plan.getTaxPercent() == null ? new BigDecimal("18.00") : plan.getTaxPercent();
        BigDecimal tax = baseAmount.multiply(taxPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal total = baseAmount.add(tax);
        return activateSubscriptionInternal(user, plan, cycle, baseAmount, tax, total, razorpayPaymentId);
    }

    public SubscriptionPlan validatePlanSelection(UserAccount user, Long planId) {
        return resolveAndValidatePlan(user, planId);
    }

    private SubscriptionPlan resolveAndValidatePlan(UserAccount user, Long planId) {
        SubscriptionPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription plan not found."));
        if (plan.getDashboardRole() != effectivePlanRole(user.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Selected plan does not match your dashboard role.");
        }
        if (!plan.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected plan is currently inactive.");
        }
        UserRole effectiveRole = effectivePlanRole(user.getRole());
        if (effectiveRole == UserRole.CASTING && castingCompanyRepository != null && user.getEmail() != null) {
            in.sp.main.entity.CastingCompany company = castingCompanyRepository
                    .findByCompanyEmailIgnoreCase(user.getEmail().trim())
                    .orElse(null);
            if (company != null) {
                if ("Suspended".equalsIgnoreCase(company.getAccountSuspension())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is suspended by Super Admin.");
                }
                if (!"Approved".equalsIgnoreCase(company.getAccountStatus())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Company is awaiting Super Admin approval.");
                }
            }
        }
        if (effectiveRole == UserRole.ACTOR || effectiveRole == UserRole.USER) {
            UserSubscription currentActive = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE").orElse(null);
            if (currentActive != null
                    && (currentActive.getEndDate() == null || !currentActive.getEndDate().isBefore(LocalDate.now()))
                    && currentActive.getPlan() != null
                    && currentActive.getPlan().getMonthlyPrice() != null
                    && plan.getMonthlyPrice() != null
                    && plan.getMonthlyPrice().compareTo(currentActive.getPlan().getMonthlyPrice()) < 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Cannot downgrade to a lower plan until your current subscription expires on " + currentActive.getEndDate() + "."
                );
            }
        }
        return plan;
    }

    private Map<String, Object> activateSubscriptionInternal(
            UserAccount user,
            SubscriptionPlan plan,
            String cycle,
            BigDecimal baseAmount,
            BigDecimal tax,
            BigDecimal total,
            String paymentReference
    ) {
        int days = cycleDurationDays(cycle, plan.getDurationDays());

        subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE")
                .ifPresent(prev -> {
                    prev.setStatus("CANCELLED");
                    subscriptionRepository.save(prev);
                });
        List<UserSubscription> extraActiveSubs = subscriptionRepository.findByUserOrderByIdDesc(user).stream()
                .filter(prev -> "ACTIVE".equalsIgnoreCase(prev.getStatus()))
                .toList();
        for (UserSubscription prev : extraActiveSubs) {
            prev.setStatus("CANCELLED");
            subscriptionRepository.save(prev);
        }

        UserSubscription sub = new UserSubscription();
        sub.setUser(user);
        sub.setPlan(plan);
        sub.setBillingCycle(cycle);
        sub.setStatus("ACTIVE");
        sub.setStartDate(LocalDate.now());
        sub.setEndDate(LocalDate.now().plusDays(days));
        sub.setAutoRenew("AUTO".equalsIgnoreCase(plan.getRenewalRule()));
        sub.setAmountPaid(baseAmount);
        sub.setTaxAmount(tax);
        sub.setTotalPaid(total);
        sub.setPaymentReference(paymentReference);
        sub.setInvoiceNumber("SUB-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        sub.setCreatedAt(LocalDateTime.now());

        UserSubscription saved = subscriptionRepository.save(sub);

        if (user.getRole() == UserRole.CASTING) {
            syncCastingCompanyFromPlanActivation(user, plan, cycle, baseAmount, tax, total, paymentReference, saved);
        }

        notificationRepository.save(new VendorNotification(
                user,
                "Subscription Activated (" + plan.getPlanName() + ")",
                "Your " + plan.getPlanName() + " (" + cycle + ") is active until " + saved.getEndDate()
                        + ". Invoice: " + saved.getInvoiceNumber(),
                "SUBSCRIPTION_ACTIVATED",
                saved.getId()
        ));

        if (userDashboardFlowService != null) {
            userDashboardFlowService.onUserSubscriptionActivated(user, saved);
        }

        return toSubscriptionMap(saved);
    }

    @Transactional
    public Map<String, Object> cancelActiveSubscription(UserAccount user) {
        UserSubscription active = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No active subscription found."));
        active.setStatus("CANCELLED");
        subscriptionRepository.save(active);

        notificationRepository.save(new VendorNotification(
                user,
                "Subscription Cancelled",
                "Your " + active.getPlan().getPlanName() + " subscription has been cancelled.",
                "SUBSCRIPTION_CANCELLED",
                active.getId()
        ));
        return Map.of("cancelled", true);
    }

    // ==================== SUPER ADMIN ====================

    public List<Map<String, Object>> adminListAllPlans() {
        return planRepository.findByOrderByDashboardRoleAscMonthlyPriceAsc().stream()
                .map(this::toPlanMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> adminSavePlan(Long id, Map<String, Object> body) {
        SubscriptionPlan plan = id != null
                ? planRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plan not found."))
                : new SubscriptionPlan();

        if (body.get("dashboardRole") != null) {
            plan.setDashboardRole(UserRole.valueOf(String.valueOf(body.get("dashboardRole"))));
        }
        if (body.get("tier") != null) plan.setTier(String.valueOf(body.get("tier")).toUpperCase());
        if (body.get("planName") != null) plan.setPlanName(String.valueOf(body.get("planName")));
        if (body.get("monthlyPrice") != null) {
            plan.setMonthlyPrice(new BigDecimal(String.valueOf(body.get("monthlyPrice"))));
        }
        if (body.get("annualPrice") != null) {
            plan.setAnnualPrice(new BigDecimal(String.valueOf(body.get("annualPrice"))));
        } else if (body.get("monthlyPrice") != null && plan.getMonthlyPrice() != null) {
            plan.setAnnualPrice(computeCyclePrice(plan.getMonthlyPrice(), "ANNUAL"));
        } else if (plan.getMonthlyPrice() != null && plan.getAnnualPrice() == null) {
            plan.setAnnualPrice(computeCyclePrice(plan.getMonthlyPrice(), "ANNUAL"));
        }
        if (id == null && body.get("visible") == null) {
            plan.setVisible(true);
        }
        if (body.get("durationDays") != null) plan.setDurationDays(Integer.parseInt(String.valueOf(body.get("durationDays"))));
        if (body.get("usageLimit") != null) plan.setUsageLimit(Integer.parseInt(String.valueOf(body.get("usageLimit"))));
        if (body.get("teamAccountsLimit") != null) plan.setTeamAccountsLimit(Integer.parseInt(String.valueOf(body.get("teamAccountsLimit"))));
        if (body.get("projectApplicationsLimit") != null) plan.setProjectApplicationsLimit(Integer.parseInt(String.valueOf(body.get("projectApplicationsLimit"))));
        if (body.get("promotionsLimit") != null) plan.setPromotionsLimit(Integer.parseInt(String.valueOf(body.get("promotionsLimit"))));
        if (body.get("wishlistLimit") != null) plan.setWishlistLimit(Integer.parseInt(String.valueOf(body.get("wishlistLimit"))));
        if (body.get("aiPracticeLimit") != null) plan.setAiPracticeLimit(Integer.parseInt(String.valueOf(body.get("aiPracticeLimit"))));
        if (body.get("featuresSummary") != null) plan.setFeaturesSummary(String.valueOf(body.get("featuresSummary")));
        if (body.get("renewalRule") != null) plan.setRenewalRule(String.valueOf(body.get("renewalRule")));
        if (body.get("visible") != null) plan.setVisible(Boolean.parseBoolean(String.valueOf(body.get("visible"))));
        if (body.get("active") != null) plan.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
        plan.setFeaturesSummary(syncNumericLimitsIntoFeatures(plan));

        SubscriptionPlan saved = planRepository.save(plan);
        syncCastingPassFromPlan(saved);
        return toPlanMap(saved);
    }

    private void syncCastingPassFromPlan(SubscriptionPlan plan) {
        if (castingPassRepository == null || plan == null || plan.getDashboardRole() != UserRole.CASTING) {
            return;
        }
        String tier = plan.getTier() == null ? "" : plan.getTier().trim().toUpperCase(Locale.ROOT);
        String passCode = switch (tier) {
            case "FREE" -> "PASS_1_CONTACT";
            case "PREMIUM" -> "PASS_2_PROMOTION";
            case "PRO" -> "PASS_3_SUBSCRIPTION";
            default -> null;
        };
        if (passCode == null) return;
        castingPassRepository.findByPassCode(passCode).ifPresent(pass -> {
            if (plan.getPlanName() != null && !plan.getPlanName().isBlank()) {
                pass.setPassName(plan.getPlanName());
            }
            if (plan.getMonthlyPrice() != null) {
                int monthly = plan.getMonthlyPrice().intValue();
                if (monthly > 0) {
                    pass.setBasePriceInr(monthly * Math.max(1, pass.getDefaultMonths()));
                }
            }
            if (plan.getFeaturesSummary() != null && !plan.getFeaturesSummary().isBlank()) {
                String summary = plan.getFeaturesSummary().replace("|", " • ");
                pass.setSubtitle(summary.length() > 220 ? summary.substring(0, 217) + "..." : summary);
            }
            castingPassRepository.save(pass);
        });
    }

    private void syncCastingCompanyFromPlanActivation(
            UserAccount user,
            SubscriptionPlan plan,
            String cycle,
            BigDecimal baseAmount,
            BigDecimal tax,
            BigDecimal total,
            String paymentReference,
            UserSubscription savedSub
    ) {
        if (castingCompanyRepository == null || user == null || user.getEmail() == null) {
            return;
        }
        in.sp.main.entity.CastingCompany company = castingCompanyRepository
                .findByCompanyEmailIgnoreCase(user.getEmail().trim())
                .orElse(null);
        if (company == null) {
            return;
        }
        String tier = plan.getTier() == null ? "FREE" : plan.getTier().trim().toUpperCase(Locale.ROOT);
        String passCode = switch (tier) {
            case "PRO" -> "PASS_3_SUBSCRIPTION";
            case "PREMIUM" -> "PASS_2_PROMOTION";
            default -> "PASS_1_CONTACT";
        };
        in.sp.main.entity.SubscriptionPass pass = castingPassRepository != null
                ? castingPassRepository.findByPassCode(passCode).orElse(null)
                : null;
        int months = switch (normalizeBillingCycle(cycle)) {
            case "QUARTERLY" -> 3;
            case "HALF_YEARLY" -> 6;
            case "ANNUAL" -> 12;
            default -> 1;
        };
        int defaultMonths = pass != null ? Math.max(1, pass.getDefaultMonths()) : 1;
        int multiplier = Math.max(1, months / defaultMonths);

        int contactLimit = pass != null ? pass.getContactViewsLimit() : ("PRO".equals(tier) ? 1800 : ("PREMIUM".equals(tier) ? 250 : 65));
        int portfolioLimit = pass != null ? pass.getPortfolioViewsLimit() : ("PRO".equals(tier) ? -1 : ("PREMIUM".equals(tier) ? 1000 : 200));
        int auditionLimit = pass != null ? pass.getInviteAuditionLimit() : ("PRO".equals(tier) ? 2500 : ("PREMIUM".equals(tier) ? 150 : 75));
        int promoQuota = pass != null ? pass.getProjectPromotionQuota() : ("PRO".equals(tier) ? 2 : ("PREMIUM".equals(tier) ? 1 : 0));

        company.setActivePassCode(passCode);
        company.setActivePassName(plan.getPlanName() != null && !plan.getPlanName().isBlank()
                ? plan.getPlanName()
                : (pass != null ? pass.getPassName() : passCode));
        company.setSubscriptionActive(true);
        company.setSubscriptionExpiry(savedSub.getEndDate());
        company.setContactViewsTotal(company.getContactViewsTotal() + contactLimit * multiplier);
        if (portfolioLimit < 0) {
            company.setPortfolioViewsTotal(-1);
        } else if (company.getPortfolioViewsTotal() >= 0) {
            company.setPortfolioViewsTotal(company.getPortfolioViewsTotal() + portfolioLimit * multiplier);
        }
        company.setAuditionInvitesTotal(company.getAuditionInvitesTotal() + auditionLimit * multiplier);
        company.setProjectPromotionsRemaining(company.getProjectPromotionsRemaining() + promoQuota * multiplier);
        castingCompanyRepository.save(company);

        if (castingPaymentRepository != null) {
            String txnRef = (paymentReference == null || paymentReference.isBlank() || "FREE_TIER".equalsIgnoreCase(paymentReference))
                    ? "EW-SUB-" + user.getId() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                    : paymentReference.trim();
            if (castingPaymentRepository.findByTransactionRef(txnRef).isEmpty()) {
                in.sp.main.entity.SubscriptionPayment pay = new in.sp.main.entity.SubscriptionPayment();
                pay.setCompanyId(company.getId());
                pay.setPassCode(passCode);
                pay.setPassName(company.getActivePassName());
                pay.setDurationMonths(months);
                pay.setBaseAmountInr(baseAmount != null ? baseAmount : BigDecimal.ZERO);
                pay.setGstAmountInr(tax != null ? tax : BigDecimal.ZERO);
                pay.setTotalPaidInr(total != null ? total : BigDecimal.ZERO);
                pay.setPaymentMethod(total != null && total.compareTo(BigDecimal.ZERO) > 0 ? "RAZORPAY" : "FREE_TIER");
                pay.setTransactionRef(txnRef);
                pay.setPaymentStatus("PAID");
                pay.setValidFrom(savedSub.getStartDate());
                pay.setValidUntil(savedSub.getEndDate());
                castingPaymentRepository.save(pay);
            }
        }
    }

    @Transactional
    public void syncUserSubscriptionFromCastingPass(
            String companyEmail,
            String passCode,
            int durationMonths,
            BigDecimal baseAmount,
            BigDecimal taxAmount,
            BigDecimal totalPaid,
            String txnRef,
            LocalDate validFrom,
            LocalDate validUntil
    ) {
        if (userAccountRepository == null || companyEmail == null || companyEmail.isBlank()) {
            return;
        }
        UserAccount user = userAccountRepository.findByEmailAndRole(companyEmail.trim().toLowerCase(Locale.ROOT), UserRole.CASTING)
                .orElse(null);
        if (user == null) {
            return;
        }
        String tier = switch (String.valueOf(passCode).trim().toUpperCase(Locale.ROOT)) {
            case "PASS_3_SUBSCRIPTION" -> "PRO";
            case "PASS_2_PROMOTION" -> "PREMIUM";
            default -> "FREE";
        };
        SubscriptionPlan plan = planRepository.findByDashboardRoleAndTier(UserRole.CASTING, tier).orElse(null);
        if (plan == null) {
            return;
        }
        String cycle = switch (durationMonths) {
            case 3 -> "QUARTERLY";
            case 6 -> "HALF_YEARLY";
            case 12 -> "ANNUAL";
            default -> "MONTHLY";
        };
        List<UserSubscription> existingSubs = subscriptionRepository.findByUserOrderByIdDesc(user);
        if (txnRef != null && !txnRef.isBlank() && existingSubs.stream().anyMatch(s -> txnRef.equals(s.getPaymentReference()))) {
            return;
        }
        for (UserSubscription prev : existingSubs) {
            if ("ACTIVE".equalsIgnoreCase(prev.getStatus())) {
                prev.setStatus("CANCELLED");
                subscriptionRepository.save(prev);
            }
        }
        UserSubscription sub = new UserSubscription();
        sub.setUser(user);
        sub.setPlan(plan);
        sub.setBillingCycle(cycle);
        sub.setStatus("ACTIVE");
        sub.setStartDate(validFrom != null ? validFrom : LocalDate.now());
        sub.setEndDate(validUntil != null ? validUntil : LocalDate.now().plusMonths(Math.max(1, durationMonths)));
        sub.setAutoRenew("AUTO".equalsIgnoreCase(plan.getRenewalRule()));
        sub.setAmountPaid(baseAmount != null ? baseAmount : BigDecimal.ZERO);
        sub.setTaxAmount(taxAmount != null ? taxAmount : BigDecimal.ZERO);
        sub.setTotalPaid(totalPaid != null ? totalPaid : BigDecimal.ZERO);
        sub.setPaymentReference(txnRef != null && !txnRef.isBlank() ? txnRef : "PASS-" + passCode);
        sub.setInvoiceNumber("SUB-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
        sub.setCreatedAt(LocalDateTime.now());
        subscriptionRepository.save(sub);
    }

    @Transactional
    public Map<String, Object> adminTogglePlan(Long id) {
        SubscriptionPlan plan = planRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plan not found."));
        plan.setActive(!plan.isActive());
        SubscriptionPlan saved = planRepository.save(plan);
        syncCastingPassFromPlan(saved);
        return toPlanMap(saved);
    }

    public List<Map<String, Object>> adminListUserSubscriptions() {
        return subscriptionRepository.findAllByOrderByIdDesc().stream()
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>(toSubscriptionMap(s));
                    m.put("userName", s.getUser().getFullName());
                    m.put("userEmail", s.getUser().getEmail());
                    m.put("userRole", s.getUser().getRole().getDisplayName());
                    return m;
                })
                .toList();
    }

    public List<PlatformCommission> adminListCommissions() {
        return commissionRepository.findAll();
    }

    @Transactional
    public PlatformCommission adminUpdateCommission(Long id, BigDecimal percent, String description) {
        PlatformCommission c = commissionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commission config not found."));
        if (percent != null) c.setCommissionPercent(percent);
        if (description != null) c.setDescription(description);
        c.setUpdatedAt(LocalDateTime.now());
        return commissionRepository.save(c);
    }

    public Map<String, Object> adminSubscriptionAnalytics() {
        List<UserSubscription> all = subscriptionRepository.findAll();
        long activeCount = all.stream().filter(s -> "ACTIVE".equals(s.getStatus())).count();
        long paidActive = all.stream().filter(s -> "ACTIVE".equals(s.getStatus()) && s.getTotalPaid().compareTo(BigDecimal.ZERO) > 0).count();
        BigDecimal totalRevenue = all.stream().map(UserSubscription::getTotalPaid).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, BigDecimal> revenueByRole = new LinkedHashMap<>();
        for (UserSubscription s : all) {
            String key = s.getPlan().getDashboardRole().getDisplayName();
            revenueByRole.merge(key, s.getTotalPaid(), BigDecimal::add);
        }

        return Map.of(
                "totalSubscriptions", all.size(),
                "activeSubscriptions", activeCount,
                "paidActiveSubscriptions", paidActive,
                "totalRevenue", totalRevenue,
                "revenueByDashboard", revenueByRole
        );
    }

    // ==================== HELPERS ====================

    /**
     * Normalized Audience subscription tier: VIP, PREMIUM, STANDARD, or FREE.
     */
    public String resolveAudienceSubscriptionTier(UserAccount user) {
        if (user == null) return "FREE";
        UserSubscription active = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE")
                .orElse(null);
        if (active == null || (active.getEndDate() != null && active.getEndDate().isBefore(LocalDate.now()))) {
            return "FREE";
        }
        String tier = active.getPlan() != null && active.getPlan().getTier() != null
                ? active.getPlan().getTier().trim().toUpperCase(Locale.ROOT)
                : "FREE";
        return switch (tier) {
            case "VIP", "VIP_PRO", "PRO" -> "VIP";
            case "PREMIUM" -> "PREMIUM";
            case "STANDARD" -> "STANDARD";
            default -> "FREE";
        };
    }

    /**
     * Event booking priority level granted by the user's Audience subscription tier.
     */
    public String resolveEventBookingPriority(UserAccount user) {
        return switch (resolveAudienceSubscriptionTier(user)) {
            case "VIP" -> "VIP_PRIORITY";
            case "PREMIUM" -> "EARLY_ACCESS";
            case "STANDARD" -> "STANDARD";
            default -> "LOCKED";
        };
    }

    public String resolveEventBookingPriorityLabel(String priorityLevel) {
        if (priorityLevel == null) return "Standard Access";
        return switch (priorityLevel.trim().toUpperCase(Locale.ROOT)) {
            case "VIP_PRIORITY" -> "VIP Event Pass Priority";
            case "EARLY_ACCESS" -> "Premium Early Access Priority";
            case "STANDARD" -> "Standard Access";
            default -> "Upgrade Required";
        };
    }

    public int maxEventPassesForUser(UserAccount user) {
        if (user == null) return 0;
        return switch (resolveAudienceSubscriptionTier(user)) {
            case "VIP" -> 15;
            case "PREMIUM" -> 10;
            case "STANDARD" -> 5;
            default -> 0;
        };
    }

    public static int computeVipReservedQuota(Integer totalQuantity) {
        int cap = totalQuantity != null ? Math.max(0, totalQuantity) : 100;
        return cap >= 5 ? Math.max(1, (int) Math.floor(cap * 0.20)) : 0;
    }

    public static long extractEventPassGuestCount(UserAudienceBooking booking) {
        if (booking == null || booking.getNotes() == null) return 1L;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Guests:\\s*(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(booking.getNotes());
        if (m.find()) {
            try { return Math.max(1L, Long.parseLong(m.group(1))); } catch (NumberFormatException ignored) {}
        }
        return 1L;
    }

    /**
     * Enforces subscription pass limits, total event pass capacity, and the 20% reserved priority window
     * for Audience VIP Pro / Premium subscribers, returning the resolved priority level.
     */
    public String validateEventPassQuotaAndPriority(
            UserAccount user,
            Event event,
            int guestCount,
            long userActivePasses,
            long eventSoldPasses
    ) {
        int reqGuests = Math.max(1, guestCount);
        int maxPasses = maxEventPassesForUser(user);
        if (maxPasses <= 0) {
            String requiredPlans = (user != null && (user.getRole() == UserRole.ACTOR || user.getRole() == UserRole.INFLUENCER))
                    ? "Professional Premium or Pro plan"
                    : "Audience Standard, Premium, or VIP Pro plan";
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Event pass booking requires " + requiredPlans + ". Upgrade your plan to unlock passes."
            );
        }
        if (userActivePasses + reqGuests > maxPasses) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Event pass limit exceeded (" + userActivePasses + " used + " + reqGuests + " requested > " + maxPasses + " allowed for your plan). Upgrade your plan to book more passes."
            );
        }
        String priority = resolveEventBookingPriority(user);
        if (event != null) {
            if (!event.isPassesPublished() || "CANCELLED".equalsIgnoreCase(event.getStatus()) || "DRAFT".equalsIgnoreCase(event.getStatus())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Passes for this event have not been published by the organizer yet."
                );
            }
            int totalCap = event.getPassTotalQuantity() != null ? Math.max(0, event.getPassTotalQuantity()) : 100;
            long remaining = Math.max(0L, totalCap - eventSoldPasses);
            if (remaining < reqGuests) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        remaining == 0 ? "All passes for this event are sold out." : "Only " + remaining + " event pass(es) remaining."
                );
            }
            int vipReserved = computeVipReservedQuota(totalCap);
            long remainingAfter = remaining - reqGuests;
            boolean hasPriorityAccess = "VIP_PRIORITY".equals(priority) || "EARLY_ACCESS".equals(priority);
            if (vipReserved > 0 && remainingAfter < vipReserved && !hasPriorityAccess) {
                String priorityPlans = (user != null && (user.getRole() == UserRole.ACTOR || user.getRole() == UserRole.INFLUENCER))
                        ? "Professional Premium or Pro"
                        : "Audience Premium or VIP Pro";
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only the final " + vipReserved + " VIP / Premium Priority passes remain for this event. Upgrade to " + priorityPlans + " for priority booking."
                );
            }
        }
        return priority;
    }

    @Transactional
    public boolean hasActiveSubscription(UserAccount user) {
        if (user == null) return false;
        UserSubscription active = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE")
                .orElse(null);
        if (active == null) return false;
        if (active.getEndDate() != null && active.getEndDate().isBefore(LocalDate.now())) {
            active.setStatus("EXPIRED");
            subscriptionRepository.save(active);
            return false;
        }
        return true;
    }

    @Transactional
    public void requireActiveSubscription(UserAccount user) {
        if (!hasActiveSubscription(user)) {
            UserSubscription assigned = ensureActiveOrDefaultFree(user);
            if (assigned == null) {
                throw new ResponseStatusException(
                        HttpStatus.PAYMENT_REQUIRED,
                        "Active user subscription required to enter the User Dashboard."
                );
            }
        }
    }

    public UserSubscription getActivePaidSubscription(UserAccount user) {
        if (user == null) return null;
        Optional<UserSubscription> existing = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE");
        if (existing.isEmpty()) return null;
        UserSubscription active = existing.get();
        if (active.getEndDate() != null && active.getEndDate().isBefore(LocalDate.now())) {
            active.setStatus("EXPIRED");
            subscriptionRepository.save(active);
            return null;
        }
        return active;
    }

    @Transactional
    public UserSubscription requireActiveProductionHouseSubscription(UserAccount user, String actionLabel) {
        UserSubscription active = getActivePaidSubscription(user);
        if (active == null || active.getPlan() == null) {
            throw new ResponseStatusException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Subscription Pass required to " + actionLabel + ". Please activate a Production House Subscription Pass (1, 3, 6, or 12 months) via Razorpay first."
            );
        }
        return active;
    }

    public Map<String, Object> getLivePortalSubscribersSummary(UserAccount currentUser) {
        LocalDate today = LocalDate.now();
        List<UserSubscription> allActive = subscriptionRepository.findAllByOrderByIdDesc().stream()
                .filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus()))
                .filter(s -> s.getEndDate() == null || !s.getEndDate().isBefore(today))
                .toList();
        Map<String, Long> countsByPortal = new LinkedHashMap<>();
        countsByPortal.put("PRODUCTION_HOUSE", 0L);
        countsByPortal.put("CASTING", 0L);
        countsByPortal.put("ACTOR", 0L);
        countsByPortal.put("BRAND", 0L);
        countsByPortal.put("EVENT_MANAGEMENT", 0L);
        countsByPortal.put("VENDOR", 0L);
        countsByPortal.put("INVESTOR", 0L);
        for (UserSubscription s : allActive) {
            if (s.getUser() == null || s.getUser().getRole() == null) continue;
            String key = effectivePlanRole(s.getUser().getRole()).name();
            if (countsByPortal.containsKey(key)) {
                countsByPortal.put(key, countsByPortal.get(key) + 1L);
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalActiveSubscribers", allActive.size());
        res.put("countsByPortal", countsByPortal);
        res.put("updatedAt", LocalDateTime.now().toString());
        if (currentUser != null) {
            UserSubscription active = getActivePaidSubscription(currentUser);
            res.put("hasActivePass", active != null);
            res.put("activePass", active == null ? null : toSubscriptionMap(active));
            res.put("subscriptionRequired", currentUser.getRole() == UserRole.PRODUCTION_HOUSE && active == null);
        }
        return res;
    }

    public UserSubscription ensureActiveOrDefaultFree(UserAccount user) {
        Optional<UserSubscription> existing = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE");
        if (existing.isPresent()) {
            UserSubscription active = existing.get();
            if (active.getEndDate() != null && active.getEndDate().isBefore(LocalDate.now())) {
                active.setStatus("EXPIRED");
                subscriptionRepository.save(active);
            } else {
                return active;
            }
        }
        return planRepository.findByDashboardRoleAndTier(effectivePlanRole(user.getRole()), "FREE")
                .map(freePlan -> {
                    UserSubscription sub = new UserSubscription();
                    sub.setUser(user);
                    sub.setPlan(freePlan);
                    sub.setBillingCycle("MONTHLY");
                    sub.setStatus("ACTIVE");
                    sub.setStartDate(LocalDate.now());
                    sub.setEndDate(LocalDate.now().plusDays(3650));
                    sub.setAmountPaid(BigDecimal.ZERO);
                    sub.setTaxAmount(BigDecimal.ZERO);
                    sub.setTotalPaid(BigDecimal.ZERO);
                    sub.setPaymentReference("FREE_DEFAULT");
                    sub.setInvoiceNumber("SUB-FREE-" + user.getId());
                    sub.setCreatedAt(LocalDateTime.now());
                    return subscriptionRepository.save(sub);
                })
                .orElse(null);
    }

    private static UserRole effectivePlanRole(UserRole role) {
        return role == UserRole.INFLUENCER ? UserRole.ACTOR : role;
    }

    private static int resolveActorLimit(SubscriptionPlan p, String kind) {
        String tier = p != null && p.getTier() != null ? p.getTier().trim().toUpperCase(Locale.ROOT) : "FREE";
        return switch (kind) {
            case "project" -> p != null && p.getProjectApplicationsLimit() != null
                    ? p.getProjectApplicationsLimit()
                    : ("PRO".equals(tier) ? -1 : ("PREMIUM".equals(tier) ? 25 : 5));
            case "promo" -> p != null && p.getPromotionsLimit() != null
                    ? p.getPromotionsLimit()
                    : ("PRO".equals(tier) ? -1 : ("PREMIUM".equals(tier) ? 10 : 2));
            case "wishlist" -> p != null && p.getWishlistLimit() != null
                    ? p.getWishlistLimit()
                    : ("PRO".equals(tier) ? 500 : ("PREMIUM".equals(tier) ? 100 : 10));
            case "practice" -> p != null && p.getAiPracticeLimit() != null
                    ? p.getAiPracticeLimit()
                    : ("PRO".equals(tier) ? 20 : ("PREMIUM".equals(tier) ? 5 : 0));
            default -> p != null && p.getUsageLimit() != null ? p.getUsageLimit() : 5;
        };
    }

    private static String fmtLimitQty(int val, String unlimitedWord) {
        return (val < 0 || val >= 999999) ? unlimitedWord : String.valueOf(val);
    }

    private static String syncNumericLimitsIntoFeatures(SubscriptionPlan p) {
        String raw = p == null ? null : p.getFeaturesSummary();
        if (raw == null || raw.isBlank()) return raw;
        UserRole role = p.getDashboardRole();
        String[] parts = raw.split("\\|");
        List<String> updated = new ArrayList<>(parts.length);
        for (String part : parts) {
            String line = part.trim();
            if (line.isEmpty()) continue;
            String low = line.toLowerCase(Locale.ROOT);
            if (role == UserRole.ACTOR || role == UserRole.INFLUENCER) {
                if (p.getUsageLimit() != null && low.contains("portfolio video upload")) {
                    line = (p.getUsageLimit() < 0 ? "Unlimited" : p.getUsageLimit()) + " Portfolio Video Uploads";
                } else if (p.getProjectApplicationsLimit() != null && low.contains("project application")) {
                    line = p.getProjectApplicationsLimit() < 0
                            ? "Unlimited Project Applications"
                            : (p.getProjectApplicationsLimit() + " Project Applications / mo");
                } else if (p.getPromotionsLimit() != null && low.contains("promotion") && !low.contains("listing")) {
                    line = p.getPromotionsLimit() < 0
                            ? "Unlimited Promotions"
                            : (p.getPromotionsLimit() + " Promotions / mo");
                } else if (p.getWishlistLimit() != null && low.contains("wishlist item")) {
                    line = (p.getWishlistLimit() < 0 ? "Unlimited" : p.getWishlistLimit()) + " Wishlist Items";
                } else if (p.getAiPracticeLimit() != null && low.contains("ai audition practice")) {
                    line = p.getAiPracticeLimit() < 0
                            ? "AI Audition Practice (Unlimited)"
                            : ("AI Audition Practice (" + p.getAiPracticeLimit() + "/mo)");
                }
            } else if (role == UserRole.VENDOR) {
                if (p.getUsageLimit() != null && line.matches("(?i)^\\s*(Unlimited|\\d+)\\s+Listings?\\s*$")) {
                    int u = p.getUsageLimit();
                    line = (u < 0 ? "Unlimited" : u) + (u == 1 ? " Listing" : " Listings");
                } else if (p.getTeamAccountsLimit() != null && low.contains("team account")) {
                    int t = p.getTeamAccountsLimit();
                    line = (t < 0 ? "Unlimited" : t) + (t == 1 ? " Team Account" : " Team Accounts");
                }
            } else if (role == UserRole.CASTING) {
                if (p.getUsageLimit() != null && low.contains("active audition post")) {
                    int u = p.getUsageLimit();
                    line = (u < 0 ? "Unlimited" : u) + (u == 1 ? " Active Audition Post" : " Active Audition Posts");
                } else if (p.getTeamAccountsLimit() != null && low.contains("team account")) {
                    int t = p.getTeamAccountsLimit();
                    line = (t < 0 ? "Unlimited" : t) + (t == 1 ? " Team Account" : " Team Accounts");
                }
            } else if (role == UserRole.PRODUCTION_HOUSE) {
                if (p.getUsageLimit() != null && low.contains("active movie project")) {
                    int u = p.getUsageLimit();
                    line = (u < 0 ? "Unlimited" : u) + (u == 1 ? " Active Movie Project" : " Active Movie Projects");
                } else if (p.getProjectApplicationsLimit() != null && low.contains("face request")) {
                    int f = p.getProjectApplicationsLimit();
                    line = (f < 0 ? "Unlimited" : f) + " Face Requests / month";
                } else if (p.getTeamAccountsLimit() != null && low.contains("team account")) {
                    int t = p.getTeamAccountsLimit();
                    line = (t < 0 ? "Unlimited" : t) + (t == 1 ? " Team Account" : " Team Accounts");
                }
            } else if (role == UserRole.EVENT_MANAGEMENT) {
                if (p.getUsageLimit() != null && low.contains("active event")) {
                    int u = p.getUsageLimit();
                    line = (u < 0 ? "Unlimited" : u) + (u == 1 ? " Active Event" : " Active Events");
                } else if (p.getAiPracticeLimit() != null && low.contains("ai professional matching")) {
                    line = p.getAiPracticeLimit() < 0
                            ? "AI Professional Matching (Unlimited)"
                            : ("AI Professional Matching (" + p.getAiPracticeLimit() + "/mo)");
                } else if (p.getTeamAccountsLimit() != null && low.contains("team account")) {
                    int t = p.getTeamAccountsLimit();
                    line = (t < 0 ? "Unlimited" : t) + (t == 1 ? " Team Account" : " Team Accounts");
                }
            } else if (role == UserRole.BRAND) {
                if (p.getUsageLimit() != null && low.contains("campaign") && (low.contains("/mo") || low.contains("unlimited campaign") || low.contains("month"))) {
                    int u = p.getUsageLimit();
                    String suffix = line.contains("(") ? (" " + line.substring(line.indexOf("("))) : "";
                    line = (u < 0 || u >= 999999) ? "Unlimited campaigns" : (u + " campaigns/mo" + suffix);
                } else if (p.getTeamAccountsLimit() != null && low.contains("team seat")) {
                    int t = p.getTeamAccountsLimit();
                    line = (t < 0 ? "Unlimited" : t) + (t == 1 ? " Team Seat" : " Team Seats");
                }
            } else if (role == UserRole.INVESTOR) {
                if (p.getUsageLimit() != null && (low.contains("outgoing request") || low.contains("outgoing funding request"))) {
                    int u = p.getUsageLimit();
                    line = (u < 0 || u >= 999999)
                            ? "Unlimited Outgoing Funding Requests"
                            : ("Max " + fmtLimitQty(u, "Unlimited") + " Outgoing Requests/Month");
                } else if (p.getTeamAccountsLimit() != null && low.contains("team access")) {
                    int t = p.getTeamAccountsLimit();
                    line = (t < 0 || t >= 999999)
                            ? "Multi-Member Team Access (Unlimited Seats)"
                            : ("Multi-Member Team Access (" + t + " Seats)");
                }
            }
            updated.add(line);
        }
        return String.join("|", updated);
    }

    private Map<String, Object> toPlanMap(SubscriptionPlan p) {
        String syncedFeaturesSummary = syncNumericLimitsIntoFeatures(p);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("dashboardRole", p.getDashboardRole().name());
        m.put("dashboardName", p.getDashboardRole().getDisplayName());
        m.put("tier", p.getTier());
        m.put("planName", p.getPlanName());
        m.put("monthlyPrice", p.getMonthlyPrice());
        m.put("quarterlyPrice", computeCyclePrice(p.getMonthlyPrice(), "QUARTERLY"));
        m.put("halfYearlyPrice", computeCyclePrice(p.getMonthlyPrice(), "HALF_YEARLY"));
        m.put("annualPrice", p.getAnnualPrice() != null ? p.getAnnualPrice() : computeCyclePrice(p.getMonthlyPrice(), "ANNUAL"));
        m.put("durationDays", p.getDurationDays());
        m.put("usageLimit", p.getUsageLimit());
        m.put("teamAccountsLimit", p.getTeamAccountsLimit());
        if (p.getDashboardRole() == UserRole.ACTOR || p.getDashboardRole() == UserRole.INFLUENCER) {
            m.put("projectApplicationsLimit", resolveActorLimit(p, "project"));
            m.put("promotionsLimit", resolveActorLimit(p, "promo"));
            m.put("wishlistLimit", resolveActorLimit(p, "wishlist"));
            m.put("aiPracticeLimit", resolveActorLimit(p, "practice"));
        } else {
            m.put("projectApplicationsLimit", p.getProjectApplicationsLimit());
            m.put("promotionsLimit", p.getPromotionsLimit());
            m.put("wishlistLimit", p.getWishlistLimit());
            m.put("aiPracticeLimit", p.getAiPracticeLimit());
        }
        m.put("features", syncedFeaturesSummary == null || syncedFeaturesSummary.isBlank() ? List.of() : Arrays.asList(syncedFeaturesSummary.split("\\|")));
        m.put("featuresSummary", syncedFeaturesSummary);
        m.put("active", p.isActive());
        m.put("visible", p.isVisible());
        m.put("renewalRule", p.getRenewalRule());
        m.put("taxPercent", p.getTaxPercent());
        return m;
    }

    private Map<String, Object> toSubscriptionMap(UserSubscription s) {
        Map<String, Object> m = new LinkedHashMap<>();
        SubscriptionPlan p = s.getPlan();
        m.put("id", s.getId());
        m.put("planId", p.getId());
        m.put("planName", p.getPlanName());
        m.put("tier", p.getTier());
        m.put("billingCycle", s.getBillingCycle());
        m.put("status", s.getStatus());
        m.put("startDate", s.getStartDate());
        m.put("endDate", s.getEndDate());
        m.put("amountPaid", s.getAmountPaid());
        m.put("taxAmount", s.getTaxAmount());
        m.put("totalPaid", s.getTotalPaid());
        m.put("paymentReference", s.getPaymentReference());
        m.put("invoiceNumber", s.getInvoiceNumber());
        m.put("usageLimit", p.getUsageLimit());
        m.put("teamAccountsLimit", p.getTeamAccountsLimit());
        if (p.getDashboardRole() == UserRole.ACTOR || p.getDashboardRole() == UserRole.INFLUENCER) {
            m.put("projectApplicationsLimit", resolveActorLimit(p, "project"));
            m.put("promotionsLimit", resolveActorLimit(p, "promo"));
            m.put("wishlistLimit", resolveActorLimit(p, "wishlist"));
            m.put("aiPracticeLimit", resolveActorLimit(p, "practice"));
        } else {
            m.put("projectApplicationsLimit", p.getProjectApplicationsLimit());
            m.put("promotionsLimit", p.getPromotionsLimit());
            m.put("wishlistLimit", p.getWishlistLimit());
            m.put("aiPracticeLimit", p.getAiPracticeLimit());
        }
        String syncedFeaturesSummary = syncNumericLimitsIntoFeatures(p);
        m.put("features", syncedFeaturesSummary == null || syncedFeaturesSummary.isBlank() ? List.of() : Arrays.asList(syncedFeaturesSummary.split("\\|")));
        return m;
    }
}
