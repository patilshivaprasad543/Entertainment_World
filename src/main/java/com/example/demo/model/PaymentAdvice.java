package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_payment_advices", indexes = {
        @Index(name = "idx_frpa_num", columnList = "adviceNumber", unique = true),
        @Index(name = "idx_frpa_ap", columnList = "actor_payment_id", unique = true),
        @Index(name = "idx_frpa_req", columnList = "face_request_id")
})
public class PaymentAdvice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String adviceNumber;

    @Column(name = "face_request_id", nullable = false)
    private Long faceRequestId;

    @Column(name = "actor_payment_id", nullable = false, unique = true)
    private Long actorPaymentId;

    @Column(nullable = false)
    private Long artistId;

    @Column(nullable = false, length = 160)
    private String actorName;

    @Column(length = 40)
    private String maskedPan;

    @Column(length = 100)
    private String maskedDestination;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal grossAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal tdsRatePercent = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal tdsAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal netPaidAmount = BigDecimal.ZERO;

    @Column(length = 40)
    private String paymentMethod;

    @Column(length = 120)
    private String transactionRef;

    private LocalDate paymentDate;

    @Column(nullable = false)
    private LocalDateTime issuedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getAdviceNumber() { return adviceNumber; }
    public void setAdviceNumber(String adviceNumber) { this.adviceNumber = adviceNumber; }
    public Long getFaceRequestId() { return faceRequestId; }
    public void setFaceRequestId(Long faceRequestId) { this.faceRequestId = faceRequestId; }
    public Long getActorPaymentId() { return actorPaymentId; }
    public void setActorPaymentId(Long actorPaymentId) { this.actorPaymentId = actorPaymentId; }
    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getMaskedPan() { return maskedPan; }
    public void setMaskedPan(String maskedPan) { this.maskedPan = maskedPan; }
    public String getMaskedDestination() { return maskedDestination; }
    public void setMaskedDestination(String maskedDestination) { this.maskedDestination = maskedDestination; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public BigDecimal getTdsRatePercent() { return tdsRatePercent; }
    public void setTdsRatePercent(BigDecimal tdsRatePercent) { this.tdsRatePercent = tdsRatePercent; }
    public BigDecimal getTdsAmount() { return tdsAmount; }
    public void setTdsAmount(BigDecimal tdsAmount) { this.tdsAmount = tdsAmount; }
    public BigDecimal getNetPaidAmount() { return netPaidAmount; }
    public void setNetPaidAmount(BigDecimal netPaidAmount) { this.netPaidAmount = netPaidAmount; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String transactionRef) { this.transactionRef = transactionRef; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }
}
