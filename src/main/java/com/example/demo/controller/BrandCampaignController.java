package com.example.demo.controller;

import com.example.demo.model.BrandPromotionalPost;
import com.example.demo.model.MediaPromoView;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.BrandPromotionalPostRepository;
import com.example.demo.repository.MediaPromoViewRepository;
import com.example.demo.service.BrandCampaignService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
public class BrandCampaignController {

    private final SessionAuthService sessionAuthService;
    private final BrandCampaignService brandCampaignService;
    private final MediaPromoViewRepository mediaPromoViewRepo;
    private final BrandPromotionalPostRepository promoPostRepo;
    private final FileStorageService fileStorage;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    public BrandCampaignController(
            SessionAuthService sessionAuthService,
            BrandCampaignService brandCampaignService,
            MediaPromoViewRepository mediaPromoViewRepo,
            BrandPromotionalPostRepository promoPostRepo,
            FileStorageService fileStorage) {
        this.sessionAuthService = sessionAuthService;
        this.brandCampaignService = brandCampaignService;
        this.mediaPromoViewRepo = mediaPromoViewRepo;
        this.promoPostRepo = promoPostRepo;
        this.fileStorage = fileStorage;
    }

    @GetMapping("/api/public/brand-promotional-posts")
    public List<Map<String, Object>> listPublicPromotionalPosts() {
        java.time.LocalDate today = java.time.LocalDate.now();
        return promoPostRepo.findAll().stream()
                .filter(p -> p.getStatus() == null || !"EXPIRED".equalsIgnoreCase(p.getStatus()))
                .filter(p -> p.getOfferEndDate() == null || !p.getOfferEndDate().isBefore(today))
                .sorted(java.util.Comparator.comparing(BrandPromotionalPost::getCreatedAt, java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .map(p -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id", p.getId());
                    m.put("title", p.getTitle());
                    String bName = (p.getBrand() != null && p.getBrand().getOrganizationName() != null && !p.getBrand().getOrganizationName().isBlank())
                            ? p.getBrand().getOrganizationName()
                            : (p.getBrand() != null && p.getBrand().getFullName() != null ? p.getBrand().getFullName() : "Brand Partner");
                    m.put("brandName", bName);
                    m.put("shortDescription", p.getDescription() != null ? p.getDescription() : "");
                    m.put("description", p.getDescription() != null ? p.getDescription() : "");
                    m.put("couponCode", p.getOfferCode() != null ? p.getOfferCode() : "");
                    m.put("offerCode", p.getOfferCode() != null ? p.getOfferCode() : "");
                    m.put("category", p.getProductCategory() != null && !p.getProductCategory().isBlank() ? p.getProductCategory() : "General Products");
                    m.put("city", p.getTargetLocations() != null && !p.getTargetLocations().isBlank() ? p.getTargetLocations() : "Pan-India");
                    m.put("posterUrl", p.getThumbUrl() != null && !p.getThumbUrl().isBlank() ? p.getThumbUrl() : (p.getVideoUrl() != null ? p.getVideoUrl() : ""));
                    m.put("bannerImageUrl", p.getThumbUrl() != null ? p.getThumbUrl() : "");
                    m.put("offerType", (p.getOfferCode() != null && !p.getOfferCode().isBlank()) ? "COUPON" : "DEAL");
                    m.put("status", p.getStatus() != null ? p.getStatus() : "ACTIVE");
                    m.put("audienceType", "ALL");
                    m.put("startDate", p.getOfferStartDate() != null ? p.getOfferStartDate().toString() : "");
                    m.put("endDate", p.getOfferEndDate() != null ? p.getOfferEndDate().toString() : "");
                    m.put("ctaUrl", p.getOnlineProductUrl() != null && !p.getOnlineProductUrl().isBlank() ? p.getOnlineProductUrl() : (p.getOfflineLocationUrl() != null ? p.getOfflineLocationUrl() : ""));
                    m.put("onlineProductUrl", p.getOnlineProductUrl() != null ? p.getOnlineProductUrl() : "");
                    m.put("offlineLocationUrl", p.getOfflineLocationUrl() != null ? p.getOfflineLocationUrl() : "");
                    m.put("source", "BRAND_PROMO_POST");
                    return m;
                }).toList();
    }

    @GetMapping("/api/v1/brand/promotional-posts")
    public List<Map<String, Object>> listPromotionalPosts(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        List<BrandPromotionalPost> expired = promoPostRepo.findByOfferEndDateBefore(java.time.LocalDate.now());
        boolean changed = false;
        for (BrandPromotionalPost ep : expired) {
            if (!"EXPIRED".equalsIgnoreCase(ep.getStatus())) {
                ep.setStatus("EXPIRED");
                changed = true;
            }
        }
        if (changed) {
            promoPostRepo.saveAll(expired);
        }
        List<BrandPromotionalPost> posts = promoPostRepo.findByBrandOrderByCreatedAtDescIdDesc(brand);
        List<MediaPromoView> rows = mediaPromoViewRepo.findByTargetTypeAndOwnerId("BRAND_PROMO", brand.getId());
        Map<String, List<MediaPromoView>> byItem = rows.stream()
                .collect(java.util.stream.Collectors.groupingBy(MediaPromoView::getItemId));

        return posts.stream().map(p -> {
            String key = "post-" + p.getId();
            List<MediaPromoView> views = byItem.getOrDefault(key, List.of());
            long uniqueViewers = views.stream().map(MediaPromoView::getViewerUserId).distinct().count();
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("viewKey", key);
            m.put("title", p.getTitle());
            m.put("description", p.getDescription());
            m.put("videoUrl", p.getVideoUrl());
            m.put("thumbUrl", p.getThumbUrl());
            m.put("offerCode", p.getOfferCode());
            m.put("productCategory", p.getProductCategory() != null && !p.getProductCategory().isBlank() ? p.getProductCategory() : "General Products");
            m.put("offerStartDate", p.getOfferStartDate() != null ? p.getOfferStartDate().toString() : "");
            m.put("offerEndDate", p.getOfferEndDate() != null ? p.getOfferEndDate().toString() : "");
            m.put("targetLocations", p.getTargetLocations());
            m.put("platforms", p.getPlatforms());
            m.put("availabilityType", p.getAvailabilityType() != null && !p.getAvailabilityType().isBlank() ? p.getAvailabilityType() : "NONE");
            m.put("onlineProductUrl", p.getOnlineProductUrl() != null ? p.getOnlineProductUrl() : "");
            m.put("offlineLocationUrl", p.getOfflineLocationUrl() != null ? p.getOfflineLocationUrl() : "");
            m.put("offlineStoreAddress", p.getOfflineStoreAddress() != null ? p.getOfflineStoreAddress() : "");
            m.put("status", p.getStatus());
            m.put("createdAt", p.getCreatedAt());
            m.put("views", views.size());
            m.put("uniqueViewers", uniqueViewers);
            return m;
        }).toList();
    }

    @PostMapping(value = "/api/v1/brand/promotional-posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> createPromotionalPost(
            HttpServletRequest request,
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "offerCode", required = false) String offerCode,
            @RequestParam(value = "productCategory", required = false) String productCategory,
            @RequestParam(value = "offerStartDate", required = false) String offerStartDateStr,
            @RequestParam(value = "offerEndDate", required = false) String offerEndDateStr,
            @RequestParam(value = "targetLocations", required = false) String targetLocations,
            @RequestParam(value = "platforms", required = false) String platforms,
            @RequestParam(value = "availabilityType", required = false) String availabilityType,
            @RequestParam(value = "onlineProductUrl", required = false) String onlineProductUrl,
            @RequestParam(value = "offlineLocationUrl", required = false) String offlineLocationUrl,
            @RequestParam(value = "offlineStoreAddress", required = false) String offlineStoreAddress,
            @RequestParam(value = "videoUrl", required = false) String externalVideoUrl,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile,
            @RequestParam(value = "posterFile", required = false) MultipartFile posterFile) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Promotional post title is required.");
        }
        java.time.LocalDate parsedStartDate = null;
        if (offerStartDateStr != null && !offerStartDateStr.isBlank()) {
            try {
                parsedStartDate = java.time.LocalDate.parse(offerStartDateStr.trim());
            } catch (Exception ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid offer start date format.");
            }
        }
        java.time.LocalDate parsedEndDate = null;
        if (offerEndDateStr != null && !offerEndDateStr.isBlank()) {
            try {
                parsedEndDate = java.time.LocalDate.parse(offerEndDateStr.trim());
            } catch (Exception ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid offer end date format.");
            }
            if (parsedEndDate.isBefore(java.time.LocalDate.now())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer valid-until date cannot be in the past.");
            }
            if (parsedStartDate != null && parsedEndDate.isBefore(parsedStartDate)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer Valid To date cannot be before Valid From date.");
            }
        }
        String storedVideoUrl = "";
        if (videoFile != null && !videoFile.isEmpty()) {
            storedVideoUrl = fileStorage.store(videoFile, "brand-promos");
        } else if (externalVideoUrl != null && !externalVideoUrl.isBlank()) {
            String trimmed = externalVideoUrl.trim();
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Video URL must start with http:// or https://");
            }
            storedVideoUrl = trimmed;
        }
        String storedThumbUrl = null;
        if (posterFile != null && !posterFile.isEmpty()) {
            storedThumbUrl = fileStorage.store(posterFile, "brand-promos");
        }
        if ((storedVideoUrl == null || storedVideoUrl.isBlank()) && (storedThumbUrl == null || storedThumbUrl.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload a poster image, a promotional video file, or provide a video URL.");
        }

        String normAvail = normalizeAvailabilityType(availabilityType);
        String cleanOnlineUrl = validatePurchaseUrl(onlineProductUrl, "Online product website URL");
        String cleanOfflineUrl = validatePurchaseUrl(offlineLocationUrl, "Offline store location URL");
        if (("ONLINE".equals(normAvail) || "BOTH".equals(normAvail)) && cleanOnlineUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide the Online Product Website URL.");
        }
        if (("OFFLINE".equals(normAvail) || "BOTH".equals(normAvail)) && cleanOfflineUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide the Offline Store Location URL.");
        }

        BrandPromotionalPost post = new BrandPromotionalPost();
        post.setBrand(brand);
        post.setTitle(title.trim());
        post.setDescription(description != null ? description.trim() : "");
        post.setVideoUrl(storedVideoUrl);
        post.setThumbUrl(storedThumbUrl);
        post.setOfferCode(offerCode != null ? offerCode.trim() : "");
        post.setProductCategory(productCategory != null && !productCategory.isBlank() ? productCategory.trim() : "General Products");
        post.setOfferStartDate(parsedStartDate);
        post.setOfferEndDate(parsedEndDate);
        post.setTargetLocations(targetLocations != null && !targetLocations.isBlank() ? targetLocations.trim() : "Pan-India");
        post.setPlatforms(platforms != null && !platforms.isBlank() ? platforms.trim() : "Entertainment World");
        post.setAvailabilityType(normAvail);
        post.setOnlineProductUrl(("ONLINE".equals(normAvail) || "BOTH".equals(normAvail)) ? cleanOnlineUrl : "");
        post.setOfflineLocationUrl(("OFFLINE".equals(normAvail) || "BOTH".equals(normAvail)) ? cleanOfflineUrl : "");
        post.setOfflineStoreAddress(("OFFLINE".equals(normAvail) || "BOTH".equals(normAvail)) && offlineStoreAddress != null ? offlineStoreAddress.trim() : "");
        post.setStatus("ACTIVE");
        BrandPromotionalPost saved = promoPostRepo.save(post);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyBrandPromoPostToUsers(brand, saved);
        }
        return Map.of("id", saved.getId(), "title", saved.getTitle(), "videoUrl", saved.getVideoUrl());
    }

    private String normalizeAvailabilityType(String raw) {
        if (raw == null || raw.isBlank()) return "NONE";
        String up = raw.trim().toUpperCase();
        return switch (up) {
            case "ONLINE", "OFFLINE", "BOTH" -> up;
            default -> "NONE";
        };
    }

    private String validatePurchaseUrl(String raw, String label) {
        if (raw == null || raw.isBlank()) return "";
        String trimmed = raw.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " must start with http:// or https://");
        }
        return trimmed;
    }

    @PostMapping("/api/v1/brand/promotional-posts/{id}/renew")
    public Map<String, Object> renewPromotionalPost(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandPromotionalPost post = promoPostRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotional post not found."));
        if (!post.getBrand().getId().equals(brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to renew another brand's offer.");
        }
        String startStr = body != null ? body.get("offerStartDate") : null;
        String endStr = body != null ? body.get("offerEndDate") : null;
        java.time.LocalDate parsedStart = (startStr != null && !startStr.isBlank()) ? java.time.LocalDate.parse(startStr.trim()) : java.time.LocalDate.now();
        if (endStr == null || endStr.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New To Date is required.");
        }
        java.time.LocalDate parsedEnd = java.time.LocalDate.parse(endStr.trim());
        if (parsedEnd.isBefore(java.time.LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New To Date cannot be in the past.");
        }
        if (parsedEnd.isBefore(parsedStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New To Date cannot be before New From Date.");
        }
        post.setOfferStartDate(parsedStart);
        post.setOfferEndDate(parsedEnd);
        post.setStatus("ACTIVE");
        promoPostRepo.save(post);
        return Map.of("id", post.getId(), "status", post.getStatus(), "offerStartDate", parsedStart.toString(), "offerEndDate", parsedEnd.toString());
    }

    @PostMapping(value = "/api/v1/brand/promotional-posts/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> updatePromotionalPost(
            @PathVariable("id") Long id,
            HttpServletRequest request,
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "offerCode", required = false) String offerCode,
            @RequestParam(value = "productCategory", required = false) String productCategory,
            @RequestParam(value = "offerStartDate", required = false) String offerStartDateStr,
            @RequestParam(value = "offerEndDate", required = false) String offerEndDateStr,
            @RequestParam(value = "targetLocations", required = false) String targetLocations,
            @RequestParam(value = "platforms", required = false) String platforms,
            @RequestParam(value = "availabilityType", required = false) String availabilityType,
            @RequestParam(value = "onlineProductUrl", required = false) String onlineProductUrl,
            @RequestParam(value = "offlineLocationUrl", required = false) String offlineLocationUrl,
            @RequestParam(value = "offlineStoreAddress", required = false) String offlineStoreAddress,
            @RequestParam(value = "videoUrl", required = false) String externalVideoUrl,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile,
            @RequestParam(value = "posterFile", required = false) MultipartFile posterFile) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandPromotionalPost post = promoPostRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotional post not found."));
        if (!post.getBrand().getId().equals(brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to edit another brand's offer.");
        }
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer title is required.");
        }
        java.time.LocalDate parsedStart = (offerStartDateStr != null && !offerStartDateStr.isBlank())
                ? java.time.LocalDate.parse(offerStartDateStr.trim()) : null;
        java.time.LocalDate parsedEnd = (offerEndDateStr != null && !offerEndDateStr.isBlank())
                ? java.time.LocalDate.parse(offerEndDateStr.trim()) : null;
        if (parsedStart != null && parsedEnd != null && parsedEnd.isBefore(parsedStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid To date cannot be before Valid From date.");
        }
        if (videoFile != null && !videoFile.isEmpty()) {
            post.setVideoUrl(fileStorage.store(videoFile, "brand-promos"));
        } else if (externalVideoUrl != null && !externalVideoUrl.isBlank()) {
            post.setVideoUrl(externalVideoUrl.trim());
        }
        if (posterFile != null && !posterFile.isEmpty()) {
            post.setThumbUrl(fileStorage.store(posterFile, "brand-promos"));
        }
        String normAvail = normalizeAvailabilityType(availabilityType);
        String cleanOnlineUrl = validatePurchaseUrl(onlineProductUrl, "Online product website URL");
        String cleanOfflineUrl = validatePurchaseUrl(offlineLocationUrl, "Offline store location URL");
        post.setTitle(title.trim());
        post.setDescription(description != null ? description.trim() : "");
        post.setOfferCode(offerCode != null ? offerCode.trim() : "");
        post.setProductCategory(productCategory != null && !productCategory.isBlank() ? productCategory.trim() : "General Products");
        post.setOfferStartDate(parsedStart);
        post.setOfferEndDate(parsedEnd);
        post.setTargetLocations(targetLocations != null && !targetLocations.isBlank() ? targetLocations.trim() : "Pan-India");
        post.setPlatforms(platforms != null && !platforms.isBlank() ? platforms.trim() : "Entertainment World");
        post.setAvailabilityType(normAvail);
        post.setOnlineProductUrl(("ONLINE".equals(normAvail) || "BOTH".equals(normAvail)) ? cleanOnlineUrl : "");
        post.setOfflineLocationUrl(("OFFLINE".equals(normAvail) || "BOTH".equals(normAvail)) ? cleanOfflineUrl : "");
        post.setOfflineStoreAddress(("OFFLINE".equals(normAvail) || "BOTH".equals(normAvail)) && offlineStoreAddress != null ? offlineStoreAddress.trim() : "");
        if (parsedEnd == null || !parsedEnd.isBefore(java.time.LocalDate.now())) {
            post.setStatus("ACTIVE");
        }
        promoPostRepo.save(post);
        return Map.of("id", post.getId(), "title", post.getTitle(), "status", post.getStatus());
    }

    @DeleteMapping("/api/v1/brand/promotional-posts/{id}")
    public Map<String, Object> deletePromotionalPost(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandPromotionalPost post = promoPostRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotional post not found."));
        if (!post.getBrand().getId().equals(brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to delete another brand's promotional post.");
        }
        promoPostRepo.delete(post);
        return Map.of("deleted", true);
    }

    @GetMapping("/api/v1/brand/promo-views")
    public Map<String, Object> getMyPromoViews(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        List<MediaPromoView> rows = mediaPromoViewRepo.findByTargetTypeAndOwnerId("BRAND_PROMO", brand.getId());
        Map<String, List<MediaPromoView>> byItem = rows.stream()
                .collect(java.util.stream.Collectors.groupingBy(MediaPromoView::getItemId));
        Map<String, Map<String, Object>> byCampaignId = new java.util.LinkedHashMap<>();
        byItem.forEach((itemId, list) -> {
            long uniqueViewers = list.stream().map(MediaPromoView::getViewerUserId).distinct().count();
            byCampaignId.put(itemId, Map.of(
                    "views", list.size(),
                    "uniqueViewers", uniqueViewers
            ));
        });
        return Map.of(
                "byCampaignId", byCampaignId,
                "totalViews", rows.size()
        );
    }

    // ==================== BRAND PROFILE & CAMPAIGNS ====================

    @GetMapping("/api/v1/brand/profile")
    public Map<String, Object> getProfile(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.getBrandProfile(brand);
    }

    @PutMapping("/api/v1/brand/profile")
    public Map<String, Object> updateProfile(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.updateBrandProfile(brand, body);
    }

    @GetMapping("/api/v1/brand/campaigns")
    public List<Map<String, Object>> listCampaigns(
            HttpServletRequest request,
            @RequestParam(value = "status", required = false) String status) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandCampaigns(brand, status);
    }

    @GetMapping("/api/v1/brand/campaigns/{id}")
    public Map<String, Object> getCampaign(HttpServletRequest request, @PathVariable("id") Long id) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.getBrandCampaign(brand, id);
    }

    @PostMapping("/api/v1/brand/campaigns")
    public Map<String, Object> createCampaign(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.createCampaign(brand, body);
    }

    @PutMapping("/api/v1/brand/campaigns/{id}")
    public Map<String, Object> updateCampaign(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.updateCampaign(brand, id, body);
    }

    @PatchMapping("/api/v1/brand/campaigns/{id}/status")
    public Map<String, Object> updateCampaignStatus(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.updateCampaignStatus(brand, id, String.valueOf(body.getOrDefault("status", "")));
    }

    // ==================== BRAND DISCOVERY ====================

    @GetMapping("/api/v1/brand/professionals/discover")
    public List<Map<String, Object>> discoverProfessionals(
            HttpServletRequest request,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "experience", required = false) String experience,
            @RequestParam(value = "verifiedOnly", required = false) Boolean verifiedOnly) {
        sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.discoverProfessionals(category, city, q, experience, verifiedOnly);
    }

    @GetMapping("/api/v1/brand/vendors/discover")
    public List<Map<String, Object>> discoverVendors(
            HttpServletRequest request,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "maxBudget", required = false) BigDecimal maxBudget,
            @RequestParam(value = "q", required = false) String q) {
        sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.discoverVendors(category, city, maxBudget, q);
    }

    // ==================== BRAND INVITATIONS, APPLICATIONS & PARTICIPANTS ====================

    @GetMapping("/api/v1/brand/invitations")
    public List<Map<String, Object>> listInvitations(
            HttpServletRequest request,
            @RequestParam(value = "campaignId", required = false) Long campaignId) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandInvitations(brand, campaignId);
    }

    @PostMapping("/api/v1/brand/campaigns/{id}/invitations")
    public Map<String, Object> sendInvitation(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.sendInvitation(brand, id, body);
    }

    @PostMapping("/api/v1/brand/invitations/{id}/cancel")
    public Map<String, Object> cancelInvitation(HttpServletRequest request, @PathVariable("id") Long id) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.cancelInvitation(brand, id);
    }

    @GetMapping("/api/v1/brand/applications")
    public List<Map<String, Object>> listApplications(
            HttpServletRequest request,
            @RequestParam(value = "campaignId", required = false) Long campaignId) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandApplications(brand, campaignId);
    }

    @PatchMapping("/api/v1/brand/applications/{id}/status")
    public Map<String, Object> updateApplicationStatus(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.updateApplicationStatus(brand, id, body);
    }

    @GetMapping("/api/v1/brand/participants")
    public List<Map<String, Object>> listParticipants(
            HttpServletRequest request,
            @RequestParam(value = "campaignId", required = false) Long campaignId) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listCampaignParticipants(brand, campaignId);
    }

    // ==================== BRAND DELIVERABLES ====================

    @GetMapping("/api/v1/brand/deliverables")
    public List<Map<String, Object>> listDeliverables(
            HttpServletRequest request,
            @RequestParam(value = "campaignId", required = false) Long campaignId) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandDeliverables(brand, campaignId);
    }

    @PostMapping("/api/v1/brand/campaigns/{id}/deliverables")
    public Map<String, Object> assignDeliverable(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.assignDeliverable(brand, id, body);
    }

    @PatchMapping("/api/v1/brand/deliverables/{id}/review")
    public Map<String, Object> reviewDeliverable(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.reviewDeliverable(brand, id, body);
    }

    @GetMapping("/api/v1/brand/deliverables/{id}/history")
    public List<Map<String, Object>> brandDeliverableHistory(HttpServletRequest request, @PathVariable("id") Long id) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listDeliverableHistory(brand, id);
    }

    // ==================== BRAND VENDOR ENQUIRIES, QUOTATIONS & BOOKINGS ====================

    @PostMapping("/api/v1/brand/vendors/{vendorId}/enquiries")
    public Map<String, Object> sendVendorEnquiry(
            HttpServletRequest request,
            @PathVariable("vendorId") Long vendorId,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.sendVendorEnquiry(brand, vendorId, body);
    }

    @GetMapping("/api/v1/brand/vendors/bookings")
    public List<Map<String, Object>> listVendorBookings(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandVendorBookings(brand);
    }

    @GetMapping("/api/v1/brand/vendors/quotations")
    public List<Map<String, Object>> listVendorQuotations(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandVendorQuotations(brand);
    }

    @PostMapping("/api/v1/brand/vendors/quotations/{id}/respond")
    public Map<String, Object> respondToVendorQuotation(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.respondToVendorQuotation(
                brand, id, String.valueOf(body.getOrDefault("action", "")), String.valueOf(body.getOrDefault("note", "")));
    }

    // ==================== BRAND CONTRACTS, PAYMENTS, REPORTS & NOTIFICATIONS ====================

    @GetMapping("/api/v1/brand/contracts")
    public List<Map<String, Object>> listContracts(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandContracts(brand);
    }

    @PostMapping("/api/v1/brand/campaigns/{id}/contracts")
    public Map<String, Object> createContract(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.createCampaignContract(brand, id, body);
    }

    @GetMapping("/api/v1/brand/payments")
    public List<Map<String, Object>> listPayments(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandPayments(brand);
    }

    @GetMapping("/api/v1/brand/payments/overview")
    public Map<String, Object> listPaymentsOverview(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandPaymentsOverview(brand);
    }

    @PostMapping("/api/v1/brand/payments")
    public Map<String, Object> createBrandPayment(
            HttpServletRequest request,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.createBrandPayment(brand, body);
    }

    @PostMapping("/api/v1/brand/campaigns/{id}/payments")
    public Map<String, Object> createPayment(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.createCampaignPayment(brand, id, body);
    }

    @PatchMapping("/api/v1/brand/payments/{id}/status")
    public Map<String, Object> updatePaymentStatus(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.updateCampaignPaymentStatus(brand, id, body);
    }

    @PutMapping("/api/v1/brand/payments/{id}")
    public Map<String, Object> updateBrandPayment(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.updateCampaignPaymentStatus(brand, id, body);
    }

    @DeleteMapping("/api/v1/brand/payments/{id}")
    public Map<String, Object> deleteBrandPayment(
            HttpServletRequest request,
            @PathVariable("id") Long id) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.deleteBrandPayment(brand, id);
    }

    @GetMapping("/api/v1/brand/reports/summary")
    public Map<String, Object> getReportsSummary(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.getBrandReportsSummary(brand);
    }

    @GetMapping("/api/v1/brand/notifications")
    public List<Map<String, Object>> listNotifications(HttpServletRequest request) {
        UserAccount brand = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandCampaignService.listBrandNotifications(brand);
    }

    // ==================== PROFESSIONAL / INFLUENCER CAMPAIGN PORTAL ====================

    @GetMapping("/api/professional/campaigns/summary")
    public Map<String, Object> getProfessionalSummary(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.getProfessionalCampaignSummary(prof);
    }

    @GetMapping("/api/professional/campaigns/discover")
    public List<Map<String, Object>> discoverPublishedCampaigns(
            HttpServletRequest request,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "q", required = false) String q) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.discoverPublishedCampaigns(prof, category, location, q);
    }

    @PostMapping("/api/professional/campaigns/{id}/apply")
    public Map<String, Object> applyToCampaign(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.applyToCampaign(prof, id, body);
    }

    @GetMapping("/api/professional/campaigns/applications")
    public List<Map<String, Object>> listProfessionalApplications(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.listProfessionalApplications(prof);
    }

    @PostMapping("/api/professional/campaigns/applications/{id}/withdraw")
    public Map<String, Object> withdrawApplication(HttpServletRequest request, @PathVariable("id") Long id) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.withdrawApplication(prof, id);
    }

    @GetMapping("/api/professional/campaigns/invitations")
    public List<Map<String, Object>> listProfessionalInvitations(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.listProfessionalInvitations(prof);
    }

    @PostMapping("/api/professional/campaigns/invitations/{id}/respond")
    public Map<String, Object> respondToInvitation(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.respondToInvitation(prof, id, body);
    }

    @GetMapping("/api/professional/campaigns/deliverables")
    public List<Map<String, Object>> listProfessionalDeliverables(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.listProfessionalDeliverables(prof);
    }

    @PostMapping("/api/professional/campaigns/deliverables/{id}/submit")
    public Map<String, Object> submitDeliverable(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.submitDeliverable(prof, id, body);
    }

    @GetMapping("/api/professional/campaigns/deliverables/{id}/history")
    public List<Map<String, Object>> professionalDeliverableHistory(HttpServletRequest request, @PathVariable("id") Long id) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.listDeliverableHistory(prof, id);
    }

    @GetMapping("/api/professional/campaigns/contracts")
    public List<Map<String, Object>> listProfessionalContracts(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.listProfessionalCampaignContracts(prof);
    }

    @GetMapping("/api/professional/campaigns/payments")
    public List<Map<String, Object>> listProfessionalPayments(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.listProfessionalCampaignPayments(prof);
    }

    @GetMapping("/api/professional/campaigns/notifications")
    public List<Map<String, Object>> listProfessionalNotifications(HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return brandCampaignService.listProfessionalCampaignNotifications(prof);
    }
}
