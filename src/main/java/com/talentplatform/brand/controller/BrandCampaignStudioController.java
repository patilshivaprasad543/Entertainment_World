package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandCampaignPitch;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.repository.BrandCampaignPitchRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.CampaignRepository;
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
import java.time.LocalDateTime;
import java.util.*;

@RestController
public class BrandCampaignStudioController {

    private static final long MAX_BG_BYTES = 5L * 1024L * 1024L;
    private static final Set<String> ALLOWED_IMAGE_EXT = Set.of(".jpg", ".jpeg", ".png", ".webp");

    private final CampaignRepository campaignRepository;
    private final BrandProfileRepository brandProfileRepository;
    private final BrandCampaignPitchRepository pitchRepository;
    private final SessionAuthService sessionAuthService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.ProfessionalAvailabilitySyncService availabilitySyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.PlatformContractService platformContractService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.PlatformContractRepository platformContractRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.PlatformPaymentService platformPaymentService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.PlatformPaymentRecordRepository platformPaymentRecordRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.BrandProfessionalContractService brandContractService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.CampaignPromotionSyncService campaignPromotionSyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.TalentProfileRepository talentProfileRepository;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public BrandCampaignStudioController(
            CampaignRepository campaignRepository,
            BrandProfileRepository brandProfileRepository,
            BrandCampaignPitchRepository pitchRepository,
            SessionAuthService sessionAuthService
    ) {
        this.campaignRepository = campaignRepository;
        this.brandProfileRepository = brandProfileRepository;
        this.pitchRepository = pitchRepository;
        this.sessionAuthService = sessionAuthService;
    }

    @PostMapping(value = "/api/v1/brand/campaigns/upload-bg", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadBackgroundImage(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.BRAND);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select an image file.");
        }
        if (file.getSize() > MAX_BG_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Background image must be 5MB or smaller.");
        }
        String orig = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase(Locale.ROOT) : "bg.jpg";
        String ext = orig.contains(".") ? orig.substring(orig.lastIndexOf('.')) : "";
        if (!ALLOWED_IMAGE_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPG, PNG, and WebP images are supported.");
        }
        String stored = UUID.randomUUID().toString().substring(0, 8) + "_" + orig.replaceAll("[^a-z0-9._-]", "_");
        try {
            Path dir = Paths.get(uploadDir, "campaign-backgrounds").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store background image.");
        }
        return Map.of("imageUrl", "/uploads/campaign-backgrounds/" + stored);
    }

    @PostMapping("/api/v1/brand/campaigns/studio")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> createStudioCampaign(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandProfile brand = resolveBrandProfile(brandUser);

        String title = str(body.get("title"));
        if (title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project Title is required.");
        }

        Campaign c = new Campaign();
        c.setBrandId(brand.getId());
        c.setTitle(title);
        c.setShootType(firstNonBlank(str(body.get("shootType")), "Brand Ad"));
        c.setProfessionalTypes(firstNonBlank(str(body.get("professionalTypes")), "Influencer / Creator"));
        c.setDeliverables(firstNonBlank(str(body.get("deliverables")), "1 Reel + 2 Stories"));
        c.setBudgetPerTalent(parseDecimal(body.get("budgetPerTalent")));
        c.setLocation(firstNonBlank(str(body.get("location")), "Remote"));
        c.setShootCity(firstNonBlank(str(body.get("shootCity")), c.getLocation()));
        c.setStartDate(str(body.get("startDate")));
        c.setEndDate(str(body.get("endDate")));
        c.setBrief(str(body.get("brief")));
        c.setLocationPinUrl(trimToNull(str(body.get("locationPinUrl"))));
        c.setCallSheetNotes(trimToNull(str(body.get("callSheetNotes"))));
        c.setProductShippingRequired(Boolean.parseBoolean(String.valueOf(body.getOrDefault("productShippingRequired", false))));

        c.setBackgroundImageUrl(trimToNull(str(body.get("backgroundImageUrl"))));
        c.setBackgroundAttachment(firstNonBlank(str(body.get("backgroundAttachment")), "scroll"));
        c.setOverlayDarkness(firstNonBlank(str(body.get("overlayDarkness")), "dark85"));
        c.setBackgroundType(firstNonBlank(str(body.get("backgroundType")), "gradient"));
        c.setBackgroundValue(trimToNull(str(body.get("backgroundValue"))));
        c.setOverlayOpacity(parseBoundedInt(body.get("overlayOpacity"), 55, 0, 80));
        c.setLayoutTemplate(firstNonBlank(str(body.get("layoutTemplate")), "editorial"));
        c.setTextTheme(firstNonBlank(str(body.get("textTheme")), "auto"));
        c.setBackgroundPosition(firstNonBlank(str(body.get("backgroundPosition")), "center"));
        c.setBackgroundZoom(parseBoundedInt(body.get("backgroundZoom"), 100, 100, 160));
        c.setExecutionMode(firstNonBlank(str(body.get("executionMode")), "Creator Sends Video (Remote / UGC)"));
        c.setExecutionModeCustom(trimToNull(str(body.get("executionModeCustom"))));
        c.setIncludeLocationPin(Boolean.parseBoolean(String.valueOf(body.getOrDefault("includeLocationPin", false))));
        c.setRequireVideoSubmission(Boolean.parseBoolean(String.valueOf(body.getOrDefault("requireVideoSubmission", false))));
        c.setVideoAspectRatio(trimToNull(str(body.get("videoAspectRatio"))));
        c.setVideoMaxDuration(trimToNull(str(body.get("videoMaxDuration"))));
        c.setVideoScriptBrief(trimToNull(str(body.get("videoScriptBrief"))));
        String rawTg = str(body.get("targetGender"));
        c.setTargetGender(rawTg.isBlank() ? Campaign.inferEffectiveTargetGender(c) : Campaign.normalizeTargetGender(rawTg));
        c.setStatus("LIVE");
        c.setPublishedAt(LocalDateTime.now());

        return toCardMap(campaignRepository.save(c), false);
    }

    @GetMapping("/api/v1/brand/campaigns/studio")
    public List<Map<String, Object>> listBrandStudioCampaigns(HttpServletRequest request) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandProfile brand = resolveBrandProfile(brandUser);
        return campaignRepository.findByBrandId(brand.getId()).stream()
                .sorted(Comparator.comparing(Campaign::getId).reversed())
                .map(c -> toCardMap(c, true))
                .toList();
    }

    @GetMapping("/api/public/brand-campaigns/feed")
    public List<Map<String, Object>> publicCampaignFeed(HttpServletRequest request) {
        UserAccount viewer = sessionAuthService.getCurrentUser(request).orElse(null);
        boolean filterByGender = viewer != null && (viewer.getRole() == UserRole.ACTOR
                || viewer.getRole() == UserRole.INFLUENCER || viewer.getRole() == UserRole.USER);
        String viewerGender = filterByGender ? resolveUserGender(viewer) : null;
        return campaignRepository.findAll().stream()
                .filter(c -> "LIVE".equalsIgnoreCase(c.getStatus())
                        || "PUBLISHED".equalsIgnoreCase(c.getStatus())
                        || "ACTIVE".equalsIgnoreCase(c.getStatus())
                        || "ACCEPTING_APPLICATIONS".equalsIgnoreCase(c.getStatus()))
                .filter(c -> !filterByGender || Campaign.matchesProfessionalGender(Campaign.inferEffectiveTargetGender(c), viewerGender))
                .sorted(Comparator.comparing(Campaign::getId).reversed())
                .map(c -> toCardMap(c, false))
                .toList();
    }

    @PostMapping("/api/brand-campaigns/{campaignId}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> applyToCampaign(
            @PathVariable("campaignId") Long campaignId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount applicant = sessionAuthService.getCurrentUser(request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to apply."));
        Campaign c = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        String reqGender = Campaign.inferEffectiveTargetGender(c);
        if (!Campaign.matchesProfessionalGender(reqGender, resolveUserGender(applicant))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "This campaign is only open to " + formatGenderLabel(reqGender) + " professionals.");
        }

        Optional<BrandCampaignPitch> existingOpt = pitchRepository
                .findFirstByCampaignIdAndApplicantUserIdOrderByIdDesc(campaignId, applicant.getId());
        if (existingOpt.isPresent() && !"DECLINED".equalsIgnoreCase(str(existingOpt.get().getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this campaign.");
        }

        BrandCampaignPitch pitch = existingOpt.orElseGet(BrandCampaignPitch::new);
        pitch.setBrandId(c.getBrandId());
        pitch.setCampaignId(c.getId());
        pitch.setCampaignTitle(c.getTitle());
        pitch.setApplicantUserId(applicant.getId());
        pitch.setApplicantName(firstNonBlank(applicant.getOrganizationName(), applicant.getFullName(), applicant.getEmail()));
        pitch.setApplicantEmail(applicant.getEmail());
        pitch.setApplicantRole(applicant.getRole() != null ? applicant.getRole().name() : "CREATOR");
        pitch.setPortfolioUrl(firstNonBlank(str(body.get("sampleVideoUrl")), str(body.get("portfolioUrl"))));
        pitch.setPitchMessage(firstNonBlank(str(body.get("conceptPitch")), str(body.get("pitchMessage")), str(body.get("message"))));
        BigDecimal submittedQuote = firstPositiveDecimal(
                body.get("quoteAmount"),
                body.get("proposedQuote"),
                body.get("proposedQuoteInr"),
                body.get("quoteInr"),
                body.get("proposedFeeInr")
        );
        BigDecimal campaignBudget = c.getBudgetPerTalent() != null ? c.getBudgetPerTalent() : BigDecimal.ZERO;
        pitch.setQuoteInr(submittedQuote != null ? submittedQuote : campaignBudget);
        pitch.setStatus("APPLIED");
        pitch.setCreatedAt(LocalDateTime.now());

        BrandCampaignPitch saved = pitchRepository.save(pitch);
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.syncPromoPostRequestFromPitch(saved, c, null);
            campaignPromotionSyncService.notifyBrandNewApplication(saved, c);
        }
        return toPitchMap(saved, c);
    }

    @GetMapping("/api/v1/brand/campaigns/{campaignId}/applicants")
    @Transactional
    public List<Map<String, Object>> listCampaignApplicants(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam(value = "tab", defaultValue = "ALL") String tab,
            HttpServletRequest request
    ) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandProfile brand = resolveBrandProfile(brandUser);
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (campaign.getBrandId() != null && !Objects.equals(campaign.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to view applicants for this campaign.");
        }
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.backfillMissingPitchesForCampaign(campaignId, brand.getId());
        }
        List<BrandCampaignPitch> all = pitchRepository.findByCampaignIdOrderByCreatedAtDesc(campaignId);
        return all.stream()
                .filter(p -> {
                    if ("SHORTLISTED".equalsIgnoreCase(tab)) return "SHORTLISTED".equalsIgnoreCase(p.getStatus());
                    if ("HIRED".equalsIgnoreCase(tab)) return "HIRED".equalsIgnoreCase(p.getStatus()) || "ACCEPTED".equalsIgnoreCase(p.getStatus());
                    if ("DECLINED".equalsIgnoreCase(tab)) return "DECLINED".equalsIgnoreCase(p.getStatus());
                    return true;
                })
                .map(p -> toPitchMap(p, campaign))
                .toList();
    }

    @PostMapping("/api/v1/brand/campaigns/pitches/{pitchId}/shortlist")
    @Transactional
    public Map<String, Object> shortlistApplicant(
            @PathVariable("pitchId") Long pitchId,
            HttpServletRequest request
    ) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandProfile brand = resolveBrandProfile(brandUser);
        BrandCampaignPitch pitch = pitchRepository.findById(pitchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Applicant pitch not found."));
        if (pitch.getBrandId() != null && !Objects.equals(pitch.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to modify this pitch.");
        }
        if ("HIRED".equalsIgnoreCase(pitch.getStatus()) || "ACCEPTED".equalsIgnoreCase(pitch.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Applicant has already been hired.");
        }
        if ("DECLINED".equalsIgnoreCase(pitch.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot shortlist a declined applicant.");
        }
        Campaign c = pitch.getCampaignId() != null ? campaignRepository.findById(pitch.getCampaignId()).orElse(null) : null;
        if ((pitch.getQuoteInr() == null || pitch.getQuoteInr().compareTo(BigDecimal.ZERO) <= 0)
                && c != null && c.getBudgetPerTalent() != null && c.getBudgetPerTalent().compareTo(BigDecimal.ZERO) > 0) {
            pitch.setQuoteInr(c.getBudgetPerTalent());
        }
        pitch.setStatus("SHORTLISTED");
        BrandCampaignPitch saved = pitchRepository.save(pitch);
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.syncPromoPostRequestFromPitch(saved, c, brandUser);
            campaignPromotionSyncService.notifyApplicantStatusChange(
                    saved,
                    "Shortlisted for Campaign!",
                    firstNonBlank(brand.getBrandName(), "A brand") + " shortlisted your application for \""
                            + firstNonBlank(saved.getCampaignTitle(), c != null ? c.getTitle() : null, "Brand Campaign") + "\".",
                    "BRAND_PROMO_POST_SHORTLISTED"
            );
        }
        return toPitchMap(saved, c);
    }

    @PostMapping("/api/v1/brand/campaigns/pitches/{pitchId}/decline")
    @Transactional
    public Map<String, Object> declineApplicant(
            @PathVariable("pitchId") Long pitchId,
            HttpServletRequest request
    ) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandProfile brand = resolveBrandProfile(brandUser);
        BrandCampaignPitch pitch = pitchRepository.findById(pitchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Applicant pitch not found."));
        if (pitch.getBrandId() != null && !Objects.equals(pitch.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to modify this pitch.");
        }
        if ("HIRED".equalsIgnoreCase(pitch.getStatus()) || "ACCEPTED".equalsIgnoreCase(pitch.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot decline an applicant who has already been hired.");
        }
        Campaign c = pitch.getCampaignId() != null ? campaignRepository.findById(pitch.getCampaignId()).orElse(null) : null;
        pitch.setStatus("DECLINED");
        BrandCampaignPitch saved = pitchRepository.save(pitch);
        if (campaignPromotionSyncService != null) {
            campaignPromotionSyncService.syncPromoPostRequestFromPitch(saved, c, brandUser);
            campaignPromotionSyncService.notifyApplicantStatusChange(
                    saved,
                    "Campaign Application Declined",
                    firstNonBlank(brand.getBrandName(), "A brand") + " declined your application for \""
                            + firstNonBlank(saved.getCampaignTitle(), c != null ? c.getTitle() : null, "Brand Campaign") + "\".",
                    "BRAND_PROMO_POST_DECLINED"
            );
        }
        return toPitchMap(saved, c);
    }

    @PostMapping("/api/v1/brand/campaigns/pitches/{pitchId}/hire")
    @Transactional
    public Map<String, Object> hireApplicant(
            @PathVariable("pitchId") Long pitchId,
            HttpServletRequest request
    ) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        BrandProfile brand = resolveBrandProfile(brandUser);
        BrandCampaignPitch pitch = pitchRepository.findById(pitchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Applicant pitch not found."));
        if (pitch.getBrandId() != null && !Objects.equals(pitch.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to modify this pitch.");
        }
        if ("DECLINED".equalsIgnoreCase(pitch.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot hire a declined applicant.");
        }
        Campaign c = pitch.getCampaignId() != null ? campaignRepository.findById(pitch.getCampaignId()).orElse(null) : null;
        if ((pitch.getQuoteInr() == null || pitch.getQuoteInr().compareTo(BigDecimal.ZERO) <= 0)
                && c != null && c.getBudgetPerTalent() != null && c.getBudgetPerTalent().compareTo(BigDecimal.ZERO) > 0) {
            pitch.setQuoteInr(c.getBudgetPerTalent());
        }
        pitch.setStatus("HIRED");
        BrandCampaignPitch saved = pitchRepository.save(pitch);
        if (availabilitySyncService != null && saved.getApplicantUserId() != null) {
            availabilitySyncService.syncForUserId(saved.getApplicantUserId());
        }

        BigDecimal agreed = resolveEffectiveQuote(saved, c);
        Map<String, Object> generatedAgreement = null;
        Map<String, Object> promoSync = Collections.emptyMap();
        if (saved.getApplicantUserId() != null) {
            if (brandContractService != null) {
                try {
                    generatedAgreement = brandContractService.ensureContractForAcceptedPitch(saved, c, brandUser);
                } catch (Exception ignored) {}
            }
            if (campaignPromotionSyncService != null) {
                promoSync = campaignPromotionSyncService.ensurePromotionRequestForHiredPitch(saved, c, brand, brandUser);
            }
            Long recId = saved.getCampaignId() != null ? saved.getCampaignId() : saved.getId();
            String title = saved.getCampaignTitle() != null ? saved.getCampaignTitle() : (c != null ? c.getTitle() : "Brand Campaign Collaboration");
            if (platformContractService != null && platformContractRepository != null) {
                boolean hasContract = platformContractRepository.findByPartyId(saved.getApplicantUserId()).stream()
                        .anyMatch(ct -> "BRAND_EVENT_COLLAB".equalsIgnoreCase(ct.getRelatedModule())
                                && Objects.equals(ct.getRelatedRecordId(), recId)
                                && ct.getFirstParty() != null && Objects.equals(ct.getFirstParty().getId(), brandUser.getId()));
                if (!hasContract) {
                    Map<String, Object> cPayload = new LinkedHashMap<>();
                    cPayload.put("secondPartyId", saved.getApplicantUserId());
                    cPayload.put("relatedModule", "BRAND_EVENT_COLLAB");
                    cPayload.put("relatedRecordId", recId);
                    cPayload.put("contractType", "BRAND_EVENT_COLLAB");
                    cPayload.put("serviceDetails", title);
                    cPayload.put("agreedAmount", agreed);
                    cPayload.put("termsAndConditions", "Brand Campaign Collaboration Agreement.");
                    cPayload.put("contractStatus", "SENT");
                    platformContractService.createContract(brandUser, cPayload);
                }
            }
        }

        Map<String, Object> out = toPitchMap(saved, c);
        if (generatedAgreement != null) {
            out.put("contractId", generatedAgreement.get("id"));
            out.put("contractCode", generatedAgreement.get("contractCode"));
        }
        if (promoSync != null && !promoSync.isEmpty()) {
            out.put("promotionRequestId", promoSync.get("promotionRequestId"));
            out.put("promotionRequestCode", promoSync.get("promotionRequestCode"));
        }
        if (c != null) {
            out.put("unlockedLocationPinUrl", c.getLocationPinUrl() != null ? c.getLocationPinUrl() : "");
            out.put("unlockedCallSheetNotes", c.getCallSheetNotes() != null ? c.getCallSheetNotes() : "");
            out.put("logisticsTriggered", c.isProductShippingRequired());
            out.put("videoPortalUnlocked", c.isRequireVideoSubmission() || String.valueOf(c.getExecutionMode()).contains("Video") || String.valueOf(c.getExecutionMode()).contains("Hybrid"));
        }
        return out;
    }

    private BrandProfile resolveBrandProfile(UserAccount user) {
        return brandProfileRepository.findByAccountEmailIgnoreCase(user.getEmail())
                .orElseGet(() -> {
                    BrandProfile bp = new BrandProfile();
                    bp.setAccountEmail(user.getEmail());
                    bp.setBrandName(firstNonBlank(user.getOrganizationName(), user.getFullName(), "Brand Partner"));
                    return brandProfileRepository.save(bp);
                });
    }

    private Map<String, Object> toCardMap(Campaign c, boolean includePrivate) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("title", c.getTitle());
        m.put("shootType", c.getShootType());
        m.put("professionalTypes", c.getProfessionalTypes());
        m.put("deliverables", c.getDeliverables());
        m.put("budgetPerTalent", c.getBudgetPerTalent());
        m.put("location", c.getLocation());
        m.put("startDate", c.getStartDate());
        m.put("endDate", c.getEndDate());
        m.put("brief", c.getBrief());
        m.put("status", c.getStatus());
        m.put("backgroundImageUrl", c.getBackgroundImageUrl() != null ? c.getBackgroundImageUrl() : "");
        m.put("backgroundAttachment", c.getBackgroundAttachment() != null ? c.getBackgroundAttachment() : "scroll");
        m.put("overlayDarkness", c.getOverlayDarkness() != null ? c.getOverlayDarkness() : "dark85");
        m.put("backgroundType", c.getBackgroundType() != null ? c.getBackgroundType() : "gradient");
        m.put("backgroundValue", c.getBackgroundValue() != null ? c.getBackgroundValue() : "");
        m.put("overlayOpacity", c.getOverlayOpacity() != null ? c.getOverlayOpacity() : 55);
        m.put("layoutTemplate", c.getLayoutTemplate() != null ? c.getLayoutTemplate() : "editorial");
        m.put("textTheme", c.getTextTheme() != null ? c.getTextTheme() : "auto");
        m.put("backgroundPosition", c.getBackgroundPosition() != null ? c.getBackgroundPosition() : "center");
        m.put("backgroundZoom", c.getBackgroundZoom() != null ? c.getBackgroundZoom() : 100);
        m.put("executionMode", c.getExecutionMode() != null ? c.getExecutionMode() : "Creator Sends Video (Remote / UGC)");
        m.put("executionModeCustom", c.getExecutionModeCustom() != null ? c.getExecutionModeCustom() : "");
        m.put("productShippingRequired", c.isProductShippingRequired());
        m.put("requireVideoSubmission", c.isRequireVideoSubmission());
        m.put("includeLocationPin", c.isIncludeLocationPin());
        m.put("videoAspectRatio", c.getVideoAspectRatio() != null ? c.getVideoAspectRatio() : "");
        m.put("videoMaxDuration", c.getVideoMaxDuration() != null ? c.getVideoMaxDuration() : "");
        m.put("videoScriptBrief", c.getVideoScriptBrief() != null ? c.getVideoScriptBrief() : "");
        m.put("targetGender", Campaign.inferEffectiveTargetGender(c));
        if (includePrivate) {
            m.put("locationPinUrl", c.getLocationPinUrl() != null ? c.getLocationPinUrl() : "");
            m.put("callSheetNotes", c.getCallSheetNotes() != null ? c.getCallSheetNotes() : "");
        }
        return m;
    }

    private Map<String, Object> toPitchMap(BrandCampaignPitch p, Campaign c) {
        BigDecimal campaignBudget = (c != null && c.getBudgetPerTalent() != null) ? c.getBudgetPerTalent() : BigDecimal.ZERO;
        BigDecimal effectiveQuote = resolveEffectiveQuote(p, c);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("campaignId", p.getCampaignId());
        m.put("campaignTitle", p.getCampaignTitle());
        m.put("applicantName", p.getApplicantName());
        m.put("applicantRole", p.getApplicantRole());
        m.put("portfolioUrl", p.getPortfolioUrl());
        m.put("pitchMessage", p.getPitchMessage());
        m.put("quoteInr", effectiveQuote);
        m.put("quoteAmount", effectiveQuote);
        m.put("campaignBudget", campaignBudget);
        m.put("status", p.getStatus());
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
        return m;
    }

    private static BigDecimal resolveEffectiveQuote(BrandCampaignPitch p, Campaign c) {
        if (p != null && p.getQuoteInr() != null && p.getQuoteInr().compareTo(BigDecimal.ZERO) > 0) {
            return p.getQuoteInr();
        }
        if (c != null && c.getBudgetPerTalent() != null && c.getBudgetPerTalent().compareTo(BigDecimal.ZERO) > 0) {
            return c.getBudgetPerTalent();
        }
        return BigDecimal.ZERO;
    }

    private static BigDecimal firstPositiveDecimal(Object... vals) {
        for (Object v : vals) {
            BigDecimal d = parseDecimal(v);
            if (d.compareTo(BigDecimal.ZERO) > 0) return d;
        }
        return null;
    }

    private String resolveUserGender(UserAccount user) {
        if (user == null) return "";
        if (user.getGender() != null && !user.getGender().isBlank()) return user.getGender().trim();
        if (talentProfileRepository != null && user.getEmail() != null && !user.getEmail().isBlank()) {
            return talentProfileRepository.findByAccountEmailIgnoreCase(user.getEmail().trim())
                    .map(tp -> tp.getGender() != null ? tp.getGender().trim() : "")
                    .orElse("");
        }
        return "";
    }

    private static String formatGenderLabel(String code) {
        if ("FEMALE".equals(code)) return "Female";
        if ("MALE".equals(code)) return "Male";
        if ("OTHER".equals(code)) return "Other / Non-Binary";
        return "All";
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String trimToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
    private static BigDecimal parseDecimal(Object v) {
        if (v == null) return BigDecimal.ZERO;
        try {
            String s = String.valueOf(v).replace(",", "").trim();
            return s.isEmpty() ? BigDecimal.ZERO : new BigDecimal(s);
        } catch (Exception e) { return BigDecimal.ZERO; }
    }
    private static int parseBoundedInt(Object v, int def, int min, int max) {
        if (v == null) return def;
        try {
            int n = Integer.parseInt(String.valueOf(v).trim());
            return Math.max(min, Math.min(max, n));
        } catch (Exception e) { return def; }
    }
}
