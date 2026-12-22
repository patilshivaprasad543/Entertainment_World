package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_disputes", indexes = {
        @Index(name = "idx_frdsp_req", columnList = "face_request_id"),
        @Index(name = "idx_frdsp_status", columnList = "status")
})
public class Dispute {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String disputeCode;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    private Long paymentRequestId;

    private Long actorPaymentId;

    @Column(nullable = false, length = 40)
    private String disputeType = "PAYMENT_DISPUTE"; // PAYMENT_DISPUTE, ACTOR_NOT_RECEIVED, REFUND_DISPUTE, FEE_DISPUTE

    @Column(nullable = false, length = 40)
    private String raisedByRole; // PRODUCTION_HOUSE, CASTING_COMPANY, ACTOR

    private Long raisedByUserId;

    @Column(nullable = false, length = 160)
    private String raisedByName;

    @Column(nullable = false, length = 220)
    private String subject;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(nullable = false, length = 30)
    private String status = "OPEN"; // OPEN, UNDER_REVIEW, RESOLVED, CLOSED

    @Column(columnDefinition = "TEXT")
    private String messagesJson = "[]";

    @Column(length = 1000)
    private String resolutionNote;

    @Column(length = 160)
    private String resolvedByName;

    private LocalDateTime resolvedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getDisputeCode() { return disputeCode; }
    public void setDisputeCode(String disputeCode) { this.disputeCode = disputeCode; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getPaymentRequestId() { return paymentRequestId; }
    public void setPaymentRequestId(Long paymentRequestId) { this.paymentRequestId = paymentRequestId; }
    public Long getActorPaymentId() { return actorPaymentId; }
    public void setActorPaymentId(Long actorPaymentId) { this.actorPaymentId = actorPaymentId; }
    public String getDisputeType() { return disputeType; }
    public void setDisputeType(String disputeType) { this.disputeType = disputeType; }
    public String getRaisedByRole() { return raisedByRole; }
    public void setRaisedByRole(String raisedByRole) { this.raisedByRole = raisedByRole; }
    public Long getRaisedByUserId() { return raisedByUserId; }
    public void setRaisedByUserId(Long raisedByUserId) { this.raisedByUserId = raisedByUserId; }
    public String getRaisedByName() { return raisedByName; }
    public void setRaisedByName(String raisedByName) { this.raisedByName = raisedByName; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMessagesJson() { return messagesJson; }
    public void setMessagesJson(String messagesJson) { this.messagesJson = messagesJson; }
    public String getResolutionNote() { return resolutionNote; }
    public void setResolutionNote(String resolutionNote) { this.resolutionNote = resolutionNote; }
    public String getResolvedByName() { return resolvedByName; }
    public void setResolvedByName(String resolvedByName) { this.resolvedByName = resolvedByName; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
