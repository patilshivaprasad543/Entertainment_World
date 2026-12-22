package com.example.demo.repository;

import com.example.demo.model.TaxSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TaxSettingRepository extends JpaRepository<TaxSetting, Long> {
    Optional<TaxSetting> findBySettingCode(String settingCode);
}
