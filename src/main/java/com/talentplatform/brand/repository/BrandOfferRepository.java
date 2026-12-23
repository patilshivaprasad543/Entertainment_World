package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.BrandOffer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BrandOfferRepository extends JpaRepository<BrandOffer, Long> {
    List<BrandOffer> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    List<BrandOffer> findByStatusOrderByCreatedAtDesc(String status);
}
