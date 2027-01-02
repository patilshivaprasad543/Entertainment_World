package com.example.demo.mainph.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "mph_private_offers", indexes = {
        @Index(name = "idx_mph_offer_deal", columnList = "deal_id")
})
public class MainPhPrivateOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "production_project_id", nullable = false)
    private Long productionProjectId;

    @Column(precision = 18, scale = 2, nullable = false)
    private BigDecimal offeredAmount;

    @Column(precision = 6, scale = 2, nullable = false)
    private BigDecimal investorPoolPercent = new BigDecimal("50.00");

    @Column(length = 2000)
    private String offerNotes;

    @Column(nullable = false, length = 30)
    private String status = "SENT"; // SENT, ACCEPTED, REJECTED, CHANGES_REQUESTED

    @Column(length = 1000)
    private String investorResponseNote;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime respondedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }

    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }

    public BigDecimal getOfferedAmount() { return offeredAmount; }
    public void setOfferedAmount(BigDecimal offeredAmount) { this.offeredAmount = offeredAmount; }

    public BigDecimal getInvestorPoolPercent() { return investorPoolPercent; }
    public void setInvestorPoolPercent(BigDecimal investorPoolPercent) { this.investorPoolPercent = investorPoolPercent; }

    public String getOfferNotes() { return offerNotes; }
    public void setOfferNotes(String offerNotes) { this.offerNotes = offerNotes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getInvestorResponseNote() { return investorResponseNote; }
    public void setInvestorResponseNote(String investorResponseNote) { this.investorResponseNote = investorResponseNote; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
}
