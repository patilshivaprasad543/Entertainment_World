package com.talentplatform.brand.onsite.repository;

import com.talentplatform.brand.onsite.model.OnsiteInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OnsiteInvitationRepository extends JpaRepository<OnsiteInvitation, Long> {
    List<OnsiteInvitation> findByProjectIdOrderByCreatedAtDescIdDesc(Long projectId);
    List<OnsiteInvitation> findByBrandIdOrderByUpdatedAtDescIdDesc(Long brandId);
    List<OnsiteInvitation> findByTalentEmailIgnoreCaseOrderByUpdatedAtDescIdDesc(String email);
    List<OnsiteInvitation> findByTalentIdOrderByUpdatedAtDescIdDesc(Long talentId);
    Optional<OnsiteInvitation> findByProjectIdAndTalentId(Long projectId, Long talentId);
}
