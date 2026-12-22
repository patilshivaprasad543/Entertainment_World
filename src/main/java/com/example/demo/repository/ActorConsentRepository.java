package com.example.demo.repository;

import com.example.demo.model.ActorConsent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ActorConsentRepository extends JpaRepository<ActorConsent, Long> {
    Optional<ActorConsent> findByShortlistedProfileId(Long shortlistedProfileId);
    List<ActorConsent> findByFaceRequestIdOrderByRequestedAtDesc(Long faceRequestId);
    List<ActorConsent> findByArtistIdOrderByRequestedAtDesc(Long artistId);
    List<ActorConsent> findByProductionHouseIdOrderByRequestedAtDesc(Long productionHouseId);
    List<ActorConsent> findByCastingCompanyIdOrderByRequestedAtDesc(Long castingCompanyId);
    List<ActorConsent> findByFaceRequestIdAndStatus(Long faceRequestId, String status);
}
