package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "category_vendor_bookings")
public class CategoryVendorBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String bookingCode;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vendor_account_id", nullable = false)
    private UserAccount vendor;

    @ManyToOne
    @JoinColumn(name = "organizer_account_id")
    private UserAccount organizer;

    @Column(name = "requesting_module", length = 40)
    private String requestingModule;

    private Long eventId;
    private Integer guestCount;
    private Integer requiredQuantity = 1;

    @Column(precision = 12, scale = 2)
    private BigDecimal expectedBudget = BigDecimal.ZERO;

    @Column(length = 20)
    private String startTime;

    @Column(length = 20)
    private String endTime;

    @Column(length = 24)
    private String paymentStatus = "NOT_PAID";

    @ManyToOne
    @JoinColumn(name = "service_item_id")
    private CategoryVendorServiceItem serviceItem;

    @Column(nullable = false, length = 80)
    private String vendorCategory;

    @Column(nullable = false, length = 120)
    private String customerName;

    @Column(nullable = false, length = 150)
    private String customerEmail;

    @Column(length = 30)
    private String customerPhone;

    @Column(length = 150)
    private String eventName;

    @Column(nullable = false)
    private LocalDate eventDate;

    @Column(length = 1000)
    private String requirements;

    @Column(precision = 12, scale = 2)
    private BigDecimal quotedAmount = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2)
    private BigDecimal advancePaid = BigDecimal.ZERO;

    @Column(length = 150)
    private String projectLocation;

    private LocalDate endDate;

    @Column(columnDefinition = "TEXT")
    private String dateRangesJson;

    private LocalDateTime meetingScheduledAt;

    @Column(length = 500)
    private String meetingLinkOrPlace;

    @Column(nullable = false, length = 24)
    private String status = "ENQUIRY"; // ENQUIRY, VIEWED, IN_DISCUSSION, QUOTATION_SENT, NEGOTIATION, CONFIRMED, IN_PROGRESS, COMPLETED, REJECTED, CANCELLED, DISPUTED

    @Column(length = 500)
    private String vendorReply;

    @Column(length = 500)
    private String notes;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public CategoryVendorBooking() {}

    public Long getId() { return id; }
    public String getBookingCode() { return bookingCode; }
    public void setBookingCode(String bookingCode) { this.bookingCode = bookingCode; }
    public UserAccount getVendor() { return vendor; }
    public void setVendor(UserAccount vendor) { this.vendor = vendor; }
    public CategoryVendorServiceItem getServiceItem() { return serviceItem; }
    public void setServiceItem(CategoryVendorServiceItem serviceItem) { this.serviceItem = serviceItem; }
    public String getVendorCategory() { return vendorCategory; }
    public void setVendorCategory(String vendorCategory) { this.vendorCategory = vendorCategory; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }
    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getRequirements() { return requirements; }
    public void setRequirements(String requirements) { this.requirements = requirements; }
    public BigDecimal getQuotedAmount() { return quotedAmount; }
    public void setQuotedAmount(BigDecimal quotedAmount) { this.quotedAmount = quotedAmount; }
    public BigDecimal getAdvancePaid() { return advancePaid; }
    public void setAdvancePaid(BigDecimal advancePaid) { this.advancePaid = advancePaid; }
    public String getProjectLocation() { return projectLocation; }
    public void setProjectLocation(String projectLocation) { this.projectLocation = projectLocation; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getDateRangesJson() { return dateRangesJson; }
    public void setDateRangesJson(String dateRangesJson) { this.dateRangesJson = dateRangesJson; }
    public LocalDateTime getMeetingScheduledAt() { return meetingScheduledAt; }
    public void setMeetingScheduledAt(LocalDateTime meetingScheduledAt) { this.meetingScheduledAt = meetingScheduledAt; }
    public String getMeetingLinkOrPlace() { return meetingLinkOrPlace; }
    public void setMeetingLinkOrPlace(String meetingLinkOrPlace) { this.meetingLinkOrPlace = meetingLinkOrPlace; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getVendorReply() { return vendorReply; }
    public void setVendorReply(String vendorReply) { this.vendorReply = vendorReply; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public UserAccount getOrganizer() { return organizer; }
    public void setOrganizer(UserAccount organizer) { this.organizer = organizer; }
    public String getRequestingModule() { return requestingModule; }
    public void setRequestingModule(String requestingModule) { this.requestingModule = requestingModule; }
    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }
    public Integer getGuestCount() { return guestCount; }
    public void setGuestCount(Integer guestCount) { this.guestCount = guestCount; }
    public Integer getRequiredQuantity() { return requiredQuantity; }
    public void setRequiredQuantity(Integer requiredQuantity) { this.requiredQuantity = requiredQuantity; }
    public BigDecimal getExpectedBudget() { return expectedBudget; }
    public void setExpectedBudget(BigDecimal expectedBudget) { this.expectedBudget = expectedBudget; }
    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
}
