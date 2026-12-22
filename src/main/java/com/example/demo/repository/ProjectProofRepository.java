package com.example.demo.repository;

import com.example.demo.model.ProjectProof;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectProofRepository extends JpaRepository<ProjectProof, Long> {
    List<ProjectProof> findByProductionHouseIdOrderByIdAsc(Long productionHouseId);
    void deleteByProductionHouseId(Long productionHouseId);
}
