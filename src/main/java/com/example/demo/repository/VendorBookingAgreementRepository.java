package com.example.demo.repository;

import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorBookingAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VendorBookingAgreementRepository extends JpaRepository<VendorBookingAgreement, Long> {
    List<VendorBookingAgreement> findByVendorOrderByIdDesc(UserAccount vendor);
    List<VendorBookingAgreement> findByClientOrderByIdDesc(UserAccount client);
    Optional<VendorBookingAgreement> findByIdAndVendor(Long id, UserAccount vendor);
    Optional<VendorBookingAgreement> findByIdAndClient(Long id, UserAccount client);
    Optional<VendorBookingAgreement> findByBookingSourceAndBookingId(String bookingSource, Long bookingId);
}
