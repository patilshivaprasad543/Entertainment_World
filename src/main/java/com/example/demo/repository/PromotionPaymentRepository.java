package com.example.demo.repository;

import com.example.demo.model.PromotionPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PromotionPaymentRepository extends JpaRepository<PromotionPayment, Long> {
    Optional<PromotionPayment> findByApplicationId(Long applicationId);
    Optional<PromotionPayment> findByRazorpayOrderId(String razorpayOrderId);
    Optional<PromotionPayment> findByRazorpayPaymentId(String razorpayPaymentId);
}
