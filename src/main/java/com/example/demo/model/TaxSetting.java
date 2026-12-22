package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fr_tax_settings")
public class TaxSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String settingCode = "DEFAULT";

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal gstRatePercent = new BigDecimal("18.00");

    @Column(nullable = false)
    private boolean tdsEnabled = true;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal tdsRatePercent = new BigDecimal("10.00");

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal tdsNoPanRatePercent = new BigDecimal("20.00");

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal tdsThresholdInr = new BigDecimal("30000.00");

    @Column(nullable = false)
    private int actorPayoutDays = 5;

    @Column(nullable = false)
    private boolean autoConfirmReceiptOnCapture = false;

    @Column(length = 200)
    private String platformCompanyName = "Entertainment World Studio Escrow Pvt. Ltd.";

    @Column(length = 30)
    private String platformGstin;

    @Column(length = 20)
    private String platformPan;

    @Column(length = 120)
    private String platformState = "Karnataka";

    @Column(length = 500)
    private String taxNotice = "Tax settings must be confirmed with your accountant before going live.";

    @Column(length = 160)
    private String updatedBy;

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getSettingCode() { return settingCode; }
    public void setSettingCode(String settingCode) { this.settingCode = settingCode; }
    public BigDecimal getGstRatePercent() { return gstRatePercent; }
    public void setGstRatePercent(BigDecimal gstRatePercent) { this.gstRatePercent = gstRatePercent; }
    public boolean isTdsEnabled() { return tdsEnabled; }
    public void setTdsEnabled(boolean tdsEnabled) { this.tdsEnabled = tdsEnabled; }
    public BigDecimal getTdsRatePercent() { return tdsRatePercent; }
    public void setTdsRatePercent(BigDecimal tdsRatePercent) { this.tdsRatePercent = tdsRatePercent; }
    public BigDecimal getTdsNoPanRatePercent() { return tdsNoPanRatePercent; }
    public void setTdsNoPanRatePercent(BigDecimal tdsNoPanRatePercent) { this.tdsNoPanRatePercent = tdsNoPanRatePercent; }
    public BigDecimal getTdsThresholdInr() { return tdsThresholdInr; }
    public void setTdsThresholdInr(BigDecimal tdsThresholdInr) { this.tdsThresholdInr = tdsThresholdInr; }
    public int getActorPayoutDays() { return actorPayoutDays; }
    public void setActorPayoutDays(int actorPayoutDays) { this.actorPayoutDays = actorPayoutDays; }
    public boolean isAutoConfirmReceiptOnCapture() { return autoConfirmReceiptOnCapture; }
    public void setAutoConfirmReceiptOnCapture(boolean autoConfirmReceiptOnCapture) { this.autoConfirmReceiptOnCapture = autoConfirmReceiptOnCapture; }
    public String getPlatformCompanyName() { return platformCompanyName; }
    public void setPlatformCompanyName(String platformCompanyName) { this.platformCompanyName = platformCompanyName; }
    public String getPlatformGstin() { return platformGstin; }
    public void setPlatformGstin(String platformGstin) { this.platformGstin = platformGstin; }
    public String getPlatformPan() { return platformPan; }
    public void setPlatformPan(String platformPan) { this.platformPan = platformPan; }
    public String getPlatformState() { return platformState; }
    public void setPlatformState(String platformState) { this.platformState = platformState; }
    public String getTaxNotice() { return taxNotice; }
    public void setTaxNotice(String taxNotice) { this.taxNotice = taxNotice; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
