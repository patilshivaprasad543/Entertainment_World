package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BphMessageRepository extends JpaRepository<BphMessage, Long> {
    List<BphMessage> findByRequestIdOrderByCreatedAtAscIdAsc(Long requestId);
    long countByRequestIdAndReadByBrandFalseAndSenderRoleNot(Long requestId, String senderRole);
    long countByRequestIdAndReadByPhFalseAndSenderRoleNot(Long requestId, String senderRole);
}
