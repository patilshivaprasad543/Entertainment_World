package com.talentplatform.brand.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromoPost;
import com.talentplatform.brand.model.BrandPromoPostRequest;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.CreatorBrandCampaign;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromoPostRepository;
import com.talentplatform.brand.repository.BrandPromoPostRequestRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.CreatorBrandCampaignRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
public class BrandPromoPostRequestController {

    private static final String SRC_PROMOTIONAL = "PROMOTIONAL_POST";
    private static final String SRC_PROMO = "PROMO_POST";
    private static final String SRC_CAMPAIGN = "CAMPAIGN";
    private static final String SRC_CREATOR_CAMPAIGN = "CREATOR_CAMPAIGN";
    private static final String SRC_BRAND_CAMPAIGN = "BRAND_CAMPAIGN";
    private static final String SRC_ONSITE_PROJECT = "ONSITE_PROJECT";

    private static final Set<String> PUBLISHED_CAMPAIGN_STATUSES = Set.of(
            "ACTIVE", "LIVE", "PUBLISHED", "OPEN", "ACCEPTING_APPLICATIONS", "OPEN_FOR_INVITES"
    );

    private final BrandPromotionalPostRepository promotionalPostRepo;
    private final BrandPromoPostRepository promoPostRepo;
    private final CampaignRepository campaignRepo;
    private final CreatorBrandCampaignRepository creatorCampaignRepo;
    private final BrandPromoPostRequestRepository requestRepo;
    private final BrandPromotionRequestRepository brandPromotionRequestRepo;
    private final BrandProfileRepository brandProfileRepo;
    private final UserAccountRepository userAccountRepo;
    private final TalentProfileRepository talentProfileRepo;
    private final VendorNotificationRepository notificationRepo;
    private final SessionAuthService sessionAuthService;
    private final WorkspaceAccessService accessService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.BrandProfessionalContractService brandContractService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.CampaignPromotionSyncService campaignPromotionSyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BrandCampaignRepository brandCampaignRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.BrandCampaignPitchRepository brandCampaignPitchRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.onsite.repository.OnsiteProjectRepository onsiteProjectRepo;

    public BrandPromoPostRequestController(
            BrandPromotionalPostRepository promotionalPostRepo,
            BrandPromoPostRepository promoPostRepo,
            CampaignRepository campaignRepo,
            CreatorBrandCampaignRepository creatorCampaignRepo,
            BrandPromoPostRequestRepository requestRepo,
            BrandPromotionRequestRepository brandPromotionRequestRepo,
            BrandProfileRepository brandProfileRepo,
            UserAccountRepository userAccountRepo,
            TalentProfileRepository talentProfileRepo,
            VendorNotificationRepository notificationRepo,
            SessionAuthService sessionAuthService,
            WorkspaceAccessService accessService
    ) {
        this.promotionalPostRepo = promotionalPostRepo;
        this.promoPostRepo = promoPostRepo;
        this.campaignRepo = campaignRepo;
        this.creatorCampaignRepo = creatorCampaignRepo;
        this.requestRepo = requestRepo;
        this.brandPromotionRequestRepo = brandPromotionRequestRepo;
        this.brandProfileRepo = brandProfileRepo;
        this.userAccountRepo = userAccountRepo;
        this.talentProfileRepo = talentProfileRepo;
        this.notificationRepo = notificationRepo;
        this.sessionAuthService = sessionAuthService;
        this.accessService = accessService;
    }

    // ==================== PROFESSIONAL DASHBOARD ====================

    @GetMapping("/api/professional/brand-promo-posts")
    @Transactional
    public List<Map<String, Object>> listAllBrandPromoPosts(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "category", required = false) String category,
            HttpServletRequest httpRequest
    ) {
        UserAccount pro = sessionAuthService.requireUser(httpRequest, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.reconcileAllForProfessional(pro);
        }
        String qLower = str(q).toLowerCase(Locale.ROOT);
        String catLower = str(category).toLowerCase(Locale.ROOT);

        Map<String, BrandPromoPostRequest> myReqMap = new HashMap<>();
        for (BrandPromoPostRequest r : requestRepo.findByProfessionalUserIdOrderByCreatedAtDesc(pro.getId())) {
            String key = r.getPostSource() + ":" + r.getPromoPostId();
            myReqMap.putIfAbsent(key, r);
        }

        List<Map<String, Object>> out = new ArrayList<>();

        // 1. BrandPromotionalPost (Brands Dashboard → Offers & Deals / Promotional Posts)
        for (BrandPromotionalPost p : promotionalPostRepo.findByStatusOrderByCreatedAtDescIdDesc("ACTIVE")) {
            UserAccount brandUser = p.getBrand();
            if (brandUser != null && isDemoOrTestBrandEmail(brandUser.getEmail())) continue;
            BrandProfile bp = (brandUser != null && brandUser.getEmail() != null)
                    ? brandProfileRepo.findByAccountEmailIgnoreCase(brandUser.getEmail()).orElse(null)
                    : null;
            if (bp != null && isDemoOrTestBrandEmail(bp.getAccountEmail())) continue;
            String brandName = firstNonBlank(
                    bp != null ? bp.getBrandName() : null,
                    brandUser != null ? brandUser.getOrganizationName() : null,
                    brandUser != null ? brandUser.getFullName() : null,
                    "Brand Partner"
            );
            String cat = firstNonBlank(p.getProductCategory(), "Brand Promotion");
            if (!matchesFilter(qLower, catLower, p.getTitle(), p.getDescription(), brandName, cat, p.getTargetLocations())) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("postSource", SRC_PROMOTIONAL);
            m.put("postId", p.getId());
            m.put("brandId", bp != null ? bp.getId() : null);
            m.put("brandName", brandName);
            m.put("brandLogoUrl", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
            m.put("title", p.getTitle());
            m.put("description", p.getDescription() != null ? p.getDescription() : "");
            m.put("category", cat);
            m.put("imageUrl", p.getThumbUrl() != null ? p.getThumbUrl() : "");
            m.put("videoUrl", p.getVideoUrl() != null ? p.getVideoUrl() : "");
            m.put("offerCode", p.getOfferCode() != null ? p.getOfferCode() : "");
            m.put("location", firstNonBlank(p.getTargetLocations(), p.getOfflineStoreAddress(), "Pan India / Remote"));
            m.put("platforms", p.getPlatforms() != null ? p.getPlatforms() : "");
            m.put("availabilityType", p.getAvailabilityType() != null ? p.getAvailabilityType() : "NONE");
            m.put("websiteUrl", firstNonBlank(p.getOnlineProductUrl(), p.getOfflineLocationUrl()));
            m.put("startDate", p.getOfferStartDate() != null ? p.getOfferStartDate().toString() : "");
            m.put("endDate", p.getOfferEndDate() != null ? p.getOfferEndDate().toString() : "");
            m.put("status", p.getStatus());
            m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
            m.put("myRequest", toRequestSummary(myReqMap.get(SRC_PROMOTIONAL + ":" + p.getId())));
            out.add(m);
        }

        // 2. BrandPromoPost (/api/v1/brand/promo-posts)
        for (BrandPromoPost p : promoPostRepo.findByStatusOrderByCreatedAtDesc("PUBLISHED")) {
            String brandName = firstNonBlank(p.getBrandName(), "Brand Partner");
            String cat = firstNonBlank(p.getCategory(), "Products");
            if (!matchesFilter(qLower, catLower, p.getTitle(), p.getDescription(), brandName, cat, p.getLocation())) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("postSource", SRC_PROMO);
            m.put("postId", p.getId());
            m.put("brandId", p.getBrandId());
            m.put("brandName", brandName);
            m.put("brandLogoUrl", p.getBrandLogoUrl() != null ? p.getBrandLogoUrl() : "");
            m.put("title", p.getTitle());
            m.put("description", p.getDescription() != null ? p.getDescription() : "");
            m.put("category", cat);
            m.put("imageUrl", p.getImageUrl() != null ? p.getImageUrl() : "");
            m.put("videoUrl", p.getVideoUrl() != null ? p.getVideoUrl() : "");
            m.put("offerCode", "");
            m.put("location", firstNonBlank(p.getLocation(), "Pan India / Remote"));
            m.put("platforms", "");
            m.put("availabilityType", "ONLINE");
            m.put("websiteUrl", p.getWebsiteUrl() != null ? p.getWebsiteUrl() : "");
            m.put("startDate", p.getPublishAt() != null ? p.getPublishAt().toLocalDate().toString() : "");
            m.put("endDate", "");
            m.put("status", "ACTIVE");
            m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
            m.put("myRequest", toRequestSummary(myReqMap.get(SRC_PROMO + ":" + p.getId())));
            out.add(m);
        }

        // 3. Campaign posts (Brands Dashboard → Campaigns)
        String proGender = resolveProGender(pro);
        Map<Long, BrandProfile> brandsById = new HashMap<>();
        brandProfileRepo.findAll().forEach(bp -> brandsById.put(bp.getId(), bp));

        for (Campaign c : campaignRepo.findAll()) {
            String st = str(c.getStatus()).toUpperCase(Locale.ROOT);
            if (!PUBLISHED_CAMPAIGN_STATUSES.contains(st)) continue;
            if (isDummyTitle(c.getTitle())) continue;
            BrandProfile bp = c.getBrandId() != null ? brandsById.get(c.getBrandId()) : null;
            if (bp != null && isDemoOrTestBrandEmail(bp.getAccountEmail())) continue;
            String targetGender = Campaign.inferEffectiveTargetGender(c);
            boolean alreadyApplied = myReqMap.containsKey(SRC_CAMPAIGN + ":" + c.getId());
            if (!alreadyApplied && !Campaign.matchesProfessionalGender(targetGender, proGender)) continue;
            String brandName = firstNonBlank(bp != null ? bp.getBrandName() : null, "Brand Partner");
            String cat = firstNonBlank(c.getProfessionalTypes(), c.getShootType(), "Campaign Post");
            String loc = firstNonBlank(c.getShootCity(), c.getLocation(), "Pan India / Remote");
            if (!matchesFilter(qLower, catLower, c.getTitle(), c.getBrief(), brandName, cat, loc)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("postSource", SRC_CAMPAIGN);
            m.put("postTypeLabel", "Campaign Post");
            m.put("postId", c.getId());
            m.put("brandId", c.getBrandId());
            m.put("brandName", brandName);
            m.put("brandLogoUrl", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
            m.put("title", firstNonBlank(c.getTitle(), "Brand Campaign"));
            m.put("description", c.getBrief() != null ? c.getBrief() : "");
            m.put("category", cat);
            m.put("imageUrl", c.getBackgroundImageUrl() != null ? c.getBackgroundImageUrl() : "");
            m.put("videoUrl", "");
            m.put("offerCode", "");
            m.put("budgetAmount", c.getBudgetPerTalent() != null ? c.getBudgetPerTalent() : BigDecimal.ZERO);
            m.put("deliverables", c.getDeliverables() != null ? c.getDeliverables() : "");
            m.put("location", loc);
            m.put("platforms", c.getExecutionMode() != null ? c.getExecutionMode() : "");
            m.put("availabilityType", "CAMPAIGN");
            m.put("websiteUrl", "");
            m.put("startDate", c.getStartDate() != null ? c.getStartDate() : "");
            m.put("endDate", c.getEndDate() != null ? c.getEndDate() : "");
            m.put("status", "ACTIVE");
            m.put("targetGender", targetGender);
            m.put("backgroundType", c.getBackgroundType() != null ? c.getBackgroundType() : "gradient");
            m.put("backgroundValue", c.getBackgroundValue() != null ? c.getBackgroundValue() : "");
            m.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : "");
            m.put("myRequest", toRequestSummary(myReqMap.get(SRC_CAMPAIGN + ":" + c.getId())));
            out.add(m);
        }

        // 3b. BrandCampaign posts (/api/v1/brand/campaigns)
        if (brandCampaignRepo != null) {
            for (BrandCampaign bc : brandCampaignRepo.findAll()) {
                String st = str(bc.getStatus()).toUpperCase(Locale.ROOT);
                if (!PUBLISHED_CAMPAIGN_STATUSES.contains(st)) continue;
                if (isDummyTitle(bc.getTitle())) continue;
                UserAccount brandUser = bc.getBrand();
                if (brandUser != null && isDemoOrTestBrandEmail(brandUser.getEmail())) continue;
                BrandProfile bp = (brandUser != null && brandUser.getEmail() != null)
                        ? brandProfileRepo.findByAccountEmailIgnoreCase(brandUser.getEmail()).orElse(null)
                        : null;
                String brandName = firstNonBlank(
                        bp != null ? bp.getBrandName() : null,
                        brandUser != null ? brandUser.getOrganizationName() : null,
                        brandUser != null ? brandUser.getFullName() : null,
                        "Brand Partner"
                );
                String cat = firstNonBlank(bc.getTargetCategories(), bc.getCampaignType(), "Campaign Post");
                String loc = firstNonBlank(bc.getTargetLocations(), "Pan India / Remote");
                if (!matchesFilter(qLower, catLower, bc.getTitle(), bc.getDescription(), brandName, cat, loc)) {
                    continue;
                }
                BigDecimal budget = bc.getBudgetMax() != null && bc.getBudgetMax().compareTo(BigDecimal.ZERO) > 0
                        ? bc.getBudgetMax()
                        : (bc.getTotalBudget() != null && bc.getTotalBudget().compareTo(BigDecimal.ZERO) > 0
                            ? bc.getTotalBudget()
                            : (bc.getBudgetMin() != null ? bc.getBudgetMin() : BigDecimal.ZERO));
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("postSource", SRC_BRAND_CAMPAIGN);
                m.put("postTypeLabel", "Campaign Post");
                m.put("postId", bc.getId());
                m.put("brandId", bp != null ? bp.getId() : null);
                m.put("brandName", brandName);
                m.put("brandLogoUrl", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
                m.put("title", firstNonBlank(bc.getTitle(), "Brand Campaign"));
                m.put("description", firstNonBlank(bc.getDescription(), bc.getBriefNotes(), ""));
                m.put("category", cat);
                m.put("imageUrl", "");
                m.put("videoUrl", "");
                m.put("offerCode", "");
                m.put("budgetAmount", budget);
                m.put("deliverables", bc.getDeliverableRequirements() != null ? bc.getDeliverableRequirements() : "");
                m.put("location", loc);
                m.put("platforms", bc.getTargetPlatforms() != null ? bc.getTargetPlatforms() : "");
                m.put("availabilityType", "CAMPAIGN");
                m.put("websiteUrl", "");
                m.put("startDate", bc.getStartDate() != null ? bc.getStartDate().toString() : "");
                m.put("endDate", bc.getEndDate() != null ? bc.getEndDate().toString() : "");
                m.put("status", "ACTIVE");
                m.put("createdAt", bc.getCreatedAt() != null ? bc.getCreatedAt().toString() : "");
                m.put("myRequest", toRequestSummary(myReqMap.get(SRC_BRAND_CAMPAIGN + ":" + bc.getId())));
                out.add(m);
            }
        }

        // 4. CreatorBrandCampaign posts (Campaign Marketplace)
        for (CreatorBrandCampaign cc : creatorCampaignRepo.findAll()) {
            String st = str(cc.getStatus()).toUpperCase(Locale.ROOT);
            if (!PUBLISHED_CAMPAIGN_STATUSES.contains(st)) continue;
            if (isDummyTitle(cc.getTitle())) continue;
            BrandProfile bp = cc.getBrandId() != null ? brandsById.get(cc.getBrandId()) : null;
            if (bp != null && isDemoOrTestBrandEmail(bp.getAccountEmail())) continue;
            String brandName = firstNonBlank(cc.getBrandName(), bp != null ? bp.getBrandName() : null, "Brand Partner");
            String cat = firstNonBlank(cc.getCategory(), "Campaign Post");
            String loc = firstNonBlank(cc.getLocationCity(), "Pan India / Remote");
            if (!matchesFilter(qLower, catLower, cc.getTitle(), cc.getDescription(), brandName, cat, loc)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("postSource", SRC_CREATOR_CAMPAIGN);
            m.put("postTypeLabel", "Campaign Post");
            m.put("postId", cc.getId());
            m.put("brandId", cc.getBrandId());
            m.put("brandName", brandName);
            m.put("brandLogoUrl", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
            m.put("title", firstNonBlank(cc.getTitle(), "Creator Campaign"));
            m.put("description", cc.getDescription() != null ? cc.getDescription() : "");
            m.put("category", cat);
            m.put("imageUrl", cc.getCoverImageUrl() != null ? cc.getCoverImageUrl() : "");
            m.put("videoUrl", "");
            m.put("offerCode", "");
            m.put("budgetAmount", cc.getBudgetAmount() != null ? cc.getBudgetAmount() : BigDecimal.ZERO);
            m.put("deliverables", "");
            m.put("location", loc);
            m.put("platforms", cc.getExecutionMode() != null ? cc.getExecutionMode().replace('_', ' ') : "");
            m.put("availabilityType", "CAMPAIGN");
            m.put("websiteUrl", "");
            m.put("startDate", "");
            m.put("endDate", cc.getDeadline() != null ? cc.getDeadline().toLocalDate().toString() : "");
            m.put("status", "ACTIVE");
            m.put("createdAt", cc.getCreatedAt() != null ? cc.getCreatedAt().toString() : "");
            m.put("myRequest", toRequestSummary(myReqMap.get(SRC_CREATOR_CAMPAIGN + ":" + cc.getId())));
            out.add(m);
        }

        // 5. Published Influencer / Onsite Projects (Brands Dashboard -> Influencer Projects)
        if (onsiteProjectRepo != null) {
            for (com.talentplatform.brand.onsite.model.OnsiteProject op : onsiteProjectRepo.findAll()) {
                if (op.isArchived()) continue;
                String opSt = op.getStatus() != null ? op.getStatus().name().toUpperCase(Locale.ROOT) : "DRAFT";
                if ("DRAFT".equals(opSt) || "CANCELLED".equals(opSt) || "COMPLETED".equals(opSt)) continue;
                BrandProfile bp = op.getBrandId() != null ? brandsById.get(op.getBrandId()) : null;
                if (bp != null && isDemoOrTestBrandEmail(bp.getAccountEmail())) continue;
                String brandName = firstNonBlank(op.getBrandName(), bp != null ? bp.getBrandName() : null, "Brand Partner");
                String cat = firstNonBlank(op.getCollaborationCategory(), op.getProjectType(), "Campaign Post").replace('_', ' ');
                String loc = firstNonBlank(op.getShootCity(), "Pan India / Remote");
                String desc = firstNonBlank(op.getBrief(), op.getObjective(), op.getNotes(), "");
                if (!matchesFilter(qLower, catLower, op.getProjectName(), desc, brandName, cat, loc)) {
                    continue;
                }
                BigDecimal budget = op.getBudgetPerInfluencer() != null && op.getBudgetPerInfluencer().compareTo(BigDecimal.ZERO) > 0
                        ? op.getBudgetPerInfluencer()
                        : (op.getTotalBudget() != null ? op.getTotalBudget() : BigDecimal.ZERO);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("postSource", SRC_ONSITE_PROJECT);
                m.put("postTypeLabel", "Campaign Post");
                m.put("postId", op.getId());
                m.put("brandId", op.getBrandId());
                m.put("brandName", brandName);
                m.put("brandLogoUrl", firstNonBlank(op.getBrandLogoUrl(), bp != null ? bp.getLogoUrl() : null));
                m.put("title", firstNonBlank(op.getProjectName(), "Brand Project"));
                m.put("description", desc);
                m.put("category", cat);
                m.put("imageUrl", op.getCoverImageUrl() != null ? op.getCoverImageUrl() : "");
                m.put("videoUrl", "");
                m.put("offerCode", "");
                m.put("budgetAmount", budget);
                m.put("deliverables", op.getBrandProduct() != null ? op.getBrandProduct() : "");
                m.put("location", loc);
                m.put("platforms", op.getProjectType() != null ? op.getProjectType().replace('_', ' ') : "");
                m.put("availabilityType", "CAMPAIGN");
                m.put("websiteUrl", "");
                m.put("startDate", op.getShootDate() != null ? op.getShootDate().toString() : "");
                m.put("endDate", op.getFinalPostDate() != null ? op.getFinalPostDate().toString() : (op.getShootEndDate() != null ? op.getShootEndDate().toString() : ""));
                m.put("status", "ACTIVE");
                m.put("createdAt", op.getCreatedAt() != null ? op.getCreatedAt().toString() : "");
                m.put("myRequest", toRequestSummary(myReqMap.get(SRC_ONSITE_PROJECT + ":" + op.getId())));
                out.add(m);
            }
        }

        out.sort((a, b) -> String.valueOf(b.getOrDefault("createdAt", ""))
                .compareTo(String.valueOf(a.getOrDefault("createdAt", ""))));
        return out;
    }

    @GetMapping("/api/professional/brand-promo-posts/my-requests")
    @Transactional
    public List<Map<String, Object>> listMyRequests(HttpServletRequest httpRequest) {
        UserAccount pro = sessionAuthService.requireUser(httpRequest, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.reconcileAllForProfessional(pro);
        }
        return requestRepo.findByProfessionalUserIdOrderByCreatedAtDesc(pro.getId()).stream()
                .map(this::toRequestDto)
                .toList();
    }

    @PostMapping("/api/professional/brand-promo-posts/request")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> sendPromoPostRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        UserAccount pro = sessionAuthService.requireUser(httpRequest, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        String postSource = str(body.get("postSource")).toUpperCase(Locale.ROOT);
        if (!Set.of(SRC_PROMOTIONAL, SRC_PROMO, SRC_CAMPAIGN, SRC_CREATOR_CAMPAIGN, SRC_BRAND_CAMPAIGN, SRC_ONSITE_PROJECT).contains(postSource)) {
            postSource = SRC_PROMOTIONAL;
        }
        Long postId = parseLong(body.get("promoPostId"));
        if (postId == null) postId = parseLong(body.get("postId"));
        if (postId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Promotion post ID is required.");
        }

        Optional<BrandPromoPostRequest> existing = requestRepo
                .findFirstByPostSourceAndPromoPostIdAndProfessionalUserIdOrderByIdDesc(postSource, postId, pro.getId());
        if (existing.isPresent() && !"DECLINED".equalsIgnoreCase(existing.get().getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already sent a request for this brand promotion post.");
        }

        String postTitle;
        Long brandId = null;
        Long brandUserId = null;
        String brandName;
        UserAccount brandUser = null;

        if (SRC_PROMOTIONAL.equals(postSource)) {
            BrandPromotionalPost post = promotionalPostRepo.findById(postId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion post not found."));
            if (!"ACTIVE".equalsIgnoreCase(post.getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This brand promotion post is no longer active.");
            }
            postTitle = post.getTitle();
            brandUser = post.getBrand();
            brandUserId = brandUser != null ? brandUser.getId() : null;
            BrandProfile bp = (brandUser != null && brandUser.getEmail() != null)
                    ? brandProfileRepo.findByAccountEmailIgnoreCase(brandUser.getEmail()).orElse(null)
                    : null;
            brandId = bp != null ? bp.getId() : null;
            brandName = firstNonBlank(
                    bp != null ? bp.getBrandName() : null,
                    brandUser != null ? brandUser.getOrganizationName() : null,
                    brandUser != null ? brandUser.getFullName() : null,
                    "Brand Partner"
            );
        } else if (SRC_PROMO.equals(postSource)) {
            BrandPromoPost post = promoPostRepo.findById(postId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promo post not found."));
            if (!"PUBLISHED".equalsIgnoreCase(post.getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This brand promo post is not published.");
            }
            postTitle = post.getTitle();
            brandId = post.getBrandId();
            BrandProfile bp = brandId != null ? brandProfileRepo.findById(brandId).orElse(null) : null;
            if (bp != null && bp.getAccountEmail() != null) {
                brandUser = userAccountRepo.findFirstByEmailIgnoreCase(bp.getAccountEmail()).orElse(null);
                brandUserId = brandUser != null ? brandUser.getId() : null;
            }
            brandName = firstNonBlank(post.getBrandName(), bp != null ? bp.getBrandName() : null, "Brand Partner");
        } else if (SRC_CAMPAIGN.equals(postSource)) {
            Campaign camp = campaignRepo.findById(postId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign post not found."));
            if (!PUBLISHED_CAMPAIGN_STATUSES.contains(str(camp.getStatus()).toUpperCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign post is no longer open.");
            }
            String reqGender = Campaign.inferEffectiveTargetGender(camp);
            if (!Campaign.matchesProfessionalGender(reqGender, resolveProGender(pro))) {
                String gLabel = "FEMALE".equals(reqGender) ? "Female" : ("MALE".equals(reqGender) ? "Male" : "Other / Non-Binary");
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "This campaign is only open to " + gLabel + " professionals.");
            }
            postTitle = firstNonBlank(camp.getTitle(), "Brand Campaign");
            brandId = camp.getBrandId();
            BrandProfile bp = brandId != null ? brandProfileRepo.findById(brandId).orElse(null) : null;
            if (bp != null && bp.getAccountEmail() != null) {
                brandUser = userAccountRepo.findFirstByEmailIgnoreCase(bp.getAccountEmail()).orElse(null);
                brandUserId = brandUser != null ? brandUser.getId() : null;
            }
            brandName = firstNonBlank(bp != null ? bp.getBrandName() : null, "Brand Partner");
        } else if (SRC_BRAND_CAMPAIGN.equals(postSource) && brandCampaignRepo != null) {
            BrandCampaign bc = brandCampaignRepo.findById(postId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand campaign post not found."));
            if (!PUBLISHED_CAMPAIGN_STATUSES.contains(str(bc.getStatus()).toUpperCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign post is no longer open.");
            }
            postTitle = firstNonBlank(bc.getTitle(), "Brand Campaign");
            brandUser = bc.getBrand();
            brandUserId = brandUser != null ? brandUser.getId() : null;
            BrandProfile bp = (brandUser != null && brandUser.getEmail() != null)
                    ? brandProfileRepo.findByAccountEmailIgnoreCase(brandUser.getEmail()).orElse(null)
                    : null;
            brandId = bp != null ? bp.getId() : null;
            brandName = firstNonBlank(
                    bp != null ? bp.getBrandName() : null,
                    brandUser != null ? brandUser.getOrganizationName() : null,
                    brandUser != null ? brandUser.getFullName() : null,
                    "Brand Partner"
            );
        } else if (SRC_ONSITE_PROJECT.equals(postSource) && onsiteProjectRepo != null) {
            com.talentplatform.brand.onsite.model.OnsiteProject op = onsiteProjectRepo.findById(postId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project post not found."));
            String opSt = op.getStatus() != null ? op.getStatus().name().toUpperCase(Locale.ROOT) : "DRAFT";
            if (op.isArchived() || "DRAFT".equals(opSt) || "CANCELLED".equals(opSt) || "COMPLETED".equals(opSt)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This project post is no longer open.");
            }
            postTitle = firstNonBlank(op.getProjectName(), "Brand Project");
            brandId = op.getBrandId();
            BrandProfile bp = brandId != null ? brandProfileRepo.findById(brandId).orElse(null) : null;
            if (bp != null && bp.getAccountEmail() != null) {
                brandUser = userAccountRepo.findFirstByEmailIgnoreCase(bp.getAccountEmail()).orElse(null);
                brandUserId = brandUser != null ? brandUser.getId() : null;
            }
            brandName = firstNonBlank(op.getBrandName(), bp != null ? bp.getBrandName() : null, "Brand Partner");
        } else {
            CreatorBrandCampaign cc = creatorCampaignRepo.findById(postId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator campaign post not found."));
            String ccSt = str(cc.getStatus()).toUpperCase(Locale.ROOT);
            if (!PUBLISHED_CAMPAIGN_STATUSES.contains(ccSt)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign post is no longer open.");
            }
            postTitle = firstNonBlank(cc.getTitle(), "Creator Campaign");
            brandId = cc.getBrandId();
            BrandProfile bp = brandId != null ? brandProfileRepo.findById(brandId).orElse(null) : null;
            if (bp != null && bp.getAccountEmail() != null) {
                brandUser = userAccountRepo.findFirstByEmailIgnoreCase(bp.getAccountEmail()).orElse(null);
                brandUserId = brandUser != null ? brandUser.getId() : null;
            }
            brandName = firstNonBlank(cc.getBrandName(), bp != null ? bp.getBrandName() : null, "Brand Partner");
        }

        BrandPromoPostRequest req = new BrandPromoPostRequest();
        req.setPostSource(postSource);
        req.setPromoPostId(postId);
        req.setPostTitle(postTitle);
        req.setBrandId(brandId);
        req.setBrandUserId(brandUserId);
        req.setBrandName(brandName);
        req.setProfessionalUserId(pro.getId());
        req.setProfessionalName(firstNonBlank(pro.getFullName(), pro.getEmail()));
        req.setProfessionalEmail(pro.getEmail());
        req.setProfessionalRole(pro.getRole() != null ? pro.getRole().name() : "ACTOR");
        req.setMessage(firstNonBlank(str(body.get("message")), "Interested in collaborating on this brand promotion."));
        req.setProposedAmount(parseDecimal(body.get("proposedAmount")));
        req.setDeliverables(firstNonBlank(str(body.get("deliverables")), "Instagram Reel & Story"));
        req.setPortfolioUrl(trimToNull(str(body.get("portfolioUrl"))));
        req.setStatus("PENDING");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromoPostRequest saved = requestRepo.save(req);

        // Mirror CAMPAIGN requests into BrandCampaignPitch so Brands also see them in Campaigns -> View Applicants (Creator Shortlisting Pipeline)
        if (SRC_CAMPAIGN.equals(postSource)) {
            if (campaignPromotionSyncService != null) {
                campaignPromotionSyncService.syncPitchFromPromoPostRequest(saved);
            } else if (brandCampaignPitchRepo != null && brandId != null
                    && !brandCampaignPitchRepo.existsByCampaignIdAndApplicantUserId(postId, pro.getId())) {
                com.talentplatform.brand.model.BrandCampaignPitch pitch = new com.talentplatform.brand.model.BrandCampaignPitch();
                pitch.setBrandId(brandId);
                pitch.setCampaignId(postId);
                pitch.setCampaignTitle(postTitle);
                pitch.setApplicantUserId(pro.getId());
                pitch.setApplicantName(req.getProfessionalName());
                pitch.setApplicantEmail(req.getProfessionalEmail());
                pitch.setApplicantRole(req.getProfessionalRole());
                pitch.setPortfolioUrl(req.getPortfolioUrl());
                pitch.setPitchMessage(req.getMessage());
                pitch.setQuoteInr(req.getProposedAmount() != null ? req.getProposedAmount() : BigDecimal.ZERO);
                pitch.setStatus("APPLIED");
                pitch.setCreatedAt(LocalDateTime.now());
                brandCampaignPitchRepo.save(pitch);
            }
        }

        if (brandUser != null) {
            notificationRepo.save(new VendorNotification(
                    brandUser,
                    "New Promo Post Request",
                    req.getProfessionalName() + " requested to promote \"" + postTitle + "\". Review their profile to Accept or Decline.",
                    "BRAND_PROMO_POST_REQUEST",
                    saved.getId()
            ));
        }

        return toRequestDto(saved);
    }

    // ==================== BRAND DASHBOARD ====================

    @GetMapping("/api/v1/brand/{brandId}/promo-post-requests")
    @Transactional
    public Map<String, Object> listBrandIncomingRequests(
            @PathVariable("brandId") Long brandId,
            @RequestParam(value = "status", required = false, defaultValue = "ALL") String status,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId);
        Long resolvedBrandId = membership.brand().getId();
        UserAccount brandUser = membership.brand().getAccountEmail() != null
                ? userAccountRepo.findFirstByEmailIgnoreCase(membership.brand().getAccountEmail()).orElse(null)
                : null;
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.reconcileAllForBrand(resolvedBrandId, brandUser);
        }

        Map<Long, BrandPromoPostRequest> byId = new LinkedHashMap<>();
        for (BrandPromoPostRequest r : requestRepo.findByBrandIdOrderByCreatedAtDesc(resolvedBrandId)) {
            byId.put(r.getId(), r);
        }
        if (brandUser != null) {
            for (BrandPromoPostRequest r : requestRepo.findByBrandUserIdOrderByCreatedAtDesc(brandUser.getId())) {
                byId.putIfAbsent(r.getId(), r);
            }
        }

        List<BrandPromoPostRequest> all = new ArrayList<>(byId.values());
        all.sort((a, b) -> {
            LocalDateTime ta = a.getCreatedAt() != null ? a.getCreatedAt() : LocalDateTime.MIN;
            LocalDateTime tb = b.getCreatedAt() != null ? b.getCreatedAt() : LocalDateTime.MIN;
            return tb.compareTo(ta);
        });

        String stFilter = str(status).toUpperCase(Locale.ROOT);
        long pending = 0, shortlisted = 0, accepted = 0, hired = 0, declined = 0, started = 0, completed = 0, cancelled = 0;
        List<Map<String, Object>> items = new ArrayList<>();
        for (BrandPromoPostRequest r : all) {
            String rs = str(r.getStatus()).toUpperCase(Locale.ROOT);
            if ("PENDING".equals(rs)) pending++;
            else if ("SHORTLISTED".equals(rs)) shortlisted++;
            else if ("ACCEPTED".equals(rs)) accepted++;
            else if ("HIRED".equals(rs)) hired++;
            else if ("DECLINED".equals(rs)) declined++;
            else if ("STARTED".equals(rs)) started++;
            else if ("COMPLETED".equals(rs)) completed++;
            else if ("CANCELLED".equals(rs)) cancelled++;
            if (stFilter.isEmpty() || "ALL".equals(stFilter) || stFilter.equals(rs)) {
                Map<String, Object> dto = toRequestDto(r);
                enrichWithProfileSnippet(dto, r.getProfessionalUserId(), r.getProfessionalEmail());
                items.add(dto);
            }
        }

        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("total", all.size());
        counts.put("pending", pending);
        counts.put("shortlisted", shortlisted);
        counts.put("accepted", accepted);
        counts.put("hired", hired);
        counts.put("started", started);
        counts.put("completed", completed);
        counts.put("declined", declined);
        counts.put("cancelled", cancelled);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("counts", counts);
        return res;
    }

    @GetMapping("/api/v1/brand/{brandId}/promo-post-requests/{requestId}/profile")
    @Transactional(readOnly = true)
    public Map<String, Object> getApplicantProfile(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId);
        BrandPromoPostRequest req = requireOwnedRequest(requestId, membership.brand());
        UserAccount pro = userAccountRepo.findById(req.getProfessionalUserId()).orElse(null);
        TalentProfile tp = req.getProfessionalEmail() != null
                ? talentProfileRepo.findByAccountEmailIgnoreCase(req.getProfessionalEmail()).orElse(null)
                : null;
        if (tp == null && pro != null && pro.getEmail() != null) {
            tp = talentProfileRepo.findByAccountEmailIgnoreCase(pro.getEmail()).orElse(null);
        }

        boolean unlockedContact = "ACCEPTED".equalsIgnoreCase(req.getStatus()) || "STARTED".equalsIgnoreCase(req.getStatus());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requestId", req.getId());
        out.put("requestStatus", req.getStatus());
        out.put("postTitle", req.getPostTitle());
        out.put("message", req.getMessage());
        out.put("deliverables", req.getDeliverables());
        out.put("proposedAmount", req.getProposedAmount());
        out.put("portfolioUrl", req.getPortfolioUrl());
        out.put("professionalUserId", req.getProfessionalUserId());
        out.put("fullName", firstNonBlank(pro != null ? pro.getFullName() : null, tp != null ? tp.getFullName() : null, req.getProfessionalName()));
        out.put("role", firstNonBlank(pro != null && pro.getRole() != null ? pro.getRole().name() : null, req.getProfessionalRole()));
        out.put("category", firstNonBlank(tp != null ? tp.getCategory() : null, pro != null ? pro.getProfessionalCategory() : null, "Creator / Professional"));
        out.put("specialty", tp != null && tp.getSpecialty() != null ? tp.getSpecialty() : "");
        out.put("experience", pro != null && pro.getExperienceCategory() != null ? pro.getExperienceCategory() : "");
        out.put("gender", firstNonBlank(pro != null ? pro.getGender() : null, tp != null ? tp.getGender() : null));
        out.put("city", firstNonBlank(pro != null ? pro.getCity() : null, tp != null ? tp.getCity() : null, "India"));
        out.put("languages", tp != null && tp.getLanguages() != null ? tp.getLanguages() : "");
        out.put("bio", firstNonBlank(tp != null ? tp.getBio() : null, pro != null ? pro.getPortfolioOrBio() : null, "No bio added yet."));
        out.put("avatarUrl", resolveAvatar(pro, tp));
        out.put("followerCount", tp != null && tp.getFollowerCount() != null ? tp.getFollowerCount() : 0L);
        out.put("engagementRate", tp != null && tp.getEngagementRate() != null ? tp.getEngagementRate() : BigDecimal.ZERO);
        out.put("baseRate", tp != null && tp.getBaseRate() != null ? tp.getBaseRate() : BigDecimal.ZERO);
        out.put("averageRating", tp != null && tp.getAverageRating() != null ? tp.getAverageRating() : 0.0);
        out.put("totalReviews", tp != null && tp.getTotalReviews() != null ? tp.getTotalReviews() : 0);
        out.put("verified", (tp != null && tp.isVerified()) || (pro != null && pro.getVerificationStatus() == VerificationStatus.APPROVED));
        out.put("contactUnlocked", unlockedContact);
        out.put("email", unlockedContact ? firstNonBlank(pro != null ? pro.getEmail() : null, req.getProfessionalEmail()) : "");
        out.put("phone", unlockedContact && pro != null && pro.getPhone() != null ? pro.getPhone() : "");
        return out;
    }

    @PostMapping("/api/v1/brand/{brandId}/promo-post-requests/{requestId}/respond")
    @Transactional
    public Map<String, Object> respondToRequest(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId);
        BrandPromoPostRequest req = requireOwnedRequest(requestId, membership.brand());
        if ("STARTED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Promotion process has already been started for this request.");
        }
        String action = str(body.get("action")).toUpperCase(Locale.ROOT);
        String note = trimToNull(str(body.get("brandNote")));
        if ("ACCEPT".equals(action) || "ACCEPTED".equals(action)) {
            req.setStatus("ACCEPTED");
        } else if ("DECLINE".equals(action) || "DECLINED".equals(action) || "REJECT".equals(action)) {
            req.setStatus("DECLINED");
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE.");
        }
        req.setBrandNote(note);
        req.setRespondedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromoPostRequest saved = requestRepo.save(req);

        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.syncPitchFromPromoPostRequest(saved);
        }

        userAccountRepo.findById(req.getProfessionalUserId()).ifPresent(pro -> {
            String msg = "ACCEPTED".equals(saved.getStatus())
                    ? saved.getBrandName() + " accepted your request for \"" + saved.getPostTitle() + "\". They can now start the brand promotion process!"
                    : saved.getBrandName() + " declined your request for \"" + saved.getPostTitle() + "\"" + (note != null ? " — Note: " + note : ".");
            notificationRepo.save(new VendorNotification(
                    pro,
                    "ACCEPTED".equals(saved.getStatus()) ? "Promo Post Request Accepted!" : "Promo Post Request Declined",
                    msg,
                    "BRAND_PROMO_POST_" + saved.getStatus(),
                    saved.getId()
            ));
        });

        return toRequestDto(saved);
    }

    @PostMapping("/api/v1/brand/{brandId}/promo-post-requests/{requestId}/start-promotion")
    @Transactional
    public Map<String, Object> startPromotionProcess(
            @PathVariable("brandId") Long brandId,
            @PathVariable("requestId") Long requestId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest httpRequest
    ) {
        var membership = accessService.requireAccess(httpRequest, brandId);
        BrandPromoPostRequest req = requireOwnedRequest(requestId, membership.brand());
        if ("STARTED".equalsIgnoreCase(req.getStatus()) && req.getPromotionRequestId() != null) {
            Map<String, Object> out = toRequestDto(req);
            out.put("alreadyStarted", true);
            return out;
        }
        if (!"ACCEPTED".equalsIgnoreCase(req.getStatus()) && !"SHORTLISTED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Accept the professional's request before starting the brand promotion process.");
        }

        BigDecimal agreedAmount = (body != null && body.get("offerAmount") != null)
                ? parseDecimal(body.get("offerAmount"))
                : (req.getProposedAmount() != null ? req.getProposedAmount() : BigDecimal.ZERO);
        String deliverables = (body != null && body.get("deliverables") != null && !str(body.get("deliverables")).isBlank())
                ? str(body.get("deliverables"))
                : firstNonBlank(req.getDeliverables(), "Instagram Reel");
        String customBrief = (body != null && body.get("customBrief") != null && !str(body.get("customBrief")).isBlank())
                ? str(body.get("customBrief"))
                : firstNonBlank(req.getMessage(), "Brand promotion started from post: " + req.getPostTitle());

        TalentProfile tp = req.getProfessionalEmail() != null
                ? talentProfileRepo.findByAccountEmailIgnoreCase(req.getProfessionalEmail()).orElse(null)
                : null;

        BrandPromotionRequest bpr = new BrandPromotionRequest();
        bpr.setRequestCode("BPR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        bpr.setBrandId(membership.brand().getId());
        bpr.setInfluencerId(req.getProfessionalUserId());
        if (tp != null) bpr.setTalentProfileId(tp.getId());
        bpr.setCampaignTitle(req.getPostTitle());
        bpr.setDeliverables(deliverables);
        bpr.setOfferType(agreedAmount.compareTo(BigDecimal.ZERO) > 0 ? "FIXED_PAID" : "BARTER_PREMIERE");
        bpr.setOfferAmount(agreedAmount);
        bpr.setCustomBrief(customBrief);
        bpr.setStatus("ACCEPTED");
        bpr.setPaymentStatus(agreedAmount.compareTo(BigDecimal.ZERO) > 0 ? "UNPAID" : "BARTER_CONFIRMED");
        bpr.setContractExpiryDate(LocalDate.now().plusDays(30));
        bpr.setCreatedAt(LocalDateTime.now());
        bpr.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest createdPromo = brandPromotionRequestRepo.save(bpr);

        Map<String, Object> generatedAgreement = null;
        if (brandContractService != null) {
            try {
                generatedAgreement = brandContractService.ensureContractForAcceptedPromotion(createdPromo);
            } catch (Exception ignored) {}
        }

        req.setStatus("STARTED");
        req.setPromotionRequestId(createdPromo.getId());
        req.setStartedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        if (body != null && body.get("brandNote") != null && !str(body.get("brandNote")).isBlank()) {
            req.setBrandNote(str(body.get("brandNote")));
        }
        BrandPromoPostRequest saved = requestRepo.save(req);

        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.syncPitchFromPromoPostRequest(saved);
        }

        userAccountRepo.findById(req.getProfessionalUserId()).ifPresent(pro -> {
            notificationRepo.save(new VendorNotification(
                    pro,
                    "Brand Promotion Started!",
                    saved.getBrandName() + " started the promotion workflow for \"" + saved.getPostTitle() + "\" (" + createdPromo.getRequestCode() + "). Open Brand Promotions to track & submit deliverables.",
                    "BRAND_PROMOTION_STARTED",
                    createdPromo.getId()
            ));
        });

        Map<String, Object> out = toRequestDto(saved);
        out.put("promotionRequestCode", createdPromo.getRequestCode());
        if (generatedAgreement != null) {
            out.put("contractId", generatedAgreement.get("id"));
            out.put("contractCode", generatedAgreement.get("contractCode"));
        }
        return out;
    }

    // ==================== HELPERS ====================

    private BrandPromoPostRequest requireOwnedRequest(Long requestId, BrandProfile brand) {
        BrandPromoPostRequest req = requestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        boolean matchesBrandId = req.getBrandId() != null && Objects.equals(req.getBrandId(), brand.getId());
        boolean matchesOwnerEmail = false;
        if (!matchesBrandId && req.getBrandUserId() != null && brand.getAccountEmail() != null) {
            UserAccount owner = userAccountRepo.findFirstByEmailIgnoreCase(brand.getAccountEmail()).orElse(null);
            matchesOwnerEmail = owner != null && Objects.equals(owner.getId(), req.getBrandUserId());
        }
        if (!matchesBrandId && !matchesOwnerEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this request.");
        }
        return req;
    }

    private void enrichWithProfileSnippet(Map<String, Object> dto, Long userId, String email) {
        UserAccount pro = userId != null ? userAccountRepo.findById(userId).orElse(null) : null;
        TalentProfile tp = email != null ? talentProfileRepo.findByAccountEmailIgnoreCase(email).orElse(null) : null;
        dto.put("avatarUrl", resolveAvatar(pro, tp));
        dto.put("city", firstNonBlank(pro != null ? pro.getCity() : null, tp != null ? tp.getCity() : null, ""));
        dto.put("category", firstNonBlank(tp != null ? tp.getCategory() : null, pro != null ? pro.getProfessionalCategory() : null, ""));
        dto.put("followerCount", tp != null && tp.getFollowerCount() != null ? tp.getFollowerCount() : 0L);
        dto.put("verified", (tp != null && tp.isVerified()) || (pro != null && pro.getVerificationStatus() == VerificationStatus.APPROVED));
        dto.put("averageRating", tp != null && tp.getAverageRating() != null ? tp.getAverageRating() : 0.0);
    }

    private static String resolveAvatar(UserAccount pro, TalentProfile tp) {
        if (tp != null && tp.getPhotoUrl() != null && !tp.getPhotoUrl().isBlank()) return tp.getPhotoUrl();
        if (pro != null && pro.getProfilePhotoFileName() != null && !pro.getProfilePhotoFileName().isBlank()) {
            String f = pro.getProfilePhotoFileName().trim();
            return f.startsWith("/") || f.startsWith("http") ? f : "/uploads/" + f;
        }
        return "";
    }

    private Map<String, Object> toRequestSummary(BrandPromoPostRequest r) {
        if (r == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("status", r.getStatus());
        m.put("proposedAmount", r.getProposedAmount());
        m.put("deliverables", r.getDeliverables());
        m.put("brandNote", r.getBrandNote() != null ? r.getBrandNote() : "");
        m.put("promotionRequestId", r.getPromotionRequestId());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
        attachContractInfo(m, r);
        return m;
    }

    private Map<String, Object> toRequestDto(BrandPromoPostRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("postSource", r.getPostSource());
        m.put("promoPostId", r.getPromoPostId());
        m.put("postTitle", r.getPostTitle());
        m.put("brandId", r.getBrandId());
        m.put("brandName", r.getBrandName());
        m.put("professionalUserId", r.getProfessionalUserId());
        m.put("professionalName", r.getProfessionalName());
        m.put("professionalRole", r.getProfessionalRole());
        m.put("message", r.getMessage() != null ? r.getMessage() : "");
        m.put("proposedAmount", r.getProposedAmount() != null ? r.getProposedAmount() : BigDecimal.ZERO);
        m.put("deliverables", r.getDeliverables() != null ? r.getDeliverables() : "");
        m.put("portfolioUrl", r.getPortfolioUrl() != null ? r.getPortfolioUrl() : "");
        m.put("status", r.getStatus());
        m.put("brandNote", r.getBrandNote() != null ? r.getBrandNote() : "");
        m.put("promotionRequestId", r.getPromotionRequestId());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
        m.put("updatedAt", r.getUpdatedAt() != null ? r.getUpdatedAt().toString() : "");
        m.put("respondedAt", r.getRespondedAt() != null ? r.getRespondedAt().toString() : "");
        m.put("startedAt", r.getStartedAt() != null ? r.getStartedAt().toString() : "");
        attachContractInfo(m, r);
        return m;
    }

    private void attachContractInfo(Map<String, Object> m, BrandPromoPostRequest r) {
        if (campaignPromotionSyncService == null || r == null) return;
        com.talentplatform.brand.model.BrandProfessionalContract c = campaignPromotionSyncService.findLinkedContract(r);
        if (c == null) return;
        m.put("contractId", c.getId());
        m.put("contractCode", c.getContractCode() != null ? c.getContractCode() : "");
        m.put("contractStatus", c.getStatus() != null ? c.getStatus() : "");
        m.put("paymentSettlementStatus", c.getPaymentSettlementStatus() != null ? c.getPaymentSettlementStatus() : "UNPAID");
    }

    private static boolean matchesFilter(String q, String cat, String title, String desc, String brand, String pCat, String loc) {
        if (!cat.isEmpty() && !"all".equals(cat) && !str(pCat).toLowerCase(Locale.ROOT).contains(cat)) {
            return false;
        }
        if (q.isEmpty()) return true;
        return str(title).toLowerCase(Locale.ROOT).contains(q)
                || str(desc).toLowerCase(Locale.ROOT).contains(q)
                || str(brand).toLowerCase(Locale.ROOT).contains(q)
                || str(pCat).toLowerCase(Locale.ROOT).contains(q)
                || str(loc).toLowerCase(Locale.ROOT).contains(q);
    }

    private static boolean isDemoOrTestBrandEmail(String email) {
        return com.talentplatform.brand.config.CreatorCampaignSeedInitializer.isDemoOrTestBrandEmail(email);
    }

    private static boolean isDummyTitle(String title) {
        if (title == null || title.isBlank()) return false;
        return com.talentplatform.brand.config.CreatorCampaignSeedInitializer.DUMMY_SEEDED_TITLES
                .contains(title.trim().toLowerCase(Locale.ROOT));
    }

    private String resolveProGender(UserAccount pro) {
        if (pro == null) return "";
        if (pro.getGender() != null && !pro.getGender().isBlank()) return pro.getGender().trim();
        if (pro.getEmail() != null && !pro.getEmail().isBlank()) {
            return talentProfileRepo.findByAccountEmailIgnoreCase(pro.getEmail().trim())
                    .map(tp -> tp.getGender() != null ? tp.getGender().trim() : "")
                    .orElse("");
        }
        return "";
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String trimToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
    private static Long parseLong(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(v).trim()); } catch (NumberFormatException e) { return null; }
    }
    private static BigDecimal parseDecimal(Object v) {
        if (v == null) return BigDecimal.ZERO;
        try {
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) return BigDecimal.ZERO;
            BigDecimal bd = new BigDecimal(s);
            return bd.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : bd;
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
