package com.example.demo.model;

public enum UserRole {
    ADMIN("Admin", "/dashboards/admin.html"),
    ACTOR("Professionals", "/dashboards/unified.html"),
    INFLUENCER("Influencer", "/dashboards/unified.html"),
    VENDOR("Vendors Management", "/dashboards/vendors.html"),
    EVENT_MANAGEMENT("Event Management", "/dashboards/events.html"),
    CASTING("Casting Productions", "/dashboard.html"),
    PRODUCTION_HOUSE("Production House", "/dashboards/production-house.html"),
    BRAND("Brand Promotions", "/dashboards/brands.html"),
    USER("Users & Audience", "/dashboards/unified.html"),
    INVESTOR("Investors", "/dashboards/investor.html");

    private final String displayName;
    private final String dashboardUrl;

    UserRole(String displayName, String dashboardUrl) {
        this.displayName = displayName;
        this.dashboardUrl = dashboardUrl;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDashboardUrl() {
        return dashboardUrl;
    }
}
