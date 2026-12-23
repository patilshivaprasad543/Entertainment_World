package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphPromotionRequest;
import com.talentplatform.brand.bph.model.BphRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BphPromotionRequestRepository extends JpaRepository<BphPromotionRequest, Long> {
    List<BphPromotionRequest> findByBrandIdOrderByUpdatedAtDescIdDesc(Long brandId);
    List<BphPromotionRequest> findByAcceptedProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
    List<BphPromotionRequest> findByMarketplacePublishedTrueAndStatusInOrderByCreatedAtDescIdDesc(List<BphRequestStatus> statuses);
}
