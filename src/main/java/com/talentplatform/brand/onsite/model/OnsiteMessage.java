package com.talentplatform.brand.onsite.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "onsite_messages", indexes = {
        @Index(name = "idx_om_proj", columnList = "project_id")
})
public class OnsiteMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    private Long recipientTalentId; // null => group chat / announcement

    @Column(nullable = false, length = 30)
    private String senderRole; // BRAND | INFLUENCER | SYSTEM

    @Column(length = 180)
    private String senderName;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String body;

    @Column(nullable = false)
    private boolean announcement = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getRecipientTalentId() { return recipientTalentId; }
    public void setRecipientTalentId(Long recipientTalentId) { this.recipientTalentId = recipientTalentId; }
    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public boolean isAnnouncement() { return announcement; }
    public void setAnnouncement(boolean announcement) { this.announcement = announcement; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
