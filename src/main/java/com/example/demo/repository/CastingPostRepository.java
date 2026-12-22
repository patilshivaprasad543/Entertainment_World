package com.example.demo.repository;

import com.example.demo.model.CastingPost;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CastingPostRepository extends JpaRepository<CastingPost, Long> {
    List<CastingPost> findByCastingCompanyIdOrderByIdDesc(Long castingCompanyId);
    List<CastingPost> findAllByOrderByIdDesc();
    Optional<CastingPost> findByIdAndCastingCompanyId(Long id, Long castingCompanyId);
    List<CastingPost> findByPostDateBefore(LocalDate date);
}
