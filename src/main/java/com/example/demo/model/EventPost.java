package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "organizer_event_posts")
public class EventPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "organizer_account_id", nullable = false)
    private UserAccount organizer;

    @Column(length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(length = 30)
    private String postType = "ANNOUNCEMENT"; // ANNOUNCEMENT, UPDATE, PHOTO, VIDEO

    @Column(length = 40)
    private String category = "PROMOTIONAL";

    @Column(length = 200)
    private String targetDashboards = "ALL";

    @Column(length = 100)
    private String city;

    private LocalDate eventDate;

    @Column(length = 80)
    private String ctaLabel;

    @Column(length = 255)
    private String ctaLink;

    @Column(length = 255)
    private String tags;

    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean pinned = false;

    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean broadcasted = false;

    @Column(nullable = false, columnDefinition = "INT DEFAULT 0")
    private int notifiedCount = 0;

    @Column(length = 255)
    private String mediaFileName;

    @Column(length = 255)
    private String backgroundImageFileName;

    @Column(nullable = false, columnDefinition = "INT DEFAULT 0")
    private int ratingSum = 0;

    @Column(nullable = false, columnDefinition = "INT DEFAULT 0")
    private int ratingCount = 0;

    @Column(nullable = false, columnDefinition = "INT DEFAULT 0")
    private int viewsCount = 0;

    private int likesCount = 0;

    @Column(length = 2000)
    private String commentsLog;

    @Column(length = 2000)
    private String likedUserIds;

    @Column(length = 2000)
    private String commentedUserIds;

    @Column(length = 2000)
    private String ratedUserIds;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public EventPost() {}

    public Long getId() { return id; }
    public UserAccount getOrganizer() { return organizer; }
    public void setOrganizer(UserAccount organizer) { this.organizer = organizer; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPostType() { return postType; }
    public void setPostType(String postType) { this.postType = postType; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getTargetDashboards() { return targetDashboards; }
    public void setTargetDashboards(String targetDashboards) { this.targetDashboards = targetDashboards; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getCtaLabel() { return ctaLabel; }
    public void setCtaLabel(String ctaLabel) { this.ctaLabel = ctaLabel; }
    public String getCtaLink() { return ctaLink; }
    public void setCtaLink(String ctaLink) { this.ctaLink = ctaLink; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public boolean isPinned() { return pinned; }
    public void setPinned(boolean pinned) { this.pinned = pinned; }
    public boolean isBroadcasted() { return broadcasted; }
    public void setBroadcasted(boolean broadcasted) { this.broadcasted = broadcasted; }
    public int getNotifiedCount() { return notifiedCount; }
    public void setNotifiedCount(int notifiedCount) { this.notifiedCount = notifiedCount; }
    public String getMediaFileName() { return mediaFileName; }
    public void setMediaFileName(String mediaFileName) { this.mediaFileName = mediaFileName; }
    public String getBackgroundImageFileName() { return backgroundImageFileName; }
    public void setBackgroundImageFileName(String backgroundImageFileName) { this.backgroundImageFileName = backgroundImageFileName; }
    public int getRatingSum() { return ratingSum; }
    public void setRatingSum(int ratingSum) { this.ratingSum = ratingSum; }
    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }
    public int getViewsCount() { return viewsCount; }
    public void setViewsCount(int viewsCount) { this.viewsCount = viewsCount; }
    public int getLikesCount() { return likesCount; }
    public void setLikesCount(int likesCount) { this.likesCount = likesCount; }
    public String getCommentsLog() { return commentsLog; }
    public void setCommentsLog(String commentsLog) { this.commentsLog = commentsLog; }
    public String getLikedUserIds() { return likedUserIds; }
    public void setLikedUserIds(String likedUserIds) { this.likedUserIds = likedUserIds; }
    public String getCommentedUserIds() { return commentedUserIds; }
    public void setCommentedUserIds(String commentedUserIds) { this.commentedUserIds = commentedUserIds; }
    public String getRatedUserIds() { return ratedUserIds; }
    public void setRatedUserIds(String ratedUserIds) { this.ratedUserIds = ratedUserIds; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
