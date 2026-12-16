package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "vendor_booking_executions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_vbe_booking", columnNames = {"vendor_account_id", "bookingSource", "bookingId"})
})
public class VendorBookingExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vendor_account_id", nullable = false)
    private UserAccount vendor;

    @Column(nullable = false, length = 40)
    private String bookingSource;

    @Column(nullable = false)
    private Long bookingId;

    @Column(length = 60)
    private String bookingCode;

    @Column(columnDefinition = "TEXT")
    private String assignedStaffJson;

    @Column(columnDefinition = "TEXT")
    private String checklistJson;

    @Column(length = 1000)
    private String notes;

    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public UserAccount getVendor() { return vendor; }
    public void setVendor(UserAccount vendor) { this.vendor = vendor; }
    public String getBookingSource() { return bookingSource; }
    public void setBookingSource(String bookingSource) { this.bookingSource = bookingSource; }
    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
    public String getBookingCode() { return bookingCode; }
    public void setBookingCode(String bookingCode) { this.bookingCode = bookingCode; }
    public String getAssignedStaffJson() { return assignedStaffJson; }
    public void setAssignedStaffJson(String assignedStaffJson) { this.assignedStaffJson = assignedStaffJson; }
    public String getChecklistJson() { return checklistJson; }
    public void setChecklistJson(String checklistJson) { this.checklistJson = checklistJson; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
