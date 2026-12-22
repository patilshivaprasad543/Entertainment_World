package com.example.demo.repository;

import com.example.demo.model.ProductionProject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductionProjectRepository extends JpaRepository<ProductionProject, Long> {
    List<ProductionProject> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
    Optional<ProductionProject> findByIdAndProductionHouseId(Long id, Long productionHouseId);
    List<ProductionProject> findByFundraisingApprovalStatusIgnoreCaseAndOpenForInvestmentTrueOrderByUpdatedAtDescIdDesc(String status);
}
