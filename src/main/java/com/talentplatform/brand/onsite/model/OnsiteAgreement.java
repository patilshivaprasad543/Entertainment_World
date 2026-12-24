package com.talentplatform.brand.onsite.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "onsite_agreements", indexes = {
        @Index(name = "idx_oa_proj", columnList = "project_id"),
        @Index(name = "idx_oa_inv", columnList = "invitation_id")
})
public class OnsiteAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "invitation_id", nullable = false)
    private Long invitationId;

    @Column(nullable = false)
    private Long brandId;

    @Column(nullable = false)
    private Long talentId;

    @Column(length = 180)
    private String talentEmail;

    @Column(nullable = false, length = 35)
    private String status = "PENDING_ACCEPTANCE"; // PENDING_ACCEPTANCE | PARTIALLY_ACCEPTED | SIGNED

    @Column(precision = 14, scale = 2)
    private BigDecimal totalBudget = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String scopeText;

    @Column(columnDefinition = "TEXT")
    private String deliverablesText;

    @Column(columnDefinition = "TEXT")
    private String scheduleAndTravelText;

    @Column(columnDefinition = "TEXT")
    private String usageRightsText;

    @Column(columnDefinition = "TEXT")
    private String cancellationTermsText;

    @Column(nullable = false)
    private boolean brandAccepted = false;
    private LocalDateTime brandAcceptedAt;
    @Column(length = 180)
    private String brandSignatureName;
    @Column(columnDefinition = "LONGTEXT")
    private String brandSignatureData;

    @Column(nullable = false)
    private boolean talentAccepted = false;
    private LocalDateTime talentAcceptedAt;
    @Column(length = 180)
    private String talentSignatureName;
    @Column(columnDefinition = "LONGTEXT")
    private String talentSignatureData;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getInvitationId() { return invitationId; }
    public void setInvitationId(Long invitationId) { this.invitationId = invitationId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Long getTalentId() { return talentId; }
    public void setTalentId(Long talentId) { this.talentId = talentId; }
    public String getTalentEmail() { return talentEmail; }
    public void setTalentEmail(String talentEmail) { this.talentEmail = talentEmail; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getTotalBudget() { return totalBudget; }
    public void setTotalBudget(BigDecimal totalBudget) { this.totalBudget = totalBudget; }
    public String getScopeText() { return scopeText; }
    public void setScopeText(String scopeText) { this.scopeText = scopeText; }
    public String getDeliverablesText() { return deliverablesText; }
    public void setDeliverablesText(String deliverablesText) { this.deliverablesText = deliverablesText; }
    public String getScheduleAndTravelText() { return scheduleAndTravelText; }
    public void setScheduleAndTravelText(String scheduleAndTravelText) { this.scheduleAndTravelText = scheduleAndTravelText; }
    public String getUsageRightsText() { return usageRightsText; }
    public void setUsageRightsText(String usageRightsText) { this.usageRightsText = usageRightsText; }
    public String getCancellationTermsText() { return cancellationTermsText; }
    public void setCancellationTermsText(String cancellationTermsText) { this.cancellationTermsText = cancellationTermsText; }
    public boolean isBrandAccepted() { return brandAccepted; }
    public void setBrandAccepted(boolean brandAccepted) { this.brandAccepted = brandAccepted; }
    public LocalDateTime getBrandAcceptedAt() { return brandAcceptedAt; }
    public void setBrandAcceptedAt(LocalDateTime brandAcceptedAt) { this.brandAcceptedAt = brandAcceptedAt; }
    public String getBrandSignatureName() { return brandSignatureName; }
    public void setBrandSignatureName(String brandSignatureName) { this.brandSignatureName = brandSignatureName; }
    public String getBrandSignatureData() { return brandSignatureData; }
    public void setBrandSignatureData(String brandSignatureData) { this.brandSignatureData = brandSignatureData; }
    public boolean isTalentAccepted() { return talentAccepted; }
    public void setTalentAccepted(boolean talentAccepted) { this.talentAccepted = talentAccepted; }
    public LocalDateTime getTalentAcceptedAt() { return talentAcceptedAt; }
    public void setTalentAcceptedAt(LocalDateTime talentAcceptedAt) { this.talentAcceptedAt = talentAcceptedAt; }
    public String getTalentSignatureName() { return talentSignatureName; }
    public void setTalentSignatureName(String talentSignatureName) { this.talentSignatureName = talentSignatureName; }
    public String getTalentSignatureData() { return talentSignatureData; }
    public void setTalentSignatureData(String talentSignatureData) { this.talentSignatureData = talentSignatureData; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
