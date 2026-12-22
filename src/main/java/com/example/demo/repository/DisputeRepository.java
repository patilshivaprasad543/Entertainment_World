package com.example.demo.repository;

import com.example.demo.model.Dispute;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DisputeRepository extends JpaRepository<Dispute, Long> {
    List<Dispute> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<Dispute> findByStatusOrderByCreatedAtDescIdDesc(String status);
    List<Dispute> findAllByOrderByCreatedAtDescIdDesc();
}
