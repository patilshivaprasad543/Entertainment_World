package com.example.demo.repository;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserMovieDownloadRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserMovieDownloadRecordRepository extends JpaRepository<UserMovieDownloadRecord, Long> {

    long countByUserAccountAndSubscriptionId(UserAccount userAccount, Long subscriptionId);

    Optional<UserMovieDownloadRecord> findFirstByUserAccountAndSubscriptionIdAndMovieIdAndRemovedFromOfflineFalseOrderByIdDesc(
            UserAccount userAccount,
            Long subscriptionId,
            Long movieId
    );
}
