package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_message_threads", indexes = {
        @Index(name = "idx_frmt_req", columnList = "face_request_id"),
        @Index(name = "idx_frmt_type", columnList = "threadType")
})
public class MessageThread {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "face_request_id", nullable = false)
    private FaceRequest faceRequest;

    @Column(name = "project_id")
    private Long projectId;

    @Column(nullable = false, length = 30)
    private String threadType = "PC_CC"; // PC_CC or CC_ACTOR

    private Long artistId;

    @Column(nullable = false, length = 240)
    private String subject;

    @Column(nullable = false)
    private boolean readOnly = false;

    private LocalDateTime lastMessageAt;

    @Column(length = 400)
    private String lastMessagePreview;

    private Integer pcUnreadCount = 0;
    private Integer ccUnreadCount = 0;
    private Integer actorUnreadCount = 0;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public String getThreadType() { return threadType; }
    public void setThreadType(String threadType) { this.threadType = threadType; }

    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public boolean isReadOnly() { return readOnly; }
    public void setReadOnly(boolean readOnly) { this.readOnly = readOnly; }

    public LocalDateTime getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(LocalDateTime lastMessageAt) { this.lastMessageAt = lastMessageAt; }

    public String getLastMessagePreview() { return lastMessagePreview; }
    public void setLastMessagePreview(String lastMessagePreview) { this.lastMessagePreview = lastMessagePreview; }

    public int getPcUnreadCount() { return pcUnreadCount == null ? 0 : pcUnreadCount; }
    public void setPcUnreadCount(Integer pcUnreadCount) { this.pcUnreadCount = pcUnreadCount == null ? 0 : pcUnreadCount; }

    public int getCcUnreadCount() { return ccUnreadCount == null ? 0 : ccUnreadCount; }
    public void setCcUnreadCount(Integer ccUnreadCount) { this.ccUnreadCount = ccUnreadCount; }

    public int getActorUnreadCount() { return actorUnreadCount == null ? 0 : actorUnreadCount; }
    public void setActorUnreadCount(Integer actorUnreadCount) { this.actorUnreadCount = actorUnreadCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
