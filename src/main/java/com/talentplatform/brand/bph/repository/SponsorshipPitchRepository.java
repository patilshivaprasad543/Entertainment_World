package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.SponsorshipPitch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SponsorshipPitchRepository extends JpaRepository<SponsorshipPitch, Long> {
    List<SponsorshipPitch> findByBriefIdOrderByCreatedAtDescIdDesc(Long briefId);
    List<SponsorshipPitch> findByBrandIdOrderByCreatedAtDescIdDesc(Long brandId);
    List<SponsorshipPitch> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
    long countByBriefId(Long briefId);
}
