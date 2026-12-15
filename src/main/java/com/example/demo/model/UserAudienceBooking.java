package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_audience_bookings", indexes = {
        @Index(name = "idx_uab_user", columnList = "user_account_id")
})
public class UserAudienceBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String bookingCode;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_account_id", nullable = false)
    private UserAccount userAccount;

    @Column(nullable = false, length = 30)
    private String bookingType; // EVENT_PASS, MANAGER_ENQUIRY

    @Column(nullable = false)
    private Long targetId;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(length = 180)
    private String venueOrHost;

    @Column(length = 120)
    private String scheduledSlot;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(nullable = false, length = 40)
    private String status = "CONFIRMED"; // CONFIRMED, ENQUIRY_SENT, CANCELLED_REFUNDED

    @Column(length = 60)
    private String ticketCode;

    @Column(length = 30)
    private String priorityLevel = "STANDARD"; // VIP_PRIORITY, EARLY_ACCESS, STANDARD

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(length = 500)
    private String refundNote;

    private LocalDateTime createdAt;

    public UserAudienceBooking() {}

    public Long getId() { return id; }
    public String getBookingCode() { return bookingCode; }
    public void setBookingCode(String bookingCode) { this.bookingCode = bookingCode; }
    public UserAccount getUserAccount() { return userAccount; }
    public void setUserAccount(UserAccount userAccount) { this.userAccount = userAccount; }
    public String getBookingType() { return bookingType; }
    public void setBookingType(String bookingType) { this.bookingType = bookingType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getVenueOrHost() { return venueOrHost; }
    public void setVenueOrHost(String venueOrHost) { this.venueOrHost = venueOrHost; }
    public String getScheduledSlot() { return scheduledSlot; }
    public void setScheduledSlot(String scheduledSlot) { this.scheduledSlot = scheduledSlot; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getTicketCode() { return ticketCode; }
    public void setTicketCode(String ticketCode) { this.ticketCode = ticketCode; }
    public String getPriorityLevel() { return priorityLevel; }
    public void setPriorityLevel(String priorityLevel) { this.priorityLevel = priorityLevel; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getRefundNote() { return refundNote; }
    public void setRefundNote(String refundNote) { this.refundNote = refundNote; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
