package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.SponsorshipBrief;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SponsorshipBriefRepository extends JpaRepository<SponsorshipBrief, Long> {
    List<SponsorshipBrief> findByBrandIdOrderByCreatedAtDescIdDesc(Long brandId);
    List<SponsorshipBrief> findByStatusOrderByCreatedAtDescIdDesc(String status);
}
