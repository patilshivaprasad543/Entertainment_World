package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.CampaignPayout;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CampaignPayoutRepository extends JpaRepository<CampaignPayout, Long> {
    List<CampaignPayout> findByCreatorIdOrderByIdDesc(Long creatorId);
    List<CampaignPayout> findByBrandIdOrderByIdDesc(Long brandId);
    Optional<CampaignPayout> findByApplicationId(Long applicationId);
}
