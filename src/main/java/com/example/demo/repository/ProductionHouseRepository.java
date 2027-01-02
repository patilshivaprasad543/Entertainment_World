package com.example.demo.repository;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductionHouseRepository extends JpaRepository<ProductionHouse, Long> {
    Optional<ProductionHouse> findByUserAccount(UserAccount userAccount);
    Optional<ProductionHouse> findByUserAccountId(Long userAccountId);
    Optional<ProductionHouse> findByOfficialEmailIgnoreCase(String email);
    boolean existsByOfficialEmailIgnoreCase(String email);
    List<ProductionHouse> findAllByOrderBySubmittedAtDescIdDesc();
    long countByVerificationStatusIgnoreCase(String verificationStatus);
    Optional<ProductionHouse> findFirstByMainProductionHouseTrue();
    boolean existsByMainProductionHouseTrue();
}
