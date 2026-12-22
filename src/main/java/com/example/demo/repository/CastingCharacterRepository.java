package com.example.demo.repository;

import com.example.demo.model.CastingCharacter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CastingCharacterRepository extends JpaRepository<CastingCharacter, Long> {
    List<CastingCharacter> findByFaceRequestIdOrderByIdAsc(Long faceRequestId);
    Optional<CastingCharacter> findByIdAndFaceRequestId(Long id, Long faceRequestId);
}
