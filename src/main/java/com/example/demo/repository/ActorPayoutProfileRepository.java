package com.example.demo.repository;

import com.example.demo.model.ActorPayoutProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ActorPayoutProfileRepository extends JpaRepository<ActorPayoutProfile, Long> {
    Optional<ActorPayoutProfile> findByArtistId(Long artistId);
    List<ActorPayoutProfile> findByArtistIdIn(List<Long> artistIds);
    Optional<ActorPayoutProfile> findByUserAccountId(Long userAccountId);
}
