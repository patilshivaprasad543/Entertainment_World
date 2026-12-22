package com.example.demo.repository;

import com.example.demo.model.CastingPitchProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CastingPitchProfileRepository extends JpaRepository<CastingPitchProfile, Long> {
    Optional<CastingPitchProfile> findFirstByCastingCompanyIdAndFinancialYearOrderByIdDesc(Long castingCompanyId, String financialYear);
    List<CastingPitchProfile> findByCastingCompanyIdOrderByIdDesc(Long castingCompanyId);
    List<CastingPitchProfile> findAllByOrderByUpdatedAtDescIdDesc();
    Optional<CastingPitchProfile> findFirstByProductionHouseIdAndFinancialYearOrderByIdDesc(Long productionHouseId, String financialYear);
    List<CastingPitchProfile> findByProductionHouseIdOrderByIdDesc(Long productionHouseId);
}
