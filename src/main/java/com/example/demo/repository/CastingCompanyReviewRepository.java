package com.example.demo.repository;

import com.example.demo.model.CastingCompanyReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CastingCompanyReviewRepository extends JpaRepository<CastingCompanyReview, Long> {
    List<CastingCompanyReview> findByCastingCompanyIdOrderByIdDesc(Long castingCompanyId);
    List<CastingCompanyReview> findByPublishedTrueOrderByFeaturedDescIdDesc();
    Optional<CastingCompanyReview> findByIdAndCastingCompanyId(Long id, Long castingCompanyId);
}
