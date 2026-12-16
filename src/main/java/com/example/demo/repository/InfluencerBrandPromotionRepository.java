package com.example.demo.repository;

import com.example.demo.model.InfluencerBrandPromotion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InfluencerBrandPromotionRepository extends JpaRepository<InfluencerBrandPromotion, Long> {
    List<InfluencerBrandPromotion> findByInfluencerIdOrderByUpdatedAtDesc(Long influencerId);
    Optional<InfluencerBrandPromotion> findByIdAndInfluencerId(Long id, Long influencerId);
}
