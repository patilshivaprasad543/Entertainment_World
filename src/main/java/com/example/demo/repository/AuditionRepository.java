package com.example.demo.repository;

import com.example.demo.model.Audition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AuditionRepository extends JpaRepository<Audition, Long> {
    List<Audition> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<Audition> findByCharacterIdOrderByCreatedAtDescIdDesc(Long characterId);
    List<Audition> findByArtistIdInOrderByCreatedAtDescIdDesc(List<Long> artistIds);
    Optional<Audition> findByIdAndFaceRequestId(Long id, Long faceRequestId);
    Optional<Audition> findFirstByCharacterIdAndArtistIdOrderByIdDesc(Long characterId, Long artistId);
    Optional<Audition> findFirstByAuditionInviteId(Long auditionInviteId);
    long countByFaceRequestIdAndStatusIgnoreCase(Long faceRequestId, String status);
}
