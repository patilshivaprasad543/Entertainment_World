package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhDealAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MainPhDealAuditLogRepository extends JpaRepository<MainPhDealAuditLog, Long> {
    List<MainPhDealAuditLog> findByDealIdOrderByCreatedAtDescIdDesc(Long dealId);
}
