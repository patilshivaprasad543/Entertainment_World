package com.example.demo.repository;

import com.example.demo.model.VerificationDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VerificationDocumentRepository extends JpaRepository<VerificationDocument, Long> {
    List<VerificationDocument> findByProductionHouseIdOrderByIdAsc(Long productionHouseId);
    Optional<VerificationDocument> findByIdAndProductionHouseId(Long id, Long productionHouseId);
    Optional<VerificationDocument> findFirstByProductionHouseIdAndDocumentType(Long productionHouseId, String documentType);
}
