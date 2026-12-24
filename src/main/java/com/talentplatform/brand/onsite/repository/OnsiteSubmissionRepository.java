package com.talentplatform.brand.onsite.repository;

import com.talentplatform.brand.onsite.model.OnsiteSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OnsiteSubmissionRepository extends JpaRepository<OnsiteSubmission, Long> {
    List<OnsiteSubmission> findByBrandIdOrderBySubmittedAtDescIdDesc(Long brandId);
    List<OnsiteSubmission> findByTalentEmailIgnoreCaseOrderBySubmittedAtDescIdDesc(String email);
    List<OnsiteSubmission> findByProjectIdOrderBySubmittedAtDescIdDesc(Long projectId);
    List<OnsiteSubmission> findByInvitationIdOrderByVersionDescIdDesc(Long invitationId);
}
