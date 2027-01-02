package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.BrandPromoPostRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BrandPromoPostRequestRepository extends JpaRepository<BrandPromoPostRequest, Long> {
    List<BrandPromoPostRequest> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    List<BrandPromoPostRequest> findByBrandUserIdOrderByCreatedAtDesc(Long brandUserId);
    List<BrandPromoPostRequest> findByProfessionalUserIdOrderByCreatedAtDesc(Long professionalUserId);
    Optional<BrandPromoPostRequest> findFirstByPostSourceAndPromoPostIdAndProfessionalUserIdOrderByIdDesc(
            String postSource, Long promoPostId, Long professionalUserId
    );
    List<BrandPromoPostRequest> findByPostSourceAndPromoPostIdOrderByCreatedAtDesc(String postSource, Long promoPostId);
    long countByBrandIdAndStatus(Long brandId, String status);
}
