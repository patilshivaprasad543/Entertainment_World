package com.example.demo.repository;

import com.example.demo.model.FaceRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FaceRequestRepository extends JpaRepository<FaceRequest, Long> {
    List<FaceRequest> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
    List<FaceRequest> findByCastingCompanyIdOrderByCreatedAtDescIdDesc(Long castingCompanyId);
    Optional<FaceRequest> findByIdAndProductionHouseId(Long id, Long productionHouseId);
    Optional<FaceRequest> findByIdAndCastingCompanyId(Long id, Long castingCompanyId);
    long countByCastingCompanyIdAndStatusIgnoreCase(Long castingCompanyId, String status);
    long countByProductionHouseIdAndStatusIn(Long productionHouseId, List<String> statuses);
}
