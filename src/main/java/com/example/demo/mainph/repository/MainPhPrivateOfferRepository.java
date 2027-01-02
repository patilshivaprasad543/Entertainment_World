package com.example.demo.mainph.repository;

import com.example.demo.mainph.entity.MainPhPrivateOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MainPhPrivateOfferRepository extends JpaRepository<MainPhPrivateOffer, Long> {
    List<MainPhPrivateOffer> findByDealIdOrderByCreatedAtDescIdDesc(Long dealId);
}
