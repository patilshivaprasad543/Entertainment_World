package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(
    name = "professional_availability",
    uniqueConstraints = @UniqueConstraint(columnNames = {"user_account_id", "available_date"})
)
public class ProfessionalAvailability {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_account_id", nullable = false)
    private UserAccount user;

    @Column(name = "available_date", nullable = false)
    private LocalDate availableDate;

    @Column(nullable = false, length = 30)
    private String status = "AVAILABLE";

    @Column(length = 250)
    private String note;

    @Column(name = "booking_source", length = 120)
    private String bookingSource;

    @Column(name = "source_key", length = 200)
    private String sourceKey;

    @Column(name = "manual_override", nullable = false)
    private boolean manualOverride = false;

    @Column(name = "suppressed_source_keys", length = 400)
    private String suppressedSourceKeys;

    @Column(name = "extra_note", length = 500)
    private String extraNote;

    public ProfessionalAvailability() {
    }

    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public void setUser(UserAccount user) { this.user = user; }
    public LocalDate getAvailableDate() { return availableDate; }
    public void setAvailableDate(LocalDate availableDate) { this.availableDate = availableDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getBookingSource() { return bookingSource; }
    public void setBookingSource(String bookingSource) { this.bookingSource = bookingSource; }
    public String getSourceKey() { return sourceKey; }
    public void setSourceKey(String sourceKey) { this.sourceKey = sourceKey; }
    public boolean isManualOverride() { return manualOverride; }
    public void setManualOverride(boolean manualOverride) { this.manualOverride = manualOverride; }
    public String getSuppressedSourceKeys() { return suppressedSourceKeys; }
    public void setSuppressedSourceKeys(String suppressedSourceKeys) { this.suppressedSourceKeys = suppressedSourceKeys; }
    public String getExtraNote() { return extraNote; }
    public void setExtraNote(String extraNote) { this.extraNote = extraNote; }
}
