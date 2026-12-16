package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_movie_download_records", indexes = {
        @Index(name = "idx_umdr_user_sub", columnList = "user_account_id, subscription_id")
})
public class UserMovieDownloadRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_account_id", nullable = false)
    private UserAccount userAccount;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "movie_id", nullable = false)
    private Long movieId;

    @Column(length = 220)
    private String movieTitle;

    @Column(nullable = false)
    private boolean removedFromOffline = false;

    @Column(nullable = false)
    private LocalDateTime downloadedAt;

    private LocalDateTime removedAt;

    public UserMovieDownloadRecord() {}

    public Long getId() { return id; }
    public UserAccount getUserAccount() { return userAccount; }
    public void setUserAccount(UserAccount userAccount) { this.userAccount = userAccount; }
    public Long getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(Long subscriptionId) { this.subscriptionId = subscriptionId; }
    public Long getMovieId() { return movieId; }
    public void setMovieId(Long movieId) { this.movieId = movieId; }
    public String getMovieTitle() { return movieTitle; }
    public void setMovieTitle(String movieTitle) { this.movieTitle = movieTitle; }
    public boolean isRemovedFromOffline() { return removedFromOffline; }
    public void setRemovedFromOffline(boolean removedFromOffline) { this.removedFromOffline = removedFromOffline; }
    public LocalDateTime getDownloadedAt() { return downloadedAt; }
    public void setDownloadedAt(LocalDateTime downloadedAt) { this.downloadedAt = downloadedAt; }
    public LocalDateTime getRemovedAt() { return removedAt; }
    public void setRemovedAt(LocalDateTime removedAt) { this.removedAt = removedAt; }
}
