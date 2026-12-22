package com.example.demo.repository;

import com.example.demo.model.OfferLetter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OfferLetterRepository extends JpaRepository<OfferLetter, Long> {
    Optional<OfferLetter> findByOfferNumber(String offerNumber);
    List<OfferLetter> findByFaceRequestIdOrderByCreatedAtDescIdDesc(Long faceRequestId);
    List<OfferLetter> findByShortlistedProfileIdOrderByVersionDescIdDesc(Long shortlistedProfileId);
    List<OfferLetter> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
    List<OfferLetter> findByCastingCompanyIdOrderByCreatedAtDescIdDesc(Long castingCompanyId);
    List<OfferLetter> findByArtistIdOrderByCreatedAtDescIdDesc(Long artistId);
    List<OfferLetter> findByStatus(String status);
}
