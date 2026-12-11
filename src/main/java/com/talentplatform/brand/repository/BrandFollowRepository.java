package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.BrandFollow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BrandFollowRepository extends JpaRepository<BrandFollow, Long> {
    Optional<BrandFollow> findByBrandEmailIgnoreCaseAndFollowerEmailIgnoreCase(String brandEmail, String followerEmail);
    List<BrandFollow> findByFollowerEmailIgnoreCaseOrderByFollowedAtDesc(String followerEmail);
    List<BrandFollow> findByBrandEmailIgnoreCaseOrderByFollowedAtDesc(String brandEmail);
    long countByBrandEmailIgnoreCase(String brandEmail);
}
