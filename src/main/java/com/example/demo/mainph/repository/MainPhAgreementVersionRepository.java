package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhAgreementVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MainPhAgreementVersionRepository extends JpaRepository<MainPhAgreementVersion, Long> {
    List<MainPhAgreementVersion> findByDealIdOrderByVersionNumberDesc(Long dealId);
    Optional<MainPhAgreementVersion> findTopByDealIdOrderByVersionNumberDesc(Long dealId);
    Optional<MainPhAgreementVersion> findByDealIdAndVersionNumber(Long dealId, int versionNumber);
}
