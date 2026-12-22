package com.example.demo.model;

import in.sp.main.entity.ArtistProfile;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_auditions", indexes = {
        @Index(name = "idx_fra_req", columnList = "face_request_id"),
        @Index(name = "idx_fra_char", columnList = "character_id"),
        @Index(name = "idx_fra_artist", columnList = "artist_id")
})
public class Audition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "face_request_id", nullable = false)
    private FaceRequest faceRequest;

    @Column(name = "project_id")
    private Long projectId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "character_id", nullable = false)
    private CastingCharacter character;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private ArtistProfile artist;

    @Column(nullable = false, length = 30)
    private String auditionMode = "SELF_TAPE"; // IN_PERSON, SELF_TAPE

    private LocalDate scheduledDate;

    @Column(length = 40)
    private String scheduledTime;

    @Column(length = 500)
    private String locationOrInstructions;

    @Column(length = 500)
    private String selfTapeVideoUrl;

    @Column(nullable = false, length = 30)
    private String status = "INVITED"; // INVITED, SUBMITTED, COMPLETED, NO_SHOW

    private Integer rating; // 1 to 5

    @Column(length = 1500)
    private String notes;

    private Long auditionInviteId;

    private Long applicationId;

    @Column(length = 1000)
    private String actorResponseNote;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public CastingCharacter getCharacter() { return character; }
    public void setCharacter(CastingCharacter character) { this.character = character; }

    public ArtistProfile getArtist() { return artist; }
    public void setArtist(ArtistProfile artist) { this.artist = artist; }

    public String getAuditionMode() { return auditionMode; }
    public void setAuditionMode(String auditionMode) { this.auditionMode = auditionMode; }

    public LocalDate getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(LocalDate scheduledDate) { this.scheduledDate = scheduledDate; }

    public String getScheduledTime() { return scheduledTime; }
    public void setScheduledTime(String scheduledTime) { this.scheduledTime = scheduledTime; }

    public String getLocationOrInstructions() { return locationOrInstructions; }
    public void setLocationOrInstructions(String locationOrInstructions) { this.locationOrInstructions = locationOrInstructions; }

    public String getSelfTapeVideoUrl() { return selfTapeVideoUrl; }
    public void setSelfTapeVideoUrl(String selfTapeVideoUrl) { this.selfTapeVideoUrl = selfTapeVideoUrl; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Long getAuditionInviteId() { return auditionInviteId; }
    public void setAuditionInviteId(Long auditionInviteId) { this.auditionInviteId = auditionInviteId; }

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

    public String getActorResponseNote() { return actorResponseNote; }
    public void setActorResponseNote(String actorResponseNote) { this.actorResponseNote = actorResponseNote; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
