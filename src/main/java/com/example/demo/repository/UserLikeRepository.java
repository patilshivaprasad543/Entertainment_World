package com.example.demo.repository;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserLikeRepository extends JpaRepository<UserLike, Long> {

    Optional<UserLike> findByLikerAndLikedUser(UserAccount liker, UserAccount likedUser);

    List<UserLike> findByLikedUser(UserAccount likedUser);

    long countByLikedUser(UserAccount likedUser);
}
