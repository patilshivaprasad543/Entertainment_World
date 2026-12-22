package com.example.demo.repository;

import com.example.demo.model.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    List<ActivityLog> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<ActivityLog> findByPaymentRequestIdOrderByCreatedAtDescIdDesc(Long paymentRequestId);
    List<ActivityLog> findTop200ByOrderByCreatedAtDescIdDesc();
}
