package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_payment_requests", indexes = {
        @Index(name = "idx_frpr_req", columnList = "face_request_id"),
        @Index(name = "idx_frpr_ph", columnList = "production_house_id"),
        @Index(name = "idx_frpr_cc", columnList = "casting_company_id"),
        @Index(name = "idx_frpr_status", columnList = "status")
})
public class PaymentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String paymentRequestCode;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(nullable = false)
    private Long agreementId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(name = "casting_company_id", nullable = false)
    private Long castingCompanyId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal actorAdvancesTotal = BigDecimal.ZERO;

    @Column(nullable = false, length = 20)
    private String serviceFeeType = "PERCENTAGE";

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal serviceFeeRate = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal serviceFeeAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal gstRatePercent = BigDecimal.ZERO;

    @Column(nullable = false, length = 20)
    private String gstSupplyType = "CGST_SGST"; // CGST_SGST or IGST

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal gstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal estimatedTdsAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal totalPayableAmount = BigDecimal.ZERO;

    private LocalDate dueDate;

    @Column(length = 40)
    private String paymentChannel; // RAZORPAY, OFFLINE_BANK, OFFLINE_CHEQUE

    @Column(nullable = false, length = 40)
    private String status = "SENT"; // SENT, PENDING, FAILED, OFFLINE_PENDING_APPROVAL, PAID, FUNDS_CONFIRMED, PARTIALLY_REFUNDED, REFUNDED, CANCELLED

    @Column(length = 80)
    private String latestRazorpayOrderId;

    @Column(length = 80)
    private String latestRazorpayPaymentId;

    @Column(length = 60)
    private String latestPaymentMethod;

    @Column(length = 40)
    private String offlineMethod; // BANK_TRANSFER, CHEQUE

    @Column(length = 120)
    private String offlineReferenceNo;

    @Column(length = 260)
    private String offlineReceiptPath;

    @Column(length = 500)
    private String offlineNote;

    private LocalDateTime offlineSubmittedAt;

    @Column(length = 160)
    private String offlineApprovedBy;

    private LocalDateTime paidAt;

    @Column(nullable = false)
    private boolean fundsConfirmed = false;

    private LocalDateTime fundsConfirmedAt;

    @Column(length = 160)
    private String fundsConfirmedBy;

    @Column(nullable = false)
    private boolean autoConfirmed = false;

    private LocalDateTime actorPayoutDeadlineAt;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String selectedBreakdownJson;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false, length = 30)
    private String requestType = "CONTACT_RELEASE"; // CONTACT_RELEASE or LEGACY_ESCROW

    @Column(nullable = false)
    private int candidateCount = 0;

    @Column(precision = 14, scale = 2)
    private BigDecimal feePerCandidate = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String releasedProfileIdsJson;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getPaymentRequestCode() { return paymentRequestCode; }
    public void setPaymentRequestCode(String paymentRequestCode) { this.paymentRequestCode = paymentRequestCode; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getAgreementId() { return agreementId; }
    public void setAgreementId(Long agreementId) { this.agreementId = agreementId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public BigDecimal getActorAdvancesTotal() { return actorAdvancesTotal; }
    public void setActorAdvancesTotal(BigDecimal actorAdvancesTotal) { this.actorAdvancesTotal = actorAdvancesTotal; }
    public String getServiceFeeType() { return serviceFeeType; }
    public void setServiceFeeType(String serviceFeeType) { this.serviceFeeType = serviceFeeType; }
    public BigDecimal getServiceFeeRate() { return serviceFeeRate; }
    public void setServiceFeeRate(BigDecimal serviceFeeRate) { this.serviceFeeRate = serviceFeeRate; }
    public BigDecimal getServiceFeeAmount() { return serviceFeeAmount; }
    public void setServiceFeeAmount(BigDecimal serviceFeeAmount) { this.serviceFeeAmount = serviceFeeAmount; }
    public BigDecimal getGstRatePercent() { return gstRatePercent; }
    public void setGstRatePercent(BigDecimal gstRatePercent) { this.gstRatePercent = gstRatePercent; }
    public String getGstSupplyType() { return gstSupplyType; }
    public void setGstSupplyType(String gstSupplyType) { this.gstSupplyType = gstSupplyType; }
    public BigDecimal getCgstAmount() { return cgstAmount; }
    public void setCgstAmount(BigDecimal cgstAmount) { this.cgstAmount = cgstAmount; }
    public BigDecimal getSgstAmount() { return sgstAmount; }
    public void setSgstAmount(BigDecimal sgstAmount) { this.sgstAmount = sgstAmount; }
    public BigDecimal getIgstAmount() { return igstAmount; }
    public void setIgstAmount(BigDecimal igstAmount) { this.igstAmount = igstAmount; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public BigDecimal getEstimatedTdsAmount() { return estimatedTdsAmount; }
    public void setEstimatedTdsAmount(BigDecimal estimatedTdsAmount) { this.estimatedTdsAmount = estimatedTdsAmount; }
    public BigDecimal getTotalPayableAmount() { return totalPayableAmount; }
    public void setTotalPayableAmount(BigDecimal totalPayableAmount) { this.totalPayableAmount = totalPayableAmount; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getPaymentChannel() { return paymentChannel; }
    public void setPaymentChannel(String paymentChannel) { this.paymentChannel = paymentChannel; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getLatestRazorpayOrderId() { return latestRazorpayOrderId; }
    public void setLatestRazorpayOrderId(String latestRazorpayOrderId) { this.latestRazorpayOrderId = latestRazorpayOrderId; }
    public String getLatestRazorpayPaymentId() { return latestRazorpayPaymentId; }
    public void setLatestRazorpayPaymentId(String latestRazorpayPaymentId) { this.latestRazorpayPaymentId = latestRazorpayPaymentId; }
    public String getLatestPaymentMethod() { return latestPaymentMethod; }
    public void setLatestPaymentMethod(String latestPaymentMethod) { this.latestPaymentMethod = latestPaymentMethod; }
    public String getOfflineMethod() { return offlineMethod; }
    public void setOfflineMethod(String offlineMethod) { this.offlineMethod = offlineMethod; }
    public String getOfflineReferenceNo() { return offlineReferenceNo; }
    public void setOfflineReferenceNo(String offlineReferenceNo) { this.offlineReferenceNo = offlineReferenceNo; }
    public String getOfflineReceiptPath() { return offlineReceiptPath; }
    public void setOfflineReceiptPath(String offlineReceiptPath) { this.offlineReceiptPath = offlineReceiptPath; }
    public String getOfflineNote() { return offlineNote; }
    public void setOfflineNote(String offlineNote) { this.offlineNote = offlineNote; }
    public LocalDateTime getOfflineSubmittedAt() { return offlineSubmittedAt; }
    public void setOfflineSubmittedAt(LocalDateTime offlineSubmittedAt) { this.offlineSubmittedAt = offlineSubmittedAt; }
    public String getOfflineApprovedBy() { return offlineApprovedBy; }
    public void setOfflineApprovedBy(String offlineApprovedBy) { this.offlineApprovedBy = offlineApprovedBy; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public boolean isFundsConfirmed() { return fundsConfirmed; }
    public void setFundsConfirmed(boolean fundsConfirmed) { this.fundsConfirmed = fundsConfirmed; }
    public LocalDateTime getFundsConfirmedAt() { return fundsConfirmedAt; }
    public void setFundsConfirmedAt(LocalDateTime fundsConfirmedAt) { this.fundsConfirmedAt = fundsConfirmedAt; }
    public String getFundsConfirmedBy() { return fundsConfirmedBy; }
    public void setFundsConfirmedBy(String fundsConfirmedBy) { this.fundsConfirmedBy = fundsConfirmedBy; }
    public boolean isAutoConfirmed() { return autoConfirmed; }
    public void setAutoConfirmed(boolean autoConfirmed) { this.autoConfirmed = autoConfirmed; }
    public LocalDateTime getActorPayoutDeadlineAt() { return actorPayoutDeadlineAt; }
    public void setActorPayoutDeadlineAt(LocalDateTime actorPayoutDeadlineAt) { this.actorPayoutDeadlineAt = actorPayoutDeadlineAt; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
    public void setRefundedAmount(BigDecimal refundedAmount) { this.refundedAmount = refundedAmount; }
    public String getSelectedBreakdownJson() { return selectedBreakdownJson; }
    public void setSelectedBreakdownJson(String selectedBreakdownJson) { this.selectedBreakdownJson = selectedBreakdownJson; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getRequestType() { return requestType == null ? "CONTACT_RELEASE" : requestType; }
    public void setRequestType(String requestType) { this.requestType = requestType; }
    public int getCandidateCount() { return candidateCount; }
    public void setCandidateCount(int candidateCount) { this.candidateCount = candidateCount; }
    public BigDecimal getFeePerCandidate() { return feePerCandidate == null ? BigDecimal.ZERO : feePerCandidate; }
    public void setFeePerCandidate(BigDecimal feePerCandidate) { this.feePerCandidate = feePerCandidate; }
    public String getReleasedProfileIdsJson() { return releasedProfileIdsJson; }
    public void setReleasedProfileIdsJson(String releasedProfileIdsJson) { this.releasedProfileIdsJson = releasedProfileIdsJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
