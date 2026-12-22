package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_shoot_attendance", indexes = {
        @Index(name = "idx_frsa_req", columnList = "face_request_id"),
        @Index(name = "idx_frsa_sp", columnList = "shortlisted_profile_id"),
        @Index(name = "idx_frsa_artist", columnList = "artist_id"),
        @Index(name = "idx_frsa_sched", columnList = "schedule_item_id")
})
public class ShootAttendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "shortlisted_profile_id", nullable = false)
    private Long shortlistedProfileId;

    @Column(name = "offer_letter_id")
    private Long offerLetterId;

    @Column(name = "schedule_item_id")
    private Long scheduleItemId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "casting_company_id", nullable = false)
    private Long castingCompanyId;

    @Column(name = "artist_id", nullable = false)
    private Long artistId;

    @Column(length = 160)
    private String actorName;

    @Column(length = 160)
    private String roleName;

    @Column(length = 220)
    private String projectName;

    private LocalDate shootDate;

    @Column(length = 220)
    private String location;

    @Column(length = 60)
    private String callTime;

    @Column(nullable = false)
    private boolean actorConfirmedSchedule = false;

    private LocalDateTime actorConfirmedAt;

    @Column(nullable = false, length = 30)
    private String attendanceStatus = "SCHEDULED"; // SCHEDULED, JOINED, ABSENT

    @Column(nullable = false, length = 30)
    private String bookingStage = "SCHEDULED"; // SCHEDULED, SHOOTING, COMPLETED

    @Column(length = 1000)
    private String notes;

    private LocalDateTime markedAt;

    @Column(length = 160)
    private String markedBy;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getShortlistedProfileId() { return shortlistedProfileId; }
    public void setShortlistedProfileId(Long shortlistedProfileId) { this.shortlistedProfileId = shortlistedProfileId; }
    public Long getOfferLetterId() { return offerLetterId; }
    public void setOfferLetterId(Long offerLetterId) { this.offerLetterId = offerLetterId; }
    public Long getScheduleItemId() { return scheduleItemId; }
    public void setScheduleItemId(Long scheduleItemId) { this.scheduleItemId = scheduleItemId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public LocalDate getShootDate() { return shootDate; }
    public void setShootDate(LocalDate shootDate) { this.shootDate = shootDate; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getCallTime() { return callTime; }
    public void setCallTime(String callTime) { this.callTime = callTime; }
    public boolean isActorConfirmedSchedule() { return actorConfirmedSchedule; }
    public void setActorConfirmedSchedule(boolean actorConfirmedSchedule) { this.actorConfirmedSchedule = actorConfirmedSchedule; }
    public LocalDateTime getActorConfirmedAt() { return actorConfirmedAt; }
    public void setActorConfirmedAt(LocalDateTime actorConfirmedAt) { this.actorConfirmedAt = actorConfirmedAt; }
    public String getAttendanceStatus() { return attendanceStatus; }
    public void setAttendanceStatus(String attendanceStatus) { this.attendanceStatus = attendanceStatus; }
    public String getBookingStage() { return bookingStage; }
    public void setBookingStage(String bookingStage) { this.bookingStage = bookingStage; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getMarkedAt() { return markedAt; }
    public void setMarkedAt(LocalDateTime markedAt) { this.markedAt = markedAt; }
    public String getMarkedBy() { return markedBy; }
    public void setMarkedBy(String markedBy) { this.markedBy = markedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
