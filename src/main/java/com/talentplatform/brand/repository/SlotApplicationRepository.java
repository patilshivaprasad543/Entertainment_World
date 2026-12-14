package com.talentplatform.brand.repository;

import com.talentplatform.brand.enums.SlotApplicationStatus;
import com.talentplatform.brand.model.SlotApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SlotApplicationRepository extends JpaRepository<SlotApplication, Long> {
    List<SlotApplication> findByCampaignId(Long campaignId);
    List<SlotApplication> findByRoleSlotId(Long roleSlotId);
    List<SlotApplication> findByRoleSlotIdAndStatus(Long roleSlotId, SlotApplicationStatus status);
    Optional<SlotApplication> findByRoleSlotIdAndProfessionalId(Long roleSlotId, Long professionalId);
    List<SlotApplication> findByProfessionalIdOrderByIdDesc(Long professionalId);
}
