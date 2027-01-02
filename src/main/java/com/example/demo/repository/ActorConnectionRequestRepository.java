package com.example.demo.repository;

import com.example.demo.model.ActorConnectionRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ActorConnectionRequestRepository extends JpaRepository<ActorConnectionRequest, Long> {
    List<ActorConnectionRequest> findByProductionHouseIdOrderByUpdatedAtDescIdDesc(Long productionHouseId);
    List<ActorConnectionRequest> findByActorUserIdOrderByUpdatedAtDescIdDesc(Long actorUserId);
    List<ActorConnectionRequest> findByActorEmailIgnoreCaseOrderByUpdatedAtDescIdDesc(String actorEmail);
    List<ActorConnectionRequest> findByProductionHouseIdAndStatusIgnoreCaseOrderByUpdatedAtDescIdDesc(Long productionHouseId, String status);
    Optional<ActorConnectionRequest> findByIdAndProductionHouseId(Long id, Long productionHouseId);
}
