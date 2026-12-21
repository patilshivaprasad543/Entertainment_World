package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.CreatorCampaignApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CreatorCampaignApplicationRepository extends JpaRepository<CreatorCampaignApplication, Long> {
    Optional<CreatorCampaignApplication> findByCampaignIdAndCreatorId(Long campaignId, Long creatorId);
    boolean existsByCampaignIdAndCreatorId(Long campaignId, Long creatorId);
    List<CreatorCampaignApplication> findByCreatorIdOrderByUpdatedAtDesc(Long creatorId);
    List<CreatorCampaignApplication> findByCampaignIdOrderByCreatedAtDesc(Long campaignId);
    List<CreatorCampaignApplication> findByCampaignIdInOrderByCreatedAtDesc(List<Long> campaignIds);
}
