package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "investor_connection_requests", indexes = {
        @Index(name = "idx_icr_investor", columnList = "investor_user_id"),
        @Index(name = "idx_icr_ph", columnList = "production_house_id"),
        @Index(name = "idx_icr_status", columnList = "status")
})
public class InvestorConnectionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investor_user_id", nullable = false)
    private Long investorUserId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "production_project_id")
    private Long productionProjectId;

    @Column(nullable = false, length = 30)
    private String direction = "INVESTOR_TO_PH"; // INVESTOR_TO_PH, PH_TO_INVESTOR

    @Column(nullable = false, length = 30)
    private String status = "REQUESTED"; // REQUESTED, ACCEPTED, DECLINED, COMPLETED

    @Column(length = 2000)
    private String message;

    @Column(length = 1000)
    private String responseNote;

    @Column(nullable = false)
    private boolean investorMarkedComplete = false;

    @Column(nullable = false)
    private boolean phMarkedComplete = false;

    private LocalDateTime acceptedAt;
    private LocalDateTime completedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getInvestorUserId() { return investorUserId; }
    public void setInvestorUserId(Long investorUserId) { this.investorUserId = investorUserId; }

    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }

    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }

    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getResponseNote() { return responseNote; }
    public void setResponseNote(String responseNote) { this.responseNote = responseNote; }

    public boolean isInvestorMarkedComplete() { return investorMarkedComplete; }
    public void setInvestorMarkedComplete(boolean investorMarkedComplete) { this.investorMarkedComplete = investorMarkedComplete; }

    public boolean isPhMarkedComplete() { return phMarkedComplete; }
    public void setPhMarkedComplete(boolean phMarkedComplete) { this.phMarkedComplete = phMarkedComplete; }

    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(LocalDateTime acceptedAt) { this.acceptedAt = acceptedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
