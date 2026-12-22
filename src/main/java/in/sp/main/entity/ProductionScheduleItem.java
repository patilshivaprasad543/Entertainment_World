package in.sp.main.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Shooting schedule & location entry for a Movie Project, including crew notes
 * and a Many-to-Many assignment of Artists.
 */
@Entity
@Table(name = "production_schedule_items")
public class ProductionScheduleItem {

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

    @Column(nullable = false)
    private LocalDate scheduleDate;

    @Column(length = 30)
    private String callTime = "07:00 AM";

    @Column(length = 30)
    private String wrapTime = "07:00 PM";

    @Column(nullable = false, length = 200)
    private String locationName;

    @Column(length = 300)
    private String locationAddress;

    @Column(nullable = false, length = 200)
    private String sceneTitle;

    @Column(columnDefinition = "TEXT")
    private String sceneNotes;

    @Column(length = 500)
    private String crewNotes;

    @ManyToMany
    @JoinTable(
            name = "production_schedule_artists",
            joinColumns = @JoinColumn(name = "schedule_item_id"),
            inverseJoinColumns = @JoinColumn(name = "artist_id")
    )
    private List<ArtistProfile> assignedArtists = new ArrayList<>();

    @Column(length = 500)
    private String artistAvailabilitySummary;

    @Column(nullable = false, length = 30)
    private String status = "SCHEDULED"; // SCHEDULED, IN_PROGRESS, COMPLETED, DELAYED, CANCELLED

    private int completionPercentage = 0;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CastingProject getProject() { return project; }
    public void setProject(CastingProject project) { this.project = project; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }

    public LocalDate getScheduleDate() { return scheduleDate; }
    public void setScheduleDate(LocalDate scheduleDate) { this.scheduleDate = scheduleDate; }

    public String getCallTime() { return callTime; }
    public void setCallTime(String callTime) { this.callTime = callTime; }

    public String getWrapTime() { return wrapTime; }
    public void setWrapTime(String wrapTime) { this.wrapTime = wrapTime; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    public String getLocationAddress() { return locationAddress; }
    public void setLocationAddress(String locationAddress) { this.locationAddress = locationAddress; }

    public String getSceneTitle() { return sceneTitle; }
    public void setSceneTitle(String sceneTitle) { this.sceneTitle = sceneTitle; }

    public String getSceneNotes() { return sceneNotes; }
    public void setSceneNotes(String sceneNotes) { this.sceneNotes = sceneNotes; }

    public String getCrewNotes() { return crewNotes; }
    public void setCrewNotes(String crewNotes) { this.crewNotes = crewNotes; }

    public List<ArtistProfile> getAssignedArtists() { return assignedArtists; }
    public void setAssignedArtists(List<ArtistProfile> assignedArtists) { this.assignedArtists = assignedArtists; }

    public String getArtistAvailabilitySummary() { return artistAvailabilitySummary; }
    public void setArtistAvailabilitySummary(String artistAvailabilitySummary) { this.artistAvailabilitySummary = artistAvailabilitySummary; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getCompletionPercentage() { return completionPercentage; }
    public void setCompletionPercentage(int completionPercentage) { this.completionPercentage = completionPercentage; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
