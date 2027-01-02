package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "story_pitch_requests", indexes = {
        @Index(name = "idx_spr_writer", columnList = "writer_user_id"),
        @Index(name = "idx_spr_ph", columnList = "production_house_id"),
        @Index(name = "idx_spr_status", columnList = "status")
})
public class StoryPitchRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "writer_user_id", nullable = false)
    private Long writerUserId;

    @Column(length = 160)
    private String writerName;

    @Column(length = 180)
    private String writerEmail;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(nullable = false, length = 220)
    private String workingTitle;

    @Column(nullable = false, length = 80)
    private String genre;

    @Column(nullable = false, length = 80)
    private String language;

    @Column(nullable = false, length = 500)
    private String logline;

    @Column(columnDefinition = "TEXT")
    private String shortSynopsis;

    @Column(length = 500)
    private String pitchDeckUrl;

    @Column(length = 260)
    private String pitchDeckFileName;

    @Column(nullable = false, length = 30)
    private String status = "SUBMITTED"; // SUBMITTED, ACCEPTED, DECLINED

    @Column(length = 1000)
    private String declineNote;

    @Column(nullable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getWriterUserId() { return writerUserId; }
    public void setWriterUserId(Long writerUserId) { this.writerUserId = writerUserId; }

    public String getWriterName() { return writerName; }
    public void setWriterName(String writerName) { this.writerName = writerName; }

    public String getWriterEmail() { return writerEmail; }
    public void setWriterEmail(String writerEmail) { this.writerEmail = writerEmail; }

    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }

    public String getWorkingTitle() { return workingTitle; }
    public void setWorkingTitle(String workingTitle) { this.workingTitle = workingTitle; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getLogline() { return logline; }
    public void setLogline(String logline) { this.logline = logline; }

    public String getShortSynopsis() { return shortSynopsis; }
    public void setShortSynopsis(String shortSynopsis) { this.shortSynopsis = shortSynopsis; }

    public String getPitchDeckUrl() { return pitchDeckUrl; }
    public void setPitchDeckUrl(String pitchDeckUrl) { this.pitchDeckUrl = pitchDeckUrl; }

    public String getPitchDeckFileName() { return pitchDeckFileName; }
    public void setPitchDeckFileName(String pitchDeckFileName) { this.pitchDeckFileName = pitchDeckFileName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDeclineNote() { return declineNote; }
    public void setDeclineNote(String declineNote) { this.declineNote = declineNote; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
