package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhAgreementTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MainPhAgreementTemplateRepository extends JpaRepository<MainPhAgreementTemplate, Long> {
    Optional<MainPhAgreementTemplate> findFirstByActiveTrueOrderByUpdatedAtDescIdDesc();
}
