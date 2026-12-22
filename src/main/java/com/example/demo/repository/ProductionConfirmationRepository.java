package com.example.demo.repository;

import com.example.demo.model.ProductionConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductionConfirmationRepository extends JpaRepository<ProductionConfirmation, Long> {
    List<ProductionConfirmation> findByFaceRequestIdOrderByIdDesc(Long faceRequestId);
    Optional<ProductionConfirmation> findFirstByFaceRequestIdAndShortlistedProfileId(Long faceRequestId, Long shortlistedProfileId);
    Optional<ProductionConfirmation> findByIdAndFaceRequestId(Long id, Long faceRequestId);
}
