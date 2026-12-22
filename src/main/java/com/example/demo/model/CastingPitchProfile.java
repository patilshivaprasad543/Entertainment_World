package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "casting_pitch_profiles", indexes = {
        @Index(name = "idx_cpp_company_fy", columnList = "casting_company_id,financial_year")
})
public class CastingPitchProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "casting_company_id")
    private Long castingCompanyId;

    @Column(name = "production_house_id")
    private Long productionHouseId;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "production_project_id")
    private Long productionProjectId;

    @Column(name = "financial_year", nullable = false, length = 16)
    private String financialYear = "2026-27";

    @Column(name = "max_offerees_allowed", nullable = false)
    private int maxOffereesAllowed = 200;

    @Column(name = "current_offerees_count", nullable = false)
    private int currentOffereesCount = 0;

    @Column(name = "offeree_user_ids_json", columnDefinition = "TEXT")
    private String offereeUserIdsJson;

    @Column(name = "admin_approval_status", nullable = false, length = 32)
    private String adminApprovalStatus = "PENDING_REVIEW"; // PENDING_REVIEW, APPROVED, REJECTED

    @Column(name = "incorporation_certificate_url", length = 500)
    private String incorporationCertificateUrl;

    @Column(name = "registered_valuer_report_url", length = 500)
    private String registeredValuerReportUrl;

    @Column(name = "board_resolution_url", length = 500)
    private String boardResolutionUrl;

    @Column(name = "admin_remarks", length = 500)
    private String adminRemarks;

    @Column(name = "reviewed_by", length = 150)
    private String reviewedBy;

    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public CastingPitchProfile() {}

    public Long getId() { return id; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getProductionProjectId() { return productionProjectId; }
    public void setProductionProjectId(Long productionProjectId) { this.productionProjectId = productionProjectId; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public int getMaxOffereesAllowed() { return maxOffereesAllowed; }
    public void setMaxOffereesAllowed(int maxOffereesAllowed) { this.maxOffereesAllowed = maxOffereesAllowed; }
    public int getCurrentOffereesCount() { return currentOffereesCount; }
    public void setCurrentOffereesCount(int currentOffereesCount) { this.currentOffereesCount = currentOffereesCount; }
    public String getOffereeUserIdsJson() { return offereeUserIdsJson; }
    public void setOffereeUserIdsJson(String offereeUserIdsJson) { this.offereeUserIdsJson = offereeUserIdsJson; }
    public String getAdminApprovalStatus() { return adminApprovalStatus; }
    public void setAdminApprovalStatus(String adminApprovalStatus) { this.adminApprovalStatus = adminApprovalStatus; }
    public String getIncorporationCertificateUrl() { return incorporationCertificateUrl; }
    public void setIncorporationCertificateUrl(String incorporationCertificateUrl) { this.incorporationCertificateUrl = incorporationCertificateUrl; }
    public String getRegisteredValuerReportUrl() { return registeredValuerReportUrl; }
    public void setRegisteredValuerReportUrl(String registeredValuerReportUrl) { this.registeredValuerReportUrl = registeredValuerReportUrl; }
    public String getBoardResolutionUrl() { return boardResolutionUrl; }
    public void setBoardResolutionUrl(String boardResolutionUrl) { this.boardResolutionUrl = boardResolutionUrl; }
    public String getAdminRemarks() { return adminRemarks; }
    public void setAdminRemarks(String adminRemarks) { this.adminRemarks = adminRemarks; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
