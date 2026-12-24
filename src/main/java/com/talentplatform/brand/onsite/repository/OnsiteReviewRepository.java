package com.talentplatform.brand.onsite.repository;

import com.talentplatform.brand.onsite.model.OnsiteReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OnsiteReviewRepository extends JpaRepository<OnsiteReview, Long> {
    List<OnsiteReview> findByProjectIdOrderByCreatedAtDesc(Long projectId);
}
