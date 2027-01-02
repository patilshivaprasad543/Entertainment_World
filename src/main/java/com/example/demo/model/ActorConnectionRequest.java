package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "actor_connection_requests", indexes = {
        @Index(name = "idx_acr_ph", columnList = "production_house_id"),
        @Index(name = "idx_acr_artist", columnList = "artist_id"),
        @Index(name = "idx_acr_actor_user", columnList = "actor_user_id"),
        @Index(name = "idx_acr_status", columnList = "status")
})
public class ActorConnectionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "production_project_id")
    private Long productionProjectId;

    @Column(length = 220)
    private String projectTitle;

    @Column(nullable = false, length = 160)
    private String roleName;

    @Column(name = "artist_id", nullable = false)
    private Long artistId;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(length = 180)
    private String actorEmail;

    @Column(length = 160)
    private String actorName;

    @Column(length = 2000)
    private String message;

    @Column(nullable = false, length = 30)
    private String status = "REQUESTED"; // REQUESTED, ACCEPTED, DECLINED, AUDITION_SCHEDULED, SHORTLISTED, HIRED

    @Column(length = 1000)
    private String responseNote;

    // Audition scheduling fields
    @Column(length = 40)
    private String auditionMode; // ONLINE_SPLIT_SCREEN, STUDIO_SLOT

    private LocalDateTime auditionDateTime;

    @Column(length = 500)
    private String auditionLocationOrLink;

    @Column(length = 3000)
    private String scriptInstructions;

    // Link to schedule entry once hired (if created)
    @Column(name = "schedule_item_id")
    private Long scheduleItemId;

    private LocalDateTime hiredAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }

    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }

    public String getProjectTitle() { return projectTitle; }
    public void setProjectTitle(String projectTitle) { this.projectTitle = projectTitle; }

    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }

    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }

    public Long getActorUserId() { return actorUserId; }
    public void setActorUserId(Long actorUserId) { this.actorUserId = actorUserId; }

    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }

    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResponseNote() { return responseNote; }
    public void setResponseNote(String responseNote) { this.responseNote = responseNote; }

    public String getAuditionMode() { return auditionMode; }
    public void setAuditionMode(String auditionMode) { this.auditionMode = auditionMode; }

    public LocalDateTime getAuditionDateTime() { return auditionDateTime; }
    public void setAuditionDateTime(LocalDateTime auditionDateTime) { this.auditionDateTime = auditionDateTime; }

    public String getAuditionLocationOrLink() { return auditionLocationOrLink; }
    public void setAuditionLocationOrLink(String auditionLocationOrLink) { this.auditionLocationOrLink = auditionLocationOrLink; }

    public String getScriptInstructions() { return scriptInstructions; }
    public void setScriptInstructions(String scriptInstructions) { this.scriptInstructions = scriptInstructions; }

    public Long getScheduleItemId() { return scheduleItemId; }
    public void setScheduleItemId(Long scheduleItemId) { this.scheduleItemId = scheduleItemId; }

    public LocalDateTime getHiredAt() { return hiredAt; }
    public void setHiredAt(LocalDateTime hiredAt) { this.hiredAt = hiredAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
