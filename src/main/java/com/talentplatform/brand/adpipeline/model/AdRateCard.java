package com.talentplatform.brand.adpipeline.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ew_ad_rate_card")
public class AdRateCard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===== Homepage: Hero Top Banner (5 rates, NO hardcoded defaults) =====
    @Column(precision = 12, scale = 2)
    private BigDecimal heroTopPerDay;

    @Column(precision = 12, scale = 2)
    private BigDecimal heroTopStdShift;

    @Column(precision = 12, scale = 2)
    private BigDecimal heroTopPrimeShift;

    @Column(precision = 12, scale = 2)
    private BigDecimal heroTopPer1kViews;

    @Column(precision = 12, scale = 2)
    private BigDecimal heroTopPerClick;

    // ===== Homepage: Mid-Page Spotlight (5 rates, NO hardcoded defaults) =====
    @Column(precision = 12, scale = 2)
    private BigDecimal midPagePerDay;

    @Column(precision = 12, scale = 2)
    private BigDecimal midPageStdShift;

    @Column(precision = 12, scale = 2)
    private BigDecimal midPagePrimeShift;

    @Column(precision = 12, scale = 2)
    private BigDecimal midPagePer1kViews;

    @Column(precision = 12, scale = 2)
    private BigDecimal midPagePerClick;

    // ===== OTT Pre-Roll Video Ad (3 rates, NO hardcoded defaults) =====
    @Column(precision = 12, scale = 2)
    private BigDecimal ottPreRollPerDay;

    @Column(precision = 12, scale = 2)
    private BigDecimal ottPreRollPer1kViews;

    @Column(precision = 12, scale = 2)
    private BigDecimal ottPreRollPerClick;

    // ===== OTT Mid-Roll Video Ad (3 rates, NO hardcoded defaults) =====
    @Column(precision = 12, scale = 2)
    private BigDecimal ottMidRollPerDay;

    @Column(precision = 12, scale = 2)
    private BigDecimal ottMidRollPer1kViews;

    @Column(precision = 12, scale = 2)
    private BigDecimal ottMidRollPerClick;

    @Column(length = 120)
    private String updatedBy;

    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public BigDecimal getHeroTopPerDay() { return heroTopPerDay; }
    public void setHeroTopPerDay(BigDecimal heroTopPerDay) { this.heroTopPerDay = heroTopPerDay; }

    public BigDecimal getHeroTopStdShift() { return heroTopStdShift; }
    public void setHeroTopStdShift(BigDecimal heroTopStdShift) { this.heroTopStdShift = heroTopStdShift; }

    public BigDecimal getHeroTopPrimeShift() { return heroTopPrimeShift; }
    public void setHeroTopPrimeShift(BigDecimal heroTopPrimeShift) { this.heroTopPrimeShift = heroTopPrimeShift; }

    public BigDecimal getHeroTopPer1kViews() { return heroTopPer1kViews; }
    public void setHeroTopPer1kViews(BigDecimal heroTopPer1kViews) { this.heroTopPer1kViews = heroTopPer1kViews; }

    public BigDecimal getHeroTopPerClick() { return heroTopPerClick; }
    public void setHeroTopPerClick(BigDecimal heroTopPerClick) { this.heroTopPerClick = heroTopPerClick; }

    public BigDecimal getMidPagePerDay() { return midPagePerDay; }
    public void setMidPagePerDay(BigDecimal midPagePerDay) { this.midPagePerDay = midPagePerDay; }

    public BigDecimal getMidPageStdShift() { return midPageStdShift; }
    public void setMidPageStdShift(BigDecimal midPageStdShift) { this.midPageStdShift = midPageStdShift; }

    public BigDecimal getMidPagePrimeShift() { return midPagePrimeShift; }
    public void setMidPagePrimeShift(BigDecimal midPagePrimeShift) { this.midPagePrimeShift = midPagePrimeShift; }

    public BigDecimal getMidPagePer1kViews() { return midPagePer1kViews; }
    public void setMidPagePer1kViews(BigDecimal midPagePer1kViews) { this.midPagePer1kViews = midPagePer1kViews; }

    public BigDecimal getMidPagePerClick() { return midPagePerClick; }
    public void setMidPagePerClick(BigDecimal midPagePerClick) { this.midPagePerClick = midPagePerClick; }

    public BigDecimal getOttPreRollPerDay() { return ottPreRollPerDay; }
    public void setOttPreRollPerDay(BigDecimal ottPreRollPerDay) { this.ottPreRollPerDay = ottPreRollPerDay; }

    public BigDecimal getOttPreRollPer1kViews() { return ottPreRollPer1kViews; }
    public void setOttPreRollPer1kViews(BigDecimal ottPreRollPer1kViews) { this.ottPreRollPer1kViews = ottPreRollPer1kViews; }

    public BigDecimal getOttPreRollPerClick() { return ottPreRollPerClick; }
    public void setOttPreRollPerClick(BigDecimal ottPreRollPerClick) { this.ottPreRollPerClick = ottPreRollPerClick; }

    public BigDecimal getOttMidRollPerDay() { return ottMidRollPerDay; }
    public void setOttMidRollPerDay(BigDecimal ottMidRollPerDay) { this.ottMidRollPerDay = ottMidRollPerDay; }

    public BigDecimal getOttMidRollPer1kViews() { return ottMidRollPer1kViews; }
    public void setOttMidRollPer1kViews(BigDecimal ottMidRollPer1kViews) { this.ottMidRollPer1kViews = ottMidRollPer1kViews; }

    public BigDecimal getOttMidRollPerClick() { return ottMidRollPerClick; }
    public void setOttMidRollPerClick(BigDecimal ottMidRollPerClick) { this.ottMidRollPerClick = ottMidRollPerClick; }

    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
