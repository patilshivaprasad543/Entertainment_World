package com.example.demo.repository;

import com.example.demo.model.InvestmentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestmentTransactionRepository extends JpaRepository<InvestmentTransaction, Long> {
    List<InvestmentTransaction> findByDealIdOrderByCreatedAtDescIdDesc(Long dealId);
    List<InvestmentTransaction> findByRequestIdOrderByCreatedAtDescIdDesc(Long requestId);
    List<InvestmentTransaction> findByInvestorUserIdOrderByCreatedAtDescIdDesc(Long investorUserId);
    List<InvestmentTransaction> findByCastingCompanyIdOrderByCreatedAtDescIdDesc(Long castingCompanyId);
    List<InvestmentTransaction> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
}
