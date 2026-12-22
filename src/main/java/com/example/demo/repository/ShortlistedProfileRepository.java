package com.example.demo.repository;

import com.example.demo.model.ShortlistedProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShortlistedProfileRepository extends JpaRepository<ShortlistedProfile, Long> {
    List<ShortlistedProfile> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<ShortlistedProfile> findByFaceRequestIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(Long faceRequestId);
    List<ShortlistedProfile> findByFaceRequestProductionHouseIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(Long productionHouseId);
    Optional<ShortlistedProfile> findByIdAndFaceRequestId(Long id, Long faceRequestId);
    Optional<ShortlistedProfile> findFirstByCharacterIdAndArtistId(Long characterId, Long artistId);
}
