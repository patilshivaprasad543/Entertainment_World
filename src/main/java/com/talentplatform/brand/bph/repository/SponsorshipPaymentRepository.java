package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.SponsorshipPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SponsorshipPaymentRepository extends JpaRepository<SponsorshipPayment, Long> {
    List<SponsorshipPayment> findByDealIdOrderByCreatedAtDescIdDesc(Long dealId);
    List<SponsorshipPayment> findByBrandIdOrderByCreatedAtDescIdDesc(Long brandId);
    List<SponsorshipPayment> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
}
