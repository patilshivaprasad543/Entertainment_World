package com.example.demo.repository;

import com.example.demo.model.AdminActionLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminActionLogRepository extends JpaRepository<AdminActionLog, Long> {
    List<AdminActionLog> findByProductionHouseIdOrderByActionAtDescIdDesc(Long productionHouseId);
    List<AdminActionLog> findTop100ByOrderByActionAtDescIdDesc();
}
