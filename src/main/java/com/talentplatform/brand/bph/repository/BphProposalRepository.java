package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphProposal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BphProposalRepository extends JpaRepository<BphProposal, Long> {
    List<BphProposal> findByRequestIdOrderByCreatedAtDescIdDesc(Long requestId);
    List<BphProposal> findByBrandIdOrderByUpdatedAtDescIdDesc(Long brandId);
    List<BphProposal> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
    Optional<BphProposal> findByRequestIdAndProductionHouseId(Long requestId, Long productionHouseId);
}
