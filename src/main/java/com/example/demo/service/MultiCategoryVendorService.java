package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

@Service
public class MultiCategoryVendorService {

    public record CategoryMeta(String key, String displayName, String shortDesc, boolean supportsInventory) {}

    public static final List<CategoryMeta> ALL_CATEGORIES = List.of(
            new CategoryMeta("VENUE", "Venue & Marriage Hall", "Banquet halls, marriage halls, resorts, lawns, auditoriums", false),
            new CategoryMeta("STUDIO", "Studio & Shooting Location", "Photography, video, recording, podcast & rehearsal studios", false),
            new CategoryMeta("PHOTOGRAPHY", "Photography & Videography", "Wedding, candid, cinematic video, drone & album services", true),
            new CategoryMeta("MAKEUP", "Makeup & Beauty Services", "Bridal, groom, party, film makeup & hairstyling teams", false),
            new CategoryMeta("CATERING", "Catering Services", "Veg/Non-veg menus, per-plate packages & serving staff", false),
            new CategoryMeta("DECORATION", "Decoration Services", "Wedding, stage, floral, theme & corporate decorations", true),
            new CategoryMeta("SOUND_LIGHTING", "DJ / Sound & Lighting", "DJ systems, speakers, LED walls, stage lighting & trusses", true),
            new CategoryMeta("FURNITURE_RENTAL", "Furniture & Equipment Rental", "Chairs, tables, sofas, tents, generators & accessories", true),
            new CategoryMeta("TRANSPORTATION", "Transportation Services", "Luxury cars, buses, tempo travellers, vans & fleet", true),
            new CategoryMeta("EVENT_PRODUCTION", "Event Production", "Stage fabrication, exhibition stalls, trusses & technical crew", true),
            new CategoryMeta("PRINTING_INVITATIONS", "Printing & Invitations", "Wedding/digital cards, flex banners, custom gifts & proofs", true)
    );

    public static final Map<String, CategoryMeta> CATEGORY_MAP;
    static {
        Map<String, CategoryMeta> m = new LinkedHashMap<>();
        ALL_CATEGORIES.forEach(c -> m.put(c.key(), c));
        CATEGORY_MAP = Collections.unmodifiableMap(m);
    }

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final Map<String, String> LISTING_TO_MASTER_CAT = Map.of(
            "VENUE_HALL", "VENUE",
            "CAMERA_GEAR", "PHOTOGRAPHY",
            "SOUND_LIGHTING_AV", "SOUND_LIGHTING",
            "CATERING_CRAFT", "CATERING",
            "VANITY_TRANSPORT", "TRANSPORTATION",
            "MAKEUP_STYLING", "MAKEUP",
            "STAGE_DECOR", "DECORATION",
            "SECURITY_LOGISTICS", "EVENT_PRODUCTION"
    );
    private static final Map<String, String> MASTER_TO_LISTING_CAT = Map.ofEntries(
            Map.entry("VENUE", "VENUE_HALL"),
            Map.entry("STUDIO", "VENUE_HALL"),
            Map.entry("PHOTOGRAPHY", "CAMERA_GEAR"),
            Map.entry("SOUND_LIGHTING", "SOUND_LIGHTING_AV"),
            Map.entry("CATERING", "CATERING_CRAFT"),
            Map.entry("TRANSPORTATION", "VANITY_TRANSPORT"),
            Map.entry("MAKEUP", "MAKEUP_STYLING"),
            Map.entry("DECORATION", "STAGE_DECOR"),
            Map.entry("EVENT_PRODUCTION", "SECURITY_LOGISTICS"),
            Map.entry("FURNITURE_RENTAL", "STAGE_DECOR"),
            Map.entry("PRINTING_INVITATIONS", "STAGE_DECOR")
    );

    private static final Set<String> VALID_BOOKING_STATUSES = Set.of(
            "ENQUIRY", "NEW_REQUEST", "PENDING", "UNDER_REVIEW", "QUOTATION_SENT", "NEGOTIATION",
            "ON_HOLD", "ACCEPTED", "CONFIRMED", "IN_PROGRESS", "COMPLETED", "CANCELLED", "REJECTED"
    );

    private final VendorProfileRepository vendorProfileRepository;
    private final VendorCategoryRepository vendorCategoryRepository;
    private final VendorListingItemRepository listingRepository;
    private final VendorInventoryItemRepository inventoryRepository;
    private final CategoryVendorProfileRepository categoryVendorProfileRepository;
    private final CategoryVendorServiceItemRepository categoryServiceItemRepository;
    private final CategoryVendorBookingRepository categoryBookingRepository;
    private final CategoryVendorQuotationRepository categoryQuotationRepository;
    private final VenueRepository venueRepository;
    private final VenueEnquiryRepository venueEnquiryRepository;
    private final VenueQuotationRepository venueQuotationRepository;
    private final VenueBookingRepository venueBookingRepository;
    private final VendorBookingRepository legacyVendorBookingRepository;
    private final VendorTeamMemberRepository vendorTeamRepository;
    private final VendorNotificationRepository notificationRepository;
    private final BookingReviewRepository reviewRepository;
    private final SubscriptionService subscriptionService;
    private final AuditLogService auditLogService;
    private final PlatformPaymentRecordRepository platformPaymentRepository;
    private final VenueManagementService venueManagementService;
    private final CategoryVendorService categoryVendorService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private VendorEnhancementService vendorEnhancementService;

    public MultiCategoryVendorService(
            VendorProfileRepository vendorProfileRepository,
            VendorCategoryRepository vendorCategoryRepository,
            VendorListingItemRepository listingRepository,
            VendorInventoryItemRepository inventoryRepository,
            CategoryVendorProfileRepository categoryVendorProfileRepository,
            CategoryVendorServiceItemRepository categoryServiceItemRepository,
            CategoryVendorBookingRepository categoryBookingRepository,
            CategoryVendorQuotationRepository categoryQuotationRepository,
            VenueRepository venueRepository,
            VenueEnquiryRepository venueEnquiryRepository,
            VenueQuotationRepository venueQuotationRepository,
            VenueBookingRepository venueBookingRepository,
            VendorBookingRepository legacyVendorBookingRepository,
            VendorTeamMemberRepository vendorTeamRepository,
            VendorNotificationRepository notificationRepository,
            BookingReviewRepository reviewRepository,
            SubscriptionService subscriptionService,
            AuditLogService auditLogService,
            PlatformPaymentRecordRepository platformPaymentRepository,
            VenueManagementService venueManagementService,
            CategoryVendorService categoryVendorService
    ) {
        this.vendorProfileRepository = vendorProfileRepository;
        this.vendorCategoryRepository = vendorCategoryRepository;
        this.listingRepository = listingRepository;
        this.inventoryRepository = inventoryRepository;
        this.categoryVendorProfileRepository = categoryVendorProfileRepository;
        this.categoryServiceItemRepository = categoryServiceItemRepository;
        this.categoryBookingRepository = categoryBookingRepository;
        this.categoryQuotationRepository = categoryQuotationRepository;
        this.venueRepository = venueRepository;
        this.venueEnquiryRepository = venueEnquiryRepository;
        this.venueQuotationRepository = venueQuotationRepository;
        this.venueBookingRepository = venueBookingRepository;
        this.legacyVendorBookingRepository = legacyVendorBookingRepository;
        this.vendorTeamRepository = vendorTeamRepository;
        this.notificationRepository = notificationRepository;
        this.reviewRepository = reviewRepository;
        this.subscriptionService = subscriptionService;
        this.auditLogService = auditLogService;
        this.platformPaymentRepository = platformPaymentRepository;
        this.venueManagementService = venueManagementService;
        this.categoryVendorService = categoryVendorService;
    }

    // ==================== BOOTSTRAP & CATEGORY HELPERS ====================

    @Transactional
    public VendorProfile ensureVendorProfile(UserAccount vendor) {
        VendorProfile profile = vendorProfileRepository.findByUserAccount(vendor).orElseGet(() -> {
            VendorProfile p = new VendorProfile();
            p.setUserAccount(vendor);
            p.setCompanyName(nonBlankOr(vendor.getOrganizationName(), vendor.getFullName() + " Enterprises"));
            p.setContactPerson(vendor.getFullName());
            p.setBusinessEmail(vendor.getEmail());
            p.setPhone(vendor.getPhone());
            p.setCity(vendor.getCity());
            p.setUpdatedAt(LocalDateTime.now());
            return vendorProfileRepository.save(p);
        });
        if (profile.getVendorCode() == null || profile.getVendorCode().isBlank()) {
            profile.setVendorCode("VND" + (1000L + vendor.getId()));
            profile.setVerifiedBadge(vendor.getVerificationStatus() == VerificationStatus.APPROVED);
            profile = vendorProfileRepository.save(profile);
        }

        // Backward-compatible migration: ensure existing Venue or Category vendors have VendorCategory rows
        if (vendorCategoryRepository.findByUserAccountOrderByIdAsc(vendor).isEmpty()) {
            boolean hasVenues = venueRepository.countByVendor(vendor) > 0;
            Optional<CategoryVendorProfile> legacyCat = categoryVendorProfileRepository.findByUserAccount(vendor);
            if (hasVenues) {
                createCategoryInternal(vendor, profile, "VENUE", profile.getCompanyName(),
                        profile.getAboutUs(), "{}", vendor.getVerificationStatus(), false);
            }
            if (legacyCat.isPresent()) {
                String mappedKey = mapLegacyCategoryNameToKey(legacyCat.get().getVendorCategory());
                if (!vendorCategoryRepository.existsByUserAccountAndCategoryKey(vendor, mappedKey)) {
                    createCategoryInternal(vendor, profile, mappedKey, legacyCat.get().getBusinessName(),
                            legacyCat.get().getAboutBusiness(), legacyCat.get().getCategoryDetailsJson(),
                            vendor.getVerificationStatus(), false);
                }
            }
        }
        return profile;
    }

    public int getMaxCategoriesForVendor(UserAccount vendor) {
        UserSubscription sub = subscriptionService.ensureActiveOrDefaultFree(vendor);
        String tier = sub != null && sub.getPlan() != null ? sub.getPlan().getTier().toUpperCase() : "FREE";
        return switch (tier) {
            case "PRO" -> 11;
            case "PREMIUM" -> 8;
            default -> 5;
        };
    }

    public String normalizeCategoryKey(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category key is required.");
        }
        String norm = raw.trim().toUpperCase().replace("&", "").replace("/", "_").replaceAll("\\s+", "_");
        if (CATEGORY_MAP.containsKey(norm)) return norm;
        return mapLegacyCategoryNameToKey(raw);
    }

    public String mapLegacyCategoryNameToKey(String legacyName) {
        if (legacyName == null) return "EVENT_PRODUCTION";
        String l = legacyName.toLowerCase(Locale.ROOT);
        if (l.contains("venue") || l.contains("hall")) return "VENUE";
        if (l.contains("studio")) return "STUDIO";
        if (l.contains("makeup") || l.contains("beauty")) return "MAKEUP";
        if (l.contains("catering") || l.contains("food")) return "CATERING";
        if (l.contains("photo") || l.contains("video") || l.contains("camera") || l.contains("editing")) return "PHOTOGRAPHY";
        if (l.contains("decor")) return "DECORATION";
        if (l.contains("sound") || l.contains("light") || l.contains("audio") || l.contains("dj")) return "SOUND_LIGHTING";
        if (l.contains("furniture") || l.contains("rental")) return "FURNITURE_RENTAL";
        if (l.contains("transport")) return "TRANSPORTATION";
        if (l.contains("print") || l.contains("invit")) return "PRINTING_INVITATIONS";
        return "EVENT_PRODUCTION";
    }

    @Transactional
    public void assignCategoriesDuringRegistration(UserAccount vendor, VendorProfile profile, List<String> categoryKeys, Map<String, Object> detailsByCat) {
        if (categoryKeys == null || categoryKeys.isEmpty()) return;
        Set<String> seen = new LinkedHashSet<>();
        for (String rawKey : categoryKeys) {
            String key = normalizeCategoryKey(rawKey);
            if (!seen.add(key)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate category selected: " + key);
            }
            if (!vendorCategoryRepository.existsByUserAccountAndCategoryKey(vendor, key)) {
                String details = "{}";
                if (detailsByCat != null && detailsByCat.get(key) != null) {
                    details = String.valueOf(detailsByCat.get(key));
                }
                createCategoryInternal(vendor, profile, key, profile.getCompanyName(),
                        profile.getAboutUs(), details, vendor.getVerificationStatus(), true);
            }
        }
    }

    private VendorCategory createCategoryInternal(
            UserAccount vendor, VendorProfile profile, String key, String subName,
            String desc, String detailsJson, VerificationStatus status, boolean syncLegacyServiceProfile) {
        CategoryMeta meta = CATEGORY_MAP.get(key);
        if (meta == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported category: " + key);
        }
        VendorCategory vc = new VendorCategory();
        vc.setVendorProfile(profile);
        vc.setUserAccount(vendor);
        vc.setCategoryKey(key);
        vc.setDisplayName(meta.displayName());
        vc.setBusinessSubName(nonBlankOr(subName, profile.getCompanyName()));
        vc.setDescription(desc);
        vc.setDetailsJson(nonBlankOr(detailsJson, "{}"));
        vc.setActive(true);
        vc.setVerificationStatus(status == null ? VerificationStatus.APPROVED : status);
        vc.setCreatedAt(LocalDateTime.now());
        vc.setUpdatedAt(LocalDateTime.now());
        VendorCategory saved = vendorCategoryRepository.save(vc);

        if (syncLegacyServiceProfile && !"VENUE".equals(key)) {
            syncToLegacyCategoryVendorProfile(vendor, profile, meta.displayName(), detailsJson);
        }
        return saved;
    }

    private void syncToLegacyCategoryVendorProfile(UserAccount vendor, VendorProfile profile, String displayCategory, String detailsJson) {
        CategoryVendorProfile cvp = categoryVendorProfileRepository.findByUserAccount(vendor).orElseGet(() -> {
            CategoryVendorProfile created = new CategoryVendorProfile();
            created.setUserAccount(vendor);
            created.setBusinessName(profile.getCompanyName());
            created.setContactPerson(profile.getContactPerson());
            created.setEmail(vendor.getEmail());
            created.setPhone(profile.getPhone());
            created.setCountry(nonBlankOr(profile.getCountry(), "India"));
            created.setState(profile.getState());
            created.setCity(profile.getCity());
            created.setAddress(profile.getAddress());
            created.setPincode(profile.getPincode());
            created.setAboutBusiness(profile.getAboutUs());
            created.setProfileVisible(true);
            created.setCreatedAt(LocalDateTime.now());
            return created;
        });
        if (cvp.getVendorCategory() == null || cvp.getVendorCategory().isBlank()) {
            cvp.setVendorCategory(displayCategory);
        }
        if (detailsJson != null && !detailsJson.isBlank() && !"{}".equals(detailsJson)) {
            cvp.setCategoryDetailsJson(detailsJson);
        }
        cvp.setProfileVisible(true);
        cvp.setUpdatedAt(LocalDateTime.now());
        categoryVendorProfileRepository.save(cvp);
    }

    // ==================== 1. UNIFIED OVERVIEW ====================

    @Transactional
    public Map<String, Object> getUnifiedOverview(UserAccount vendor, String range) {
        VendorProfile profile = ensureVendorProfile(vendor);
        List<VendorCategory> categories = vendorCategoryRepository.findByUserAccountOrderByIdAsc(vendor);
        List<VendorCategory> activeCats = categories.stream().filter(VendorCategory::isActive).toList();

        long venueCount = venueRepository.countByVendor(vendor);
        List<VendorListingItem> allListings = listingRepository.findByUserAccountOrderByIdDesc(vendor);
        long activeListingsCount = venueCount + allListings.stream().filter(VendorListingItem::isActive).count();

        List<Map<String, Object>> unifiedBookings = listUnifiedBookings(vendor, null, null, null, null);
        long totalBookings = unifiedBookings.size();
        long pendingRequests = unifiedBookings.stream()
                .filter(b -> Set.of("NEW_REQUEST", "PENDING", "UNDER_REVIEW", "NEGOTIATION", "QUOTATION_SENT").contains(b.get("status")))
                .count();
        long confirmedBookings = unifiedBookings.stream()
                .filter(b -> Set.of("ACCEPTED", "CONFIRMED", "IN_PROGRESS").contains(b.get("status")))
                .count();
        long completedBookings = unifiedBookings.stream()
                .filter(b -> "COMPLETED".equals(b.get("status")))
                .count();

        BigDecimal totalEarnings = unifiedBookings.stream()
                .filter(b -> Set.of("CONFIRMED", "IN_PROGRESS", "COMPLETED", "ACCEPTED").contains(b.get("status")))
                .map(b -> (BigDecimal) b.getOrDefault("amount", BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal pendingPayments = unifiedBookings.stream()
                .filter(b -> Set.of("PENDING", "NOT_PAID").contains(String.valueOf(b.get("paymentStatus")).toUpperCase())
                        && !Set.of("CANCELLED", "REJECTED").contains(b.get("status")))
                .map(b -> (BigDecimal) b.getOrDefault("amount", BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Category Overview Cards from real DB counts
        List<Map<String, Object>> categoryCards = new ArrayList<>();
        for (VendorCategory vc : activeCats) {
            long count = "VENUE".equals(vc.getCategoryKey())
                    ? venueCount + listingRepository.countByVendorCategoryAndActiveTrue(vc)
                    : listingRepository.countByVendorCategoryAndActiveTrue(vc);
            long catPending = unifiedBookings.stream()
                    .filter(b -> vc.getCategoryKey().equals(b.get("categoryKey"))
                            && Set.of("NEW_REQUEST", "PENDING", "UNDER_REVIEW").contains(b.get("status")))
                    .count();
            Map<String, Object> card = toCategoryMap(vc);
            card.put("listingCount", count);
            card.put("pendingCount", catPending);
            categoryCards.add(card);
        }

        // Monthly Booking & Earnings Trends (last 6 months from real dates)
        List<Map<String, Object>> monthlyTrends = buildMonthlyTrends(unifiedBookings);

        // Category-wise revenue
        Map<String, BigDecimal> catRevMap = new LinkedHashMap<>();
        for (Map<String, Object> b : unifiedBookings) {
            if (Set.of("CONFIRMED", "IN_PROGRESS", "COMPLETED", "ACCEPTED").contains(b.get("status"))) {
                String cName = String.valueOf(b.getOrDefault("categoryName", "General"));
                catRevMap.merge(cName, (BigDecimal) b.getOrDefault("amount", BigDecimal.ZERO), BigDecimal::add);
            }
        }
        List<Map<String, Object>> categoryRevenue = catRevMap.entrySet().stream()
                .map(e -> Map.<String, Object>of("category", e.getKey(), "revenue", e.getValue()))
                .toList();

        long pendingQuotes = venueQuotationRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(q -> "SENT".equalsIgnoreCase(q.getStatus())).count()
                + categoryQuotationRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(q -> "SENT".equalsIgnoreCase(q.getStatus())).count();

        List<VendorNotification> notifs = notificationRepository.findByRecipientOrderByCreatedAtDesc(vendor);
        long unreadNotifs = notifs.stream().filter(n -> !n.isReadFlag()).count();

        long castingBookingsCount = unifiedBookings.stream()
                .filter(b -> "CASTING".equalsIgnoreCase(String.valueOf(b.get("requestingModule"))))
                .count();
        long productionBookingsCount = unifiedBookings.stream()
                .filter(b -> "PRODUCTION_HOUSE".equalsIgnoreCase(String.valueOf(b.get("requestingModule"))))
                .count();
        List<VenueEnquiry> allVenueEnqs = venueEnquiryRepository.findByVendorOrderByIdDesc(vendor);
        long castingVenueEnqCount = allVenueEnqs.stream()
                .filter(e -> "CASTING".equalsIgnoreCase(resolveVenueEnquiryModule(e)))
                .filter(e -> !Set.of("QUOTATION_SENT", "ACCEPTED", "REJECTED", "EXPIRED", "CANCELLED").contains(normalizeStatus(e.getStatus())))
                .count();
        long productionVenueEnqCount = allVenueEnqs.stream()
                .filter(e -> "PRODUCTION_HOUSE".equalsIgnoreCase(resolveVenueEnquiryModule(e)))
                .filter(e -> !Set.of("QUOTATION_SENT", "ACCEPTED", "REJECTED", "EXPIRED", "CANCELLED").contains(normalizeStatus(e.getStatus())))
                .count();
        long castingRequestsCount = castingBookingsCount + castingVenueEnqCount;
        long productionRequestsCount = productionBookingsCount + productionVenueEnqCount;

        UserSubscription sub = subscriptionService.ensureActiveOrDefaultFree(vendor);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("vendorCode", profile.getVendorCode());
        res.put("businessName", profile.getCompanyName());
        res.put("ownerName", vendor.getFullName());
        res.put("email", vendor.getEmail());
        res.put("verificationStatus", vendor.getVerificationStatus() == null ? "APPROVED" : vendor.getVerificationStatus().name());
        res.put("verifiedBadge", vendor.getVerificationStatus() == VerificationStatus.APPROVED);
        res.put("logoUrl", profile.getLogoFileName() != null ? "/api/vendors/media/logos/" + profile.getLogoFileName() : null);

        res.put("totalCategories", activeCats.size());
        res.put("maxCategories", getMaxCategoriesForVendor(vendor));
        res.put("totalActiveListings", activeListingsCount);
        res.put("totalBookings", totalBookings);
        res.put("pendingRequests", pendingRequests);
        res.put("confirmedBookings", confirmedBookings);
        res.put("completedBookings", completedBookings);
        res.put("pendingQuotations", pendingQuotes);
        res.put("totalEarnings", totalEarnings);
        res.put("pendingPayments", pendingPayments);
        res.put("unreadNotifications", unreadNotifs);
        res.put("castingRequestsCount", castingRequestsCount);
        res.put("productionRequestsCount", productionRequestsCount);

        res.put("categories", categories.stream().map(this::toCategoryMap).toList());
        res.put("categoryCards", categoryCards);
        res.put("recentBookings", unifiedBookings.stream().limit(8).toList());
        res.put("monthlyTrends", monthlyTrends);
        res.put("categoryRevenue", categoryRevenue);
        res.put("subscriptionPlan", sub != null && sub.getPlan() != null ? sub.getPlan().getPlanName() : "Vendors Free");
        res.put("subscriptionTier", sub != null && sub.getPlan() != null ? sub.getPlan().getTier() : "FREE");
        res.put("allCategoryCatalog", ALL_CATEGORIES);
        return res;
    }

    // ==================== 2. CATEGORIES CRUD & ADD NEW ====================

    @Transactional
    public List<Map<String, Object>> listCategories(UserAccount vendor) {
        ensureVendorProfile(vendor);
        return vendorCategoryRepository.findByUserAccountOrderByIdAsc(vendor).stream()
                .map(vc -> {
                    Map<String, Object> m = toCategoryMap(vc);
                    long count = "VENUE".equals(vc.getCategoryKey())
                            ? venueRepository.countByVendor(vendor) + listingRepository.countByVendorCategoryAndActiveTrue(vc)
                            : listingRepository.countByVendorCategoryAndActiveTrue(vc);
                    m.put("listingCount", count);
                    return m;
                }).toList();
    }

    @Transactional
    public Map<String, Object> addCategory(UserAccount vendor, Map<String, Object> body) {
        VendorProfile profile = ensureVendorProfile(vendor);
        String key = normalizeCategoryKey(str(body.get("categoryKey")));
        if (vendorCategoryRepository.existsByUserAccountAndCategoryKey(vendor, key)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Category " + CATEGORY_MAP.get(key).displayName() + " is already added to your account.");
        }
        int maxCats = getMaxCategoriesForVendor(vendor);
        long activeCount = vendorCategoryRepository.countByUserAccountAndActiveTrue(vendor);
        if (activeCount >= maxCats) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Active category limit reached (" + activeCount + "/" + maxCats + "). Please upgrade your subscription plan.");
        }
        String subName = str(body.get("businessSubName"));
        String desc = str(body.get("description"));
        String detailsJson = body.get("detailsJson") != null ? String.valueOf(body.get("detailsJson")) : "{}";
        VendorCategory created = createCategoryInternal(
                vendor, profile, key, subName, desc, detailsJson, vendor.getVerificationStatus(), true);
        auditLogService.record(vendor, "CATEGORY_ADDED", "VENDOR_CATEGORY", created.getId(),
                null, key, "Added category " + created.getDisplayName());
        return toCategoryMap(created);
    }

    @Transactional
    public Map<String, Object> updateCategory(UserAccount vendor, Long id, Map<String, Object> body) {
        VendorCategory vc = requireOwnedCategory(vendor, id);
        if (body.containsKey("businessSubName")) vc.setBusinessSubName(str(body.get("businessSubName")));
        if (body.containsKey("description")) vc.setDescription(str(body.get("description")));
        if (body.containsKey("detailsJson")) vc.setDetailsJson(String.valueOf(body.get("detailsJson")));
        vc.setUpdatedAt(LocalDateTime.now());
        return toCategoryMap(vendorCategoryRepository.save(vc));
    }

    @Transactional
    public Map<String, Object> toggleCategory(UserAccount vendor, Long id) {
        VendorCategory vc = requireOwnedCategory(vendor, id);
        boolean next = !vc.isActive();
        if (next) {
            int maxCats = getMaxCategoriesForVendor(vendor);
            long activeCount = vendorCategoryRepository.countByUserAccountAndActiveTrue(vendor);
            if (activeCount >= maxCats) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Active category limit reached (" + activeCount + "/" + maxCats + ").");
            }
        }
        vc.setActive(next);
        vc.setUpdatedAt(LocalDateTime.now());
        VendorCategory saved = vendorCategoryRepository.save(vc);
        auditLogService.record(vendor, next ? "CATEGORY_ACTIVATED" : "CATEGORY_DEACTIVATED",
                "VENDOR_CATEGORY", saved.getId(), String.valueOf(!next), String.valueOf(next),
                saved.getDisplayName());
        return toCategoryMap(saved);
    }

    // ==================== 3. LISTINGS CRUD ====================

    @Transactional
    public List<Map<String, Object>> listListings(UserAccount vendor, String categoryKey) {
        ensureVendorProfile(vendor);
        List<VendorListingItem> items = (categoryKey != null && !categoryKey.isBlank())
                ? listingRepository.findByUserAccountAndCategoryKeyOrderByIdDesc(vendor, normalizeCategoryKey(categoryKey))
                : listingRepository.findByUserAccountOrderByIdDesc(vendor);
        return items.stream().map(this::toListingMap).toList();
    }

    @Transactional
    public Map<String, Object> createListing(UserAccount vendor, Map<String, Object> body) {
        VendorProfile profile = ensureVendorProfile(vendor);
        String rawVendorCat = str(body.get("vendorCategory"));
        String normalizedVendorCat = rawVendorCat != null && !rawVendorCat.isBlank()
                ? rawVendorCat.trim().toUpperCase(Locale.ROOT)
                : null;
        String keyInput = normalizedVendorCat != null && LISTING_TO_MASTER_CAT.containsKey(normalizedVendorCat)
                ? LISTING_TO_MASTER_CAT.get(normalizedVendorCat)
                : (str(body.get("categoryKey")) != null ? str(body.get("categoryKey")) : normalizedVendorCat);
        String key = normalizeCategoryKey(keyInput);
        VendorCategory vc = vendorCategoryRepository.findByUserAccountAndCategoryKey(vendor, key)
                .orElseGet(() -> createCategoryInternal(
                        vendor, profile, key, profile.getCompanyName(),
                        profile.getAboutUs(), "{}", vendor.getVerificationStatus(), true));

        String title = str(body.get("title"));
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Listing title is required.");
        }
        VendorListingItem item = new VendorListingItem();
        item.setVendorCategory(vc);
        item.setUserAccount(vendor);
        item.setCategoryKey(key);
        item.setVendorCategoryCode(normalizedVendorCat != null && LISTING_TO_MASTER_CAT.containsKey(normalizedVendorCat)
                ? normalizedVendorCat
                : MASTER_TO_LISTING_CAT.getOrDefault(key, key));
        applyListingFields(item, body);
        item.setActive(true);
        item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        VendorListingItem saved = listingRepository.save(item);

        // Sync to CategoryVendorServiceItem so Event Management discovers it seamlessly
        if (!"VENUE".equals(key)) {
            CategoryVendorServiceItem svc = new CategoryVendorServiceItem();
            svc.setVendor(vendor);
            svc.setServiceName(saved.getTitle());
            svc.setVendorCategory(vc.getDisplayName());
            svc.setSubCategory(saved.getSubType());
            svc.setLocation(saved.getCity());
            svc.setPrice(saved.getPrice());
            svc.setPricingUnit(saved.getPricingUnit());
            svc.setQuantity(saved.getCapacityOrQty());
            svc.setDescription(saved.getDescription());
            Object rawInfo = body.get("customerUpdateInfo");
            if (rawInfo instanceof Map<?, ?> infoMap) {
                @SuppressWarnings("unchecked")
                Map<String, Object> castMap = (Map<String, Object>) infoMap;
                svc.setCustomerUpdateInfoJson(VendorClientInfoHelper.serializeCustomerInfo(castMap));
            }
            svc.setActive(true);
            svc.setCreatedAt(LocalDateTime.now());
            categoryServiceItemRepository.save(svc);
        }
        return toListingMap(saved);
    }

    @Transactional
    public Map<String, Object> updateListing(UserAccount vendor, Long id, Map<String, Object> body) {
        VendorProfile profile = ensureVendorProfile(vendor);
        VendorListingItem item = listingRepository.findByIdAndUserAccount(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found."));
        String rawVendorCat = str(body.get("vendorCategory"));
        if (rawVendorCat != null && !rawVendorCat.isBlank()) {
            String normVc = rawVendorCat.trim().toUpperCase(Locale.ROOT);
            item.setVendorCategoryCode(normVc);
            String targetMasterKey = LISTING_TO_MASTER_CAT.getOrDefault(normVc, normalizeCategoryKey(normVc));
            item.setCategoryKey(targetMasterKey);
            VendorCategory targetCat = vendorCategoryRepository.findByUserAccountAndCategoryKey(vendor, targetMasterKey)
                    .orElseGet(() -> createCategoryInternal(
                            vendor, profile, targetMasterKey, profile.getCompanyName(),
                            profile.getAboutUs(), "{}", vendor.getVerificationStatus(), true));
            item.setVendorCategory(targetCat);
        } else if (body.get("categoryKey") != null && !String.valueOf(body.get("categoryKey")).isBlank()) {
            String targetKey = normalizeCategoryKey(String.valueOf(body.get("categoryKey")));
            item.setCategoryKey(targetKey);
            item.setVendorCategoryCode(MASTER_TO_LISTING_CAT.getOrDefault(targetKey, targetKey));
        }
        String oldTitle = item.getTitle();
        applyListingFields(item, body);
        item.setUpdatedAt(LocalDateTime.now());
        VendorListingItem saved = listingRepository.save(item);
        if (!"VENUE".equals(saved.getCategoryKey())) {
            categoryServiceItemRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .filter(s -> oldTitle != null && oldTitle.equalsIgnoreCase(s.getServiceName()))
                    .findFirst()
                    .ifPresent(svc -> {
                        svc.setServiceName(saved.getTitle());
                        if (saved.getVendorCategory() != null) {
                            svc.setVendorCategory(saved.getVendorCategory().getDisplayName());
                        }
                        svc.setSubCategory(saved.getSubType());
                        svc.setLocation(saved.getCity());
                        svc.setPrice(saved.getPrice());
                        svc.setPricingUnit(saved.getPricingUnit());
                        svc.setQuantity(saved.getCapacityOrQty());
                        svc.setDescription(saved.getDescription());
                        categoryServiceItemRepository.save(svc);
                    });
        }
        return toListingMap(saved);
    }

    @Transactional
    public Map<String, Object> uploadListingPhotos(UserAccount vendor, Long id, List<MultipartFile> files) {
        VendorListingItem item = listingRepository.findByIdAndUserAccount(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found."));
        if (files == null || files.stream().allMatch(f -> f == null || f.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select at least one photo.");
        }
        List<String> existing = new ArrayList<>(VendorClientInfoHelper.parseMediaEntries(item.getMediaUrlsJson()));
        int added = 0;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            if (existing.size() >= 12) break;
            String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
            String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
            if (!ct.startsWith("image/") && !orig.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image files (JPG, PNG, WEBP, GIF) are allowed.");
            }
            try {
                Files.createDirectories(CategoryVendorService.CAT_SERVICE_MEDIA_DIR);
                String base = file.getOriginalFilename() == null ? "listing" : Path.of(file.getOriginalFilename()).getFileName().toString();
                String stored = UUID.randomUUID() + "_" + base.replaceAll("[^a-zA-Z0-9._-]", "_");
                Files.copy(file.getInputStream(), CategoryVendorService.CAT_SERVICE_MEDIA_DIR.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
                existing.add("/api/category-vendors/media/" + stored);
                added++;
            } catch (IOException ex) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store listing photo.");
            }
        }
        if (added == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No valid image files uploaded.");
        }
        item.setMediaUrlsJson(VendorClientInfoHelper.serializeMediaEntries(existing));
        item.setUpdatedAt(LocalDateTime.now());
        return toListingMap(listingRepository.save(item));
    }

    @Transactional
    public Map<String, Object> deleteListing(UserAccount vendor, Long id) {
        VendorListingItem item = listingRepository.findByIdAndUserAccount(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found."));
        String title = item.getTitle();
        if (!"VENUE".equals(item.getCategoryKey()) && title != null) {
            categoryServiceItemRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .filter(s -> title.equalsIgnoreCase(s.getServiceName()))
                    .forEach(categoryServiceItemRepository::delete);
        }
        listingRepository.delete(item);
        return Map.of("deleted", true, "id", id);
    }

    // ==================== 4. PRIVATE INVENTORY ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listInventory(UserAccount vendor, String categoryKey) {
        List<VendorInventoryItem> items = (categoryKey != null && !categoryKey.isBlank())
                ? inventoryRepository.findByUserAccountAndCategoryKeyAndActiveTrueOrderByIdDesc(vendor, normalizeCategoryKey(categoryKey))
                : inventoryRepository.findByUserAccountAndActiveTrueOrderByIdDesc(vendor);
        return items.stream().map(this::toInventoryMap).toList();
    }

    @Transactional
    public Map<String, Object> saveInventory(UserAccount vendor, Long id, Map<String, Object> body) {
        VendorInventoryItem item = id == null ? new VendorInventoryItem()
                : inventoryRepository.findByIdAndUserAccount(id, vendor)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item not found."));
        String name = str(body.get("itemName"));
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Item name is required.");
        }
        item.setUserAccount(vendor);
        item.setCategoryKey(normalizeCategoryKey(nonBlankOr(str(body.get("categoryKey")), "SOUND_LIGHTING")));
        item.setItemName(name.trim());
        item.setSku(str(body.get("sku")));
        int total = toInt(body.get("totalQuantity"), 1);
        int reserved = Math.max(0, toInt(body.get("reservedQuantity"), 0));
        item.setTotalQuantity(Math.max(1, total));
        item.setReservedQuantity(Math.min(reserved, item.getTotalQuantity()));
        item.setAvailableQuantity(Math.max(0, item.getTotalQuantity() - item.getReservedQuantity()));
        item.setPurchaseCost(toDecimal(body.get("purchaseCost"), BigDecimal.ZERO));
        item.setConditionStatus(nonBlankOr(str(body.get("conditionStatus")), "GOOD").toUpperCase());
        item.setMaintenanceStatus(nonBlankOr(str(body.get("maintenanceStatus")), "READY").toUpperCase());
        item.setDamageNotes(str(body.get("damageNotes")));
        item.setActive(true);
        if (item.getCreatedAt() == null) item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        return toInventoryMap(inventoryRepository.save(item));
    }

    @Transactional
    public Map<String, Object> deleteInventory(UserAccount vendor, Long id) {
        VendorInventoryItem item = inventoryRepository.findByIdAndUserAccount(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item not found."));
        item.setActive(false);
        inventoryRepository.save(item);
        return Map.of("deleted", true, "id", id);
    }

    // ==================== 5. UNIFIED BOOKINGS & INDEPENDENT STATUSES ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUnifiedBookings(
            UserAccount vendor, String categoryKey, String status, String paymentStatus, String q) {
        return listUnifiedBookings(vendor, categoryKey, status, paymentStatus, q, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUnifiedBookings(
            UserAccount vendor, String categoryKey, String status, String paymentStatus, String q, String requesterRole) {
        List<Map<String, Object>> all = new ArrayList<>();

        // 1. Venue Bookings
        for (VenueBooking vb : venueBookingRepository.findByVendorOrderByIdDesc(vendor)) {
            String reqMod = resolveVenueBookingModule(vb);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", vb.getId());
            row.put("source", "VENUE_BOOKING");
            row.put("bookingCode", vb.getBookingCode());
            row.put("requestingModule", reqMod);
            row.put("requesterRole", reqMod);
            row.put("requesterUserId", vb.getRequester() != null ? vb.getRequester().getId() : null);
            row.put("requesterTypeLabel", requesterTypeLabel(reqMod));
            row.put("requesterVerifiedBadge", requesterVerifiedBadge(reqMod));
            row.put("requesterVerified", vb.getRequester() != null && vb.getRequester().getVerificationStatus() == VerificationStatus.APPROVED);
            row.put("categoryKey", "VENUE");
            row.put("categoryName", "Venue & Marriage Hall");
            row.put("serviceTitle", vb.getVenue() != null ? vb.getVenue().getVenueName() : "Venue");
            row.put("customerName", vb.getCustomerName());
            row.put("customerEmail", vb.getCustomerEmail());
            row.put("eventDate", vb.getEventDate() != null ? vb.getEventDate().toString() : null);
            row.put("eventId", vb.getEventId());
            BigDecimal vbAmt = vb.getTotalAmount() == null ? BigDecimal.ZERO : vb.getTotalAmount();
            BigDecimal vbPaid = vb.getAdvancePaid() == null || "PENDING".equalsIgnoreCase(vb.getPaymentStatus()) ? BigDecimal.ZERO : vb.getAdvancePaid();
            row.put("amount", vbAmt);
            row.put("advancePaid", vbPaid);
            row.put("remainingBalance", vbAmt.subtract(vbPaid).max(BigDecimal.ZERO));
            row.put("status", normalizeStatus(vb.getStatus()));
            row.put("paymentStatus", nonBlankOr(vb.getPaymentStatus(), "PENDING"));
            row.put("createdAt", vb.getCreatedAt() != null ? vb.getCreatedAt().toString() : null);
            all.add(row);
        }

        // 2. Category / Service Vendor Bookings
        for (CategoryVendorBooking cb : categoryBookingRepository.findByVendorOrderByIdDesc(vendor)) {
            String key = mapLegacyCategoryNameToKey(cb.getVendorCategory());
            String reqMod = resolveCategoryBookingModule(cb);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", cb.getId());
            row.put("source", "CATEGORY_BOOKING");
            row.put("bookingCode", cb.getBookingCode());
            row.put("requestingModule", reqMod);
            row.put("requesterRole", reqMod);
            row.put("requesterUserId", cb.getOrganizer() != null ? cb.getOrganizer().getId() : null);
            row.put("requesterTypeLabel", requesterTypeLabel(reqMod));
            row.put("requesterVerifiedBadge", requesterVerifiedBadge(reqMod));
            row.put("requesterVerified", cb.getOrganizer() != null && cb.getOrganizer().getVerificationStatus() == VerificationStatus.APPROVED);
            row.put("categoryKey", key);
            row.put("categoryName", nonBlankOr(cb.getVendorCategory(), CATEGORY_MAP.get(key).displayName()));
            row.put("serviceTitle", cb.getServiceItem() != null ? cb.getServiceItem().getServiceName() : nonBlankOr(cb.getEventName(), "Service Booking"));
            row.put("customerName", cb.getCustomerName());
            row.put("customerEmail", cb.getCustomerEmail());
            row.put("eventDate", cb.getEventDate() != null ? cb.getEventDate().toString() : null);
            row.put("endDate", cb.getEndDate() != null ? cb.getEndDate().toString() : null);
            row.put("meetingScheduledAt", cb.getMeetingScheduledAt() != null ? cb.getMeetingScheduledAt().toString() : null);
            row.put("meetingLinkOrPlace", cb.getMeetingLinkOrPlace());
            row.put("requirements", cb.getRequirements());
            row.put("projectLocation", cb.getProjectLocation());
            row.put("eventId", cb.getEventId());
            BigDecimal cbPaid = cb.getAdvancePaid() == null ? BigDecimal.ZERO : cb.getAdvancePaid();
            String cbPayStatus = nonBlankOr(cb.getPaymentStatus(), "PENDING");
            String txnRef = null;
            String payMethod = null;
            List<PlatformPaymentRecord> payRecs = platformPaymentRepository
                    .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", cb.getId());
            if (!payRecs.isEmpty()) {
                PlatformPaymentRecord pr = payRecs.get(0);
                txnRef = pr.getTransactionReference();
                payMethod = pr.getPaymentMethod();
                BigDecimal prPaid = pr.getPaidAmount() != null ? pr.getPaidAmount() : BigDecimal.ZERO;
                if (prPaid.compareTo(cbPaid) > 0) cbPaid = prPaid;
                if ("PAID".equalsIgnoreCase(pr.getPaymentStatus())
                        || "PARTIALLY_PAID".equalsIgnoreCase(pr.getPaymentStatus())
                        || "ADVANCE_PAID".equalsIgnoreCase(pr.getPaymentStatus())
                        || "NOT_PAID".equalsIgnoreCase(cbPayStatus)) {
                    cbPayStatus = nonBlankOr(pr.getPaymentStatus(), cbPayStatus);
                }
            }
            BigDecimal cbAmt = cb.getQuotedAmount() != null && cb.getQuotedAmount().compareTo(BigDecimal.ZERO) > 0
                    ? cb.getQuotedAmount()
                    : (cb.getExpectedBudget() != null && cb.getExpectedBudget().compareTo(BigDecimal.ZERO) > 0 ? cb.getExpectedBudget() : BigDecimal.ZERO);
            row.put("amount", cbAmt);
            row.put("expectedBudget", cb.getExpectedBudget());
            row.put("advancePaid", cbPaid);
            row.put("remainingBalance", cbAmt.subtract(cbPaid).max(BigDecimal.ZERO));
            row.put("status", normalizeStatus(cb.getStatus()));
            row.put("paymentStatus", cbPayStatus);
            if (txnRef != null) row.put("transactionReference", txnRef);
            if (payMethod != null) row.put("paymentMethod", payMethod);
            row.put("createdAt", cb.getCreatedAt() != null ? cb.getCreatedAt().toString() : null);
            all.add(row);
        }

        // 3. Legacy VendorBookings
        for (VendorBooking lb : legacyVendorBookingRepository.findByVendorOrderByIdDesc(vendor)) {
            String reqMod = lb.getRequestingModule() != null ? lb.getRequestingModule().name()
                    : (lb.getRequester() != null && lb.getRequester().getRole() != null ? lb.getRequester().getRole().name() : "PUBLIC");
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", lb.getId());
            row.put("source", "LEGACY_BOOKING");
            row.put("bookingCode", "BK-" + lb.getId());
            row.put("requestingModule", reqMod);
            row.put("requesterRole", reqMod);
            row.put("requesterUserId", lb.getRequester() != null ? lb.getRequester().getId() : null);
            row.put("requesterTypeLabel", requesterTypeLabel(reqMod));
            row.put("requesterVerifiedBadge", requesterVerifiedBadge(reqMod));
            row.put("categoryKey", "EVENT_PRODUCTION");
            row.put("categoryName", lb.getService() != null ? lb.getService().getCategory() : "Vendor Service");
            row.put("serviceTitle", lb.getService() != null ? lb.getService().getServiceName() : "Service");
            row.put("customerName", lb.getRequester() != null ? lb.getRequester().getFullName() : "Client");
            row.put("customerEmail", lb.getRequester() != null ? lb.getRequester().getEmail() : "");
            row.put("eventDate", lb.getStartDate() != null ? lb.getStartDate().toString() : null);
            row.put("eventId", null);
            row.put("amount", lb.getTotalEstimatedPrice() == null ? BigDecimal.ZERO : lb.getTotalEstimatedPrice());
            row.put("status", lb.getStatus() != null ? lb.getStatus().name() : "PENDING");
            row.put("paymentStatus", "PENDING");
            row.put("createdAt", lb.getCreatedAt() != null ? lb.getCreatedAt().toString() : null);
            all.add(row);
        }

        String keyF = categoryKey != null && !categoryKey.isBlank() ? normalizeCategoryKey(categoryKey) : null;
        String stF = status != null && !status.isBlank() ? status.trim().toUpperCase() : null;
        String payF = paymentStatus != null && !paymentStatus.isBlank() ? paymentStatus.trim().toUpperCase() : null;
        String qF = q != null && !q.isBlank() ? q.trim().toLowerCase(Locale.ROOT) : null;

        Map<String, Map<String, Object>> execMap = vendorEnhancementService != null
                ? vendorEnhancementService.executionSummaryMap(vendor) : Map.of();

        return all.stream()
                .peek(b -> {
                    Map<String, Object> ex = execMap.get(b.get("source") + ":" + b.get("id"));
                    if (ex != null) b.put("execution", ex);
                })
                .filter(b -> keyF == null || keyF.equals(b.get("categoryKey")))
                .filter(b -> stF == null || stF.equals(b.get("status")))
                .filter(b -> payF == null || payF.equalsIgnoreCase(String.valueOf(b.get("paymentStatus"))))
                .filter(b -> matchesRequesterRole(String.valueOf(b.getOrDefault("requestingModule", "")), requesterRole))
                .filter(b -> qF == null
                        || String.valueOf(b.get("serviceTitle")).toLowerCase(Locale.ROOT).contains(qF)
                        || String.valueOf(b.get("customerName")).toLowerCase(Locale.ROOT).contains(qF)
                        || String.valueOf(b.get("bookingCode")).toLowerCase(Locale.ROOT).contains(qF))
                .toList();
    }

    @Transactional
    public Map<String, Object> updateUnifiedBookingStatus(UserAccount vendor, String source, Long id, String newStatusRaw) {
        String newStatus = normalizeStatus(newStatusRaw);
        if (!VALID_BOOKING_STATUSES.contains(newStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported booking status: " + newStatusRaw);
        }
        String src = source == null ? "" : source.trim().toUpperCase();
        if ("VENUE_BOOKING".equals(src)) {
            VenueBooking vb = venueBookingRepository.findByIdAndVendor(id, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
            String prev = vb.getStatus();
            String mapped = switch (newStatus) {
                case "ACCEPTED", "IN_PROGRESS" -> "CONFIRMED";
                case "ENQUIRY", "NEW_REQUEST", "UNDER_REVIEW", "QUOTATION_SENT", "NEGOTIATION", "ON_HOLD" -> "PENDING";
                default -> newStatus;
            };
            venueManagementService.updateBookingStatus(vendor, id, mapped, "Updated via Unified Hub (" + newStatus + ")");
            auditLogService.record(vendor, "BOOKING_STATUS_UPDATED", "VENUE_BOOKING", id, prev, mapped, vb.getBookingCode());
            return Map.of("updated", true, "id", id, "source", src, "status", mapped);
        }
        if ("CATEGORY_BOOKING".equals(src)) {
            CategoryVendorBooking cb = categoryBookingRepository.findByIdAndVendor(id, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service booking not found."));
            String prev = cb.getStatus();
            categoryVendorService.updateBookingStatus(vendor, id, Map.of("status", newStatus));
            auditLogService.record(vendor, "BOOKING_STATUS_UPDATED", "CATEGORY_BOOKING", id, prev, newStatus, cb.getBookingCode());
            return Map.of("updated", true, "id", id, "source", src, "status", newStatus);
        }
        if ("LEGACY_BOOKING".equals(src)) {
            VendorBooking lb = legacyVendorBookingRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Legacy booking not found."));
            if (lb.getVendor() == null || !Objects.equals(lb.getVendor().getId(), vendor.getId())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Legacy booking not found.");
            }
            BookingStatus prevStatus = lb.getStatus() == null ? BookingStatus.PENDING : lb.getStatus();
            if (Set.of(BookingStatus.COMPLETED, BookingStatus.CANCELLED, BookingStatus.REJECTED).contains(prevStatus)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Booking is already " + prevStatus.name() + " and cannot be modified.");
            }
            BookingStatus target = switch (newStatus) {
                case "ACCEPTED" -> BookingStatus.ACCEPTED;
                case "CONFIRMED", "IN_PROGRESS" -> BookingStatus.CONFIRMED;
                case "COMPLETED" -> BookingStatus.COMPLETED;
                case "CANCELLED" -> BookingStatus.CANCELLED;
                case "REJECTED" -> BookingStatus.REJECTED;
                default -> BookingStatus.PENDING;
            };
            lb.setStatus(target);
            legacyVendorBookingRepository.save(lb);
            auditLogService.record(vendor, "BOOKING_STATUS_UPDATED", "LEGACY_BOOKING", id, prevStatus.name(), target.name(), "BK-" + id);
            return Map.of("updated", true, "id", id, "source", src, "status", target.name());
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported booking source: " + source);
    }

    // ==================== 6. PROFILE & TEAM ====================

    @Transactional
    public Map<String, Object> getProfile(UserAccount vendor) {
        VendorProfile p = ensureVendorProfile(vendor);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("vendorCode", p.getVendorCode());
        m.put("companyName", p.getCompanyName());
        m.put("contactPerson", p.getContactPerson());
        m.put("businessEmail", p.getBusinessEmail());
        m.put("phone", p.getPhone());
        m.put("alternatePhone", p.getAlternatePhone());
        m.put("designation", p.getDesignation());
        m.put("country", p.getCountry());
        m.put("state", p.getState());
        m.put("city", p.getCity());
        m.put("area", p.getArea());
        m.put("address", p.getAddress());
        m.put("pincode", p.getPincode());
        m.put("websiteUrl", p.getWebsiteUrl());
        m.put("gstNumber", p.getGstNumber());
        m.put("aboutUs", p.getAboutUs());
        m.put("verificationStatus", vendor.getVerificationStatus() == null ? "APPROVED" : vendor.getVerificationStatus().name());
        return m;
    }

    @Transactional
    public Map<String, Object> updateProfile(UserAccount vendor, Map<String, Object> body) {
        VendorProfile p = ensureVendorProfile(vendor);
        if (body.get("companyName") != null) p.setCompanyName(String.valueOf(body.get("companyName")).trim());
        if (body.get("contactPerson") != null) p.setContactPerson(String.valueOf(body.get("contactPerson")).trim());
        if (body.get("phone") != null) p.setPhone(String.valueOf(body.get("phone")).trim());
        if (body.get("alternatePhone") != null) p.setAlternatePhone(String.valueOf(body.get("alternatePhone")).trim());
        if (body.get("designation") != null) p.setDesignation(String.valueOf(body.get("designation")).trim());
        if (body.get("country") != null) p.setCountry(String.valueOf(body.get("country")).trim());
        if (body.get("state") != null) p.setState(String.valueOf(body.get("state")).trim());
        if (body.get("city") != null) p.setCity(String.valueOf(body.get("city")).trim());
        if (body.get("area") != null) p.setArea(String.valueOf(body.get("area")).trim());
        if (body.get("address") != null) p.setAddress(String.valueOf(body.get("address")).trim());
        if (body.get("pincode") != null) p.setPincode(String.valueOf(body.get("pincode")).trim());
        if (body.get("websiteUrl") != null) p.setWebsiteUrl(String.valueOf(body.get("websiteUrl")).trim());
        if (body.get("gstNumber") != null) p.setGstNumber(String.valueOf(body.get("gstNumber")).trim());
        if (body.get("aboutUs") != null) p.setAboutUs(String.valueOf(body.get("aboutUs")).trim());
        p.setUpdatedAt(LocalDateTime.now());
        vendorProfileRepository.save(p);
        return getProfile(vendor);
    }

    @Transactional
    public Map<String, Object> raiseUnifiedBookingBalance(UserAccount vendor, String source, Long id, Map<String, Object> body) {
        String src = source == null ? "" : source.trim().toUpperCase();
        if ("VENUE_BOOKING".equals(src)) {
            return venueManagementService.raiseVenueBookingBalance(vendor, id, body);
        }
        if ("CATEGORY_BOOKING".equals(src)) {
            return categoryVendorService.raiseServiceBookingBalance(vendor, id, body);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Balance raise is supported only for VENUE_BOOKING or CATEGORY_BOOKING.");
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listReviews(UserAccount vendor) {
        List<BookingReview> combined = new ArrayList<>();
        combined.addAll(reviewRepository.findByTargetTypeAndTargetIdOrderByIdDesc("VENDOR", vendor.getId()));
        combined.addAll(reviewRepository.findByTargetTypeAndTargetIdOrderByIdDesc("SERVICE_VENDOR", vendor.getId()));
        List<Long> venueIds = venueRepository.findByVendorOrderByIdDesc(vendor).stream().map(Venue::getId).toList();
        if (!venueIds.isEmpty()) {
            combined.addAll(reviewRepository.findByTargetTypeAndTargetIdInOrderByIdDesc("VENUE", venueIds));
        }
        Map<Long, BookingReview> dedup = new LinkedHashMap<>();
        combined.stream()
                .sorted((a, b) -> Long.compare(b.getId() != null ? b.getId() : 0L, a.getId() != null ? a.getId() : 0L))
                .forEach(r -> {
                    if (r.getId() != null) dedup.putIfAbsent(r.getId(), r);
                });
        return dedup.values().stream()
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("targetType", r.getTargetType());
                    m.put("rating", r.getRating());
                    m.put("title", r.getTitle());
                    m.put("comment", nonBlankOr(r.getDescription(), r.getTitle()));
                    m.put("reviewerName", r.getReviewer() != null ? r.getReviewer().getFullName() : "Client");
                    m.put("vendorReply", r.getVendorReply());
                    m.put("vendorRepliedAt", r.getVendorRepliedAt() != null ? r.getVendorRepliedAt().toString() : null);
                    m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
                    return m;
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUnifiedQuotations(UserAccount vendor, String categoryKey) {
        return listUnifiedQuotations(vendor, categoryKey, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUnifiedQuotations(UserAccount vendor, String categoryKey, String requesterRole) {
        List<Map<String, Object>> all = new ArrayList<>();
        for (VenueQuotation vq : venueQuotationRepository.findByVendorOrderByIdDesc(vendor)) {
            String vqMod = vq.getEnquiry() != null ? resolveVenueEnquiryModule(vq.getEnquiry()) : "PUBLIC";
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", vq.getId());
            row.put("source", "VENUE_QUOTATION");
            row.put("quotationCode", vq.getQuotationCode());
            row.put("requestingModule", vqMod);
            row.put("requesterRole", vqMod);
            row.put("requesterTypeLabel", requesterTypeLabel(vqMod));
            row.put("requesterVerifiedBadge", requesterVerifiedBadge(vqMod));
            row.put("categoryKey", "VENUE");
            row.put("categoryName", "Venue & Marriage Hall");
            row.put("serviceName", vq.getVenue() != null ? vq.getVenue().getVenueName() : "Venue");
            row.put("customerName", vq.getCustomerName());
            row.put("customerEmail", vq.getCustomerEmail());
            row.put("eventDate", vq.getEventDate() != null ? vq.getEventDate().toString() : null);
            row.put("amount", vq.getTotalAmount() == null ? BigDecimal.ZERO : vq.getTotalAmount());
            row.put("advanceAmount", vq.getAdvanceAmount() == null ? BigDecimal.ZERO : vq.getAdvanceAmount());
            VenueBooking linkedVb = venueBookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .filter(b -> b.getQuotation() != null && Objects.equals(b.getQuotation().getId(), vq.getId()))
                    .findFirst().orElse(null);
            row.put("paidAmount", linkedVb != null && linkedVb.getAdvancePaid() != null ? linkedVb.getAdvancePaid() : BigDecimal.ZERO);
            row.put("paymentStatus", linkedVb != null ? nonBlankOr(linkedVb.getPaymentStatus(), "PENDING") : "PENDING");
            row.put("validUntil", vq.getValidUntil() != null ? vq.getValidUntil().toString() : null);
            row.put("status", normalizeStatus(vq.getStatus()));
            row.put("createdAt", vq.getCreatedAt() != null ? vq.getCreatedAt().toString() : null);
            all.add(row);
        }
        for (CategoryVendorQuotation cq : categoryQuotationRepository.findByVendorOrderByIdDesc(vendor)) {
            CategoryVendorBooking linkedCb = cq.getBookingId() != null
                    ? categoryBookingRepository.findById(cq.getBookingId()).orElse(null)
                    : null;
            String cqMod = (cq.getRequestingModule() != null && !cq.getRequestingModule().isBlank())
                    ? cq.getRequestingModule().trim().toUpperCase(Locale.ROOT)
                    : (linkedCb != null ? resolveCategoryBookingModule(linkedCb) : "EVENT_MANAGEMENT");
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", cq.getId());
            row.put("source", "CATEGORY_QUOTATION");
            row.put("quotationCode", cq.getQuotationCode());
            row.put("requestingModule", cqMod);
            row.put("requesterRole", cqMod);
            row.put("requesterTypeLabel", requesterTypeLabel(cqMod));
            row.put("requesterVerifiedBadge", requesterVerifiedBadge(cqMod));
            row.put("categoryKey", "SERVICE");
            row.put("categoryName", "Service Quotation");
            row.put("serviceName", cq.getServiceName());
            row.put("customerName", cq.getCustomerName());
            row.put("customerEmail", cq.getCustomerEmail());
            row.put("eventDate", cq.getServiceDate() != null ? cq.getServiceDate().toString() : null);
            row.put("amount", cq.getGrandTotal() == null ? BigDecimal.ZERO : cq.getGrandTotal());
            row.put("advanceAmount", cq.getAdvanceAmount() == null ? BigDecimal.ZERO : cq.getAdvanceAmount());
            BigDecimal cqPaid = linkedCb != null && linkedCb.getAdvancePaid() != null ? linkedCb.getAdvancePaid() : BigDecimal.ZERO;
            String cqPayStatus = linkedCb != null ? nonBlankOr(linkedCb.getPaymentStatus(), "PENDING") : "PENDING";
            if (cq.getBookingId() != null) {
                List<PlatformPaymentRecord> payRecs = platformPaymentRepository
                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", cq.getBookingId());
                if (!payRecs.isEmpty()) {
                    PlatformPaymentRecord pr = payRecs.get(0);
                    BigDecimal prPaid = pr.getPaidAmount() != null ? pr.getPaidAmount() : BigDecimal.ZERO;
                    if (prPaid.compareTo(cqPaid) > 0) cqPaid = prPaid;
                    if ("PAID".equalsIgnoreCase(pr.getPaymentStatus())
                            || "PARTIALLY_PAID".equalsIgnoreCase(pr.getPaymentStatus())
                            || "NOT_PAID".equalsIgnoreCase(cqPayStatus)) {
                        cqPayStatus = nonBlankOr(pr.getPaymentStatus(), cqPayStatus);
                    }
                }
            }
            row.put("paidAmount", cqPaid);
            row.put("paymentStatus", cqPayStatus);
            row.put("validUntil", cq.getValidUntil() != null ? cq.getValidUntil().toString() : null);
            row.put("status", normalizeStatus(cq.getStatus()));
            row.put("createdAt", cq.getCreatedAt() != null ? cq.getCreatedAt().toString() : null);
            all.add(row);
        }
        String keyF = categoryKey != null && !categoryKey.isBlank() ? normalizeCategoryKey(categoryKey) : null;
        return all.stream()
                .filter(q -> keyF == null || keyF.equals(q.get("categoryKey")))
                .filter(q -> matchesRequesterRole(String.valueOf(q.getOrDefault("requestingModule", "")), requesterRole))
                .toList();
    }

    private static String resolveVenueEnquiryModule(VenueEnquiry e) {
        if (e == null) return "PUBLIC";
        if (e.getRequestingModule() != null && !e.getRequestingModule().isBlank()) return e.getRequestingModule().trim().toUpperCase(Locale.ROOT);
        if (e.getRequester() != null && e.getRequester().getRole() != null) return e.getRequester().getRole().name();
        return "PUBLIC";
    }

    private static String resolveVenueBookingModule(VenueBooking vb) {
        if (vb == null) return "PUBLIC";
        if (vb.getRequester() != null && vb.getRequester().getRole() != null) return vb.getRequester().getRole().name();
        if (vb.getQuotation() != null && vb.getQuotation().getEnquiry() != null) return resolveVenueEnquiryModule(vb.getQuotation().getEnquiry());
        return "PUBLIC";
    }

    private static String resolveCategoryBookingModule(CategoryVendorBooking cb) {
        if (cb == null) return "EVENT_MANAGEMENT";
        if (cb.getRequestingModule() != null && !cb.getRequestingModule().isBlank()) return cb.getRequestingModule().trim().toUpperCase(Locale.ROOT);
        if (cb.getOrganizer() != null && cb.getOrganizer().getRole() != null) return cb.getOrganizer().getRole().name();
        return "EVENT_MANAGEMENT";
    }

    private static boolean matchesRequesterRole(String actualRole, String filter) {
        if (filter == null || filter.isBlank() || "ALL".equalsIgnoreCase(filter)) return true;
        String f = filter.trim().toUpperCase(Locale.ROOT);
        if ("GENERAL".equals(f) || "NON_PRODUCTION".equals(f)) {
            return !"PRODUCTION_HOUSE".equalsIgnoreCase(actualRole);
        }
        return f.equalsIgnoreCase(actualRole);
    }

    private static String requesterTypeLabel(String role) {
        if ("PRODUCTION_HOUSE".equalsIgnoreCase(role)) return "Production Company";
        if ("CASTING".equalsIgnoreCase(role)) return "Casting Company";
        if ("EVENT_MANAGEMENT".equalsIgnoreCase(role)) return "Event Organizer";
        return "Client";
    }

    private static String requesterVerifiedBadge(String role) {
        if ("PRODUCTION_HOUSE".equalsIgnoreCase(role)) return "Verified Production Company";
        if ("CASTING".equalsIgnoreCase(role)) return "Verified Casting Company";
        return "Verified Partner";
    }

    @Transactional
    public Map<String, Object> getAnalytics(UserAccount vendor, String range) {
        Map<String, Object> overview = getUnifiedOverview(vendor, range);
        List<Map<String, Object>> bookings = listUnifiedBookings(vendor, null, null, null, null);
        long confirmed = bookings.stream().filter(b -> Set.of("CONFIRMED", "IN_PROGRESS", "COMPLETED", "ACCEPTED").contains(b.get("status"))).count();
        double conversionRate = bookings.isEmpty() ? 0.0 : Math.round((confirmed * 1000.0) / bookings.size()) / 10.0;

        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("totalCategories", overview.get("totalCategories"));
        kpis.put("totalActiveListings", overview.get("totalActiveListings"));
        kpis.put("totalBookings", overview.get("totalBookings"));
        kpis.put("pendingRequests", overview.get("pendingRequests"));
        kpis.put("confirmedBookings", overview.get("confirmedBookings"));
        kpis.put("completedBookings", overview.get("completedBookings"));
        kpis.put("pendingQuotations", overview.get("pendingQuotations"));
        kpis.put("totalEarnings", overview.get("totalEarnings"));
        kpis.put("pendingPayments", overview.get("pendingPayments"));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("kpis", kpis);
        res.put("categoryStats", overview.getOrDefault("categoryCards", List.of()));
        res.put("categoryRevenue", overview.getOrDefault("categoryRevenue", Map.of()));
        res.put("monthlyTrends", overview.get("monthlyTrends"));
        res.put("conversionRate", conversionRate);
        res.put("totalBookings", bookings.size());
        res.put("confirmedBookings", confirmed);
        return res;
    }

    @Transactional
    public String exportAnalyticsCsv(UserAccount vendor) {
        UserSubscription sub = subscriptionService.ensureActiveOrDefaultFree(vendor);
        String tier = sub != null && sub.getPlan() != null && sub.getPlan().getTier() != null
                ? sub.getPlan().getTier().toUpperCase(Locale.ROOT)
                : "FREE";
        if (!"PRO".equals(tier)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Report Export requires the Vendors Pro (₹2,499) subscription plan.");
        }
        List<Map<String, Object>> bookings = listUnifiedBookings(vendor, null, null, null, null);
        StringBuilder sb = new StringBuilder();
        sb.append("BookingCode,Category,ServiceTitle,CustomerName,EventDate,Amount,Status,PaymentStatus\n");
        for (Map<String, Object> b : bookings) {
            sb.append(csv(b.get("bookingCode"))).append(",")
              .append(csv(b.get("categoryName"))).append(",")
              .append(csv(b.get("serviceTitle"))).append(",")
              .append(csv(b.get("customerName"))).append(",")
              .append(csv(b.get("eventDate"))).append(",")
              .append(csv(b.get("amount"))).append(",")
              .append(csv(b.get("status"))).append(",")
              .append(csv(b.get("paymentStatus"))).append("\n");
        }
        return sb.toString();
    }

    public String csv(Object val) {
        String s = val == null ? "" : String.valueOf(val);
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    // ==================== ADMIN CATEGORY MODERATION ====================

    public List<Map<String, Object>> listCategoriesForAdmin(UserAccount vendor) {
        return vendorCategoryRepository.findByUserAccountOrderByIdAsc(vendor).stream()
                .map(this::toCategoryMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> adminModerateCategory(Long categoryId, VerificationStatus status, Boolean active, String reason) {
        VendorCategory vc = vendorCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor category not found."));
        if (status != null) vc.setVerificationStatus(status);
        if (active != null) vc.setActive(active);
        if (reason != null) vc.setRejectionReason(reason);
        vc.setUpdatedAt(LocalDateTime.now());
        VendorCategory saved = vendorCategoryRepository.save(vc);
        if (saved.getUserAccount() != null) {
            String msg = "Category \"" + saved.getDisplayName() + "\" status updated to "
                    + (saved.getVerificationStatus() != null ? saved.getVerificationStatus().name() : "UPDATED")
                    + (Boolean.FALSE.equals(saved.isActive()) ? " (Deactivated)" : "")
                    + (reason != null && !reason.isBlank() ? " — " + reason : "");
            notificationRepository.save(new VendorNotification(
                    saved.getUserAccount(),
                    "Category Moderation Update",
                    msg,
                    "CATEGORY_MODERATION",
                    saved.getId()
            ));
        }
        return toCategoryMap(saved);
    }

    // ==================== INTERNAL MAPPERS ====================

    private VendorCategory requireOwnedCategory(UserAccount vendor, Long id) {
        return vendorCategoryRepository.findByIdAndUserAccount(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor category not found."));
    }

    private void applyListingFields(VendorListingItem item, Map<String, Object> body) {
        if (body.get("title") != null) item.setTitle(String.valueOf(body.get("title")).trim());
        if (body.get("subType") != null) item.setSubType(String.valueOf(body.get("subType")).trim());
        if (body.get("description") != null) item.setDescription(String.valueOf(body.get("description")).trim());
        if (body.get("city") != null) item.setCity(String.valueOf(body.get("city")).trim());
        if (body.get("price") != null) item.setPrice(toDecimal(body.get("price"), BigDecimal.ZERO));
        if (body.get("pricingUnit") != null) item.setPricingUnit(String.valueOf(body.get("pricingUnit")).trim());
        if (body.get("capacityOrQty") != null) item.setCapacityOrQty(toInt(body.get("capacityOrQty"), 1));
        if (body.get("minQty") != null) item.setMinQty(toInt(body.get("minQty"), 1));
        if (body.get("maxQty") != null) item.setMaxQty(toInt(body.get("maxQty"), 1000));
        if (body.get("specsJson") != null) {
            item.setSpecsJson(String.valueOf(body.get("specsJson")));
        } else if (body.get("specifications") != null) {
            Object sp = body.get("specifications");
            if (sp instanceof String strSpec) {
                item.setSpecsJson(strSpec);
            } else {
                try { item.setSpecsJson(JSON_MAPPER.writeValueAsString(sp)); } catch (Exception ignored) {}
            }
        }
        if (body.get("mediaUrlsJson") != null) {
            item.setMediaUrlsJson(String.valueOf(body.get("mediaUrlsJson")));
        } else if (body.get("photos") instanceof List<?> photoList) {
            try { item.setMediaUrlsJson(JSON_MAPPER.writeValueAsString(photoList)); } catch (Exception ignored) {}
        }
        if (body.get("available") != null) item.setAvailable(Boolean.parseBoolean(String.valueOf(body.get("available"))));
    }

    private List<Map<String, Object>> buildMonthlyTrends(List<Map<String, Object>> bookings) {
        YearMonth now = YearMonth.now();
        Map<YearMonth, long[]> counts = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> earnings = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            counts.put(ym, new long[]{0L});
            earnings.put(ym, BigDecimal.ZERO);
        }
        for (Map<String, Object> b : bookings) {
            Object dt = b.get("eventDate") != null ? b.get("eventDate") : b.get("createdAt");
            if (dt == null) continue;
            try {
                LocalDate d = LocalDate.parse(String.valueOf(dt).substring(0, 10));
                YearMonth ym = YearMonth.from(d);
                if (counts.containsKey(ym)) {
                    counts.get(ym)[0]++;
                    if (Set.of("CONFIRMED", "IN_PROGRESS", "COMPLETED", "ACCEPTED").contains(b.get("status"))) {
                        earnings.put(ym, earnings.get(ym).add((BigDecimal) b.getOrDefault("amount", BigDecimal.ZERO)));
                    }
                }
            } catch (Exception ignored) {}
        }
        List<Map<String, Object>> res = new ArrayList<>();
        for (YearMonth ym : counts.keySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", ym.getMonth().name().substring(0, 3));
            row.put("bookings", counts.get(ym)[0]);
            row.put("earnings", earnings.get(ym));
            res.add(row);
        }
        return res;
    }

    private Map<String, Object> toCategoryMap(VendorCategory vc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", vc.getId());
        m.put("categoryKey", vc.getCategoryKey());
        m.put("displayName", vc.getDisplayName());
        m.put("businessSubName", vc.getBusinessSubName());
        m.put("description", vc.getDescription());
        m.put("detailsJson", vc.getDetailsJson() == null ? "{}" : vc.getDetailsJson());
        m.put("active", vc.isActive());
        m.put("verificationStatus", vc.getVerificationStatus() == null ? "APPROVED" : vc.getVerificationStatus().name());
        m.put("rejectionReason", vc.getRejectionReason());
        CategoryMeta meta = CATEGORY_MAP.get(vc.getCategoryKey());
        m.put("supportsInventory", meta != null && meta.supportsInventory());
        return m;
    }

    private Map<String, Object> toListingMap(VendorListingItem item) {
        String specsRaw = item.getSpecsJson() == null || item.getSpecsJson().isBlank() ? "{}" : item.getSpecsJson();
        Map<String, Object> specsMap = Map.of();
        try {
            Map<String, Object> parsed = JSON_MAPPER.readValue(specsRaw, new TypeReference<Map<String, Object>>() {});
            if (parsed != null) specsMap = parsed;
        } catch (Exception ignored) {}
        List<String> photos = VendorClientInfoHelper.parseMediaEntries(item.getMediaUrlsJson());
        String resolvedVendorCategory = item.getVendorCategoryCode() != null && !item.getVendorCategoryCode().isBlank()
                ? item.getVendorCategoryCode()
                : MASTER_TO_LISTING_CAT.getOrDefault(item.getCategoryKey(), item.getCategoryKey());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", item.getId());
        m.put("vendorCategoryId", item.getVendorCategory().getId());
        m.put("categoryKey", item.getCategoryKey());
        m.put("vendorCategory", resolvedVendorCategory);
        m.put("categoryName", item.getVendorCategory().getDisplayName());
        m.put("title", item.getTitle());
        m.put("subType", item.getSubType());
        m.put("description", item.getDescription());
        m.put("city", item.getCity());
        m.put("price", item.getPrice());
        m.put("pricingUnit", item.getPricingUnit());
        m.put("capacityOrQty", item.getCapacityOrQty());
        m.put("minQty", item.getMinQty());
        m.put("maxQty", item.getMaxQty());
        m.put("specsJson", specsRaw);
        m.put("specifications", specsMap);
        m.put("mediaUrlsJson", item.getMediaUrlsJson() == null ? "[]" : item.getMediaUrlsJson());
        m.put("photos", photos);
        m.put("imageUrl", photos.isEmpty() ? null : photos.get(0));
        m.put("available", item.isAvailable());
        m.put("active", item.isActive());
        return m;
    }

    private Map<String, Object> toInventoryMap(VendorInventoryItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", item.getId());
        m.put("categoryKey", item.getCategoryKey());
        m.put("itemName", item.getItemName());
        m.put("sku", item.getSku());
        m.put("totalQuantity", item.getTotalQuantity());
        m.put("availableQuantity", item.getAvailableQuantity());
        m.put("reservedQuantity", item.getReservedQuantity());
        m.put("purchaseCost", item.getPurchaseCost());
        m.put("conditionStatus", item.getConditionStatus());
        m.put("maintenanceStatus", item.getMaintenanceStatus());
        m.put("damageNotes", item.getDamageNotes());
        return m;
    }

    private String normalizeStatus(String s) {
        return s == null ? "PENDING" : s.trim().toUpperCase().replace(" ", "_");
    }

    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private String nonBlankOr(String v, String fb) { return (v != null && !v.isBlank()) ? v.trim() : fb; }
    private int toInt(Object o, int fb) {
        if (o == null || String.valueOf(o).isBlank()) return fb;
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return fb; }
    }
    private BigDecimal toDecimal(Object o, BigDecimal fb) {
        if (o == null || String.valueOf(o).isBlank()) return fb;
        try { return new BigDecimal(String.valueOf(o).trim()); } catch (Exception e) { return fb; }
    }
}
