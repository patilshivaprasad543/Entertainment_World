package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhDealMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MainPhDealMessageRepository extends JpaRepository<MainPhDealMessage, Long> {
    List<MainPhDealMessage> findByDealIdOrderByCreatedAtAscIdAsc(Long dealId);
}
