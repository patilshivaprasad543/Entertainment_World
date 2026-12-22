package com.example.demo.repository;

import com.example.demo.model.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {
    List<LedgerEntry> findByFaceRequestIdOrderByCreatedAtAscIdAsc(Long faceRequestId);
    List<LedgerEntry> findAllByOrderByCreatedAtDescIdDesc();
}
