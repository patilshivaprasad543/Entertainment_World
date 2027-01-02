package com.example.demo.repository;

import com.example.demo.model.InvestorConnectionRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvestorConnectionRequestRepository extends JpaRepository<InvestorConnectionRequest, Long> {
    List<InvestorConnectionRequest> findByInvestorUserIdOrderByUpdatedAtDescIdDesc(Long investorUserId);
    List<InvestorConnectionRequest> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
    Optional<InvestorConnectionRequest> findByIdAndInvestorUserId(Long id, Long investorUserId);
    Optional<InvestorConnectionRequest> findByIdAndProductionHouseId(Long id, Long productionHouseId);
}
