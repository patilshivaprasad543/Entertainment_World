package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.EventAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EventAgreementRepository extends JpaRepository<EventAgreement, Long> {
    Optional<EventAgreement> findByAgreementCodeIgnoreCase(String agreementCode);
    Optional<EventAgreement> findBySourceReferenceCodeIgnoreCase(String sourceReferenceCode);
    List<EventAgreement> findByBrandEmailIgnoreCaseOrderByUpdatedAtDesc(String brandEmail);
    List<EventAgreement> findByBrandCompanyNameIgnoreCaseOrderByUpdatedAtDesc(String brandCompanyName);
    List<EventAgreement> findByEventCompanyEmailIgnoreCaseOrderByUpdatedAtDesc(String eventCompanyEmail);
    List<EventAgreement> findByEventCompanyNameIgnoreCaseOrderByUpdatedAtDesc(String eventCompanyName);
    List<EventAgreement> findAllByOrderByUpdatedAtDesc();
}
