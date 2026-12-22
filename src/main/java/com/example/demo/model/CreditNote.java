package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_credit_notes", indexes = {
        @Index(name = "idx_frcn_num", columnList = "creditNoteNumber", unique = true),
        @Index(name = "idx_frcn_inv", columnList = "invoice_id"),
        @Index(name = "idx_frcn_req", columnList = "face_request_id")
})
public class CreditNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String creditNoteNumber;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(length = 48)
    private String invoiceNumber;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    private Long paymentRequestId;

    @Column(nullable = false, unique = true)
    private Long refundId;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal advanceRefundAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal serviceFeeRefundAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal gstRefundAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal totalCreditAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDateTime issuedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getCreditNoteNumber() { return creditNoteNumber; }
    public void setCreditNoteNumber(String creditNoteNumber) { this.creditNoteNumber = creditNoteNumber; }
    public Long getInvoiceId() { return invoiceId; }
    public void setInvoiceId(Long invoiceId) { this.invoiceId = invoiceId; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getPaymentRequestId() { return paymentRequestId; }
    public void setPaymentRequestId(Long paymentRequestId) { this.paymentRequestId = paymentRequestId; }
    public Long getRefundId() { return refundId; }
    public void setRefundId(Long refundId) { this.refundId = refundId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public BigDecimal getAdvanceRefundAmount() { return advanceRefundAmount; }
    public void setAdvanceRefundAmount(BigDecimal advanceRefundAmount) { this.advanceRefundAmount = advanceRefundAmount; }
    public BigDecimal getServiceFeeRefundAmount() { return serviceFeeRefundAmount; }
    public void setServiceFeeRefundAmount(BigDecimal serviceFeeRefundAmount) { this.serviceFeeRefundAmount = serviceFeeRefundAmount; }
    public BigDecimal getGstRefundAmount() { return gstRefundAmount; }
    public void setGstRefundAmount(BigDecimal gstRefundAmount) { this.gstRefundAmount = gstRefundAmount; }
    public BigDecimal getTotalCreditAmount() { return totalCreditAmount; }
    public void setTotalCreditAmount(BigDecimal totalCreditAmount) { this.totalCreditAmount = totalCreditAmount; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }
}
