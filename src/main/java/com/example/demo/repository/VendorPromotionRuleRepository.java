package com.example.demo.repository;

import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorPromotionRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VendorPromotionRuleRepository extends JpaRepository<VendorPromotionRule, Long> {
    List<VendorPromotionRule> findByVendorOrderByIdDesc(UserAccount vendor);
    List<VendorPromotionRule> findByVendorAndActiveTrueOrderByIdDesc(UserAccount vendor);
    Optional<VendorPromotionRule> findByIdAndVendor(Long id, UserAccount vendor);
    Optional<VendorPromotionRule> findByVendorAndCodeIgnoreCase(UserAccount vendor, String code);
}
