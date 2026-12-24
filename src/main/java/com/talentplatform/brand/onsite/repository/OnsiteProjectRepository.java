package com.talentplatform.brand.onsite.repository;

import com.talentplatform.brand.onsite.model.OnsiteProject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OnsiteProjectRepository extends JpaRepository<OnsiteProject, Long> {
    List<OnsiteProject> findByBrandIdOrderByUpdatedAtDescIdDesc(Long brandId);
    List<OnsiteProject> findByBrandIdAndArchivedFalseOrderByUpdatedAtDescIdDesc(Long brandId);
}
