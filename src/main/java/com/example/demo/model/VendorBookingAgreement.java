package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "vendor_booking_agreements", indexes = {
        @Index(name = "idx_vba_vendor", columnList = "vendor_account_id"),
        @Index(name = "idx_vba_booking", columnList = "bookingSource,bookingId")
})
public class VendorBookingAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String agreementCode;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vendor_account_id", nullable = false)
    private UserAccount vendor;

    @ManyToOne
    @JoinColumn(name = "client_account_id")
    private UserAccount client;

    @Column(nullable = false, length = 40)
    private String bookingSource; // VENUE_BOOKING or CATEGORY_BOOKING

    @Column(nullable = false)
    private Long bookingId;

    @Column(nullable = false, length = 60)
    private String bookingCode;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String termsText;

    @Column(length = 1000)
    private String cancellationPolicy;

    @Column(nullable = false)
    private boolean vendorSigned = false;

    private LocalDateTime vendorSignedAt;

    @Column(nullable = false)
    private boolean clientSigned = false;

    private LocalDateTime clientSignedAt;

    @Column(nullable = false, length = 30)
    private String status = "DRAFT"; // DRAFT, VENDOR_SIGNED, CLIENT_SIGNED, FULLY_EXECUTED

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public String getAgreementCode() { return agreementCode; }
    public void setAgreementCode(String agreementCode) { this.agreementCode = agreementCode; }
    public UserAccount getVendor() { return vendor; }
    public void setVendor(UserAccount vendor) { this.vendor = vendor; }
    public UserAccount getClient() { return client; }
    public void setClient(UserAccount client) { this.client = client; }
    public String getBookingSource() { return bookingSource; }
    public void setBookingSource(String bookingSource) { this.bookingSource = bookingSource; }
    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
    public String getBookingCode() { return bookingCode; }
    public void setBookingCode(String bookingCode) { this.bookingCode = bookingCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getTermsText() { return termsText; }
    public void setTermsText(String termsText) { this.termsText = termsText; }
    public String getCancellationPolicy() { return cancellationPolicy; }
    public void setCancellationPolicy(String cancellationPolicy) { this.cancellationPolicy = cancellationPolicy; }
    public boolean isVendorSigned() { return vendorSigned; }
    public void setVendorSigned(boolean vendorSigned) { this.vendorSigned = vendorSigned; }
    public LocalDateTime getVendorSignedAt() { return vendorSignedAt; }
    public void setVendorSignedAt(LocalDateTime vendorSignedAt) { this.vendorSignedAt = vendorSignedAt; }
    public boolean isClientSigned() { return clientSigned; }
    public void setClientSigned(boolean clientSigned) { this.clientSigned = clientSigned; }
    public LocalDateTime getClientSignedAt() { return clientSignedAt; }
    public void setClientSignedAt(LocalDateTime clientSignedAt) { this.clientSignedAt = clientSignedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
