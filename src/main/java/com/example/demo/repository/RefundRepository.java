package com.example.demo.repository;

import com.example.demo.model.Refund;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<Refund> findByPaymentRequestIdOrderByIdDesc(Long paymentRequestId);
    Optional<Refund> findByRazorpayRefundId(String razorpayRefundId);
    List<Refund> findAllByOrderByIdDesc();
}
