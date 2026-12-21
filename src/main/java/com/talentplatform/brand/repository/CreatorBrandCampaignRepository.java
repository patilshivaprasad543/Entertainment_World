package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.CreatorBrandCampaign;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CreatorBrandCampaignRepository extends JpaRepository<CreatorBrandCampaign, Long> {
    List<CreatorBrandCampaign> findByStatusOrderByCreatedAtDesc(String status);
    List<CreatorBrandCampaign> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    long countByStatus(String status);
}
