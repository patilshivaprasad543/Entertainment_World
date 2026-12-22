package com.example.demo.model;

import in.sp.main.entity.CastingCompany;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_casting_calls", indexes = {
        @Index(name = "idx_frcc_req", columnList = "face_request_id"),
        @Index(name = "idx_frcc_cc", columnList = "casting_company_id"),
        @Index(name = "idx_frcc_status", columnList = "status")
})
public class CastingCallPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "face_request_id", nullable = false)
    private FaceRequest faceRequest;

    @Column(name = "project_id")
    private Long projectId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "casting_company_id", nullable = false)
    private CastingCompany castingCompany;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_house_id", nullable = false)
    private ProductionHouse productionHouse;

    @Column(nullable = false, unique = true, length = 50)
    private String postCode;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(nullable = false, length = 60)
    private String projectType;

    @Column(columnDefinition = "TEXT")
    private String synopsis;

    @Column(length = 180)
    private String language;

    @Column(length = 220)
    private String shootLocation;

    @Column(length = 300)
    private String auditionLocation;

    private LocalDate auditionStartDate;
    private LocalDate auditionEndDate;

    @Column(columnDefinition = "TEXT")
    private String charactersPublicJson; // Public character metadata ONLY (no budget/fees/scripts)

    @Column(columnDefinition = "TEXT")
    private String publicMediaJson; // Only reference files marked Share publicly

    @Column(nullable = false, length = 30)
    private String status = "DRAFT"; // DRAFT, LIVE, PAUSED, CLOSED

    private LocalDateTime publishedAt;
    private LocalDateTime closedAt;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public CastingCompany getCastingCompany() { return castingCompany; }
    public void setCastingCompany(CastingCompany castingCompany) { this.castingCompany = castingCompany; }

    public ProductionHouse getProductionHouse() { return productionHouse; }
    public void setProductionHouse(ProductionHouse productionHouse) { this.productionHouse = productionHouse; }

    public String getPostCode() { return postCode; }
    public void setPostCode(String postCode) { this.postCode = postCode; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getProjectType() { return projectType; }
    public void setProjectType(String projectType) { this.projectType = projectType; }

    public String getSynopsis() { return synopsis; }
    public void setSynopsis(String synopsis) { this.synopsis = synopsis; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getShootLocation() { return shootLocation; }
    public void setShootLocation(String shootLocation) { this.shootLocation = shootLocation; }

    public String getAuditionLocation() { return auditionLocation; }
    public void setAuditionLocation(String auditionLocation) { this.auditionLocation = auditionLocation; }

    public LocalDate getAuditionStartDate() { return auditionStartDate; }
    public void setAuditionStartDate(LocalDate auditionStartDate) { this.auditionStartDate = auditionStartDate; }

    public LocalDate getAuditionEndDate() { return auditionEndDate; }
    public void setAuditionEndDate(LocalDate auditionEndDate) { this.auditionEndDate = auditionEndDate; }

    public String getCharactersPublicJson() { return charactersPublicJson; }
    public void setCharactersPublicJson(String charactersPublicJson) { this.charactersPublicJson = charactersPublicJson; }

    public String getPublicMediaJson() { return publicMediaJson; }
    public void setPublicMediaJson(String publicMediaJson) { this.publicMediaJson = publicMediaJson; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }

    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
