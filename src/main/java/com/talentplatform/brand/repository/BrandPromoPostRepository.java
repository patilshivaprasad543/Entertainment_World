package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.BrandPromoPost;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BrandPromoPostRepository extends JpaRepository<BrandPromoPost, Long> {
    List<BrandPromoPost> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    List<BrandPromoPost> findByStatusOrderByCreatedAtDesc(String status);
}
