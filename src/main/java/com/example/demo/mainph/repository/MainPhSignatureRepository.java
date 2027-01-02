package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhSignature;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MainPhSignatureRepository extends JpaRepository<MainPhSignature, Long> {
    List<MainPhSignature> findByAgreementVersionIdOrderBySignedAtAsc(Long agreementVersionId);
    List<MainPhSignature> findByDealIdOrderBySignedAtAsc(Long dealId);
    boolean existsByAgreementVersionIdAndSignerRole(Long agreementVersionId, String signerRole);
}
