package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BphAgreementRepository extends JpaRepository<BphAgreement, Long> {
    List<BphAgreement> findByRequestIdOrderByVersionDesc(Long requestId);
    Optional<BphAgreement> findFirstByRequestIdAndCurrentVersionTrueOrderByVersionDesc(Long requestId);
    List<BphAgreement> findByRequestIdInAndCurrentVersionTrueOrderByUpdatedAtDesc(List<Long> requestIds);
}
