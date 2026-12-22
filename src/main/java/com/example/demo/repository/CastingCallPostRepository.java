package com.example.demo.repository;

import com.example.demo.model.CastingCallPost;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CastingCallPostRepository extends JpaRepository<CastingCallPost, Long> {
    List<CastingCallPost> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<CastingCallPost> findByCastingCompanyIdOrderByCreatedAtDescIdDesc(Long castingCompanyId);
    List<CastingCallPost> findByStatusIgnoreCaseOrderByPublishedAtDescIdDesc(String status);
    List<CastingCallPost> findByCastingCompanyIdAndStatusIgnoreCaseOrderByPublishedAtDescIdDesc(Long castingCompanyId, String status);
    Optional<CastingCallPost> findFirstByFaceRequestIdOrderByIdDesc(Long faceRequestId);
    Optional<CastingCallPost> findByIdAndCastingCompanyId(Long id, Long castingCompanyId);
}
