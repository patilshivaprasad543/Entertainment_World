package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.BrandCampaignPitch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("brandCampaignPitchRepository")
public interface BrandCampaignPitchRepository extends JpaRepository<BrandCampaignPitch, Long> {
    List<BrandCampaignPitch> findByBrandIdOrderByCreatedAtDesc(Long brandId);
    List<BrandCampaignPitch> findByApplicantUserIdOrderByCreatedAtDesc(Long applicantUserId);
    long countByBrandIdAndStatus(Long brandId, String status);
    boolean existsByCampaignIdAndApplicantUserId(Long campaignId, Long applicantUserId);
}
