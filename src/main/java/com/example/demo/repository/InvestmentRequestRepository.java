package com.example.demo.repository;

import com.example.demo.model.InvestmentRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvestmentRequestRepository extends JpaRepository<InvestmentRequest, Long> {
    List<InvestmentRequest> findByInvestorUserIdOrderByIdDesc(Long investorUserId);
    List<InvestmentRequest> findByCastingCompanyIdOrderByIdDesc(Long castingCompanyId);
    Optional<InvestmentRequest> findByIdAndInvestorUserId(Long id, Long investorUserId);
    Optional<InvestmentRequest> findByIdAndCastingCompanyId(Long id, Long castingCompanyId);
    boolean existsByProjectIdAndCastingCompanyIdAndInvestorUserIdAndStatusIn(
            Long projectId, Long castingCompanyId, Long investorUserId, List<String> statuses);
    List<InvestmentRequest> findByProductionHouseIdOrderByIdDesc(Long productionHouseId);
    Optional<InvestmentRequest> findByIdAndProductionHouseId(Long id, Long productionHouseId);
    boolean existsByProductionProjectIdAndProductionHouseIdAndInvestorUserIdAndStatusIn(
            Long productionProjectId, Long productionHouseId, Long investorUserId, List<String> statuses);
}
