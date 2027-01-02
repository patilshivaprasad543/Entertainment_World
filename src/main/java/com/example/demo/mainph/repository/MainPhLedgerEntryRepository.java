package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MainPhLedgerEntryRepository extends JpaRepository<MainPhLedgerEntry, Long> {
    List<MainPhLedgerEntry> findByDealIdOrderByEntryDateAscIdAsc(Long dealId);
}
