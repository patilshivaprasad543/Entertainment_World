package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "face_request_characters", indexes = {
        @Index(name = "idx_frc_req", columnList = "face_request_id")
})
public class CastingCharacter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "face_request_id", nullable = false)
    private FaceRequest faceRequest;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(length = 2000)
    private String roleDescription;

    @Column(nullable = false, length = 30)
    private String gender = "Any"; // Male, Female, Any, Non-Binary

    private Integer ageMin = 18;
    private Integer ageMax = 45;

    @Column(length = 180)
    private String language;

    @Column(length = 500)
    private String lookOrSkills;

    @Column(nullable = false)
    private Integer actorsNeeded = 1;

    @Column(precision = 12, scale = 2)
    private BigDecimal budgetPerActor;

    @Column(length = 120)
    private String budgetNote;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRoleDescription() { return roleDescription; }
    public void setRoleDescription(String roleDescription) { this.roleDescription = roleDescription; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public Integer getAgeMin() { return ageMin; }
    public void setAgeMin(Integer ageMin) { this.ageMin = ageMin; }

    public Integer getAgeMax() { return ageMax; }
    public void setAgeMax(Integer ageMax) { this.ageMax = ageMax; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getLookOrSkills() { return lookOrSkills; }
    public void setLookOrSkills(String lookOrSkills) { this.lookOrSkills = lookOrSkills; }

    public Integer getActorsNeeded() { return actorsNeeded; }
    public void setActorsNeeded(Integer actorsNeeded) { this.actorsNeeded = actorsNeeded; }

    public BigDecimal getBudgetPerActor() { return budgetPerActor; }
    public void setBudgetPerActor(BigDecimal budgetPerActor) { this.budgetPerActor = budgetPerActor; }

    public String getBudgetNote() { return budgetNote; }
    public void setBudgetNote(String budgetNote) { this.budgetNote = budgetNote; }
}
