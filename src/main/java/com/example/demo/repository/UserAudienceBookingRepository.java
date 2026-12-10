package com.example.demo.repository;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserAudienceBooking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAudienceBookingRepository extends JpaRepository<UserAudienceBooking, Long> {
    List<UserAudienceBooking> findByUserAccountOrderByIdDesc(UserAccount userAccount);
    Optional<UserAudienceBooking> findByIdAndUserAccount(Long id, UserAccount userAccount);
    List<UserAudienceBooking> findByBookingTypeIgnoreCaseAndTargetId(String bookingType, Long targetId);
}
