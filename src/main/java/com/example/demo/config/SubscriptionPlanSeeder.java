package com.example.demo.config;

import com.example.demo.model.PlatformCommission;
import com.example.demo.model.SubscriptionPlan;
import com.example.demo.model.UserRole;
import com.example.demo.repository.PlatformCommissionRepository;
import com.example.demo.repository.SubscriptionPlanRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class SubscriptionPlanSeeder implements CommandLineRunner {

    private final SubscriptionPlanRepository planRepository;
    private final PlatformCommissionRepository commissionRepository;
    private final JdbcTemplate jdbcTemplate;

    public SubscriptionPlanSeeder(
            SubscriptionPlanRepository planRepository,
            PlatformCommissionRepository commissionRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.planRepository = planRepository;
        this.commissionRepository = commissionRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        ensureBrandPlanColumnsAreVarchar();
        seedPlans();
        seedCommissions();
    }

    private void ensureBrandPlanColumnsAreVarchar() {
        try {
            jdbcTemplate.execute("ALTER TABLE brand_profiles MODIFY COLUMN plan_type VARCHAR(40) NOT NULL DEFAULT 'FREE'");
            jdbcTemplate.execute("ALTER TABLE brand_profiles MODIFY COLUMN subscription_tier VARCHAR(40) NOT NULL DEFAULT 'FREE'");
        } catch (Exception ignored) {
            // H2 or databases where column is already VARCHAR
        }
    }

    private void seedPlans() {
        // Hide legacy BRAND tiers replaced by BRAND_STARTER / BRAND_GROWTH / BRAND_AGENCY
        planRepository.findByOrderByDashboardRoleAscMonthlyPriceAsc().stream()
                .filter(p -> p.getDashboardRole() == UserRole.BRAND
                        && !Set.of("BRAND_STARTER", "BRAND_GROWTH", "BRAND_AGENCY").contains(String.valueOf(p.getTier()).toUpperCase(Locale.ROOT)))
                .forEach(p -> {
                    p.setActive(false);
                    p.setVisible(false);
                    planRepository.save(p);
                });

        // Hide any legacy INFLUENCER or USER (Audience) plans
        planRepository.findByOrderByDashboardRoleAscMonthlyPriceAsc().stream()
                .filter(p -> p.getDashboardRole() == UserRole.INFLUENCER)
                .forEach(p -> {
                    p.setActive(false);
                    p.setVisible(false);
                    planRepository.save(p);
                });

        List<PlanSeed> seeds = List.of(
                // 2. Professional (ACTOR)
                new PlanSeed(UserRole.ACTOR, "FREE", "Professional Basic", 0, 5, 1, 5, 2, 10, 0,
                        "Create Profile|5 Portfolio Video Uploads|5 Project Applications / mo|2 Promotions / mo|10 Wishlist Items|Availability Calendar|Basic Opportunity Search|Standard Support (24h SLA)"),
                new PlanSeed(UserRole.ACTOR, "PREMIUM", "Professional Premium", 199, 20, 1, 25, 10, 100, 5,
                        "20 Portfolio Video Uploads|25 Project Applications / mo|10 Promotions / mo|100 Wishlist Items|Advanced Job & Event Filters|AI Portfolio Builder|Career & Portfolio Analytics|AI Audition Practice (5/mo)|Enhanced Digital Passport & Resume|Priority Casting Boost"),
                new PlanSeed(UserRole.ACTOR, "PRO", "Professional Pro", 399, 50, 1, -1, -1, 500, 20,
                        "50 Portfolio Video Uploads|Unlimited Project Applications|Unlimited Promotions|500 Wishlist Items|All Premium Features|AI Audition Practice (20/mo)|Priority Support (2h VIP SLA)|Top Priority Placement"),

                // 3. Vendors
                new PlanSeed(UserRole.VENDOR, "FREE", "Vendors Basic", 0, 1, 1,
                        "Vendor Profile|1 Listing|5 Photos/Listing|Availability Calendar|Booking Enquiries"),
                new PlanSeed(UserRole.VENDOR, "PREMIUM", "Vendors Premium", 999, 3, 3,
                        "3 Listings|20 Photos/Listing|Advanced Booking Management|360 Venue Tour|Multiple Location Management|Detailed Analytics|3 Team Accounts"),
                new PlanSeed(UserRole.VENDOR, "PRO", "Vendors Pro", 2499, 10, 10,
                        "10 Listings|50 Photos/Listing|Expanded Multi-Location Management|Report Export|10 Team Accounts"),

                // 4. Casting Agency & Production House
                new PlanSeed(UserRole.CASTING, "FREE", "Casting Basic", 0, 1, 1,
                        "Company Profile|1 Active Audition Post|Basic Talent Search|20 Saved Talent"),
                new PlanSeed(UserRole.CASTING, "PREMIUM", "Casting Premium", 999, 5, 3,
                        "5 Active Audition Posts|Advanced Talent Search|AI Talent Matching (20/mo)|Virtual Auditions|Crew Builder|3 Team Accounts"),
                new PlanSeed(UserRole.CASTING, "PRO", "Casting Pro", 2499, 20, 10,
                        "20 Active Audition Posts|AI Talent Matching (100/mo)|Emergency Talent Search|10 Team Accounts|Detailed Recruitment Analytics"),

                // 4b. Production House (Admin-configurable passes; no free tier — pass required before creating projects / face requests)
                new PlanSeed(UserRole.PRODUCTION_HOUSE, "BASIC", "Production Basic", 999, 2, 1, 3, null, null, null,
                        "2 Active Movie Projects|3 Face Requests / month|Shortlist & Confirm Actors|Contact Release & Offer Letters|Basic Production Schedule|1 Team Account"),
                new PlanSeed(UserRole.PRODUCTION_HOUSE, "PREMIUM", "Production Premium", 2499, 10, 3, 15, null, null, null,
                        "10 Active Movie Projects|15 Face Requests / month|Priority Casting Responses|Full Contact Release, Offers & Agreements|Movie Promotion & Influencer Hub|Movies & Reels Library|Production Schedule & Attendance|3 Team Accounts"),
                new PlanSeed(UserRole.PRODUCTION_HOUSE, "PRO", "Production Pro", 4999, -1, 10, -1, null, null, null,
                        "Unlimited Movie Projects|Unlimited Face Requests|Priority Casting & VIP Support|Full Contact Release, Offers & Agreements|Movie Promotion & Influencer Hub|Movies & Reels & Casting Posts|Full Schedule, Attendance & Analytics|10 Team Accounts"),

                // 5. Brands & Advertisement Agencies (Basic / Premium / Pro mapped to live PlanType tiers)
                new PlanSeed(UserRole.BRAND, "BRAND_STARTER", "Brand Basic", 1999, 5, 1,
                        "5 Campaigns/month (2 Ad / Shoot)|50 Influencer searches/month|30 Talent contact unlocks/month|20 Collaboration invitations/month|Basic Campaign Management & Analytics|5 Promotional Listings|0% Booking Commission"),
                new PlanSeed(UserRole.BRAND, "BRAND_GROWTH", "Brand Premium", 4999, 20, 3,
                        "20 Campaigns/month (10 Ad / Shoot)|500 Influencer searches/month|150 Talent contact unlocks/month|200 Collaboration invitations/month|Advanced Engagement & Reach Analytics|25 Promotional Listings|0% Booking Commission|Audience Insights"),
                new PlanSeed(UserRole.BRAND, "BRAND_AGENCY", "Brand Pro", 9999, -1, 6,
                        "Unlimited Campaigns|Unlimited Influencer searches|Unlimited Talent contact unlocks|1,000 Collaboration invitations/month|Advanced Full Campaign Analytics|Unlimited Promotional Listings|0% Booking Commission|Audience Insights"),

                // 6. Event Management
                new PlanSeed(UserRole.EVENT_MANAGEMENT, "FREE", "Event Management Basic", 0, 1, 1,
                        "Organizer Profile|1 Active Event|Basic Professional & Vendor Search|Booking Requests"),
                new PlanSeed(UserRole.EVENT_MANAGEMENT, "PREMIUM", "Event Management Premium", 799, 5, 3,
                        "5 Active Events|Event Team Builder|AI Professional Matching (20/mo)|Event Budget Planner|Multiple Event Management|3 Team Accounts"),
                new PlanSeed(UserRole.EVENT_MANAGEMENT, "PRO", "Event Management Pro", 1999, 20, 10,
                        "20 Active Events|AI Professional Matching (100/mo)|Detailed Event Reports|10 Team Accounts"),

                // 7. Investor (Basic / Premium / Pro mapped to FREE / PRO / ENTERPRISE tiers)
                new PlanSeed(UserRole.INVESTOR, "FREE", "Investor Basic", 0, 3, 1,
                        "Max 3 Outgoing Requests/Month|Basic Profile|Public Project Summaries|Basic Request Status List"),
                new PlanSeed(UserRole.INVESTOR, "PRO", "Investor Premium", 3999, -1, 1,
                        "Unlimited Outgoing Funding Requests|Verified Investor Badge|NDA-Gated Pitch Decks & Financials|Advanced Filters (Genre, Budget, ROI)|Direct Messaging"),
                new PlanSeed(UserRole.INVESTOR, "ENTERPRISE", "Investor Pro", 14999, -1, 10,
                        "Everything in Premium|Milestone & Tranche Funding Tracker|ROI & Portfolio Analytics Charts|Priority Top-of-List Request Placement|Multi-Member Team Access (10 Seats)"),

                // 8. Users & Audience (Free tier + Paid plans)
                new PlanSeed(UserRole.USER, "FREE", "Audience Free", 0, 0, 1,
                        "Movie Promotions & Trailers|Brand Promotions|Wishlist & Following|Profile & Notifications"),
                new PlanSeed(UserRole.USER, "STANDARD", "Audience Standard", 99, 10, 1,
                        "Full Movies & Streaming Access|10 In-App Movie Downloads|Event Enquiries & Discovery|Movie & Brand Promotions|Wishlist & Following"),
                new PlanSeed(UserRole.USER, "PREMIUM", "Audience Premium", 199, 25, 1,
                        "4K Ultra HD Streaming|25 In-App Movie Downloads|Early Premiere Access|Exclusive Brand Deals & Offers|Priority Event Reminders"),
                new PlanSeed(UserRole.USER, "PRO", "VIP Pro", 399, -1, 1,
                        "All Premium Features|4K Ultra HD Streaming|200 In-App Downloads|Exclusive Premiere Invites|Priority Support")
        );

        java.util.Map<String, String> legacyPlanNameMigrations = java.util.Map.ofEntries(
                java.util.Map.entry("ACTOR:FREE", "Professional Free"),
                java.util.Map.entry("VENDOR:FREE", "Vendors Free"),
                java.util.Map.entry("CASTING:FREE", "Casting Free"),
                java.util.Map.entry("EVENT_MANAGEMENT:FREE", "Event Management Free"),
                java.util.Map.entry("INVESTOR:FREE", "Investor Free"),
                java.util.Map.entry("INVESTOR:PRO", "Investor Pro"),
                java.util.Map.entry("INVESTOR:ENTERPRISE", "Investor Enterprise")
        );

        for (PlanSeed seed : seeds) {
            var existingOpt = planRepository.findByDashboardRoleAndTier(seed.role, seed.tier);
            boolean actorUpgradeNeeded = seed.role == UserRole.ACTOR
                    && existingOpt.isPresent()
                    && (existingOpt.get().getProjectApplicationsLimit() == null || existingOpt.get().getPromotionsLimit() == null);
            if (existingOpt.isEmpty() || actorUpgradeNeeded || (seed.role == UserRole.USER && "FREE".equalsIgnoreCase(seed.tier))) {
                SubscriptionPlan p = existingOpt.orElseGet(SubscriptionPlan::new);
                p.setDashboardRole(seed.role);
                p.setTier(seed.tier);
                p.setPlanName(seed.name);
                BigDecimal monthly = BigDecimal.valueOf(seed.monthlyPrice);
                BigDecimal annual = monthly.multiply(BigDecimal.valueOf(12))
                        .multiply(new BigDecimal("0.80"))
                        .setScale(2, RoundingMode.HALF_UP);
                p.setMonthlyPrice(monthly);
                p.setAnnualPrice(annual);
                p.setDurationDays(30);
                p.setUsageLimit(seed.usageLimit);
                p.setTeamAccountsLimit(seed.teamLimit);
                p.setProjectApplicationsLimit(seed.projectLimit);
                p.setPromotionsLimit(seed.promoLimit);
                p.setWishlistLimit(seed.wishlistLimit);
                p.setAiPracticeLimit(seed.aiPracticeLimit);
                p.setFeaturesSummary(seed.features);
                p.setActive(true);
                p.setVisible(true);
                planRepository.save(p);
            } else {
                SubscriptionPlan existing = existingOpt.get();
                String legacyName = legacyPlanNameMigrations.get(seed.role.name() + ":" + seed.tier);
                if (legacyName != null && legacyName.equalsIgnoreCase(String.valueOf(existing.getPlanName()).trim())) {
                    existing.setPlanName(seed.name);
                    if (seed.role == UserRole.INVESTOR && "ENTERPRISE".equals(seed.tier)
                            && existing.getFeaturesSummary() != null && existing.getFeaturesSummary().contains("Everything in PRO")) {
                        existing.setFeaturesSummary(existing.getFeaturesSummary().replace("Everything in PRO", "Everything in Premium"));
                    }
                    planRepository.save(existing);
                }
            }
        }
        // Hide/deactivate legacy duplicate "Audience VIP Pro" (tier=VIP) plan for USER so only PRO ("VIP Pro") appears
        planRepository.findByDashboardRoleAndTier(UserRole.USER, "VIP").ifPresent(dup -> {
            if (dup.isVisible() || dup.isActive()) {
                dup.setVisible(false);
                dup.setActive(false);
                planRepository.save(dup);
            }
        });
        seedBrandAdsPlans();
    }

    /** Ads & photoshoot tiers for the brand dashboard. Annual price is 10 months (2 months free). */
    private void seedBrandAdsPlans() {
        List<BrandAdsSeed> ads = List.of(
                new BrandAdsSeed("BRAND_STARTER", "Brand Basic", 1999, 19990, 5, 1,
                        "5 campaigns/mo (2 Ad/Shoot)|50 influencer searches/mo|30 Talent contact unlocks/mo|20 collaboration invites/mo|0% booking commission|Basic management & profile stats|5 promotional listings"),
                new BrandAdsSeed("BRAND_GROWTH", "Brand Premium", 4999, 49990, 20, 3,
                        "20 campaigns/mo (10 Ad/Shoot)|500 influencer searches/mo|150 Talent contact unlocks/mo|200 collaboration invites/mo|0% booking commission|Advanced analytics & engagement insights|25 promotional listings|Audience insights"),
                new BrandAdsSeed("BRAND_AGENCY", "Brand Pro", 9999, 99990, -1, 6,
                        "Unlimited campaigns|Unlimited* influencer searches|Unlimited Talent contact unlocks|1,000 collaboration invites/mo|0% booking commission|Full campaign analytics|Unlimited promotional listings|Audience insights & dedicated support")
        );
        Set<String> legacyNames = Set.of("Brand Starter / Starter", "Brand Growth / Pro", "Agency / Enterprise");
        for (BrandAdsSeed seed : ads) {
            var existingOpt = planRepository.findByDashboardRoleAndTier(UserRole.BRAND, seed.tier);
            if (existingOpt.isPresent()) {
                SubscriptionPlan existing = existingOpt.get();
                if (existing.getPlanName() != null && legacyNames.contains(existing.getPlanName().trim())) {
                    existing.setPlanName(seed.name);
                    if (existing.getUsageLimit() != null && existing.getUsageLimit() >= 999999) {
                        existing.setUsageLimit(-1);
                    }
                    planRepository.save(existing);
                }
                continue;
            }
            SubscriptionPlan p = new SubscriptionPlan();
            p.setDashboardRole(UserRole.BRAND);
            p.setTier(seed.tier);
            p.setPlanName(seed.name);
            p.setMonthlyPrice(BigDecimal.valueOf(seed.monthlyPrice));
            p.setAnnualPrice(BigDecimal.valueOf(seed.annualPrice));
            p.setDurationDays(30);
            p.setUsageLimit(seed.usageLimit);
            p.setTeamAccountsLimit(seed.teamLimit);
            p.setFeaturesSummary(seed.features);
            p.setActive(true);
            p.setVisible(true);
            planRepository.save(p);
        }
    }

    private void seedCommissions() {
        List<PlatformCommission> defaults = List.of(
                new PlatformCommission(UserRole.INFLUENCER, new BigDecimal("20.00"), "20-25% platform commission on completed brand collaborations"),
                new PlatformCommission(UserRole.EVENT_MANAGEMENT, new BigDecimal("10.00"), "Commission on confirmed event bookings"),
                new PlatformCommission(UserRole.VENDOR, new BigDecimal("10.00"), "Commission on confirmed venue/equipment bookings")
        );
        for (PlatformCommission c : defaults) {
            if (commissionRepository.findByModuleRole(c.getModuleRole()).isEmpty()) {
                commissionRepository.save(c);
            }
        }
    }

    private record PlanSeed(
            UserRole role,
            String tier,
            String name,
            int monthlyPrice,
            int usageLimit,
            int teamLimit,
            Integer projectLimit,
            Integer promoLimit,
            Integer wishlistLimit,
            Integer aiPracticeLimit,
            String features
    ) {
        PlanSeed(UserRole role, String tier, String name, int monthlyPrice, int usageLimit, int teamLimit, String features) {
            this(role, tier, name, monthlyPrice, usageLimit, teamLimit, null, null, null, null, features);
        }
    }

    private record BrandAdsSeed(String tier, String name, int monthlyPrice, int annualPrice, int usageLimit, int teamLimit, String features) {
    }
}
