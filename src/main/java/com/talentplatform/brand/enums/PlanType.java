package com.talentplatform.brand.enums;

public enum PlanType {
    FREE(0, 0, 1, 1, 0, 0, "Basic profile stats"),
    STARTER(1999, 0, 5, 3, 5, 20, "Basic"),
    PRO(4999, 0, 20, 10, Integer.MAX_VALUE, 200, "Advanced"),
    ENTERPRISE(9999, 0, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, 1000, "Advanced"),
    // Kept for rows created by earlier versions of the Brand module.
    BASIC(999, 9590, 1, 1, 5, 20, "Basic · 1 Active Project"),
    PREMIUM_1499(1499, 14390, 5, 5, 10, 50, "Premium · 5 Active Projects"),
    PRO_3999(3999, 38390, 20, 10, Integer.MAX_VALUE, 200, "Pro · 20 Active Projects"),
    // Merged Brand plans (Monthly + Annual with 2 months free).
    BRAND_STARTER(1999, 19990, 5, 1, 5, 30, "Basic · Basic profile stats"),
    BRAND_GROWTH(4999, 49990, 20, 3, Integer.MAX_VALUE, 150, "Advanced · Engagement & reach insights"),
    BRAND_AGENCY(9999, 99990, Integer.MAX_VALUE, 6, Integer.MAX_VALUE, Integer.MAX_VALUE, "Advanced · Full campaign analytics");

    private final int monthlyPriceInr;
    private final int annualPriceInr;
    private final int activeCampaignLimit;
    private final int teamSeatsLimit;
    private final int aiMatchesPerCampaign;
    private final int contactUnlocksPerMonth;
    private final String metricsLabel;

    PlanType(int monthlyPriceInr, int annualPriceInr, int activeCampaignLimit, int teamSeatsLimit,
            int aiMatchesPerCampaign, int contactUnlocksPerMonth, String metricsLabel) {
        this.monthlyPriceInr = monthlyPriceInr;
        this.annualPriceInr = annualPriceInr;
        this.activeCampaignLimit = activeCampaignLimit;
        this.teamSeatsLimit = teamSeatsLimit;
        this.aiMatchesPerCampaign = aiMatchesPerCampaign;
        this.contactUnlocksPerMonth = contactUnlocksPerMonth;
        this.metricsLabel = metricsLabel;
    }

    public int getMonthlyPriceInr() { return monthlyPriceInr; }
    public int getAnnualPriceInr() { return annualPriceInr; }
    public int getActiveCampaignLimit() { return activeCampaignLimit; }
    public int getPromoVideosPerMonth() {
        return switch (this) {
            case BASIC, STARTER, BRAND_STARTER -> 5;
            case PREMIUM_1499, BRAND_GROWTH -> 10;
            case PRO_3999, PRO, ENTERPRISE, BRAND_AGENCY -> 20;
            default -> 0;
        };
    }
    public static int cycleMultiplier(String billingCycle) {
        if (billingCycle == null) return 1;
        return switch (billingCycle.trim().toUpperCase()) {
            case "QUARTERLY" -> 3;
            case "HALF_YEARLY" -> 6;
            case "ANNUAL" -> 12;
            default -> 1;
        };
    }
    public int getEffectiveActiveCampaignLimit(String billingCycle) {
        if (activeCampaignLimit >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        return activeCampaignLimit * cycleMultiplier(billingCycle);
    }
    public int getEffectivePromoVideoLimit(String billingCycle) {
        int base = getPromoVideosPerMonth();
        if (base >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        return base * cycleMultiplier(billingCycle);
    }
    public int getTeamSeatsLimit() { return teamSeatsLimit; }
    public int getMaxTeamsLimit() {
        return switch (this) {
            case BRAND_AGENCY, ENTERPRISE, PRO, PRO_3999 -> 5;
            case BRAND_GROWTH, STARTER, PREMIUM_1499 -> 2;
            default -> 1;
        };
    }
    public int getAiMatchesPerCampaign() { return aiMatchesPerCampaign; }
    public int getContactUnlocksPerMonth() { return contactUnlocksPerMonth; }
    public String getMetricsLabel() { return metricsLabel; }
    public int getBookingCommissionPercent() { return 0; }
    public boolean isAdsPlan() { return this == BASIC || this == PREMIUM_1499 || this == PRO_3999 || this == BRAND_STARTER || this == BRAND_GROWTH || this == BRAND_AGENCY; }
    public boolean hasAdvancedSearch() { return this != FREE; }
    public boolean hasDetailedAnalytics() { return this != FREE && this != BRAND_STARTER; }
    public boolean canExportReports() { return this != FREE && this != BRAND_STARTER; }
    public boolean canBuildTeams() {
        return this == PREMIUM_1499 || this == PRO_3999 || this == PRO || this == ENTERPRISE || this == BRAND_GROWTH || this == BRAND_AGENCY;
    }
    public String tier() {
        return switch (this) {
            case PREMIUM_1499 -> "STARTER";
            case PRO_3999 -> "PRO";
            default -> name();
        };
    }
    public boolean allowsFeature(String key) {
        return switch (key) {
            case "TEAMS", "CREATOR_REVIEW" -> this == PREMIUM_1499 || this == PRO_3999
                    || this == PRO || this == ENTERPRISE || this == BRAND_GROWTH || this == BRAND_AGENCY;
            case "INFLUENCER_TEAM_BUILDER" -> canBuildTeams();
            default -> true;
        };
    }
}
