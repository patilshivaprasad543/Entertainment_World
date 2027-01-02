package com.example.demo.mainph.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "mph_ledger_entries", indexes = {
        @Index(name = "idx_mph_led_deal", columnList = "deal_id"),
        @Index(name = "idx_mph_led_project", columnList = "production_project_id")
})
public class MainPhLedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "production_project_id")
    private Long productionProjectId;

    @Column(nullable = false, length = 20)
    private String entryType; // INCOME, DEDUCTION, EXTRA_COST

    @Column(nullable = false, length = 120)
    private String category; // THEATRICAL, OTT, SATELLITE, MUSIC, DISTRIBUTION_FEE, MARKETING, OVERRUN, etc.

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    private LocalDate entryDate;

    @Column(length = 1000)
    private String description;

    @Column(length = 160)
    private String recordedBy;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }

    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }

    public String getEntryType() { return entryType; }
    public void setEntryType(String entryType) { this.entryType = entryType; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
