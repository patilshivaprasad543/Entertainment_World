package com.example.demo.repository;

import com.example.demo.model.AuditionInvite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AuditionInviteRepository extends JpaRepository<AuditionInvite, Long> {
    List<AuditionInvite> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<AuditionInvite> findByArtistIdInOrderByCreatedAtDescIdDesc(List<Long> artistIds);
    Optional<AuditionInvite> findByIdAndArtistIdIn(Long id, List<Long> artistIds);
    Optional<AuditionInvite> findFirstByFaceRequestIdAndCharacterIdAndArtistId(Long faceRequestId, Long characterId, Long artistId);
}
