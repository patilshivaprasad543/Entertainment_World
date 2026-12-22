package com.example.demo.repository;

import com.example.demo.model.CastingCallApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CastingCallApplicationRepository extends JpaRepository<CastingCallApplication, Long> {
    List<CastingCallApplication> findByFaceRequestIdOrderByAppliedAtDescIdDesc(Long faceRequestId);
    List<CastingCallApplication> findByCastingCallPostIdOrderByAppliedAtDescIdDesc(Long castingCallPostId);
    List<CastingCallApplication> findByArtistIdInOrderByAppliedAtDescIdDesc(List<Long> artistIds);
    Optional<CastingCallApplication> findByIdAndFaceRequestId(Long id, Long faceRequestId);
    Optional<CastingCallApplication> findFirstByCastingCallPostIdAndArtistId(Long castingCallPostId, Long artistId);
    Optional<CastingCallApplication> findFirstByCastingCallPostIdAndCharacterIdAndArtistId(Long castingCallPostId, Long characterId, Long artistId);
}
