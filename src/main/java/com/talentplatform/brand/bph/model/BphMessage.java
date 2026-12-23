package com.talentplatform.brand.bph.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bph_messages", indexes = {
        @Index(name = "idx_bph_msg_req", columnList = "request_id")
})
public class BphMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(nullable = false, length = 30)
    private String senderRole; // BRAND | PRODUCTION_HOUSE | SYSTEM

    @Column(length = 180)
    private String senderName;

    @Column(length = 180)
    private String senderEmail;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String body;

    @Column(nullable = false)
    private boolean readByBrand = false;

    @Column(nullable = false)
    private boolean readByPh = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getSenderEmail() { return senderEmail; }
    public void setSenderEmail(String senderEmail) { this.senderEmail = senderEmail; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public boolean isReadByBrand() { return readByBrand; }
    public void setReadByBrand(boolean readByBrand) { this.readByBrand = readByBrand; }
    public boolean isReadByPh() { return readByPh; }
    public void setReadByPh(boolean readByPh) { this.readByPh = readByPh; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
