package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.WorkspaceRole;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromotionalVideo;
import com.talentplatform.brand.model.BrandPromotionalVideoReview;
import com.talentplatform.brand.repository.BrandFollowRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoReviewRepository;
import com.talentplatform.brand.service.BrandFollowerNotificationService;
import com.talentplatform.brand.service.SubscriptionGuardService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import com.talentplatform.brand.service.WorkspaceAuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
public class BrandPromotionalVideoController {

    private final BrandPromotionalVideoRepository videoRepository;
    private final BrandPromotionalVideoReviewRepository reviewRepository;
    private final BrandProfileRepository brandProfileRepository;
    private final BrandFollowRepository brandFollowRepository;
    private final BrandFollowerNotificationService followerNotificationService;
    private final SubscriptionGuardService guard;
    private final SessionAuthService sessionAuthService;
    private final WorkspaceAccessService accessService;
    private final WorkspaceAuditService auditService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public BrandPromotionalVideoController(BrandPromotionalVideoRepository videoRepository,
                                           BrandPromotionalVideoReviewRepository reviewRepository,
                                           BrandProfileRepository brandProfileRepository,
                                           BrandFollowRepository brandFollowRepository,
                                           BrandFollowerNotificationService followerNotificationService,
                                           SubscriptionGuardService guard,
                                           SessionAuthService sessionAuthService,
                                           WorkspaceAccessService accessService,
                                           WorkspaceAuditService auditService) {
        this.videoRepository = videoRepository;
        this.reviewRepository = reviewRepository;
        this.brandProfileRepository = brandProfileRepository;
        this.brandFollowRepository = brandFollowRepository;
        this.followerNotificationService = followerNotificationService;
        this.guard = guard;
        this.sessionAuthService = sessionAuthService;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @GetMapping("/api/public/brand-videos")
    public List<Map<String, Object>> listAllPublicVideos() {
        return enrichVideos(videoRepository.findAllByOrderByCreatedAtDescIdDesc());
    }

    @GetMapping("/api/v1/brand/{brandId}/videos")
    public List<Map<String, Object>> listBrandVideos(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        requireOwnedBrand(brandId, request);
        return enrichVideos(videoRepository.findByBrandIdOrderByCreatedAtDescIdDesc(brandId));
    }

    @GetMapping("/api/public/brand-videos/{videoId}/reviews")
    public Map<String, Object> listPublicVideoReviews(@PathVariable("videoId") Long videoId) {
        BrandPromotionalVideo video = videoRepository.findById(videoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Video not found."));
        return buildReviewSummary(video.getId(), reviewRepository.findByVideoIdOrderByCreatedAtDescIdDesc(videoId));
    }

    @PostMapping("/api/public/brand-videos/{videoId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> addPublicVideoReview(@PathVariable("videoId") Long videoId,
                                                    @RequestBody Map<String, Object> body,
                                                    HttpServletRequest request) {
        BrandPromotionalVideo video = videoRepository.findById(videoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Video not found."));
        UserAccount user = sessionAuthService.getCurrentUser(request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to rate and comment."));

        int rating = 5;
        if (body != null && body.get("rating") != null) {
            try {
                rating = Integer.parseInt(String.valueOf(body.get("rating")));
            } catch (NumberFormatException ignored) {
                rating = 5;
            }
        }
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }
        String comment = body != null && body.get("comment") != null ? String.valueOf(body.get("comment")).trim() : "";

        BrandPromotionalVideoReview rev = new BrandPromotionalVideoReview();
        rev.setVideoId(video.getId());
        rev.setReviewerUserId(user.getId());
        rev.setReviewerName(user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getEmail());
        rev.setRating(rating);
        rev.setComment(comment);
        rev.setCreatedAt(LocalDateTime.now());
        reviewRepository.save(rev);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyBrandOfVideoReview(video, user, rating, comment);
        }

        return buildReviewSummary(video.getId(), reviewRepository.findByVideoIdOrderByCreatedAtDescIdDesc(videoId));
    }

    @PostMapping("/api/public/brand-videos/{videoId}/download")
    public Map<String, Object> recordVideoDownload(@PathVariable("videoId") Long videoId) {
        BrandPromotionalVideo video = videoRepository.findById(videoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Video not found."));
        int next = (video.getDownloadCount() == null ? 0 : video.getDownloadCount()) + 1;
        video.setDownloadCount(next);
        videoRepository.save(video);
        return Map.of("videoId", video.getId(), "downloadCount", next);
    }

    private List<Map<String, Object>> enrichVideos(List<BrandPromotionalVideo> videos) {
        if (videos == null || videos.isEmpty()) return List.of();
        List<Long> ids = videos.stream().map(BrandPromotionalVideo::getId).toList();
        Map<Long, List<BrandPromotionalVideoReview>> byVideo = reviewRepository
                .findByVideoIdInOrderByCreatedAtDescIdDesc(ids)
                .stream()
                .collect(Collectors.groupingBy(BrandPromotionalVideoReview::getVideoId));

        Map<Long, BrandProfile> brandById = brandProfileRepository.findAll().stream()
                .filter(bp -> bp.getId() != null)
                .collect(Collectors.toMap(BrandProfile::getId, bp -> bp, (a, b) -> a));

        return videos.stream().map(v -> {
            List<BrandPromotionalVideoReview> revs = byVideo.getOrDefault(v.getId(), List.of());
            Map<String, Object> summary = buildReviewSummary(v.getId(), revs);
            BrandProfile bp = v.getBrandId() != null ? brandById.get(v.getBrandId()) : null;
            String brandCompanyName = bp != null && bp.getBrandName() != null && !bp.getBrandName().isBlank()
                    ? bp.getBrandName() : v.getBrandName();
            String brandEmail = bp != null && bp.getAccountEmail() != null ? bp.getAccountEmail() : "";
            long followerCount = !brandEmail.isBlank() ? brandFollowRepository.countByBrandEmailIgnoreCase(brandEmail) : 0L;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", v.getId());
            m.put("brandId", v.getBrandId());
            m.put("brandName", brandCompanyName);
            m.put("brand_company_name", brandCompanyName);
            m.put("brand_email", brandEmail);
            m.put("brandLogoUrl", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
            m.put("followerCount", followerCount);
            m.put("title", v.getTitle());
            m.put("description", v.getDescription());
            m.put("videoUrl", v.getVideoUrl());
            m.put("category", v.getCategory());
            m.put("availabilityType", v.getAvailabilityType() != null && !v.getAvailabilityType().isBlank() ? v.getAvailabilityType() : "NONE");
            m.put("onlineProductUrl", v.getOnlineProductUrl() != null ? v.getOnlineProductUrl() : "");
            m.put("offlineLocationUrl", v.getOfflineLocationUrl() != null ? v.getOfflineLocationUrl() : "");
            m.put("offlineStoreAddress", v.getOfflineStoreAddress() != null ? v.getOfflineStoreAddress() : "");
            m.put("createdAt", v.getCreatedAt());
            m.put("downloadCount", v.getDownloadCount() == null ? 0 : v.getDownloadCount());
            m.put("avgRating", summary.get("avgRating"));
            m.put("ratingCount", summary.get("ratingCount"));
            m.put("commentCount", summary.get("commentCount"));
            m.put("reviews", summary.get("reviews"));
            return m;
        }).toList();
    }

    private Map<String, Object> buildReviewSummary(Long videoId, List<BrandPromotionalVideoReview> revs) {
        int rCount = revs.size();
        double avg = rCount == 0 ? 0.0 : Math.round((revs.stream().mapToInt(r -> r.getRating() == null ? 0 : r.getRating()).sum() * 10.0) / rCount) / 10.0;
        long cCount = revs.stream().filter(r -> r.getComment() != null && !r.getComment().isBlank()).count();
        List<Map<String, Object>> reviewMaps = revs.stream().map(r -> {
            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("id", r.getId());
            rm.put("author", r.getReviewerName());
            rm.put("rating", r.getRating());
            rm.put("comment", r.getComment() == null ? "" : r.getComment());
            rm.put("createdAt", r.getCreatedAt() == null ? "" : r.getCreatedAt().toString());
            return rm;
        }).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("videoId", videoId);
        out.put("avgRating", avg);
        out.put("ratingCount", rCount);
        out.put("commentCount", cCount);
        out.put("reviews", reviewMaps);
        return out;
    }

    @PostMapping("/api/v1/brand/{brandId}/videos")
    @ResponseStatus(HttpStatus.CREATED)
    public BrandPromotionalVideo addVideoByUrl(@PathVariable("brandId") Long brandId,
                                               @RequestBody Map<String, String> body,
                                               HttpServletRequest request) {
        var membership = accessService.requireModulePermission(request, brandId, "CAMPAIGN_POST", "edit");
        guard.requirePromoVideoSlot(brandId);
        BrandProfile profile = membership.brand();
        String title = body == null ? "" : body.getOrDefault("title", "").trim();
        String videoUrl = body == null ? "" : body.getOrDefault("videoUrl", "").trim();
        String description = body == null ? "" : body.getOrDefault("description", "").trim();
        String category = body == null ? "Brand Promo" : body.getOrDefault("category", "Brand Promo").trim();
        String availabilityType = body == null ? "NONE" : body.getOrDefault("availabilityType", "NONE");
        String onlineProductUrl = body == null ? "" : body.getOrDefault("onlineProductUrl", "");
        String offlineLocationUrl = body == null ? "" : body.getOrDefault("offlineLocationUrl", "");
        String offlineStoreAddress = body == null ? "" : body.getOrDefault("offlineStoreAddress", "");

        if (title.isEmpty() || videoUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Video title and video URL are required.");
        }

        BrandPromotionalVideo video = new BrandPromotionalVideo();
        video.setBrandId(brandId);
        video.setBrandName(profile.getBrandName() != null && !profile.getBrandName().isBlank() ? profile.getBrandName() : "Brand Partner");
        video.setTitle(title);
        video.setDescription(description);
        video.setVideoUrl(videoUrl);
        video.setCategory(category.isEmpty() ? "Brand Promo" : category);
        applyAvailabilityFields(video, availabilityType, onlineProductUrl, offlineLocationUrl, offlineStoreAddress);
        video.setCreatedAt(LocalDateTime.now());
        BrandPromotionalVideo saved = videoRepository.save(video);
        if (profile.getAccountEmail() != null && !profile.getAccountEmail().isBlank()) {
            followerNotificationService.notifyFollowers(
                    saved.getBrandName(),
                    profile.getAccountEmail(),
                    saved.getBrandName() + " — New Promotional Video",
                    saved.getBrandName() + " uploaded a new Promotional Video: \"" + saved.getTitle() + "\".",
                    "BRAND_NEW_VIDEO"
            );
        }
        return saved;
    }

    private void applyAvailabilityFields(BrandPromotionalVideo video,
                                         String availabilityType,
                                         String onlineProductUrl,
                                         String offlineLocationUrl,
                                         String offlineStoreAddress) {
        String up = availabilityType == null ? "NONE" : availabilityType.trim().toUpperCase();
        String norm = ("ONLINE".equals(up) || "OFFLINE".equals(up) || "BOTH".equals(up)) ? up : "NONE";
        String cleanOnline = validateUrl(onlineProductUrl, "Online product website URL");
        String cleanOffline = validateUrl(offlineLocationUrl, "Offline store location URL");
        if (("ONLINE".equals(norm) || "BOTH".equals(norm)) && cleanOnline.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide the Online Product Website URL.");
        }
        if (("OFFLINE".equals(norm) || "BOTH".equals(norm)) && cleanOffline.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide the Offline Store Location URL.");
        }
        video.setAvailabilityType(norm);
        video.setOnlineProductUrl(("ONLINE".equals(norm) || "BOTH".equals(norm)) ? cleanOnline : "");
        video.setOfflineLocationUrl(("OFFLINE".equals(norm) || "BOTH".equals(norm)) ? cleanOffline : "");
        video.setOfflineStoreAddress(("OFFLINE".equals(norm) || "BOTH".equals(norm)) && offlineStoreAddress != null ? offlineStoreAddress.trim() : "");
    }

    private String validateUrl(String raw, String label) {
        if (raw == null || raw.isBlank()) return "";
        String trimmed = raw.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " must start with http:// or https://");
        }
        return trimmed;
    }

    @PostMapping("/api/v1/brand/{brandId}/videos/upload")
    @ResponseStatus(HttpStatus.CREATED)
    public BrandPromotionalVideo uploadVideoFile(@PathVariable("brandId") Long brandId,
                                                 @RequestParam("file") MultipartFile file,
                                                 @RequestParam("title") String title,
                                                 @RequestParam(value = "description", required = false, defaultValue = "") String description,
                                                 @RequestParam(value = "category", required = false, defaultValue = "Brand Promo") String category,
                                                 @RequestParam(value = "availabilityType", required = false, defaultValue = "NONE") String availabilityType,
                                                 @RequestParam(value = "onlineProductUrl", required = false, defaultValue = "") String onlineProductUrl,
                                                 @RequestParam(value = "offlineLocationUrl", required = false, defaultValue = "") String offlineLocationUrl,
                                                 @RequestParam(value = "offlineStoreAddress", required = false, defaultValue = "") String offlineStoreAddress,
                                                 HttpServletRequest request) {
        BrandProfile profile = accessService.requireModulePermission(request, brandId, "CAMPAIGN_POST", "edit").brand();
        guard.requirePromoVideoSlot(brandId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a video file to upload.");
        }
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Video title is required.");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "promo.mp4";
        String safeName = originalName.replaceAll("[^A-Za-z0-9._-]", "_");
        String storedName = UUID.randomUUID().toString().substring(0, 8) + "_" + safeName;

        try {
            Path dir = Paths.get(uploadDir, "brand-videos").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Path target = dir.resolve(storedName);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store promotional video file.");
        }

        BrandPromotionalVideo video = new BrandPromotionalVideo();
        video.setBrandId(brandId);
        video.setBrandName(profile.getBrandName() != null && !profile.getBrandName().isBlank() ? profile.getBrandName() : "Brand Partner");
        video.setTitle(cleanTitle);
        video.setDescription(description == null ? "" : description.trim());
        video.setVideoUrl("/uploads/brand-videos/" + storedName);
        video.setCategory(category == null || category.isBlank() ? "Brand Promo" : category.trim());
        applyAvailabilityFields(video, availabilityType, onlineProductUrl, offlineLocationUrl, offlineStoreAddress);
        video.setCreatedAt(LocalDateTime.now());
        BrandPromotionalVideo saved = videoRepository.save(video);
        if (profile.getAccountEmail() != null && !profile.getAccountEmail().isBlank()) {
            followerNotificationService.notifyFollowers(
                    saved.getBrandName(),
                    profile.getAccountEmail(),
                    saved.getBrandName() + " — New Promotional Video",
                    saved.getBrandName() + " uploaded a new Promotional Video: \"" + saved.getTitle() + "\".",
                    "BRAND_NEW_VIDEO"
            );
        }
        return saved;
    }

    @DeleteMapping("/api/v1/brand/{brandId}/videos/{videoId}")
    public Map<String, Boolean> deleteVideo(@PathVariable("brandId") Long brandId, @PathVariable("videoId") Long videoId, HttpServletRequest request) {
        accessService.requireModulePermission(request, brandId, "CAMPAIGN_POST", "edit");
        BrandPromotionalVideo video = videoRepository.findById(videoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Video not found."));
        if (!Objects.equals(video.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete another brand's video.");
        }
        videoRepository.delete(video);
        return Map.of("deleted", true);
    }

    private BrandProfile requireOwnedBrand(Long brandId, HttpServletRequest request) {
        return accessService.requireAccess(request, brandId).brand();
    }
}
