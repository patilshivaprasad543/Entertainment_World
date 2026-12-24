package com.example.demo.repository;

import com.example.demo.model.PromotionMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PromotionMessageRepository extends JpaRepository<PromotionMessage, Long> {
    List<PromotionMessage> findByApplicationIdAndThreadTypeOrderByIdAsc(Long applicationId, String threadType);
    List<PromotionMessage> findByApplicationIdOrderByIdAsc(Long applicationId);
}
