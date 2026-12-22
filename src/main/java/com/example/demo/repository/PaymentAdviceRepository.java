package com.example.demo.repository;

import com.example.demo.model.PaymentAdvice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentAdviceRepository extends JpaRepository<PaymentAdvice, Long> {
    Optional<PaymentAdvice> findByActorPaymentId(Long actorPaymentId);
    List<PaymentAdvice> findByFaceRequestIdOrderByIdDesc(Long faceRequestId);
}
