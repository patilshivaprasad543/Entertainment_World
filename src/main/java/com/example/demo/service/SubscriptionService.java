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

    public List<Map<String, Object>> getPublicPlans(UserRole role) {
        List<SubscriptionPlan> plans = (role == null
                ? planRepository.findByOrderByDashboardRoleAscMonthlyPriceAsc().stream()
                    .filter(p -> p.isActive() && p.isVisible()).toList()
                : planRepository.findByDashboardRoleAndActiveTrueAndVisibleTrueOrderByMonthlyPriceAsc(role));
        return plans.stream().map(this::toPlanMap).toList();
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

        notificationRepository.save(new VendorNotification(
                user,
                "Subscription Activated (" + plan.getPlanName() + ")",
                "Your " + plan.getPlanName() + " (" + cycle + ") is active until " + saved.getEndDate()
                        + ". Invoice: " + saved.getInvoiceNumber(),
                "SUBSCRIPTION_ACTIVATED",
                saved.getId()
        ));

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
        if (body.get("monthlyPrice") != null) plan.setMonthlyPrice(new BigDecimal(String.valueOf(body.get("monthlyPrice"))));
        if (body.get("annualPrice") != null) {
            plan.setAnnualPrice(new BigDecimal(String.valueOf(body.get("annualPrice"))));
        } else if (plan.getMonthlyPrice() != null && plan.getAnnualPrice() == null) {
            plan.setAnnualPrice(plan.getMonthlyPrice().multiply(BigDecimal.valueOf(12)).multiply(new BigDecimal("0.80")));
        }
        if (body.get("durationDays") != null) plan.setDurationDays(Integer.parseInt(String.valueOf(body.get("durationDays"))));
        if (body.get("usageLimit") != null) plan.setUsageLimit(Integer.parseInt(String.valueOf(body.get("usageLimit"))));
        if (body.get("teamAccountsLimit") != null) plan.setTeamAccountsLimit(Integer.parseInt(String.valueOf(body.get("teamAccountsLimit"))));
        if (body.get("featuresSummary") != null) plan.setFeaturesSummary(String.valueOf(body.get("featuresSummary")));
        if (body.get("renewalRule") != null) plan.setRenewalRule(String.valueOf(body.get("renewalRule")));
        if (body.get("visible") != null) plan.setVisible(Boolean.parseBoolean(String.valueOf(body.get("visible"))));
        if (body.get("active") != null) plan.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));

        return toPlanMap(planRepository.save(plan));
    }

    @Transactional
    public Map<String, Object> adminTogglePlan(Long id) {
        SubscriptionPlan plan = planRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plan not found."));
        plan.setActive(!plan.isActive());
        return toPlanMap(planRepository.save(plan));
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

    public int maxEventPassesForUser(UserAccount user) {
        if (user == null) return 5;
        UserSubscription active = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE")
                .orElse(null);
        if (active == null || (active.getEndDate() != null && active.getEndDate().isBefore(LocalDate.now()))) {
            return 5;
        }
        String tier = active.getPlan() != null && active.getPlan().getTier() != null
                ? active.getPlan().getTier().trim().toUpperCase(Locale.ROOT)
                : "STANDARD";
        return switch (tier) {
            case "PRO", "VIP_PRO" -> 15;
            case "PREMIUM" -> 10;
            default -> 5;
        };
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

    private Map<String, Object> toPlanMap(SubscriptionPlan p) {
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
        m.put("features", p.getFeaturesSummary() == null ? List.of() : Arrays.asList(p.getFeaturesSummary().split("\\|")));
        m.put("featuresSummary", p.getFeaturesSummary());
        m.put("active", p.isActive());
        m.put("visible", p.isVisible());
        m.put("renewalRule", p.getRenewalRule());
        m.put("taxPercent", p.getTaxPercent());
        return m;
    }

    private Map<String, Object> toSubscriptionMap(UserSubscription s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("planId", s.getPlan().getId());
        m.put("planName", s.getPlan().getPlanName());
        m.put("tier", s.getPlan().getTier());
        m.put("billingCycle", s.getBillingCycle());
        m.put("status", s.getStatus());
        m.put("startDate", s.getStartDate());
        m.put("endDate", s.getEndDate());
        m.put("amountPaid", s.getAmountPaid());
        m.put("taxAmount", s.getTaxAmount());
        m.put("totalPaid", s.getTotalPaid());
        m.put("paymentReference", s.getPaymentReference());
        m.put("invoiceNumber", s.getInvoiceNumber());
        m.put("usageLimit", s.getPlan().getUsageLimit());
        m.put("teamAccountsLimit", s.getPlan().getTeamAccountsLimit());
        m.put("features", s.getPlan().getFeaturesSummary() == null ? List.of() : Arrays.asList(s.getPlan().getFeaturesSummary().split("\\|")));
        return m;
    }
}
