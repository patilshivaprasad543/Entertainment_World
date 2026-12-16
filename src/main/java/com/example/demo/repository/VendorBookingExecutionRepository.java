package com.example.demo.repository;

import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorBookingExecution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VendorBookingExecutionRepository extends JpaRepository<VendorBookingExecution, Long> {
    Optional<VendorBookingExecution> findByVendorAndBookingSourceAndBookingId(UserAccount vendor, String bookingSource, Long bookingId);
    List<VendorBookingExecution> findByVendor(UserAccount vendor);
}
