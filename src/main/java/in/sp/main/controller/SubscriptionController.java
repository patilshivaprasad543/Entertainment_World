package in.sp.main.controller;

import com.example.demo.model.RazorpayPaymentTransaction;
import com.example.demo.repository.RazorpayPaymentTransactionRepository;
import com.example.demo.service.CastingLiveStatsService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.SubscriptionPass;
import in.sp.main.entity.SubscriptionPayment;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.SubscriptionPassRepository;
import in.sp.main.repository.SubscriptionPaymentRepository;
import in.sp.main.service.NotificationService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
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

    @GetMapping("/passes")
    public ResponseEntity<?> getPassesForCompany(HttpSession session) {
        CastingCompany company = authHelper.requireApprovedActiveCompany(session);
        return ResponseEntity.ok(Map.of(
                "company", authHelper.toSafeCompanyMap(company),
                "passes", passRepo.findAllByOrderByDisplayOrderAsc(),
                "payments", paymentRepo.findByCompanyIdOrderByPaidAtDesc(company.getId()),
                "liveStats", castingLiveStatsService.getCastingLiveStats()
        ));
    }

    @PostMapping("/checkout")
    public ResponseEntity<?> checkout(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requireApprovedActiveCompany(session);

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

        return Map.of(
                "message", "Pass activated! Redirecting to your Entertainment World Recruiter Dashboard.",
                "payment", payment,
                "company", authHelper.toSafeCompanyMap(saved),
                "redirectTarget", "/dashboard.html"
        );
    }
}
