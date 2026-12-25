package com.example.demo.repository;

import com.example.demo.model.PromotionApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PromotionApplicationRepository extends JpaRepository<PromotionApplication, Long> {
    List<PromotionApplication> findByProductionHouseIdOrderByIdDesc(Long productionHouseId);
    List<PromotionApplication> findByProductionHouseIdAndStatusOrderByIdDesc(Long productionHouseId, String status);
    List<PromotionApplication> findByProfessionalUserIdOrderByIdDesc(Long professionalUserId);
    List<PromotionApplication> findByProfessionalUserIdAndStatusOrderByIdDesc(Long professionalUserId, String status);
    List<PromotionApplication> findByPromotionPostIdOrderByIdDesc(Long promotionPostId);
    Optional<PromotionApplication> findByPromotionPostIdAndProfessionalUserId(Long promotionPostId, Long professionalUserId);
    long countByPromotionPostId(Long promotionPostId);
}
