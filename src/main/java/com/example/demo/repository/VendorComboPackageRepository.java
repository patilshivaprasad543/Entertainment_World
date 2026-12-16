package com.example.demo.repository;

import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorComboPackage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VendorComboPackageRepository extends JpaRepository<VendorComboPackage, Long> {
    List<VendorComboPackage> findByVendorOrderByIdDesc(UserAccount vendor);
    List<VendorComboPackage> findByVendorAndActiveTrueOrderByIdDesc(UserAccount vendor);
    Optional<VendorComboPackage> findByIdAndVendor(Long id, UserAccount vendor);
}
