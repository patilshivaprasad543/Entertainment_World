package com.talentplatform.brand.repository;

import com.talentplatform.brand.enums.ContractStatus;
import com.talentplatform.brand.model.DirectContract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DirectContractRepository extends JpaRepository<DirectContract, Long> {
    List<DirectContract> findByCampaignId(Long campaignId);
    List<DirectContract> findByBrandId(Long brandId);
    List<DirectContract> findByCampaignIdAndContractStatus(Long campaignId, ContractStatus contractStatus);
    Optional<DirectContract> findBySlotApplicationId(Long slotApplicationId);
    Optional<DirectContract> findByContractNumber(String contractNumber);
    List<DirectContract> findByProfessionalIdOrderByIdDesc(Long professionalId);
}
