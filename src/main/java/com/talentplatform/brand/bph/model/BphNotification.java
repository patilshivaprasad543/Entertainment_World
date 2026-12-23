package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_notifications", indexes = {
        @Index(name = "idx_bph_notif_target", columnList = "recipient_role,recipient_id")
})
public class BphNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_role", nullable = false, length = 30)
    private String recipientRole; // BRAND | PRODUCTION_HOUSE

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    private Long requestId;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(length = 1000)
    private String body;

    @Column(nullable = false)
    private boolean isRead = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getRecipientRole() { return recipientRole; }
    public void setRecipientRole(String recipientRole) { this.recipientRole = recipientRole; }
    public Long getRecipientId() { return recipientId; }
    public void setRecipientId(Long recipientId) { this.recipientId = recipientId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
