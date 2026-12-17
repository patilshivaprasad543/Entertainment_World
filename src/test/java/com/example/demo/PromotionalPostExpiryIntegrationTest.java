package com.example.demo;

import com.example.demo.model.BrandPromotionalPost;
import com.example.demo.model.CastingPost;
import com.example.demo.model.EventPost;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.BrandPromotionalPostRepository;
import com.example.demo.repository.CastingPostRepository;
import com.example.demo.repository.EventPostRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.scheduler.PromotionalPostExpiryScheduler;
import com.example.demo.service.CastingPostService;
import com.example.demo.service.EventManagementService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class PromotionalPostExpiryIntegrationTest {

    @Autowired private EventPostRepository eventPostRepository;
    @Autowired private CastingPostRepository castingPostRepository;
    @Autowired private BrandPromotionalPostRepository brandPromoPostRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private PasswordService passwordService;
    @Autowired private EventManagementService eventManagementService;
    @Autowired private CastingPostService castingPostService;
    @Autowired private PromotionalPostExpiryScheduler expiryScheduler;

    private UserAccount createUser(String name, String email, UserRole role) {
        UserAccount u = new UserAccount(name, email, passwordService.hash("Secret123!"), role);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        return userAccountRepository.save(u);
    }

    private CastingCompany createStudio(String suffix) {
        CastingCompany c = new CastingCompany();
        c.setRepresentativeName("Rep " + suffix);
        c.setCompanyName("Studio " + suffix);
        c.setCompanyLogoPath("/uploads/logos/test.png");
        c.setCompanyEmail("studio-" + suffix + "@example.org");
        c.setContactNumber("+91 9800000001");
        c.setPasswordHash(passwordService.hash("Secret123!"));
        c.setCompanyAddress("Mumbai");
        c.setCity("Mumbai");
        c.setState("Maharashtra");
        c.setCountry("India");
        c.setCompanyDescription("Promo expiry test studio");
        c.setAccountStatus("Approved");
        c.setSubscriptionActive(true);
        c.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        return castingCompanyRepository.save(c);
    }

    @Test
    void expiredEventPostsAreAutomaticallyDeletedOnRead() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        UserAccount organizer = createUser("Org " + suffix, "org-" + suffix + "@example.org", UserRole.EVENT_MANAGEMENT);
        UserAccount viewer = createUser("Actor " + suffix, "actor-" + suffix + "@example.org", UserRole.ACTOR);

        EventPost expired = new EventPost();
        expired.setOrganizer(organizer);
        expired.setTitle("Expired Event Promo");
        expired.setDescription("Past date promo");
        expired.setEventDate(LocalDate.now().minusDays(1));
        expired.setBroadcasted(true);
        expired.setTargetDashboards("ALL");
        expired.setCreatedAt(LocalDateTime.now().minusDays(3));
        expired = eventPostRepository.save(expired);

        EventPost today = new EventPost();
        today.setOrganizer(organizer);
        today.setTitle("Today Event Promo");
        today.setDescription("Valid today");
        today.setEventDate(LocalDate.now());
        today.setBroadcasted(true);
        today.setTargetDashboards("ALL");
        today.setCreatedAt(LocalDateTime.now());
        today = eventPostRepository.save(today);

        EventPost upcoming = new EventPost();
        upcoming.setOrganizer(organizer);
        upcoming.setTitle("Upcoming Event Promo");
        upcoming.setDescription("Future promo");
        upcoming.setEventDate(LocalDate.now().plusDays(4));
        upcoming.setBroadcasted(true);
        upcoming.setTargetDashboards("ALL");
        upcoming.setCreatedAt(LocalDateTime.now());
        upcoming = eventPostRepository.save(upcoming);

        List<Map<String, Object>> feed = eventManagementService.listPromotionalPostsForDashboard(viewer, "ACTOR");

        Long expiredId = expired.getId();
        Long todayId = today.getId();
        Long upcomingId = upcoming.getId();

        assertFalse(eventPostRepository.existsById(expiredId));
        assertTrue(eventPostRepository.existsById(todayId));
        assertTrue(eventPostRepository.existsById(upcomingId));
        assertTrue(feed.stream().noneMatch(m -> expiredId.equals(m.get("id"))));
        assertTrue(feed.stream().anyMatch(m -> todayId.equals(m.get("id"))));
        assertTrue(feed.stream().anyMatch(m -> upcomingId.equals(m.get("id"))));
    }

    @Test
    void expiredCastingPostsAreAutomaticallyDeletedOnRead() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        CastingCompany studio = createStudio(suffix);
        UserAccount viewer = createUser("User " + suffix, "user-" + suffix + "@example.org", UserRole.USER);

        CastingPost expired = new CastingPost();
        expired.setCastingCompanyId(studio.getId());
        expired.setTitle("Expired Casting Promo");
        expired.setDescription("Audition date passed");
        expired.setPostDate(LocalDate.now().minusDays(2));
        expired.setBroadcasted(true);
        expired.setTargetDashboards("ALL");
        expired.setCreatedAt(LocalDateTime.now().minusDays(4));
        expired = castingPostRepository.save(expired);

        CastingPost future = new CastingPost();
        future.setCastingCompanyId(studio.getId());
        future.setTitle("Active Casting Promo");
        future.setDescription("Upcoming audition");
        future.setPostDate(LocalDate.now().plusDays(5));
        future.setBroadcasted(true);
        future.setTargetDashboards("ALL");
        future.setCreatedAt(LocalDateTime.now());
        future = castingPostRepository.save(future);

        List<Map<String, Object>> feed = castingPostService.listPromotionalPostsForDashboard(viewer, "USER");

        Long expiredId = expired.getId();
        Long futureId = future.getId();

        assertFalse(castingPostRepository.existsById(expiredId));
        assertTrue(castingPostRepository.existsById(futureId));
        assertTrue(feed.stream().noneMatch(m -> expiredId.equals(m.get("id"))));
        assertTrue(feed.stream().anyMatch(m -> futureId.equals(m.get("id"))));
    }

    @Test
    void schedulerDeletesAllExpiredPromotionalPostsAndKeepsActiveOnes() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        UserAccount organizer = createUser("Sched Org " + suffix, "sorg-" + suffix + "@example.org", UserRole.EVENT_MANAGEMENT);
        UserAccount brand = createUser("Sched Brand " + suffix, "sbrand-" + suffix + "@example.org", UserRole.BRAND);
        CastingCompany studio = createStudio("sched-" + suffix);

        EventPost expiredEvent = new EventPost();
        expiredEvent.setOrganizer(organizer);
        expiredEvent.setTitle("Old Event");
        expiredEvent.setDescription("Old");
        expiredEvent.setEventDate(LocalDate.now().minusDays(1));
        expiredEvent = eventPostRepository.save(expiredEvent);

        CastingPost expiredCasting = new CastingPost();
        expiredCasting.setCastingCompanyId(studio.getId());
        expiredCasting.setTitle("Old Casting");
        expiredCasting.setDescription("Old");
        expiredCasting.setPostDate(LocalDate.now().minusDays(1));
        expiredCasting = castingPostRepository.save(expiredCasting);

        BrandPromotionalPost expiredBrand = new BrandPromotionalPost();
        expiredBrand.setBrand(brand);
        expiredBrand.setTitle("Old Brand Promo");
        expiredBrand.setVideoUrl("https://example.org/promo.mp4");
        expiredBrand.setOfferEndDate(LocalDate.now().minusDays(1));
        expiredBrand = brandPromoPostRepository.save(expiredBrand);

        BrandPromotionalPost activeBrand = new BrandPromotionalPost();
        activeBrand.setBrand(brand);
        activeBrand.setTitle("Active Brand Promo");
        activeBrand.setVideoUrl("https://example.org/active.mp4");
        activeBrand.setOfferEndDate(LocalDate.now().plusDays(1));
        activeBrand = brandPromoPostRepository.save(activeBrand);

        int deleted = expiryScheduler.purgeExpiredPromotionalPosts();

        assertTrue(deleted >= 3);
        assertFalse(eventPostRepository.existsById(expiredEvent.getId()));
        assertFalse(castingPostRepository.existsById(expiredCasting.getId()));
        assertFalse(brandPromoPostRepository.existsById(expiredBrand.getId()));
        assertTrue(brandPromoPostRepository.existsById(activeBrand.getId()));
    }
}
