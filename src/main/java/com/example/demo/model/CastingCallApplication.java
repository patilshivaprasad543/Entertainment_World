package com.example.demo.model;

import in.sp.main.entity.ArtistProfile;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_applications", indexes = {
        @Index(name = "idx_frapp_post", columnList = "casting_call_post_id"),
        @Index(name = "idx_frapp_req", columnList = "face_request_id"),
        @Index(name = "idx_frapp_artist", columnList = "artist_id")
})
public class CastingCallApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "casting_call_post_id", nullable = false)
    private CastingCallPost castingCallPost;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "face_request_id", nullable = false)
    private FaceRequest faceRequest;

    @Column(name = "project_id")
    private Long projectId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id")
    private CastingCharacter character;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private ArtistProfile artist;

    @Column(length = 1500)
    private String coverMessage;

    @Column(length = 500)
    private String photoUrlSnapshot;

    @Column(length = 500)
    private String showreelUrlSnapshot;

    @Column(nullable = false, length = 40)
    private String status = "APPLIED"; // APPLIED, SHORTLISTED_FOR_AUDITION, DECLINED

    @Column(length = 1000)
    private String castingNotes;

    private Long linkedAuditionId;
    private LocalDateTime appliedAt = LocalDateTime.now();
    private LocalDateTime reviewedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CastingCallPost getCastingCallPost() { return castingCallPost; }
    public void setCastingCallPost(CastingCallPost castingCallPost) { this.castingCallPost = castingCallPost; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public CastingCharacter getCharacter() { return character; }
    public void setCharacter(CastingCharacter character) { this.character = character; }

    public ArtistProfile getArtist() { return artist; }
    public void setArtist(ArtistProfile artist) { this.artist = artist; }

    public String getCoverMessage() { return coverMessage; }
    public void setCoverMessage(String coverMessage) { this.coverMessage = coverMessage; }

    public String getPhotoUrlSnapshot() { return photoUrlSnapshot; }
    public void setPhotoUrlSnapshot(String photoUrlSnapshot) { this.photoUrlSnapshot = photoUrlSnapshot; }

    public String getShowreelUrlSnapshot() { return showreelUrlSnapshot; }
    public void setShowreelUrlSnapshot(String showreelUrlSnapshot) { this.showreelUrlSnapshot = showreelUrlSnapshot; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCastingNotes() { return castingNotes; }
    public void setCastingNotes(String castingNotes) { this.castingNotes = castingNotes; }

    public Long getLinkedAuditionId() { return linkedAuditionId; }
    public void setLinkedAuditionId(Long linkedAuditionId) { this.linkedAuditionId = linkedAuditionId; }

    public LocalDateTime getAppliedAt() { return appliedAt; }
    public void setAppliedAt(LocalDateTime appliedAt) { this.appliedAt = appliedAt; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
}
