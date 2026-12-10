package com.talentplatform.brand.repository;

import com.talentplatform.brand.enums.DeliverableStatus;
import com.talentplatform.brand.model.Deliverable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeliverableRepository extends JpaRepository<Deliverable, Long> {
    List<Deliverable> findByCampaignId(Long campaignId);
    List<Deliverable> findByDirectContractId(Long directContractId);
    List<Deliverable> findByCampaignIdAndStatus(Long campaignId, DeliverableStatus status);
    List<Deliverable> findByProfessionalIdOrderByIdDesc(Long professionalId);
}
