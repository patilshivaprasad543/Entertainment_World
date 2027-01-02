package com.example.demo.mainph.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "mph_signatures", indexes = {
        @Index(name = "idx_mph_sig_ver", columnList = "agreement_version_id"),
        @Index(name = "idx_mph_sig_deal", columnList = "deal_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_mph_sig_ver_role", columnNames = {"agreement_version_id", "signer_role"})
})
public class MainPhSignature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Long dealId;

    @Column(name = "agreement_version_id", nullable = false)
    private Long agreementVersionId;

    @Column(name = "signer_user_id", nullable = false)
    private Long signerUserId;

    @Column(name = "signer_role", nullable = false, length = 30)
    private String signerRole; // ADMIN, INVESTOR

    @Column(nullable = false, length = 160)
    private String signerName;

    @Column(nullable = false, length = 60)
    private String providerName; // e.g. TEST_MODE

    @Column(nullable = false, length = 120)
    private String providerReferenceId;

    @Column(nullable = false, length = 64)
    private String documentHash;

    @Column(nullable = false)
    private LocalDateTime signedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDealId() { return dealId; }
    public void setDealId(Long dealId) { this.dealId = dealId; }

    public Long getAgreementVersionId() { return agreementVersionId; }
    public void setAgreementVersionId(Long agreementVersionId) { this.agreementVersionId = agreementVersionId; }

    public Long getSignerUserId() { return signerUserId; }
    public void setSignerUserId(Long signerUserId) { this.signerUserId = signerUserId; }

    public String getSignerRole() { return signerRole; }
    public void setSignerRole(String signerRole) { this.signerRole = signerRole; }

    public String getSignerName() { return signerName; }
    public void setSignerName(String signerName) { this.signerName = signerName; }

    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }

    public String getProviderReferenceId() { return providerReferenceId; }
    public void setProviderReferenceId(String providerReferenceId) { this.providerReferenceId = providerReferenceId; }

    public String getDocumentHash() { return documentHash; }
    public void setDocumentHash(String documentHash) { this.documentHash = documentHash; }

    public LocalDateTime getSignedAt() { return signedAt; }
    public void setSignedAt(LocalDateTime signedAt) { this.signedAt = signedAt; }
}
