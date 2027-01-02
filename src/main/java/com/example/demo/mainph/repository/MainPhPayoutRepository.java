package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhPayout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MainPhPayoutRepository extends JpaRepository<MainPhPayout, Long> {
    Optional<MainPhPayout> findTopByDealIdOrderByRecordedAtDescIdDesc(Long dealId);
    List<MainPhPayout> findByDealIdOrderByRecordedAtDescIdDesc(Long dealId);
}
