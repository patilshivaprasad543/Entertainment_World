package com.example.demo.model;

import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_audition_invites", indexes = {
        @Index(name = "idx_frai_req", columnList = "face_request_id"),
        @Index(name = "idx_frai_artist", columnList = "artist_id"),
        @Index(name = "idx_frai_status", columnList = "status")
})
public class AuditionInvite {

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
    @JoinColumn(name = "casting_company_id", nullable = false)
    private CastingCompany castingCompany;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private ArtistProfile artist;

    @Column(nullable = false, length = 30)
    private String auditionMode = "SELF_TAPE"; // SELF_TAPE, IN_PERSON

    private LocalDate scheduledDate;

    @Column(length = 40)
    private String scheduledTime;

    @Column(length = 500)
    private String locationOrInstructions;

    @Column(columnDefinition = "TEXT")
    private String inviteMessage;

    @Column(columnDefinition = "TEXT")
    private String characterBriefSnapshot;

    @Column(nullable = false, length = 30)
    private String status = "INVITED"; // INVITED, ACCEPTED, DECLINED, NO_RESPONSE

    @Column(length = 1000)
    private String declineReason;

    @Column(length = 500)
    private String selfTapeVideoUrl;

    private Long auditionId;
    private LocalDateTime respondedAt;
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

    public CastingCompany getCastingCompany() { return castingCompany; }
    public void setCastingCompany(CastingCompany castingCompany) { this.castingCompany = castingCompany; }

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

    public String getInviteMessage() { return inviteMessage; }
    public void setInviteMessage(String inviteMessage) { this.inviteMessage = inviteMessage; }

    public String getCharacterBriefSnapshot() { return characterBriefSnapshot; }
    public void setCharacterBriefSnapshot(String characterBriefSnapshot) { this.characterBriefSnapshot = characterBriefSnapshot; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDeclineReason() { return declineReason; }
    public void setDeclineReason(String declineReason) { this.declineReason = declineReason; }

    public String getSelfTapeVideoUrl() { return selfTapeVideoUrl; }
    public void setSelfTapeVideoUrl(String selfTapeVideoUrl) { this.selfTapeVideoUrl = selfTapeVideoUrl; }

    public Long getAuditionId() { return auditionId; }
    public void setAuditionId(Long auditionId) { this.auditionId = auditionId; }

    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
