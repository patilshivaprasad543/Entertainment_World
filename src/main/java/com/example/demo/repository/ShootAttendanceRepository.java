package com.example.demo.repository;

import com.example.demo.model.ShootAttendance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShootAttendanceRepository extends JpaRepository<ShootAttendance, Long> {
    List<ShootAttendance> findByFaceRequestIdOrderByShootDateAscIdAsc(Long faceRequestId);
    List<ShootAttendance> findByShortlistedProfileIdOrderByShootDateAscIdAsc(Long shortlistedProfileId);
    List<ShootAttendance> findByProductionHouseIdOrderByShootDateAscIdAsc(Long productionHouseId);
    List<ShootAttendance> findByCastingCompanyIdOrderByShootDateAscIdAsc(Long castingCompanyId);
    List<ShootAttendance> findByArtistIdOrderByShootDateAscIdAsc(Long artistId);
}
