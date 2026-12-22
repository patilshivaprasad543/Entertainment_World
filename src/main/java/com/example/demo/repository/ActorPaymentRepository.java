package com.example.demo.repository;

import com.example.demo.model.ActorPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ActorPaymentRepository extends JpaRepository<ActorPayment, Long> {
    List<ActorPayment> findByFaceRequestIdOrderByIdAsc(Long faceRequestId);
    List<ActorPayment> findByPaymentRequestIdOrderByIdAsc(Long paymentRequestId);
    List<ActorPayment> findByCastingCompanyIdOrderByDueAtAscIdDesc(Long castingCompanyId);
    List<ActorPayment> findByArtistIdInOrderByIdDesc(List<Long> artistIds);
    List<ActorPayment> findByStatusIn(List<String> statuses);
    List<ActorPayment> findAllByOrderByIdDesc();
    Optional<ActorPayment> findByShortlistedProfileId(Long shortlistedProfileId);
}
