package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "production_projects", indexes = {
        @Index(name = "idx_pproj_ph", columnList = "production_house_id"),
        @Index(name = "idx_pproj_approval", columnList = "fundraising_approval_status")
})
public class ProductionProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_house_id", nullable = false)
    private ProductionHouse productionHouse;

    @Column(nullable = false, length = 220)
    private String projectTitle;

    @Column(nullable = false, length = 80)
    private String projectType = "Feature Film";

    @Column(length = 80)
    private String genre = "Drama";

    @Column(length = 120)
    private String projectLanguage = "Hindi";

    @Column(length = 60)
    private String productionStage = "Pre-production";

    @Column(columnDefinition = "TEXT")
    private String logline;

    @Column(columnDefinition = "TEXT")
    private String projectDetails;

    @Column(length = 500)
    private String posterUrl;

    @Column(length = 500)
    private String trailerUrl;

    @Column(precision = 15, scale = 2)
    private BigDecimal totalEstimatedBudget = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    private BigDecimal fundingGoal = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    private BigDecimal alreadyRaisedAmount = BigDecimal.ZERO;

    private LocalDate fundingDeadline;

    @Column(length = 1000)
    private String expectedReturns;

    @Column(length = 1000)
    private String proposedTerms;

    @Column(columnDefinition = "TEXT")
    private String investmentProposal;

    @Column(columnDefinition = "TEXT")
    private String lineItemBudgetJson;

    @Column(name = "fundraising_approval_status", nullable = false, length = 30)
    private String fundraisingApprovalStatus = "DRAFT"; // DRAFT, PENDING_APPROVAL, APPROVED, REJECTED

    @Column(nullable = false)
    private boolean openForInvestment = false;

    @Column(nullable = false)
    private boolean promotedForInvestors = false;

    // Optional Brand Sponsorship fields
    @Column(nullable = false)
    private boolean openForBrandSponsorship = false;

    @Column(length = 80)
    private String sponsorshipTier;

    @Column(precision = 15, scale = 2)
    private BigDecimal sponsorshipTargetBudget;

    @Column(length = 1200)
    private String productPlacementOpportunity;

    private Long pitchedBrandId;

    @Column(length = 200)
    private String pitchedBrandName;

    @Column(length = 120)
    private String directorName;

    @Column(length = 120)
    private String producerName;

    private LocalDate shootingStartDate;

    @Column(length = 160)
    private String expectedTimeline;

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE"; // ACTIVE, PAUSED, CLOSED, COMPLETED

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ProductionHouse getProductionHouse() { return productionHouse; }
    public void setProductionHouse(ProductionHouse productionHouse) { this.productionHouse = productionHouse; }

    public String getProjectTitle() { return projectTitle; }
    public void setProjectTitle(String projectTitle) { this.projectTitle = projectTitle; }

    public String getProjectType() { return projectType; }
    public void setProjectType(String projectType) { this.projectType = projectType; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    public String getProjectLanguage() { return projectLanguage; }
    public void setProjectLanguage(String projectLanguage) { this.projectLanguage = projectLanguage; }

    public String getProductionStage() { return productionStage; }
    public void setProductionStage(String productionStage) { this.productionStage = productionStage; }

    public String getLogline() { return logline; }
    public void setLogline(String logline) { this.logline = logline; }

    public String getProjectDetails() { return projectDetails; }
    public void setProjectDetails(String projectDetails) { this.projectDetails = projectDetails; }

    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }

    public String getTrailerUrl() { return trailerUrl; }
    public void setTrailerUrl(String trailerUrl) { this.trailerUrl = trailerUrl; }

    public BigDecimal getTotalEstimatedBudget() { return totalEstimatedBudget; }
    public void setTotalEstimatedBudget(BigDecimal totalEstimatedBudget) { this.totalEstimatedBudget = totalEstimatedBudget; }

    public BigDecimal getFundingGoal() { return fundingGoal; }
    public void setFundingGoal(BigDecimal fundingGoal) { this.fundingGoal = fundingGoal; }

    public BigDecimal getAlreadyRaisedAmount() { return alreadyRaisedAmount; }
    public void setAlreadyRaisedAmount(BigDecimal alreadyRaisedAmount) { this.alreadyRaisedAmount = alreadyRaisedAmount; }

    public LocalDate getFundingDeadline() { return fundingDeadline; }
    public void setFundingDeadline(LocalDate fundingDeadline) { this.fundingDeadline = fundingDeadline; }

    public String getExpectedReturns() { return expectedReturns; }
    public void setExpectedReturns(String expectedReturns) { this.expectedReturns = expectedReturns; }

    public String getProposedTerms() { return proposedTerms; }
    public void setProposedTerms(String proposedTerms) { this.proposedTerms = proposedTerms; }

    public String getInvestmentProposal() { return investmentProposal; }
    public void setInvestmentProposal(String investmentProposal) { this.investmentProposal = investmentProposal; }

    public String getLineItemBudgetJson() { return lineItemBudgetJson; }
    public void setLineItemBudgetJson(String lineItemBudgetJson) { this.lineItemBudgetJson = lineItemBudgetJson; }

    public String getFundraisingApprovalStatus() { return fundraisingApprovalStatus; }
    public void setFundraisingApprovalStatus(String fundraisingApprovalStatus) { this.fundraisingApprovalStatus = fundraisingApprovalStatus; }

    public boolean isOpenForInvestment() { return openForInvestment; }
    public void setOpenForInvestment(boolean openForInvestment) { this.openForInvestment = openForInvestment; }

    public boolean isPromotedForInvestors() { return promotedForInvestors; }
    public void setPromotedForInvestors(boolean promotedForInvestors) { this.promotedForInvestors = promotedForInvestors; }

    public boolean isOpenForBrandSponsorship() { return openForBrandSponsorship; }
    public void setOpenForBrandSponsorship(boolean openForBrandSponsorship) { this.openForBrandSponsorship = openForBrandSponsorship; }

    public String getSponsorshipTier() { return sponsorshipTier; }
    public void setSponsorshipTier(String sponsorshipTier) { this.sponsorshipTier = sponsorshipTier; }

    public BigDecimal getSponsorshipTargetBudget() { return sponsorshipTargetBudget; }
    public void setSponsorshipTargetBudget(BigDecimal sponsorshipTargetBudget) { this.sponsorshipTargetBudget = sponsorshipTargetBudget; }

    public String getProductPlacementOpportunity() { return productPlacementOpportunity; }
    public void setProductPlacementOpportunity(String productPlacementOpportunity) { this.productPlacementOpportunity = productPlacementOpportunity; }

    public Long getPitchedBrandId() { return pitchedBrandId; }
    public void setPitchedBrandId(Long pitchedBrandId) { this.pitchedBrandId = pitchedBrandId; }

    public String getPitchedBrandName() { return pitchedBrandName; }
    public void setPitchedBrandName(String pitchedBrandName) { this.pitchedBrandName = pitchedBrandName; }

    public String getDirectorName() { return directorName; }
    public void setDirectorName(String directorName) { this.directorName = directorName; }

    public String getProducerName() { return producerName; }
    public void setProducerName(String producerName) { this.producerName = producerName; }

    public LocalDate getShootingStartDate() { return shootingStartDate; }
    public void setShootingStartDate(LocalDate shootingStartDate) { this.shootingStartDate = shootingStartDate; }

    public String getExpectedTimeline() { return expectedTimeline; }
    public void setExpectedTimeline(String expectedTimeline) { this.expectedTimeline = expectedTimeline; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
