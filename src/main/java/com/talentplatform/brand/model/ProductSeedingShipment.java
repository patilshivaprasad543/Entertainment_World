package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_product_seeding_shipments")
public class ProductSeedingShipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long brandId;

    private String brandName;
    private Long contractId;
    private Long campaignId;
    private Long invitationId;
    private Long talentId;
    private String professionalName;
    private String professionalEmail;
    private Long professionalUserId;

    private String productNameSku;
    private String courierPartner;
    private String trackingId;
    private String trackingUrl;

    @Column(nullable = false, length = 40)
    private String status = "PENDING_DISPATCH";

    private boolean addressUnlocked;
    @Column(length = 500)
    private String shippingAddress;
    @Column(length = 20)
    private String pinCode;
    @Column(length = 40)
    private String contactNumber;

    private boolean deliverableDeadlinePaused = true;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime confirmedReceivedAt;
    private LocalDateTime countdownStartedAt;
    private LocalDateTime countdownTargetAt;
    private Integer creationWindowDays = 7;

    @Column(name = "complaint_status", length = 30)
    private String complaintStatus;

    @Column(name = "complaint_reason", length = 1200)
    private String complaintReason;

    @Column(name = "complaint_reported_at")
    private LocalDateTime complaintReportedAt;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getCampaignId() { return campaignId; }
    public void setCampaignId(Long campaignId) { this.campaignId = campaignId; }
    public Long getInvitationId() { return invitationId; }
    public void setInvitationId(Long invitationId) { this.invitationId = invitationId; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public String getProfessionalName() { return professionalName; }
    public void setProfessionalName(String professionalName) { this.professionalName = professionalName; }
    public String getProfessionalEmail() { return professionalEmail; }
    public void setProfessionalEmail(String professionalEmail) { this.professionalEmail = professionalEmail; }
    public Long getProfessionalUserId() { return professionalUserId; }
    public void setProfessionalUserId(Long professionalUserId) { this.professionalUserId = professionalUserId; }
    public String getProductNameSku() { return productNameSku; }
    public void setProductNameSku(String productNameSku) { this.productNameSku = productNameSku; }
    public String getCourierPartner() { return courierPartner; }
    public void setCourierPartner(String courierPartner) { this.courierPartner = courierPartner; }
    public String getTrackingId() { return trackingId; }
    public void setTrackingId(String trackingId) { this.trackingId = trackingId; }
    public String getTrackingUrl() { return trackingUrl; }
    public void setTrackingUrl(String trackingUrl) { this.trackingUrl = trackingUrl; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isAddressUnlocked() { return addressUnlocked; }
    public void setAddressUnlocked(boolean addressUnlocked) { this.addressUnlocked = addressUnlocked; }
    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getPinCode() { return pinCode; }
    public void setPinCode(String pinCode) { this.pinCode = pinCode; }
    public String getContactNumber() { return contactNumber; }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }
    public boolean isDeliverableDeadlinePaused() { return deliverableDeadlinePaused; }
    public void setDeliverableDeadlinePaused(boolean deliverableDeadlinePaused) { this.deliverableDeadlinePaused = deliverableDeadlinePaused; }
    public LocalDateTime getShippedAt() { return shippedAt; }
    public void setShippedAt(LocalDateTime shippedAt) { this.shippedAt = shippedAt; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
    public LocalDateTime getConfirmedReceivedAt() { return confirmedReceivedAt; }
    public void setConfirmedReceivedAt(LocalDateTime confirmedReceivedAt) { this.confirmedReceivedAt = confirmedReceivedAt; }
    public LocalDateTime getCountdownStartedAt() { return countdownStartedAt; }
    public void setCountdownStartedAt(LocalDateTime countdownStartedAt) { this.countdownStartedAt = countdownStartedAt; }
    public LocalDateTime getCountdownTargetAt() { return countdownTargetAt; }
    public void setCountdownTargetAt(LocalDateTime countdownTargetAt) { this.countdownTargetAt = countdownTargetAt; }
    public Integer getCreationWindowDays() { return creationWindowDays; }
    public void setCreationWindowDays(Integer creationWindowDays) { this.creationWindowDays = creationWindowDays; }
    public String getComplaintStatus() { return complaintStatus; }
    public void setComplaintStatus(String complaintStatus) { this.complaintStatus = complaintStatus; }
    public String getComplaintReason() { return complaintReason; }
    public void setComplaintReason(String complaintReason) { this.complaintReason = complaintReason; }
    public LocalDateTime getComplaintReportedAt() { return complaintReportedAt; }
    public void setComplaintReportedAt(LocalDateTime complaintReportedAt) { this.complaintReportedAt = complaintReportedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
