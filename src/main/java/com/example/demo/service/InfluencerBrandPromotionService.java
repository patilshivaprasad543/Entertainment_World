package com.example.demo.service;

import com.example.demo.model.BrandPromotionRequest;
import com.example.demo.model.InfluencerBrandPromotion;
import com.example.demo.model.InfluencerSocialHandle;
import com.example.demo.model.PlatformPaymentRecord;
import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.BrandPromotionRequestRepository;
import com.example.demo.repository.InfluencerBrandPromotionRepository;
import com.example.demo.repository.InfluencerSocialHandleRepository;
import com.example.demo.repository.PlatformPaymentRecordRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.talentplatform.brand.enums.HireRequestStatus;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.HireRequest;
import com.talentplatform.brand.model.PaymentInvoice;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.model.TalentReview;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.HireRequestRepository;
import com.talentplatform.brand.repository.PaymentInvoiceRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import com.talentplatform.brand.repository.TalentReviewRepository;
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
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class InfluencerBrandPromotionService {

    public static final Path PROMO_MEDIA_DIR = Paths.get("uploads", "influencer-promotions").toAbsolutePath().normalize();

    private static final Set<String> ALLOWED_MEDIA_EXT = Set.of("mp4", "mov", "jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_THUMB_EXT = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_STATUSES = Set.of(
            "DRAFT", "PENDING_APPROVAL", "CHANGES_REQUESTED", "APPROVED",
            "SCHEDULED", "PUBLISHED", "REJECTED", "COMPLETED"
    );
    private static final Set<String> ALLOWED_PLATFORMS = Set.of(
            "INSTAGRAM", "YOUTUBE", "FACEBOOK", "LINKEDIN", "OTHER"
    );
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final InfluencerBrandPromotionRepository promotionRepo;
    private final InfluencerSocialHandleRepository handleRepo;
    private final BrandPromotionRequestRepository brandPromoReqRepo;
    private final PlatformPaymentRecordRepository paymentRepo;
    private final HireRequestRepository hireRequestRepo;
    private final BrandProfessionalContractRepository contractRepo;
    private final CampaignRepository campaignRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentInvoiceRepository invoiceRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalPlanGuardService planGuardService;

    private final BrandProfileRepository brandRepo;
    private final TalentProfileRepository talentRepo;
    private final TalentReviewRepository talentReviewRepo;
    private final UserAccountRepository userRepo;
    private final VendorNotificationRepository notifRepo;
    private final ObjectMapper objectMapper;

    public InfluencerBrandPromotionService(
            InfluencerBrandPromotionRepository promotionRepo,
            InfluencerSocialHandleRepository handleRepo,
            BrandPromotionRequestRepository brandPromoReqRepo,
            PlatformPaymentRecordRepository paymentRepo,
            HireRequestRepository hireRequestRepo,
            BrandProfessionalContractRepository contractRepo,
            CampaignRepository campaignRepo,
            BrandProfileRepository brandRepo,
            TalentProfileRepository talentRepo,
            TalentReviewRepository talentReviewRepo,
            UserAccountRepository userRepo,
            VendorNotificationRepository notifRepo,
            ObjectMapper objectMapper
    ) {
        this.promotionRepo = promotionRepo;
        this.handleRepo = handleRepo;
        this.brandPromoReqRepo = brandPromoReqRepo;
        this.paymentRepo = paymentRepo;
        this.hireRequestRepo = hireRequestRepo;
        this.contractRepo = contractRepo;
        this.campaignRepo = campaignRepo;
        this.brandRepo = brandRepo;
        this.talentRepo = talentRepo;
        this.talentReviewRepo = talentReviewRepo;
        this.userRepo = userRepo;
        this.notifRepo = notifRepo;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getDashboardSummary(UserAccount user) {
        List<InfluencerBrandPromotion> all = promotionRepo.findByInfluencerIdOrderByUpdatedAtDesc(user.getId());
        long total = all.size();
        long drafts = all.stream().filter(p -> "DRAFT".equalsIgnoreCase(p.getStatus())).count();
        long scheduled = all.stream().filter(p -> "SCHEDULED".equalsIgnoreCase(p.getStatus())).count();
        long published = all.stream().filter(p -> "PUBLISHED".equalsIgnoreCase(p.getStatus())).count();
        long pending = all.stream().filter(p -> "PENDING_APPROVAL".equalsIgnoreCase(p.getStatus())
                || "CHANGES_REQUESTED".equalsIgnoreCase(p.getStatus())).count();
        long completed = all.stream().filter(p -> "COMPLETED".equalsIgnoreCase(p.getStatus())).count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalPromotions", total);
        out.put("draftPromotions", drafts);
        out.put("scheduledPosts", scheduled);
        out.put("publishedPromotions", published);
        out.put("pendingApprovals", pending);
        out.put("completedCampaigns", completed);
        if (planGuardService != null) {
            out.put("planUsage", planGuardService.getPlanStatus(user));
        }
        return out;
    }

    public List<Map<String, Object>> listLinkedCampaignOptions(UserAccount user) {
        List<Map<String, Object>> options = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();

        Long talentId = resolveTalentProfileId(user);
        Map<Long, String> brandNames = new HashMap<>();
        brandRepo.findAll().forEach(b -> brandNames.put(b.getId(), b.getBrandName()));

        // 1. Accepted / active Brand Promotion Requests
        List<BrandPromotionRequest> promoReqs = new ArrayList<>(brandPromoReqRepo.findByInfluencerIdOrderByIsBoostedDescIdDesc(user.getId()));
        if (talentId != null) {
            promoReqs.addAll(brandPromoReqRepo.findByTalentProfileIdOrderByIsBoostedDescIdDesc(talentId));
        }
        for (BrandPromotionRequest r : promoReqs) {
            String st = String.valueOf(r.getStatus()).toUpperCase(Locale.ROOT);
            if ("DECLINED".equals(st)) continue;
            String key = "PROMO_REQ:" + r.getId();
            if (!seenKeys.add(key)) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", key);
            m.put("linkedType", "PROMOTION_REQUEST");
            m.put("linkedCampaignId", r.getId());
            m.put("brandId", r.getBrandId());
            m.put("brandName", brandNames.getOrDefault(r.getBrandId(), "Brand Partner"));
            m.put("campaignName", r.getCampaignTitle());
            m.put("status", r.getStatus());
            options.add(m);
        }

        // 2. Accepted / Hired Brand Hire Requests
        if (talentId != null) {
            for (HireRequest hr : hireRequestRepo.findByTalentIdOrderBySentAtDesc(talentId)) {
                if (hr.getStatus() != HireRequestStatus.ACCEPTED
                        && hr.getStatus() != HireRequestStatus.HIRED_IN_ESCROW
                        && hr.getStatus() != HireRequestStatus.COMPLETED) {
                    continue;
                }
                Campaign camp = hr.getCampaignId() != null ? campaignRepo.findById(hr.getCampaignId()).orElse(null) : null;
                Long cid = camp != null ? camp.getId() : hr.getId();
                String key = "CAMPAIGN:" + cid;
                if (!seenKeys.add(key)) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("key", key);
                m.put("linkedType", "CAMPAIGN");
                m.put("linkedCampaignId", cid);
                m.put("brandId", hr.getBrandId());
                m.put("brandName", brandNames.getOrDefault(hr.getBrandId(), "Brand Partner"));
                m.put("campaignName", camp != null ? camp.getTitle() : "Brand Collaboration #" + hr.getId());
                m.put("status", hr.getStatus().name());
                options.add(m);
            }
        }

        // 3. Active / Signed Brand Contracts
        List<BrandProfessionalContract> contracts = new ArrayList<>();
        contracts.addAll(contractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(user.getId()));
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            contracts.addAll(contractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(user.getEmail().trim()));
        }
        for (BrandProfessionalContract c : contracts) {
            if ("CANCELLED".equalsIgnoreCase(c.getStatus()) || "REJECTED".equalsIgnoreCase(c.getStatus())) continue;
            String key = "CONTRACT:" + c.getId();
            if (!seenKeys.add(key)) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", key);
            m.put("linkedType", "CAMPAIGN");
            m.put("linkedCampaignId", c.getId());
            m.put("brandId", c.getBrandId());
            m.put("brandName", c.getBrandName() != null ? c.getBrandName() : brandNames.getOrDefault(c.getBrandId(), "Brand Partner"));
            m.put("campaignName", c.getTitle());
            m.put("status", c.getStatus());
            options.add(m);
        }

        return options;
    }

    public List<Map<String, Object>> listPromotions(UserAccount user, String statusFilter, String platformFilter) {
        String sf = statusFilter == null ? "" : statusFilter.trim().toUpperCase(Locale.ROOT);
        String pf = platformFilter == null ? "" : platformFilter.trim().toUpperCase(Locale.ROOT);

        return promotionRepo.findByInfluencerIdOrderByUpdatedAtDesc(user.getId()).stream()
                .filter(p -> sf.isEmpty() || "ALL".equals(sf) || sf.equalsIgnoreCase(p.getStatus()))
                .filter(p -> pf.isEmpty() || "ALL".equals(pf) || hasEnabledPlatform(p, pf))
                .map(this::toPromoDto)
                .toList();
    }

    public Map<String, Object> uploadMedia(MultipartFile file, String kind) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a file to upload.");
        }
        String original = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename().trim();
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        boolean isThumb = "thumbnail".equalsIgnoreCase(kind);
        Set<String> allowed = isThumb ? ALLOWED_THUMB_EXT : ALLOWED_MEDIA_EXT;
        if (!allowed.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    isThumb ? "Thumbnail must be JPG, PNG, or WEBP." : "Media must be MP4, MOV, JPG, PNG, or WEBP.");
        }
        try {
            Files.createDirectories(PROMO_MEDIA_DIR);
            String cleanBase = original.replaceAll("[^a-zA-Z0-9._-]", "_");
            String fileName = UUID.randomUUID().toString().substring(0, 8) + "_" + cleanBase;
            Path target = PROMO_MEDIA_DIR.resolve(fileName).normalize();
            if (!target.startsWith(PROMO_MEDIA_DIR)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path.");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            String mediaType = ("mp4".equals(ext) || "mov".equals(ext)) ? "VIDEO" : "IMAGE";
            return Map.of(
                    "url", "/uploads/influencer-promotions/" + fileName,
                    "fileName", fileName,
                    "mediaType", mediaType,
                    "size", file.getSize()
            );
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store uploaded file.");
        }
    }

    @Transactional
    public Map<String, Object> createPromotion(UserAccount user, Map<String, Object> body) {
        String title = str(body.get("title")).trim();
        if (title.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Promotion title is required.");
        }
        if (planGuardService != null) {
            planGuardService.requirePromotionSlot(user);
        }
        InfluencerBrandPromotion p = new InfluencerBrandPromotion();
        p.setInfluencerId(user.getId());
        applyPromotionFields(p, body);

        String requestedStatus = str(body.get("status")).trim().toUpperCase(Locale.ROOT);
        if ("PENDING_APPROVAL".equals(requestedStatus)) {
            p.setStatus("PENDING_APPROVAL");
            appendHistory(p, "PENDING_APPROVAL", user.getFullName(), "Created and submitted for brand approval.");
        } else if ("SCHEDULED".equals(requestedStatus) && p.getScheduledAt() != null) {
            p.setStatus("SCHEDULED");
            appendHistory(p, "SCHEDULED", user.getFullName(), "Created and scheduled for " + p.getScheduledAt() + ".");
        } else {
            p.setStatus("DRAFT");
            appendHistory(p, "DRAFT", user.getFullName(), "Saved promotion as draft.");
        }

        return toPromoDto(promotionRepo.save(p));
    }

    @Transactional
    public Map<String, Object> updatePromotion(UserAccount user, Long id, Map<String, Object> body) {
        InfluencerBrandPromotion p = requireOwnedPromotion(user, id);
        String prevMedia = p.getMediaUrl();
        String prevStatus = p.getStatus();

        if (body.containsKey("title")) {
            String title = str(body.get("title")).trim();
            if (title.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Promotion title is required.");
        }
        applyPromotionFields(p, body);

        String requestedStatus = str(body.get("status")).trim().toUpperCase(Locale.ROOT);
        if (!requestedStatus.isEmpty() && ALLOWED_STATUSES.contains(requestedStatus) && !requestedStatus.equals(prevStatus)) {
            p.setStatus(requestedStatus);
            appendHistory(p, requestedStatus, user.getFullName(),
                    "PENDING_APPROVAL".equals(requestedStatus) ? "Submitted for brand approval." : "Updated status to " + requestedStatus + ".");
        } else if (p.getMediaUrl() != null && !Objects.equals(prevMedia, p.getMediaUrl())) {
            appendHistory(p, p.getStatus(), user.getFullName(), "Uploaded revised media.");
        } else {
            appendHistory(p, p.getStatus(), user.getFullName(), "Updated promotion details.");
        }

        return toPromoDto(promotionRepo.save(p));
    }

    @Transactional
    public Map<String, Object> deletePromotion(UserAccount user, Long id) {
        InfluencerBrandPromotion p = requireOwnedPromotion(user, id);
        promotionRepo.delete(p);
        return Map.of("deleted", true, "id", id);
    }

    @Transactional
    public Map<String, Object> submitForApproval(UserAccount user, Long id, Map<String, Object> body) {
        InfluencerBrandPromotion p = requireOwnedPromotion(user, id);
        if (body != null && body.containsKey("mediaUrl") && !str(body.get("mediaUrl")).isBlank()) {
            p.setMediaUrl(str(body.get("mediaUrl")).trim());
            if (body.containsKey("mediaType")) p.setMediaType(str(body.get("mediaType")).trim().toUpperCase(Locale.ROOT));
        }
        String note = body != null ? str(body.get("note")).trim() : "";
        p.setStatus("PENDING_APPROVAL");
        appendHistory(p, "PENDING_APPROVAL", user.getFullName(),
                note.isEmpty() ? "Submitted draft for brand approval." : "Resubmitted for approval: " + note);
        return toPromoDto(promotionRepo.save(p));
    }

    @Transactional
    public Map<String, Object> schedulePromotion(UserAccount user, Long id, String scheduledAtRaw) {
        InfluencerBrandPromotion p = requireOwnedPromotion(user, id);
        LocalDateTime dt = parseDateTime(scheduledAtRaw);
        if (dt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid scheduled date and time is required.");
        }
        p.setScheduledAt(dt);
        if (!"PUBLISHED".equalsIgnoreCase(p.getStatus()) && !"COMPLETED".equalsIgnoreCase(p.getStatus())) {
            p.setStatus("SCHEDULED");
        }
        appendHistory(p, p.getStatus(), user.getFullName(), "Scheduled post for " + dt.format(DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm")) + ".");
        return toPromoDto(promotionRepo.save(p));
    }

    @Transactional
    public Map<String, Object> markPublished(UserAccount user, Long id, String livePostUrlRaw) {
        InfluencerBrandPromotion p = requireOwnedPromotion(user, id);
        String url = str(livePostUrlRaw).trim();
        if (url.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Live Post URL is required to mark as published.");
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }
        p.setLivePostUrl(url);
        p.setPublishedAt(LocalDateTime.now());
        p.setStatus("PUBLISHED");
        appendHistory(p, "PUBLISHED", user.getFullName(), "Marked as published with live URL: " + url);
        return toPromoDto(promotionRepo.save(p));
    }

    @Transactional
    public Map<String, Object> updateMetrics(UserAccount user, Long id, Map<String, Object> body) {
        InfluencerBrandPromotion p = requireOwnedPromotion(user, id);
        p.setViewsCount(Math.max(0L, parseLong(body.get("viewsCount"), p.getViewsCount())));
        p.setLikesCount(Math.max(0L, parseLong(body.get("likesCount"), p.getLikesCount())));
        p.setCommentsCount(Math.max(0L, parseLong(body.get("commentsCount"), p.getCommentsCount())));
        p.setSharesCount(Math.max(0L, parseLong(body.get("sharesCount"), p.getSharesCount())));
        p.setReachCount(Math.max(0L, parseLong(body.get("reachCount"), p.getReachCount())));
        p.setMetricsSource("SELF_REPORTED");
        p.setMetricsUpdatedAt(LocalDateTime.now());
        appendHistory(p, p.getStatus(), user.getFullName(), "Updated self-reported performance metrics.");
        return toPromoDto(promotionRepo.save(p));
    }

    // ==================== SOCIAL HANDLES ====================

    public List<Map<String, Object>> listHandles(UserAccount user) {
        return handleRepo.findByInfluencerIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toHandleDto)
                .toList();
    }

    @Transactional
    public Map<String, Object> saveHandle(UserAccount user, Long handleId, Map<String, Object> body) {
        String platform = str(body.get("platform")).trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_PLATFORMS.contains(platform)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid platform: " + platform);
        }
        String username = str(body.get("username")).trim();
        if (username.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username / handle is required.");
        }
        InfluencerSocialHandle h = handleId != null
                ? handleRepo.findByIdAndInfluencerId(handleId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Social handle not found."))
                : new InfluencerSocialHandle();
        h.setInfluencerId(user.getId());
        h.setPlatform(platform);
        h.setUsername(username);
        String profileUrl = str(body.get("profileUrl")).trim();
        if (!profileUrl.isEmpty() && !profileUrl.startsWith("http://") && !profileUrl.startsWith("https://")) {
            profileUrl = "https://" + profileUrl;
        }
        h.setProfileUrl(profileUrl.isEmpty() ? null : profileUrl);
        h.setFollowerCount(Math.max(0L, parseLong(body.get("followerCount"), 0L)));
        if (h.getVerificationStatus() == null || h.getVerificationStatus().isBlank()) {
            h.setVerificationStatus("PENDING_VERIFICATION");
        }
        h.setOauthProvider(platform);
        h.setOauthConnected(false);
        return toHandleDto(handleRepo.save(h));
    }

    @Transactional
    public Map<String, Object> deleteHandle(UserAccount user, Long handleId) {
        InfluencerSocialHandle h = handleRepo.findByIdAndInfluencerId(handleId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Social handle not found."));
        handleRepo.delete(h);
        return Map.of("deleted", true, "id", handleId);
    }

    public Map<String, Object> getOAuthHookStatus(String platformRaw) {
        String platform = str(platformRaw).trim().toUpperCase(Locale.ROOT);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("platform", platform);
        out.put("oauthConfigured", false);
        out.put("status", "HOOK_READY_NOT_CONFIGURED");
        out.put("message", "OAuth 2.0 hook is ready for " + platform
                + ". Configure client credentials on the server to enable automatic verification & API metric sync. Until then, handles are tracked with manual verification status.");
        return out;
    }

    // ==================== ANALYTICS ====================

    public Map<String, Object> getAnalytics(UserAccount user) {
        List<InfluencerBrandPromotion> all = promotionRepo.findByInfluencerIdOrderByUpdatedAtDesc(user.getId());
        List<InfluencerBrandPromotion> publishedList = all.stream()
                .filter(p -> "PUBLISHED".equalsIgnoreCase(p.getStatus()) || "COMPLETED".equalsIgnoreCase(p.getStatus()))
                .toList();

        long totalPublished = publishedList.size();
        long views = 0, likes = 0, comments = 0, shares = 0, reach = 0;

        Map<String, Map<String, Long>> monthlyMap = new TreeMap<>();
        Map<String, Map<String, Long>> platformMap = new LinkedHashMap<>();
        for (String pf : List.of("INSTAGRAM", "YOUTUBE", "FACEBOOK", "LINKEDIN", "OTHER")) {
            Map<String, Long> stats = new LinkedHashMap<>();
            stats.put("posts", 0L);
            stats.put("views", 0L);
            stats.put("engagement", 0L);
            platformMap.put(pf, stats);
        }

        for (InfluencerBrandPromotion p : publishedList) {
            views += p.getViewsCount();
            likes += p.getLikesCount();
            comments += p.getCommentsCount();
            shares += p.getSharesCount();
            reach += p.getReachCount();

            LocalDateTime dt = p.getPublishedAt() != null ? p.getPublishedAt() : p.getUpdatedAt();
            String monthKey = dt != null ? dt.format(DateTimeFormatter.ofPattern("yyyy-MM")) : "Unknown";
            Map<String, Long> mBucket = monthlyMap.computeIfAbsent(monthKey, k -> {
                Map<String, Long> b = new LinkedHashMap<>();
                b.put("views", 0L);
                b.put("engagement", 0L);
                b.put("posts", 0L);
                return b;
            });
            long eng = p.getLikesCount() + p.getCommentsCount() + p.getSharesCount();
            mBucket.put("views", mBucket.get("views") + p.getViewsCount());
            mBucket.put("engagement", mBucket.get("engagement") + eng);
            mBucket.put("posts", mBucket.get("posts") + 1L);

            for (String pf : extractEnabledPlatforms(p)) {
                Map<String, Long> pBucket = platformMap.get(pf);
                if (pBucket != null) {
                    pBucket.put("posts", pBucket.get("posts") + 1L);
                    pBucket.put("views", pBucket.get("views") + p.getViewsCount());
                    pBucket.put("engagement", pBucket.get("engagement") + eng);
                }
            }
        }

        long base = reach > 0 ? reach : views;
        double engagementRate = base > 0 ? Math.round(((double) (likes + comments + shares) / base) * 10000.0) / 100.0 : 0.0;

        List<Map<String, Object>> monthlyPerformance = new ArrayList<>();
        monthlyMap.forEach((month, stats) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("month", month);
            item.putAll(stats);
            monthlyPerformance.add(item);
        });

        List<Map<String, Object>> platformEngagement = new ArrayList<>();
        platformMap.forEach((pf, stats) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("platform", pf);
            item.putAll(stats);
            platformEngagement.add(item);
        });

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalPublishedPosts", totalPublished);
        out.put("views", views);
        out.put("likes", likes);
        out.put("comments", comments);
        out.put("shares", shares);
        out.put("reach", reach);
        out.put("engagementRate", engagementRate);
        out.put("metricsBadge", "SELF_REPORTED");
        out.put("monthlyPerformance", monthlyPerformance);
        out.put("platformEngagement", platformEngagement);
        return out;
    }

    // ==================== EARNINGS & PAYMENTS ====================

    public Map<String, Object> getEarnings(UserAccount user) {
        Map<Long, String> brandNames = new HashMap<>();
        brandRepo.findAll().forEach(b -> brandNames.put(b.getId(), b.getBrandName()));
        Long talentId = resolveTalentProfileId(user);

        BigDecimal totalEarnings = BigDecimal.ZERO;
        BigDecimal pendingEscrow = BigDecimal.ZERO;
        BigDecimal completedPayments = BigDecimal.ZERO;
        List<Map<String, Object>> transactions = new ArrayList<>();
        Set<String> seenRefs = new HashSet<>();

        // 1. PlatformPaymentRecord (brand-related payments received by influencer)
        for (PlatformPaymentRecord rec : paymentRepo.findByParticipantId(user.getId())) {
            if (rec.getReceiver() == null || !Objects.equals(rec.getReceiver().getId(), user.getId())) continue;
            String mod = String.valueOf(rec.getRelatedModule()).toUpperCase(Locale.ROOT);
            if (!mod.contains("BRAND")) continue;
            String ref = rec.getTransactionReference();
            if (!seenRefs.add(ref)) continue;

            BigDecimal paid = rec.getPaidAmount() != null ? rec.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal pend = rec.getPendingAmount() != null ? rec.getPendingAmount() : BigDecimal.ZERO;
            BigDecimal tot = rec.getTotalAmount() != null ? rec.getTotalAmount() : paid.add(pend);
            totalEarnings = totalEarnings.add(tot);
            completedPayments = completedPayments.add(paid);
            pendingEscrow = pendingEscrow.add(pend);

            Map<String, Object> tx = new LinkedHashMap<>();
            tx.put("reference", ref);
            tx.put("brandName", rec.getPayer().getOrganizationName() != null ? rec.getPayer().getOrganizationName() : rec.getPayer().getFullName());
            tx.put("campaignName", rec.getDescription() != null ? rec.getDescription() : "Brand Collaboration #" + rec.getRelatedRecordId());
            tx.put("amount", tot);
            tx.put("paidAmount", paid);
            tx.put("pendingAmount", pend);
            tx.put("status", rec.getPaymentStatus());
            tx.put("paymentMethod", rec.getPaymentMethod());
            tx.put("date", rec.getPaymentDate() != null ? rec.getPaymentDate().toString() : rec.getCreatedAt().toLocalDate().toString());
            transactions.add(tx);
        }

        // 2. BrandPromotionRequest (Razorpay escrow / payouts)
        List<BrandPromotionRequest> promoReqs = new ArrayList<>(brandPromoReqRepo.findByInfluencerIdOrderByIsBoostedDescIdDesc(user.getId()));
        if (talentId != null) {
            promoReqs.addAll(brandPromoReqRepo.findByTalentProfileIdOrderByIsBoostedDescIdDesc(talentId));
        }
        Set<Long> seenPromoIds = new HashSet<>();
        for (BrandPromotionRequest r : promoReqs) {
            if (!seenPromoIds.add(r.getId())) continue;
            if (r.getOfferAmount() == null || r.getOfferAmount().compareTo(BigDecimal.ZERO) <= 0) continue;
            String ref = r.getRazorpayPaymentId() != null ? r.getRazorpayPaymentId() : r.getRequestCode();
            if (!seenRefs.add("PROMO:" + r.getId())) continue;

            String pStatus = String.valueOf(r.getPaymentStatus()).toUpperCase(Locale.ROOT);
            totalEarnings = totalEarnings.add(r.getOfferAmount());
            if ("RELEASED".equals(pStatus) || "PAID".equals(pStatus)) {
                completedPayments = completedPayments.add(r.getOfferAmount());
            } else if ("ESCROW_FUNDED".equals(pStatus) || "UNPAID".equals(pStatus)) {
                pendingEscrow = pendingEscrow.add(r.getOfferAmount());
            }

            Map<String, Object> tx = new LinkedHashMap<>();
            tx.put("reference", ref);
            tx.put("brandName", brandNames.getOrDefault(r.getBrandId(), "Brand Partner"));
            tx.put("campaignName", r.getCampaignTitle());
            tx.put("amount", r.getOfferAmount());
            tx.put("paidAmount", "RELEASED".equals(pStatus) ? r.getOfferAmount() : BigDecimal.ZERO);
            tx.put("pendingAmount", "RELEASED".equals(pStatus) ? BigDecimal.ZERO : r.getOfferAmount());
            tx.put("status", pStatus);
            tx.put("paymentMethod", r.getRazorpayPaymentId() != null ? "RAZORPAY" : "ESCROW");
            tx.put("date", r.getUpdatedAt() != null ? r.getUpdatedAt().toLocalDate().toString() : "");
            transactions.add(tx);
        }

        // 3. BrandProfessionalContract (Razorpay escrow / payouts)
        List<BrandProfessionalContract> contracts = new ArrayList<>();
        contracts.addAll(contractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(user.getId()));
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            contracts.addAll(contractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(user.getEmail().trim()));
        }
        Set<Long> seenContractIds = new HashSet<>();
        for (BrandProfessionalContract c : contracts) {
            if (!seenContractIds.add(c.getId())) continue;
            if (c.getPaymentAmount() == null || c.getPaymentAmount().compareTo(BigDecimal.ZERO) <= 0) continue;
            if ("CANCELLED".equalsIgnoreCase(c.getStatus()) || "REJECTED".equalsIgnoreCase(c.getStatus())) continue;
            String pStatus = String.valueOf(c.getStatus() != null ? c.getStatus() : "PENDING").toUpperCase(Locale.ROOT);

            totalEarnings = totalEarnings.add(c.getPaymentAmount());
            if ("PAID".equals(pStatus) || "RELEASED".equals(pStatus) || "COMPLETED_PAID".equals(pStatus) || "COMPLETED".equals(pStatus)) {
                completedPayments = completedPayments.add(c.getPaymentAmount());
            } else {
                pendingEscrow = pendingEscrow.add(c.getPaymentAmount());
            }

            Map<String, Object> tx = new LinkedHashMap<>();
            tx.put("reference", c.getContractCode());
            tx.put("brandName", c.getBrandName() != null ? c.getBrandName() : brandNames.getOrDefault(c.getBrandId(), "Brand Partner"));
            tx.put("campaignName", c.getTitle());
            tx.put("amount", c.getPaymentAmount());
            tx.put("paidAmount", ("PAID".equals(pStatus) || "RELEASED".equals(pStatus) || "COMPLETED_PAID".equals(pStatus) || "COMPLETED".equals(pStatus)) ? c.getPaymentAmount() : BigDecimal.ZERO);
            tx.put("pendingAmount", ("PAID".equals(pStatus) || "RELEASED".equals(pStatus) || "COMPLETED_PAID".equals(pStatus) || "COMPLETED".equals(pStatus)) ? BigDecimal.ZERO : c.getPaymentAmount());
            tx.put("status", pStatus);
            tx.put("paymentMethod", "CONTRACT_ESCROW");
            tx.put("date", c.getUpdatedAt() != null ? c.getUpdatedAt().toLocalDate().toString() : "");
            transactions.add(tx);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalEarnings", totalEarnings);
        out.put("pendingEscrow", pendingEscrow);
        out.put("completedPayments", completedPayments);
        out.put("transactions", transactions);
        return out;
    }

    // ==================== BRAND-SIDE CONTENT REVIEWS & PAYOUTS ====================

    public Map<String, Object> getBrandContentSummary(Long brandId) {
        List<InfluencerBrandPromotion> list = findBrandLinkedPromotions(brandId);
        long pendingReview = list.stream().filter(p -> "PENDING_APPROVAL".equalsIgnoreCase(p.getStatus())).count();
        long changesRequested = list.stream().filter(p -> "CHANGES_REQUESTED".equalsIgnoreCase(p.getStatus())).count();
        long approvedScheduled = list.stream().filter(p -> "APPROVED".equalsIgnoreCase(p.getStatus())
                || "SCHEDULED".equalsIgnoreCase(p.getStatus())).count();
        long publishedReady = list.stream().filter(p -> "PUBLISHED".equalsIgnoreCase(p.getStatus())).count();
        long completed = list.stream().filter(p -> "COMPLETED".equalsIgnoreCase(p.getStatus())).count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pendingDraftReview", pendingReview);
        out.put("changesRequested", changesRequested);
        out.put("approvedAndScheduled", approvedScheduled);
        out.put("publishedReadyForPayout", publishedReady);
        out.put("completedCampaigns", completed);
        return out;
    }

    public List<Map<String, Object>> listBrandSubmittedPromotions(Long brandId, String statusFilter) {
        String sf = statusFilter == null ? "ALL" : statusFilter.trim().toUpperCase(Locale.ROOT);
        return findBrandLinkedPromotions(brandId).stream()
                .filter(p -> "ALL".equals(sf) || sf.isEmpty() || sf.equalsIgnoreCase(p.getStatus()))
                .map(this::toBrandContentDto)
                .toList();
    }

    @Transactional
    public Map<String, Object> approveByBrand(Long brandId, Long promoId, UserAccount brandUser) {
        InfluencerBrandPromotion p = requireBrandLinkedPromotion(brandId, promoId);
        BrandProfile brand = brandRepo.findById(brandId).orElse(null);
        String actor = brand != null && brand.getBrandName() != null ? brand.getBrandName() : brandUser.getFullName();
        p.setStatus("APPROVED");
        p.setBrandFeedback(null);
        appendHistory(p, "APPROVED", actor, "Brand approved content for scheduling and publishing.");
        InfluencerBrandPromotion saved = promotionRepo.save(p);
        notifyInfluencer(saved, "Promotion Approved",
                actor + " approved your promotional content \"" + saved.getTitle() + "\". You can now schedule or publish it.",
                "PROMO_APPROVED");
        return toBrandContentDto(saved);
    }

    @Transactional
    public Map<String, Object> requestChangesByBrand(Long brandId, Long promoId, UserAccount brandUser, String feedbackRaw) {
        InfluencerBrandPromotion p = requireBrandLinkedPromotion(brandId, promoId);
        String feedback = str(feedbackRaw).trim();
        if (feedback.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter revision feedback for the creator.");
        }
        BrandProfile brand = brandRepo.findById(brandId).orElse(null);
        String actor = brand != null && brand.getBrandName() != null ? brand.getBrandName() : brandUser.getFullName();
        p.setStatus("CHANGES_REQUESTED");
        p.setBrandFeedback(feedback);
        appendHistory(p, "CHANGES_REQUESTED", actor, "Requested changes: " + feedback);
        InfluencerBrandPromotion saved = promotionRepo.save(p);
        notifyInfluencer(saved, "Changes Requested on Promotion",
                actor + " requested revisions on \"" + saved.getTitle() + "\": " + feedback,
                "PROMO_CHANGES_REQUESTED");
        return toBrandContentDto(saved);
    }

    @Transactional
    public Map<String, Object> rejectByBrand(Long brandId, Long promoId, UserAccount brandUser, String reasonRaw) {
        InfluencerBrandPromotion p = requireBrandLinkedPromotion(brandId, promoId);
        String reason = str(reasonRaw).trim();
        if (reason.isEmpty()) reason = "Did not meet campaign guidelines.";
        BrandProfile brand = brandRepo.findById(brandId).orElse(null);
        String actor = brand != null && brand.getBrandName() != null ? brand.getBrandName() : brandUser.getFullName();
        p.setStatus("REJECTED");
        p.setBrandFeedback(reason);
        appendHistory(p, "REJECTED", actor, "Rejected: " + reason);
        InfluencerBrandPromotion saved = promotionRepo.save(p);
        notifyInfluencer(saved, "Promotion Submission Rejected",
                actor + " rejected \"" + saved.getTitle() + "\": " + reason,
                "PROMO_REJECTED");
        return toBrandContentDto(saved);
    }

    @Transactional
    public Map<String, Object> releasePayoutByBrand(Long brandId, Long promoId, UserAccount brandUser, Map<String, Object> body) {
        InfluencerBrandPromotion p = requireBrandLinkedPromotion(brandId, promoId);
        UserAccount influencer = userRepo.findById(p.getInfluencerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Influencer account not found."));
        BrandProfile brand = brandRepo.findById(brandId).orElse(null);
        String actor = brand != null && brand.getBrandName() != null ? brand.getBrandName() : brandUser.getFullName();

        BigDecimal amount = BigDecimal.ZERO;
        if (body.get("amount") != null && !String.valueOf(body.get("amount")).isBlank()) {
            try {
                amount = new BigDecimal(String.valueOf(body.get("amount")).trim());
            } catch (NumberFormatException ignored) {}
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0 && "PROMOTION_REQUEST".equalsIgnoreCase(p.getLinkedType()) && p.getLinkedCampaignId() != null) {
            BrandPromotionRequest req = brandPromoReqRepo.findById(p.getLinkedCampaignId()).orElse(null);
            if (req != null && req.getOfferAmount() != null) {
                amount = req.getOfferAmount();
            }
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payout amount must be greater than zero.");
        }

        String razorpayPaymentId = trimToNull(str(body.get("razorpayPaymentId")));
        String paymentMethod = razorpayPaymentId != null ? "RAZORPAY" : str(body.get("paymentMethod")).trim();
        if (paymentMethod.isEmpty()) paymentMethod = "ESCROW_RELEASE";

        PlatformPaymentRecord rec = new PlatformPaymentRecord();
        rec.setTransactionReference(razorpayPaymentId != null
                ? razorpayPaymentId
                : ("BP-PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT)));
        rec.setRelatedModule("BRAND_PROMOTION_CONTENT");
        rec.setRelatedRecordId(p.getId());
        rec.setPayer(brandUser);
        rec.setReceiver(influencer);
        rec.setTotalAmount(amount);
        rec.setAdvanceAmount(BigDecimal.ZERO);
        rec.setPaidAmount(amount);
        rec.setPendingAmount(BigDecimal.ZERO);
        rec.setPaymentMethod(paymentMethod);
        rec.setPaymentDate(LocalDate.now());
        rec.setPaymentStatus("PAID");
        rec.setDescription((p.getCampaignName() != null ? p.getCampaignName() : "Brand Promotion") + " — " + p.getTitle());
        rec.setCreatedAt(LocalDateTime.now());
        rec.setUpdatedAt(LocalDateTime.now());
        paymentRepo.save(rec);

        if (invoiceRepo != null) {
            String invNo = "INV-BP-" + LocalDate.now().getYear() + "-" + String.format("%03d", p.getId());
            boolean exists = invoiceRepo.findByBrandIdOrderByCreatedAtDesc(brandId).stream()
                    .anyMatch(inv -> invNo.equalsIgnoreCase(inv.getInvoiceNumber()));
            if (!exists) {
                BigDecimal gst = amount.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP);
                PaymentInvoice inv = new PaymentInvoice();
                inv.setBrandId(brandId);
                inv.setInvoiceNumber(invNo);
                inv.setSubtotal(amount);
                inv.setGstAmount(gst);
                inv.setTdsAmount(BigDecimal.ZERO);
                inv.setTotalAmount(amount.add(gst));
                inv.setStatus("PAID");
                inv.setCreatedAt(LocalDateTime.now());
                invoiceRepo.save(inv);
            }
        }

        if ("PROMOTION_REQUEST".equalsIgnoreCase(p.getLinkedType()) && p.getLinkedCampaignId() != null) {
            brandPromoReqRepo.findById(p.getLinkedCampaignId()).ifPresent(req -> {
                if (Objects.equals(req.getBrandId(), brandId)) {
                    req.setPaymentStatus("RELEASED");
                    req.setStatus("COMPLETED");
                    if (razorpayPaymentId != null) req.setRazorpayPaymentId(razorpayPaymentId);
                    req.setUpdatedAt(LocalDateTime.now());
                    brandPromoReqRepo.save(req);
                }
            });
        }

        p.setStatus("COMPLETED");
        appendHistory(p, "COMPLETED", actor, "Released payout of ₹" + amount.toPlainString() + " (" + rec.getTransactionReference() + ").");
        InfluencerBrandPromotion saved = promotionRepo.save(p);
        notifyInfluencer(saved, "Promotion Payout Released",
                actor + " released ₹" + amount.toPlainString() + " for \"" + saved.getTitle() + "\" (Ref: " + rec.getTransactionReference() + ").",
                "PROMO_PAYOUT_RELEASED");

        Map<String, Object> out = toBrandContentDto(saved);
        out.put("paymentReference", rec.getTransactionReference());
        out.put("paidAmount", amount);
        return out;
    }

    private List<InfluencerBrandPromotion> findBrandLinkedPromotions(Long brandId) {
        BrandProfile brand = brandRepo.findById(brandId).orElse(null);
        String brandName = brand != null && brand.getBrandName() != null ? brand.getBrandName().trim() : "";

        Set<Long> brandCampaignIds = new HashSet<>();
        campaignRepo.findByBrandId(brandId).forEach(c -> brandCampaignIds.add(c.getId()));
        Set<Long> brandPromoReqIds = new HashSet<>();
        brandPromoReqRepo.findByBrandIdOrderByIsBoostedDescIdDesc(brandId).forEach(r -> brandPromoReqIds.add(r.getId()));

        return promotionRepo.findAll().stream()
                .filter(p -> !"DRAFT".equalsIgnoreCase(p.getStatus()))
                .filter(p -> Objects.equals(p.getBrandId(), brandId)
                        || ("PROMOTION_REQUEST".equalsIgnoreCase(p.getLinkedType()) && p.getLinkedCampaignId() != null && brandPromoReqIds.contains(p.getLinkedCampaignId()))
                        || ("CAMPAIGN".equalsIgnoreCase(p.getLinkedType()) && p.getLinkedCampaignId() != null && brandCampaignIds.contains(p.getLinkedCampaignId()))
                        || (!brandName.isEmpty() && p.getBrandName() != null && p.getBrandName().trim().equalsIgnoreCase(brandName)))
                .sorted(Comparator.comparing(InfluencerBrandPromotion::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private InfluencerBrandPromotion requireBrandLinkedPromotion(Long brandId, Long promoId) {
        return findBrandLinkedPromotions(brandId).stream()
                .filter(p -> Objects.equals(p.getId(), promoId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotional content not found for this brand."));
    }

    private void notifyInfluencer(InfluencerBrandPromotion p, String title, String message, String type) {
        userRepo.findById(p.getInfluencerId()).ifPresent(u ->
                notifRepo.save(new VendorNotification(u, title, message, type, p.getId())));
    }

    private Map<String, Object> toBrandContentDto(InfluencerBrandPromotion p) {
        Map<String, Object> m = toPromoDto(p);
        UserAccount inf = userRepo.findById(p.getInfluencerId()).orElse(null);
        m.put("influencerName", inf != null ? inf.getFullName() : ("Creator #" + p.getInfluencerId()));

        List<InfluencerSocialHandle> handles = handleRepo.findByInfluencerIdOrderByCreatedAtDesc(p.getInfluencerId());
        String primaryHandle = handles.isEmpty() ? null : handles.get(0).getUsername();
        m.put("influencerHandle", primaryHandle);

        long base = p.getReachCount() > 0 ? p.getReachCount() : p.getViewsCount();
        long eng = p.getLikesCount() + p.getCommentsCount() + p.getSharesCount();
        double engRate = base > 0 ? Math.round(((double) eng / base) * 10000.0) / 100.0 : 0.0;
        m.put("engagementRate", engRate);

        BigDecimal suggestedAmount = BigDecimal.ZERO;
        if ("PROMOTION_REQUEST".equalsIgnoreCase(p.getLinkedType()) && p.getLinkedCampaignId() != null) {
            BrandPromotionRequest req = brandPromoReqRepo.findById(p.getLinkedCampaignId()).orElse(null);
            if (req != null && req.getOfferAmount() != null) {
                suggestedAmount = req.getOfferAmount();
            }
        }
        m.put("suggestedPayoutAmount", suggestedAmount);
        return m;
    }

    public List<Map<String, Object>> getPastCollaboratorsForBrand(Long brandId) {
        Map<Long, TalentProfile> talentById = new HashMap<>();
        Map<String, TalentProfile> talentByEmail = new HashMap<>();
        talentRepo.findAll().forEach(t -> {
            talentById.put(t.getId(), t);
            if (t.getAccountEmail() != null && !t.getAccountEmail().isBlank()) {
                talentByEmail.put(t.getAccountEmail().trim().toLowerCase(Locale.ROOT), t);
            }
        });

        Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();

        java.util.function.Function<String, Map<String, Object>> ensureBucket = (key) ->
                grouped.computeIfAbsent(key, k -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("key", k);
                    m.put("talentId", null);
                    m.put("influencerId", null);
                    m.put("name", "Creator");
                    m.put("category", "Creator");
                    m.put("city", "");
                    m.put("totalCollaborations", 0);
                    m.put("campaignCount", 0);
                    m.put("promotionCount", 0);
                    m.put("totalPaidAmount", BigDecimal.ZERO);
                    m.put("lastCollaborationDate", null);
                    m.put("ratings", new ArrayList<Integer>());
                    return m;
                });

        java.util.function.BiConsumer<Map<String, Object>, LocalDateTime> touchDate = (bucket, dt) -> {
            if (dt == null) return;
            LocalDateTime prev = (LocalDateTime) bucket.get("lastCollaborationDate");
            if (prev == null || dt.isAfter(prev)) {
                bucket.put("lastCollaborationDate", dt);
            }
        };

        // 1. Completed HireRequests (Campaigns)
        for (HireRequest hr : hireRequestRepo.findByBrandId(brandId)) {
            if (hr.getStatus() != HireRequestStatus.COMPLETED) continue;
            TalentProfile tp = hr.getTalentId() != null ? talentById.get(hr.getTalentId()) : null;
            String key = tp != null ? ("TALENT:" + tp.getId()) : ("TALENT:" + hr.getTalentId());
            Map<String, Object> b = ensureBucket.apply(key);
            if (tp != null) {
                b.put("talentId", tp.getId());
                b.put("name", tp.getFullName());
                b.put("category", tp.getCategory() != null ? tp.getCategory() : "Creator");
                b.put("city", tp.getCity() != null ? tp.getCity() : "");
            } else {
                b.put("talentId", hr.getTalentId());
                b.put("name", "Creator #" + hr.getTalentId());
            }
            b.put("campaignCount", ((Integer) b.get("campaignCount")) + 1);
            b.put("totalCollaborations", ((Integer) b.get("totalCollaborations")) + 1);
            if (hr.getNegotiatedPrice() != null && hr.getNegotiatedPrice().compareTo(BigDecimal.ZERO) > 0) {
                b.put("totalPaidAmount", ((BigDecimal) b.get("totalPaidAmount")).add(hr.getNegotiatedPrice()));
            }
            touchDate.accept(b, hr.getSentAt());
        }

        // 2. Completed or Paid BrandPromotionRequests
        for (BrandPromotionRequest r : brandPromoReqRepo.findByBrandIdOrderByIsBoostedDescIdDesc(brandId)) {
            String st = String.valueOf(r.getStatus()).toUpperCase(Locale.ROOT);
            String ps = String.valueOf(r.getPaymentStatus()).toUpperCase(Locale.ROOT);
            boolean isCompletedOrPaid = "COMPLETED".equals(st) || "RELEASED".equals(ps) || "PAID".equals(ps) || "BARTER_CONFIRMED".equals(ps);
            if (!isCompletedOrPaid) continue;

            UserAccount inf = r.getInfluencerId() != null ? userRepo.findById(r.getInfluencerId()).orElse(null) : null;
            TalentProfile tp = r.getTalentProfileId() != null ? talentById.get(r.getTalentProfileId()) : null;
            if (tp == null && inf != null && inf.getEmail() != null) {
                tp = talentByEmail.get(inf.getEmail().trim().toLowerCase(Locale.ROOT));
            }
            String key = tp != null ? ("TALENT:" + tp.getId()) : ("USER:" + r.getInfluencerId());
            Map<String, Object> b = ensureBucket.apply(key);
            b.put("influencerId", r.getInfluencerId());
            if (tp != null) {
                b.put("talentId", tp.getId());
                b.put("name", tp.getFullName());
                b.put("category", tp.getCategory() != null ? tp.getCategory() : "Influencer");
                b.put("city", tp.getCity() != null ? tp.getCity() : "");
                if (tp.getPhotoUrl() != null) b.put("photoUrl", tp.getPhotoUrl());
            } else if (inf != null) {
                b.put("name", inf.getFullName());
                b.put("category", inf.getProfessionalCategory() != null ? inf.getProfessionalCategory() : "Influencer");
                b.put("city", inf.getCity() != null ? inf.getCity() : "");
            }
            b.put("promotionCount", ((Integer) b.get("promotionCount")) + 1);
            b.put("totalCollaborations", ((Integer) b.get("totalCollaborations")) + 1);
            if (("RELEASED".equals(ps) || "PAID".equals(ps)) && r.getOfferAmount() != null) {
                b.put("totalPaidAmount", ((BigDecimal) b.get("totalPaidAmount")).add(r.getOfferAmount()));
            }
            touchDate.accept(b, r.getUpdatedAt() != null ? r.getUpdatedAt() : r.getCreatedAt());
        }

        // 3. Completed or Paid InfluencerBrandPromotions (from Content & Draft Reviews)
        for (InfluencerBrandPromotion p : findBrandLinkedPromotions(brandId)) {
            List<PlatformPaymentRecord> payRecs = paymentRepo.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("BRAND_PROMOTION_CONTENT", p.getId());
            BigDecimal paidForPromo = payRecs.stream()
                    .filter(rec -> "PAID".equalsIgnoreCase(rec.getPaymentStatus()))
                    .map(rec -> rec.getPaidAmount() != null ? rec.getPaidAmount() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            boolean isCompletedOrPaid = "COMPLETED".equalsIgnoreCase(p.getStatus()) || paidForPromo.compareTo(BigDecimal.ZERO) > 0;
            if (!isCompletedOrPaid) continue;

            UserAccount inf = p.getInfluencerId() != null ? userRepo.findById(p.getInfluencerId()).orElse(null) : null;
            TalentProfile tp = (inf != null && inf.getEmail() != null) ? talentByEmail.get(inf.getEmail().trim().toLowerCase(Locale.ROOT)) : null;
            String key = tp != null ? ("TALENT:" + tp.getId()) : ("USER:" + p.getInfluencerId());
            Map<String, Object> b = ensureBucket.apply(key);
            b.put("influencerId", p.getInfluencerId());
            if (tp != null) {
                b.put("talentId", tp.getId());
                b.put("name", tp.getFullName());
                b.put("category", tp.getCategory() != null ? tp.getCategory() : "Influencer");
                b.put("city", tp.getCity() != null ? tp.getCity() : "");
                if (tp.getPhotoUrl() != null) b.put("photoUrl", tp.getPhotoUrl());
            } else if (inf != null) {
                b.put("name", inf.getFullName());
                b.put("category", inf.getProfessionalCategory() != null ? inf.getProfessionalCategory() : "Influencer");
                b.put("city", inf.getCity() != null ? inf.getCity() : "");
            }
            b.put("promotionCount", ((Integer) b.get("promotionCount")) + 1);
            b.put("totalCollaborations", ((Integer) b.get("totalCollaborations")) + 1);
            b.put("totalPaidAmount", ((BigDecimal) b.get("totalPaidAmount")).add(paidForPromo));
            touchDate.accept(b, p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt());
        }

        // 4. Attach Creator Reviews (optional — do not hide unreviewed collaborators)
        for (TalentReview rev : talentReviewRepo.findByBrandId(brandId)) {
            String key = null;
            if (rev.getTalentId() != null) {
                key = "TALENT:" + rev.getTalentId();
            } else if (rev.getInfluencerId() != null) {
                UserAccount inf = userRepo.findById(rev.getInfluencerId()).orElse(null);
                TalentProfile tp = (inf != null && inf.getEmail() != null)
                        ? talentByEmail.get(inf.getEmail().trim().toLowerCase(Locale.ROOT))
                        : null;
                key = tp != null ? ("TALENT:" + tp.getId()) : ("USER:" + rev.getInfluencerId());
            }
            if (key == null) continue;

            TalentProfile tp = rev.getTalentId() != null ? talentById.get(rev.getTalentId()) : null;
            Map<String, Object> b = ensureBucket.apply(key);
            if (tp != null) {
                b.put("talentId", tp.getId());
                b.put("name", tp.getFullName());
                b.put("category", tp.getCategory() != null ? tp.getCategory() : "Creator");
                b.put("city", tp.getCity() != null ? tp.getCity() : "");
            } else if (rev.getInfluencerId() != null) {
                UserAccount inf = userRepo.findById(rev.getInfluencerId()).orElse(null);
                if (inf != null) {
                    b.put("influencerId", inf.getId());
                    b.put("name", inf.getFullName());
                }
            }
            @SuppressWarnings("unchecked")
            List<Integer> ratings = (List<Integer>) b.get("ratings");
            ratings.add(rev.getOverallRating());
            if (((Integer) b.get("totalCollaborations")) == 0) {
                b.put("totalCollaborations", 1);
            }
            touchDate.accept(b, rev.getCreatedAt());
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> b : grouped.values()) {
            @SuppressWarnings("unchecked")
            List<Integer> ratings = (List<Integer>) b.remove("ratings");
            boolean reviewed = !ratings.isEmpty();
            Double avg = reviewed
                    ? Math.round((ratings.stream().mapToInt(Integer::intValue).average().orElse(0.0)) * 10.0) / 10.0
                    : null;
            b.put("reviewed", reviewed);
            b.put("reviewCount", ratings.size());
            b.put("averageRating", avg);
            Long infId = (Long) b.get("influencerId");
            if (infId != null) {
                List<InfluencerSocialHandle> handles = handleRepo.findByInfluencerIdOrderByCreatedAtDesc(infId);
                if (!handles.isEmpty()) b.put("handle", handles.get(0).getUsername());
            }
            result.add(b);
        }
        result.sort((a, b) -> {
            LocalDateTime da = (LocalDateTime) a.get("lastCollaborationDate");
            LocalDateTime db = (LocalDateTime) b.get("lastCollaborationDate");
            if (da == null && db == null) return 0;
            if (da == null) return 1;
            if (db == null) return -1;
            return db.compareTo(da);
        });
        return result;
    }

    public List<Map<String, Object>> getEligibleCollaborationsToReview(Long brandId) {
        List<TalentReview> existingReviews = talentReviewRepo.findByBrandId(brandId);
        Map<Long, TalentReview> reviewByHire = new HashMap<>();
        Map<Long, TalentReview> reviewByPromo = new HashMap<>();
        for (TalentReview r : existingReviews) {
            if (r.getHireRequestId() != null) reviewByHire.put(r.getHireRequestId(), r);
            if (r.getBrandPromotionId() != null) reviewByPromo.put(r.getBrandPromotionId(), r);
        }

        Map<Long, TalentProfile> talentById = new HashMap<>();
        talentRepo.findAll().forEach(t -> talentById.put(t.getId(), t));

        List<Map<String, Object>> out = new ArrayList<>();

        // 1. Completed HireRequests (Campaigns)
        for (HireRequest hr : hireRequestRepo.findByBrandId(brandId)) {
            if (hr.getStatus() != HireRequestStatus.COMPLETED) continue;
            TalentProfile tp = hr.getTalentId() != null ? talentById.get(hr.getTalentId()) : null;
            Campaign camp = hr.getCampaignId() != null ? campaignRepo.findById(hr.getCampaignId()).orElse(null) : null;
            TalentReview rev = reviewByHire.get(hr.getId());

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("collaborationType", "CAMPAIGN");
            m.put("hireRequestId", hr.getId());
            m.put("campaignId", hr.getCampaignId());
            m.put("brandPromotionId", null);
            m.put("talentId", hr.getTalentId());
            m.put("influencerId", null);
            m.put("creatorName", tp != null ? tp.getFullName() : ("Creator #" + hr.getTalentId()));
            m.put("creatorPhotoUrl", tp != null ? tp.getPhotoUrl() : null);
            m.put("collaborationTitle", camp != null ? camp.getTitle() : ("Campaign Request #" + hr.getId()));
            m.put("reviewed", rev != null);
            m.put("reviewId", rev != null ? rev.getId() : null);
            m.put("existingRating", rev != null ? rev.getOverallRating() : null);
            m.put("existingComment", rev != null ? rev.getReviewComment() : null);
            m.put("completedDate", hr.getSentAt());
            m.put("sortAt", hr.getSentAt());
            out.add(m);
        }

        // 2. Completed / Paid InfluencerBrandPromotions
        for (InfluencerBrandPromotion p : findBrandLinkedPromotions(brandId)) {
            List<PlatformPaymentRecord> payRecs = paymentRepo.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("BRAND_PROMOTION_CONTENT", p.getId());
            boolean hasPaid = payRecs.stream().anyMatch(rec -> "PAID".equalsIgnoreCase(rec.getPaymentStatus()));
            if (!"COMPLETED".equalsIgnoreCase(p.getStatus()) && !hasPaid) continue;

            UserAccount inf = p.getInfluencerId() != null ? userRepo.findById(p.getInfluencerId()).orElse(null) : null;
            TalentProfile tp = (inf != null && inf.getEmail() != null)
                    ? talentRepo.findByAccountEmailIgnoreCase(inf.getEmail().trim()).orElse(null)
                    : null;
            TalentReview rev = reviewByPromo.get(p.getId());

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("collaborationType", "BRAND_PROMOTION");
            m.put("hireRequestId", null);
            m.put("campaignId", p.getLinkedCampaignId());
            m.put("brandPromotionId", p.getId());
            m.put("talentId", tp != null ? tp.getId() : null);
            m.put("influencerId", p.getInfluencerId());
            m.put("creatorName", tp != null ? tp.getFullName() : (inf != null ? inf.getFullName() : ("Creator #" + p.getInfluencerId())));
            m.put("creatorPhotoUrl", tp != null ? tp.getPhotoUrl() : null);
            m.put("collaborationTitle", p.getTitle());
            m.put("reviewed", rev != null);
            m.put("reviewId", rev != null ? rev.getId() : null);
            m.put("existingRating", rev != null ? rev.getOverallRating() : null);
            m.put("existingComment", rev != null ? rev.getReviewComment() : null);
            m.put("completedDate", p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt());
            m.put("sortAt", p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt());
            out.add(m);
        }

        // 3. Completed / Paid BrandPromotionRequests (not already covered by InfluencerBrandPromotion)
        for (BrandPromotionRequest r : brandPromoReqRepo.findByBrandIdOrderByIsBoostedDescIdDesc(brandId)) {
            String st = String.valueOf(r.getStatus()).toUpperCase(Locale.ROOT);
            String ps = String.valueOf(r.getPaymentStatus()).toUpperCase(Locale.ROOT);
            boolean isDone = "COMPLETED".equals(st) || "RELEASED".equals(ps) || "PAID".equals(ps) || "BARTER_CONFIRMED".equals(ps);
            if (!isDone) continue;
            if (out.stream().anyMatch(item -> "BRAND_PROMOTION".equals(item.get("collaborationType"))
                    && Objects.equals(item.get("campaignId"), r.getId()))) {
                continue;
            }

            UserAccount inf = r.getInfluencerId() != null ? userRepo.findById(r.getInfluencerId()).orElse(null) : null;
            TalentProfile tp = r.getTalentProfileId() != null ? talentById.get(r.getTalentProfileId()) : null;
            TalentReview rev = reviewByPromo.get(r.getId());

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("collaborationType", "BRAND_PROMOTION");
            m.put("hireRequestId", null);
            m.put("campaignId", null);
            m.put("brandPromotionId", r.getId());
            m.put("talentId", tp != null ? tp.getId() : r.getTalentProfileId());
            m.put("influencerId", r.getInfluencerId());
            m.put("creatorName", tp != null ? tp.getFullName() : (inf != null ? inf.getFullName() : ("Creator #" + r.getInfluencerId())));
            m.put("creatorPhotoUrl", tp != null ? tp.getPhotoUrl() : null);
            m.put("collaborationTitle", r.getCampaignTitle());
            m.put("reviewed", rev != null);
            m.put("reviewId", rev != null ? rev.getId() : null);
            m.put("existingRating", rev != null ? rev.getOverallRating() : null);
            m.put("existingComment", rev != null ? rev.getReviewComment() : null);
            m.put("completedDate", r.getUpdatedAt() != null ? r.getUpdatedAt() : r.getCreatedAt());
            m.put("sortAt", r.getUpdatedAt() != null ? r.getUpdatedAt() : r.getCreatedAt());
            out.add(m);
        }

        out.sort((a, b) -> {
            LocalDateTime da = (LocalDateTime) a.get("sortAt");
            LocalDateTime db = (LocalDateTime) b.get("sortAt");
            if (da == null && db == null) return 0;
            if (da == null) return 1;
            if (db == null) return -1;
            return db.compareTo(da);
        });
        return out;
    }

    public List<Map<String, Object>> getBrandPromotionInvoices(Long brandId) {
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> seenRefs = new HashSet<>();

        // 1. InfluencerBrandPromotion payouts
        for (InfluencerBrandPromotion p : findBrandLinkedPromotions(brandId)) {
            List<PlatformPaymentRecord> payRecs = paymentRepo.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("BRAND_PROMOTION_CONTENT", p.getId());
            for (PlatformPaymentRecord rec : payRecs) {
                if (!"PAID".equalsIgnoreCase(rec.getPaymentStatus())) continue;
                String invNo = "INV-BP-" + (rec.getPaymentDate() != null ? rec.getPaymentDate().getYear() : LocalDate.now().getYear())
                        + "-" + String.format("%03d", p.getId());
                if (!seenRefs.add(invNo)) continue;
                BigDecimal base = rec.getPaidAmount() != null ? rec.getPaidAmount() : BigDecimal.ZERO;
                BigDecimal gst = base.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP);
                UserAccount inf = userRepo.findById(p.getInfluencerId()).orElse(null);

                Map<String, Object> m = new LinkedHashMap<>();
                m.put("invoiceNumber", invNo);
                m.put("creatorName", inf != null ? inf.getFullName() : ("Creator #" + p.getInfluencerId()));
                m.put("promotionTitle", p.getTitle());
                m.put("paymentDate", rec.getPaymentDate() != null ? rec.getPaymentDate().toString() : rec.getCreatedAt().toLocalDate().toString());
                m.put("baseAmount", base);
                m.put("gstAmount", gst);
                m.put("totalPaid", base.add(gst));
                m.put("razorpayPaymentId", rec.getTransactionReference());
                m.put("status", "PAID");
                out.add(m);
            }
        }

        // 2. BrandPromotionRequest payouts
        for (BrandPromotionRequest r : brandPromoReqRepo.findByBrandIdOrderByIsBoostedDescIdDesc(brandId)) {
            String ps = String.valueOf(r.getPaymentStatus()).toUpperCase(Locale.ROOT);
            if (!"RELEASED".equals(ps) && !"PAID".equals(ps)) continue;
            if (r.getOfferAmount() == null || r.getOfferAmount().compareTo(BigDecimal.ZERO) <= 0) continue;
            String invNo = "INV-BPR-" + (r.getUpdatedAt() != null ? r.getUpdatedAt().getYear() : LocalDate.now().getYear())
                    + "-" + String.format("%03d", r.getId());
            if (!seenRefs.add(invNo)) continue;
            BigDecimal base = r.getOfferAmount();
            BigDecimal gst = base.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP);
            UserAccount inf = r.getInfluencerId() != null ? userRepo.findById(r.getInfluencerId()).orElse(null) : null;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("invoiceNumber", invNo);
            m.put("creatorName", inf != null ? inf.getFullName() : ("Creator #" + r.getInfluencerId()));
            m.put("promotionTitle", r.getCampaignTitle());
            m.put("paymentDate", r.getUpdatedAt() != null ? r.getUpdatedAt().toLocalDate().toString() : LocalDate.now().toString());
            m.put("baseAmount", base);
            m.put("gstAmount", gst);
            m.put("totalPaid", base.add(gst));
            m.put("razorpayPaymentId", r.getRazorpayPaymentId() != null ? r.getRazorpayPaymentId() : r.getRequestCode());
            m.put("status", "PAID");
            out.add(m);
        }

        return out;
    }

    public Map<String, Object> getBrandPromotionAnalytics(Long brandId) {
        List<InfluencerBrandPromotion> promos = findBrandLinkedPromotions(brandId);
        List<BrandPromotionRequest> promoReqs = brandPromoReqRepo.findByBrandIdOrderByIsBoostedDescIdDesc(brandId);

        BigDecimal totalSpend = BigDecimal.ZERO;
        long totalViews = 0, totalLikes = 0, totalComments = 0, totalShares = 0, totalReach = 0;
        Set<Long> creatorIds = new HashSet<>();
        List<Map<String, Object>> items = new ArrayList<>();

        for (InfluencerBrandPromotion p : promos) {
            creatorIds.add(p.getInfluencerId());
            List<PlatformPaymentRecord> payRecs = paymentRepo.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("BRAND_PROMOTION_CONTENT", p.getId());
            BigDecimal paid = payRecs.stream()
                    .filter(rec -> "PAID".equalsIgnoreCase(rec.getPaymentStatus()))
                    .map(rec -> rec.getPaidAmount() != null ? rec.getPaidAmount() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            totalSpend = totalSpend.add(paid);

            totalViews += p.getViewsCount();
            totalLikes += p.getLikesCount();
            totalComments += p.getCommentsCount();
            totalShares += p.getSharesCount();
            totalReach += p.getReachCount();

            UserAccount inf = userRepo.findById(p.getInfluencerId()).orElse(null);
            long base = p.getReachCount() > 0 ? p.getReachCount() : p.getViewsCount();
            long eng = p.getLikesCount() + p.getCommentsCount() + p.getSharesCount();
            double engRate = base > 0 ? Math.round(((double) eng / base) * 10000.0) / 100.0 : 0.0;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", p.getId());
            row.put("title", p.getTitle());
            row.put("creatorName", inf != null ? inf.getFullName() : ("Creator #" + p.getInfluencerId()));
            row.put("status", p.getStatus());
            row.put("spend", paid);
            row.put("views", p.getViewsCount());
            row.put("likes", p.getLikesCount());
            row.put("comments", p.getCommentsCount());
            row.put("shares", p.getSharesCount());
            row.put("reach", p.getReachCount() > 0 ? p.getReachCount() : p.getViewsCount());
            row.put("engagementRate", engRate);
            row.put("date", p.getPublishedAt() != null ? p.getPublishedAt().toString() : (p.getUpdatedAt() != null ? p.getUpdatedAt().toString() : ""));
            items.add(row);
        }

        for (BrandPromotionRequest r : promoReqs) {
            if (r.getInfluencerId() != null) creatorIds.add(r.getInfluencerId());
            String ps = String.valueOf(r.getPaymentStatus()).toUpperCase(Locale.ROOT);
            if (("RELEASED".equals(ps) || "PAID".equals(ps) || "ESCROW_FUNDED".equals(ps)) && r.getOfferAmount() != null) {
                totalSpend = totalSpend.add(r.getOfferAmount());
            }
            if (r.getPostReachViews() != null && r.getPostReachViews() > 0) {
                totalReach += r.getPostReachViews();
                totalViews += r.getPostReachViews();
            }
        }

        long engBase = totalReach > 0 ? totalReach : totalViews;
        long totalEng = totalLikes + totalComments + totalShares;
        double avgEngRate = engBase > 0 ? Math.round(((double) totalEng / engBase) * 10000.0) / 100.0 : 0.0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalSpend", totalSpend);
        out.put("totalPromotions", promos.size() + promoReqs.size());
        out.put("activeCreators", creatorIds.size());
        out.put("totalViews", totalViews);
        out.put("totalLikes", totalLikes);
        out.put("totalComments", totalComments);
        out.put("totalShares", totalShares);
        out.put("totalReach", totalReach);
        out.put("engagementRate", avgEngRate);
        out.put("items", items);
        return out;
    }

    // ==================== HELPERS ====================

    private InfluencerBrandPromotion requireOwnedPromotion(UserAccount user, Long id) {
        return promotionRepo.findByIdAndInfluencerId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotional post not found."));
    }

    private void applyPromotionFields(InfluencerBrandPromotion p, Map<String, Object> body) {
        if (body.containsKey("linkedType")) p.setLinkedType(str(body.get("linkedType")).trim().toUpperCase(Locale.ROOT));
        if (body.containsKey("linkedCampaignId")) p.setLinkedCampaignId(parseNullableLong(body.get("linkedCampaignId")));
        if (body.containsKey("brandId")) p.setBrandId(parseNullableLong(body.get("brandId")));
        if (body.containsKey("brandName")) p.setBrandName(trimToNull(str(body.get("brandName"))));
        if (body.containsKey("campaignName")) p.setCampaignName(trimToNull(str(body.get("campaignName"))));
        if (body.containsKey("title")) p.setTitle(str(body.get("title")).trim());
        if (body.containsKey("category")) p.setCategory(str(body.get("category")).trim());
        if (body.containsKey("description")) p.setDescription(trimToNull(str(body.get("description"))));
        if (body.containsKey("mediaUrl")) p.setMediaUrl(trimToNull(str(body.get("mediaUrl"))));
        if (body.containsKey("mediaType")) {
            String mt = str(body.get("mediaType")).trim().toUpperCase(Locale.ROOT);
            p.setMediaType("IMAGE".equals(mt) ? "IMAGE" : "VIDEO");
        }
        if (body.containsKey("thumbnailUrl")) p.setThumbnailUrl(trimToNull(str(body.get("thumbnailUrl"))));
        if (body.containsKey("caption")) p.setCaption(trimToNull(str(body.get("caption"))));
        if (body.containsKey("hashtags")) p.setHashtags(trimToNull(str(body.get("hashtags"))));
        if (body.containsKey("livePostUrl")) p.setLivePostUrl(trimToNull(str(body.get("livePostUrl"))));
        if (body.containsKey("scheduledAt")) p.setScheduledAt(parseDateTime(str(body.get("scheduledAt"))));
        if (body.containsKey("platforms")) {
            try {
                p.setPlatformsJson(objectMapper.writeValueAsString(body.get("platforms")));
            } catch (Exception ignored) {}
        }
    }

    private void appendHistory(InfluencerBrandPromotion p, String status, String actor, String note) {
        List<Map<String, Object>> history;
        try {
            history = (p.getHistoryJson() == null || p.getHistoryJson().isBlank())
                    ? new ArrayList<>()
                    : objectMapper.readValue(p.getHistoryJson(), LIST_MAP_TYPE);
        } catch (Exception e) {
            history = new ArrayList<>();
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", LocalDateTime.now().toString());
        entry.put("status", status);
        entry.put("actor", actor != null ? actor : "Influencer");
        entry.put("note", note);
        history.add(entry);
        try {
            p.setHistoryJson(objectMapper.writeValueAsString(history));
        } catch (Exception ignored) {}
    }

    private boolean hasEnabledPlatform(InfluencerBrandPromotion p, String platformUpper) {
        return extractEnabledPlatforms(p).contains(platformUpper);
    }

    private Set<String> extractEnabledPlatforms(InfluencerBrandPromotion p) {
        Set<String> set = new LinkedHashSet<>();
        if (p.getPlatformsJson() == null || p.getPlatformsJson().isBlank()) return set;
        try {
            Map<String, Object> map = objectMapper.readValue(p.getPlatformsJson(), MAP_TYPE);
            for (Map.Entry<String, Object> e : map.entrySet()) {
                if (e.getValue() instanceof Map<?, ?> sub && Boolean.TRUE.equals(sub.get("enabled"))) {
                    set.add(e.getKey().toUpperCase(Locale.ROOT));
                }
            }
        } catch (Exception ignored) {}
        return set;
    }

    private Long resolveTalentProfileId(UserAccount user) {
        if (user == null || user.getEmail() == null) return null;
        return talentRepo.findByAccountEmailIgnoreCase(user.getEmail().trim())
                .map(TalentProfile::getId)
                .orElse(null);
    }

    private Map<String, Object> toPromoDto(InfluencerBrandPromotion p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("influencerId", p.getInfluencerId());
        m.put("linkedType", p.getLinkedType());
        m.put("linkedCampaignId", p.getLinkedCampaignId());
        m.put("brandId", p.getBrandId());
        m.put("brandName", p.getBrandName());
        m.put("campaignName", p.getCampaignName());
        m.put("title", p.getTitle());
        m.put("category", p.getCategory());
        m.put("description", p.getDescription());
        m.put("mediaUrl", p.getMediaUrl());
        m.put("mediaType", p.getMediaType());
        m.put("thumbnailUrl", p.getThumbnailUrl());
        m.put("caption", p.getCaption());
        m.put("hashtags", p.getHashtags());
        try {
            m.put("platforms", p.getPlatformsJson() != null && !p.getPlatformsJson().isBlank()
                    ? objectMapper.readValue(p.getPlatformsJson(), MAP_TYPE)
                    : Map.of());
        } catch (Exception e) {
            m.put("platforms", Map.of());
        }
        m.put("enabledPlatforms", extractEnabledPlatforms(p));
        m.put("status", p.getStatus());
        m.put("scheduledAt", p.getScheduledAt());
        m.put("publishedAt", p.getPublishedAt());
        m.put("livePostUrl", p.getLivePostUrl());
        m.put("brandFeedback", p.getBrandFeedback());
        m.put("reviewFeedback", p.getBrandFeedback());
        m.put("latestComment", p.getBrandFeedback());
        try {
            m.put("history", p.getHistoryJson() != null && !p.getHistoryJson().isBlank()
                    ? objectMapper.readValue(p.getHistoryJson(), LIST_MAP_TYPE)
                    : List.of());
        } catch (Exception e) {
            m.put("history", List.of());
        }
        m.put("viewsCount", p.getViewsCount());
        m.put("likesCount", p.getLikesCount());
        m.put("commentsCount", p.getCommentsCount());
        m.put("sharesCount", p.getSharesCount());
        m.put("reachCount", p.getReachCount());
        m.put("metricsSource", p.getMetricsSource());
        m.put("metricsUpdatedAt", p.getMetricsUpdatedAt());
        m.put("createdAt", p.getCreatedAt());
        m.put("updatedAt", p.getUpdatedAt());
        return m;
    }

    private Map<String, Object> toHandleDto(InfluencerSocialHandle h) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", h.getId());
        m.put("platform", h.getPlatform());
        m.put("username", h.getUsername());
        m.put("profileUrl", h.getProfileUrl());
        m.put("followerCount", h.getFollowerCount());
        m.put("verificationStatus", h.getVerificationStatus());
        m.put("oauthProvider", h.getOauthProvider());
        m.put("oauthConnected", h.isOauthConnected());
        m.put("createdAt", h.getCreatedAt());
        m.put("updatedAt", h.getUpdatedAt());
        return m;
    }

    private static LocalDateTime parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String norm = raw.trim().replace(" ", "T");
        if (norm.length() == 16) norm += ":00";
        if (norm.length() == 10) norm += "T09:00:00";
        try {
            return LocalDateTime.parse(norm);
        } catch (Exception e) {
            return null;
        }
    }

    private static Long parseNullableLong(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try { return Long.valueOf(s); } catch (NumberFormatException e) { return null; }
    }

    private static long parseLong(Object o, long fallback) {
        if (o == null || String.valueOf(o).isBlank()) return fallback;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (NumberFormatException e) { return fallback; }
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
    private static String trimToNull(String s) { return (s == null || s.trim().isEmpty()) ? null : s.trim(); }
}
