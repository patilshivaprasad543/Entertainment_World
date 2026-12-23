package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BphNotificationRepository extends JpaRepository<BphNotification, Long> {
    List<BphNotification> findByRecipientRoleAndRecipientIdOrderByCreatedAtDescIdDesc(String recipientRole, Long recipientId);
    long countByRecipientRoleAndRecipientIdAndIsReadFalse(String recipientRole, Long recipientId);
}
