package com.example.demo.repository;

import com.example.demo.model.StoryPitchRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StoryPitchRequestRepository extends JpaRepository<StoryPitchRequest, Long> {
    List<StoryPitchRequest> findByWriterUserIdOrderBySubmittedAtDescIdDesc(Long writerUserId);
    List<StoryPitchRequest> findByProductionHouseIdOrderBySubmittedAtDescIdDesc(Long productionHouseId);
    Optional<StoryPitchRequest> findByIdAndWriterUserId(Long id, Long writerUserId);
    Optional<StoryPitchRequest> findByIdAndProductionHouseId(Long id, Long productionHouseId);
}
