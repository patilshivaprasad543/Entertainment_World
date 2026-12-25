package com.example.demo.repository;

import com.example.demo.model.PromotionAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PromotionAgreementRepository extends JpaRepository<PromotionAgreement, Long> {
    Optional<PromotionAgreement> findByApplicationId(Long applicationId);
}
