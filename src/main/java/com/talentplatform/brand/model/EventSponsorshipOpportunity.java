package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "event_sponsorship_opportunities", indexes = {
        @Index(name = "idx_eso_code", columnList = "opportunityCode"),
        @Index(name = "idx_eso_org_email", columnList = "eventCompanyEmail"),
        @Index(name = "idx_eso_city", columnList = "city")
})
public class EventSponsorshipOpportunity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String opportunityCode;

    @Column(nullable = false, length = 180)
    private String eventCompanyName;

    @Column(nullable = false, length = 180)
    private String eventCompanyEmail;

    @Column(nullable = false, length = 200)
    private String eventTitle;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(nullable = false, length = 120)
    private String city;

    @Column(length = 180)
    private String venueLocality;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer expectedFootfall;

    @Column(length = 1200)
    private String description;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String tiersJson;

    @Column(nullable = false, length = 30)
    private String status = "OPEN";

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public EventSponsorshipOpportunity() {
    }

    public Long getId() { return id; }

    public String getOpportunityCode() { return opportunityCode; }
    public void setOpportunityCode(String opportunityCode) { this.opportunityCode = opportunityCode; }

    public String getEventCompanyName() { return eventCompanyName; }
    public void setEventCompanyName(String eventCompanyName) { this.eventCompanyName = eventCompanyName; }

    public String getEventCompanyEmail() { return eventCompanyEmail; }
    public void setEventCompanyEmail(String eventCompanyEmail) { this.eventCompanyEmail = eventCompanyEmail; }

    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getVenueLocality() { return venueLocality; }
    public void setVenueLocality(String venueLocality) { this.venueLocality = venueLocality; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public Integer getExpectedFootfall() { return expectedFootfall; }
    public void setExpectedFootfall(Integer expectedFootfall) { this.expectedFootfall = expectedFootfall; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getTiersJson() { return tiersJson; }
    public void setTiersJson(String tiersJson) { this.tiersJson = tiersJson; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
