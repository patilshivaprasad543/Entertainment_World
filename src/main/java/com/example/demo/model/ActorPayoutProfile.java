package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_actor_payout_profiles", indexes = {
        @Index(name = "idx_frapp_artist", columnList = "artist_id", unique = true),
        @Index(name = "idx_frapp_user", columnList = "user_account_id")
})
public class ActorPayoutProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "artist_id", nullable = false, unique = true)
    private Long artistId;

    @Column(name = "user_account_id")
    private Long userAccountId;

    @Column(nullable = false, length = 20)
    private String preferredMode = "BANK"; // BANK or UPI

    @Column(columnDefinition = "TEXT")
    private String accountHolderNameEnc;

    @Column(columnDefinition = "TEXT")
    private String bankNameEnc;

    @Column(columnDefinition = "TEXT")
    private String accountNumberEnc;

    @Column(columnDefinition = "TEXT")
    private String ifscCodeEnc;

    @Column(columnDefinition = "TEXT")
    private String upiIdEnc;

    @Column(columnDefinition = "TEXT")
    private String panNumberEnc;

    @Column(length = 40)
    private String maskedAccount;

    @Column(length = 80)
    private String maskedUpi;

    @Column(length = 30)
    private String maskedPan;

    @Column(nullable = false)
    private boolean verified = false;

    @Column(length = 160)
    private String verifiedBy;

    private LocalDateTime verifiedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getArtistId() { return artistId; }
    public void setArtistId(Long artistId) { this.artistId = artistId; }
    public Long getUserAccountId() { return userAccountId; }
    public void setUserAccountId(Long userAccountId) { this.userAccountId = userAccountId; }
    public String getPreferredMode() { return preferredMode; }
    public void setPreferredMode(String preferredMode) { this.preferredMode = preferredMode; }
    public String getAccountHolderNameEnc() { return accountHolderNameEnc; }
    public void setAccountHolderNameEnc(String accountHolderNameEnc) { this.accountHolderNameEnc = accountHolderNameEnc; }
    public String getBankNameEnc() { return bankNameEnc; }
    public void setBankNameEnc(String bankNameEnc) { this.bankNameEnc = bankNameEnc; }
    public String getAccountNumberEnc() { return accountNumberEnc; }
    public void setAccountNumberEnc(String accountNumberEnc) { this.accountNumberEnc = accountNumberEnc; }
    public String getIfscCodeEnc() { return ifscCodeEnc; }
    public void setIfscCodeEnc(String ifscCodeEnc) { this.ifscCodeEnc = ifscCodeEnc; }
    public String getUpiIdEnc() { return upiIdEnc; }
    public void setUpiIdEnc(String upiIdEnc) { this.upiIdEnc = upiIdEnc; }
    public String getPanNumberEnc() { return panNumberEnc; }
    public void setPanNumberEnc(String panNumberEnc) { this.panNumberEnc = panNumberEnc; }
    public String getMaskedAccount() { return maskedAccount; }
    public void setMaskedAccount(String maskedAccount) { this.maskedAccount = maskedAccount; }
    public String getMaskedUpi() { return maskedUpi; }
    public void setMaskedUpi(String maskedUpi) { this.maskedUpi = maskedUpi; }
    public String getMaskedPan() { return maskedPan; }
    public void setMaskedPan(String maskedPan) { this.maskedPan = maskedPan; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
