package com.example.demo.repository;

import com.example.demo.model.PaymentRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {
    List<PaymentRequest> findByFaceRequestIdOrderByIdDesc(Long faceRequestId);
    Optional<PaymentRequest> findFirstByFaceRequestIdOrderByIdDesc(Long faceRequestId);
    List<PaymentRequest> findByProductionHouseIdOrderByIdDesc(Long productionHouseId);
    List<PaymentRequest> findByCastingCompanyIdOrderByIdDesc(Long castingCompanyId);
    List<PaymentRequest> findAllByOrderByIdDesc();
}
