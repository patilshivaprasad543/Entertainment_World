package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "face_request_messages", indexes = {
        @Index(name = "idx_frm_req", columnList = "face_request_id"),
        @Index(name = "idx_frm_thread", columnList = "thread_id")
})
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "face_request_id", nullable = false)
    private FaceRequest faceRequest;

    @Column(name = "thread_id")
    private Long threadId;

    @Column(nullable = false, length = 30)
    private String senderRole; // PRODUCTION_HOUSE, CASTING_COMPANY, ACTOR, SYSTEM

    @Column(length = 30)
    private String recipientRole; // PRODUCTION_HOUSE, CASTING_COMPANY, ACTOR

    private Long artistId;

    @Column(nullable = false, length = 160)
    private String senderName;

    @Column(length = 2000)
    private String body = "";

    private Boolean systemMessage = false;

    @Column(length = 500)
    private String attachmentUrl;

    @Column(length = 220)
    private String attachmentName;

    @Column(length = 60)
    private String attachmentType; // PDF, IMAGE, VIDEO_LINK

    @Column(length = 500)
    private String videoLink;

    private Long linkedCharacterId;

    @Column(length = 160)
    private String linkedCharacterName;

    private Long linkedPaymentRequestId;

    @Column(length = 80)
    private String linkedPaymentCode;

    @Column(nullable = false)
    private boolean readByRecipient = false;

    private LocalDateTime readAt;

    @Column(nullable = false)
    private LocalDateTime sentAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FaceRequest getFaceRequest() { return faceRequest; }
    public void setFaceRequest(FaceRequest faceRequest) { this.faceRequest = faceRequest; }

    public Long getThreadId() { return threadId; }
    public void setThreadId(Long threadId) { this.threadId = threadId; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public String getRecipientRole() { return recipientRole; }
    public void setRecipientRole(String recipientRole) { this.recipientRole = recipientRole; }

    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getBody() { return body == null ? "" : body; }
    public void setBody(String body) { this.body = body == null ? "" : body; }

    public boolean isSystemMessage() { return Boolean.TRUE.equals(systemMessage); }
    public void setSystemMessage(Boolean systemMessage) { this.systemMessage = Boolean.TRUE.equals(systemMessage); }

    public String getAttachmentUrl() { return attachmentUrl; }
    public void setAttachmentUrl(String attachmentUrl) { this.attachmentUrl = attachmentUrl; }

    public String getAttachmentName() { return attachmentName; }
    public void setAttachmentName(String attachmentName) { this.attachmentName = attachmentName; }

    public String getAttachmentType() { return attachmentType; }
    public void setAttachmentType(String attachmentType) { this.attachmentType = attachmentType; }

    public String getVideoLink() { return videoLink; }
    public void setVideoLink(String videoLink) { this.videoLink = videoLink; }

    public Long getLinkedCharacterId() { return linkedCharacterId; }
    public void setLinkedCharacterId(Long linkedCharacterId) { this.linkedCharacterId = linkedCharacterId; }

    public String getLinkedCharacterName() { return linkedCharacterName; }
    public void setLinkedCharacterName(String linkedCharacterName) { this.linkedCharacterName = linkedCharacterName; }

    public Long getLinkedPaymentRequestId() { return linkedPaymentRequestId; }
    public void setLinkedPaymentRequestId(Long linkedPaymentRequestId) { this.linkedPaymentRequestId = linkedPaymentRequestId; }

    public String getLinkedPaymentCode() { return linkedPaymentCode; }
    public void setLinkedPaymentCode(String linkedPaymentCode) { this.linkedPaymentCode = linkedPaymentCode; }

    public boolean isReadByRecipient() { return readByRecipient; }
    public void setReadByRecipient(boolean readByRecipient) { this.readByRecipient = readByRecipient; }

    public LocalDateTime getReadAt() { return readAt; }
    public void setReadAt(LocalDateTime readAt) { this.readAt = readAt; }

    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
}
