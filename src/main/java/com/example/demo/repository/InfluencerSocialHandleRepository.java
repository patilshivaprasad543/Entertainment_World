package com.example.demo.repository;

import com.example.demo.model.InfluencerSocialHandle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InfluencerSocialHandleRepository extends JpaRepository<InfluencerSocialHandle, Long> {
    List<InfluencerSocialHandle> findByInfluencerIdOrderByCreatedAtDesc(Long influencerId);
    Optional<InfluencerSocialHandle> findByIdAndInfluencerId(Long id, Long influencerId);
}
