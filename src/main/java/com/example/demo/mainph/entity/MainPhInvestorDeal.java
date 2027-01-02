package com.example.demo.mainph.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "mph_investor_deals", indexes = {
        @Index(name = "idx_mph_deal_investor", columnList = "investor_user_id"),
        @Index(name = "idx_mph_deal_ph", columnList = "production_house_id"),
        @Index(name = "idx_mph_deal_project", columnList = "production_project_id"),
        @Index(name = "idx_mph_deal_status", columnList = "status")
})
public class MainPhInvestorDeal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String dealCode;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "production_project_id")
    private Long productionProjectId;

    @Column(name = "investor_user_id", nullable = false)
    private Long investorUserId;

    @Column(nullable = false, length = 30)
    private String flowType = "POSTED_MOVIE"; // POSTED_MOVIE, REQUIREMENT_FIRST

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private MainPhDealStatus status = MainPhDealStatus.REQUESTED;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal requestedAmount = BigDecimal.ZERO;

    @Column(precision = 18, scale = 2)
    private BigDecimal agreedInvestmentAmount;

    @Column(precision = 18, scale = 2)
    private BigDecimal movieBudgetSnapshot;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal investorPoolPercent = new BigDecimal("50.00");

    @Column(nullable = false)
    private boolean extraCostAmendmentSigned = false;

    // Requirement-first fields
    @Column(length = 80)
    private String reqMovieType;

    @Column(length = 80)
    private String reqLanguage;

    @Column(precision = 18, scale = 2)
    private BigDecimal reqBudgetMin;

    @Column(precision = 18, scale = 2)
    private BigDecimal reqBudgetMax;

    @Column(length = 120)
    private String reqTimeline;

    @Column(length = 500)
    private String reqProfitExpectation; // Note: expectation only, never guaranteed profit

    @Column(length = 2000)
    private String investorMessage;

    @Column(length = 1500)
    private String adminNote;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    private LocalDateTime closedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDealCode() { return dealCode; }
    public void setDealCode(String dealCode) { this.dealCode = dealCode; }

    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }

    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }

    public Long getInvestorUserId() { return investorUserId; }
    public void setInvestorUserId(Long investorUserId) { this.investorUserId = investorUserId; }

    public String getFlowType() { return flowType; }
    public void setFlowType(String flowType) { this.flowType = flowType; }

    public MainPhDealStatus getStatus() { return status; }
    public void setStatus(MainPhDealStatus status) { this.status = status; }

    public BigDecimal getRequestedAmount() { return requestedAmount; }
    public void setRequestedAmount(BigDecimal requestedAmount) { this.requestedAmount = requestedAmount; }

    public BigDecimal getAgreedInvestmentAmount() { return agreedInvestmentAmount; }
    public void setAgreedInvestmentAmount(BigDecimal agreedInvestmentAmount) { this.agreedInvestmentAmount = agreedInvestmentAmount; }

    public BigDecimal getMovieBudgetSnapshot() { return movieBudgetSnapshot; }
    public void setMovieBudgetSnapshot(BigDecimal movieBudgetSnapshot) { this.movieBudgetSnapshot = movieBudgetSnapshot; }

    public BigDecimal getInvestorPoolPercent() { return investorPoolPercent; }
    public void setInvestorPoolPercent(BigDecimal investorPoolPercent) { this.investorPoolPercent = investorPoolPercent; }

    public boolean isExtraCostAmendmentSigned() { return extraCostAmendmentSigned; }
    public void setExtraCostAmendmentSigned(boolean extraCostAmendmentSigned) { this.extraCostAmendmentSigned = extraCostAmendmentSigned; }

    public String getReqMovieType() { return reqMovieType; }
    public void setReqMovieType(String reqMovieType) { this.reqMovieType = reqMovieType; }

    public String getReqLanguage() { return reqLanguage; }
    public void setReqLanguage(String reqLanguage) { this.reqLanguage = reqLanguage; }

    public BigDecimal getReqBudgetMin() { return reqBudgetMin; }
    public void setReqBudgetMin(BigDecimal reqBudgetMin) { this.reqBudgetMin = reqBudgetMin; }

    public BigDecimal getReqBudgetMax() { return reqBudgetMax; }
    public void setReqBudgetMax(BigDecimal reqBudgetMax) { this.reqBudgetMax = reqBudgetMax; }

    public String getReqTimeline() { return reqTimeline; }
    public void setReqTimeline(String reqTimeline) { this.reqTimeline = reqTimeline; }

    public String getReqProfitExpectation() { return reqProfitExpectation; }
    public void setReqProfitExpectation(String reqProfitExpectation) { this.reqProfitExpectation = reqProfitExpectation; }

    public String getInvestorMessage() { return investorMessage; }
    public void setInvestorMessage(String investorMessage) { this.investorMessage = investorMessage; }

    public String getAdminNote() { return adminNote; }
    public void setAdminNote(String adminNote) { this.adminNote = adminNote; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
}
