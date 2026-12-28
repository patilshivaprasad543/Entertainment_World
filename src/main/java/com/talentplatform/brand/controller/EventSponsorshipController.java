package com.talentplatform.brand.controller;

import com.example.demo.model.OrganizerProfile;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.OrganizerProfileRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromotionalVideo;
import com.talentplatform.brand.model.EventSponsorshipApplication;
import com.talentplatform.brand.model.EventSponsorshipOpportunity;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoRepository;
import com.talentplatform.brand.repository.EventSponsorshipApplicationRepository;
import com.talentplatform.brand.repository.EventSponsorshipOpportunityRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import com.talentplatform.brand.service.BrandFollowerNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
public class EventSponsorshipController {

    private static final List<String> STANDARD_TIERS = List.of(
            "Title Sponsor", "Gold Sponsor", "Booth Partner", "Product Barter"
    );

    private final EventSponsorshipOpportunityRepository opportunityRepository;
    private final EventSponsorshipApplicationRepository applicationRepository;
    private final SessionAuthService sessionAuthService;
    private final UserAccountRepository userAccountRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final BrandProfileRepository brandProfileRepository;
    private final BrandPromotionalVideoRepository videoRepository;
    private final VendorNotificationRepository vendorNotificationRepository;
    private final NotificationRepository brandNotificationRepository;
    private final BrandFollowerNotificationService followerNotificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.EventAgreementService eventAgreementService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public EventSponsorshipController(
            EventSponsorshipOpportunityRepository opportunityRepository,
            EventSponsorshipApplicationRepository applicationRepository,
            SessionAuthService sessionAuthService,
            UserAccountRepository userAccountRepository,
            OrganizerProfileRepository organizerProfileRepository,
            BrandProfileRepository brandProfileRepository,
            BrandPromotionalVideoRepository videoRepository,
            VendorNotificationRepository vendorNotificationRepository,
            NotificationRepository brandNotificationRepository,
            BrandFollowerNotificationService followerNotificationService
    ) {
        this.opportunityRepository = opportunityRepository;
        this.applicationRepository = applicationRepository;
        this.sessionAuthService = sessionAuthService;
        this.userAccountRepository = userAccountRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.brandProfileRepository = brandProfileRepository;
        this.videoRepository = videoRepository;
        this.vendorNotificationRepository = vendorNotificationRepository;
        this.brandNotificationRepository = brandNotificationRepository;
        this.followerNotificationService = followerNotificationService;
    }

    // ==================== EVENT MANAGEMENT ENDPOINTS ====================

    @GetMapping("/api/organizer/sponsorships/opportunities")
    public List<Map<String, Object>> listOrganizerOpportunities(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return findOpportunitiesForOrganizer(org).stream()
                .map(this::toOpportunityMap)
                .toList();
    }

    @PostMapping("/api/organizer/sponsorships/opportunities")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> createOpportunity(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        String orgEmail = resolveOrganizerEmail(org);
        String orgName = resolveOrganizerCompanyName(org);

        String eventTitle = str(body.get("eventTitle"));
        String category = firstNonBlank(str(body.get("category")), "Live Concert & Expo");
        String city = str(body.get("city"));
        String venueLocality = trimToNull(str(body.get("venueLocality")));
        LocalDate startDate = parseDate(str(body.get("startDate")));
        LocalDate endDate = parseDate(str(body.get("endDate")));
        Integer expectedFootfall = parseInt(body.get("expectedFootfall"));
        String description = trimToNull(str(body.get("description")));

        if (eventTitle.isBlank() || city.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event Title and City are required.");
        }
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End Date cannot be earlier than Start Date.");
        }

        List<Map<String, Object>> normalizedTiers = normalizeTiers(body.get("tiers"));
        if (normalizedTiers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Configure at least one Sponsorship Tier.");
        }

        EventSponsorshipOpportunity opp = new EventSponsorshipOpportunity();
        opp.setOpportunityCode(generateOpportunityCode());
        opp.setEventCompanyName(orgName);
        opp.setEventCompanyEmail(orgEmail);
        opp.setEventTitle(eventTitle);
        opp.setCategory(category);
        opp.setCity(city);
        opp.setVenueLocality(venueLocality);
        opp.setStartDate(startDate);
        opp.setEndDate(endDate);
        opp.setExpectedFootfall(expectedFootfall != null ? expectedFootfall : 1000);
        opp.setDescription(description);
        opp.setTiersJson(writeJson(normalizedTiers));
        opp.setStatus("OPEN");
        opp.setCreatedAt(LocalDateTime.now());
        opp.setUpdatedAt(LocalDateTime.now());

        return toOpportunityMap(opportunityRepository.save(opp));
    }

    @GetMapping("/api/organizer/sponsorships/applications")
    public List<Map<String, Object>> listOrganizerApplications(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return findApplicationsForOrganizer(org).stream()
                .map(this::toApplicationMap)
                .toList();
    }

    @GetMapping("/api/organizer/sponsorships/brand-offers")
    public List<Map<String, Object>> listOpenBrandOffers(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return applicationRepository.findByStatusOrderByCreatedAtDesc("OPEN_OFFER").stream()
                .map(this::toApplicationMap)
                .toList();
    }

    @GetMapping("/api/organizer/sponsorships/notifications")
    public List<Map<String, Object>> listOrganizerSponsorshipNotifications(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        return vendorNotificationRepository.findByRecipientOrderByCreatedAtDesc(org).stream()
                .filter(n -> n.getType() != null && n.getType().startsWith("BRAND_"))
                .limit(10)
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("title", n.getTitle());
                    m.put("message", n.getMessage());
                    m.put("type", n.getType());
                    m.put("read", n.isReadFlag());
                    m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : "");
                    return m;
                })
                .toList();
    }

    @PostMapping("/api/organizer/sponsorships/offers/{referenceCode}/pitch")
    @Transactional
    public Map<String, Object> pitchOpenBrandOffer(
            @PathVariable("referenceCode") String referenceCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventSponsorshipApplication offer = applicationRepository.findByReferenceCode(referenceCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sponsorship offer not found."));
        if (!"OPEN_OFFER".equalsIgnoreCase(offer.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This sponsorship offer is no longer open.");
        }
        String orgEmail = resolveOrganizerEmail(org);
        String orgName = resolveOrganizerCompanyName(org);
        offer.setEventCompanyName(orgName);
        offer.setEventCompanyEmail(orgEmail);
        if (body != null) {
            String customTitle = trimToNull(str(body.get("eventTitle")));
            if (customTitle != null) offer.setEventTitle(customTitle);
            BigDecimal agreed = parseDecimal(body.get("agreedAmountInr"));
            if (agreed != null && agreed.compareTo(BigDecimal.ZERO) > 0) {
                offer.setTotalAmountInr(agreed);
                if (!"Product Barter".equalsIgnoreCase(offer.getSelectedTier())) {
                    BigDecimal half = agreed.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
                    offer.setAdvanceAmountInr(half);
                    offer.setBalanceAmountInr(agreed.subtract(half));
                }
            }
        }
        offer.setStatus("ACCEPTED");
        offer.setUpdatedAt(LocalDateTime.now());
        EventSponsorshipApplication saved = applicationRepository.save(offer);

        notifyBrandUser(saved.getBrandEmail(), "SPONSORSHIP_ACCEPTED",
                orgName + " pitched for your Sponsorship Offer (" + saved.getReferenceCode() + "). Review and pay 50% advance to lock the event.");
        return toApplicationMap(saved);
    }

    @PostMapping("/api/organizer/sponsorships/applications/{referenceCode}/accept")
    @Transactional
    public Map<String, Object> acceptApplication(
            @PathVariable("referenceCode") String referenceCode,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventSponsorshipApplication app = requireOrganizerApplication(org, referenceCode);
        if ("DECLINED".equalsIgnoreCase(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot accept a declined application.");
        }
        app.setStatus("ACCEPTED");
        app.setUpdatedAt(LocalDateTime.now());
        EventSponsorshipApplication saved = applicationRepository.save(app);

        notifyBrandUser(saved.getBrandEmail(), "SPONSORSHIP_ACCEPTED",
                saved.getEventCompanyName() + " accepted your " + saved.getSelectedTier() + " sponsorship (" + saved.getReferenceCode() + ") for " + saved.getEventTitle() + ". Proceed to payment / dispatch.");
        Map<String, Object> out = toApplicationMap(saved);
        if (eventAgreementService != null) {
            var agr = eventAgreementService.autoCreateFromSponsorship(saved);
            if (agr != null) out.put("agreementCode", agr.getAgreementCode());
        }
        return out;
    }

    @PostMapping("/api/organizer/sponsorships/applications/{referenceCode}/decline")
    @Transactional
    public Map<String, Object> declineApplication(
            @PathVariable("referenceCode") String referenceCode,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventSponsorshipApplication app = requireOrganizerApplication(org, referenceCode);
        app.setStatus("DECLINED");
        app.setUpdatedAt(LocalDateTime.now());
        EventSponsorshipApplication saved = applicationRepository.save(app);

        notifyBrandUser(saved.getBrandEmail(), "SPONSORSHIP_DECLINED",
                saved.getEventCompanyName() + " declined your sponsorship application " + saved.getReferenceCode() + " for " + saved.getEventTitle() + ".");
        return toApplicationMap(saved);
    }

    @PostMapping(value = "/api/organizer/sponsorships/applications/{referenceCode}/proof", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String, Object> uploadProofFiles(
            @PathVariable("referenceCode") String referenceCode,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "proofNotes", required = false, defaultValue = "") String proofNotes,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        EventSponsorshipApplication app = requireOrganizerApplication(org, referenceCode);
        if (files == null || files.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload at least one proof photo or video.");
        }
        boolean isBarter = "Product Barter".equalsIgnoreCase(app.getSelectedTier());
        String statusUpper = str(app.getStatus()).toUpperCase(Locale.ROOT);
        if (!isBarter && ("APPLIED".equals(statusUpper) || "NEGOTIATING".equals(statusUpper) || "DECLINED".equals(statusUpper))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Application must be accepted and advance paid before uploading proof.");
        }
        if (isBarter && !"DISPATCH_CONFIRMED".equalsIgnoreCase(app.getStatus()) && !"PROOF_UPLOADED".equalsIgnoreCase(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand must confirm Product Dispatch / Delivery before uploading proof.");
        }

        List<Map<String, Object>> uploaded = new ArrayList<>(parseListOfMaps(app.getProofFilesJson()));
        try {
            Path dir = Paths.get(uploadDir, "sponsorship-proofs").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) continue;
                String orig = file.getOriginalFilename() != null ? file.getOriginalFilename() : "proof.jpg";
                String safe = orig.replaceAll("[^A-Za-z0-9._-]", "_");
                String stored = UUID.randomUUID().toString().substring(0, 8) + "_" + safe;
                Files.copy(file.getInputStream(), dir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("fileName", orig);
                item.put("fileUrl", "/uploads/sponsorship-proofs/" + stored);
                item.put("contentType", file.getContentType() != null ? file.getContentType() : "image/jpeg");
                item.put("uploadedAt", LocalDateTime.now().toString());
                uploaded.add(item);
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store proof files.");
        }

        app.setProofFilesJson(writeJson(uploaded));
        if (proofNotes != null && !proofNotes.isBlank()) {
            app.setProofNotes(proofNotes.trim());
        }
        app.setProofUploadedAt(LocalDateTime.now());
        app.setStatus("PROOF_UPLOADED");
        app.setUpdatedAt(LocalDateTime.now());
        EventSponsorshipApplication saved = applicationRepository.save(app);

        notifyBrandUser(saved.getBrandEmail(), "SPONSORSHIP_PROOF_UPLOADED",
                saved.getEventCompanyName() + " uploaded Proof of Sponsorship for " + saved.getReferenceCode() + " (" + saved.getEventTitle() + "). Please verify and complete.");
        return toApplicationMap(saved);
    }

    // ==================== BRAND DASHBOARD ENDPOINTS ====================

    @GetMapping("/api/brand/sponsorships/opportunities")
    public List<Map<String, Object>> searchOpenOpportunities(
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "companyName", required = false) String companyName,
            @RequestParam(value = "date", required = false) String dateStr,
            @RequestParam(value = "tierBudget", required = false) BigDecimal tierBudget,
            @RequestParam(value = "q", required = false) String query,
            HttpServletRequest request
    ) {
        requireBrandUser(request);
        String cityLower = str(city).toLowerCase(Locale.ROOT);
        String compLower = str(companyName).toLowerCase(Locale.ROOT);
        String qLower = str(query).toLowerCase(Locale.ROOT);
        LocalDate filterDate = parseDate(str(dateStr));

        return opportunityRepository.findByStatusOrderByCreatedAtDesc("OPEN").stream()
                .filter(opp -> cityLower.isEmpty() || str(opp.getCity()).toLowerCase(Locale.ROOT).contains(cityLower))
                .filter(opp -> compLower.isEmpty() || str(opp.getEventCompanyName()).toLowerCase(Locale.ROOT).contains(compLower))
                .filter(opp -> {
                    if (filterDate == null) return true;
                    LocalDate s = opp.getStartDate();
                    LocalDate e = opp.getEndDate() != null ? opp.getEndDate() : s;
                    if (s == null) return true;
                    return !filterDate.isBefore(s) && (e == null || !filterDate.isAfter(e));
                })
                .filter(opp -> {
                    if (tierBudget == null || tierBudget.compareTo(BigDecimal.ZERO) <= 0) return true;
                    List<Map<String, Object>> tiers = parseListOfMaps(opp.getTiersJson());
                    return tiers.stream().anyMatch(t -> {
                        BigDecimal rate = parseDecimal(t.get("rateInr"));
                        return rate != null && rate.compareTo(tierBudget) <= 0;
                    });
                })
                .filter(opp -> {
                    if (qLower.isEmpty()) return true;
                    String hay = (str(opp.getEventTitle()) + " " + str(opp.getCategory()) + " " + str(opp.getCity())
                            + " " + str(opp.getEventCompanyName()) + " " + str(opp.getDescription())).toLowerCase(Locale.ROOT);
                    return hay.contains(qLower);
                })
                .map(this::toOpportunityMap)
                .toList();
    }

    @GetMapping("/api/brand/sponsorships/brand-assets")
    public Map<String, Object> getBrandAssetsForSponsorship(HttpServletRequest request) {
        UserAccount brandUser = requireBrandUser(request);
        String brandEmail = str(brandUser.getEmail()).toLowerCase(Locale.ROOT);
        BrandProfile profile = brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail).orElse(null);
        String brandName = firstNonBlank(
                profile != null ? profile.getBrandName() : null,
                brandUser.getOrganizationName(),
                brandUser.getFullName(),
                "Brand Partner"
        );
        List<Map<String, Object>> videos = List.of();
        if (profile != null && profile.getId() != null) {
            videos = videoRepository.findByBrandIdOrderByCreatedAtDescIdDesc(profile.getId()).stream()
                    .map(v -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("title", v.getTitle());
                        m.put("videoUrl", v.getVideoUrl());
                        m.put("category", v.getCategory());
                        return m;
                    })
                    .toList();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("brand_company_name", brandName);
        out.put("brand_email", brandEmail);
        out.put("brand_logo_url", profile != null && profile.getLogoUrl() != null ? profile.getLogoUrl() : "");
        out.put("promotionalVideos", videos);
        return out;
    }

    @PostMapping("/api/brand/sponsorships/respond")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> respondToOpportunity(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount brandUser = requireBrandUser(request);
        String brandEmail = str(brandUser.getEmail()).toLowerCase(Locale.ROOT);
        BrandProfile profile = brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail).orElse(null);
        String brandName = firstNonBlank(
                profile != null ? profile.getBrandName() : null,
                brandUser.getOrganizationName(),
                brandUser.getFullName(),
                "Brand Partner"
        );

        String opportunityCode = str(body.get("opportunityCode"));
        String action = firstNonBlank(str(body.get("action")), "COLLABORATE").toUpperCase(Locale.ROOT);
        String selectedTier = firstNonBlank(str(body.get("selectedTier")), "Title Sponsor");
        if (opportunityCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "opportunityCode is required.");
        }

        EventSponsorshipOpportunity opp = opportunityRepository.findByOpportunityCode(opportunityCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sponsorship opportunity not found."));

        List<Map<String, Object>> tiers = parseListOfMaps(opp.getTiersJson());
        Map<String, Object> matchedTier = tiers.stream()
                .filter(t -> selectedTier.equalsIgnoreCase(str(t.get("tierName"))))
                .findFirst()
                .orElse(tiers.isEmpty() ? Map.of("tierName", selectedTier, "rateInr", 0, "deliverables", "") : tiers.get(0));

        BigDecimal baseRate = parseDecimal(matchedTier.get("rateInr"));
        if (baseRate == null) baseRate = BigDecimal.ZERO;
        BigDecimal proposed = parseDecimal(body.get("proposedAmountInr"));
        BigDecimal effectiveRate = ("NEGOTIATE".equals(action) && proposed != null && proposed.compareTo(BigDecimal.ZERO) > 0)
                ? proposed : baseRate;

        EventSponsorshipApplication app = new EventSponsorshipApplication();
        app.setReferenceCode(generateReferenceCode());
        app.setOpportunityCode(opp.getOpportunityCode());
        app.setEventTitle(opp.getEventTitle());
        app.setEventCategory(opp.getCategory());
        app.setEventCity(opp.getCity());
        app.setEventStartDate(opp.getStartDate());
        app.setEventEndDate(opp.getEndDate());
        app.setExpectedFootfall(opp.getExpectedFootfall());
        app.setEventCompanyName(opp.getEventCompanyName());
        app.setEventCompanyEmail(opp.getEventCompanyEmail());
        app.setBrandCompanyName(brandName);
        app.setBrandEmail(brandEmail);
        app.setBrandLogoUrl(firstNonBlank(str(body.get("brandLogoUrl")), profile != null ? profile.getLogoUrl() : ""));
        app.setSelectedTier(str(matchedTier.get("tierName")));
        boolean isBarter = "Product Barter".equalsIgnoreCase(app.getSelectedTier());
        app.setTierRateType(isBarter ? "Product Barter Value" : "INR");
        app.setTierRateInr(effectiveRate);
        app.setTotalAmountInr(effectiveRate);
        app.setTierDeliverables(str(matchedTier.get("deliverables")));
        app.setAttachedPromoVideosJson(writeJson(body.get("attachedPromoVideos") != null ? body.get("attachedPromoVideos") : List.of()));

        String notes = trimToNull(str(body.get("notes")));
        if ("DECLINE".equals(action)) {
            app.setStatus("DECLINED");
            app.setCustomDeliverableNotes(notes != null ? "Brand Declined: " + notes : "Declined by Brand");
        } else if ("NEGOTIATE".equals(action)) {
            app.setStatus("NEGOTIATING");
            app.setCustomDeliverableNotes("Negotiation Counter-Offer (₹" + effectiveRate.toPlainString() + ")" + (notes != null ? ": " + notes : ""));
        } else {
            app.setStatus("APPLIED");
            app.setCustomDeliverableNotes(notes);
        }

        if (isBarter) {
            app.setPaymentOption("BARTER");
            app.setPaymentStatus("BARTER_PENDING");
            app.setAdvanceAmountInr(BigDecimal.ZERO);
            app.setBalanceAmountInr(BigDecimal.ZERO);
        } else {
            app.setPaymentOption("MILESTONE_50_50");
            app.setPaymentStatus("PENDING");
            BigDecimal half = effectiveRate.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
            app.setAdvanceAmountInr(half);
            app.setBalanceAmountInr(effectiveRate.subtract(half));
        }
        app.setCreatedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());
        EventSponsorshipApplication saved = applicationRepository.save(app);

        String notifTitle = switch (action) {
            case "NEGOTIATE" -> "Brand Negotiation Offer";
            case "DECLINE" -> "Brand Declined Sponsor Event";
            default -> "Brand Collaboration Request";
        };
        String notifMsg = switch (action) {
            case "NEGOTIATE" -> brandName + " wants to negotiate " + saved.getSelectedTier() + " at ₹" + effectiveRate.toPlainString() + " for " + opp.getEventTitle() + " (" + saved.getReferenceCode() + "). Accept or Decline in Sponsorship Opportunities.";
            case "DECLINE" -> brandName + " declined sponsorship for " + opp.getEventTitle() + " (" + saved.getReferenceCode() + ").";
            default -> brandName + " wants to collaborate on " + opp.getEventTitle() + " as " + saved.getSelectedTier() + " (" + saved.getReferenceCode() + "). Accept or Decline in Sponsorship Opportunities.";
        };

        notifyOrganizerUser(opp.getEventCompanyEmail(), notifTitle, notifMsg, "BRAND_SPONSORSHIP_" + action);

        return toApplicationMap(saved);
    }

    @PostMapping("/api/brand/sponsorships/apply")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> applyToSponsor(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount brandUser = requireBrandUser(request);
        String brandEmail = str(brandUser.getEmail()).toLowerCase(Locale.ROOT);
        BrandProfile profile = brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail).orElse(null);
        String brandName = firstNonBlank(
                profile != null ? profile.getBrandName() : null,
                brandUser.getOrganizationName(),
                brandUser.getFullName(),
                "Brand Partner"
        );

        String opportunityCode = str(body.get("opportunityCode"));
        String selectedTier = str(body.get("selectedTier"));
        if (opportunityCode.isBlank() || selectedTier.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "opportunityCode and selectedTier are required.");
        }

        EventSponsorshipOpportunity opp = opportunityRepository.findByOpportunityCode(opportunityCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sponsorship opportunity not found."));

        List<Map<String, Object>> tiers = parseListOfMaps(opp.getTiersJson());
        Map<String, Object> matchedTier = tiers.stream()
                .filter(t -> selectedTier.equalsIgnoreCase(str(t.get("tierName"))))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected tier is not available for this event."));

        BigDecimal rateInr = parseDecimal(matchedTier.get("rateInr"));
        if (rateInr == null) rateInr = BigDecimal.ZERO;
        String rateType = firstNonBlank(str(matchedTier.get("rateType")),
                "Product Barter".equalsIgnoreCase(selectedTier) ? "Product Barter Value" : "INR");
        String deliverables = str(matchedTier.get("deliverables"));

        EventSponsorshipApplication app = new EventSponsorshipApplication();
        app.setReferenceCode(generateReferenceCode());
        app.setOpportunityCode(opp.getOpportunityCode());
        app.setEventTitle(opp.getEventTitle());
        app.setEventCategory(opp.getCategory());
        app.setEventCity(opp.getCity());
        app.setEventStartDate(opp.getStartDate());
        app.setEventEndDate(opp.getEndDate());
        app.setExpectedFootfall(opp.getExpectedFootfall());
        app.setEventCompanyName(opp.getEventCompanyName());
        app.setEventCompanyEmail(opp.getEventCompanyEmail());
        app.setBrandCompanyName(brandName);
        app.setBrandEmail(brandEmail);
        app.setBrandLogoUrl(firstNonBlank(str(body.get("brandLogoUrl")), profile != null ? profile.getLogoUrl() : ""));
        app.setSelectedTier(str(matchedTier.get("tierName")));
        app.setTierRateType(rateType);
        app.setTierRateInr(rateInr);
        app.setTierDeliverables(deliverables);
        app.setAttachedPromoVideosJson(writeJson(body.get("attachedPromoVideos") != null ? body.get("attachedPromoVideos") : List.of()));
        app.setCustomDeliverableNotes(trimToNull(str(body.get("customDeliverableNotes"))));
        app.setStatus("APPLIED");

        boolean isBarter = "Product Barter".equalsIgnoreCase(app.getSelectedTier());
        app.setTotalAmountInr(rateInr);
        if (isBarter) {
            app.setPaymentOption("BARTER");
            app.setPaymentStatus("BARTER_PENDING");
            app.setAdvanceAmountInr(BigDecimal.ZERO);
            app.setBalanceAmountInr(BigDecimal.ZERO);
        } else {
            app.setPaymentOption("MILESTONE_50_50");
            app.setPaymentStatus("PENDING");
            BigDecimal half = rateInr.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
            app.setAdvanceAmountInr(half);
            app.setBalanceAmountInr(rateInr.subtract(half));
        }
        app.setCreatedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());

        EventSponsorshipApplication saved = applicationRepository.save(app);

        // Notify Event Company
        notifyOrganizerUser(
                opp.getEventCompanyEmail(),
                "New Brand Sponsorship Application",
                brandName + " applied for " + saved.getSelectedTier() + " on " + opp.getEventTitle() + " (" + saved.getReferenceCode() + ").",
                "BRAND_SPONSORSHIP_APPLIED"
        );

        // Notify Brand Followers
        followerNotificationService.notifyFollowers(
                brandName,
                brandEmail,
                brandName + " — Sponsored Event Announcement",
                brandName + " just applied to sponsor \"" + opp.getEventTitle() + "\" in " + opp.getCity() + " as " + saved.getSelectedTier() + "!",
                "BRAND_SPONSORED_EVENT"
        );

        return toApplicationMap(saved);
    }

    @PostMapping("/api/brand/sponsorships/offers")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> publishSponsorshipOffer(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount brandUser = requireBrandUser(request);
        String brandEmail = str(brandUser.getEmail()).toLowerCase(Locale.ROOT);
        BrandProfile profile = brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail).orElse(null);
        String brandName = firstNonBlank(
                profile != null ? profile.getBrandName() : null,
                brandUser.getOrganizationName(),
                brandUser.getFullName(),
                "Brand Partner"
        );

        String eventTypes = str(body.get("eventTypes"));
        String city = str(body.get("city"));
        String selectedTier = firstNonBlank(str(body.get("selectedTier")), "Title Sponsor");
        BigDecimal budgetInr = parseDecimal(body.get("budgetInr"));
        if (eventTypes.isBlank() || city.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event Type and Preferred City are required.");
        }
        if (budgetInr == null) budgetInr = BigDecimal.ZERO;

        EventSponsorshipApplication offer = new EventSponsorshipApplication();
        String refCode = generateReferenceCode();
        offer.setReferenceCode(refCode);
        offer.setOpportunityCode("OFFER-" + refCode);
        offer.setEventTitle(firstNonBlank(str(body.get("eventTitle")), eventTypes + " Sponsorship (" + city + ")"));
        offer.setEventCategory(eventTypes);
        offer.setEventCity(city);
        offer.setEventStartDate(parseDate(str(body.get("startDate"))));
        offer.setEventEndDate(parseDate(str(body.get("endDate"))));
        offer.setExpectedFootfall(parseInt(body.get("expectedFootfall")) != null ? parseInt(body.get("expectedFootfall")) : 1000);
        offer.setEventCompanyName("Open to Event Companies");
        offer.setEventCompanyEmail("");
        offer.setBrandCompanyName(brandName);
        offer.setBrandEmail(brandEmail);
        offer.setBrandLogoUrl(firstNonBlank(str(body.get("brandLogoUrl")), profile != null ? profile.getLogoUrl() : ""));
        offer.setSelectedTier(selectedTier);
        boolean isBarter = "Product Barter".equalsIgnoreCase(selectedTier);
        offer.setTierRateType(isBarter ? "Product Barter Value" : "INR");
        offer.setTierRateInr(budgetInr);
        offer.setTotalAmountInr(budgetInr);
        offer.setTierDeliverables(firstNonBlank(str(body.get("deliverableNotes")), "LED wall playback, stage branding, sampling kiosk"));
        offer.setCustomDeliverableNotes(trimToNull(str(body.get("deliverableNotes"))));
        offer.setAttachedPromoVideosJson(writeJson(body.get("attachedPromoVideos") != null ? body.get("attachedPromoVideos") : List.of()));
        offer.setStatus("OPEN_OFFER");
        if (isBarter) {
            offer.setPaymentOption("BARTER");
            offer.setPaymentStatus("BARTER_PENDING");
            offer.setAdvanceAmountInr(BigDecimal.ZERO);
            offer.setBalanceAmountInr(BigDecimal.ZERO);
        } else {
            offer.setPaymentOption("MILESTONE_50_50");
            offer.setPaymentStatus("PENDING");
            BigDecimal half = budgetInr.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
            offer.setAdvanceAmountInr(half);
            offer.setBalanceAmountInr(budgetInr.subtract(half));
        }
        offer.setCreatedAt(LocalDateTime.now());
        offer.setUpdatedAt(LocalDateTime.now());

        EventSponsorshipApplication saved = applicationRepository.save(offer);

        followerNotificationService.notifyFollowers(
                brandName,
                brandEmail,
                brandName + " — New Event Sponsorship Offer",
                brandName + " is seeking " + eventTypes + " events in " + city + " as " + selectedTier + " (" + saved.getReferenceCode() + ").",
                "BRAND_SPONSORED_EVENT"
        );

        return toApplicationMap(saved);
    }

    @GetMapping("/api/brand/sponsorships/applications")
    public List<Map<String, Object>> listBrandApplications(HttpServletRequest request) {
        UserAccount brandUser = requireBrandUser(request);
        String brandEmail = str(brandUser.getEmail()).toLowerCase(Locale.ROOT);
        return applicationRepository.findByBrandEmailIgnoreCaseOrderByCreatedAtDesc(brandEmail).stream()
                .map(this::toApplicationMap)
                .toList();
    }

    @PostMapping("/api/brand/sponsorships/applications/{referenceCode}/pay")
    @Transactional
    public Map<String, Object> processPayment(
            @PathVariable("referenceCode") String referenceCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount brandUser = requireBrandUser(request);
        EventSponsorshipApplication app = requireBrandApplication(brandUser, referenceCode);
        if ("Product Barter".equalsIgnoreCase(app.getSelectedTier())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product Barter uses Confirm Product Dispatch instead of cash payment.");
        }
        if ("DECLINED".equalsIgnoreCase(app.getStatus()) || "APPLIED".equalsIgnoreCase(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event Company must accept the application before payment.");
        }

        String stage = firstNonBlank(str(body.get("stage")), "ADVANCE"); // ADVANCE, FULL, BALANCE
        String paymentMethod = firstNonBlank(str(body.get("paymentMethod")), "UPI");
        String gstin = trimToNull(str(body.get("gstin")));
        String gatewayRef = firstNonBlank(str(body.get("paymentRef")), "RZP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));

        if (gstin != null) {
            app.setGstin(gstin.toUpperCase(Locale.ROOT));
        }
        app.setPaymentMethod(paymentMethod);
        if (app.getInvoiceNumber() == null || app.getInvoiceNumber().isBlank()) {
            app.setInvoiceNumber("INV-" + app.getReferenceCode());
        }

        BigDecimal total = app.getTotalAmountInr() != null ? app.getTotalAmountInr() : BigDecimal.ZERO;
        if ("FULL".equalsIgnoreCase(stage)) {
            app.setPaymentOption("FULL_100");
            app.setAdvanceAmountInr(total);
            app.setAdvancePaidInr(total);
            app.setAdvancePaymentRef(gatewayRef);
            app.setAdvancePaidAt(LocalDateTime.now());
            app.setBalanceAmountInr(BigDecimal.ZERO);
            app.setBalancePaidInr(BigDecimal.ZERO);
            app.setPaymentStatus("PAID_100");
            if ("ACCEPTED".equalsIgnoreCase(app.getStatus())) {
                app.setStatus("ADVANCE_PAID");
            }
        } else if ("BALANCE".equalsIgnoreCase(stage)) {
            BigDecimal bal = app.getBalanceAmountInr() != null ? app.getBalanceAmountInr() : BigDecimal.ZERO;
            app.setBalancePaidInr(bal);
            app.setBalancePaymentRef(gatewayRef);
            app.setBalancePaidAt(LocalDateTime.now());
            app.setPaymentStatus("PAID_100");
            app.setStatus("COMPLETED");
        } else {
            BigDecimal adv = app.getAdvanceAmountInr() != null ? app.getAdvanceAmountInr() : total.multiply(new BigDecimal("0.50"));
            app.setPaymentOption("MILESTONE_50_50");
            app.setAdvancePaidInr(adv);
            app.setAdvancePaymentRef(gatewayRef);
            app.setAdvancePaidAt(LocalDateTime.now());
            app.setPaymentStatus("ADVANCE_PAID_50");
            app.setStatus("ADVANCE_PAID");
        }
        app.setUpdatedAt(LocalDateTime.now());
        EventSponsorshipApplication saved = applicationRepository.save(app);

        notifyOrganizerUser(
                saved.getEventCompanyEmail(),
                "Sponsorship Payment Received",
                saved.getBrandCompanyName() + " completed " + stage + " payment (" + paymentMethod + ") for " + saved.getReferenceCode() + ".",
                "BRAND_SPONSORSHIP_PAID"
        );

        return toApplicationMap(saved);
    }

    @PostMapping("/api/brand/sponsorships/applications/{referenceCode}/barter-dispatch")
    @Transactional
    public Map<String, Object> confirmBarterDispatch(
            @PathVariable("referenceCode") String referenceCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount brandUser = requireBrandUser(request);
        EventSponsorshipApplication app = requireBrandApplication(brandUser, referenceCode);
        if (!"Product Barter".equalsIgnoreCase(app.getSelectedTier())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only Product Barter sponsorships use dispatch confirmation.");
        }
        if ("APPLIED".equalsIgnoreCase(app.getStatus()) || "DECLINED".equalsIgnoreCase(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event Company must accept the application first.");
        }

        app.setBarterDispatchNote(body != null ? trimToNull(str(body.get("dispatchNote"))) : "Products dispatched");
        app.setBarterTrackingNumber(body != null ? trimToNull(str(body.get("trackingNumber"))) : null);
        app.setBarterDispatchedAt(LocalDateTime.now());
        app.setPaymentStatus("BARTER_DISPATCHED");
        app.setStatus("DISPATCH_CONFIRMED");
        app.setUpdatedAt(LocalDateTime.now());
        EventSponsorshipApplication saved = applicationRepository.save(app);

        notifyOrganizerUser(
                saved.getEventCompanyEmail(),
                "Barter Products Dispatched",
                saved.getBrandCompanyName() + " confirmed product dispatch for " + saved.getReferenceCode() + ".",
                "BRAND_BARTER_DISPATCHED"
        );
        return toApplicationMap(saved);
    }

    @PostMapping("/api/brand/sponsorships/applications/{referenceCode}/rate")
    @Transactional
    public Map<String, Object> rateSponsorship(
            @PathVariable("referenceCode") String referenceCode,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount brandUser = requireBrandUser(request);
        EventSponsorshipApplication app = requireBrandApplication(brandUser, referenceCode);
        if (!"COMPLETED".equalsIgnoreCase(app.getStatus()) && !"PROOF_UPLOADED".equalsIgnoreCase(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating unlocks after proof verification and completion.");
        }
        Integer rating = parseInt(body.get("rating"));
        if (rating == null || rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }
        app.setRating(rating);
        app.setFeedback(trimToNull(str(body.get("feedback"))));
        app.setRatedAt(LocalDateTime.now());
        if ("Product Barter".equalsIgnoreCase(app.getSelectedTier())) {
            app.setPaymentStatus("BARTER_COMPLETED");
        }
        app.setStatus("COMPLETED");
        app.setUpdatedAt(LocalDateTime.now());
        return toApplicationMap(applicationRepository.save(app));
    }

    @GetMapping("/api/brand/sponsorships/applications/{referenceCode}/invoice")
    public Map<String, Object> getGstInvoice(
            @PathVariable("referenceCode") String referenceCode,
            HttpServletRequest request
    ) {
        UserAccount brandUser = requireBrandUser(request);
        EventSponsorshipApplication app = requireBrandApplication(brandUser, referenceCode);
        BigDecimal total = app.getTotalAmountInr() != null ? app.getTotalAmountInr() : BigDecimal.ZERO;
        BigDecimal baseAmount = total.divide(new BigDecimal("1.18"), 2, RoundingMode.HALF_UP);
        BigDecimal gstAmount = total.subtract(baseAmount);

        Map<String, Object> inv = new LinkedHashMap<>();
        inv.put("invoiceNumber", firstNonBlank(app.getInvoiceNumber(), "INV-" + app.getReferenceCode()));
        inv.put("referenceCode", app.getReferenceCode());
        inv.put("brand_company_name", app.getBrandCompanyName());
        inv.put("brand_email", app.getBrandEmail());
        inv.put("event_company_name", app.getEventCompanyName());
        inv.put("event_company_email", app.getEventCompanyEmail());
        inv.put("eventTitle", app.getEventTitle());
        inv.put("selectedTier", app.getSelectedTier());
        inv.put("gstin", app.getGstin() != null ? app.getGstin() : "Unregistered / B2C");
        inv.put("paymentMethod", app.getPaymentMethod() != null ? app.getPaymentMethod() : "UPI");
        inv.put("paymentStatus", app.getPaymentStatus());
        inv.put("baseAmountInr", baseAmount);
        inv.put("gstRatePercent", 18);
        inv.put("gstAmountInr", gstAmount);
        inv.put("totalAmountInr", total);
        inv.put("advancePaidInr", app.getAdvancePaidInr() != null ? app.getAdvancePaidInr() : BigDecimal.ZERO);
        inv.put("balancePaidInr", app.getBalancePaidInr() != null ? app.getBalancePaidInr() : BigDecimal.ZERO);
        inv.put("issuedAt", LocalDateTime.now().toString());
        return inv;
    }

    // ==================== HELPERS ====================

    private UserAccount requireBrandUser(HttpServletRequest request) {
        return sessionAuthService.requireUser(request, UserRole.BRAND);
    }

    private EventSponsorshipApplication requireOrganizerApplication(UserAccount org, String referenceCode) {
        EventSponsorshipApplication app = applicationRepository.findByReferenceCode(referenceCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sponsorship application not found."));
        Set<String> orgEmails = resolveOrganizerEmails(org);
        String targetEmail = str(app.getEventCompanyEmail()).toLowerCase(Locale.ROOT);
        if (targetEmail.isEmpty() || !orgEmails.contains(targetEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to another company's sponsorship.");
        }
        return app;
    }

    private void notifyOrganizerUser(String companyEmail, String title, String message, String type) {
        resolveOrganizerAccountByEmail(companyEmail).ifPresent(orgAcc -> {
            vendorNotificationRepository.save(new VendorNotification(
                    orgAcc,
                    title,
                    message,
                    type,
                    null
            ));
        });
    }

    private Optional<UserAccount> resolveOrganizerAccountByEmail(String companyEmail) {
        if (companyEmail == null || companyEmail.isBlank()) return Optional.empty();
        String trimmed = companyEmail.trim();
        Optional<UserAccount> direct = userAccountRepository.findByEmailAndRole(trimmed, UserRole.EVENT_MANAGEMENT);
        if (direct.isPresent()) return direct;
        Optional<UserAccount> byEmail = userAccountRepository.findByEmailIgnoreCase(trimmed);
        if (byEmail.isPresent()) return byEmail;
        return organizerProfileRepository.findAll().stream()
                .filter(p -> p.getEmail() != null && p.getEmail().equalsIgnoreCase(trimmed) && p.getUserAccount() != null)
                .map(OrganizerProfile::getUserAccount)
                .findFirst();
    }

    private List<EventSponsorshipOpportunity> findOpportunitiesForOrganizer(UserAccount org) {
        Map<String, EventSponsorshipOpportunity> merged = new LinkedHashMap<>();
        for (String email : resolveOrganizerEmails(org)) {
            for (EventSponsorshipOpportunity opp : opportunityRepository.findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(email)) {
                merged.putIfAbsent(opp.getOpportunityCode(), opp);
            }
        }
        return merged.values().stream()
                .sorted(Comparator.comparing(EventSponsorshipOpportunity::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private List<EventSponsorshipApplication> findApplicationsForOrganizer(UserAccount org) {
        Map<String, EventSponsorshipApplication> merged = new LinkedHashMap<>();
        for (String email : resolveOrganizerEmails(org)) {
            for (EventSponsorshipApplication app : applicationRepository.findByEventCompanyEmailIgnoreCaseOrderByCreatedAtDesc(email)) {
                merged.putIfAbsent(app.getReferenceCode(), app);
            }
        }
        return merged.values().stream()
                .sorted(Comparator.comparing(EventSponsorshipApplication::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private Set<String> resolveOrganizerEmails(UserAccount org) {
        Set<String> emails = new LinkedHashSet<>();
        organizerProfileRepository.findByUserAccount(org).ifPresent(p -> {
            if (p.getEmail() != null && !p.getEmail().isBlank()) {
                emails.add(p.getEmail().trim().toLowerCase(Locale.ROOT));
            }
        });
        if (org.getEmail() != null && !org.getEmail().isBlank()) {
            emails.add(org.getEmail().trim().toLowerCase(Locale.ROOT));
        }
        return emails;
    }

    private EventSponsorshipApplication requireBrandApplication(UserAccount brandUser, String referenceCode) {
        EventSponsorshipApplication app = applicationRepository.findByReferenceCode(referenceCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sponsorship application not found."));
        if (!str(brandUser.getEmail()).equalsIgnoreCase(str(app.getBrandEmail()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to another brand's sponsorship.");
        }
        return app;
    }

    private void notifyBrandUser(String brandEmail, String type, String message) {
        brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail).ifPresent(bp -> {
            Notification n = new Notification();
            n.setBrandId(bp.getId());
            n.setType(type);
            n.setMessage(message);
            brandNotificationRepository.save(n);
        });
    }

    private String resolveOrganizerEmail(UserAccount org) {
        Optional<OrganizerProfile> prof = organizerProfileRepository.findByUserAccount(org);
        return firstNonBlank(prof.map(OrganizerProfile::getEmail).orElse(null), org.getEmail(), "").toLowerCase(Locale.ROOT);
    }

    private String resolveOrganizerCompanyName(UserAccount org) {
        Optional<OrganizerProfile> prof = organizerProfileRepository.findByUserAccount(org);
        return firstNonBlank(
                prof.map(OrganizerProfile::getCompanyName).orElse(null),
                org.getOrganizationName(),
                org.getFullName(),
                "Event Management Partner"
        );
    }

    private List<Map<String, Object>> normalizeTiers(Object rawTiers) {
        if (!(rawTiers instanceof List<?> list)) return List.of();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) continue;
            String name = str(m.get("tierName"));
            if (name.isBlank()) continue;
            boolean enabled = m.get("enabled") == null || Boolean.parseBoolean(String.valueOf(m.get("enabled")));
            if (!enabled) continue;
            BigDecimal rate = parseDecimal(m.get("rateInr"));
            String rateType = firstNonBlank(str(m.get("rateType")),
                    "Product Barter".equalsIgnoreCase(name) ? "Product Barter Value" : "INR");
            String deliverables = str(m.get("deliverables"));
            Map<String, Object> tier = new LinkedHashMap<>();
            tier.put("tierName", name);
            tier.put("rateType", rateType);
            tier.put("rateInr", rate != null ? rate : BigDecimal.ZERO);
            tier.put("deliverables", deliverables);
            out.add(tier);
            if (out.size() >= 4) break;
        }
        return out;
    }

    private Map<String, Object> toOpportunityMap(EventSponsorshipOpportunity opp) {
        Map<String, Object> m = new LinkedHashMap<>();
        // Strictly NO database IDs exposed
        m.put("opportunityCode", opp.getOpportunityCode());
        m.put("event_company_name", opp.getEventCompanyName());
        m.put("event_company_email", opp.getEventCompanyEmail());
        m.put("eventTitle", opp.getEventTitle());
        m.put("category", opp.getCategory());
        m.put("city", opp.getCity());
        m.put("venueLocality", opp.getVenueLocality() != null ? opp.getVenueLocality() : "");
        m.put("startDate", opp.getStartDate() != null ? opp.getStartDate().toString() : "");
        m.put("endDate", opp.getEndDate() != null ? opp.getEndDate().toString() : "");
        m.put("expectedFootfall", opp.getExpectedFootfall());
        m.put("description", opp.getDescription() != null ? opp.getDescription() : "");
        m.put("tiers", parseListOfMaps(opp.getTiersJson()));
        m.put("status", opp.getStatus());
        m.put("createdAt", opp.getCreatedAt() != null ? opp.getCreatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toApplicationMap(EventSponsorshipApplication app) {
        Map<String, Object> m = new LinkedHashMap<>();
        // Strictly NO database IDs exposed
        m.put("referenceCode", app.getReferenceCode());
        m.put("opportunityCode", app.getOpportunityCode());
        m.put("eventTitle", app.getEventTitle());
        m.put("eventCategory", app.getEventCategory());
        m.put("eventCity", app.getEventCity());
        m.put("eventStartDate", app.getEventStartDate() != null ? app.getEventStartDate().toString() : "");
        m.put("eventEndDate", app.getEventEndDate() != null ? app.getEventEndDate().toString() : "");
        m.put("expectedFootfall", app.getExpectedFootfall());
        m.put("event_company_name", app.getEventCompanyName());
        m.put("event_company_email", app.getEventCompanyEmail());
        m.put("brand_company_name", app.getBrandCompanyName());
        m.put("brand_email", app.getBrandEmail());
        m.put("brandLogoUrl", app.getBrandLogoUrl() != null ? app.getBrandLogoUrl() : "");
        m.put("selectedTier", app.getSelectedTier());
        m.put("tierRateType", app.getTierRateType());
        m.put("tierRateInr", app.getTierRateInr());
        m.put("tierDeliverables", app.getTierDeliverables() != null ? app.getTierDeliverables() : "");
        m.put("attachedPromoVideos", parseListOfMaps(app.getAttachedPromoVideosJson()));
        m.put("customDeliverableNotes", app.getCustomDeliverableNotes() != null ? app.getCustomDeliverableNotes() : "");
        m.put("status", app.getStatus());
        m.put("paymentOption", app.getPaymentOption());
        m.put("paymentStatus", app.getPaymentStatus());
        m.put("paymentMethod", app.getPaymentMethod());
        m.put("gstin", app.getGstin());
        m.put("invoiceNumber", app.getInvoiceNumber());
        m.put("totalAmountInr", app.getTotalAmountInr());
        m.put("advanceAmountInr", app.getAdvanceAmountInr());
        m.put("advancePaidInr", app.getAdvancePaidInr());
        m.put("advancePaymentRef", app.getAdvancePaymentRef());
        m.put("balanceAmountInr", app.getBalanceAmountInr());
        m.put("balancePaidInr", app.getBalancePaidInr());
        m.put("balancePaymentRef", app.getBalancePaymentRef());
        m.put("barterDispatchNote", app.getBarterDispatchNote());
        m.put("barterTrackingNumber", app.getBarterTrackingNumber());
        m.put("proofFiles", parseListOfMaps(app.getProofFilesJson()));
        m.put("proofNotes", app.getProofNotes() != null ? app.getProofNotes() : "");
        m.put("proofUploadedAt", app.getProofUploadedAt() != null ? app.getProofUploadedAt().toString() : "");
        m.put("rating", app.getRating());
        m.put("feedback", app.getFeedback() != null ? app.getFeedback() : "");
        m.put("createdAt", app.getCreatedAt() != null ? app.getCreatedAt().toString() : "");
        return m;
    }

    private String generateOpportunityCode() {
        return "EVT-" + (1000 + new Random().nextInt(9000));
    }

    private String generateReferenceCode() {
        return "SPN-" + (1000 + new Random().nextInt(9000));
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<Map<String, Object>> parseListOfMaps(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String trimToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.trim()); } catch (Exception e) { return null; }
    }
    private static Integer parseInt(Object v) {
        if (v == null) return null;
        try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }
    private static BigDecimal parseDecimal(Object v) {
        if (v == null) return null;
        try {
            String s = String.valueOf(v).replace(",", "").trim();
            return s.isEmpty() ? null : new BigDecimal(s);
        } catch (Exception e) { return null; }
    }
}
