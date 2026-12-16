package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.CampaignSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CampaignSubmissionRepository extends JpaRepository<CampaignSubmission, Long> {
    Optional<CampaignSubmission> findTopByApplicationIdOrderByIdDesc(Long applicationId);
    List<CampaignSubmission> findByApplicationIdOrderByIdDesc(Long applicationId);
    List<CampaignSubmission> findByCreatorIdOrderBySubmittedAtDesc(Long creatorId);
    List<CampaignSubmission> findByCampaignIdInOrderBySubmittedAtDesc(List<Long> campaignIds);
}
