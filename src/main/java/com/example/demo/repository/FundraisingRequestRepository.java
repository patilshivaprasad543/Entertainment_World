package com.example.demo.repository;

import com.example.demo.model.FundraisingRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FundraisingRequestRepository extends JpaRepository<FundraisingRequest, Long> {
    List<FundraisingRequest> findByCompanyIdOrderBySubmittedAtDescIdDesc(Long companyId);
    List<FundraisingRequest> findByProjectIdOrderBySubmittedAtDescIdDesc(Long projectId);
    List<FundraisingRequest> findByStatusIgnoreCaseOrderBySubmittedAtDescIdDesc(String status);
    List<FundraisingRequest> findAllByOrderBySubmittedAtDescIdDesc();
    Optional<FundraisingRequest> findTopByProjectIdOrderByIdDesc(Long projectId);
    long countByCompanyIdAndStatusIgnoreCase(Long companyId, String status);
    List<FundraisingRequest> findByProductionHouseIdOrderBySubmittedAtDescIdDesc(Long productionHouseId);
    List<FundraisingRequest> findByProductionProjectIdOrderBySubmittedAtDescIdDesc(Long productionProjectId);
    Optional<FundraisingRequest> findTopByProductionProjectIdOrderByIdDesc(Long productionProjectId);
    long countByProductionHouseIdAndStatusIgnoreCase(Long productionHouseId, String status);
}
