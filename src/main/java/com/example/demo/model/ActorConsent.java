package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_actor_consents", indexes = {
        @Index(name = "idx_frac_req", columnList = "face_request_id"),
        @Index(name = "idx_frac_sp", columnList = "shortlisted_profile_id"),
        @Index(name = "idx_frac_artist", columnList = "artist_id"),
        @Index(name = "idx_frac_status", columnList = "status")
})
public class ActorConsent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "shortlisted_profile_id", nullable = false, unique = true)
    private Long shortlistedProfileId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "casting_company_id", nullable = false)
    private Long castingCompanyId;

    @Column(name = "artist_id", nullable = false)
    private Long artistId;

    @Column(name = "character_id")
    private Long characterId;

    @Column(length = 160)
    private String actorName;

    @Column(length = 160)
    private String characterName;

    @Column(length = 220)
    private String projectName;

    @Column(length = 200)
    private String productionHouseName;

    @Column(nullable = false, length = 30)
    private String status = "REQUESTED"; // REQUESTED, ALLOWED, DECLINED

    @Column(length = 1000)
    private String actorNote;

    @Column(nullable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    private LocalDateTime respondedAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getShortlistedProfileId() { return shortlistedProfileId; }
    public void setShortlistedProfileId(Long shortlistedProfileId) { this.shortlistedProfileId = shortlistedProfileId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }
    public Long getCharacterId() { return characterId; }
    public void setCharacterId(Long characterId) { this.characterId = characterId; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getCharacterName() { return characterName; }
    public void setCharacterName(String characterName) { this.characterName = characterName; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getProductionHouseName() { return productionHouseName; }
    public void setProductionHouseName(String productionHouseName) { this.productionHouseName = productionHouseName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getActorNote() { return actorNote; }
    public void setActorNote(String actorNote) { this.actorNote = actorNote; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
