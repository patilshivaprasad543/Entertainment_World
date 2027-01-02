package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.PromotionAgreement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("bphPromotionAgreementRepository")
public interface PromotionAgreementRepository extends JpaRepository<PromotionAgreement, Long> {
    Optional<PromotionAgreement> findByAgreementCodeIgnoreCase(String agreementCode);
    List<PromotionAgreement> findByBrandCompanyNameIgnoreCaseAndBrandEmailIgnoreCaseOrderByUpdatedAtDesc(String brandCompanyName, String brandEmail);
    List<PromotionAgreement> findByBrandEmailIgnoreCaseOrderByUpdatedAtDesc(String brandEmail);
    List<PromotionAgreement> findByBrandCompanyNameIgnoreCaseOrderByUpdatedAtDesc(String brandCompanyName);
    List<PromotionAgreement> findByProductionCompanyNameIgnoreCaseAndProductionEmailIgnoreCaseOrderByUpdatedAtDesc(String productionCompanyName, String productionEmail);
    List<PromotionAgreement> findByProductionEmailIgnoreCaseOrderByUpdatedAtDesc(String productionEmail);
    List<PromotionAgreement> findByProductionCompanyNameIgnoreCaseOrderByUpdatedAtDesc(String productionCompanyName);
    List<PromotionAgreement> findAllByOrderByUpdatedAtDesc();
}
