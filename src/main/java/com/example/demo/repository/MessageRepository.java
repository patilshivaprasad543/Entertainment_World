package com.example.demo.repository;

import com.example.demo.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByFaceRequestIdOrderBySentAtAscIdAsc(Long faceRequestId);
    List<Message> findByFaceRequestIdAndThreadIdOrderBySentAtAscIdAsc(Long faceRequestId, Long threadId);
    List<Message> findByThreadIdOrderBySentAtAscIdAsc(Long threadId);
    List<Message> findByFaceRequestIdAndArtistIdIsNullOrderBySentAtAscIdAsc(Long faceRequestId);
    List<Message> findByFaceRequestIdAndArtistIdOrderBySentAtAscIdAsc(Long faceRequestId, Long artistId);
}
