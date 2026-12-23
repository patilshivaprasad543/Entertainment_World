package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.BrandOfferClaim;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BrandOfferClaimRepository extends JpaRepository<BrandOfferClaim, Long> {
    List<BrandOfferClaim> findByOfferIdOrderByCreatedAtDesc(Long offerId);
    List<BrandOfferClaim> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    List<BrandOfferClaim> findByUserIdOrderByCreatedAtDesc(Long userId);
    long countByOfferIdAndUserId(Long offerId, Long userId);
}
