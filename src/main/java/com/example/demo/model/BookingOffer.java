package com.example.demo.model;

import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_booking_offers", indexes = {
        @Index(name = "idx_frbo_req", columnList = "face_request_id"),
        @Index(name = "idx_frbo_artist", columnList = "artist_id"),
        @Index(name = "idx_frbo_sp", columnList = "shortlisted_profile_id")
})
public class BookingOffer {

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
    @JoinColumn(name = "confirmation_id", nullable = false)
    private ProductionConfirmation confirmation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "character_id", nullable = false)
    private CastingCharacter character;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "casting_company_id", nullable = false)
    private CastingCompany castingCompany;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private ArtistProfile artist;

    @Column(nullable = false, length = 180)
    private String roleName;

    private LocalDate shootStartDate;
    private LocalDate shootEndDate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalFeeAmount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal advanceAmount;

    @Column(columnDefinition = "TEXT")
    private String termsNote;

    @Column(nullable = false, length = 30)
    private String status = "OFFER_SENT"; // OFFER_SENT, ACCEPTED, DECLINED, ADVANCE_PAID, CONFIRMED, CANCELLED

    @Column(length = 1000)
    private String actorResponseNote;

    private LocalDateTime sentAt = LocalDateTime.now();
    private LocalDateTime respondedAt;
    private LocalDateTime confirmedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public ShortlistedProfile getShortlistedProfile() { return shortlistedProfile; }
    public void setShortlistedProfile(ShortlistedProfile shortlistedProfile) { this.shortlistedProfile = shortlistedProfile; }

    public ProductionConfirmation getConfirmation() { return confirmation; }
    public void setConfirmation(ProductionConfirmation confirmation) { this.confirmation = confirmation; }

    public CastingCharacter getCharacter() { return character; }
    public void setCharacter(CastingCharacter character) { this.character = character; }

    public CastingCompany getCastingCompany() { return castingCompany; }
    public void setCastingCompany(CastingCompany castingCompany) { this.castingCompany = castingCompany; }

    public ArtistProfile getArtist() { return artist; }
    public void setArtist(ArtistProfile artist) { this.artist = artist; }

    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }

    public LocalDate getShootStartDate() { return shootStartDate; }
    public void setShootStartDate(LocalDate shootStartDate) { this.shootStartDate = shootStartDate; }

    public LocalDate getShootEndDate() { return shootEndDate; }
    public void setShootEndDate(LocalDate shootEndDate) { this.shootEndDate = shootEndDate; }

    public BigDecimal getTotalFeeAmount() { return totalFeeAmount; }
    public void setTotalFeeAmount(BigDecimal totalFeeAmount) { this.totalFeeAmount = totalFeeAmount; }

    public BigDecimal getAdvanceAmount() { return advanceAmount; }
    public void setAdvanceAmount(BigDecimal advanceAmount) { this.advanceAmount = advanceAmount; }

    public String getTermsNote() { return termsNote; }
    public void setTermsNote(String termsNote) { this.termsNote = termsNote; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getActorResponseNote() { return actorResponseNote; }
    public void setActorResponseNote(String actorResponseNote) { this.actorResponseNote = actorResponseNote; }

    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }

    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }

    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
}
