package com.example.demo.repository;

import com.example.demo.model.CreditNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CreditNoteRepository extends JpaRepository<CreditNote, Long> {
    Optional<CreditNote> findByRefundId(Long refundId);
    List<CreditNote> findByFaceRequestIdOrderByIdDesc(Long faceRequestId);
    List<CreditNote> findByInvoiceIdOrderByIdDesc(Long invoiceId);

    @Query("SELECT COALESCE(MAX(c.id), 0) FROM CreditNote c")
    long findMaxId();
}
