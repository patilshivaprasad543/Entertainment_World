package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class BrandCampaignService {

    private static final String MODULE = "BRAND_CAMPAIGN";

    private static final Map<String, Set<String>> CAMPAIGN_TRANSITIONS = Map.of(
            "DRAFT", Set.of("PUBLISHED", "CANCELLED"),
            "PUBLISHED", Set.of("PAUSED", "IN_PROGRESS", "COMPLETED", "CANCELLED"),
            "PAUSED", Set.of("PUBLISHED", "IN_PROGRESS", "CANCELLED"),
            "IN_PROGRESS", Set.of("PAUSED", "COMPLETED", "CANCELLED"),
            "COMPLETED", Set.of(),
            "CANCELLED", Set.of()
    );

    private final BrandCompanyProfileRepository profileRepository;
    private final BrandCampaignRepository campaignRepository;
    private final CampaignInvitationRepository invitationRepository;
    private final CampaignApplicationRepository applicationRepository;
    private final CampaignParticipantRepository participantRepository;
    private final CampaignDeliverableRepository deliverableRepository;
    private final CampaignDeliverableSubmissionRepository submissionRepository;
    private final UserAccountRepository userAccountRepository;
    private final VendorNotificationRepository notificationRepository;
    private final PlatformContractService contractService;
    private final PlatformPaymentService paymentService;
    private final PlatformContractRepository contractRepository;
    private final PlatformPaymentRecordRepository paymentRecordRepository;
    private final CategoryVendorService categoryVendorService;
    private final CategoryVendorQuotationRepository vendorQuotationRepository;
    private final CategoryVendorBookingRepository vendorBookingRepository;
    private final AuditLogService auditLogService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalAvailabilitySyncService availabilitySyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalPlanGuardService planGuardService;

    public BrandCampaignService(
            BrandCompanyProfileRepository profileRepository,
            BrandCampaignRepository campaignRepository,
            CampaignInvitationRepository invitationRepository,
            CampaignApplicationRepository applicationRepository,
            CampaignParticipantRepository participantRepository,
            CampaignDeliverableRepository deliverableRepository,
            CampaignDeliverableSubmissionRepository submissionRepository,
            UserAccountRepository userAccountRepository,
            VendorNotificationRepository notificationRepository,
            PlatformContractService contractService,
            PlatformPaymentService paymentService,
            PlatformContractRepository contractRepository,
            PlatformPaymentRecordRepository paymentRecordRepository,
            CategoryVendorService categoryVendorService,
            CategoryVendorQuotationRepository vendorQuotationRepository,
            CategoryVendorBookingRepository vendorBookingRepository,
            AuditLogService auditLogService) {
        this.profileRepository = profileRepository;
        this.campaignRepository = campaignRepository;
        this.invitationRepository = invitationRepository;
        this.applicationRepository = applicationRepository;
        this.participantRepository = participantRepository;
        this.deliverableRepository = deliverableRepository;
        this.submissionRepository = submissionRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationRepository = notificationRepository;
        this.contractService = contractService;
        this.paymentService = paymentService;
        this.contractRepository = contractRepository;
        this.paymentRecordRepository = paymentRecordRepository;
        this.categoryVendorService = categoryVendorService;
        this.vendorQuotationRepository = vendorQuotationRepository;
        this.vendorBookingRepository = vendorBookingRepository;
        this.auditLogService = auditLogService;
    }

    // ==================== BRAND IDENTITY BRIDGE ====================

    @Transactional
    public BrandCompanyProfile requireOrCreateProfile(UserAccount brand) {
        return profileRepository.findByUserAccount(brand).orElseGet(() -> {
            BrandCompanyProfile p = new BrandCompanyProfile();
            p.setUserAccount(brand);
            p.setBrandName(brand.getOrganizationName() != null && !brand.getOrganizationName().isBlank()
                    ? brand.getOrganizationName() : brand.getFullName());
            p.setPlanType("FREE");
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            return profileRepository.save(p);
        });
    }

    @Transactional
    public Map<String, Object> getBrandProfile(UserAccount brand) {
        BrandCompanyProfile p = requireOrCreateProfile(brand);
        return toProfileMap(p);
    }

    @Transactional
    public Map<String, Object> updateBrandProfile(UserAccount brand, Map<String, Object> body) {
        BrandCompanyProfile p = requireOrCreateProfile(brand);
        if (body.containsKey("brandName") && isNotBlank(str(body.get("brandName")))) {
            p.setBrandName(str(body.get("brandName")).trim());
        }
        if (body.containsKey("legalEntityName")) p.setLegalEntityName(trimOrNull(str(body.get("legalEntityName"))));
        if (body.containsKey("companyType")) p.setCompanyType(trimOrNull(str(body.get("companyType"))));
        if (body.containsKey("industryCategory")) p.setIndustryCategory(trimOrNull(str(body.get("industryCategory"))));
        if (body.containsKey("establishedYear")) p.setEstablishedYear(toNullableInt(body.get("establishedYear")));
        if (body.containsKey("websiteUrl")) p.setWebsiteUrl(trimOrNull(str(body.get("websiteUrl"))));
        if (body.containsKey("instagramHandle")) p.setInstagramHandle(trimOrNull(str(body.get("instagramHandle"))));
        if (body.containsKey("logoUrl")) p.setLogoUrl(trimOrNull(str(body.get("logoUrl"))));
        if (body.containsKey("contactDesignation")) p.setContactDesignation(trimOrNull(str(body.get("contactDesignation"))));
        if (body.containsKey("billingState")) p.setBillingState(trimOrNull(str(body.get("billingState"))));
        if (body.containsKey("aboutCompany")) p.setAboutCompany(trimOrNull(str(body.get("aboutCompany"))));
        p.setUpdatedAt(LocalDateTime.now());
        BrandCompanyProfile saved = profileRepository.save(p);
        auditLogService.record(brand, "UPDATE_BRAND_PROFILE", MODULE, saved.getId(), null, "UPDATED",
                "Updated Brand company profile: " + saved.getBrandName());
        return toProfileMap(saved);
    }

    // ==================== CAMPAIGN MANAGEMENT ====================

    public List<Map<String, Object>> listBrandCampaigns(UserAccount brand, String status) {
        String st = norm(status);
        return campaignRepository.findByBrandOrderByIdDesc(brand).stream()
                .filter(c -> st.isEmpty() || c.getStatus().equalsIgnoreCase(st))
                .map(c -> toCampaignMap(c, null))
                .toList();
    }

    public Map<String, Object> getBrandCampaign(UserAccount brand, Long campaignId) {
        BrandCampaign c = campaignRepository.findByIdAndBrand(campaignId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        return toCampaignMap(c, null);
    }

    @Transactional
    public Map<String, Object> createCampaign(UserAccount brand, Map<String, Object> body) {
        requireOrCreateProfile(brand);
        String title = requireNonBlank(str(body.get("title")), "Campaign title");
        BigDecimal budgetMin = nonNegative(toDecimal(body.get("budgetMin"), BigDecimal.ZERO), "budgetMin");
        BigDecimal budgetMax = nonNegative(toDecimal(body.get("budgetMax"), budgetMin), "budgetMax");
        if (budgetMax.compareTo(budgetMin) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "budgetMax cannot be less than budgetMin.");
        }
        BigDecimal totalBudget = nonNegative(toDecimal(body.get("totalBudget"), budgetMax), "totalBudget");

        LocalDate startDate = parseDate(body.get("startDate"));
        LocalDate endDate = parseDate(body.get("endDate"));
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Campaign endDate cannot be before startDate.");
        }
        LocalDate deadline = parseDate(body.get("applicationDeadline"));
        if (deadline != null && deadline.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Application deadline cannot be in the past.");
        }

        String status = strOrDefault(body.get("status"), "DRAFT").toUpperCase();
        if (!Set.of("DRAFT", "PUBLISHED").contains(status)) {
            status = "DRAFT";
        }

        BrandCampaign c = new BrandCampaign();
        c.setCampaignCode("CMP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        c.setBrand(brand);
        c.setTitle(title);
        c.setDescription(trimOrNull(str(body.get("description"))));
        c.setBrandObjective(trimOrNull(str(body.get("brandObjective"))));
        c.setCampaignType(strOrDefault(body.get("campaignType"), "Brand Promotion"));
        c.setTargetAudience(trimOrNull(str(body.get("targetAudience"))));
        c.setTargetLocations(trimOrNull(str(body.get("targetLocations"))));
        c.setTargetCategories(trimOrNull(str(body.get("targetCategories"))));
        c.setTargetPlatforms(trimOrNull(str(body.get("targetPlatforms"))));
        c.setStartDate(startDate);
        c.setEndDate(endDate);
        c.setApplicationDeadline(deadline);
        c.setBudgetMin(budgetMin);
        c.setBudgetMax(budgetMax);
        c.setTotalBudget(totalBudget);
        c.setDeliverableRequirements(trimOrNull(str(body.get("deliverableRequirements"))));
        c.setBriefNotes(trimOrNull(str(body.get("briefNotes"))));
        c.setProductShippingRequired(toBool(body.get("productShippingRequired"), false));
        c.setStatus(status);
        c.setCreatedAt(LocalDateTime.now());
        c.setUpdatedAt(LocalDateTime.now());

        BrandCampaign saved = campaignRepository.save(c);
        auditLogService.record(brand, "CREATE_BRAND_CAMPAIGN", MODULE, saved.getId(), null, saved.getStatus(),
                "Created campaign " + saved.getCampaignCode() + " (" + saved.getTitle() + ")");

        if ("PUBLISHED".equals(saved.getStatus())) {
            notifyMatchingProfessionals(saved);
        }
        return toCampaignMap(saved, null);
    }

    @Transactional
    public Map<String, Object> updateCampaign(UserAccount brand, Long campaignId, Map<String, Object> body) {
        BrandCampaign c = campaignRepository.findByIdAndBrand(campaignId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (Set.of("COMPLETED", "CANCELLED").contains(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot edit a " + c.getStatus() + " campaign.");
        }
        if (body.containsKey("title") && isNotBlank(str(body.get("title")))) c.setTitle(str(body.get("title")).trim());
        if (body.containsKey("description")) c.setDescription(trimOrNull(str(body.get("description"))));
        if (body.containsKey("brandObjective")) c.setBrandObjective(trimOrNull(str(body.get("brandObjective"))));
        if (body.containsKey("campaignType")) c.setCampaignType(strOrDefault(body.get("campaignType"), c.getCampaignType()));
        if (body.containsKey("targetAudience")) c.setTargetAudience(trimOrNull(str(body.get("targetAudience"))));
        if (body.containsKey("targetLocations")) c.setTargetLocations(trimOrNull(str(body.get("targetLocations"))));
        if (body.containsKey("targetCategories")) c.setTargetCategories(trimOrNull(str(body.get("targetCategories"))));
        if (body.containsKey("targetPlatforms")) c.setTargetPlatforms(trimOrNull(str(body.get("targetPlatforms"))));
        if (body.containsKey("deliverableRequirements")) c.setDeliverableRequirements(trimOrNull(str(body.get("deliverableRequirements"))));
        if (body.containsKey("briefNotes")) c.setBriefNotes(trimOrNull(str(body.get("briefNotes"))));
        if (body.containsKey("totalBudget")) c.setTotalBudget(nonNegative(toDecimal(body.get("totalBudget"), c.getTotalBudget()), "totalBudget"));
        c.setUpdatedAt(LocalDateTime.now());
        BrandCampaign saved = campaignRepository.save(c);
        auditLogService.record(brand, "UPDATE_BRAND_CAMPAIGN", MODULE, saved.getId(), saved.getStatus(), saved.getStatus(),
                "Updated campaign " + saved.getCampaignCode());
        return toCampaignMap(saved, null);
    }

    @Transactional
    public Map<String, Object> updateCampaignStatus(UserAccount brand, Long campaignId, String nextStatusRaw) {
        BrandCampaign c = campaignRepository.findByIdAndBrand(campaignId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        String prev = c.getStatus();
        String next = strOrDefault(nextStatusRaw, "").toUpperCase();
        if (!CAMPAIGN_TRANSITIONS.getOrDefault(prev, Set.of()).contains(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Invalid campaign status transition from " + prev + " to " + next);
        }
        c.setStatus(next);
        c.setUpdatedAt(LocalDateTime.now());
        BrandCampaign saved = campaignRepository.save(c);

        auditLogService.record(brand, "CAMPAIGN_STATUS_" + next, MODULE, saved.getId(), prev, next,
                "Campaign " + saved.getCampaignCode() + " moved from " + prev + " to " + next);

        if ("PUBLISHED".equals(next) && "DRAFT".equals(prev)) {
            notifyMatchingProfessionals(saved);
        } else if (Set.of("PAUSED", "PUBLISHED", "CANCELLED", "COMPLETED").contains(next)) {
            participantRepository.findByCampaignOrderByIdDesc(saved).forEach(part -> {
                if (availabilitySyncService != null && part.getProfessional() != null) {
                    availabilitySyncService.syncForUser(part.getProfessional());
                }
                notificationRepository.save(new VendorNotification(
                        part.getProfessional(),
                        "Campaign Status: " + next + " (" + saved.getCampaignCode() + ")",
                        "Campaign \"" + saved.getTitle() + "\" is now " + next + ".",
                        "BRAND_CAMPAIGN_" + next,
                        saved.getId()
                ));
            });
        }
        return toCampaignMap(saved, null);
    }

    // ==================== PROFESSIONAL & VENDOR DISCOVERY ====================

    public List<Map<String, Object>> discoverProfessionals(
            String category, String city, String q, String experience, Boolean verifiedOnly) {
        String catNorm = norm(category);
        String cityNorm = norm(city);
        String qNorm = norm(q);
        String expNorm = norm(experience);
        boolean onlyApproved = verifiedOnly != null && verifiedOnly;

        return userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR)).stream()
                .filter(u -> !u.isSuspended())
                .filter(u -> !onlyApproved || u.getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(u -> catNorm.isEmpty() || containsIgnoreCase(u.getProfessionalCategory(), catNorm)
                        || containsIgnoreCase(u.getPortfolioOrBio(), catNorm))
                .filter(u -> cityNorm.isEmpty() || containsIgnoreCase(u.getCity(), cityNorm))
                .filter(u -> expNorm.isEmpty() || containsIgnoreCase(u.getExperienceCategory(), expNorm))
                .filter(u -> qNorm.isEmpty()
                        || containsIgnoreCase(u.getFullName(), qNorm)
                        || containsIgnoreCase(u.getProfessionalCategory(), qNorm)
                        || containsIgnoreCase(u.getExperienceCategory(), qNorm)
                        || containsIgnoreCase(u.getPortfolioOrBio(), qNorm)
                        || containsIgnoreCase(u.getCity(), qNorm))
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.getId());
                    m.put("fullName", u.getFullName());
                    m.put("professionalCategory", u.getProfessionalCategory() != null ? u.getProfessionalCategory() : "Professional");
                    m.put("experienceCategory", u.getExperienceCategory() != null ? u.getExperienceCategory() : "");
                    m.put("city", u.getCity() != null ? u.getCity() : "India");
                    m.put("portfolioOrBio", u.getPortfolioOrBio() != null ? u.getPortfolioOrBio() : "");
                    m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
                    return m;
                }).toList();
    }

    public List<Map<String, Object>> discoverVendors(String category, String city, BigDecimal maxBudget, String q) {
        return categoryVendorService.searchServiceVendorsForOrganizer(category, city, maxBudget, q);
    }

    // ==================== INVITATIONS & APPLICATIONS ====================

    @Transactional
    public Map<String, Object> sendInvitation(UserAccount brand, Long campaignId, Map<String, Object> body) {
        BrandCampaign camp = campaignRepository.findByIdAndBrand(campaignId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (Set.of("COMPLETED", "CANCELLED").contains(camp.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot invite professionals to a " + camp.getStatus() + " campaign.");
        }
        Long profId = toLong(body.get("professionalId"));
        if (profId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "professionalId is required.");
        UserAccount prof = userAccountRepository.findById(profId)
                .filter(u -> u.getRole() == UserRole.ACTOR && !u.isSuspended())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional not found."));

        if (participantRepository.existsByCampaignAndProfessionalAndStatusNot(camp, prof, "CANCELLED")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Professional is already a participant in this campaign.");
        }
        if (invitationRepository.existsByCampaignAndProfessionalAndStatusIn(camp, prof, List.of("PENDING", "ACCEPTED"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An active invitation already exists for this professional.");
        }

        BigDecimal comp = nonNegative(toDecimal(body.get("proposedCompensation"), camp.getBudgetMin()), "proposedCompensation");
        CampaignInvitation inv = new CampaignInvitation();
        inv.setInvitationCode("CINV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        inv.setCampaign(camp);
        inv.setBrand(brand);
        inv.setProfessional(prof);
        inv.setBrief(strOrDefault(body.get("brief"), camp.getDescription()));
        inv.setProposedCompensation(comp);
        inv.setStatus("PENDING");
        inv.setCreatedAt(LocalDateTime.now());
        inv.setUpdatedAt(LocalDateTime.now());

        CampaignInvitation saved = invitationRepository.save(inv);
        auditLogService.record(brand, "BRAND_CAMPAIGN_INVITE", MODULE, saved.getId(), null, "PENDING",
                "Invited professional #" + prof.getId() + " to campaign " + camp.getCampaignCode());

        notificationRepository.save(new VendorNotification(
                prof,
                "New Brand Campaign Invitation (" + saved.getInvitationCode() + ")",
                getBrandDisplayName(brand) + " invited you to \"" + camp.getTitle() + "\" (₹" + comp + ")",
                "BRAND_CAMPAIGN_INVITATION",
                saved.getId()
        ));
        return toInvitationMap(saved);
    }

    public List<Map<String, Object>> listBrandInvitations(UserAccount brand, Long campaignId) {
        List<CampaignInvitation> list = campaignId != null
                ? invitationRepository.findByCampaignOrderByIdDesc(
                        campaignRepository.findByIdAndBrand(campaignId, brand)
                                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found.")))
                : invitationRepository.findByBrandOrderByIdDesc(brand);
        return list.stream().map(this::toInvitationMap).toList();
    }

    @Transactional
    public Map<String, Object> cancelInvitation(UserAccount brand, Long invitationId) {
        CampaignInvitation inv = invitationRepository.findByIdAndBrand(invitationId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        if (!"PENDING".equals(inv.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only PENDING invitations can be cancelled.");
        }
        inv.setStatus("CANCELLED");
        inv.setUpdatedAt(LocalDateTime.now());
        CampaignInvitation saved = invitationRepository.save(inv);
        if (availabilitySyncService != null && saved.getProfessional() != null) {
            availabilitySyncService.syncForUser(saved.getProfessional());
        }
        auditLogService.record(brand, "BRAND_INVITATION_CANCEL", MODULE, saved.getId(), "PENDING", "CANCELLED",
                "Cancelled invitation " + saved.getInvitationCode());
        return toInvitationMap(saved);
    }

    public List<Map<String, Object>> listBrandApplications(UserAccount brand, Long campaignId) {
        List<CampaignApplication> list = campaignId != null
                ? applicationRepository.findByCampaignOrderByIdDesc(
                        campaignRepository.findByIdAndBrand(campaignId, brand)
                                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found.")))
                : applicationRepository.findByBrandOrderByIdDesc(brand);
        return list.stream().map(this::toApplicationMap).toList();
    }

    @Transactional
    public Map<String, Object> updateApplicationStatus(UserAccount brand, Long applicationId, Map<String, Object> body) {
        CampaignApplication app = applicationRepository.findByIdAndBrand(applicationId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if ("WITHDRAWN".equals(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Application was withdrawn by the professional.");
        }
        String next = strOrDefault(body.get("status"), "").toUpperCase();
        if (!Set.of("SHORTLISTED", "SELECTED", "REJECTED").contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status. Use SHORTLISTED, SELECTED, or REJECTED.");
        }
        String prev = app.getStatus();
        app.setStatus(next);
        app.setReviewNotes(trimOrNull(str(body.get("reviewNotes"))));
        app.setUpdatedAt(LocalDateTime.now());

        if ("SELECTED".equals(next)) {
            BigDecimal agreed = nonNegative(
                    toDecimal(body.get("agreedCompensation"), app.getExpectedCompensation()), "agreedCompensation");
            ensureParticipant(app.getCampaign(), brand, app.getProfessional(), "APPLICATION", app.getId(), agreed);
            if (availabilitySyncService != null && app.getProfessional() != null) {
                availabilitySyncService.syncForUser(app.getProfessional());
            }
        }

        CampaignApplication saved = applicationRepository.save(app);
        auditLogService.record(brand, "BRAND_APPLICATION_" + next, MODULE, saved.getId(), prev, next,
                "Updated application " + saved.getApplicationCode() + " to " + next);

        notificationRepository.save(new VendorNotification(
                saved.getProfessional(),
                "Campaign Application " + next + " (" + saved.getApplicationCode() + ")",
                getBrandDisplayName(brand) + " marked your application for \"" + saved.getCampaign().getTitle() + "\" as " + next,
                "BRAND_APPLICATION_" + next,
                saved.getId()
        ));
        return toApplicationMap(saved);
    }

    public List<Map<String, Object>> listCampaignParticipants(UserAccount brand, Long campaignId) {
        List<CampaignParticipant> list = campaignId != null
                ? participantRepository.findByCampaignOrderByIdDesc(
                        campaignRepository.findByIdAndBrand(campaignId, brand)
                                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found.")))
                : participantRepository.findByBrandOrderByIdDesc(brand);
        return list.stream().map(this::toParticipantMap).toList();
    }

    // ==================== DELIVERABLES & REVIEW WORKFLOW ====================

    @Transactional
    public Map<String, Object> assignDeliverable(UserAccount brand, Long campaignId, Map<String, Object> body) {
        BrandCampaign camp = campaignRepository.findByIdAndBrand(campaignId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        Long profId = toLong(body.get("professionalId"));
        if (profId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "professionalId is required.");
        UserAccount prof = userAccountRepository.findById(profId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional not found."));
        CampaignParticipant participant = participantRepository.findByCampaignAndProfessional(camp, prof)
                .filter(p -> !"CANCELLED".equals(p.getStatus()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Professional is not an active participant in this campaign."));

        String title = requireNonBlank(str(body.get("title")), "Deliverable title");
        CampaignDeliverable d = new CampaignDeliverable();
        d.setDeliverableCode("CDEL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        d.setCampaign(camp);
        d.setBrand(brand);
        d.setProfessional(prof);
        d.setParticipant(participant);
        d.setTitle(title);
        d.setDescription(trimOrNull(str(body.get("description"))));
        d.setPlatform(strOrDefault(body.get("platform"), "Instagram"));
        d.setContentType(strOrDefault(body.get("contentType"), "Reel"));
        d.setQuantity(Math.max(1, toInt(body.get("quantity"), 1)));
        d.setDueDate(parseDate(body.get("dueDate")));
        d.setSubmissionStatus("PENDING");
        d.setHistoryLog(nowIso() + " - Assigned by " + getBrandDisplayName(brand));
        d.setCreatedAt(LocalDateTime.now());
        d.setUpdatedAt(LocalDateTime.now());

        CampaignDeliverable saved = deliverableRepository.save(d);
        auditLogService.record(brand, "ASSIGN_CAMPAIGN_DELIVERABLE", MODULE, saved.getId(), null, "PENDING",
                "Assigned deliverable " + saved.getDeliverableCode() + " to professional #" + prof.getId());

        notificationRepository.save(new VendorNotification(
                prof,
                "New Campaign Deliverable Assigned (" + saved.getDeliverableCode() + ")",
                getBrandDisplayName(brand) + " assigned \"" + saved.getTitle() + "\" for \"" + camp.getTitle() + "\"",
                "BRAND_DELIVERABLE_ASSIGNED",
                saved.getId()
        ));
        return toDeliverableMap(saved);
    }

    public List<Map<String, Object>> listBrandDeliverables(UserAccount brand, Long campaignId) {
        List<CampaignDeliverable> list = campaignId != null
                ? deliverableRepository.findByCampaignOrderByIdDesc(
                        campaignRepository.findByIdAndBrand(campaignId, brand)
                                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found.")))
                : deliverableRepository.findByBrandOrderByIdDesc(brand);
        return list.stream().map(this::toDeliverableMap).toList();
    }

    @Transactional
    public Map<String, Object> reviewDeliverable(UserAccount brand, Long deliverableId, Map<String, Object> body) {
        CampaignDeliverable d = deliverableRepository.findByIdAndBrand(deliverableId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found."));
        String next = strOrDefault(body.get("status"), "").toUpperCase();
        if (!Set.of("UNDER_REVIEW", "REVISION_REQUESTED", "APPROVED", "REJECTED", "COMPLETED").contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid review status.");
        }
        if ("PENDING".equals(d.getSubmissionStatus()) && Set.of("APPROVED", "REVISION_REQUESTED", "REJECTED").contains(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot review a deliverable that has not been submitted yet.");
        }

        String prev = d.getSubmissionStatus();
        String comments = trimOrNull(str(body.get("reviewComments")));
        d.setSubmissionStatus(next);
        d.setReviewComments(comments);
        if ("APPROVED".equals(next) || "COMPLETED".equals(next)) {
            d.setApprovedAt(LocalDateTime.now());
        }
        d.setUpdatedAt(LocalDateTime.now());
        String logLine = nowIso() + " - Brand " + next + (comments != null ? " (" + comments + ")" : "");
        d.setHistoryLog(d.getHistoryLog() == null ? logLine : d.getHistoryLog() + "\n" + logLine);
        CampaignDeliverable saved = deliverableRepository.save(d);

        List<CampaignDeliverableSubmission> subs = submissionRepository.findByDeliverableOrderByVersionNumberDesc(saved);
        if (!subs.isEmpty()) {
            CampaignDeliverableSubmission latest = subs.get(0);
            latest.setReviewStatus(next);
            latest.setReviewComments(comments);
            latest.setReviewedBy(brand);
            latest.setReviewedAt(LocalDateTime.now());
            submissionRepository.save(latest);
        }

        auditLogService.record(brand, "DELIVERABLE_" + next, MODULE, saved.getId(), prev, next,
                "Deliverable " + saved.getDeliverableCode() + " reviewed as " + next);

        notificationRepository.save(new VendorNotification(
                saved.getProfessional(),
                "Deliverable " + next + " (" + saved.getDeliverableCode() + ")",
                getBrandDisplayName(brand) + " marked \"" + saved.getTitle() + "\" as " + next
                        + (comments != null ? ": " + comments : ""),
                "BRAND_DELIVERABLE_" + next,
                saved.getId()
        ));
        return toDeliverableMap(saved);
    }

    // ==================== VENDOR INTEGRATION (PHASE 5 REUSE) ====================

    @Transactional
    public Map<String, Object> sendVendorEnquiry(UserAccount brand, Long vendorId, Map<String, Object> body) {
        Map<String, Object> payload = new LinkedHashMap<>(body);
        Long campaignId = toLong(body.get("campaignId"));
        if (campaignId != null) {
            BrandCampaign camp = campaignRepository.findByIdAndBrand(campaignId, brand)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
            payload.remove("eventId");
            payload.put("eventName", "[CAMP:" + camp.getCampaignCode() + "] " + camp.getTitle());
            String existingNotes = trimOrNull(str(body.get("notes")));
            payload.put("notes", "[CAMP_ID:" + camp.getId() + "]" + (existingNotes != null ? " " + existingNotes : ""));
        }
        return categoryVendorService.sendServiceVendorEnquiry(brand, vendorId, payload);
    }

    public List<Map<String, Object>> listBrandVendorBookings(UserAccount brand) {
        return categoryVendorService.listOrganizerServiceBookings(brand);
    }

    public List<Map<String, Object>> listBrandVendorQuotations(UserAccount brand) {
        return categoryVendorService.listOrganizerServiceQuotations(brand);
    }

    @Transactional
    public Map<String, Object> respondToVendorQuotation(UserAccount brand, Long quotationId, String action, String note) {
        return categoryVendorService.respondToServiceQuotation(brand, quotationId, action, note);
    }

    // ==================== CONTRACTS, PAYMENTS & REPORTS ====================

    @Transactional
    public Map<String, Object> createCampaignContract(UserAccount brand, Long campaignId, Map<String, Object> body) {
        BrandCampaign camp = campaignRepository.findByIdAndBrand(campaignId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        Long secondPartyId = toLong(body.get("secondPartyId"));
        if (secondPartyId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "secondPartyId is required.");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("secondPartyId", secondPartyId);
        payload.put("relatedModule", MODULE);
        payload.put("relatedRecordId", camp.getId());
        payload.put("contractType", strOrDefault(body.get("contractType"), "BRAND_CAMPAIGN_PARTICIPANT"));
        payload.put("serviceDetails", strOrDefault(body.get("serviceDetails"),
                camp.getTitle() + " (" + camp.getCampaignCode() + ")"));
        BigDecimal agreedAmt = nonNegative(toDecimal(body.get("agreedAmount"), camp.getBudgetMin()), "agreedAmount");
        payload.put("agreedAmount", agreedAmt);
        if (camp.getStartDate() != null) payload.put("startDate", camp.getStartDate().toString());
        if (camp.getEndDate() != null) payload.put("endDate", camp.getEndDate().toString());
        payload.put("termsAndConditions", strOrDefault(body.get("termsAndConditions"),
                "Standard Entertainment World Brand Campaign Agreement."));
        payload.put("contractStatus", strOrDefault(body.get("contractStatus"), "SENT"));
        Map<String, Object> contract = contractService.createContract(brand, payload);

        if (agreedAmt.compareTo(BigDecimal.ZERO) > 0 && toBool(body.get("createPaymentRecord"), true)) {
            List<PlatformPaymentRecord> existingPending = paymentRecordRepository.findByParticipantId(brand.getId()).stream()
                    .filter(pr -> pr.getPayer() != null && Objects.equals(pr.getPayer().getId(), brand.getId()))
                    .filter(pr -> pr.getReceiver() != null && Objects.equals(pr.getReceiver().getId(), secondPartyId))
                    .filter(pr -> MODULE.equalsIgnoreCase(pr.getRelatedModule()) && Objects.equals(pr.getRelatedRecordId(), camp.getId()))
                    .filter(pr -> !"PAID".equalsIgnoreCase(pr.getPaymentStatus()))
                    .toList();
            if (!existingPending.isEmpty()) {
                PlatformPaymentRecord primary = existingPending.get(0);
                BigDecimal paidSoFar = primary.getPaidAmount() != null ? primary.getPaidAmount() : BigDecimal.ZERO;
                primary.setTotalAmount(agreedAmt);
                primary.setPendingAmount(agreedAmt.subtract(paidSoFar).max(BigDecimal.ZERO));
                primary.setUpdatedAt(LocalDateTime.now());
                paymentRecordRepository.save(primary);
            } else {
                Map<String, Object> payPayload = new LinkedHashMap<>();
                payPayload.put("receiverId", secondPartyId);
                payPayload.put("relatedModule", MODULE);
                payPayload.put("relatedRecordId", camp.getId());
                payPayload.put("totalAmount", agreedAmt);
                payPayload.put("advanceAmount", toDecimal(body.get("advanceAmount"), BigDecimal.ZERO));
                payPayload.put("paidAmount", BigDecimal.ZERO);
                payPayload.put("paymentStatus", "PENDING");
                payPayload.put("description", "Brand Campaign Fee: " + camp.getTitle()
                        + (contract.get("contractNumber") != null ? " (" + contract.get("contractNumber") + ")" : ""));
                paymentService.createRecord(brand, payPayload);
            }
        }
        return contract;
    }

    public List<Map<String, Object>> listBrandContracts(UserAccount brand) {
        return contractService.listForUser(brand, MODULE, null);
    }

    @Transactional
    public Map<String, Object> createCampaignPayment(UserAccount brand, Long campaignId, Map<String, Object> body) {
        BrandCampaign camp = campaignRepository.findByIdAndBrand(campaignId, brand)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        Long receiverId = toLong(body.get("receiverId"));
        if (receiverId == null) {
            String receiverEmail = trimOrNull(str(body.get("receiverEmail")));
            if (receiverEmail != null) {
                receiverId = userAccountRepository.findFirstByEmailIgnoreCase(receiverEmail)
                        .map(UserAccount::getId)
                        .orElse(null);
            }
        }
        Map<String, Object> payload = new LinkedHashMap<>(body);
        payload.put("relatedModule", MODULE);
        payload.put("relatedRecordId", camp.getId());
        if (!payload.containsKey("paymentStatus") || payload.get("paymentStatus") == null) {
            payload.put("paymentStatus", "PENDING");
        }
        if (!payload.containsKey("paidAmount") || payload.get("paidAmount") == null) {
            payload.put("paidAmount", BigDecimal.ZERO);
        }
        if (receiverId != null) {
            payload.put("receiverId", receiverId);
            BigDecimal totalAmount = toDecimal(payload.get("totalAmount"), toDecimal(payload.get("amountInr"), BigDecimal.ZERO));
            BigDecimal paidAmount = toDecimal(payload.get("paidAmount"), BigDecimal.ZERO);
            String descText = strOrDefault(payload.get("description"), strOrDefault(payload.get("title"), ""));
            validateBrandPaymentContractCap(brand, receiverId, campaignId, extractBrandContractCode(descText), totalAmount, paidAmount);
        }
        return paymentService.createRecord(brand, payload);
    }

    public List<Map<String, Object>> listBrandPayments(UserAccount brand) {
        return paymentService.listForUser(brand, MODULE, null);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listBrandPaymentsOverview(UserAccount brand) {
        List<BrandCampaign> campaigns = campaignRepository.findByBrandOrderByIdDesc(brand);
        Map<Long, BrandCampaign> campById = new HashMap<>();
        for (BrandCampaign c : campaigns) {
            campById.put(c.getId(), c);
        }

        List<PlatformContract> brandContracts = contractRepository.findByPartyId(brand.getId()).stream()
                .filter(c -> c.getFirstParty() != null && Objects.equals(c.getFirstParty().getId(), brand.getId()))
                .filter(c -> c.getRelatedModule() != null && c.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                .toList();
        Map<Long, PlatformContract> contractByProId = new HashMap<>();
        for (PlatformContract c : brandContracts) {
            if (c.getSecondParty() != null && !contractByProId.containsKey(c.getSecondParty().getId())) {
                contractByProId.put(c.getSecondParty().getId(), c);
            }
        }

        List<PlatformPaymentRecord> raw = paymentRecordRepository.findByParticipantId(brand.getId()).stream()
                .filter(p -> p.getPayer() != null && Objects.equals(p.getPayer().getId(), brand.getId()))
                .filter(p -> p.getRelatedModule() != null && p.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .toList();

        BigDecimal paidInr = BigDecimal.ZERO;
        BigDecimal pendingInr = BigDecimal.ZERO;
        List<Map<String, Object>> payments = new ArrayList<>();
        Map<Long, List<Map<String, Object>>> paymentsByProId = new HashMap<>();
        for (PlatformPaymentRecord p : raw) {
            BigDecimal total = p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO;
            BigDecimal paid = p.getPaidAmount() != null ? p.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal pending = p.getPendingAmount() != null ? p.getPendingAmount() : total.subtract(paid).max(BigDecimal.ZERO);
            paidInr = paidInr.add(paid);
            pendingInr = pendingInr.add(pending);
            BrandCampaign camp = p.getRelatedRecordId() != null ? campById.get(p.getRelatedRecordId()) : null;
            Long proId = p.getReceiver() != null ? p.getReceiver().getId() : null;
            PlatformContract ct = proId != null ? contractByProId.get(proId) : null;
            boolean ctSigned = isContractSigned(ct);
            String ctStatus = ct != null ? ct.getContractStatus() : null;
            if (!ctSigned && brandProfessionalContractRepo != null && proId != null) {
                List<com.talentplatform.brand.model.BrandProfessionalContract> bpList =
                        brandProfessionalContractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(proId);
                if (bpList.isEmpty() && p.getReceiver().getEmail() != null) {
                    bpList = brandProfessionalContractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(p.getReceiver().getEmail());
                }
                for (com.talentplatform.brand.model.BrandProfessionalContract bpc : bpList) {
                    String bSt = bpc.getStatus() == null ? "" : bpc.getStatus().trim().toUpperCase(Locale.ROOT);
                    if (Set.of("PROFESSIONAL_SIGNED", "ACTIVE", "COMPLETED").contains(bSt)) {
                        ctSigned = true;
                        ctStatus = bSt;
                        break;
                    }
                }
            }
            Map<String, Object> row = toBrandPaymentMap(p, camp);
            row.put("contractSigned", ctSigned);
            row.put("contractStatus", ctStatus);
            payments.add(row);
            if (proId != null) {
                paymentsByProId.computeIfAbsent(proId, k -> new ArrayList<>()).add(row);
            }
        }

        List<CampaignParticipant> participants = participantRepository.findByBrandOrderByIdDesc(brand);
        Map<Long, Map<String, Object>> proMap = new LinkedHashMap<>();
        for (CampaignParticipant cp : participants) {
            if (cp.getProfessional() == null) continue;
            Long pid = cp.getProfessional().getId();
            if (!proMap.containsKey(pid)) {
                PlatformContract ct = contractByProId.get(pid);
                boolean signed = isContractSigned(ct);
                BigDecimal agreed = cp.getAgreedCompensation() != null ? cp.getAgreedCompensation() : BigDecimal.ZERO;
                BigDecimal contractedAmt = ct != null && ct.getAgreedAmount() != null ? ct.getAgreedAmount() : agreed;
                List<Map<String, Object>> proPayments = paymentsByProId.getOrDefault(pid, List.of());
                BigDecimal proPaid = proPayments.stream()
                        .map(pm -> pm.get("paidAmount") instanceof BigDecimal bd ? bd : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal proPending = contractedAmt.subtract(proPaid).max(BigDecimal.ZERO);

                Map<String, Object> pm = new LinkedHashMap<>();
                pm.put("professionalId", pid);
                pm.put("professionalName", cp.getProfessional().getFullName());
                pm.put("professionalEmail", cp.getProfessional().getEmail());
                pm.put("campaignId", cp.getCampaign() != null ? cp.getCampaign().getId() : null);
                pm.put("campaignTitle", cp.getCampaign() != null ? cp.getCampaign().getTitle() : "");
                pm.put("agreedCompensation", agreed);
                pm.put("contractId", ct != null ? ct.getId() : null);
                pm.put("contractNumber", ct != null ? ct.getContractNumber() : null);
                pm.put("contractStatus", ct != null ? ct.getContractStatus() : null);
                pm.put("contractSigned", signed);
                pm.put("signedAt", ct != null && ct.getAcceptedAt() != null ? ct.getAcceptedAt().toString() : "");
                pm.put("contractedInr", contractedAmt);
                pm.put("paidInr", proPaid);
                pm.put("pendingInr", proPending);
                pm.put("payments", proPayments);
                proMap.put(pid, pm);
            }
        }

        List<Map<String, Object>> campaignOptions = campaigns.stream().map(c -> {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", c.getId());
            cm.put("title", c.getTitle());
            cm.put("budget", c.getTotalBudget());
            cm.put("status", c.getStatus());
            return cm;
        }).toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalEntries", payments.size());
        summary.put("paidInr", paidInr);
        summary.put("pendingInr", pendingInr);
        summary.put("totalInr", paidInr.add(pendingInr));

        List<Map<String, Object>> agreements = new ArrayList<>(proMap.values());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("payments", payments);
        out.put("summary", summary);
        out.put("campaigns", campaignOptions);
        out.put("professionals", agreements);
        out.put("agreements", agreements);
        return out;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.BrandProfessionalContractRepository brandProfessionalContractRepo;

    private void validateBrandPaymentContractCap(UserAccount brand, Long receiverId, Long campaignId,
            String contractCode, BigDecimal totalAmount, BigDecimal paidAmount) {
        requireSignedBrandContract(brand, receiverId, campaignId);
        BigDecimal contractCap = resolveSignedBrandContractAmount(brand, receiverId, campaignId, contractCode);
        if (contractCap.compareTo(BigDecimal.ZERO) > 0) {
            final Long targetReceiverId = receiverId;
            final String targetCode = contractCode != null ? contractCode.trim().toUpperCase(Locale.ROOT) : null;
            BigDecimal alreadyPaidTotal = paymentRecordRepository.findByParticipantId(brand.getId()).stream()
                    .filter(pr -> pr.getPayer() != null && Objects.equals(pr.getPayer().getId(), brand.getId()))
                    .filter(pr -> pr.getReceiver() != null && Objects.equals(pr.getReceiver().getId(), targetReceiverId))
                    .filter(pr -> pr.getRelatedModule() != null && pr.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                    .filter(pr -> {
                        if (targetCode != null) {
                            String d = pr.getDescription() != null ? pr.getDescription().toUpperCase(Locale.ROOT) : "";
                            return d.contains(targetCode);
                        }
                        return extractBrandContractCode(pr.getDescription()) == null;
                    })
                    .map(pr -> pr.getPaidAmount() != null ? pr.getPaidAmount() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal gstAllowance = alreadyPaidTotal.compareTo(BigDecimal.ZERO) == 0
                    ? contractCap.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            BigDecimal remainingCap = contractCap.add(gstAllowance).subtract(alreadyPaidTotal).max(BigDecimal.ZERO);
            if (remainingCap.compareTo(BigDecimal.ZERO) == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Payment is already completed for the full contracted amount (₹" + contractCap + ").");
            }
            if (paidAmount != null && paidAmount.compareTo(BigDecimal.ZERO) > 0 && paidAmount.compareTo(remainingCap) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Payment amount (₹" + paidAmount + ") exceeds the remaining contract balance"
                                + (gstAllowance.compareTo(BigDecimal.ZERO) > 0 ? " with 18% GST" : "")
                                + " (₹" + remainingCap + " of ₹" + contractCap.add(gstAllowance) + ").");
            }
            if ((paidAmount == null || paidAmount.compareTo(BigDecimal.ZERO) == 0)
                    && totalAmount != null && totalAmount.compareTo(contractCap.add(gstAllowance)) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Total amount (₹" + totalAmount + ") exceeds the contracted amount"
                                + (gstAllowance.compareTo(BigDecimal.ZERO) > 0 ? " with 18% GST" : "")
                                + " (₹" + contractCap.add(gstAllowance) + ").");
            }
        }
    }

    @Transactional
    public Map<String, Object> createBrandPayment(UserAccount brand, Map<String, Object> body) {
        Long campaignId = toLong(body.get("campaignId"));
        BrandCampaign camp = null;
        if (campaignId != null) {
            camp = campaignRepository.findByIdAndBrand(campaignId, brand)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        }
        Long receiverId = toLong(body.get("receiverId"));
        if (receiverId == null) {
            String receiverEmail = trimOrNull(str(body.get("receiverEmail")));
            if (receiverEmail != null) {
                receiverId = userAccountRepository.findFirstByEmailIgnoreCase(receiverEmail)
                        .map(UserAccount::getId)
                        .orElse(null);
            }
        }
        if (receiverId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "receiverId (professional) is required.");
        }
        BigDecimal totalAmount = toDecimal(body.get("totalAmount"), toDecimal(body.get("amountInr"), BigDecimal.ZERO));
        if (totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero.");
        }
        String status = strOrDefault(body.get("paymentStatus"), "PENDING").toUpperCase(Locale.ROOT);
        BigDecimal advAmount = toDecimal(body.get("advanceAmount"), BigDecimal.ZERO);
        BigDecimal paidAmount = toDecimal(body.get("paidAmount"), null);
        if (paidAmount == null) {
            if ("PAID".equals(status)) {
                paidAmount = totalAmount;
            } else if ("ADVANCE_PAID".equals(status)) {
                paidAmount = advAmount.compareTo(BigDecimal.ZERO) > 0 ? advAmount : totalAmount;
            } else {
                paidAmount = BigDecimal.ZERO;
            }
        }
        if ("ADVANCE_PAID".equals(status) && advAmount.compareTo(BigDecimal.ZERO) == 0 && paidAmount.compareTo(BigDecimal.ZERO) > 0) {
            advAmount = paidAmount;
        }
        String title = strOrDefault(body.get("title"),
                strOrDefault(body.get("description"),
                        camp != null ? ("Brand Campaign Fee: " + camp.getTitle()) : "Brand Collaboration Fee"));
        String notes = strOrDefault(body.get("notes"), "");
        String desc = notes.isBlank() ? title : (title + " — " + notes);
        Long targetRelatedId = camp != null ? camp.getId() : receiverId;
        String contractCode = extractBrandContractCode(desc);
        validateBrandPaymentContractCap(brand, receiverId, campaignId, contractCode, totalAmount, paidAmount);

        // Consolidate with any existing unsettled payment record for the same contract/campaign & professional
        final Long targetReceiverIdFinal = receiverId;
        final Long campIdFinal = camp != null ? camp.getId() : null;
        List<PlatformPaymentRecord> existingUnsettled = paymentRecordRepository.findByParticipantId(brand.getId()).stream()
                .filter(pr -> pr.getPayer() != null && Objects.equals(pr.getPayer().getId(), brand.getId()))
                .filter(pr -> pr.getReceiver() != null && Objects.equals(pr.getReceiver().getId(), targetReceiverIdFinal))
                .filter(pr -> pr.getRelatedModule() != null && pr.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                .filter(pr -> !"PAID".equalsIgnoreCase(pr.getPaymentStatus()))
                .filter(pr -> {
                    if (contractCode != null) {
                        String prDesc = pr.getDescription() != null ? pr.getDescription().toUpperCase(Locale.ROOT) : "";
                        if (prDesc.contains(contractCode)) return true;
                    }
                    if (campIdFinal != null && Objects.equals(pr.getRelatedRecordId(), campIdFinal)) return true;
                    return campIdFinal == null && contractCode == null && Objects.equals(pr.getRelatedRecordId(), targetRelatedId);
                })
                .toList();

        if (!existingUnsettled.isEmpty()) {
            // Prefer an existing record that already has partial/advance payments; otherwise the newest PENDING one
            PlatformPaymentRecord primary = existingUnsettled.stream()
                    .filter(pr -> pr.getPaidAmount() != null && pr.getPaidAmount().compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .orElse(existingUnsettled.get(0));
            if (paidAmount.compareTo(BigDecimal.ZERO) == 0) {
                return toBrandPaymentMap(primary, camp);
            }
            Map<String, Object> upd = new LinkedHashMap<>();
            upd.put("incremental", true);
            upd.put("paidAmount", paidAmount);
            if ("ADVANCE_PAID".equals(status)) {
                upd.put("paymentType", "ADVANCE");
            } else if ("PARTIALLY_PAID".equals(status)) {
                upd.put("paymentType", "PARTIAL");
            } else if ("PAID".equals(status)) {
                upd.put("paymentType", "FULL");
            }
            upd.put("paymentMethod", strOrDefault(body.get("paymentMethod"), "UPI"));
            upd.put("paymentDate", strOrDefault(body.get("paymentDate"), LocalDate.now().toString()));
            if (!notes.isBlank()) {
                upd.put("notes", notes);
            }
            Map<String, Object> updated = updateCampaignPaymentStatus(brand, primary.getId(), upd);
            // Clean up any redundant zero-paid PENDING placeholders for the exact same item
            for (PlatformPaymentRecord dup : existingUnsettled) {
                if (!Objects.equals(dup.getId(), primary.getId())
                        && "PENDING".equalsIgnoreCase(dup.getPaymentStatus())
                        && (dup.getPaidAmount() == null || dup.getPaidAmount().compareTo(BigDecimal.ZERO) == 0)) {
                    paymentRecordRepository.delete(dup);
                }
            }
            return updated;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("receiverId", receiverId);
        payload.put("relatedModule", MODULE);
        payload.put("relatedRecordId", targetRelatedId);
        payload.put("totalAmount", totalAmount);
        payload.put("advanceAmount", advAmount);
        payload.put("paidAmount", paidAmount);
        payload.put("paymentStatus", status);
        payload.put("paymentMethod", strOrDefault(body.get("paymentMethod"), "UPI"));
        payload.put("paymentDate", strOrDefault(body.get("paymentDate"), LocalDate.now().toString()));
        payload.put("description", desc.length() > 500 ? desc.substring(0, 500) : desc);

        Map<String, Object> created = paymentService.createRecord(brand, payload);
        if (camp != null) {
            created.put("campaignTitle", camp.getTitle());
        }
        return created;
    }

    private String extractBrandContractCode(String text) {
        if (text == null || text.isBlank()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(EW-CON-\\d+)\\b", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text);
        return m.find() ? m.group(1).toUpperCase(Locale.ROOT) : null;
    }

    @Transactional
    public Map<String, Object> updateCampaignPaymentStatus(UserAccount brand, Long paymentId, Map<String, Object> body) {
        PlatformPaymentRecord existing = paymentRecordRepository.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        if (!Objects.equals(existing.getPayer().getId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to update this payment record.");
        }
        Map<String, Object> payload = new LinkedHashMap<>(body);
        String reqStatus = strOrDefault(body.get("paymentStatus"), "").toUpperCase(Locale.ROOT);
        String payType = strOrDefault(body.get("paymentType"), "").toUpperCase(Locale.ROOT);
        if (Set.of("PAID", "ADVANCE_PAID", "PARTIALLY_PAID").contains(reqStatus) || Set.of("ADVANCE", "PARTIAL", "FULL").contains(payType)) {
            requireSignedBrandContract(brand, existing.getReceiver() != null ? existing.getReceiver().getId() : null, existing.getRelatedRecordId());
        }
        BigDecimal totalAmt = existing.getTotalAmount() != null ? existing.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal curPaid = existing.getPaidAmount() != null ? existing.getPaidAmount() : BigDecimal.ZERO;
        if (Boolean.TRUE.equals(body.get("incremental")) && body.get("paidAmount") != null) {
            BigDecimal addAmt = toDecimal(body.get("paidAmount"), BigDecimal.ZERO).max(BigDecimal.ZERO);
            BigDecimal nextPaid = curPaid.add(addAmt);
            BigDecimal gstAllowance = curPaid.compareTo(BigDecimal.ZERO) == 0
                    ? totalAmt.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            BigDecimal maxTotalWithGst = totalAmt.add(gstAllowance);
            if (totalAmt.compareTo(BigDecimal.ZERO) > 0 && nextPaid.compareTo(maxTotalWithGst) > 0) {
                BigDecimal remAllowed = maxTotalWithGst.subtract(curPaid).max(BigDecimal.ZERO);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Payment amount (₹" + addAmt + ") exceeds the remaining contract balance"
                                + (gstAllowance.compareTo(BigDecimal.ZERO) > 0 ? " with 18% GST" : "")
                                + " (₹" + remAllowed + ").");
            }
            payload.put("paidAmount", nextPaid);
            BigDecimal rem = totalAmt.subtract(nextPaid).max(BigDecimal.ZERO);
            if (rem.compareTo(BigDecimal.ZERO) == 0 && totalAmt.compareTo(BigDecimal.ZERO) > 0) {
                payload.put("paymentStatus", "PAID");
            } else if ("ADVANCE".equals(payType)) {
                payload.put("paymentStatus", "ADVANCE_PAID");
                if (existing.getAdvanceAmount() == null || existing.getAdvanceAmount().compareTo(BigDecimal.ZERO) == 0) {
                    existing.setAdvanceAmount(addAmt);
                    paymentRecordRepository.save(existing);
                }
            } else if (nextPaid.compareTo(BigDecimal.ZERO) > 0) {
                payload.put("paymentStatus", "PARTIALLY_PAID");
            }
        } else if ("PAID".equals(reqStatus) && (!payload.containsKey("paidAmount") || payload.get("paidAmount") == null)) {
            payload.put("paidAmount", existing.getTotalAmount());
        }
        return paymentService.updatePaymentStatus(brand, paymentId, payload);
    }

    private boolean isContractSigned(PlatformContract c) {
        if (c == null) return false;
        if (c.isAcceptedBySecondParty()) return true;
        String st = c.getContractStatus() == null ? "" : c.getContractStatus().trim().toUpperCase(Locale.ROOT);
        return Set.of("ACCEPTED", "SIGNED", "ACTIVE", "COMPLETED").contains(st);
    }

    private void requireSignedBrandContract(UserAccount brand, Long professionalId, Long campaignId) {
        boolean signed = contractRepository.findByPartyId(brand.getId()).stream()
                .filter(c -> c.getFirstParty() != null && Objects.equals(c.getFirstParty().getId(), brand.getId()))
                .filter(c -> c.getRelatedModule() != null && c.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                .filter(c -> (professionalId != null && c.getSecondParty() != null && Objects.equals(c.getSecondParty().getId(), professionalId))
                        || (campaignId != null && Objects.equals(c.getRelatedRecordId(), campaignId)))
                .anyMatch(this::isContractSigned);
        if (!signed && brandProfessionalContractRepo != null && professionalId != null) {
            List<com.talentplatform.brand.model.BrandProfessionalContract> proContracts =
                    brandProfessionalContractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(professionalId);
            if (proContracts.isEmpty()) {
                String proEmail = userAccountRepository.findById(professionalId)
                        .map(UserAccount::getEmail)
                        .orElse(null);
                if (proEmail != null && !proEmail.isBlank()) {
                    proContracts = brandProfessionalContractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(proEmail);
                }
            }
            signed = proContracts.stream()
                    .anyMatch(c -> Set.of("PROFESSIONAL_SIGNED", "ACTIVE", "COMPLETED").contains(
                            c.getStatus() == null ? "" : c.getStatus().trim().toUpperCase(Locale.ROOT)));
        }
        if (!signed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Professional must sign the brand contract before payment can be logged or settled.");
        }
    }

    private BigDecimal resolveSignedBrandContractAmount(UserAccount brand, Long professionalId, Long campaignId, String contractCode) {
        if (contractCode != null && !contractCode.isBlank() && brandProfessionalContractRepo != null && professionalId != null) {
            List<com.talentplatform.brand.model.BrandProfessionalContract> proContracts =
                    brandProfessionalContractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(professionalId);
            if (proContracts.isEmpty()) {
                String proEmail = userAccountRepository.findById(professionalId).map(UserAccount::getEmail).orElse(null);
                if (proEmail != null && !proEmail.isBlank()) {
                    proContracts = brandProfessionalContractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(proEmail);
                }
            }
            BigDecimal exact = proContracts.stream()
                    .filter(c -> c.getContractCode() != null && contractCode.equalsIgnoreCase(c.getContractCode().trim()))
                    .filter(c -> Set.of("PROFESSIONAL_SIGNED", "ACTIVE", "COMPLETED").contains(
                            c.getStatus() == null ? "" : c.getStatus().trim().toUpperCase(Locale.ROOT)))
                    .map(c -> c.getPaymentAmount() != null ? c.getPaymentAmount() : BigDecimal.ZERO)
                    .filter(a -> a.compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);
            if (exact.compareTo(BigDecimal.ZERO) > 0) {
                return exact;
            }
        }
        BigDecimal cap = contractRepository.findByPartyId(brand.getId()).stream()
                .filter(c -> c.getFirstParty() != null && Objects.equals(c.getFirstParty().getId(), brand.getId()))
                .filter(c -> c.getRelatedModule() != null && c.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                .filter(c -> (professionalId != null && c.getSecondParty() != null && Objects.equals(c.getSecondParty().getId(), professionalId))
                        || (campaignId != null && Objects.equals(c.getRelatedRecordId(), campaignId)))
                .filter(this::isContractSigned)
                .map(c -> c.getAgreedAmount() != null ? c.getAgreedAmount() : BigDecimal.ZERO)
                .filter(a -> a.compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElse(BigDecimal.ZERO);
        if (cap.compareTo(BigDecimal.ZERO) == 0 && brandProfessionalContractRepo != null && professionalId != null) {
            List<com.talentplatform.brand.model.BrandProfessionalContract> proContracts =
                    brandProfessionalContractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(professionalId);
            if (proContracts.isEmpty()) {
                String proEmail = userAccountRepository.findById(professionalId).map(UserAccount::getEmail).orElse(null);
                if (proEmail != null && !proEmail.isBlank()) {
                    proContracts = brandProfessionalContractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(proEmail);
                }
            }
            cap = proContracts.stream()
                    .filter(c -> Set.of("PROFESSIONAL_SIGNED", "ACTIVE", "COMPLETED").contains(
                            c.getStatus() == null ? "" : c.getStatus().trim().toUpperCase(Locale.ROOT)))
                    .map(c -> c.getPaymentAmount() != null ? c.getPaymentAmount() : BigDecimal.ZERO)
                    .filter(a -> a.compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);
        }
        return cap;
    }

    @Transactional
    public Map<String, Object> deleteBrandPayment(UserAccount brand, Long paymentId) {
        paymentService.deleteRecord(brand, paymentId);
        return Map.of("deleted", true, "id", paymentId);
    }

    public Map<String, Object> getBrandReportsSummary(UserAccount brand) {
        List<BrandCampaign> campaigns = campaignRepository.findByBrandOrderByIdDesc(brand);
        List<CampaignParticipant> participants = participantRepository.findByBrandOrderByIdDesc(brand);
        List<CampaignDeliverable> deliverables = deliverableRepository.findByBrandOrderByIdDesc(brand);
        List<PlatformPaymentRecord> payments = paymentRecordRepository.findByParticipantId(brand.getId()).stream()
                .filter(p -> MODULE.equalsIgnoreCase(p.getRelatedModule()))
                .toList();
        List<CategoryVendorQuotation> vendorQuotes = vendorQuotationRepository.findByOrganizerIdOrderByIdDesc(brand.getId());
        List<CategoryVendorBooking> vendorBookings = vendorBookingRepository.findByOrganizerOrderByIdDesc(brand);

        BigDecimal plannedBudget = campaigns.stream()
                .filter(c -> !"CANCELLED".equals(c.getStatus()))
                .map(BrandCampaign::getTotalBudget)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal participantCommitted = participants.stream()
                .filter(p -> !"CANCELLED".equals(p.getStatus()))
                .map(CampaignParticipant::getAgreedCompensation)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal vendorQuotedTotal = vendorQuotes.stream()
                .filter(q -> !"REJECTED".equals(q.getStatus()) && !"DRAFT".equals(q.getStatus()))
                .map(CategoryVendorQuotation::getGrandTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal vendorConfirmedCost = vendorBookings.stream()
                .filter(b -> Set.of("CONFIRMED", "IN_PROGRESS", "COMPLETED").contains(b.getStatus()))
                .map(b -> b.getQuotedAmount() != null ? b.getQuotedAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paidAmount = payments.stream()
                .map(PlatformPaymentRecord::getPaidAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pendingPayments = payments.stream()
                .map(PlatformPaymentRecord::getPendingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal committedAmount = participantCommitted.add(vendorConfirmedCost);
        BigDecimal remainingBudget = plannedBudget.subtract(committedAmount);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalCampaigns", campaigns.size());
        m.put("draftCampaigns", campaigns.stream().filter(c -> "DRAFT".equals(c.getStatus())).count());
        m.put("activeCampaigns", campaigns.stream().filter(c -> Set.of("PUBLISHED", "IN_PROGRESS", "PAUSED").contains(c.getStatus())).count());
        m.put("completedCampaigns", campaigns.stream().filter(c -> "COMPLETED".equals(c.getStatus())).count());
        m.put("totalPlannedBudget", plannedBudget);
        m.put("approvedParticipantCompensation", participantCommitted);
        m.put("vendorQuotationTotals", vendorQuotedTotal);
        m.put("confirmedVendorBookingCosts", vendorConfirmedCost);
        m.put("committedAmount", committedAmount);
        m.put("actualPaidAmount", paidAmount);
        m.put("pendingPayments", pendingPayments);
        m.put("remainingBudget", remainingBudget);
        m.put("deliverablesPending", deliverables.stream().filter(d -> Set.of("PENDING", "IN_PROGRESS").contains(d.getSubmissionStatus())).count());
        m.put("deliverablesSubmitted", deliverables.stream().filter(d -> Set.of("SUBMITTED", "UNDER_REVIEW").contains(d.getSubmissionStatus())).count());
        m.put("deliverablesRevisionRequested", deliverables.stream().filter(d -> "REVISION_REQUESTED".equals(d.getSubmissionStatus())).count());
        m.put("deliverablesApproved", deliverables.stream().filter(d -> Set.of("APPROVED", "COMPLETED").contains(d.getSubmissionStatus())).count());
        return m;
    }

    public List<Map<String, Object>> listBrandNotifications(UserAccount brand) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(brand).stream()
                .limit(30)
                .map(this::toNotificationMap)
                .toList();
    }

    // ==================== PROFESSIONAL / INFLUENCER PORTAL ====================

    public Map<String, Object> getProfessionalCampaignSummary(UserAccount prof) {
        LocalDate today = LocalDate.now();
        long openCampaigns = campaignRepository.findByStatusOrderByIdDesc("PUBLISHED").stream()
                .filter(c -> c.getApplicationDeadline() == null || !c.getApplicationDeadline().isBefore(today))
                .count();
        long myApplications = applicationRepository.findByProfessionalOrderByIdDesc(prof).size();
        long pendingInvites = invitationRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .filter(i -> "PENDING".equals(i.getStatus())).count();
        long activeParticipations = participantRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .filter(p -> "ACTIVE".equals(p.getStatus())).count();
        long assignedDeliverables = deliverableRepository.findByProfessionalOrderByIdDesc(prof).size();
        long campaignContracts = contractRepository.findByPartyId(prof.getId()).stream()
                .filter(c -> MODULE.equalsIgnoreCase(c.getRelatedModule())).count();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("openCampaigns", openCampaigns);
        m.put("myApplications", myApplications);
        m.put("pendingInvitations", pendingInvites);
        m.put("activeParticipations", activeParticipations);
        m.put("assignedDeliverables", assignedDeliverables);
        m.put("campaignContracts", campaignContracts);
        return m;
    }

    public List<Map<String, Object>> discoverPublishedCampaigns(UserAccount prof, String category, String location, String q) {
        LocalDate today = LocalDate.now();
        String catNorm = norm(category);
        String locNorm = norm(location);
        String qNorm = norm(q);

        Map<Long, CampaignApplication> myApps = new HashMap<>();
        for (CampaignApplication a : applicationRepository.findByProfessionalOrderByIdDesc(prof)) {
            if (!"WITHDRAWN".equals(a.getStatus())) {
                myApps.putIfAbsent(a.getCampaign().getId(), a);
            }
        }

        return campaignRepository.findByStatusOrderByIdDesc("PUBLISHED").stream()
                .filter(c -> c.getApplicationDeadline() == null || !c.getApplicationDeadline().isBefore(today))
                .filter(c -> catNorm.isEmpty() || containsIgnoreCase(c.getTargetCategories(), catNorm))
                .filter(c -> locNorm.isEmpty() || containsIgnoreCase(c.getTargetLocations(), locNorm))
                .filter(c -> qNorm.isEmpty()
                        || containsIgnoreCase(c.getTitle(), qNorm)
                        || containsIgnoreCase(c.getDescription(), qNorm)
                        || containsIgnoreCase(c.getTargetCategories(), qNorm)
                        || containsIgnoreCase(c.getTargetPlatforms(), qNorm))
                .map(c -> toCampaignMap(c, myApps.get(c.getId())))
                .toList();
    }

    @Transactional
    public Map<String, Object> applyToCampaign(UserAccount prof, Long campaignId, Map<String, Object> body) {
        BrandCampaign camp = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (!"PUBLISHED".equals(camp.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign is not open for applications.");
        }
        if (camp.getApplicationDeadline() != null && camp.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The application deadline has passed.");
        }
        if (participantRepository.existsByCampaignAndProfessionalAndStatusNot(camp, prof, "CANCELLED")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You are already a participant in this campaign.");
        }
        if (applicationRepository.existsByCampaignAndProfessionalAndStatusNot(camp, prof, "WITHDRAWN")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this campaign.");
        }
        if (planGuardService != null) {
            planGuardService.requireProjectApplicationSlot(prof);
        }

        BigDecimal expected = nonNegative(toDecimal(body.get("expectedCompensation"), camp.getBudgetMin()), "expectedCompensation");
        CampaignApplication app = new CampaignApplication();
        app.setApplicationCode("CAPP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        app.setCampaign(camp);
        app.setBrand(camp.getBrand());
        app.setProfessional(prof);
        app.setCoverMessage(trimOrNull(str(body.get("coverMessage"))));
        app.setExpectedCompensation(expected);
        app.setPortfolioReference(trimOrNull(str(body.get("portfolioReference"))));
        app.setStatus("APPLIED");
        app.setCreatedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());

        CampaignApplication saved = applicationRepository.save(app);
        auditLogService.record(prof, "APPLY_BRAND_CAMPAIGN", MODULE, saved.getId(), null, "APPLIED",
                prof.getFullName() + " applied to campaign " + camp.getCampaignCode());

        notificationRepository.save(new VendorNotification(
                camp.getBrand(),
                "New Campaign Application (" + saved.getApplicationCode() + ")",
                prof.getFullName() + " applied to \"" + camp.getTitle() + "\"",
                "BRAND_CAMPAIGN_APPLICATION_NEW",
                saved.getId()
        ));
        return toApplicationMap(saved);
    }

    public List<Map<String, Object>> listProfessionalApplications(UserAccount prof) {
        return applicationRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .map(this::toApplicationMap).toList();
    }

    @Transactional
    public Map<String, Object> withdrawApplication(UserAccount prof, Long applicationId) {
        CampaignApplication app = applicationRepository.findByIdAndProfessional(applicationId, prof)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Set.of("APPLIED", "SHORTLISTED").contains(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot withdraw application with status " + app.getStatus());
        }
        String prev = app.getStatus();
        app.setStatus("WITHDRAWN");
        app.setUpdatedAt(LocalDateTime.now());
        CampaignApplication saved = applicationRepository.save(app);
        auditLogService.record(prof, "WITHDRAW_BRAND_APPLICATION", MODULE, saved.getId(), prev, "WITHDRAWN",
                prof.getFullName() + " withdrew application " + saved.getApplicationCode());
        return toApplicationMap(saved);
    }

    public List<Map<String, Object>> listProfessionalInvitations(UserAccount prof) {
        return invitationRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .map(this::toInvitationMap).toList();
    }

    @Transactional
    public Map<String, Object> respondToInvitation(UserAccount prof, Long invitationId, Map<String, Object> body) {
        CampaignInvitation inv = invitationRepository.findByIdAndProfessional(invitationId, prof)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign invitation not found."));
        if (!"PENDING".equals(inv.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invitation is already " + inv.getStatus());
        }
        String action = strOrDefault(body.get("action"), "").toUpperCase();
        if (!Set.of("ACCEPT", "DECLINE").contains(action)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid action. Use ACCEPT or DECLINE.");
        }
        if ("ACCEPT".equals(action)) {
            inv.setStatus("ACCEPTED");
            ensureParticipant(inv.getCampaign(), inv.getBrand(), prof, "INVITATION", inv.getId(), inv.getProposedCompensation());
        } else {
            inv.setStatus("DECLINED");
            inv.setDeclineReason(trimOrNull(str(body.get("reason"))));
        }
        inv.setUpdatedAt(LocalDateTime.now());
        CampaignInvitation saved = invitationRepository.save(inv);
        if (availabilitySyncService != null && saved.getProfessional() != null) {
            availabilitySyncService.syncForUser(saved.getProfessional());
        }
        auditLogService.record(prof, "PROF_CAMPAIGN_INVITE_" + action, MODULE, saved.getId(), "PENDING", saved.getStatus(),
                prof.getFullName() + " responded " + action + " to invitation " + saved.getInvitationCode());

        notificationRepository.save(new VendorNotification(
                saved.getBrand(),
                "Campaign Invitation " + saved.getStatus() + " (" + saved.getInvitationCode() + ")",
                prof.getFullName() + " responded " + action + " for \"" + saved.getCampaign().getTitle() + "\"",
                "BRAND_INVITATION_" + saved.getStatus(),
                saved.getId()
        ));
        return toInvitationMap(saved);
    }

    public List<Map<String, Object>> listProfessionalDeliverables(UserAccount prof) {
        return deliverableRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .map(this::toDeliverableMap).toList();
    }

    @Transactional
    public Map<String, Object> submitDeliverable(UserAccount prof, Long deliverableId, Map<String, Object> body) {
        CampaignDeliverable d = deliverableRepository.findByIdAndProfessional(deliverableId, prof)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found."));
        if (Set.of("APPROVED", "COMPLETED").contains(d.getSubmissionStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Deliverable is already " + d.getSubmissionStatus());
        }
        String contentUrl = requireNonBlank(str(body.get("submittedContentUrl")), "submittedContentUrl");
        String notes = trimOrNull(str(body.get("submissionNotes")));

        String prev = d.getSubmissionStatus();
        d.setSubmittedContentUrl(contentUrl);
        d.setSubmissionNotes(notes);
        d.setSubmissionStatus("SUBMITTED");
        d.setUpdatedAt(LocalDateTime.now());
        String logLine = nowIso() + " - Submitted by " + prof.getFullName() + " (" + contentUrl + ")";
        d.setHistoryLog(d.getHistoryLog() == null ? logLine : d.getHistoryLog() + "\n" + logLine);
        CampaignDeliverable saved = deliverableRepository.save(d);

        int nextVersion = submissionRepository.findByDeliverableOrderByVersionNumberDesc(saved).size() + 1;
        CampaignDeliverableSubmission sub = new CampaignDeliverableSubmission();
        sub.setDeliverable(saved);
        sub.setSubmittedBy(prof);
        sub.setVersionNumber(nextVersion);
        sub.setContentUrl(contentUrl);
        sub.setSubmissionNotes(notes);
        sub.setReviewStatus("SUBMITTED");
        sub.setSubmittedAt(LocalDateTime.now());
        submissionRepository.save(sub);

        auditLogService.record(prof, "SUBMIT_CAMPAIGN_DELIVERABLE", MODULE, saved.getId(), prev, "SUBMITTED",
                prof.getFullName() + " submitted v" + nextVersion + " for " + saved.getDeliverableCode());

        notificationRepository.save(new VendorNotification(
                saved.getBrand(),
                "Deliverable Submitted (" + saved.getDeliverableCode() + ")",
                prof.getFullName() + " submitted \"" + saved.getTitle() + "\" (v" + nextVersion + ")",
                "BRAND_DELIVERABLE_SUBMITTED",
                saved.getId()
        ));
        return toDeliverableMap(saved);
    }

    public List<Map<String, Object>> listDeliverableHistory(UserAccount actor, Long deliverableId) {
        CampaignDeliverable d = deliverableRepository.findById(deliverableId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found."));
        if (!d.getBrand().getId().equals(actor.getId()) && !d.getProfessional().getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to deliverable history.");
        }
        return submissionRepository.findByDeliverableOrderByVersionNumberDesc(d).stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("versionNumber", s.getVersionNumber());
            m.put("contentUrl", s.getContentUrl());
            m.put("submissionNotes", s.getSubmissionNotes());
            m.put("reviewStatus", s.getReviewStatus());
            m.put("reviewComments", s.getReviewComments());
            m.put("submittedAt", s.getSubmittedAt() != null ? s.getSubmittedAt().toString() : null);
            m.put("reviewedAt", s.getReviewedAt() != null ? s.getReviewedAt().toString() : null);
            return m;
        }).toList();
    }

    public List<Map<String, Object>> listProfessionalCampaignContracts(UserAccount prof) {
        return contractService.listForUser(prof, MODULE, null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProfessionalCampaignPayments(UserAccount prof) {
        List<PlatformPaymentRecord> raw = paymentRecordRepository.findByParticipantId(prof.getId()).stream()
                .filter(p -> p.getReceiver() != null && Objects.equals(p.getReceiver().getId(), prof.getId()))
                .filter(p -> p.getRelatedModule() != null && p.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .toList();
        Map<Long, BrandCampaign> campById = new HashMap<>();
        for (PlatformPaymentRecord p : raw) {
            if (p.getRelatedRecordId() != null && !campById.containsKey(p.getRelatedRecordId())) {
                campaignRepository.findById(p.getRelatedRecordId()).ifPresent(c -> campById.put(c.getId(), c));
            }
        }
        return raw.stream().map(p -> toBrandPaymentMap(p, p.getRelatedRecordId() != null ? campById.get(p.getRelatedRecordId()) : null)).toList();
    }

    private Map<String, Object> toBrandPaymentMap(PlatformPaymentRecord p, BrandCampaign camp) {
        BigDecimal total = p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = p.getPaidAmount() != null ? p.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal pending = p.getPendingAmount() != null ? p.getPendingAmount() : total.subtract(paid).max(BigDecimal.ZERO);
        LocalDateTime ts = p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt();
        LocalDateTime dt = (p.getPaymentDate() != null && ts != null)
                ? LocalDateTime.of(p.getPaymentDate(), ts.toLocalTime())
                : (ts != null ? ts : (p.getPaymentDate() != null ? p.getPaymentDate().atStartOfDay() : null));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("transactionReference", p.getTransactionReference());
        m.put("relatedModule", p.getRelatedModule());
        m.put("relatedRecordId", p.getRelatedRecordId());
        m.put("campaignId", camp != null ? camp.getId() : p.getRelatedRecordId());
        m.put("campaignTitle", camp != null ? camp.getTitle() : "Brand Collaboration");
        m.put("brandId", p.getPayer() != null ? p.getPayer().getId() : null);
        m.put("brandName", p.getPayer() != null ? p.getPayer().getFullName() : "Brand Partner");
        m.put("professionalId", p.getReceiver() != null ? p.getReceiver().getId() : null);
        m.put("professionalName", p.getReceiver() != null ? p.getReceiver().getFullName() : "Professional");
        m.put("title", p.getDescription() != null && !p.getDescription().isBlank() ? p.getDescription() : "Brand Campaign Fee");
        m.put("amountInr", total);
        m.put("totalAmount", total);
        m.put("advanceAmount", p.getAdvanceAmount() != null ? p.getAdvanceAmount() : BigDecimal.ZERO);
        m.put("paidAmount", paid);
        m.put("pendingAmount", pending);
        m.put("paymentStatus", p.getPaymentStatus());
        m.put("paymentMethod", p.getPaymentMethod() != null ? p.getPaymentMethod() : "UPI");
        m.put("paymentDate", p.getPaymentDate() != null ? p.getPaymentDate().toString() : (dt != null ? dt.toLocalDate().toString() : ""));
        m.put("paymentDateTime", dt != null ? dt.toString() : "");
        m.put("notes", p.getDescription() != null ? p.getDescription() : "");
        return m;
    }

    public List<Map<String, Object>> listProfessionalCampaignNotifications(UserAccount prof) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(prof).stream()
                .filter(n -> n.getType() != null && n.getType().startsWith("BRAND_"))
                .limit(30)
                .map(this::toNotificationMap)
                .toList();
    }

    // ==================== HELPERS ====================

    private CampaignParticipant ensureParticipant(
            BrandCampaign camp, UserAccount brand, UserAccount prof, String sourceType, Long sourceId, BigDecimal agreed) {
        return participantRepository.findByCampaignAndProfessional(camp, prof).orElseGet(() -> {
            CampaignParticipant p = new CampaignParticipant();
            p.setParticipantCode("CPAR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            p.setCampaign(camp);
            p.setBrand(brand);
            p.setProfessional(prof);
            p.setSourceType(sourceType);
            p.setSourceId(sourceId);
            p.setAgreedCompensation(agreed != null ? agreed : BigDecimal.ZERO);
            p.setStatus("ACTIVE");
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            return participantRepository.save(p);
        });
    }

    private void notifyMatchingProfessionals(BrandCampaign camp) {
        String cats = norm(camp.getTargetCategories());
        userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR)).stream()
                .filter(u -> !u.isSuspended() && u.getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(u -> cats.isEmpty() || (u.getProfessionalCategory() != null
                        && cats.contains(u.getProfessionalCategory().toLowerCase())))
                .limit(25)
                .forEach(prof -> notificationRepository.save(new VendorNotification(
                        prof,
                        "New Brand Campaign: " + camp.getTitle(),
                        getBrandDisplayName(camp.getBrand()) + " published a campaign (" + camp.getCampaignCode() + ")",
                        "BRAND_CAMPAIGN_PUBLISHED",
                        camp.getId()
                )));
    }

    private String getBrandDisplayName(UserAccount brand) {
        return profileRepository.findByUserAccount(brand).map(BrandCompanyProfile::getBrandName)
                .orElse(brand.getOrganizationName() != null ? brand.getOrganizationName() : brand.getFullName());
    }

    private Map<String, Object> toProfileMap(BrandCompanyProfile p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("userAccountId", p.getUserAccount().getId());
        m.put("brandName", p.getBrandName());
        m.put("legalEntityName", p.getLegalEntityName());
        m.put("companyType", p.getCompanyType());
        m.put("industryCategory", p.getIndustryCategory());
        m.put("establishedYear", p.getEstablishedYear());
        m.put("websiteUrl", p.getWebsiteUrl());
        m.put("instagramHandle", p.getInstagramHandle());
        m.put("logoUrl", p.getLogoUrl());
        m.put("contactDesignation", p.getContactDesignation());
        m.put("billingState", p.getBillingState());
        m.put("aboutCompany", p.getAboutCompany());
        m.put("planType", p.getPlanType());
        PortalBridgeService.populateReferralFields(p.getUserAccount(), userAccountRepository, m);
        return m;
    }

    private Map<String, Object> toCampaignMap(BrandCampaign c, CampaignApplication myApp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("campaignCode", c.getCampaignCode());
        m.put("brandAccountId", c.getBrand().getId());
        m.put("brandName", getBrandDisplayName(c.getBrand()));
        m.put("title", c.getTitle());
        m.put("description", c.getDescription());
        m.put("brandObjective", c.getBrandObjective());
        m.put("campaignType", c.getCampaignType());
        m.put("targetAudience", c.getTargetAudience());
        m.put("targetLocations", c.getTargetLocations());
        m.put("targetCategories", c.getTargetCategories());
        m.put("targetPlatforms", c.getTargetPlatforms());
        m.put("startDate", c.getStartDate() != null ? c.getStartDate().toString() : null);
        m.put("endDate", c.getEndDate() != null ? c.getEndDate().toString() : null);
        m.put("applicationDeadline", c.getApplicationDeadline() != null ? c.getApplicationDeadline().toString() : null);
        m.put("budgetMin", c.getBudgetMin());
        m.put("budgetMax", c.getBudgetMax());
        m.put("totalBudget", c.getTotalBudget());
        m.put("deliverableRequirements", c.getDeliverableRequirements());
        m.put("briefNotes", c.getBriefNotes());
        m.put("productShippingRequired", c.isProductShippingRequired());
        m.put("status", c.getStatus());
        m.put("applicationCount", applicationRepository.countByCampaign(c));
        m.put("participantCount", participantRepository.countByCampaign(c));
        m.put("deliverableCount", deliverableRepository.countByCampaign(c));
        m.put("alreadyApplied", myApp != null);
        m.put("myApplicationStatus", myApp != null ? myApp.getStatus() : null);
        m.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toInvitationMap(CampaignInvitation i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("invitationCode", i.getInvitationCode());
        m.put("campaignId", i.getCampaign().getId());
        m.put("campaignCode", i.getCampaign().getCampaignCode());
        m.put("campaignTitle", i.getCampaign().getTitle());
        m.put("brandName", getBrandDisplayName(i.getBrand()));
        m.put("professionalId", i.getProfessional().getId());
        m.put("professionalName", i.getProfessional().getFullName());
        m.put("professionalCategory", i.getProfessional().getProfessionalCategory());
        m.put("brief", i.getBrief());
        m.put("proposedCompensation", i.getProposedCompensation());
        m.put("status", i.getStatus());
        m.put("declineReason", i.getDeclineReason());
        m.put("createdAt", i.getCreatedAt() != null ? i.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toApplicationMap(CampaignApplication a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("applicationCode", a.getApplicationCode());
        m.put("campaignId", a.getCampaign().getId());
        m.put("campaignCode", a.getCampaign().getCampaignCode());
        m.put("campaignTitle", a.getCampaign().getTitle());
        m.put("brandName", getBrandDisplayName(a.getBrand()));
        m.put("professionalId", a.getProfessional().getId());
        m.put("professionalName", a.getProfessional().getFullName());
        m.put("professionalCategory", a.getProfessional().getProfessionalCategory());
        m.put("professionalCity", a.getProfessional().getCity());
        m.put("coverMessage", a.getCoverMessage());
        m.put("expectedCompensation", a.getExpectedCompensation());
        m.put("portfolioReference", a.getPortfolioReference());
        m.put("status", a.getStatus());
        m.put("reviewNotes", a.getReviewNotes());
        m.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toParticipantMap(CampaignParticipant p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("participantCode", p.getParticipantCode());
        m.put("campaignId", p.getCampaign().getId());
        m.put("campaignTitle", p.getCampaign().getTitle());
        m.put("professionalId", p.getProfessional().getId());
        m.put("professionalName", p.getProfessional().getFullName());
        m.put("professionalCategory", p.getProfessional().getProfessionalCategory());
        m.put("sourceType", p.getSourceType());
        m.put("agreedCompensation", p.getAgreedCompensation());
        m.put("status", p.getStatus());
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toDeliverableMap(CampaignDeliverable d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("deliverableCode", d.getDeliverableCode());
        m.put("campaignId", d.getCampaign().getId());
        m.put("campaignCode", d.getCampaign().getCampaignCode());
        m.put("campaignTitle", d.getCampaign().getTitle());
        m.put("brandName", getBrandDisplayName(d.getBrand()));
        m.put("professionalId", d.getProfessional().getId());
        m.put("professionalName", d.getProfessional().getFullName());
        m.put("title", d.getTitle());
        m.put("description", d.getDescription());
        m.put("platform", d.getPlatform());
        m.put("contentType", d.getContentType());
        m.put("quantity", d.getQuantity());
        m.put("dueDate", d.getDueDate() != null ? d.getDueDate().toString() : null);
        m.put("submissionStatus", d.getSubmissionStatus());
        m.put("submittedContentUrl", d.getSubmittedContentUrl());
        m.put("submissionNotes", d.getSubmissionNotes());
        m.put("reviewComments", d.getReviewComments());
        m.put("approvedAt", d.getApprovedAt() != null ? d.getApprovedAt().toString() : null);
        m.put("historyLog", d.getHistoryLog());
        m.put("createdAt", d.getCreatedAt() != null ? d.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toNotificationMap(VendorNotification n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("title", n.getTitle());
        m.put("message", n.getMessage());
        m.put("type", n.getType());
        m.put("referenceId", n.getReferenceId());
        m.put("read", n.isReadFlag());
        m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
        return m;
    }

    private String nowIso() { return LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME); }
    private String requireNonBlank(String val, String field) {
        if (val == null || val.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required.");
        return val.trim();
    }
    private BigDecimal nonNegative(BigDecimal val, String field) {
        if (val == null || val.compareTo(BigDecimal.ZERO) < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " cannot be negative.");
        return val;
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private String strOrDefault(Object o, String def) {
        String s = str(o);
        return (s == null || s.isBlank()) ? def : s.trim();
    }
    private String trimOrNull(String s) { return (s == null || s.trim().isEmpty()) ? null : s.trim(); }
    private boolean isNotBlank(String s) { return s != null && !s.isBlank(); }
    private String norm(String s) { return s == null ? "" : s.trim().toLowerCase(); }
    private boolean containsIgnoreCase(String hay, String needle) { return hay != null && hay.toLowerCase().contains(needle); }
    private Long toLong(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
    private int toInt(Object o, int def) {
        if (o == null || String.valueOf(o).isBlank()) return def;
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return def; }
    }
    private Integer toNullableInt(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
    private BigDecimal toDecimal(Object o, BigDecimal def) {
        if (o == null || String.valueOf(o).isBlank()) return def;
        try { return new BigDecimal(String.valueOf(o).trim()); } catch (Exception e) { return def; }
    }
    private boolean toBool(Object o, boolean def) {
        if (o == null) return def;
        return Boolean.parseBoolean(String.valueOf(o));
    }
    private LocalDate parseDate(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return LocalDate.parse(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
}
