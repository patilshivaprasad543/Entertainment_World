package com.talentplatform.brand.model;

import com.talentplatform.brand.enums.HireRequestStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "hire_requests")
public class HireRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long brandId;
    private Long talentId;
    private Long campaignId;
    private String campaignTitle;
    @Column(length = 1000)
    private String message;
    @Column(precision = 14, scale = 2)
    private BigDecimal budget;
    @Column(length = 80)
    private String workMode;
    @Column(length = 500)
    private String deliverables;
    @Column(length = 60)
    private String collaborationCategory;
    @Column(length = 60)
    private String paymentStructure;
    @Column(columnDefinition = "BOOLEAN DEFAULT FALSE")
    private Boolean contractRequired = false;
    private Long contractId;
    @Column(length = 4000)
    private String categoryDetailsJson;
    @Column(length = 4000)
    private String workflowStateJson;
    private LocalDateTime sentAt = LocalDateTime.now();
    private LocalDateTime respondedAt;
    private LocalDateTime expiresAt = LocalDateTime.now().plusDays(15);
    private String draftUrl;
    @Column(precision = 14, scale = 2)
    private BigDecimal negotiatedPrice;
    @Column(length = 500)
    private String negotiationNote;
    @Enumerated(EnumType.STRING)
    @Column(length = 40, columnDefinition = "varchar(40)")
    private HireRequestStatus status = HireRequestStatus.PENDING_RESPONSE;
    private boolean requiresPhysicalShipment = false;
    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public Long getCampaignId() { return campaignId; }
    public void setCampaignId(Long campaignId) { this.campaignId = campaignId; }
    public String getCampaignTitle() { return campaignTitle; }
    public void setCampaignTitle(String campaignTitle) { this.campaignTitle = campaignTitle; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public BigDecimal getBudget() { return budget; }
    public void setBudget(BigDecimal budget) { this.budget = budget; }
    public String getWorkMode() { return workMode; }
    public void setWorkMode(String workMode) { this.workMode = workMode; }
    public String getDeliverables() { return deliverables; }
    public void setDeliverables(String deliverables) { this.deliverables = deliverables; }
    public String getCollaborationCategory() { return collaborationCategory; }
    public void setCollaborationCategory(String collaborationCategory) { this.collaborationCategory = collaborationCategory; }
    public String getPaymentStructure() { return paymentStructure; }
    public void setPaymentStructure(String paymentStructure) { this.paymentStructure = paymentStructure; }
    public boolean isContractRequired() { return Boolean.TRUE.equals(contractRequired); }
    public void setContractRequired(Boolean contractRequired) { this.contractRequired = Boolean.TRUE.equals(contractRequired); }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public String getCategoryDetailsJson() { return categoryDetailsJson; }
    public void setCategoryDetailsJson(String categoryDetailsJson) { this.categoryDetailsJson = categoryDetailsJson; }
    public String getWorkflowStateJson() { return workflowStateJson; }
    public void setWorkflowStateJson(String workflowStateJson) { this.workflowStateJson = workflowStateJson; }
    public LocalDateTime getSentAt() { return sentAt; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public String getDraftUrl() { return draftUrl; }
    public void setDraftUrl(String draftUrl) { this.draftUrl = draftUrl; }
    public BigDecimal getNegotiatedPrice() { return negotiatedPrice; }
    public void setNegotiatedPrice(BigDecimal negotiatedPrice) { this.negotiatedPrice = negotiatedPrice; }
    public String getNegotiationNote() { return negotiationNote; }
    public void setNegotiationNote(String negotiationNote) { this.negotiationNote = negotiationNote; }
    public HireRequestStatus getStatus() { return status; }
    public void setStatus(HireRequestStatus status) { this.status = status; }
    public boolean isRequiresPhysicalShipment() { return requiresPhysicalShipment; }
    public void setRequiresPhysicalShipment(boolean requiresPhysicalShipment) { this.requiresPhysicalShipment = requiresPhysicalShipment; }

    @Transient
    public Long getInvitationId() { return id; }

    @Transient
    public Long getCreatorId() { return talentId; }

    @Transient
    public String getProjectName() { return campaignTitle != null && !campaignTitle.isBlank() ? campaignTitle : "Brand Collaboration"; }

    @Transient
    public BigDecimal getAgreedBudget() {
        if ("PRODUCT_BARTER".equalsIgnoreCase(paymentStructure)) return BigDecimal.ZERO;
        if (negotiatedPrice != null && negotiatedPrice.compareTo(BigDecimal.ZERO) > 0) return negotiatedPrice;
        return budget != null ? budget : BigDecimal.ZERO;
    }

    @Transient
    public String getPaymentTerms() { return paymentStructure; }

    @Transient
    public java.util.List<String> getDeliverablesList() {
        if (deliverables == null || deliverables.isBlank()) return java.util.List.of();
        return java.util.Arrays.stream(deliverables.split("[,\\n]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
