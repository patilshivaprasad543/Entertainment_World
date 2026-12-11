package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.EventSponsorshipOpportunity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EventSponsorshipOpportunityRepository extends JpaRepository<EventSponsorshipOpportunity, Long> {
    Optional<EventSponsorshipOpportunity> findByOpportunityCode(String opportunityCode);
    List<EventSponsorshipOpportunity> findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(String eventCompanyEmail);
    List<EventSponsorshipOpportunity> findByStatusOrderByCreatedAtDesc(String status);
}
