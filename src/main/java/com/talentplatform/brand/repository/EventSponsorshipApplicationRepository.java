package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.EventSponsorshipApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EventSponsorshipApplicationRepository extends JpaRepository<EventSponsorshipApplication, Long> {
    Optional<EventSponsorshipApplication> findByReferenceCode(String referenceCode);
    List<EventSponsorshipApplication> findByBrandEmailIgnoreCaseOrderByCreatedAtDesc(String brandEmail);
    List<EventSponsorshipApplication> findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(String eventCompanyEmail);
    List<EventSponsorshipApplication> findByStatusOrderByCreatedAtDesc(String status);
    boolean existsByOpportunityCodeAndBrandEmailIgnoreCase(String opportunityCode, String brandEmail);
}
