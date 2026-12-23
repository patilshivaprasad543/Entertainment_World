package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphPortfolioItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BphPortfolioItemRepository extends JpaRepository<BphPortfolioItem, Long> {
    List<BphPortfolioItem> findByProductionHouseIdOrderByCompletedAtDescIdDesc(Long productionHouseId);
    Optional<BphPortfolioItem> findByRequestId(Long requestId);
}
