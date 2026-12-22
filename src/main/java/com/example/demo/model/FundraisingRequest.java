package com.example.demo.model;

import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Fundraising request submitted by a Casting Company for a movie project,
 * gated by Admin / Finance approval before publishing to the Investor Dashboard.
 */
@Entity
@Table(name = "fundraising_requests")
public class FundraisingRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id")
    private CastingProject project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private CastingCompany company;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    @Column(name = "production_project_id")
    private Long productionProjectId;

    @Column(precision = 15, scale = 2)
    private BigDecimal totalProjectBudget;

    @Column(precision = 15, scale = 2)
    private BigDecimal alreadyRaisedAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal requiredInvestmentAmount;

    @Column(length = 1000)
    private String investmentPurpose;

    private LocalDate fundingDeadline;

    @Column(columnDefinition = "TEXT")
    private String investmentProposal;

    @Column(length = 1000)
    private String expectedReturns;

    @Column(length = 1000)
    private String proposedTerms;

    @Column(length = 30)
    private String investmentVisibility = "PUBLIC";

    @Column(name = "target_investor_user_id")
    private Long targetInvestorUserId;

    @Column(nullable = false, length = 30)
    private String status = "PENDING_APPROVAL"; // PENDING_APPROVAL, APPROVED, REJECTED

    @Column(length = 1000)
    private String adminRemarks;

    @Column(length = 150)
    private String reviewedBy;

    @Column(nullable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    private LocalDateTime reviewedAt;
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CastingProject getProject() { return project; }
    public void setProject(CastingProject project) { this.project = project; }

    public CastingCompany getCompany() { return company; }
    public void setCompany(CastingCompany company) { this.company = company; }

    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }

    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }

    public BigDecimal getTotalProjectBudget() { return totalProjectBudget; }
    public void setTotalProjectBudget(BigDecimal totalProjectBudget) { this.totalProjectBudget = totalProjectBudget; }

    public BigDecimal getAlreadyRaisedAmount() { return alreadyRaisedAmount; }
    public void setAlreadyRaisedAmount(BigDecimal alreadyRaisedAmount) { this.alreadyRaisedAmount = alreadyRaisedAmount; }

    public BigDecimal getRequiredInvestmentAmount() { return requiredInvestmentAmount; }
    public void setRequiredInvestmentAmount(BigDecimal requiredInvestmentAmount) { this.requiredInvestmentAmount = requiredInvestmentAmount; }

    public String getInvestmentPurpose() { return investmentPurpose; }
    public void setInvestmentPurpose(String investmentPurpose) { this.investmentPurpose = investmentPurpose; }

    public LocalDate getFundingDeadline() { return fundingDeadline; }
    public void setFundingDeadline(LocalDate fundingDeadline) { this.fundingDeadline = fundingDeadline; }

    public String getInvestmentProposal() { return investmentProposal; }
    public void setInvestmentProposal(String investmentProposal) { this.investmentProposal = investmentProposal; }

    public String getExpectedReturns() { return expectedReturns; }
    public void setExpectedReturns(String expectedReturns) { this.expectedReturns = expectedReturns; }

    public String getProposedTerms() { return proposedTerms; }
    public void setProposedTerms(String proposedTerms) { this.proposedTerms = proposedTerms; }

    public String getInvestmentVisibility() { return investmentVisibility; }
    public void setInvestmentVisibility(String investmentVisibility) { this.investmentVisibility = investmentVisibility; }

    public Long getTargetInvestorUserId() { return targetInvestorUserId; }
    public void setTargetInvestorUserId(Long targetInvestorUserId) { this.targetInvestorUserId = targetInvestorUserId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAdminRemarks() { return adminRemarks; }
    public void setAdminRemarks(String adminRemarks) { this.adminRemarks = adminRemarks; }

    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
