package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandCampaignPitch;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
public class PublicBrandMediaKitController {

    private static final Pattern TRAILING_ID = Pattern.compile("-(\\d+)$");

    private final BrandProfileRepository brandRepo;
    private final BrandPromotionalVideoRepository videoRepo;
    private final CampaignRepository campaignRepo;
    private final BrandCampaignPitchRepository pitchRepo;
    private final NotificationRepository notifRepo;
    private final SessionAuthService sessionAuthService;

    public PublicBrandMediaKitController(
            BrandProfileRepository brandRepo,
            BrandPromotionalVideoRepository videoRepo,
            CampaignRepository campaignRepo,
            BrandCampaignPitchRepository pitchRepo,
            NotificationRepository notifRepo,
            SessionAuthService sessionAuthService
    ) {
        this.brandRepo = brandRepo;
        this.videoRepo = videoRepo;
        this.campaignRepo = campaignRepo;
        this.pitchRepo = pitchRepo;
        this.notifRepo = notifRepo;
        this.sessionAuthService = sessionAuthService;
    }

    @GetMapping("/api/public/brands/{slug}")
    public Map<String, Object> getPublicBrand(@PathVariable("slug") String slug) {
        BrandProfile brand = resolveBrandBySlug(slug);
        String computedSlug = buildSlug(brand);

        Map<String, Object> brandInfo = new LinkedHashMap<>();
        brandInfo.put("id", brand.getId());
        brandInfo.put("brandSlug", computedSlug);
        brandInfo.put("brandName", brand.getBrandName() != null ? brand.getBrandName() : "Brand Partner");
        brandInfo.put("logoUrl", brand.getLogoUrl());
        brandInfo.put("aboutCompany", brand.getAboutCompany());
        brandInfo.put("industryCategory", brand.getIndustryCategory());
        brandInfo.put("companyType", brand.getCompanyType());
        brandInfo.put("websiteUrl", brand.getWebsiteUrl());
        brandInfo.put("instagramHandle", brand.getInstagramHandle());
        brandInfo.put("billingState", brand.getBillingState());
        brandInfo.put("billingCountry", brand.getBillingCountry());
        brandInfo.put("verified", true);

        List<Map<String, Object>> videos = videoRepo.findByBrandIdOrderByCreatedAtDescIdDesc(brand.getId()).stream()
                .map(v -> {
                    Map<String, Object> vm = new LinkedHashMap<>();
                    vm.put("id", v.getId());
                    vm.put("title", v.getTitle());
                    vm.put("category", v.getCategory());
                    vm.put("description", v.getDescription());
                    vm.put("videoUrl", v.getVideoUrl());
                    vm.put("createdAt", v.getCreatedAt());
                    return vm;
                }).toList();

        List<Map<String, Object>> campaigns = campaignRepo.findByBrandId(brand.getId()).stream()
                .filter(c -> c.getStatus() == null || "ACTIVE".equalsIgnoreCase(c.getStatus()) || "LIVE".equalsIgnoreCase(c.getStatus()))
                .map(c -> {
                    Map<String, Object> cm = new LinkedHashMap<>();
                    cm.put("id", c.getId());
                    cm.put("title", c.getTitle());
                    cm.put("shootType", c.getShootType());
                    cm.put("professionalTypes", c.getProfessionalTypes());
                    cm.put("shootCity", c.getShootCity());
                    cm.put("startDate", c.getStartDate());
                    cm.put("endDate", c.getEndDate());
                    cm.put("budgetPerTalent", c.getBudgetPerTalent());
                    cm.put("deliverables", c.getDeliverables());
                    cm.put("brief", c.getBrief());
                    cm.put("contractDuration", c.getContractDuration());
                    return cm;
                }).toList();

        return Map.of("brand", brandInfo, "videos", videos, "campaigns", campaigns);
    }

    @PostMapping("/api/public/brands/{slug}/campaigns/{campaignId}/apply")
    public Map<String, Object> applyToCampaign(
            @PathVariable("slug") String slug,
            @PathVariable("campaignId") Long campaignId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount applicant = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        BrandProfile brand = resolveBrandBySlug(slug);
        Campaign campaign = campaignRepo.findById(campaignId)
                .filter(c -> brand.getId().equals(c.getBrandId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found for this brand."));

        String message = body.get("pitchMessage") == null ? "" : String.valueOf(body.get("pitchMessage")).trim();
        if (message.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a short collaboration pitch.");
        }
        BigDecimal quote = BigDecimal.ZERO;
        for (String key : java.util.List.of("quoteAmount", "proposedQuote", "proposedQuoteInr", "quoteInr", "proposedFeeInr")) {
            Object raw = body.get(key);
            if (raw == null || String.valueOf(raw).isBlank()) continue;
            try {
                BigDecimal candidate = new BigDecimal(String.valueOf(raw).replace(",", "").trim());
                if (candidate.compareTo(BigDecimal.ZERO) > 0) {
                    quote = candidate;
                    break;
                }
            } catch (Exception ignored) {}
        }
        if (quote.compareTo(BigDecimal.ZERO) <= 0
                && campaign.getBudgetPerTalent() != null
                && campaign.getBudgetPerTalent().compareTo(BigDecimal.ZERO) > 0) {
            quote = campaign.getBudgetPerTalent();
        }

        BrandCampaignPitch pitch = new BrandCampaignPitch();
        pitch.setBrandId(brand.getId());
        pitch.setCampaignId(campaign.getId());
        pitch.setCampaignTitle(campaign.getTitle());
        pitch.setApplicantUserId(applicant.getId());
        pitch.setApplicantName(applicant.getFullName());
        pitch.setApplicantEmail(applicant.getEmail());
        pitch.setApplicantRole(applicant.getRole() != null ? applicant.getRole().name() : "ACTOR");
        pitch.setPortfolioUrl(body.get("portfolioUrl") != null ? String.valueOf(body.get("portfolioUrl")).trim() : "");
        pitch.setQuoteInr(quote);
        pitch.setPitchMessage(message);
        pitch.setStatus("PENDING");
        BrandCampaignPitch saved = pitchRepo.save(pitch);

        Notification notif = new Notification();
        notif.setBrandId(brand.getId());
        notif.setType("PUBLIC_CAMPAIGN_APPLICATION");
        notif.setMessage(applicant.getFullName() + " applied via Public Media Kit to \"" + campaign.getTitle() + "\" (₹" + quote + ").");
        notif.setRead(false);
        notifRepo.save(notif);

        return Map.of(
                "applied", true,
                "pitchId", saved.getId(),
                "message", "Application sent to " + (brand.getBrandName() != null ? brand.getBrandName() : "Brand") + "'s Applicant Inbox!"
        );
    }

    private BrandProfile resolveBrandBySlug(String slug) {
        String clean = slug == null ? "" : slug.trim();
        if (clean.matches("^\\d+$")) {
            return brandRepo.findById(Long.valueOf(clean))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand profile not found."));
        }
        Matcher m = TRAILING_ID.matcher(clean);
        if (m.find()) {
            Long id = Long.valueOf(m.group(1));
            Optional<BrandProfile> byId = brandRepo.findById(id);
            if (byId.isPresent()) return byId.get();
        }
        return brandRepo.findAll().stream()
                .filter(b -> buildSlug(b).equalsIgnoreCase(clean))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand profile not found."));
    }

    public static String buildSlug(BrandProfile b) {
        String base = (b.getBrandName() == null || b.getBrandName().isBlank()) ? "brand" : b.getBrandName();
        String norm = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (norm.isEmpty()) norm = "brand";
        return norm + "-" + b.getId();
    }
}
