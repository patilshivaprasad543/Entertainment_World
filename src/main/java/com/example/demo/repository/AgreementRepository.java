package com.example.demo.repository;

import com.example.demo.model.Agreement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgreementRepository extends JpaRepository<Agreement, Long> {
    Optional<Agreement> findByFaceRequestId(Long faceRequestId);
    List<Agreement> findByFaceRequestIdIn(List<Long> faceRequestIds);
}
