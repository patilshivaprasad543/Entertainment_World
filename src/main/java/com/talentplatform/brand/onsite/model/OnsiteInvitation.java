package com.talentplatform.brand.onsite.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "onsite_invitations", indexes = {
        @Index(name = "idx_oi_proj", columnList = "project_id"),
        @Index(name = "idx_oi_brand", columnList = "brand_id"),
        @Index(name = "idx_oi_talent", columnList = "talent_id"),
        @Index(name = "idx_oi_email", columnList = "talent_email")
})
public class OnsiteInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "talent_id", nullable = false)
    private Long talentId;

    @Column(length = 180)
    private String talentName;

    @Column(name = "talent_email", length = 180)
    private String talentEmail;

    @Column(length = 100)
    private String talentCategory;

    @Column(length = 40)
    private String talentGender;

    @Column(length = 120)
    private String talentCity;

    private Long talentFollowers = 0L;

    @Column(precision = 14, scale = 2)
    private BigDecimal offeredBudget = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2)
    private BigDecimal travelAllowance = BigDecimal.ZERO;

    @Column(length = 1200)
    private String customMessage;

    @Column(nullable = false, length = 30)
    private String status = "SENT"; // SCHEDULED | SENT | VIEWED | ACCEPTED | DECLINED | NO_REPLY | WITHDRAWN

    @Column(nullable = false)
    private boolean travelConfirmed = false;

    @Column(length = 600)
    private String declineReason;

    private LocalDateTime scheduledFor;
    private LocalDate expiresAt;
    private LocalDateTime viewedAt;
    private LocalDateTime respondedAt;

    @Column(nullable = false, length = 30)
    private String attendanceStatus = "PENDING"; // PENDING | CONFIRMED | CHECKED_IN | LATE | NO_SHOW | COMPLETED

    private LocalDateTime checkedInAt;
    private LocalDateTime shootCompletedAt;

    @Column(nullable = false, length = 40)
    private String workflowStatus = "PENDING"; // PENDING | ACCEPTED | DRAFT_SUBMITTED | CHANGES_REQUESTED | DRAFT_APPROVED | FINAL_DRAFT_SUBMITTED | APPROVED_FOR_PAYMENT

    @Column(nullable = false)
    private boolean shortlisted = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void touch() { this.updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public String getTalentName() { return talentName; }
    public void setTalentName(String talentName) { this.talentName = talentName; }
    public String getTalentEmail() { return talentEmail; }
    public void setTalentEmail(String talentEmail) { this.talentEmail = talentEmail; }
    public String getTalentCategory() { return talentCategory; }
    public void setTalentCategory(String talentCategory) { this.talentCategory = talentCategory; }
    public String getTalentGender() { return talentGender; }
    public void setTalentGender(String talentGender) { this.talentGender = talentGender; }
    public String getTalentCity() { return talentCity; }
    public void setTalentCity(String talentCity) { this.talentCity = talentCity; }
    public Long getTalentFollowers() { return talentFollowers; }
    public void setTalentFollowers(Long talentFollowers) { this.talentFollowers = talentFollowers; }
    public BigDecimal getOfferedBudget() { return offeredBudget; }
    public void setOfferedBudget(BigDecimal offeredBudget) { this.offeredBudget = offeredBudget; }
    public BigDecimal getTravelAllowance() { return travelAllowance; }
    public void setTravelAllowance(BigDecimal travelAllowance) { this.travelAllowance = travelAllowance; }
    public String getCustomMessage() { return customMessage; }
    public void setCustomMessage(String customMessage) { this.customMessage = customMessage; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isTravelConfirmed() { return travelConfirmed; }
    public void setTravelConfirmed(boolean travelConfirmed) { this.travelConfirmed = travelConfirmed; }
    public String getDeclineReason() { return declineReason; }
    public void setDeclineReason(String declineReason) { this.declineReason = declineReason; }
    public LocalDateTime getScheduledFor() { return scheduledFor; }
    public void setScheduledFor(LocalDateTime scheduledFor) { this.scheduledFor = scheduledFor; }
    public LocalDate getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDate expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getViewedAt() { return viewedAt; }
    public void setViewedAt(LocalDateTime viewedAt) { this.viewedAt = viewedAt; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
    public String getAttendanceStatus() { return attendanceStatus; }
    public void setAttendanceStatus(String attendanceStatus) { this.attendanceStatus = attendanceStatus; }
    public LocalDateTime getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(LocalDateTime checkedInAt) { this.checkedInAt = checkedInAt; }
    public LocalDateTime getShootCompletedAt() { return shootCompletedAt; }
    public void setShootCompletedAt(LocalDateTime shootCompletedAt) { this.shootCompletedAt = shootCompletedAt; }
    public String getWorkflowStatus() { return workflowStatus; }
    public void setWorkflowStatus(String workflowStatus) { this.workflowStatus = workflowStatus; }
    public boolean isShortlisted() { return shortlisted; }
    public void setShortlisted(boolean shortlisted) { this.shortlisted = shortlisted; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
