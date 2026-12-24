package com.talentplatform.brand.onsite.repository;

import com.talentplatform.brand.onsite.model.OnsiteAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OnsiteAgreementRepository extends JpaRepository<OnsiteAgreement, Long> {
    List<OnsiteAgreement> findByBrandIdOrderByCreatedAtDescIdDesc(Long brandId);
    List<OnsiteAgreement> findByTalentEmailIgnoreCaseOrderByCreatedAtDescIdDesc(String email);
    List<OnsiteAgreement> findByProjectIdOrderByCreatedAtDescIdDesc(Long projectId);
    Optional<OnsiteAgreement> findByInvitationId(Long invitationId);
}
