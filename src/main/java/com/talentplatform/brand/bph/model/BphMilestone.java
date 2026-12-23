package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_milestones", indexes = {
        @Index(name = "idx_bph_ms_req", columnList = "request_id")
})
public class BphMilestone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(nullable = false)
    private Integer sequenceNo;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(length = 800)
    private String description;

    @Column(precision = 14, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private Integer percentage;

    private LocalDate dueDate;

    @Column(nullable = false, length = 35)
    private String status = "PENDING"; // PENDING | PAID | DRAFT_SUBMITTED | CHANGES_REQUESTED | APPROVED | FINAL_DELIVERED | RELEASED

    @Column(nullable = false)
    private boolean advanceMilestone = false;

    @Column(length = 600)
    private String draftUrl;

    @Column(length = 1000)
    private String draftNotes;

    private LocalDateTime draftSubmittedAt;

    @Column(length = 600)
    private String finalFileUrl;

    @Column(length = 1000)
    private String finalNotes;

    private LocalDateTime finalSubmittedAt;

    @Column(length = 1200)
    private String brandFeedback;

    private Integer revisionCount = 0;

    private LocalDateTime approvedAt;
    private LocalDateTime paymentReleasedAt;

    @Column(length = 120)
    private String paymentRef;

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Integer getSequenceNo() { return sequenceNo; }
    public void setSequenceNo(Integer sequenceNo) { this.sequenceNo = sequenceNo; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public Integer getPercentage() { return percentage; }
    public void setPercentage(Integer percentage) { this.percentage = percentage; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isAdvanceMilestone() { return advanceMilestone; }
    public void setAdvanceMilestone(boolean advanceMilestone) { this.advanceMilestone = advanceMilestone; }
    public String getDraftUrl() { return draftUrl; }
    public void setDraftUrl(String draftUrl) { this.draftUrl = draftUrl; }
    public String getDraftNotes() { return draftNotes; }
    public void setDraftNotes(String draftNotes) { this.draftNotes = draftNotes; }
    public LocalDateTime getDraftSubmittedAt() { return draftSubmittedAt; }
    public void setDraftSubmittedAt(LocalDateTime draftSubmittedAt) { this.draftSubmittedAt = draftSubmittedAt; }
    public String getFinalFileUrl() { return finalFileUrl; }
    public void setFinalFileUrl(String finalFileUrl) { this.finalFileUrl = finalFileUrl; }
    public String getFinalNotes() { return finalNotes; }
    public void setFinalNotes(String finalNotes) { this.finalNotes = finalNotes; }
    public LocalDateTime getFinalSubmittedAt() { return finalSubmittedAt; }
    public void setFinalSubmittedAt(LocalDateTime finalSubmittedAt) { this.finalSubmittedAt = finalSubmittedAt; }
    public String getBrandFeedback() { return brandFeedback; }
    public void setBrandFeedback(String brandFeedback) { this.brandFeedback = brandFeedback; }
    public Integer getRevisionCount() { return revisionCount; }
    public void setRevisionCount(Integer revisionCount) { this.revisionCount = revisionCount; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public LocalDateTime getPaymentReleasedAt() { return paymentReleasedAt; }
    public void setPaymentReleasedAt(LocalDateTime paymentReleasedAt) { this.paymentReleasedAt = paymentReleasedAt; }
    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String paymentRef) { this.paymentRef = paymentRef; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
