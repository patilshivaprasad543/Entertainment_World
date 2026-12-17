package com.example.demo.scheduler;

import com.example.demo.model.BrandPromotionalPost;
import com.example.demo.model.CastingPost;
import com.example.demo.model.EventPost;
import com.example.demo.repository.BrandPromotionalPostRepository;
import com.example.demo.repository.CastingPostRepository;
import com.example.demo.repository.EventPostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Automatically deletes promotional posts (Event, Casting, and Brand)
 * once their mentioned date has passed.
 */
@Component
public class PromotionalPostExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(PromotionalPostExpiryScheduler.class);

    private final EventPostRepository eventPostRepository;
    private final CastingPostRepository castingPostRepository;
    private final BrandPromotionalPostRepository brandPromotionalPostRepository;

    public PromotionalPostExpiryScheduler(
            EventPostRepository eventPostRepository,
            CastingPostRepository castingPostRepository,
            BrandPromotionalPostRepository brandPromotionalPostRepository
    ) {
        this.eventPostRepository = eventPostRepository;
        this.castingPostRepository = castingPostRepository;
        this.brandPromotionalPostRepository = brandPromotionalPostRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void purgeExpiredPostsOnStartup() {
        purgeExpiredPromotionalPosts();
    }

    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public int purgeExpiredPromotionalPosts() {
        LocalDate today = LocalDate.now();
        int deletedCount = 0;

        List<EventPost> expiredEventPosts = eventPostRepository.findByEventDateBefore(today);
        if (!expiredEventPosts.isEmpty()) {
            eventPostRepository.deleteAll(expiredEventPosts);
            deletedCount += expiredEventPosts.size();
        }

        List<CastingPost> expiredCastingPosts = castingPostRepository.findByPostDateBefore(today);
        if (!expiredCastingPosts.isEmpty()) {
            castingPostRepository.deleteAll(expiredCastingPosts);
            deletedCount += expiredCastingPosts.size();
        }

        List<BrandPromotionalPost> expiredBrandPosts = brandPromotionalPostRepository.findByOfferEndDateBefore(today);
        if (!expiredBrandPosts.isEmpty()) {
            brandPromotionalPostRepository.deleteAll(expiredBrandPosts);
            deletedCount += expiredBrandPosts.size();
        }

        if (deletedCount > 0) {
            log.info("PromotionalPostExpiryScheduler auto-deleted {} expired promotional post(s).", deletedCount);
        }
        return deletedCount;
    }
}
