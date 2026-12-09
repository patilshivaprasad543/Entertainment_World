package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.EventVenueEnquiry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EventVenueEnquiryRepository extends JpaRepository<EventVenueEnquiry, Long> {
    List<EventVenueEnquiry> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    List<EventVenueEnquiry> findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(String eventCompanyEmail);
    Optional<EventVenueEnquiry> findByEnquiryCode(String enquiryCode);
    Optional<EventVenueEnquiry> findByBrandIdAndEnquiryCode(Long brandId, String enquiryCode);
    boolean existsByBrandIdAndEventCompanyEmailIgnoreCase(Long brandId, String eventCompanyEmail);
}
