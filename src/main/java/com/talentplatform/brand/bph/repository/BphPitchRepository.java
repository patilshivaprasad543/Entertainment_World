package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphPitch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BphPitchRepository extends JpaRepository<BphPitch, Long> {
    List<BphPitch> findByBrandIdOrderByUpdatedAtDescIdDesc(Long brandId);
    List<BphPitch> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
}
