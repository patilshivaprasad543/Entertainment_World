package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BphReviewRepository extends JpaRepository<BphReview, Long> {
    List<BphReview> findByRequestIdOrderByCreatedAtDesc(Long requestId);
    Optional<BphReview> findByRequestIdAndReviewerRole(Long requestId, String reviewerRole);
}
