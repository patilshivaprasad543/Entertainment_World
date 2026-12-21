package com.example.demo.unit;

import com.example.demo.controller.UserAudienceController;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserMovieDownloadRecord;
import com.example.demo.model.UserRole;
import com.example.demo.model.UserSubscription;
import com.example.demo.repository.*;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SubscriptionService;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.CastingMediaJsonHelper;
import jakarta.servlet.http.HttpServletRequest;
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

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserMovieDownloadQuotaControllerUnitTest {

    @Mock private SessionAuthService sessionAuthService;
    @Mock private SubscriptionService subscriptionService;
    @Mock private UserAccountRepository userAccountRepo;
    @Mock private CastingCompanyRepository companyRepo;
    @Mock private CastingProjectRepository projectRepo;
    @Mock private CastingMediaJsonHelper mediaJsonHelper;
    @Mock private BrandCampaignRepository brandCampaignRepo;
    @Mock private EventRepository eventRepo;
    @Mock private ArtistProfileRepository artistRepo;
    @Mock private OrganizerProfileRepository organizerProfileRepo;
    @Mock private SavedWishlistItemRepository wishlistRepo;
    @Mock private UserAudienceBookingRepository bookingRepo;
    @Mock private VendorNotificationRepository notificationRepo;
    @Mock private RazorpayPaymentTransactionRepository razorpayTxRepo;
    @Mock private MovieReelReviewRepository movieReelReviewRepo;
    @Mock private UserFollowRepository followRepo;
    @Mock private UserLikeRepository likeRepo;
    @Mock private ProfessionalVideoRepository videoRepo;
    @Mock private MediaPromoViewRepository mediaPromoViewRepo;
    @Mock private BrandPromotionalPostRepository brandPromoPostRepo;
    @Mock private UserMovieDownloadRecordRepository movieDownloadRepo;
    @Mock private HttpServletRequest request;

    @InjectMocks
    private UserAudienceController controller;

    private UserAccount user;
    private SubscriptionPlan standardPlan;
    private UserSubscription activeSub;

    @BeforeEach
    void setUp() {
        user = new UserAccount("Audience Tester", "aud@example.com", "Secret123!", UserRole.USER);
        ReflectionTestUtils.setField(user, "id", 55L);

        standardPlan = new SubscriptionPlan();
        standardPlan.setDashboardRole(UserRole.USER);
        standardPlan.setTier("STANDARD");
        standardPlan.setUsageLimit(10);

        activeSub = new UserSubscription();
        ReflectionTestUtils.setField(activeSub, "id", 701L);
        activeSub.setUser(user);
        activeSub.setPlan(standardPlan);

        when(sessionAuthService.requireUser(request, UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER)).thenReturn(user);
    }

    @Test
    void rejectsDownloadOnFreePlan() {
        standardPlan.setTier("FREE");
        standardPlan.setUsageLimit(0);
        when(subscriptionService.ensureActiveOrDefaultFree(user)).thenReturn(activeSub);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.recordMovieDownload(Map.of("movieId", 12L, "title", "Sample Film"), request));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(movieDownloadRepo, never()).save(any());
    }

    @Test
    void recordsDownloadAndBlocksWhenLimitReached() {
        when(subscriptionService.ensureActiveOrDefaultFree(user)).thenReturn(activeSub);
        when(movieDownloadRepo.countByUserAccountAndSubscriptionId(user, 701L)).thenReturn(0L, 10L);

        Map<String, Object> first = controller.recordMovieDownload(
                Map.of("movieId", 12L, "title", "Feature Film"), request);

        assertEquals(true, first.get("recorded"));
        assertEquals(1L, first.get("downloadsUsed"));
        assertEquals(9L, first.get("remaining"));

        ArgumentCaptor<UserMovieDownloadRecord> recCaptor = ArgumentCaptor.forClass(UserMovieDownloadRecord.class);
        verify(movieDownloadRepo).save(recCaptor.capture());
        assertFalse(recCaptor.getValue().isRemovedFromOffline());
        assertEquals(701L, recCaptor.getValue().getSubscriptionId());

        ResponseStatusException overLimit = assertThrows(ResponseStatusException.class,
                () -> controller.recordMovieDownload(Map.of("movieId", 99L, "title", "Extra Film"), request));
        assertEquals(HttpStatus.FORBIDDEN, overLimit.getStatusCode());
    }

    @Test
    void marksDownloadRemovedWithoutReducingQuotaCount() {
        UserMovieDownloadRecord existing = new UserMovieDownloadRecord();
        existing.setUserAccount(user);
        existing.setSubscriptionId(701L);
        existing.setMovieId(12L);
        existing.setRemovedFromOffline(false);
        existing.setDownloadedAt(LocalDateTime.now());

        when(subscriptionService.ensureActiveOrDefaultFree(user)).thenReturn(activeSub);
        when(movieDownloadRepo.findFirstByUserAccountAndSubscriptionIdAndMovieIdAndRemovedFromOfflineFalseOrderByIdDesc(
                user, 701L, 12L)).thenReturn(Optional.of(existing));
        when(movieDownloadRepo.countByUserAccountAndSubscriptionId(user, 701L)).thenReturn(1L);

        Map<String, Object> res = controller.markDownloadRemoved(12L, request);

        assertTrue(existing.isRemovedFromOffline());
        assertNotNull(existing.getRemovedAt());
        assertEquals(1L, res.get("downloadsUsed"));
        verify(movieDownloadRepo, never()).delete(any());
        verify(movieDownloadRepo).save(existing);
    }

    @Test
    void overviewIncludesPersistedDownloadQuotaUsage() {
        when(subscriptionService.ensureActiveOrDefaultFree(user)).thenReturn(activeSub);
        when(subscriptionService.maxEventPassesForUser(user)).thenReturn(5);
        when(movieDownloadRepo.countByUserAccountAndSubscriptionId(user, 701L)).thenReturn(4L);

        Map<String, Object> overview = controller.overview(request);

        assertEquals(4L, overview.get("downloadsUsed"));
        assertEquals(10, overview.get("downloadLimit"));
    }
}
