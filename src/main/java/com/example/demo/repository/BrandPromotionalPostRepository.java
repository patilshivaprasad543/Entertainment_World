package com.example.demo.repository;

import com.example.demo.model.BrandPromotionalPost;
import com.example.demo.model.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface BrandPromotionalPostRepository extends JpaRepository<BrandPromotionalPost, Long> {
    List<BrandPromotionalPost> findByBrandOrderByCreatedAtDescIdDesc(UserAccount brand);
    List<BrandPromotionalPost> findByStatusOrderByCreatedAtDescIdDesc(String status);
    List<BrandPromotionalPost> findByOfferEndDateBefore(LocalDate date);
}
