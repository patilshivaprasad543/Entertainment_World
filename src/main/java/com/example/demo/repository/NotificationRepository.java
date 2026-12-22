package com.example.demo.repository;

import com.example.demo.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("portalNotificationRepository")
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
    List<Notification> findByProductionHouseIdAndRecipientRoleOrderByCreatedAtDescIdDesc(Long productionHouseId, String recipientRole);
    List<Notification> findByRecipientRoleOrderByCreatedAtDescIdDesc(String recipientRole);
    List<Notification> findByRecipientUserIdAndRecipientRoleOrderByCreatedAtDescIdDesc(Long recipientUserId, String recipientRole);
    long countByProductionHouseIdAndReadFlagFalse(Long productionHouseId);
    long countByProductionHouseIdAndRecipientRoleAndReadFlagFalse(Long productionHouseId, String recipientRole);
    long countByRecipientRoleAndReadFlagFalse(String recipientRole);
}
