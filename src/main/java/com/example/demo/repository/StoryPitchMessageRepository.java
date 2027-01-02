package com.example.demo.repository;

import com.example.demo.model.StoryPitchMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StoryPitchMessageRepository extends JpaRepository<StoryPitchMessage, Long> {
    List<StoryPitchMessage> findByPitchRequestIdOrderByCreatedAtAscIdAsc(Long pitchRequestId);
}
