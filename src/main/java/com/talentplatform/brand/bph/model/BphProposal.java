package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_proposals", indexes = {
        @Index(name = "idx_bph_prop_req", columnList = "request_id"),
        @Index(name = "idx_bph_prop_ph", columnList = "production_house_id")
})
public class BphProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(length = 200)
    private String productionHouseName;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String conceptDescription;

    @Column(precision = 14, scale = 2, nullable = false)
    private BigDecimal quotation;

    @Column(length = 250)
    private String timeline;

    @Column(columnDefinition = "TEXT")
    private String teamDetails;

    @Column(columnDefinition = "TEXT")
    private String pastWorkLinksJson;

    @Column(nullable = false)
    private Integer revisionsIncluded = 2;

    private LocalDate validityDate;

    @Column(precision = 14, scale = 2)
    private BigDecimal counterQuotation;

    @Column(length = 1000)
    private String counterNote;

    @Column(nullable = false)
    private boolean shortlisted = false;

    @Column(nullable = false, length = 30)
    private String status = "SUBMITTED"; // SUBMITTED | SHORTLISTED | IN_NEGOTIATION | COUNTER_OFFERED | ACCEPTED | DECLINED

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public String getProductionHouseName() { return productionHouseName; }
    public void setProductionHouseName(String productionHouseName) { this.productionHouseName = productionHouseName; }
    public String getConceptDescription() { return conceptDescription; }
    public void setConceptDescription(String conceptDescription) { this.conceptDescription = conceptDescription; }
    public BigDecimal getQuotation() { return quotation; }
    public void setQuotation(BigDecimal quotation) { this.quotation = quotation; }
    public String getTimeline() { return timeline; }
    public void setTimeline(String timeline) { this.timeline = timeline; }
    public String getTeamDetails() { return teamDetails; }
    public void setTeamDetails(String teamDetails) { this.teamDetails = teamDetails; }
    public String getPastWorkLinksJson() { return pastWorkLinksJson; }
    public void setPastWorkLinksJson(String pastWorkLinksJson) { this.pastWorkLinksJson = pastWorkLinksJson; }
    public Integer getRevisionsIncluded() { return revisionsIncluded; }
    public void setRevisionsIncluded(Integer revisionsIncluded) { this.revisionsIncluded = revisionsIncluded; }
    public LocalDate getValidityDate() { return validityDate; }
    public void setValidityDate(LocalDate validityDate) { this.validityDate = validityDate; }
    public BigDecimal getCounterQuotation() { return counterQuotation; }
    public void setCounterQuotation(BigDecimal counterQuotation) { this.counterQuotation = counterQuotation; }
    public String getCounterNote() { return counterNote; }
    public void setCounterNote(String counterNote) { this.counterNote = counterNote; }
    public boolean isShortlisted() { return shortlisted; }
    public void setShortlisted(boolean shortlisted) { this.shortlisted = shortlisted; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
