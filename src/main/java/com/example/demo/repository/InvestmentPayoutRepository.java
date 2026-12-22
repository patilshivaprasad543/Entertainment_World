package com.example.demo.repository;

import com.example.demo.model.InvestmentPayoutEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestmentPayoutRepository extends JpaRepository<InvestmentPayoutEntry, Long> {
    List<InvestmentPayoutEntry> findByDealIdOrderByPayoutDateDescIdDesc(Long dealId);
    List<InvestmentPayoutEntry> findByInvestorUserIdOrderByPayoutDateDescIdDesc(Long investorUserId);
    List<InvestmentPayoutEntry> findByCastingCompanyIdOrderByPayoutDateDescIdDesc(Long castingCompanyId);
    List<InvestmentPayoutEntry> findByProductionHouseIdOrderByPayoutDateDescIdDesc(Long productionHouseId);
}
