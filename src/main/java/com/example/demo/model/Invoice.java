package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_invoices", indexes = {
        @Index(name = "idx_frinv_num", columnList = "invoiceNumber", unique = true),
        @Index(name = "idx_frinv_req", columnList = "face_request_id"),
        @Index(name = "idx_frinv_pr", columnList = "payment_request_id", unique = true),
        @Index(name = "idx_frinv_ph", columnList = "production_house_id")
})
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String invoiceNumber;

    @Column(nullable = false)
    private long sequenceNo;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(name = "payment_request_id", nullable = false, unique = true)
    private Long paymentRequestId;

    private Long razorpayTransactionId;

    @Column(name = "production_house_id", nullable = false)
    private Long productionHouseId;

    @Column(nullable = false)
    private Long castingCompanyId;

    @Column(nullable = false, length = 220)
    private String castingCompanyName;

    @Column(length = 600)
    private String castingCompanyAddress;

    @Column(length = 120)
    private String castingCompanyState;

    @Column(length = 40)
    private String castingCompanyGstin;

    @Column(length = 30)
    private String castingCompanyPan;

    @Column(nullable = false, length = 220)
    private String productionHouseName;

    @Column(length = 600)
    private String productionHouseAddress;

    @Column(length = 120)
    private String productionHouseState;

    @Column(length = 40)
    private String productionHouseGstin;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal actorAdvancesPassThrough = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal serviceFeeAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal gstRatePercent = BigDecimal.ZERO;

    @Column(nullable = false, length = 20)
    private String gstSupplyType = "CGST_SGST";

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal gstAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(length = 80)
    private String razorpayOrderId;

    @Column(length = 80)
    private String razorpayPaymentId;

    @Column(length = 60)
    private String paymentMethod;

    private LocalDateTime paymentDate;

    @Column(nullable = false, length = 30)
    private String status = "PAID"; // PAID, PARTIALLY_REFUNDED, REFUNDED

    @Column(nullable = false)
    private boolean immutable = true;

    @Column(nullable = false)
    private LocalDateTime issuedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
    public long getSequenceNo() { return sequenceNo; }
    public void setSequenceNo(long sequenceNo) { this.sequenceNo = sequenceNo; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getPaymentRequestId() { return paymentRequestId; }
    public void setPaymentRequestId(Long paymentRequestId) { this.paymentRequestId = paymentRequestId; }
    public Long getRazorpayTransactionId() { return razorpayTransactionId; }
    public void setRazorpayTransactionId(Long razorpayTransactionId) { this.razorpayTransactionId = razorpayTransactionId; }
    public Long getProductionHouseId() { return productionHouseId; }
    public void setProductionHouseId(Long productionHouseId) { this.productionHouseId = productionHouseId; }
    public Long getCastingCompanyId() { return castingCompanyId; }
    public void setCastingCompanyId(Long castingCompanyId) { this.castingCompanyId = castingCompanyId; }
    public String getCastingCompanyName() { return castingCompanyName; }
    public void setCastingCompanyName(String castingCompanyName) { this.castingCompanyName = castingCompanyName; }
    public String getCastingCompanyAddress() { return castingCompanyAddress; }
    public void setCastingCompanyAddress(String castingCompanyAddress) { this.castingCompanyAddress = castingCompanyAddress; }
    public String getCastingCompanyState() { return castingCompanyState; }
    public void setCastingCompanyState(String castingCompanyState) { this.castingCompanyState = castingCompanyState; }
    public String getCastingCompanyGstin() { return castingCompanyGstin; }
    public void setCastingCompanyGstin(String castingCompanyGstin) { this.castingCompanyGstin = castingCompanyGstin; }
    public String getCastingCompanyPan() { return castingCompanyPan; }
    public void setCastingCompanyPan(String castingCompanyPan) { this.castingCompanyPan = castingCompanyPan; }
    public String getProductionHouseName() { return productionHouseName; }
    public void setProductionHouseName(String productionHouseName) { this.productionHouseName = productionHouseName; }
    public String getProductionHouseAddress() { return productionHouseAddress; }
    public void setProductionHouseAddress(String productionHouseAddress) { this.productionHouseAddress = productionHouseAddress; }
    public String getProductionHouseState() { return productionHouseState; }
    public void setProductionHouseState(String productionHouseState) { this.productionHouseState = productionHouseState; }
    public String getProductionHouseGstin() { return productionHouseGstin; }
    public void setProductionHouseGstin(String productionHouseGstin) { this.productionHouseGstin = productionHouseGstin; }
    public BigDecimal getActorAdvancesPassThrough() { return actorAdvancesPassThrough; }
    public void setActorAdvancesPassThrough(BigDecimal actorAdvancesPassThrough) { this.actorAdvancesPassThrough = actorAdvancesPassThrough; }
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
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public LocalDateTime getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDateTime paymentDate) { this.paymentDate = paymentDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isImmutable() { return immutable; }
    public void setImmutable(boolean immutable) { this.immutable = immutable; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }
}
