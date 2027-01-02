package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhDealNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MainPhDealNotificationRepository extends JpaRepository<MainPhDealNotification, Long> {
    List<MainPhDealNotification> findByRecipientUserIdOrderByCreatedAtDescIdDesc(Long recipientUserId);
    List<MainPhDealNotification> findByDealIdOrderByCreatedAtDescIdDesc(Long dealId);
}
