package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhDealStatus;
import com.example.demo.mainph.entity.MainPhInvestorDeal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MainPhInvestorDealRepository extends JpaRepository<MainPhInvestorDeal, Long> {
    List<MainPhInvestorDeal> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
    List<MainPhInvestorDeal> findByInvestorUserIdOrderByUpdatedAtDescIdDesc(Long investorUserId);
    List<MainPhInvestorDeal> findByProductionProjectIdAndStatusIn(Long productionProjectId, Collection<MainPhDealStatus> statuses);
    Optional<MainPhInvestorDeal> findByIdAndInvestorUserId(Long id, Long investorUserId);
    Optional<MainPhInvestorDeal> findByIdAndProductionHouseId(Long id, Long productionHouseId);
}
