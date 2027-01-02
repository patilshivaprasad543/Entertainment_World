package com.talentplatform.brand.adpipeline.repository;

import com.talentplatform.brand.adpipeline.model.AdCampaignRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdCampaignRequestRepository extends JpaRepository<AdCampaignRequest, Long> {
    List<AdCampaignRequest> findByBrandIdOrderByCreatedAtDescIdDesc(Long brandId);
    List<AdCampaignRequest> findAllByOrderByCreatedAtDescIdDesc();
    List<AdCampaignRequest> findByStatusOrderByCreatedAtDescIdDesc(String status);
    List<AdCampaignRequest> findByAdChannelAndPlacementSlotAndStatus(String adChannel, String placementSlot, String status);
    List<AdCampaignRequest> findByAdChannelAndStatus(String adChannel, String status);
}
