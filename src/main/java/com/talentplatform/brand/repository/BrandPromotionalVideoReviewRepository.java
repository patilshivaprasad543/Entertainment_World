package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.BrandPromotionalVideoReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BrandPromotionalVideoReviewRepository extends JpaRepository<BrandPromotionalVideoReview, Long> {
    List<BrandPromotionalVideoReview> findByVideoIdOrderByCreatedAtDescIdDesc(Long videoId);
    List<BrandPromotionalVideoReview> findByVideoIdInOrderByCreatedAtDescIdDesc(List<Long> videoIds);
}
