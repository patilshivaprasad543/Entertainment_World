package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhBankPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MainPhBankPaymentRepository extends JpaRepository<MainPhBankPayment, Long> {
    List<MainPhBankPayment> findByDealIdOrderBySubmittedAtDescIdDesc(Long dealId);
}
