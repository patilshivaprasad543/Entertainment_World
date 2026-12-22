package com.example.demo.model;

import in.sp.main.entity.ArtistProfile;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "shortlisted_profiles", indexes = {
        @Index(name = "idx_sp_req", columnList = "face_request_id"),
        @Index(name = "idx_sp_char", columnList = "character_id"),
        @Index(name = "idx_sp_shared", columnList = "shared_with_production_house")
})
public class ShortlistedProfile {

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "audition_id")
    private Audition audition;

    @Column(name = "shared_with_production_house", nullable = false)
    private boolean sharedWithProductionHouse = false;

    @Column(length = 1500)
    private String castingNotes;

    @Column(length = 500)
    private String auditionVideoUrl;

    @Column(nullable = false, length = 30)
    private String phDecision = "PENDING"; // PENDING, SELECTED, REJECTED, HOLD, MORE_REQUESTED

    @Column(length = 1500)
    private String phNotes;

    @Column(precision = 12, scale = 2)
    private java.math.BigDecimal agreedAdvanceAmount;

    @Column(precision = 12, scale = 2)
    private java.math.BigDecimal totalFeeAmount;

    private Boolean confirmationSent = false;

    @Column(length = 40)
    private String bookingStatus = "NONE"; // NONE, OFFER_SENT, OFFER_ACCEPTED, OFFER_DECLINED, ADVANCE_PAID, CONFIRMED, DROPPED_OUT, REPLACED, CANCELLED

    private LocalDateTime bookingOfferedAt;
    private LocalDateTime actorRespondedAt;

    @Column(length = 1000)
    private String actorNote;

    private Long replacedFromProfileId;

    @Column(nullable = false, length = 30)
    private String consentStatus = "NOT_REQUESTED"; // NOT_REQUESTED, REQUESTED, ALLOWED, DECLINED

    @Column(nullable = false)
    private boolean contactReleased = false;

    private LocalDateTime contactReleasedAt;

    private Long contactReleasePaymentId;

    private LocalDateTime sharedAt;
    private LocalDateTime decidedAt;
    private LocalDateTime createdAt = LocalDateTime.now();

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

    public Audition getAudition() { return audition; }
    public void setAudition(Audition audition) { this.audition = audition; }

    public boolean isSharedWithProductionHouse() { return sharedWithProductionHouse; }
    public void setSharedWithProductionHouse(boolean sharedWithProductionHouse) { this.sharedWithProductionHouse = sharedWithProductionHouse; }

    public String getCastingNotes() { return castingNotes; }
    public void setCastingNotes(String castingNotes) { this.castingNotes = castingNotes; }

    public String getAuditionVideoUrl() { return auditionVideoUrl; }
    public void setAuditionVideoUrl(String auditionVideoUrl) { this.auditionVideoUrl = auditionVideoUrl; }

    public String getPhDecision() { return phDecision; }
    public void setPhDecision(String phDecision) { this.phDecision = phDecision; }

    public String getPhNotes() { return phNotes; }
    public void setPhNotes(String phNotes) { this.phNotes = phNotes; }

    public java.math.BigDecimal getAgreedAdvanceAmount() { return agreedAdvanceAmount; }
    public void setAgreedAdvanceAmount(java.math.BigDecimal agreedAdvanceAmount) { this.agreedAdvanceAmount = agreedAdvanceAmount; }

    public java.math.BigDecimal getTotalFeeAmount() { return totalFeeAmount; }
    public void setTotalFeeAmount(java.math.BigDecimal totalFeeAmount) { this.totalFeeAmount = totalFeeAmount; }

    public boolean isConfirmationSent() { return Boolean.TRUE.equals(confirmationSent); }
    public void setConfirmationSent(Boolean confirmationSent) { this.confirmationSent = Boolean.TRUE.equals(confirmationSent); }

    public String getBookingStatus() { return bookingStatus == null ? "NONE" : bookingStatus; }
    public void setBookingStatus(String bookingStatus) { this.bookingStatus = bookingStatus; }

    public LocalDateTime getBookingOfferedAt() { return bookingOfferedAt; }
    public void setBookingOfferedAt(LocalDateTime bookingOfferedAt) { this.bookingOfferedAt = bookingOfferedAt; }

    public LocalDateTime getActorRespondedAt() { return actorRespondedAt; }
    public void setActorRespondedAt(LocalDateTime actorRespondedAt) { this.actorRespondedAt = actorRespondedAt; }

    public String getActorNote() { return actorNote; }
    public void setActorNote(String actorNote) { this.actorNote = actorNote; }

    public Long getReplacedFromProfileId() { return replacedFromProfileId; }
    public void setReplacedFromProfileId(Long replacedFromProfileId) { this.replacedFromProfileId = replacedFromProfileId; }

    public String getConsentStatus() { return consentStatus == null ? "NOT_REQUESTED" : consentStatus; }
    public void setConsentStatus(String consentStatus) { this.consentStatus = consentStatus; }

    public boolean isContactReleased() { return contactReleased; }
    public void setContactReleased(boolean contactReleased) { this.contactReleased = contactReleased; }

    public LocalDateTime getContactReleasedAt() { return contactReleasedAt; }
    public void setContactReleasedAt(LocalDateTime contactReleasedAt) { this.contactReleasedAt = contactReleasedAt; }

    public Long getContactReleasePaymentId() { return contactReleasePaymentId; }
    public void setContactReleasePaymentId(Long contactReleasePaymentId) { this.contactReleasePaymentId = contactReleasePaymentId; }

    public LocalDateTime getSharedAt() { return sharedAt; }
    public void setSharedAt(LocalDateTime sharedAt) { this.sharedAt = sharedAt; }

    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
