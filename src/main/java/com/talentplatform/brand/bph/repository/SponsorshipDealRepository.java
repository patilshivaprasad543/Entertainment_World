package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.SponsorshipDeal;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SponsorshipDealRepository extends JpaRepository<SponsorshipDeal, Long> {
    List<SponsorshipDeal> findByBrandIdOrderByUpdatedAtDescIdDesc(Long brandId);
    List<SponsorshipDeal> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
}
