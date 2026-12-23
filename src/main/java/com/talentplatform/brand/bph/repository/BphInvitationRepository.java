package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BphInvitationRepository extends JpaRepository<BphInvitation, Long> {
    List<BphInvitation> findByRequestIdOrderByCreatedAtDesc(Long requestId);
    List<BphInvitation> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    List<BphInvitation> findByProductionHouseIdOrderByCreatedAtDesc(Long productionHouseId);
    Optional<BphInvitation> findByRequestIdAndProductionHouseId(Long requestId, Long productionHouseId);
}
