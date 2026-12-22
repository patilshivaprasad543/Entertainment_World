package com.example.demo.repository;

import com.example.demo.model.MessageThread;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageThreadRepository extends JpaRepository<MessageThread, Long> {
    Optional<MessageThread> findFirstByFaceRequestIdAndThreadType(Long faceRequestId, String threadType);
    Optional<MessageThread> findFirstByFaceRequestIdAndThreadTypeAndArtistId(Long faceRequestId, String threadType, Long artistId);
    List<MessageThread> findByFaceRequestProductionHouseIdAndThreadTypeOrderByLastMessageAtDescIdDesc(Long productionHouseId, String threadType);
    List<MessageThread> findByFaceRequestCastingCompanyIdOrderByLastMessageAtDescIdDesc(Long castingCompanyId);
    List<MessageThread> findByThreadTypeAndArtistIdInOrderByLastMessageAtDescIdDesc(String threadType, List<Long> artistIds);
}
