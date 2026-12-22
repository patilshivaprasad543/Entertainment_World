package com.example.demo.repository;

import com.example.demo.model.BookingOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingOfferRepository extends JpaRepository<BookingOffer, Long> {
    List<BookingOffer> findByFaceRequestIdOrderBySentAtDescIdDesc(Long faceRequestId);
    List<BookingOffer> findByArtistIdInOrderBySentAtDescIdDesc(List<Long> artistIds);
    Optional<BookingOffer> findByIdAndArtistIdIn(Long id, List<Long> artistIds);
    Optional<BookingOffer> findFirstByShortlistedProfileIdOrderByIdDesc(Long shortlistedProfileId);
    Optional<BookingOffer> findByIdAndFaceRequestId(Long id, Long faceRequestId);
}
