package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.ProjectSponsorshipOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectSponsorshipOfferRepository extends JpaRepository<ProjectSponsorshipOffer, Long> {
    List<ProjectSponsorshipOffer> findByBrandIdOrderByUpdatedAtDescIdDesc(Long brandId);
    List<ProjectSponsorshipOffer> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
    List<ProjectSponsorshipOffer> findByProjectIdOrderByUpdatedAtDescIdDesc(Long projectId);
}
