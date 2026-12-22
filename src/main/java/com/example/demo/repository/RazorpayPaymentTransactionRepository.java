package com.example.demo.repository;

import com.example.demo.model.RazorpayPaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RazorpayPaymentTransactionRepository extends JpaRepository<RazorpayPaymentTransaction, Long> {

    Optional<RazorpayPaymentTransaction> findByRazorpayOrderId(String razorpayOrderId);

    Optional<RazorpayPaymentTransaction> findByRazorpayPaymentId(String razorpayPaymentId);

    Optional<RazorpayPaymentTransaction> findByInternalTxnRef(String internalTxnRef);

    List<RazorpayPaymentTransaction> findByPayerUserIdOrderByIdDesc(Long payerUserId);

    List<RazorpayPaymentTransaction> findByPayerCompanyIdOrderByIdDesc(Long payerCompanyId);

    List<RazorpayPaymentTransaction> findTop100ByOrderByIdDesc();

    List<RazorpayPaymentTransaction> findByModuleTypeOrderByIdDesc(String moduleType);

    List<RazorpayPaymentTransaction> findByPaymentRequestIdOrderByIdDesc(Long paymentRequestId);

    List<RazorpayPaymentTransaction> findByFaceRequestIdOrderByIdDesc(Long faceRequestId);
}
