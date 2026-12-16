package com.example.demo.unit;

import com.example.demo.model.RazorpayPaymentTransaction;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.PlatformCommissionRepository;
import com.example.demo.repository.RazorpayPaymentTransactionRepository;
import com.example.demo.repository.SubscriptionPlanRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.SubscriptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceUnitTest {

    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private UserSubscriptionRepository subscriptionRepository;
    @Mock private PlatformCommissionRepository commissionRepository;
    @Mock private VendorNotificationRepository notificationRepository;
    @Mock private RazorpayPaymentTransactionRepository razorpayTransactionRepository;

    @InjectMocks
    private SubscriptionService subscriptionService;

    private UserAccount user;
    private SubscriptionPlan standardPlan;
    private SubscriptionPlan proPlan;

    @BeforeEach
    void setUp() {
        user = new UserAccount("Aarav User", "aarav@example.com", "Secret123!", UserRole.USER);
        ReflectionTestUtils.setField(user, "id", 10L);

        standardPlan = new SubscriptionPlan();
        ReflectionTestUtils.setField(standardPlan, "id", 2L);
        standardPlan.setDashboardRole(UserRole.USER);
        standardPlan.setTier("STANDARD");
        standardPlan.setPlanName("Audience Standard");
        standardPlan.setMonthlyPrice(new BigDecimal("100.00"));
        standardPlan.setAnnualPrice(new BigDecimal("960.00"));
        standardPlan.setDurationDays(30);
        standardPlan.setUsageLimit(10);
        standardPlan.setTaxPercent(new BigDecimal("18.00"));
        standardPlan.setActive(true);

        proPlan = new SubscriptionPlan();
        ReflectionTestUtils.setField(proPlan, "id", 4L);
        proPlan.setDashboardRole(UserRole.USER);
        proPlan.setTier("VIP_PRO");
        proPlan.setPlanName("Audience VIP Pro");
        proPlan.setMonthlyPrice(new BigDecimal("500.00"));
        proPlan.setAnnualPrice(new BigDecimal("4800.00"));
        proPlan.setDurationDays(30);
        proPlan.setUsageLimit(-1);
        proPlan.setTaxPercent(new BigDecimal("18.00"));
        proPlan.setActive(true);
    }

    @Test
    void computesDiscountedBillingCyclePricesAndDurations() {
        assertEquals(new BigDecimal("100.00"), SubscriptionService.computeCyclePrice(new BigDecimal("100.00"), "MONTHLY"));
        assertEquals(new BigDecimal("285.00"), SubscriptionService.computeCyclePrice(new BigDecimal("100.00"), "QUARTERLY"));
        assertEquals(new BigDecimal("540.00"), SubscriptionService.computeCyclePrice(new BigDecimal("100.00"), "HALF_YEARLY"));
        assertEquals(new BigDecimal("960.00"), SubscriptionService.computeCyclePrice(new BigDecimal("100.00"), "YEARLY"));

        assertEquals(30, SubscriptionService.cycleDurationDays("MONTHLY", 30));
        assertEquals(90, SubscriptionService.cycleDurationDays("QUARTERLY", 30));
        assertEquals(180, SubscriptionService.cycleDurationDays("HALF_YEARLY", 30));
        assertEquals(365, SubscriptionService.cycleDurationDays("ANNUAL", 30));
    }

    @Test
    void rejectsPaidSubscribeWithoutVerifiedPayment() {
        when(planRepository.findById(2L)).thenReturn(Optional.of(standardPlan));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> subscriptionService.subscribe(user, 2L, "MONTHLY", ""));

        assertEquals(HttpStatus.PAYMENT_REQUIRED, ex.getStatusCode());
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void rejectsSubscribeForMismatchedRole() {
        standardPlan.setDashboardRole(UserRole.ACTOR);
        when(planRepository.findById(2L)).thenReturn(Optional.of(standardPlan));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> subscriptionService.subscribe(user, 2L, "MONTHLY", "pay_123"));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void preventsDowngradingBeforeActiveHigherPlanExpires() {
        UserSubscription activePro = new UserSubscription();
        ReflectionTestUtils.setField(activePro, "id", 88L);
        activePro.setUser(user);
        activePro.setPlan(proPlan);
        activePro.setStatus("ACTIVE");
        activePro.setEndDate(LocalDate.now().plusDays(15));

        when(planRepository.findById(2L)).thenReturn(Optional.of(standardPlan));
        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE"))
                .thenReturn(Optional.of(activePro));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> subscriptionService.subscribe(user, 2L, "MONTHLY", "pay_123"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(razorpayTransactionRepository, never()).findByRazorpayPaymentId(any());
    }

    @Test
    void activatesSubscriptionCancelsPreviousAndSendsNotification() {
        UserSubscription prior = new UserSubscription();
        ReflectionTestUtils.setField(prior, "id", 11L);
        prior.setUser(user);
        prior.setPlan(standardPlan);
        prior.setStatus("ACTIVE");
        prior.setEndDate(LocalDate.now().plusDays(5));

        RazorpayPaymentTransaction tx = new RazorpayPaymentTransaction();
        tx.setStatus("PAID");
        tx.setPayerUserId(10L);
        tx.setAmountInr(new BigDecimal("590.00"));
        tx.setRazorpayPaymentId("pay_vip_001");

        when(planRepository.findById(4L)).thenReturn(Optional.of(proPlan));
        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE"))
                .thenReturn(Optional.of(prior));
        when(razorpayTransactionRepository.findByRazorpayPaymentId("pay_vip_001"))
                .thenReturn(Optional.of(tx));
        when(subscriptionRepository.save(any(UserSubscription.class))).thenAnswer(inv -> {
            UserSubscription arg = inv.getArgument(0);
            if (arg.getId() == null) ReflectionTestUtils.setField(arg, "id", 99L);
            return arg;
        });

        Map<String, Object> result = subscriptionService.subscribe(user, 4L, "MONTHLY", "pay_vip_001");

        assertEquals("VIP_PRO", result.get("tier"));
        assertEquals("ACTIVE", result.get("status"));
        assertEquals(-1, result.get("usageLimit"));
        assertEquals("CANCELLED", prior.getStatus());

        ArgumentCaptor<VendorNotification> notifCaptor = ArgumentCaptor.forClass(VendorNotification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        assertEquals("SUBSCRIPTION_ACTIVATED", notifCaptor.getValue().getType());
    }

    @Test
    void enforcesMaxEventPassesByTierAndPriorityWindow() {
        SubscriptionPlan freePlan = new SubscriptionPlan();
        freePlan.setDashboardRole(UserRole.USER);
        freePlan.setTier("FREE");

        SubscriptionPlan premiumPlan = new SubscriptionPlan();
        premiumPlan.setDashboardRole(UserRole.USER);
        premiumPlan.setTier("PREMIUM");

        SubscriptionPlan vipSeededPlan = new SubscriptionPlan();
        vipSeededPlan.setDashboardRole(UserRole.USER);
        vipSeededPlan.setTier("VIP");

        UserSubscription sub = new UserSubscription();
        sub.setStatus("ACTIVE");
        sub.setEndDate(LocalDate.now().plusDays(10));
        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, "ACTIVE"))
                .thenReturn(Optional.of(sub));

        sub.setPlan(freePlan);
        assertEquals(0, subscriptionService.maxEventPassesForUser(user));
        assertEquals("LOCKED", subscriptionService.resolveEventBookingPriority(user));

        sub.setPlan(standardPlan);
        assertEquals(5, subscriptionService.maxEventPassesForUser(user));
        assertEquals("STANDARD", subscriptionService.resolveEventBookingPriority(user));

        sub.setPlan(premiumPlan);
        assertEquals(10, subscriptionService.maxEventPassesForUser(user));
        assertEquals("EARLY_ACCESS", subscriptionService.resolveEventBookingPriority(user));

        sub.setPlan(vipSeededPlan);
        assertEquals(15, subscriptionService.maxEventPassesForUser(user));
        assertEquals("VIP_PRIORITY", subscriptionService.resolveEventBookingPriority(user));

        sub.setPlan(proPlan); // VIP_PRO alias
        assertEquals(15, subscriptionService.maxEventPassesForUser(user));
        assertEquals("VIP_PRIORITY", subscriptionService.resolveEventBookingPriority(user));

        com.example.demo.model.Event ev = new com.example.demo.model.Event();
        ev.setStatus("PUBLISHED");
        ev.setPassesPublished(true);
        ev.setPassTotalQuantity(10); // 20% = 2 VIP/Premium reserved passes

        // 8 already sold -> 2 remaining (both inside VIP/Premium reserve)
        sub.setPlan(standardPlan);
        ResponseStatusException stdBlocked = assertThrows(ResponseStatusException.class,
                () -> subscriptionService.validateEventPassQuotaAndPriority(user, ev, 1, 0L, 8L));
        assertEquals(HttpStatus.FORBIDDEN, stdBlocked.getStatusCode());

        sub.setPlan(premiumPlan);
        assertEquals("EARLY_ACCESS", subscriptionService.validateEventPassQuotaAndPriority(user, ev, 1, 0L, 8L));

        sub.setPlan(vipSeededPlan);
        assertEquals("VIP_PRIORITY", subscriptionService.validateEventPassQuotaAndPriority(user, ev, 2, 0L, 8L));
    }
}
