package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandOffer;
import com.talentplatform.brand.model.BrandOfferClaim;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.BrandOfferClaimRepository;
import com.talentplatform.brand.repository.BrandOfferRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
public class BrandOffersController {

    private static final long MAX_MEDIA_BYTES = 25L * 1024L * 1024L;
    private static final Set<String> ALLOWED_MEDIA_EXT = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif", ".mp4", ".webm", ".mov");
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "DISCOUNT_PCT", "FLAT_OFF", "CASHBACK", "BOGO", "FREE_GIFT", "FREE_TRIAL", "BUNDLE", "REFERRAL", "FREE_CONSULTATION"
    );
    private static final Set<String> ALLOWED_STATUS = Set.of("DRAFT", "ACTIVE", "PAUSED", "EXPIRED");

    private final BrandOfferRepository offerRepo;
    private final BrandOfferClaimRepository claimRepo;
    private final BrandProfileRepository brandProfileRepo;
    private final NotificationRepository notificationRepo;
    private final SessionAuthService sessionAuthService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.VendorNotificationRepository vendorNotificationRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.UserAccountRepository userAccountRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public BrandOffersController(
            BrandOfferRepository offerRepo,
            BrandOfferClaimRepository claimRepo,
            BrandProfileRepository brandProfileRepo,
            NotificationRepository notificationRepo,
            SessionAuthService sessionAuthService
    ) {
        this.offerRepo = offerRepo;
        this.claimRepo = claimRepo;
        this.brandProfileRepo = brandProfileRepo;
        this.notificationRepo = notificationRepo;
        this.sessionAuthService = sessionAuthService;
    }

    // ==========================
    // BRAND DASHBOARD ENDPOINTS
    // ==========================

    @GetMapping("/api/v1/brand/offers")
    public List<Map<String, Object>> listBrandOffers(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "offerType", required = false) String offerType,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            HttpServletRequest request
    ) {
        BrandProfile brand = resolveOwnedBrand(request);
        List<BrandOffer> rows = offerRepo.findByBrandIdOrderByCreatedAtDesc(brand.getId());
        rows.forEach(this::autoExpireIfNeeded);

        String stFilter = trim(status).toUpperCase(Locale.ROOT);
        String qLower = trim(q).toLowerCase(Locale.ROOT);
        String typeFilter = trim(offerType).toUpperCase(Locale.ROOT);
        String catLower = trim(category).toLowerCase(Locale.ROOT);
        LocalDate fromDate = parseDate(from);
        LocalDate toDate = parseDate(to);

        return rows.stream()
                .filter(o -> {
                    if (stFilter.isEmpty() || "ALL".equals(stFilter)) return true;
                    String eff = effectiveStatus(o);
                    return stFilter.equalsIgnoreCase(eff);
                })
                .filter(o -> qLower.isEmpty()
                        || lower(o.getTitle()).contains(qLower)
                        || lower(o.getCouponCode()).contains(qLower)
                        || lower(o.getShortDescription()).contains(qLower))
                .filter(o -> typeFilter.isEmpty() || "ALL".equals(typeFilter) || typeFilter.equalsIgnoreCase(o.getOfferType()))
                .filter(o -> catLower.isEmpty() || "all".equals(catLower) || lower(o.getCategory()).contains(catLower))
                .filter(o -> fromDate == null || (o.getEndDate() == null || !o.getEndDate().isBefore(fromDate)))
                .filter(o -> toDate == null || (o.getStartDate() == null || !o.getStartDate().isAfter(toDate)))
                .map(o -> toOfferMap(o, false, false))
                .toList();
    }

    @GetMapping("/api/v1/brand/offers/{id}")
    public Map<String, Object> getBrandOffer(@PathVariable("id") Long id, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOffer offer = requireOwnedOffer(id, brand.getId());
        autoExpireIfNeeded(offer);
        return toOfferMap(offer, false, false);
    }

    @PostMapping(value = "/api/v1/brand/offers", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> createOffer(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOffer offer = new BrandOffer();
        offer.setBrandId(brand.getId());
        offer.setBrandName(firstNonBlank(brand.getBrandName(), "Brand Partner"));
        offer.setBrandLogoUrl(trimToNull(brand.getLogoUrl()));
        applyOfferPayload(offer, body, true);
        offer.setCreatedAt(LocalDateTime.now());
        offer.setUpdatedAt(LocalDateTime.now());
        BrandOffer saved = offerRepo.save(offer);
        if ("ACTIVE".equalsIgnoreCase(saved.getStatus())) {
            notifyProfessionalsOfOffer(saved);
        }
        return toOfferMap(saved, false, false);
    }

    @PostMapping(value = "/api/v1/brand/offers", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> createOfferMultipart(
            @RequestParam Map<String, String> params,
            @RequestParam(value = "bannerFile", required = false) MultipartFile bannerFile,
            @RequestParam(value = "bannerImage", required = false) MultipartFile bannerImage,
            @RequestParam(value = "file", required = false) MultipartFile file,
            HttpServletRequest request
    ) {
        BrandProfile brand = resolveOwnedBrand(request);
        Map<String, Object> body = new LinkedHashMap<>(params);
        MultipartFile upload = bannerFile != null && !bannerFile.isEmpty() ? bannerFile
                : (bannerImage != null && !bannerImage.isEmpty() ? bannerImage
                : (file != null && !file.isEmpty() ? file : null));
        if (upload != null) {
            body.put("bannerImageUrl", storeOfferMediaFile(upload));
        }
        if (body.containsKey("isDraft") && !body.containsKey("status")) {
            body.put("status", Boolean.parseBoolean(String.valueOf(body.get("isDraft"))) ? "DRAFT" : "ACTIVE");
        }
        BrandOffer offer = new BrandOffer();
        offer.setBrandId(brand.getId());
        offer.setBrandName(firstNonBlank(brand.getBrandName(), "Brand Partner"));
        offer.setBrandLogoUrl(trimToNull(brand.getLogoUrl()));
        applyOfferPayload(offer, body, true);
        offer.setCreatedAt(LocalDateTime.now());
        offer.setUpdatedAt(LocalDateTime.now());
        BrandOffer saved = offerRepo.save(offer);
        if ("ACTIVE".equalsIgnoreCase(saved.getStatus())) {
            notifyProfessionalsOfOffer(saved);
        }
        return toOfferMap(saved, false, false);
    }

    @PutMapping(value = "/api/v1/brand/offers/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    public Map<String, Object> updateOffer(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOffer offer = requireOwnedOffer(id, brand.getId());
        offer.setBrandName(firstNonBlank(brand.getBrandName(), offer.getBrandName(), "Brand Partner"));
        offer.setBrandLogoUrl(firstNonBlankOrNull(brand.getLogoUrl(), offer.getBrandLogoUrl()));
        applyOfferPayload(offer, body, false);
        offer.setUpdatedAt(LocalDateTime.now());
        autoExpireIfNeeded(offer);
        BrandOffer saved = offerRepo.save(offer);
        return toOfferMap(saved, false, false);
    }

    @PutMapping(value = "/api/v1/brand/offers/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String, Object> updateOfferMultipart(
            @PathVariable("id") Long id,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "bannerFile", required = false) MultipartFile bannerFile,
            @RequestParam(value = "bannerImage", required = false) MultipartFile bannerImage,
            @RequestParam(value = "file", required = false) MultipartFile file,
            HttpServletRequest request
    ) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOffer offer = requireOwnedOffer(id, brand.getId());
        Map<String, Object> body = new LinkedHashMap<>(params);
        MultipartFile upload = bannerFile != null && !bannerFile.isEmpty() ? bannerFile
                : (bannerImage != null && !bannerImage.isEmpty() ? bannerImage
                : (file != null && !file.isEmpty() ? file : null));
        if (upload != null) {
            body.put("bannerImageUrl", storeOfferMediaFile(upload));
        } else if (!body.containsKey("bannerImageUrl") && offer.getBannerImageUrl() != null) {
            body.put("bannerImageUrl", offer.getBannerImageUrl());
        }
        if (body.containsKey("isDraft") && !body.containsKey("status")) {
            body.put("status", Boolean.parseBoolean(String.valueOf(body.get("isDraft"))) ? "DRAFT" : "ACTIVE");
        }
        offer.setBrandName(firstNonBlank(brand.getBrandName(), offer.getBrandName(), "Brand Partner"));
        offer.setBrandLogoUrl(firstNonBlankOrNull(brand.getLogoUrl(), offer.getBrandLogoUrl()));
        applyOfferPayload(offer, body, false);
        offer.setUpdatedAt(LocalDateTime.now());
        autoExpireIfNeeded(offer);
        BrandOffer saved = offerRepo.save(offer);
        return toOfferMap(saved, false, false);
    }

    @PostMapping("/api/v1/brand/offers/{id}/status")
    @Transactional
    public Map<String, Object> updateOfferStatus(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOffer offer = requireOwnedOffer(id, brand.getId());
        String nextStatus = trim(body.get("status")).toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUS.contains(nextStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid offer status.");
        }
        if ("ACTIVE".equals(nextStatus) && offer.getEndDate() != null && offer.getEndDate().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date has already passed. Update validity dates before publishing.");
        }
        String prevStatus = offer.getStatus();
        offer.setStatus(nextStatus);
        offer.setUpdatedAt(LocalDateTime.now());
        BrandOffer saved = offerRepo.save(offer);
        if ("ACTIVE".equals(nextStatus) && !"ACTIVE".equalsIgnoreCase(prevStatus)) {
            notifyProfessionalsOfOffer(saved);
        }
        return toOfferMap(saved, false, false);
    }

    @PostMapping("/api/v1/brand/offers/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> duplicateOffer(@PathVariable("id") Long id, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOffer src = requireOwnedOffer(id, brand.getId());

        BrandOffer copy = new BrandOffer();
        copy.setBrandId(brand.getId());
        copy.setBrandName(src.getBrandName());
        copy.setBrandLogoUrl(src.getBrandLogoUrl());
        copy.setTitle((src.getTitle() != null ? src.getTitle() : "Offer") + " (Copy)");
        copy.setOfferType(src.getOfferType());
        copy.setShortDescription(src.getShortDescription());
        copy.setTermsAndConditions(src.getTermsAndConditions());
        copy.setDiscountValue(src.getDiscountValue());
        copy.setDiscountUnit(src.getDiscountUnit());
        copy.setMaxDiscountCap(src.getMaxDiscountCap());
        copy.setMinOrderValue(src.getMinOrderValue());
        copy.setCouponCode(src.getCouponCode() != null && !src.getCouponCode().isBlank() ? src.getCouponCode() + "2" : null);
        copy.setAutoApply(src.isAutoApply());
        copy.setWhatUserGets(src.getWhatUserGets());
        copy.setStartDate(src.getStartDate());
        copy.setEndDate(src.getEndDate());
        copy.setTotalUsesAllowed(src.getTotalUsesAllowed());
        copy.setPerUserLimit(src.getPerUserLimit());
        copy.setTotalClaims(0);
        copy.setCategory(src.getCategory());
        copy.setOfferCategoryLabel(src.getOfferCategoryLabel());
        copy.setAvailabilityChannel(src.getAvailabilityChannel());
        copy.setAvailabilityScope(src.getAvailabilityScope());
        copy.setSelectedCities(src.getSelectedCities());
        copy.setStoreLocationsJson(src.getStoreLocationsJson());
        copy.setWebsiteUrl(src.getWebsiteUrl());
        copy.setMobileAppUrl(src.getMobileAppUrl());
        copy.setCity(src.getCity());
        copy.setMinProfileType(src.getMinProfileType());
        copy.setVerifiedOnly(src.isVerifiedOnly());
        copy.setAudienceType(src.getAudienceType());
        copy.setBannerImageUrl(src.getBannerImageUrl());
        copy.setVideoUrl(src.getVideoUrl());
        copy.setCtaLabel(src.getCtaLabel());
        copy.setRedemptionMethod(src.getRedemptionMethod());
        copy.setRedemptionUrl(src.getRedemptionUrl());
        copy.setStatus("DRAFT");
        copy.setViewCount(0);
        copy.setClickCount(0);
        copy.setClaimCount(0);
        copy.setConversionCount(0);
        copy.setCreatedAt(LocalDateTime.now());
        copy.setUpdatedAt(LocalDateTime.now());

        return toOfferMap(offerRepo.save(copy), false, false);
    }

    @DeleteMapping("/api/v1/brand/offers/{id}")
    @Transactional
    public Map<String, Object> deleteOffer(@PathVariable("id") Long id, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOffer offer = requireOwnedOffer(id, brand.getId());
        List<BrandOfferClaim> claims = claimRepo.findByOfferIdOrderByCreatedAtDesc(offer.getId());
        if (!claims.isEmpty()) claimRepo.deleteAll(claims);
        offerRepo.delete(offer);
        return Map.of("ok", true, "deletedId", id);
    }

    @GetMapping("/api/v1/brand/offers/{id}/claims")
    public List<Map<String, Object>> listOfferClaims(@PathVariable("id") Long id, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        requireOwnedOffer(id, brand.getId());
        return claimRepo.findByOfferIdOrderByCreatedAtDesc(id).stream()
                .map(this::toClaimMap)
                .toList();
    }

    @PostMapping("/api/v1/brand/offers/claims/{claimId}/convert")
    @Transactional
    public Map<String, Object> markClaimConverted(@PathVariable("claimId") Long claimId, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandOfferClaim claim = claimRepo.findById(claimId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim record not found."));
        if (!Objects.equals(claim.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed.");
        }
        if (!"CONVERTED".equalsIgnoreCase(claim.getStatus())) {
            claim.setStatus("CONVERTED");
            claimRepo.save(claim);
            offerRepo.findById(claim.getOfferId()).ifPresent(o -> {
                o.setConversionCount(safeInt(o.getConversionCount()) + 1);
                o.setUpdatedAt(LocalDateTime.now());
                offerRepo.save(o);
            });
        }
        return toClaimMap(claim);
    }

    @PostMapping(value = "/api/v1/brand/offers/upload-media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadOfferMedia(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        resolveOwnedBrand(request);
        return Map.of("url", storeOfferMediaFile(file));
    }

    private String storeOfferMediaFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a media file.");
        }
        if (file.getSize() > MAX_MEDIA_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Media file must be 25MB or smaller.");
        }
        String orig = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase(Locale.ROOT) : "banner.jpg";
        String ext = orig.contains(".") ? orig.substring(orig.lastIndexOf('.')) : "";
        if (!ALLOWED_MEDIA_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported file format.");
        }
        String stored = UUID.randomUUID().toString().substring(0, 8) + "_" + orig.replaceAll("[^a-z0-9._-]", "_");
        try {
            Path dir = Paths.get(uploadDir, "brand-offers").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store offer media.");
        }
        return "/uploads/brand-offers/" + stored;
    }

    // ==========================
    // PUBLIC SITE ENDPOINTS
    // ==========================

    @GetMapping("/api/public/offers")
    public List<Map<String, Object>> listPublicOffers(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "offerType", required = false) String offerType,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "city", required = false) String city
    ) {
        String qLower = trim(q).toLowerCase(Locale.ROOT);
        String typeFilter = trim(offerType).toUpperCase(Locale.ROOT);
        String catLower = trim(category).toLowerCase(Locale.ROOT);
        String cityLower = trim(city).toLowerCase(Locale.ROOT);

        return offerRepo.findByStatusOrderByCreatedAtDesc("ACTIVE").stream()
                .peek(this::autoExpireIfNeeded)
                .filter(this::isCurrentlyVisible)
                .filter(o -> qLower.isEmpty()
                        || lower(o.getTitle()).contains(qLower)
                        || lower(o.getBrandName()).contains(qLower)
                        || lower(o.getShortDescription()).contains(qLower))
                .filter(o -> typeFilter.isEmpty() || "ALL".equals(typeFilter) || typeFilter.equalsIgnoreCase(o.getOfferType()))
                .filter(o -> catLower.isEmpty() || "all".equals(catLower) || lower(o.getCategory()).contains(catLower))
                .filter(o -> cityLower.isEmpty() || "all".equals(cityLower)
                        || lower(o.getCity()).contains("pan-india")
                        || lower(o.getCity()).contains(cityLower))
                .map(o -> toOfferMap(o, true, false))
                .toList();
    }

    @GetMapping("/api/public/offers/{id}")
    @Transactional
    public Map<String, Object> getPublicOfferDetail(@PathVariable("id") Long id) {
        BrandOffer offer = offerRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found."));
        autoExpireIfNeeded(offer);
        if (!isCurrentlyVisible(offer)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This offer is no longer active.");
        }
        offer.setViewCount(safeInt(offer.getViewCount()) + 1);
        offerRepo.save(offer);
        return toOfferMap(offer, true, false);
    }

    @PostMapping("/api/public/offers/{id}/click")
    @Transactional
    public Map<String, Object> trackOfferClick(@PathVariable("id") Long id) {
        BrandOffer offer = offerRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found."));
        offer.setClickCount(safeInt(offer.getClickCount()) + 1);
        offerRepo.save(offer);
        return Map.of("ok", true, "clickCount", offer.getClickCount());
    }

    @GetMapping("/api/public/brands/{slug}/offers")
    public List<Map<String, Object>> listPublicBrandOffers(@PathVariable("slug") String slug) {
        BrandProfile brand = resolveBrandBySlug(slug);
        if (brand == null) return List.of();
        return offerRepo.findByBrandIdOrderByCreatedAtDesc(brand.getId()).stream()
                .peek(this::autoExpireIfNeeded)
                .filter(this::isCurrentlyVisible)
                .map(o -> toOfferMap(o, true, false))
                .toList();
    }

    // =========================================
    // V1 OFFERS FEED & LIVE TRACKING ENDPOINTS
    // =========================================

    @GetMapping("/api/v1/offers/active")
    public List<Map<String, Object>> listActiveOffersV1(
            @RequestParam(value = "audience", required = false) String audience,
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "offerType", required = false) String offerType,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "city", required = false) String city,
            HttpServletRequest request
    ) {
        String qLower = trim(q).toLowerCase(Locale.ROOT);
        String typeFilter = trim(offerType).toUpperCase(Locale.ROOT);
        String catLower = trim(category).toLowerCase(Locale.ROOT);
        String cityLower = trim(city).toLowerCase(Locale.ROOT);
        String audFilter = trim(audience).toUpperCase(Locale.ROOT);

        UserAccount currentUser = sessionAuthService.getCurrentUser(request).orElse(null);
        String userRole = currentUser != null && currentUser.getRole() != null ? currentUser.getRole().name() : "";
        Set<Long> claimedIds = currentUser != null
                ? claimRepo.findByUserIdOrderByCreatedAtDesc(currentUser.getId()).stream()
                    .map(BrandOfferClaim::getOfferId)
                    .collect(Collectors.toSet())
                : Set.of();

        return offerRepo.findByStatusOrderByCreatedAtDesc("ACTIVE").stream()
                .peek(this::autoExpireIfNeeded)
                .filter(this::isCurrentlyVisible)
                .filter(o -> {
                    String oAud = firstNonBlank(o.getAudienceType(), "ALL").toUpperCase(Locale.ROOT);
                    if (!audFilter.isEmpty() && !"ALL".equals(audFilter)) {
                        return "ALL".equals(oAud) || oAud.equals(audFilter);
                    }
                    return userRole.isEmpty() || matchesAudience(o, userRole, "");
                })
                .filter(o -> qLower.isEmpty()
                        || lower(o.getTitle()).contains(qLower)
                        || lower(o.getBrandName()).contains(qLower)
                        || lower(o.getShortDescription()).contains(qLower)
                        || lower(o.getCouponCode()).contains(qLower)
                        || lower(o.getCategory()).contains(qLower))
                .filter(o -> typeFilter.isEmpty() || "ALL".equals(typeFilter) || typeFilter.equalsIgnoreCase(o.getOfferType()))
                .filter(o -> catLower.isEmpty() || "all".equals(catLower) || lower(o.getCategory()).contains(catLower))
                .filter(o -> cityLower.isEmpty() || "all".equals(cityLower)
                        || lower(o.getCity()).contains("pan-india")
                        || lower(o.getCity()).contains(cityLower))
                .map(o -> toOfferMap(o, true, claimedIds.contains(o.getId())))
                .toList();
    }

    @PostMapping("/api/v1/offers/{id}/view")
    @Transactional
    public Map<String, Object> trackOfferViewV1(@PathVariable("id") Long id) {
        BrandOffer offer = offerRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found."));
        offer.setViewCount(safeInt(offer.getViewCount()) + 1);
        offer.setUpdatedAt(LocalDateTime.now());
        offerRepo.save(offer);
        return Map.of("ok", true, "id", id, "viewCount", offer.getViewCount(), "viewsCount", offer.getViewCount());
    }

    @PostMapping("/api/v1/offers/{id}/click")
    @Transactional
    public Map<String, Object> trackOfferClickV1(@PathVariable("id") Long id) {
        BrandOffer offer = offerRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found."));
        offer.setClickCount(safeInt(offer.getClickCount()) + 1);
        offer.setUpdatedAt(LocalDateTime.now());
        offerRepo.save(offer);
        return Map.of("ok", true, "id", id, "clickCount", offer.getClickCount(), "clicksCount", offer.getClickCount());
    }

    @PostMapping("/api/v1/offers/{id}/claim")
    @Transactional
    public Map<String, Object> claimOfferV1(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        return claimOrApplyOffer(id, body, request);
    }

    // =========================================
    // PROFESSIONAL / EVENT / VENDOR ENDPOINTS
    // =========================================

    @GetMapping("/api/offers/for-you")
    public List<Map<String, Object>> listDealsForYou(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "offerType", required = false) String offerType,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "audience", required = false) String audience,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        String qLower = trim(q).toLowerCase(Locale.ROOT);
        String typeFilter = trim(offerType).toUpperCase(Locale.ROOT);
        String catLower = trim(category).toLowerCase(Locale.ROOT);
        String cityLower = trim(city).toLowerCase(Locale.ROOT);
        String userRole = user.getRole() != null ? user.getRole().name() : "";
        String audFilter = trim(audience).toUpperCase(Locale.ROOT);

        Set<Long> claimedIds = claimRepo.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(BrandOfferClaim::getOfferId)
                .collect(Collectors.toSet());

        return offerRepo.findByStatusOrderByCreatedAtDesc("ACTIVE").stream()
                .peek(this::autoExpireIfNeeded)
                .filter(this::isCurrentlyVisible)
                .filter(o -> matchesAudience(o, userRole, audFilter))
                .filter(o -> qLower.isEmpty()
                        || lower(o.getTitle()).contains(qLower)
                        || lower(o.getBrandName()).contains(qLower)
                        || lower(o.getShortDescription()).contains(qLower)
                        || lower(o.getCategory()).contains(qLower))
                .filter(o -> typeFilter.isEmpty() || "ALL".equals(typeFilter) || typeFilter.equalsIgnoreCase(o.getOfferType()))
                .filter(o -> catLower.isEmpty() || "all".equals(catLower) || lower(o.getCategory()).contains(catLower))
                .filter(o -> cityLower.isEmpty() || "all".equals(cityLower)
                        || lower(o.getCity()).contains("pan-india")
                        || lower(o.getCity()).contains(cityLower))
                .map(o -> toOfferMap(o, true, claimedIds.contains(o.getId())))
                .toList();
    }

    @PostMapping("/api/offers/{id}/claim")
    @Transactional
    public Map<String, Object> claimOrApplyOffer(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request);
        BrandOffer offer = offerRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found."));
        autoExpireIfNeeded(offer);
        if (!isCurrentlyVisible(offer)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This offer is no longer active or available.");
        }

        long userClaims = claimRepo.countByOfferIdAndUserId(offer.getId(), user.getId());
        int perUser = offer.getPerUserLimit() != null && offer.getPerUserLimit() > 0 ? offer.getPerUserLimit() : 1;
        if (userClaims >= perUser) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reached the claim limit for this offer.");
        }

        String actionType = isHiringOrServiceCta(offer.getCtaLabel()) ? "APPLY" : "CLAIM";
        BrandOfferClaim claim = new BrandOfferClaim();
        claim.setOfferId(offer.getId());
        claim.setBrandId(offer.getBrandId());
        claim.setUserId(user.getId());
        claim.setUserName(firstNonBlank(user.getFullName(), user.getOrganizationName(), user.getEmail()));
        claim.setUserEmail(user.getEmail());
        claim.setUserRole(user.getRole() != null ? user.getRole().name() : "PROFESSIONAL");
        claim.setActionType(actionType);
        claim.setStatus("CLAIMED");
        claim.setNotes(body != null ? trimToNull(str(body.get("notes"))) : null);
        claim.setCreatedAt(LocalDateTime.now());
        BrandOfferClaim savedClaim = claimRepo.save(claim);

        offer.setTotalClaims(safeInt(offer.getTotalClaims()) + 1);
        offer.setClaimCount(safeInt(offer.getClaimCount()) + 1);
        if (offer.getTotalUsesAllowed() != null && offer.getTotalUsesAllowed() > 0
                && offer.getTotalClaims() >= offer.getTotalUsesAllowed()) {
            offer.setStatus("EXPIRED");
        }
        offer.setUpdatedAt(LocalDateTime.now());
        offerRepo.save(offer);

        // Push into Brand's Collaboration & Inbox notifications
        Notification note = new Notification();
        note.setBrandId(offer.getBrandId());
        note.setType("OFFER_CLAIM");
        String verb = "APPLY".equals(actionType) ? "applied to" : "claimed";
        note.setMessage(savedClaim.getUserName() + " (" + savedClaim.getUserRole() + ") " + verb
                + " your offer \"" + offer.getTitle() + "\""
                + (offer.getCouponCode() != null && !offer.getCouponCode().isBlank() ? " [Code: " + offer.getCouponCode() + "]" : "")
                + ".");
        note.setRead(false);
        notificationRepo.save(note);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyBrandOfferClaim(offer, user, actionType);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ok", true);
        resp.put("claim", toClaimMap(savedClaim));
        resp.put("offer", toOfferMap(offer, true, true));
        resp.put("message", "APPLY".equals(actionType)
                ? "Application sent to " + firstNonBlank(offer.getBrandName(), "the brand") + "!"
                : "Offer claimed! Check your redemption details.");
        return resp;
    }

    // ==========================
    // HELPERS
    // ==========================

    private void applyOfferPayload(BrandOffer o, Map<String, Object> body, boolean isCreate) {
        String title = trim(body.get("title"));
        if (title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer title is required.");
        }
        String offerType = firstNonBlank(trim(body.get("offerType")).toUpperCase(Locale.ROOT), "DISCOUNT_PCT");
        if (!ALLOWED_TYPES.contains(offerType)) offerType = "DISCOUNT_PCT";

        BigDecimal discountValue = parseDecimal(body.get("discountValue"));
        if (discountValue == null || discountValue.compareTo(BigDecimal.ZERO) <= 0) {
            if (!Set.of("BOGO", "FREE_GIFT", "FREE_TRIAL", "FREE_CONSULTATION").contains(offerType)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount value is required and must be greater than 0.");
            }
            discountValue = BigDecimal.ZERO;
        }

        LocalDate startDate = parseDate(str(body.get("startDate")));
        LocalDate endDate = parseDate(str(body.get("endDate")));
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date cannot be earlier than start date.");
        }

        o.setTitle(title);
        o.setOfferType(offerType);
        o.setShortDescription(trimToNull(str(body.get("shortDescription"))));
        o.setTermsAndConditions(trimToNull(str(body.get("termsAndConditions"))));
        o.setDiscountValue(discountValue);
        String unit = trim(body.get("discountUnit")).toUpperCase(Locale.ROOT);
        if (unit.isEmpty()) unit = "DISCOUNT_PCT".equals(offerType) ? "PCT" : "INR";
        o.setDiscountUnit(unit);
        o.setMaxDiscountCap(parseDecimalOrNull(body.get("maxDiscountCap")));
        o.setMinOrderValue(parseDecimalOrNull(body.get("minOrderValue")));
        o.setCouponCode(trimToNull(str(body.get("couponCode")).toUpperCase(Locale.ROOT)));
        o.setAutoApply(Boolean.parseBoolean(String.valueOf(body.getOrDefault("autoApply", false))));
        o.setWhatUserGets(trimToNull(str(body.get("whatUserGets"))));
        o.setStartDate(startDate);
        o.setEndDate(endDate);
        o.setTotalUsesAllowed(parsePositiveIntOrNull(body.get("totalUsesAllowed")));
        Integer perUser = parsePositiveIntOrNull(body.get("perUserLimit"));
        o.setPerUserLimit(perUser != null ? perUser : 1);
        o.setCategory(firstNonBlank(trim(body.get("category")), trim(body.get("offerCategoryLabel")), "All Categories"));
        o.setOfferCategoryLabel(firstNonBlank(trim(body.get("offerCategoryLabel")), o.getCategory(), "Discount / Sale"));
        String availCh = firstNonBlank(trim(body.get("availabilityChannel")).toUpperCase(Locale.ROOT), "ONLINE");
        if (!Set.of("ONLINE", "OFFLINE", "BOTH").contains(availCh)) availCh = "ONLINE";
        o.setAvailabilityChannel(availCh);
        String availScope = firstNonBlank(trim(body.get("availabilityScope")).toUpperCase(Locale.ROOT), "PAN_INDIA");
        if (!Set.of("PAN_INDIA", "SELECTED_CITIES", "SPECIFIC_STORES").contains(availScope)) availScope = "PAN_INDIA";
        o.setAvailabilityScope(availScope);
        o.setSelectedCities(trimToNull(str(body.get("selectedCities"))));
        o.setStoreLocationsJson(trimToNull(str(body.get("storeLocationsJson"))));
        o.setWebsiteUrl(trimToNull(str(body.get("websiteUrl"))));
        o.setMobileAppUrl(trimToNull(str(body.get("mobileAppUrl"))));
        String derivedCity = trim(body.get("city"));
        if (derivedCity.isEmpty()) {
            if ("SELECTED_CITIES".equals(availScope) && o.getSelectedCities() != null) derivedCity = o.getSelectedCities();
            else if ("SPECIFIC_STORES".equals(availScope)) derivedCity = "Selected Stores";
            else derivedCity = "Pan-India";
        }
        o.setCity(derivedCity);
        o.setMinProfileType(firstNonBlank(trim(body.get("minProfileType")), "ALL"));
        o.setVerifiedOnly(Boolean.parseBoolean(String.valueOf(body.getOrDefault("verifiedOnly", false))));
        o.setAudienceType(firstNonBlank(trim(body.get("audienceType")).toUpperCase(Locale.ROOT), "ALL"));
        o.setBannerImageUrl(trimToNull(str(body.get("bannerImageUrl"))));
        o.setVideoUrl(trimToNull(str(body.get("videoUrl"))));
        o.setCtaLabel(firstNonBlank(trim(body.get("ctaLabel")), "Claim Offer"));
        o.setRedemptionMethod(firstNonBlank(trim(body.get("redemptionMethod")).toUpperCase(Locale.ROOT), "COUPON_CODE"));
        String redUrl = trimToNull(str(body.get("redemptionUrl")));
        if (redUrl == null && o.getWebsiteUrl() != null) redUrl = o.getWebsiteUrl();
        o.setRedemptionUrl(redUrl);

        String status = trim(body.get("status")).toUpperCase(Locale.ROOT);
        if (status.isEmpty()) status = isCreate ? "DRAFT" : firstNonBlank(o.getStatus(), "DRAFT");
        if (!ALLOWED_STATUS.contains(status)) status = "DRAFT";
        o.setStatus(status);
    }

    private void notifyProfessionalsOfOffer(BrandOffer offer) {
        if (vendorNotificationRepo == null || userAccountRepo == null || offer == null) return;
        String aud = firstNonBlank(offer.getAudienceType(), "ALL").toUpperCase(Locale.ROOT);
        boolean includePros = Set.of("PROFESSIONALS", "ALL", "PUBLIC").contains(aud);
        boolean includeUsers = Set.of("ALL", "PUBLIC", "USERS", "USER").contains(aud);
        if (!includePros && !includeUsers) return;
        if (!isCurrentlyVisible(offer)) return;

        String title = "New Brand Offer & Deal";
        String badge = formatDiscountBadge(offer);
        String codePart = (offer.getCouponCode() != null && !offer.getCouponCode().isBlank())
                ? " — Code: " + offer.getCouponCode()
                : "";
        String message = firstNonBlank(offer.getBrandName(), "A Brand") + " posted '" + offer.getTitle()
                + "' (" + badge + ")" + codePart;

        try {
            List<UserAccount> recipients = userAccountRepo.findAll().stream()
                    .filter(u -> !u.isSuspended())
                    .filter(u -> (includePros && (u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER))
                            || (includeUsers && u.getRole() == UserRole.USER))
                    .toList();
            List<com.example.demo.model.VendorNotification> notes = new ArrayList<>();
            for (UserAccount u : recipients) {
                notes.add(new com.example.demo.model.VendorNotification(
                        u, title, message, "BRAND_OFFER", offer.getId()
                ));
            }
            if (!notes.isEmpty()) {
                vendorNotificationRepo.saveAll(notes);
            }
        } catch (Exception ignored) {
            // Never fail offer publish if notification dispatch encounters a non-critical error
        }
    }

    private void autoExpireIfNeeded(BrandOffer o) {
        if (!"ACTIVE".equalsIgnoreCase(o.getStatus())) return;
        boolean dateExpired = o.getEndDate() != null && o.getEndDate().isBefore(LocalDate.now());
        boolean usesExhausted = o.getTotalUsesAllowed() != null && o.getTotalUsesAllowed() > 0
                && safeInt(o.getTotalClaims()) >= o.getTotalUsesAllowed();
        if (dateExpired || usesExhausted) {
            o.setStatus("EXPIRED");
            o.setUpdatedAt(LocalDateTime.now());
            offerRepo.save(o);
        }
    }

    private boolean isCurrentlyVisible(BrandOffer o) {
        if (!"ACTIVE".equalsIgnoreCase(o.getStatus())) return false;
        LocalDate today = LocalDate.now();
        if (o.getStartDate() != null && o.getStartDate().isAfter(today)) return false;
        if (o.getEndDate() != null && o.getEndDate().isBefore(today)) return false;
        if (o.getTotalUsesAllowed() != null && o.getTotalUsesAllowed() > 0
                && safeInt(o.getTotalClaims()) >= o.getTotalUsesAllowed()) return false;
        return true;
    }

    private boolean matchesAudience(BrandOffer o, String userRole, String requestedAudience) {
        String aud = firstNonBlank(o.getAudienceType(), "ALL").toUpperCase(Locale.ROOT);
        if (!requestedAudience.isEmpty() && !"ALL".equals(requestedAudience)) {
            if (!"ALL".equals(aud) && !aud.equals(requestedAudience)) return false;
        }
        if ("ALL".equals(aud) || "PUBLIC".equals(aud)) return true;
        if ("USERS".equals(aud) || "USER".equals(aud)) return "USER".equals(userRole);
        if ("PROFESSIONALS".equals(aud)) return Set.of("ACTOR", "INFLUENCER", "PROFESSIONAL").contains(userRole);
        if ("EVENTS".equals(aud)) return "EVENT_MANAGEMENT".equals(userRole);
        if ("VENDORS".equals(aud)) return "VENDOR".equals(userRole);
        return true;
    }

    private boolean isHiringOrServiceCta(String ctaLabel) {
        String l = lower(ctaLabel);
        return l.contains("apply") || l.contains("contact") || l.contains("book");
    }

    private BrandProfile resolveOwnedBrand(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandProfileRepo.findByAccountEmailIgnoreCase(user.getEmail())
                .orElseGet(() -> {
                    BrandProfile bp = new BrandProfile();
                    bp.setAccountEmail(user.getEmail());
                    bp.setBrandName(firstNonBlank(user.getOrganizationName(), user.getFullName(), "Brand Partner"));
                    return brandProfileRepo.save(bp);
                });
    }

    private BrandOffer requireOwnedOffer(Long id, Long brandId) {
        BrandOffer offer = offerRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found."));
        if (!Objects.equals(offer.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only manage your own brand offers.");
        }
        return offer;
    }

    private BrandProfile resolveBrandBySlug(String slug) {
        String clean = trim(slug);
        if (clean.matches("^\\d+$")) {
            return brandProfileRepo.findById(Long.valueOf(clean)).orElse(null);
        }
        return brandProfileRepo.findAll().stream()
                .filter(b -> b.getBrandName() != null && slugify(b.getBrandName()).equalsIgnoreCase(clean))
                .findFirst()
                .orElse(null);
    }

    private Map<String, Object> toOfferMap(BrandOffer o, boolean publicView, boolean alreadyClaimed) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("brandId", o.getBrandId());
        m.put("brandName", firstNonBlank(o.getBrandName(), "Brand Partner"));
        m.put("brandLogoUrl", str(o.getBrandLogoUrl()));
        m.put("brandSlug", slugify(firstNonBlank(o.getBrandName(), String.valueOf(o.getBrandId()))));
        m.put("title", o.getTitle());
        m.put("offerType", o.getOfferType());
        m.put("offerTypeLabel", formatOfferTypeLabel(o.getOfferType()));
        m.put("shortDescription", str(o.getShortDescription()));
        m.put("termsAndConditions", str(o.getTermsAndConditions()));
        m.put("discountValue", o.getDiscountValue() != null ? o.getDiscountValue() : BigDecimal.ZERO);
        m.put("discountUnit", firstNonBlank(o.getDiscountUnit(), "PCT"));
        m.put("discountBadge", formatDiscountBadge(o));
        m.put("maxDiscountCap", o.getMaxDiscountCap());
        m.put("minOrderValue", o.getMinOrderValue());
        m.put("couponCode", str(o.getCouponCode()));
        m.put("autoApply", o.isAutoApply());
        m.put("whatUserGets", str(o.getWhatUserGets()));
        m.put("startDate", o.getStartDate() != null ? o.getStartDate().toString() : "");
        m.put("endDate", o.getEndDate() != null ? o.getEndDate().toString() : "");
        m.put("totalUsesAllowed", o.getTotalUsesAllowed());
        m.put("perUserLimit", o.getPerUserLimit());
        m.put("totalClaims", safeInt(o.getTotalClaims()));
        m.put("category", firstNonBlank(o.getCategory(), "All Categories"));
        m.put("offerCategoryLabel", firstNonBlank(o.getOfferCategoryLabel(), o.getCategory(), "Discount / Sale"));
        m.put("availabilityChannel", firstNonBlank(o.getAvailabilityChannel(), "ONLINE"));
        m.put("availabilityScope", firstNonBlank(o.getAvailabilityScope(), "PAN_INDIA"));
        m.put("selectedCities", str(o.getSelectedCities()));
        m.put("storeLocationsJson", str(o.getStoreLocationsJson()));
        m.put("websiteUrl", str(o.getWebsiteUrl()));
        m.put("mobileAppUrl", str(o.getMobileAppUrl()));
        m.put("city", firstNonBlank(o.getCity(), "Pan-India"));
        m.put("minProfileType", firstNonBlank(o.getMinProfileType(), "ALL"));
        m.put("verifiedOnly", o.isVerifiedOnly());
        m.put("audienceType", firstNonBlank(o.getAudienceType(), "ALL"));
        m.put("bannerImageUrl", str(o.getBannerImageUrl()));
        m.put("videoUrl", str(o.getVideoUrl()));
        m.put("ctaLabel", firstNonBlank(o.getCtaLabel(), "Claim Offer"));
        m.put("redemptionMethod", firstNonBlank(o.getRedemptionMethod(), "COUPON_CODE"));
        m.put("redemptionUrl", str(o.getRedemptionUrl()));
        m.put("status", publicView ? firstNonBlank(o.getStatus(), "DRAFT") : effectiveStatus(o));
        m.put("rawStatus", firstNonBlank(o.getStatus(), "DRAFT"));
        m.put("alreadyClaimed", alreadyClaimed);
        m.put("viewCount", safeInt(o.getViewCount()));
        m.put("viewsCount", safeInt(o.getViewCount()));
        m.put("clickCount", safeInt(o.getClickCount()));
        m.put("clicksCount", safeInt(o.getClickCount()));
        m.put("claimCount", safeInt(o.getClaimCount()));
        m.put("claimsCount", safeInt(o.getClaimCount()));
        m.put("conversionCount", safeInt(o.getConversionCount()));
        m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().toString() : "");
        m.put("updatedAt", o.getUpdatedAt() != null ? o.getUpdatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toClaimMap(BrandOfferClaim c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("offerId", c.getOfferId());
        m.put("userId", c.getUserId());
        m.put("userName", c.getUserName());
        m.put("userEmail", c.getUserEmail());
        m.put("userRole", c.getUserRole());
        m.put("actionType", c.getActionType());
        m.put("status", c.getStatus());
        m.put("notes", str(c.getNotes()));
        m.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : "");
        return m;
    }

    private static String effectiveStatus(BrandOffer o) {
        String st = firstNonBlank(o.getStatus(), "DRAFT").toUpperCase(Locale.ROOT);
        if ("ACTIVE".equals(st) && o.getStartDate() != null && o.getStartDate().isAfter(LocalDate.now())) {
            return "SCHEDULED";
        }
        return st;
    }

    private static String formatOfferTypeLabel(String offerType) {
        return switch (firstNonBlank(offerType, "DISCOUNT_PCT")) {
            case "DISCOUNT_PCT" -> "Discount %";
            case "FLAT_OFF" -> "Flat Off";
            case "CASHBACK" -> "Cashback";
            case "BOGO" -> "Buy 1 Get 1";
            case "FREE_GIFT" -> "Free Gift";
            case "FREE_TRIAL" -> "Free Trial";
            case "BUNDLE" -> "Bundle";
            case "REFERRAL" -> "Referral";
            case "FREE_CONSULTATION" -> "Free Consultation";
            default -> offerType;
        };
    }

    private static String formatDiscountBadge(BrandOffer o) {
        BigDecimal v = o.getDiscountValue() != null ? o.getDiscountValue() : BigDecimal.ZERO;
        String num = v.stripTrailingZeros().toPlainString();
        return switch (firstNonBlank(o.getOfferType(), "DISCOUNT_PCT")) {
            case "DISCOUNT_PCT" -> num + "% OFF";
            case "FLAT_OFF" -> "₹" + num + " OFF";
            case "CASHBACK" -> "PCT".equalsIgnoreCase(o.getDiscountUnit()) ? num + "% CASHBACK" : "₹" + num + " CASHBACK";
            case "BOGO" -> "BUY 1 GET 1";
            case "FREE_GIFT" -> "FREE GIFT";
            case "FREE_TRIAL" -> "FREE TRIAL";
            case "BUNDLE" -> "BUNDLE DEAL";
            case "REFERRAL" -> "REFERRAL BONUS";
            case "FREE_CONSULTATION" -> "FREE CONSULT";
            default -> "PCT".equalsIgnoreCase(o.getDiscountUnit()) ? num + "% OFF" : "₹" + num + " OFF";
        };
    }

    private static String slugify(String s) {
        return lower(s).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }
    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String trim(Object v) { return str(v); }
    private static String trimToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static String lower(String v) { return v == null ? "" : v.toLowerCase(Locale.ROOT); }
    private static int safeInt(Integer v) { return v == null ? 0 : v; }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
    private static String firstNonBlankOrNull(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return null;
    }
    private static BigDecimal parseDecimal(Object v) {
        if (v == null || str(v).isEmpty()) return null;
        try { return new BigDecimal(str(v).replace(",", "")); } catch (Exception e) { return null; }
    }
    private static BigDecimal parseDecimalOrNull(Object v) {
        BigDecimal d = parseDecimal(v);
        return (d != null && d.compareTo(BigDecimal.ZERO) > 0) ? d : null;
    }
    private static Integer parsePositiveIntOrNull(Object v) {
        if (v == null || str(v).isEmpty()) return null;
        try {
            int n = Integer.parseInt(str(v));
            return n > 0 ? n : null;
        } catch (Exception e) { return null; }
    }
    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.trim().substring(0, Math.min(10, s.trim().length()))); } catch (Exception e) { return null; }
    }
}
