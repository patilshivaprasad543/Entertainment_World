package com.example.demo.repository;

import com.example.demo.model.AgreementTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgreementTemplateRepository extends JpaRepository<AgreementTemplate, Long> {
    List<AgreementTemplate> findAllByOrderByActiveDescVersionDescIdDesc();
    Optional<AgreementTemplate> findFirstByActiveTrueOrderByVersionDescIdDesc();
}
