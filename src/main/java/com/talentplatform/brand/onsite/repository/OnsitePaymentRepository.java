package com.talentplatform.brand.onsite.repository;

import com.talentplatform.brand.onsite.model.OnsitePayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OnsitePaymentRepository extends JpaRepository<OnsitePayment, Long> {
    List<OnsitePayment> findByBrandIdOrderByCreatedAtDescIdDesc(Long brandId);
    List<OnsitePayment> findByTalentEmailIgnoreCaseOrderByCreatedAtDescIdDesc(String email);
    List<OnsitePayment> findByProjectIdOrderByCreatedAtDescIdDesc(Long projectId);
    List<OnsitePayment> findByInvitationIdOrderByIdAsc(Long invitationId);
}
