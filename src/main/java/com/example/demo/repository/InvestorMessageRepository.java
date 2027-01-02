package com.example.demo.repository;

import com.example.demo.model.InvestorMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestorMessageRepository extends JpaRepository<InvestorMessage, Long> {
    List<InvestorMessage> findByConnectionRequestIdOrderByCreatedAtAscIdAsc(Long connectionRequestId);
}
