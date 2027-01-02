package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandCampaignPitch;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.repository.BrandCampaignPitchRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import in.sp.main.entity.ActingRequirement;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ActingRequirementRepository;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.service.CastingMediaJsonHelper;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Unified backend workflow bridge connecting Super Admin, Professionals (Actors & Influencers),
 * Casting Productions (Studios), and Brand Promotions (Campaigns).
 */
@RestController
@RequestMapping("/api/workflow")
public class PortalWorkflowController {

    private final SessionAuthService sessionAuthService;
    private final PortalBridgeService portalBridgeService;
    private final CastingCompanyRepository companyRepo;
    private final CastingProjectRepository projectRepo;
    private final CampaignRepository campaignRepo;
    private final BrandProfileRepository brandRepo;
    private final NotificationRepository brandNotificationRepo;
    private final BrandCampaignPitchRepository brandPitchRepo;
    private final ArtistProfileRepository artistRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.PlatformContractService platformContractService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.PlatformContractRepository platformContractRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.PlatformPaymentRecordRepository platformPaymentRecordRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.ProfessionalPlanGuardService planGuardService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.ProductionHouseRepository productionHouseRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.ProductionProjectRepository productionProjectRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.CampaignPromotionSyncService campaignPromotionSyncService;
    private final ProjectApplicationRepository applicationRepo;
    private final UserAccountRepository userAccountRepo;
    private final NotificationService notificationService;
    private final CastingMediaJsonHelper mediaJsonHelper;
    private final ActingRequirementRepository actingReqRepo;
    private final FileStorageService fileStorage;

    public PortalWorkflowController(
            SessionAuthService sessionAuthService,
            PortalBridgeService portalBridgeService,
            CastingCompanyRepository companyRepo,
            CastingProjectRepository projectRepo,
            CampaignRepository campaignRepo,
            BrandProfileRepository brandRepo,
            NotificationRepository brandNotificationRepo,
            BrandCampaignPitchRepository brandPitchRepo,
            ArtistProfileRepository artistRepo,
            ProjectApplicationRepository applicationRepo,
            UserAccountRepository userAccountRepo,
            NotificationService notificationService,
            CastingMediaJsonHelper mediaJsonHelper,
            ActingRequirementRepository actingReqRepo,
            FileStorageService fileStorage
    ) {
        this.sessionAuthService = sessionAuthService;
        this.portalBridgeService = portalBridgeService;
        this.companyRepo = companyRepo;
        this.projectRepo = projectRepo;
        this.campaignRepo = campaignRepo;
        this.brandRepo = brandRepo;
        this.brandNotificationRepo = brandNotificationRepo;
        this.brandPitchRepo = brandPitchRepo;
        this.artistRepo = artistRepo;
        this.applicationRepo = applicationRepo;
        this.userAccountRepo = userAccountRepo;
        this.notificationService = notificationService;
        this.mediaJsonHelper = mediaJsonHelper;
        this.actingReqRepo = actingReqRepo;
        this.fileStorage = fileStorage;
    }

    /**
     * Lists active casting projects published by Admin-approved Casting Productions
     * and open Brand Promotion campaigns so signed-in Professionals can browse and apply.
     */
    @GetMapping("/opportunities")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listApprovedOpportunities(HttpServletRequest request) {
        UserAccount viewer = sessionAuthService.requireUser(request);
        boolean isProfessionalViewer = viewer.getRole() == UserRole.ACTOR || viewer.getRole() == UserRole.INFLUENCER;

        List<Map<String, Object>> result = new ArrayList<>();
        if (!isProfessionalViewer) {
            Map<Long, CastingCompany> approvedCompanies = companyRepo.findAll().stream()
                    .filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus())
                            && !"Suspended".equalsIgnoreCase(c.getAccountSuspension()))
                    .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));

            Set<Long> projectIdsWithPublishedRequirements = new HashSet<>();
            Set<String> seenRequirementKeys = new HashSet<>();
            actingReqRepo.findByStatusIgnoreCaseOrderByIdDesc("PUBLISHED").stream()
                    .filter(req -> req.getProject() != null && approvedCompanies.containsKey(req.getCompanyId()))
                    .filter(req -> !"CLOSED".equalsIgnoreCase(req.getProject().getStatus()))
                    .forEach(req -> {
                        Long projId = req.getProject().getId();
                        String reqKey = projId + ":" + (req.getSourceCharacterId() != null
                                ? "ch-" + req.getSourceCharacterId()
                                : "name-" + (req.getCharacterName() == null ? "" : req.getCharacterName().trim().toLowerCase(Locale.ROOT)));
                        if (!seenRequirementKeys.add(reqKey)) return;
                        projectIdsWithPublishedRequirements.add(projId);
                        result.add(toActingRequirementOpportunityMap(req, approvedCompanies.get(req.getCompanyId())));
                    });

            Set<Long> seenFaceRequestIds = new HashSet<>();
            projectRepo.findByStatusIgnoreCaseOrderByPostedDateDescIdDesc("ACTIVE").stream()
                    .filter(p -> approvedCompanies.containsKey(p.getCompanyId()))
                    .filter(p -> !projectIdsWithPublishedRequirements.contains(p.getId()))
                    .filter(p -> p.getSourceFaceRequestId() == null || seenFaceRequestIds.add(p.getSourceFaceRequestId()))
                    .forEach(p -> result.add(toCastingOpportunityMap(p, approvedCompanies.get(p.getCompanyId()))));
        }

        Map<Long, BrandProfile> brandsById = brandRepo.findAll().stream()
                .collect(Collectors.toMap(BrandProfile::getId, Function.identity()));

        campaignRepo.findAll().stream()
                .filter(c -> {
                    String st = c.getStatus() == null ? "" : c.getStatus().trim().toUpperCase(Locale.ROOT);
                    if (!Set.of("ACTIVE", "LIVE", "PUBLISHED", "OPEN", "ACCEPTING_APPLICATIONS").contains(st)) return false;
                    BrandProfile bp = brandsById.get(c.getBrandId());
                    return bp == null || !com.talentplatform.brand.config.CreatorCampaignSeedInitializer.isDemoOrTestBrandEmail(bp.getAccountEmail());
                })
                .forEach(c -> {
                    BrandProfile brand = brandsById.get(c.getBrandId());
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", "br-" + c.getId());
                    item.put("sourceType", "BRAND");
                    item.put("campaignId", c.getId());
                    item.put("brandId", c.getBrandId());
                    item.put("title", c.getTitle());
                    item.put("company", brand != null && brand.getBrandName() != null ? brand.getBrandName() : "Brand Campaign");
                    item.put("companyLogoPath", brand != null && brand.getLogoUrl() != null ? brand.getLogoUrl() : "");
                    String loc = (c.getShootCity() != null && !c.getShootCity().isBlank()) ? c.getShootCity()
                            : (c.getLocation() != null && !c.getLocation().isBlank() ? c.getLocation() : "Remote");
                    item.put("location", loc);
                    item.put("category", (c.getProfessionalTypes() != null && !c.getProfessionalTypes().isBlank()) ? c.getProfessionalTypes() : "Brand Campaign");
                    item.put("budget", c.getBudgetPerTalent() != null ? "₹" + c.getBudgetPerTalent().toPlainString() : "Negotiable");
                    item.put("postedAt", c.getCreatedAt() != null ? c.getCreatedAt().toLocalDate().toString() : "Active");
                    item.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : "");
                    item.put("description", c.getBrief());
                    item.put("roleName", c.getDeliverables() != null ? c.getDeliverables() : c.getShootType());
                    item.put("auditionType", c.getShootType());
                    item.put("auditionDate", c.getStartDate() != null ? c.getStartDate() : "");
                    result.add(item);
                });

        result.sort((a, b) -> {
            String ta = String.valueOf(a.getOrDefault("createdAt", a.getOrDefault("postedAt", "")));
            String tb = String.valueOf(b.getOrDefault("createdAt", b.getOrDefault("postedAt", "")));
            return tb.compareTo(ta);
        });
        return result;
    }

    @GetMapping("/brand-companies")
    public List<Map<String, Object>> listRegisteredBrandCompanies(
            @RequestParam(value = "q", required = false) String q,
            HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.BRAND, UserRole.ADMIN);
        String qLower = q != null ? q.trim().toLowerCase(Locale.ROOT) : "";
        Set<Long> directRequestedBrandIds = brandPitchRepo.findByApplicantUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .filter(p -> p.getCampaignId() == null && p.getBrandId() != null)
                .map(BrandCampaignPitch::getBrandId)
                .collect(Collectors.toSet());
        Map<Long, Long> activeCountByBrand = campaignRepo.findAll().stream()
                .filter(c -> {
                    if (c.getBrandId() == null) return false;
                    String st = c.getStatus() == null ? "" : c.getStatus().trim().toUpperCase(Locale.ROOT);
                    return !Set.of("CANCELLED", "CLOSED", "COMPLETED", "ARCHIVED").contains(st);
                })
                .collect(Collectors.groupingBy(Campaign::getBrandId, Collectors.counting()));

        return brandRepo.findAll().stream()
                .map(b -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("brandId", b.getId());
                    m.put("brandName", b.getBrandName() != null && !b.getBrandName().isBlank() ? b.getBrandName() : b.getLegalEntityName());
                    m.put("companyName", b.getLegalEntityName() != null ? b.getLegalEntityName() : "");
                    m.put("industry", b.getIndustryCategory() != null ? b.getIndustryCategory() : "Brand Partner");
                    m.put("about", b.getAboutCompany() != null ? b.getAboutCompany() : "");
                    m.put("website", b.getWebsiteUrl() != null ? b.getWebsiteUrl() : "");
                    m.put("email", b.getAccountEmail() != null ? b.getAccountEmail() : "");
                    m.put("logoUrl", b.getLogoUrl() != null ? b.getLogoUrl() : "");
                    m.put("instagram", b.getInstagramHandle() != null ? b.getInstagramHandle() : "");
                    m.put("location", b.getBillingState() != null && !b.getBillingState().isBlank()
                            ? b.getBillingState() : (b.getBillingCountry() != null ? b.getBillingCountry() : "India"));
                    m.put("activeCampaignsCount", activeCountByBrand.getOrDefault(b.getId(), 0L));
                    m.put("alreadyRequested", directRequestedBrandIds.contains(b.getId()));
                    return m;
                })
                .filter(m -> qLower.isEmpty() || (
                        String.valueOf(m.get("brandName")).toLowerCase(Locale.ROOT).contains(qLower)
                        || String.valueOf(m.get("companyName")).toLowerCase(Locale.ROOT).contains(qLower)
                        || String.valueOf(m.get("industry")).toLowerCase(Locale.ROOT).contains(qLower)
                        || String.valueOf(m.get("location")).toLowerCase(Locale.ROOT).contains(qLower)))
                .toList();
    }

    @PostMapping("/brand-companies/{brandId}/request")
    public Map<String, Object> sendDirectBrandRequest(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        BrandProfile brand = brandRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand company not found."));

        BrandCampaignPitch pitch = new BrandCampaignPitch();
        pitch.setBrandId(brand.getId());
        pitch.setCampaignId(null);
        String reqTitle = String.valueOf(body.getOrDefault("title", "Event Product Promotion Collaboration")).trim();
        pitch.setCampaignTitle(reqTitle.isEmpty() ? "Event Product Promotion Collaboration" : reqTitle);
        pitch.setApplicantUserId(user.getId());
        String name = user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getEmail();
        pitch.setApplicantName(name);
        pitch.setApplicantEmail(user.getEmail());
        pitch.setApplicantRole(user.getRole().name());
        pitch.setPortfolioUrl(String.valueOf(body.getOrDefault("portfolioUrl", "")).trim());
        Object rawQuote = body.get("quoteInr");
        try {
            pitch.setQuoteInr(rawQuote != null && !String.valueOf(rawQuote).isBlank()
                    ? new java.math.BigDecimal(String.valueOf(rawQuote))
                    : java.math.BigDecimal.ZERO);
        } catch (Exception ignored) {
            pitch.setQuoteInr(java.math.BigDecimal.ZERO);
        }
        pitch.setPitchMessage(String.valueOf(body.getOrDefault("pitchMessage", "")).trim());
        pitch.setStatus("PENDING");
        BrandCampaignPitch saved = brandPitchRepo.save(pitch);

        com.talentplatform.brand.model.Notification note = new com.talentplatform.brand.model.Notification();
        note.setBrandId(brand.getId());
        note.setType("APPLICANT_PITCH");
        note.setMessage(name + " (" + user.getRole().name() + ") sent a product promotion request: \""
                + saved.getCampaignTitle() + "\" (Quote ₹" + saved.getQuoteInr().toPlainString() + ").");
        note.setRead(false);
        brandNotificationRepo.save(note);

        return Map.of("ok", true, "pitchId", saved.getId(), "message", "Collaboration request sent to " + (brand.getBrandName() != null ? brand.getBrandName() : "Brand") + "!");
    }

    @GetMapping("/brand-campaigns")
    public List<Map<String, Object>> listOpenBrandCampaigns(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "shootType", required = false) String shootType,
            HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.BRAND, UserRole.ADMIN);
        String qLower = q != null ? q.trim().toLowerCase(Locale.ROOT) : "";
        String locLower = location != null ? location.trim().toLowerCase(Locale.ROOT) : "";
        String typeLower = shootType != null ? shootType.trim().toLowerCase(Locale.ROOT) : "";
        Map<Long, BrandProfile> brandsById = brandRepo.findAll().stream()
                .collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
        Map<Long, BrandCampaignPitch> myPitchesByCampaign = brandPitchRepo.findByApplicantUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .collect(Collectors.toMap(BrandCampaignPitch::getCampaignId, Function.identity(), (a, b) -> a));
        return campaignRepo.findAll().stream()
                .filter(c -> {
                    String st = c.getStatus() == null ? "" : c.getStatus().trim().toUpperCase(Locale.ROOT);
                    return Set.of("ACTIVE", "LIVE", "PUBLISHED", "OPEN", "ACCEPTING_APPLICATIONS").contains(st);
                })
                .sorted(Comparator.comparing(Campaign::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(c -> {
                    BrandProfile brand = brandsById.get(c.getBrandId());
                    BrandCampaignPitch myPitch = myPitchesByCampaign.get(c.getId());
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", c.getId());
                    item.put("brandId", c.getBrandId());
                    item.put("brandName", brand != null && brand.getBrandName() != null ? brand.getBrandName() : "Brand Partner");
                    item.put("title", c.getTitle());
                    item.put("shootType", c.getShootType() != null ? c.getShootType() : "Brand Campaign");
                    String loc = (c.getShootCity() != null && !c.getShootCity().isBlank()) ? c.getShootCity()
                            : (c.getLocation() != null && !c.getLocation().isBlank() ? c.getLocation() : "Remote");
                    item.put("location", loc);
                    item.put("professionalTypes", c.getProfessionalTypes() != null ? c.getProfessionalTypes() : "All Professionals");
                    item.put("budgetPerTalent", c.getBudgetPerTalent() != null ? c.getBudgetPerTalent() : java.math.BigDecimal.ZERO);
                    item.put("deliverables", c.getDeliverables() != null ? c.getDeliverables() : "");
                    item.put("brief", c.getBrief() != null ? c.getBrief() : "");
                    item.put("startDate", c.getStartDate() != null ? c.getStartDate() : "");
                    item.put("endDate", c.getEndDate() != null ? c.getEndDate() : "");
                    item.put("shootCity", c.getShootCity() != null ? c.getShootCity() : "");
                    item.put("executionMode", c.getExecutionMode() != null ? c.getExecutionMode() : "");
                    item.put("executionModeCustom", c.getExecutionModeCustom() != null ? c.getExecutionModeCustom() : "");
                    item.put("backgroundType", c.getBackgroundType() != null ? c.getBackgroundType() : "gradient");
                    item.put("backgroundValue", c.getBackgroundValue() != null ? c.getBackgroundValue() : "");
                    item.put("backgroundImageUrl", c.getBackgroundImageUrl() != null ? c.getBackgroundImageUrl() : "");
                    item.put("backgroundAttachment", c.getBackgroundAttachment() != null ? c.getBackgroundAttachment() : "scroll");
                    item.put("backgroundPosition", c.getBackgroundPosition() != null ? c.getBackgroundPosition() : "center");
                    item.put("backgroundZoom", c.getBackgroundZoom() != null ? c.getBackgroundZoom() : 100);
                    item.put("overlayOpacity", c.getOverlayOpacity() != null ? c.getOverlayOpacity() : 55);
                    item.put("overlayDarkness", c.getOverlayDarkness() != null ? c.getOverlayDarkness() : "dark85");
                    item.put("layoutTemplate", c.getLayoutTemplate() != null ? c.getLayoutTemplate() : "editorial");
                    item.put("textTheme", c.getTextTheme() != null ? c.getTextTheme() : "auto");
                    item.put("alreadyPitched", myPitch != null);
                    item.put("pitchStatus", myPitch != null ? myPitch.getStatus() : null);
                    item.put("pitchQuoteInr", myPitch != null ? myPitch.getQuoteInr() : null);
                    return item;
                })
                .filter(item -> qLower.isEmpty() || (
                        String.valueOf(item.get("title")).toLowerCase(Locale.ROOT).contains(qLower)
                        || String.valueOf(item.get("brandName")).toLowerCase(Locale.ROOT).contains(qLower)
                        || String.valueOf(item.get("brief")).toLowerCase(Locale.ROOT).contains(qLower)
                        || String.valueOf(item.get("deliverables")).toLowerCase(Locale.ROOT).contains(qLower)))
                .filter(item -> locLower.isEmpty() || String.valueOf(item.get("location")).toLowerCase(Locale.ROOT).contains(locLower))
                .filter(item -> typeLower.isEmpty() || String.valueOf(item.get("shootType")).toLowerCase(Locale.ROOT).contains(typeLower))
                .toList();
    }

    @GetMapping("/brand-campaigns/my-pitches")
    public List<Map<String, Object>> listMyBrandPitches(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        Map<Long, BrandProfile> brandsById = brandRepo.findAll().stream()
                .collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
        List<com.example.demo.model.PlatformContract> myContracts = platformContractRepository != null
                ? platformContractRepository.findByPartyId(user.getId()) : List.of();
        List<com.example.demo.model.PlatformPaymentRecord> myPayments = platformPaymentRecordRepository != null
                ? platformPaymentRecordRepository.findByParticipantId(user.getId()) : List.of();

        return brandPitchRepo.findByApplicantUserIdOrderByCreatedAtDesc(user.getId()).stream().map(p -> {
            Long recId = p.getCampaignId() != null ? p.getCampaignId() : p.getId();
            BrandProfile brand = p.getBrandId() != null ? brandsById.get(p.getBrandId()) : null;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", p.getId());
            row.put("campaignId", p.getCampaignId());
            row.put("campaignTitle", p.getCampaignTitle());
            row.put("brandId", p.getBrandId());
            row.put("brandName", brand != null && brand.getBrandName() != null ? brand.getBrandName() : "Brand Partner");
            row.put("quoteInr", p.getQuoteInr());
            row.put("portfolioUrl", p.getPortfolioUrl());
            row.put("pitchMessage", p.getPitchMessage());
            row.put("status", p.getStatus());
            row.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");

            myContracts.stream()
                    .filter(c -> "BRAND_EVENT_COLLAB".equalsIgnoreCase(c.getRelatedModule())
                            && Objects.equals(c.getRelatedRecordId(), recId))
                    .findFirst()
                    .ifPresent(c -> {
                        Map<String, Object> cm = new LinkedHashMap<>();
                        cm.put("id", c.getId());
                        cm.put("contractNumber", c.getContractNumber());
                        cm.put("agreedAmount", c.getAgreedAmount());
                        cm.put("contractStatus", c.getContractStatus());
                        row.put("contract", cm);
                    });

            myPayments.stream()
                    .filter(pay -> "BRAND_EVENT_COLLAB".equalsIgnoreCase(pay.getRelatedModule())
                            && Objects.equals(pay.getRelatedRecordId(), recId))
                    .findFirst()
                    .ifPresent(pay -> {
                        Map<String, Object> pm = new LinkedHashMap<>();
                        pm.put("id", pay.getId());
                        pm.put("transactionReference", pay.getTransactionReference());
                        pm.put("totalAmount", pay.getTotalAmount());
                        pm.put("paidAmount", pay.getPaidAmount());
                        pm.put("pendingAmount", pay.getPendingAmount());
                        pm.put("paymentStatus", pay.getPaymentStatus());
                        pm.put("paymentMethod", pay.getPaymentMethod());
                        row.put("payment", pm);
                    });
            return row;
        }).toList();
    }

    @PostMapping("/brand-campaigns/contracts/{contractId}/sign")
    public Map<String, Object> signBrandCollabContract(@PathVariable("contractId") Long contractId, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        if (platformContractService == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Contract service unavailable.");
        }
        return platformContractService.updateStatus(user, contractId, "ACCEPTED");
    }

    @PostMapping("/brand-campaigns/{campaignId}/pitch")
    public Map<String, Object> pitchBrandCampaign(
            @PathVariable("campaignId") Long campaignId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        Campaign campaign = campaignRepo.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand campaign not found."));
        Optional<BrandCampaignPitch> existingPitchOpt = brandPitchRepo
                .findFirstByCampaignIdAndApplicantUserIdOrderByIdDesc(campaignId, user.getId());
        if (existingPitchOpt.isPresent() && !"DECLINED".equalsIgnoreCase(existingPitchOpt.get().getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already pitched for this brand campaign.");
        }
        if (planGuardService != null && (user.getRole() == UserRole.ACTOR || user.getRole() == UserRole.INFLUENCER)) {
            planGuardService.requireProjectApplicationSlot(user);
        }

        BrandCampaignPitch pitch = existingPitchOpt.orElseGet(BrandCampaignPitch::new);
        pitch.setBrandId(campaign.getBrandId());
        pitch.setCampaignId(campaign.getId());
        pitch.setCampaignTitle(campaign.getTitle());
        pitch.setApplicantUserId(user.getId());
        String name = user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getEmail();
        pitch.setApplicantName(name);
        pitch.setApplicantEmail(user.getEmail());
        pitch.setApplicantRole(user.getRole().name());
        pitch.setPortfolioUrl(String.valueOf(body.getOrDefault("portfolioUrl", body.getOrDefault("sampleVideoUrl", ""))).trim());
        java.math.BigDecimal resolvedQuote = java.math.BigDecimal.ZERO;
        for (String key : List.of("quoteAmount", "proposedQuote", "proposedQuoteInr", "quoteInr", "proposedFeeInr")) {
            Object raw = body.get(key);
            if (raw == null || String.valueOf(raw).isBlank()) continue;
            try {
                java.math.BigDecimal candidate = new java.math.BigDecimal(String.valueOf(raw).replace(",", "").trim());
                if (candidate.compareTo(java.math.BigDecimal.ZERO) > 0) {
                    resolvedQuote = candidate;
                    break;
                }
            } catch (Exception ignored) {}
        }
        if (resolvedQuote.compareTo(java.math.BigDecimal.ZERO) <= 0
                && campaign.getBudgetPerTalent() != null
                && campaign.getBudgetPerTalent().compareTo(java.math.BigDecimal.ZERO) > 0) {
            resolvedQuote = campaign.getBudgetPerTalent();
        }
        pitch.setQuoteInr(resolvedQuote);
        String msg = String.valueOf(body.getOrDefault("pitchMessage", body.getOrDefault("message", body.getOrDefault("conceptPitch", "")))).trim();
        pitch.setPitchMessage(msg);
        pitch.setStatus("SUBMITTED");
        pitch.setCreatedAt(LocalDateTime.now());
        BrandCampaignPitch saved = brandPitchRepo.save(pitch);

        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.syncPromoPostRequestFromPitch(saved, campaign, null);
        }

        com.talentplatform.brand.model.Notification note = new com.talentplatform.brand.model.Notification();
        note.setBrandId(campaign.getBrandId());
        note.setType("APPLICANT_PITCH");
        note.setMessage(name + " (" + user.getRole().name() + ") pitched for \"" + campaign.getTitle() + "\" with quote ₹" + saved.getQuoteInr().toPlainString() + ".");
        note.setRead(false);
        brandNotificationRepo.save(note);

        return Map.of("ok", true, "pitchId", saved.getId(), "message", "Pitch sent to Brand Applicant Inbox!");
    }

    @PostMapping("/brand-campaigns/{campaignId}/interest")
    public Map<String, Object> showBrandCampaignInterest(@PathVariable("campaignId") Long campaignId, HttpServletRequest request) {
        UserAccount prof = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        Campaign campaign = campaignRepo.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand campaign not found."));
        com.talentplatform.brand.model.Notification note = new com.talentplatform.brand.model.Notification();
        note.setBrandId(campaign.getBrandId());
        note.setType("CREATOR_INTEREST");
        String profName = prof.getFullName() != null && !prof.getFullName().isBlank() ? prof.getFullName() : prof.getEmail();
        note.setMessage(profName + " (" + prof.getEmail() + ") showed interest in your campaign \"" + campaign.getTitle() + "\".");
        note.setRead(false);
        brandNotificationRepo.save(note);
        return Map.of("ok", true, "message", "Interest sent to brand!");
    }

    private UserAccount requireNonVendorShowcaseUser(HttpServletRequest request) {
        UserAccount caller = sessionAuthService.requireUser(request);
        if (caller.getRole() == UserRole.VENDOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Casting Studio and Production House showcases are disabled for Vendors."
            );
        }
        return caller;
    }

    private UserAccount requireCastingStudioShowcaseUser(HttpServletRequest request) {
        UserAccount caller = requireNonVendorShowcaseUser(request);
        if (caller.getRole() == UserRole.EVENT_MANAGEMENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Casting Studios & Reels workflow is disabled for Event Management. Please coordinate with Production Companies."
            );
        }
        return caller;
    }

    /**
     * Exposes approved Casting Company profiles, their uploaded Movies & Reels, portfolio photos,
     * and active casting requirements to Professionals (disabled for Vendors and Event Management).
     */
    @GetMapping("/casting-studios")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listApprovedCastingStudios(HttpServletRequest request) {
        requireCastingStudioShowcaseUser(request);

        Map<String, Long> castingUserIdsByEmail = userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.CASTING)).stream()
                .filter(u -> u.getEmail() != null)
                .collect(Collectors.toMap(u -> u.getEmail().trim().toLowerCase(Locale.ROOT), UserAccount::getId, (a, b) -> a));

        Map<Long, List<CastingProject>> activeProjectsByCompany = projectRepo.findByStatusIgnoreCaseOrderByPostedDateDescIdDesc("ACTIVE").stream()
                .collect(Collectors.groupingBy(CastingProject::getCompanyId, LinkedHashMap::new, Collectors.toList()));

        return companyRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(this::isApprovedActiveCompany)
                .map(c -> toStudioProfileMap(
                        c,
                        castingUserIdsByEmail.get(c.getCompanyEmail() == null ? "" : c.getCompanyEmail().trim().toLowerCase(Locale.ROOT)),
                        activeProjectsByCompany.getOrDefault(c.getId(), List.of())
                ))
                .toList();
    }

    @GetMapping("/casting-studios/{companyId}")
    @Transactional(readOnly = true)
    public Map<String, Object> getCastingStudioProfile(@PathVariable("companyId") Long companyId, HttpServletRequest request) {
        requireCastingStudioShowcaseUser(request);
        CastingCompany company = companyRepo.findById(companyId)
                .filter(this::isApprovedActiveCompany)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting studio profile not found."));

        Long userId = company.getCompanyEmail() == null ? null : userAccountRepo
                .findByEmailAndRole(company.getCompanyEmail().trim().toLowerCase(Locale.ROOT), UserRole.CASTING)
                .map(UserAccount::getId)
                .orElse(null);

        List<CastingProject> activeProjects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()).stream()
                .filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus()))
                .toList();

        return toStudioProfileMap(company, userId, activeProjects);
    }

    private boolean isApprovedActiveCompany(CastingCompany c) {
        return c != null
                && "Approved".equalsIgnoreCase(c.getAccountStatus())
                && !"Suspended".equalsIgnoreCase(c.getAccountSuspension());
    }

    @GetMapping("/production-companies")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listApprovedProductionCompanies(HttpServletRequest request) {
        requireNonVendorShowcaseUser(request);
        if (productionHouseRepo == null) return List.of();
        return productionHouseRepo.findAllByOrderBySubmittedAtDescIdDesc().stream()
                .filter(this::isApprovedActiveProductionHouse)
                .map(ph -> {
                    List<com.example.demo.model.ProductionProject> projects = productionProjectRepo != null
                            ? productionProjectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId())
                            : List.of();
                    return toProductionCompanyProfileMap(ph, projects);
                })
                .toList();
    }

    @GetMapping("/production-companies/{companyId}")
    @Transactional(readOnly = true)
    public Map<String, Object> getProductionCompanyProfile(@PathVariable("companyId") Long companyId, HttpServletRequest request) {
        requireNonVendorShowcaseUser(request);
        if (productionHouseRepo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Production company directory unavailable.");
        }
        com.example.demo.model.ProductionHouse ph = productionHouseRepo.findById(companyId)
                .filter(this::isApprovedActiveProductionHouse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production company profile not found."));
        List<com.example.demo.model.ProductionProject> projects = productionProjectRepo != null
                ? productionProjectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId())
                : List.of();
        return toProductionCompanyProfileMap(ph, projects);
    }

    private boolean isApprovedActiveProductionHouse(com.example.demo.model.ProductionHouse ph) {
        return ph != null
                && "APPROVED".equalsIgnoreCase(ph.getVerificationStatus())
                && !ph.isSuspended();
    }

    private Map<String, Object> toProductionCompanyProfileMap(
            com.example.demo.model.ProductionHouse ph,
            List<com.example.demo.model.ProductionProject> projects
    ) {
        List<Map<String, Object>> moviesAndReels = mediaJsonHelper.parseVideos(ph.getShowreelVideosJson());
        List<String> posters = projects.stream()
                .map(com.example.demo.model.ProductionProject::getPosterUrl)
                .filter(url -> url != null && !url.isBlank())
                .toList();
        List<Map<String, Object>> mappedProjects = projects.stream().map(p -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", "pp-" + p.getId());
            item.put("sourceType", "PRODUCTION_HOUSE");
            item.put("backendProjectId", p.getId());
            item.put("title", p.getProjectTitle());
            item.put("projectType", p.getProjectType() != null ? p.getProjectType() : "Feature Film");
            item.put("company", ph.getCompanyName());
            item.put("location", ph.getCity() != null ? ph.getCity() : "India");
            item.put("language", p.getProjectLanguage() != null ? p.getProjectLanguage() : "Hindi");
            item.put("targetGender", p.getGenre() != null ? p.getGenre() : "Drama");
            item.put("ageRange", p.getProductionStage() != null ? p.getProductionStage() : "In Production");
            item.put("budget", p.getTotalEstimatedBudget() != null && p.getTotalEstimatedBudget().compareTo(java.math.BigDecimal.ZERO) > 0
                    ? "₹" + p.getTotalEstimatedBudget().toPlainString() : "Production Project");
            item.put("description", p.getLogline() != null && !p.getLogline().isBlank()
                    ? p.getLogline() : (p.getProjectDetails() != null ? p.getProjectDetails() : ""));
            return item;
        }).toList();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ph.getId());
        m.put("companyId", ph.getId());
        m.put("productionHouseId", ph.getId());
        m.put("userId", ph.getUserAccount() != null ? ph.getUserAccount().getId() : null);
        m.put("companyName", ph.getCompanyName());
        m.put("organizationType", ph.getCompanyType() != null ? ph.getCompanyType() : "Production Company");
        m.put("requesterTypeLabel", "Production Company");
        m.put("verifiedBadgeText", "Verified Production Company");
        m.put("representativeName", ph.getContactPersonName());
        m.put("city", ph.getCity());
        m.put("state", ph.getState());
        m.put("country", "India");
        m.put("companyAddress", ph.getRegisteredOfficeAddress() != null ? ph.getRegisteredOfficeAddress() : "");
        m.put("website", ph.getWebsiteUrl() != null ? ph.getWebsiteUrl() : "");
        m.put("companyEmail", ph.getOfficialEmail());
        m.put("contactNumber", ph.getPhoneNumber());
        m.put("companyLogoPath", ph.getLogoUrl() != null ? ph.getLogoUrl() : "");
        m.put("companyDescription", ph.getDescription() != null ? ph.getDescription() : "");
        m.put("yearEstablished", ph.getYearEstablished());
        m.put("verifiedBadge", isApprovedActiveProductionHouse(ph));
        m.put("moviesAndReels", moviesAndReels);
        m.put("moviesCount", moviesAndReels.size());
        m.put("portfolioPhotos", posters);
        m.put("openRequirements", mappedProjects);
        m.put("openRequirementsCount", mappedProjects.size());
        return m;
    }

    private Map<String, Object> toStudioProfileMap(CastingCompany studio, Long userId, List<CastingProject> activeProjects) {
        List<Map<String, Object>> moviesAndReels = mediaJsonHelper.parseVideos(studio.getShowreelVideosJson());
        List<String> portfolioPhotos = mediaJsonHelper.parsePhotos(studio.getPortfolioPhotosJson());
        List<Map<String, Object>> requirements = activeProjects.stream()
                .map(p -> toCastingOpportunityMap(p, studio, moviesAndReels.size()))
                .toList();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", studio.getId());
        m.put("companyId", studio.getId());
        m.put("userId", userId);
        m.put("companyName", studio.getCompanyName());
        m.put("organizationType", studio.getOrganizationType() != null ? studio.getOrganizationType() : "Casting Production");
        m.put("representativeName", studio.getRepresentativeName());
        m.put("city", studio.getCity());
        m.put("state", studio.getState());
        m.put("country", studio.getCountry());
        m.put("companyAddress", studio.getCompanyAddress() != null ? studio.getCompanyAddress() : "");
        m.put("website", studio.getWebsite() != null ? studio.getWebsite() : "");
        m.put("companyEmail", studio.getCompanyEmail());
        m.put("contactNumber", studio.getContactNumber());
        m.put("companyLogoPath", studio.getCompanyLogoPath() != null ? studio.getCompanyLogoPath() : "");
        m.put("companyDescription", studio.getCompanyDescription() != null ? studio.getCompanyDescription() : "");
        m.put("talentSought", studio.getTalentSought() != null ? studio.getTalentSought() : "");
        m.put("projectTypesInterest", studio.getProjectTypesInterest() != null ? studio.getProjectTypesInterest() : "");
        m.put("yearEstablished", studio.getYearEstablished());
        m.put("verifiedBadge", studio.isVerifiedBadge());
        m.put("followersCount", studio.getFollowersCount());
        m.put("activePassName", studio.getActivePassName() != null ? studio.getActivePassName() : "");
        m.put("moviesAndReels", moviesAndReels);
        m.put("moviesCount", moviesAndReels.size());
        m.put("portfolioPhotos", portfolioPhotos);
        m.put("openRequirements", requirements);
        m.put("openRequirementsCount", requirements.size());
        return m;
    }

    private Map<String, Object> toCastingOpportunityMap(CastingProject p, CastingCompany studio) {
        int moviesCount = mediaJsonHelper.parseVideos(studio.getShowreelVideosJson()).size();
        return toCastingOpportunityMap(p, studio, moviesCount);
    }

    private Map<String, Object> toCastingOpportunityMap(CastingProject p, CastingCompany studio, int studioMoviesCount) {
        String companyTitle = (p.getCastingCompanyName() != null && !p.getCastingCompanyName().isBlank())
                ? p.getCastingCompanyName()
                : studio.getCompanyName();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", "cp-" + p.getId());
        item.put("sourceType", "CASTING");
        item.put("backendProjectId", p.getId());
        item.put("title", p.getProjectTitle());
        item.put("projectType", p.getProjectType() != null ? p.getProjectType() : "Casting Call");
        item.put("productionHouseName", p.getProductionHouseName() != null ? p.getProductionHouseName() : companyTitle);
        item.put("company", companyTitle);
        item.put("companyId", studio.getId());
        item.put("companyLogoPath", studio.getCompanyLogoPath() != null ? studio.getCompanyLogoPath() : "");
        item.put("studioMoviesCount", studioMoviesCount);
        item.put("companyVerified", studio.isVerifiedBadge());
        item.put("location", p.getLocation() != null && !p.getLocation().isBlank() ? p.getLocation() : studio.getCity());
        item.put("language", p.getProjectLanguage() != null ? p.getProjectLanguage() : "Hindi");
        item.put("projectStage", p.getProjectStage() != null ? p.getProjectStage() : "Casting Open");
        item.put("category", p.getTargetCategory() != null ? p.getTargetCategory() : "Actor");
        item.put("targetGender", p.getTargetGender() != null ? p.getTargetGender() : "Any");
        item.put("ageRange", p.getAgeMin() + " - " + p.getAgeMax() + " yrs");
        item.put("experienceLevel", p.getExperienceLevel() != null ? p.getExperienceLevel() : "Both");
        item.put("artistsRequiredCount", p.getArtistsRequiredCount() != null ? p.getArtistsRequiredCount() : 1);
        item.put("budget", p.getBudget() != null && !p.getBudget().isBlank() ? p.getBudget() : (p.getPaymentType() != null ? p.getPaymentType() : "Paid"));
        item.put("paymentType", p.getPaymentType() != null ? p.getPaymentType() : "Paid");
        item.put("paymentBasis", p.getPaymentBasis() != null ? p.getPaymentBasis() : "Per project");
        item.put("postedAt", p.getPostedDate() != null ? p.getPostedDate().toString() : "Active");
        item.put("createdAt", p.getPostedDate() != null ? p.getPostedDate().atStartOfDay().toString() : "");
        item.put("lastDateToApply", p.getLastDateToApply() != null ? p.getLastDateToApply().toString() : (p.getExpiryDate() != null ? p.getExpiryDate().toString() : ""));
        item.put("description", p.getProjectDetails());
        item.put("roleDescription", p.getRoleDescription() != null ? p.getRoleDescription() : "");
        item.put("roleName", p.getCharacterName() != null && !p.getCharacterName().isBlank() ? p.getCharacterName() : p.getTargetCategory());
        item.put("auditionType", p.getAuditionType() != null ? p.getAuditionType() : "Online");
        item.put("auditionLocation", p.getAuditionLocation() != null ? p.getAuditionLocation() : "");
        item.put("auditionDate", p.getAuditionDate() != null ? p.getAuditionDate().toString() : "");
        item.put("auditionProcess", p.getAuditionProcess() != null ? p.getAuditionProcess() : "");
        item.put("auditionInstructions", p.getAuditionInstructions() != null ? p.getAuditionInstructions() : "");
        item.put("auditionScript", p.getAuditionScript() != null ? p.getAuditionScript() : "");
        item.put("castingDirectorName", p.getCastingDirectorName() != null ? p.getCastingDirectorName() : studio.getRepresentativeName());
        item.put("contactEmail", p.getContactEmail() != null ? p.getContactEmail() : studio.getCompanyEmail());
        item.put("contactNumber", p.getContactNumber() != null ? p.getContactNumber() : studio.getContactNumber());
        item.put("websiteOrSocialLinks", p.getWebsiteOrSocialLinks() != null ? p.getWebsiteOrSocialLinks() : "");
        item.put("projectPosterPath", p.getProjectPosterPath() != null ? p.getProjectPosterPath() : "");
        item.put("onlineAuditionEnabled", p.isOnlineAuditionEnabled());
        item.put("promoted", p.isPromoted());
        item.put("tags", p.getTags() != null ? p.getTags() : "");
        return item;
    }

    private Map<String, Object> toActingRequirementOpportunityMap(ActingRequirement req, CastingCompany studio) {
        CastingProject p = req.getProject();
        String companyTitle = (p.getCastingCompanyName() != null && !p.getCastingCompanyName().isBlank())
                ? p.getCastingCompanyName()
                : studio.getCompanyName();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", "ar-" + req.getId());
        item.put("sourceType", "ACTING_REQUIREMENT");
        item.put("actingRequirementId", req.getId());
        item.put("backendProjectId", p.getId());
        item.put("projectTitle", p.getProjectTitle());
        item.put("title", p.getProjectTitle() + " — " + req.getCharacterName());
        item.put("projectType", p.getProjectType() != null ? p.getProjectType() : "Movie Project");
        item.put("genre", p.getGenre() != null ? p.getGenre() : p.getProjectType());
        item.put("productionHouseName", p.getProductionHouseName() != null ? p.getProductionHouseName() : companyTitle);
        item.put("company", companyTitle);
        item.put("companyId", studio.getId());
        item.put("companyLogoPath", studio.getCompanyLogoPath() != null ? studio.getCompanyLogoPath() : "");
        item.put("companyVerified", studio.isVerifiedBadge());
        item.put("location", req.getLocation() != null && !req.getLocation().isBlank() ? req.getLocation() : studio.getCity());
        item.put("language", req.getLanguage() != null ? req.getLanguage() : "Hindi");
        item.put("category", "Acting Role");
        item.put("roleName", req.getCharacterName());
        item.put("characterName", req.getCharacterName());
        item.put("targetGender", req.getGenderPreference() != null ? req.getGenderPreference() : "Any");
        item.put("ageRange", req.getAgeMin() + " - " + req.getAgeMax() + " yrs");
        item.put("ageMin", req.getAgeMin());
        item.put("ageMax", req.getAgeMax());
        item.put("experienceLevel", req.getActingExperience() != null ? req.getActingExperience() : "Any");
        item.put("requiredSkills", req.getRequiredSkills() != null ? req.getRequiredSkills() : "");
        item.put("artistsRequiredCount", req.getArtistsRequiredCount());
        item.put("remunerationNumeric", req.getRemuneration() != null ? req.getRemuneration() : 0);
        item.put("budget", req.getRemuneration() != null ? "₹" + req.getRemuneration().toPlainString() + " (" + req.getRemunerationBasis() + ")" : "Negotiable");
        item.put("lastDateToApply", req.getApplicationDeadline() != null ? req.getApplicationDeadline().toString() : "");
        item.put("description", req.getDescription() != null && !req.getDescription().isBlank() ? req.getDescription() : p.getProjectDetails());
        item.put("referenceMaterials", mediaJsonHelper.parsePhotos(req.getReferenceMaterialPathsJson()));
        item.put("projectPosterPath", p.getProjectPosterPath() != null ? p.getProjectPosterPath() : "");
        item.put("postedAt", req.getCreatedAt() != null ? req.getCreatedAt().toLocalDate().toString() : "Active");
        item.put("createdAt", req.getCreatedAt() != null ? req.getCreatedAt().toString() : "");
        return item;
    }

    /**
     * Returns all casting applications for the authenticated Professional.
     */
    @GetMapping("/professional/applications")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProfessionalApplications(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String email = me.getEmail() != null ? me.getEmail().trim() : "";
        List<Long> artistIds = email.isEmpty() ? List.of()
                : artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream().map(ArtistProfile::getId).toList();
        if (artistIds.isEmpty()) {
            return List.of();
        }

        Map<Long, CastingProject> projectsById = projectRepo.findAll().stream()
                .collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> companiesById = companyRepo.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));

        return artistIds.stream()
                .flatMap(aid -> applicationRepo.findByArtistIdOrderByAppliedAtDesc(aid).stream())
                .sorted(Comparator.comparing(ProjectApplication::getAppliedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(app -> {
                    CastingProject project = projectsById.get(app.getProjectId());
                    CastingCompany studio = project != null ? companiesById.get(project.getCompanyId()) : null;
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("applicationId", app.getId());
                    row.put("backendProjectId", app.getProjectId());
                    row.put("actingRequirementId", app.getActingRequirementId());
                    row.put("title", project != null ? project.getProjectTitle() : app.getRoleName());
                    row.put("companyId", studio != null ? studio.getId() : null);
                    row.put("company", studio != null ? studio.getCompanyName() : "Casting Studio");
                    row.put("projectPosterPath", project != null && project.getProjectPosterPath() != null ? project.getProjectPosterPath() : "");
                    row.put("location", project != null && project.getLocation() != null ? project.getLocation() : "India");
                    row.put("category", project != null ? project.getTargetCategory() : "Acting");
                    row.put("roleName", app.getRoleName());
                    row.put("status", app.getStatus());
                    row.put("coverMessage", app.getCoverMessage() != null ? app.getCoverMessage() : "");
                    row.put("portfolioUrl", app.getPortfolioUrl() != null ? app.getPortfolioUrl() : "");
                    row.put("auditionVideoUrl", app.getAuditionVideoUrl() != null ? app.getAuditionVideoUrl() : "");
                    row.put("projectType", project != null && project.getProjectType() != null ? project.getProjectType() : "Feature Film");
                    row.put("projectStatus", project != null && project.getStatus() != null ? project.getStatus() : "ACTIVE");
                    row.put("projectStage", project != null && project.getProjectStage() != null ? project.getProjectStage() : "");
                    boolean completed = project != null && (
                            "COMPLETED".equalsIgnoreCase(project.getStatus())
                            || "Completed".equalsIgnoreCase(project.getProjectStage())
                            || "COMPLETED".equalsIgnoreCase(app.getStatus())
                    );
                    boolean eligible = completed && ("SELECTED".equalsIgnoreCase(app.getStatus()) || "COMPLETED".equalsIgnoreCase(app.getStatus()));
                    row.put("completed", completed);
                    row.put("reviewEligible", eligible);
                    row.put("auditionType", project != null ? project.getAuditionType() : "Online");
                    row.put("auditionDate", project != null && project.getAuditionDate() != null ? project.getAuditionDate().toString() : "");
                    row.put("appliedAt", app.getAppliedAt() != null ? app.getAppliedAt().toLocalDate().toString() : "Recently");
                    row.put("appliedAtDateTime", app.getAppliedAt() != null ? app.getAppliedAt().toString() : "");
                    row.put("updatedAt", app.getUpdatedAt() != null ? app.getUpdatedAt().toLocalDate().toString() : (app.getAppliedAt() != null ? app.getAppliedAt().toLocalDate().toString() : ""));
                    row.put("updatedAtDateTime", app.getUpdatedAt() != null ? app.getUpdatedAt().toString() : (app.getAppliedAt() != null ? app.getAppliedAt().toString() : ""));
                    return row;
                })
                .toList();
    }

    /**
     * Submits the authenticated Professional's application to a Casting Production project and notifies the studio.
     */
    @PostMapping("/professional/apply")
    @Transactional
    public ResponseEntity<?> applyToCastingProject(@RequestBody Map<String, Object> payload, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        Object projectIdRaw = payload.get("projectId");
        if (projectIdRaw == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "projectId is required."));
        }

        Long projectId = Long.valueOf(String.valueOf(projectIdRaw));
        CastingProject project = projectRepo.findById(projectId).orElse(null);
        if (project == null) {
            return ResponseEntity.notFound().build();
        }
        if (project.getSourceFaceRequestId() == null) {
            return ResponseEntity.status(HttpStatus.GONE)
                    .body(Map.of("error", "Non-Face-Request production house calls are no longer available for professionals."));
        }
        if (!"ACTIVE".equalsIgnoreCase(project.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "This casting call is currently paused or closed."));
        }

        CastingCompany company = companyRepo.findById(project.getCompanyId()).orElse(null);
        if (company == null || !"Approved".equalsIgnoreCase(company.getAccountStatus())
                || "Suspended".equalsIgnoreCase(company.getAccountSuspension())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Casting studio is pending verification approval."));
        }

        portalBridgeService.syncProfessionalProfiles(me);
        ArtistProfile artist = artistRepo.findByEmailIgnoreCase(me.getEmail()).orElseThrow();

        Long actingReqId = null;
        if (payload.get("actingRequirementId") != null && !String.valueOf(payload.get("actingRequirementId")).isBlank()) {
            actingReqId = Long.valueOf(String.valueOf(payload.get("actingRequirementId")));
        }

        Optional<ProjectApplication> existing = actingReqId != null
                ? applicationRepo.findByActingRequirementIdAndArtistId(actingReqId, artist.getId())
                : applicationRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(projectId, artist.getId());
        if (existing.isPresent() && !"WITHDRAWN".equalsIgnoreCase(existing.get().getStatus())) {
            return ResponseEntity.ok(Map.of(
                    "message", "Already applied to this casting call.",
                    "applicationId", existing.get().getId(),
                    "status", existing.get().getStatus()
            ));
        }

        if (planGuardService != null) {
            planGuardService.requireProjectApplicationSlot(me);
        }

        ProjectApplication app = existing.orElseGet(ProjectApplication::new);
        app.setProjectId(projectId);
        app.setActingRequirementId(actingReqId);
        app.setArtistId(artist.getId());
        String roleName = stringVal(payload.get("roleName"));
        if (roleName.isBlank() && actingReqId != null) {
            roleName = actingReqRepo.findById(actingReqId).map(ActingRequirement::getCharacterName).orElse("");
        }
        app.setRoleName(!roleName.isBlank() ? roleName : project.getTargetCategory());
        app.setStatus("APPLIED");
        app.setAppliedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());
        String subTitle = stringVal(payload.get("auditionSubmissionTitle"));
        String subVideo = stringVal(payload.get("auditionVideoUrl"));
        String coverMsg = stringVal(payload.get("coverMessage"));
        String portfolioUrl = stringVal(payload.get("portfolioUrl"));
        if (!coverMsg.isBlank()) app.setCoverMessage(coverMsg);
        if (!portfolioUrl.isBlank()) app.setPortfolioUrl(portfolioUrl);
        if (payload.get("additionalPhotos") instanceof Collection<?> rawPhotos) {
            List<String> photoUrls = rawPhotos.stream().map(String::valueOf).filter(s -> !s.isBlank()).toList();
            if (!photoUrls.isEmpty()) app.setAdditionalPhotoPathsJson(mediaJsonHelper.toPhotosJson(photoUrls));
        }
        app.setAuditionSubmissionTitle(!subTitle.isBlank() ? subTitle : (artist.isHasVideo() && artist.getVideoTitle() != null ? artist.getVideoTitle() : "Professional Application"));
        app.setAuditionVideoUrl(!subVideo.isBlank() ? subVideo : artist.getVideoUrl());
        ProjectApplication saved = applicationRepo.save(app);

        notificationService.notifyCompany(
                company.getId(),
                company.getCompanyEmail(),
                "New Talent Application: " + project.getProjectTitle(),
                artist.getFullName() + " (" + artist.getCategory() + ") applied for " + saved.getRoleName() + "."
        );
        notificationService.notifyActor(
                artist,
                "Application Submitted: " + project.getProjectTitle(),
                "Your application for '" + saved.getRoleName() + "' was sent to " + company.getCompanyName() + ".",
                "CASTING_APPLIED",
                saved.getId()
        );

        return ResponseEntity.ok(Map.of(
                "message", "Application submitted to " + company.getCompanyName(),
                "applicationId", saved.getId(),
                "status", saved.getStatus()
        ));
    }

    @PostMapping(value = "/professional/apply/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadApplicationMedia(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "kind", defaultValue = "photo") String kind,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "File is required."));
        }
        String folder = "video".equalsIgnoreCase(kind) ? "reels" : "projects";
        String url = fileStorage.store(file, folder);
        return ResponseEntity.ok(Map.of("url", url, "fileName", file.getOriginalFilename() != null ? file.getOriginalFilename() : "media"));
    }

    @PostMapping("/professional/applications/{applicationId}/withdraw")
    public ResponseEntity<?> withdrawApplication(@PathVariable("applicationId") Long applicationId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String email = me.getEmail() != null ? me.getEmail().trim() : "";
        List<Long> artistIds = email.isEmpty() ? List.of()
                : artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream().map(ArtistProfile::getId).toList();
        ProjectApplication app = applicationRepo.findById(applicationId).orElse(null);
        if (app == null || !artistIds.contains(app.getArtistId())) {
            return ResponseEntity.notFound().build();
        }
        if ("CONFIRMED".equalsIgnoreCase(app.getStatus()) || "CONTRACT_SIGNED".equalsIgnoreCase(app.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot withdraw after contract signing or confirmation."));
        }
        app.setStatus("WITHDRAWN");
        app.setUpdatedAt(LocalDateTime.now());
        applicationRepo.save(app);
        projectRepo.findById(app.getProjectId()).ifPresent(proj ->
                companyRepo.findById(proj.getCompanyId()).ifPresent(company ->
                        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                "Application Withdrawn: " + proj.getProjectTitle(),
                                me.getFullName() + " withdrew their application for '" + app.getRoleName() + "'.")));
        return ResponseEntity.ok(Map.of("applicationId", app.getId(), "status", "WITHDRAWN"));
    }

    /**
     * Allows the authenticated Professional to respond to an audition invitation from a Casting Production.
     */
    @PostMapping("/professional/invitations/{applicationId}/respond")
    public ResponseEntity<?> respondToInvitation(
            @PathVariable("applicationId") Long applicationId,
            @RequestBody Map<String, String> payload,
            HttpServletRequest request
    ) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String email = me.getEmail() != null ? me.getEmail().trim() : "";
        List<Long> artistIds = email.isEmpty() ? List.of()
                : artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream().map(ArtistProfile::getId).toList();
        ProjectApplication app = applicationRepo.findById(applicationId).orElse(null);
        if (app == null || !artistIds.contains(app.getArtistId())) {
            return ResponseEntity.notFound().build();
        }
        String status = payload.getOrDefault("status", "ACCEPTED").toUpperCase(Locale.ROOT);
        app.setStatus(status);
        applicationRepo.save(app);

        projectRepo.findById(app.getProjectId()).ifPresent(project ->
                companyRepo.findById(project.getCompanyId()).ifPresent(company ->
                        notificationService.notifyCompany(
                                company.getId(),
                                company.getCompanyEmail(),
                                "Invitation Response: " + project.getProjectTitle(),
                                me.getFullName() + " updated invitation status to " + status + " for " + app.getRoleName() + "."
                        )
                )
        );

        return ResponseEntity.ok(Map.of("applicationId", app.getId(), "status", app.getStatus()));
    }

    /**
     * Syncs the authenticated Professional's profile into ArtistProfile & TalentProfile.
     */
    @PostMapping("/professional/sync-profile")
    public ResponseEntity<?> syncProfessionalProfile(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        portalBridgeService.syncProfessionalProfiles(me);
        ArtistProfile artist = artistRepo.findByEmailIgnoreCase(me.getEmail()).orElse(null);
        return ResponseEntity.ok(Map.of(
                "artistId", artist != null ? artist.getId() : 0L,
                "fullName", me.getFullName()
        ));
    }

    /**
     * Cross-portal workflow metrics for Super Admin (Admin <-> Casting <-> Professionals).
     */
    @GetMapping("/admin/overview")
    public Map<String, Object> adminWorkflowOverview(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        List<CastingCompany> studios = companyRepo.findAll();
        long approvedStudios = studios.stream().filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus())).count();
        long pendingStudios = studios.stream().filter(c -> "Pending".equalsIgnoreCase(c.getAccountStatus())).count();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("professionalsCount", Math.max(artistRepo.count(), userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR, UserRole.INFLUENCER)).size()));
        summary.put("castingStudiosCount", studios.size());
        summary.put("approvedStudiosCount", approvedStudios);
        summary.put("pendingStudiosCount", pendingStudios);
        summary.put("activeProjectsCount", projectRepo.findByStatusIgnoreCaseOrderByPostedDateDescIdDesc("ACTIVE").size());
        summary.put("applicationsCount", applicationRepo.count());
        return summary;
    }

    private static String stringVal(Object obj) {
        return obj == null ? "" : String.valueOf(obj).trim();
    }
}
