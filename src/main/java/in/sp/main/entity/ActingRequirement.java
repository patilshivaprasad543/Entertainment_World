package in.sp.main.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Character / role requirement published under a Movie Project (CastingProject).
 */
@Entity
@Table(name = "acting_requirements")
public class ActingRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private CastingProject project;

    @Column(nullable = false)
    private Long companyId;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    @Column(nullable = false, length = 160)
    private String characterName;

    @Column(length = 160)
    private String roleTitle;

    @Column(length = 80)
    private String actorType;

    @Column(length = 40)
    private String genderPreference = "Any";

    private int ageMin = 18;
    private int ageMax = 45;

    @Column(length = 120)
    private String language = "Hindi";

    @Column(length = 80)
    private String actingExperience = "Any";

    @Column(length = 500)
    private String requiredSkills;

    @Column(length = 160)
    private String location;

    @Column(precision = 12, scale = 2)
    private BigDecimal remuneration;

    @Column(precision = 12, scale = 2)
    private BigDecimal remunerationMax;

    @Column(length = 50)
    private String remunerationBasis = "Per project";

    private int artistsRequiredCount = 1;

    private LocalDate applicationDeadline;

    @Column(columnDefinition = "TEXT")
    private String referenceMaterialPathsJson;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 30)
    private String status = "PUBLISHED"; // DRAFT, PUBLISHED, CLOSED

    @Column(length = 30)
    private String boardStage = "OPEN"; // OPEN, IN_AUDITION, LOCKED

    @Column(name = "source_character_id")
    private Long sourceCharacterId;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CastingProject getProject() { return project; }
    public void setProject(CastingProject project) { this.project = project; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }

    public String getCharacterName() { return characterName; }
    public void setCharacterName(String characterName) { this.characterName = characterName; }

    public String getRoleTitle() { return roleTitle; }
    public void setRoleTitle(String roleTitle) { this.roleTitle = roleTitle; }

    public String getActorType() { return actorType; }
    public void setActorType(String actorType) { this.actorType = actorType; }

    public String getGenderPreference() { return genderPreference; }
    public void setGenderPreference(String genderPreference) { this.genderPreference = genderPreference; }

    public int getAgeMin() { return ageMin; }
    public void setAgeMin(int ageMin) { this.ageMin = ageMin; }

    public int getAgeMax() { return ageMax; }
    public void setAgeMax(int ageMax) { this.ageMax = ageMax; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getActingExperience() { return actingExperience; }
    public void setActingExperience(String actingExperience) { this.actingExperience = actingExperience; }

    public String getRequiredSkills() { return requiredSkills; }
    public void setRequiredSkills(String requiredSkills) { this.requiredSkills = requiredSkills; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public BigDecimal getRemuneration() { return remuneration; }
    public void setRemuneration(BigDecimal remuneration) { this.remuneration = remuneration; }

    public BigDecimal getRemunerationMax() { return remunerationMax; }
    public void setRemunerationMax(BigDecimal remunerationMax) { this.remunerationMax = remunerationMax; }

    public String getRemunerationBasis() { return remunerationBasis; }
    public void setRemunerationBasis(String remunerationBasis) { this.remunerationBasis = remunerationBasis; }

    public int getArtistsRequiredCount() { return artistsRequiredCount; }
    public void setArtistsRequiredCount(int artistsRequiredCount) { this.artistsRequiredCount = artistsRequiredCount; }

    public LocalDate getApplicationDeadline() { return applicationDeadline; }
    public void setApplicationDeadline(LocalDate applicationDeadline) { this.applicationDeadline = applicationDeadline; }

    public String getReferenceMaterialPathsJson() { return referenceMaterialPathsJson; }
    public void setReferenceMaterialPathsJson(String referenceMaterialPathsJson) { this.referenceMaterialPathsJson = referenceMaterialPathsJson; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getBoardStage() { return boardStage; }
    public void setBoardStage(String boardStage) { this.boardStage = boardStage; }

    public Long getSourceCharacterId() { return sourceCharacterId; }
    public void setSourceCharacterId(Long sourceCharacterId) { this.sourceCharacterId = sourceCharacterId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
