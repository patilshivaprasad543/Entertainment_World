package com.example.demo.repository;

import com.example.demo.model.InvestmentDeal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvestmentDealRepository extends JpaRepository<InvestmentDeal, Long> {
    List<InvestmentDeal> findByInvestorUserIdOrderByUpdatedAtDescIdDesc(Long investorUserId);
    List<InvestmentDeal> findByCastingCompanyIdOrderByUpdatedAtDescIdDesc(Long castingCompanyId);
    List<InvestmentDeal> findByProjectId(Long projectId);
    Optional<InvestmentDeal> findByProjectIdAndInvestorUserId(Long projectId, Long investorUserId);
    Optional<InvestmentDeal> findByIdAndInvestorUserId(Long id, Long investorUserId);
    Optional<InvestmentDeal> findByIdAndCastingCompanyId(Long id, Long castingCompanyId);
    List<InvestmentDeal> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
    List<InvestmentDeal> findByProductionProjectId(Long productionProjectId);
    Optional<InvestmentDeal> findByProductionProjectIdAndInvestorUserId(Long productionProjectId, Long investorUserId);
    Optional<InvestmentDeal> findByIdAndProductionHouseId(Long id, Long productionHouseId);
}
