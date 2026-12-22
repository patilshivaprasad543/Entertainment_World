package com.example.demo.repository;

import com.example.demo.model.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    Optional<Invoice> findByPaymentRequestId(Long paymentRequestId);
    Optional<Invoice> findByInvoiceNumberIgnoreCase(String invoiceNumber);
    List<Invoice> findByFaceRequestIdOrderByIdDesc(Long faceRequestId);
    List<Invoice> findByProductionHouseIdOrderByIssuedAtDescIdDesc(Long productionHouseId);
    List<Invoice> findAllByOrderByIdDesc();

    @Query("SELECT COALESCE(MAX(i.sequenceNo), 0) FROM Invoice i")
    long findMaxSequenceNo();
}
