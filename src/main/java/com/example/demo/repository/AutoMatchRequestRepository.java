package com.example.demo.repository;

import com.example.demo.model.AutoMatchRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AutoMatchRequestRepository extends JpaRepository<AutoMatchRequest, Long> {
    List<AutoMatchRequest> findByProfessionalUserIdOrderByIdDesc(Long professionalUserId);
    Optional<AutoMatchRequest> findByPromotionPostIdAndProfessionalUserId(Long promotionPostId, Long professionalUserId);
    List<AutoMatchRequest> findByPromotionPostId(Long promotionPostId);
    long countByPromotionPostId(Long promotionPostId);
}
