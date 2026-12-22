package com.example.demo.model;

import in.sp.main.entity.ArtistProfile;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_confirmations", indexes = {
        @Index(name = "idx_frconf_req", columnList = "face_request_id"),
        @Index(name = "idx_frconf_sp", columnList = "shortlisted_profile_id")
})
public class ProductionConfirmation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "face_request_id", nullable = false)
    private FaceRequest faceRequest;

    @Column(name = "project_id")
    private Long projectId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shortlisted_profile_id", nullable = false)
    private ShortlistedProfile shortlistedProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "character_id", nullable = false)
    private CastingCharacter character;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private ArtistProfile artist;

    @Column(precision = 12, scale = 2)
    private BigDecimal confirmedAdvanceAmount;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false, length = 30)
    private String status = "CONFIRMED"; // CONFIRMED, OFFER_SENT, OFFER_ACCEPTED, OFFER_DECLINED, CANCELLED

    private LocalDateTime sentToCastingAt = LocalDateTime.now();
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public ShortlistedProfile getShortlistedProfile() { return shortlistedProfile; }
    public void setShortlistedProfile(ShortlistedProfile shortlistedProfile) { this.shortlistedProfile = shortlistedProfile; }

    public CastingCharacter getCharacter() { return character; }
    public void setCharacter(CastingCharacter character) { this.character = character; }

    public ArtistProfile getArtist() { return artist; }
    public void setArtist(ArtistProfile artist) { this.artist = artist; }

    public BigDecimal getConfirmedAdvanceAmount() { return confirmedAdvanceAmount; }
    public void setConfirmedAdvanceAmount(BigDecimal confirmedAdvanceAmount) { this.confirmedAdvanceAmount = confirmedAdvanceAmount; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getSentToCastingAt() { return sentToCastingAt; }
    public void setSentToCastingAt(LocalDateTime sentToCastingAt) { this.sentToCastingAt = sentToCastingAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
