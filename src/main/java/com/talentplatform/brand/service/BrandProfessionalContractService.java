package com.talentplatform.brand.service;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.util.SimplePdfGenerator;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Service managing multi-tenant Brand-to-Professional contracts, templates,
 * e-signatures, PDF export, AI clause drafting, and dual expiration alerts.
 */
@Service
public class BrandProfessionalContractService {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PENDING_SIGNATURE = "PENDING_SIGNATURE";
    public static final String STATUS_CHANGES_REQUESTED = "CHANGES_REQUESTED";
    public static final String STATUS_PROFESSIONAL_SIGNED = "PROFESSIONAL_SIGNED";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final BrandProfessionalContractRepository contractRepo;
    private final BrandProfileRepository brandRepo;
    private final TalentProfileRepository talentRepo;
    private final UserAccountRepository userRepo;
    private final NotificationRepository brandNotifRepo;
    private final VendorNotificationRepository userNotifRepo;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Autowired(required = false)
    @Lazy
    private ProductSeedingShipmentService shipmentService;

    @Autowired(required = false)
    private com.example.demo.service.ProfessionalAvailabilitySyncService availabilitySyncService;

    @Autowired(required = false)
    private com.example.demo.service.PlatformPaymentService platformPaymentService;

    @Autowired(required = false)
    private com.example.demo.repository.PlatformPaymentRecordRepository platformPaymentRecordRepo;

    @Autowired(required = false)
    private com.example.demo.repository.RazorpayPaymentTransactionRepository razorpayTransactionRepo;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.HireRequestRepository hireRequestRepo;

    @Autowired(required = false)
    private com.example.demo.repository.BrandPromotionRequestRepository brandPromotionRequestRepo;

    @Autowired(required = false)
    @Lazy
    private CampaignPromotionSyncService campaignPromotionSyncService;

    @Value("${gemini.api.key:}")
    private String geminiApiKey;

    @Value("${gemini.model:gemini-2.0-flash}")
    private String geminiModel;

    public BrandProfessionalContractService(
            BrandProfessionalContractRepository contractRepo,
            BrandProfileRepository brandRepo,
            TalentProfileRepository talentRepo,
            UserAccountRepository userRepo,
            NotificationRepository brandNotifRepo,
            VendorNotificationRepository userNotifRepo,
            ObjectMapper objectMapper
    ) {
        this.contractRepo = contractRepo;
        this.brandRepo = brandRepo;
        this.talentRepo = talentRepo;
        this.userRepo = userRepo;
        this.brandNotifRepo = brandNotifRepo;
        this.userNotifRepo = userNotifRepo;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> listForBrand(Long brandId, String statusFilter, String query) {
        List<BrandProfessionalContract> all = contractRepo.findByBrandIdOrderByUpdatedAtDesc(brandId);
        LocalDate today = LocalDate.now();

        long drafts = 0, pending = 0, active = 0, expiringSoon = 0, expired = 0;
        for (BrandProfessionalContract c : all) {
            String s = c.getStatus();
            if (STATUS_DRAFT.equals(s)) drafts++;
            else if (STATUS_PENDING_SIGNATURE.equals(s) || STATUS_CHANGES_REQUESTED.equals(s) || STATUS_PROFESSIONAL_SIGNED.equals(s)) pending++;
            else if (STATUS_ACTIVE.equals(s)) {
                active++;
                if (isExpiringSoon(c, today)) expiringSoon++;
            } else if (STATUS_EXPIRED.equals(s)) expired++;
        }

        String normStatus = statusFilter == null ? "" : statusFilter.trim().toUpperCase();
        String normQ = query == null ? "" : query.trim().toLowerCase();

        List<Map<String, Object>> filtered = all.stream()
                .filter(c -> {
                    if (normStatus.isEmpty() || "ALL".equals(normStatus)) return true;
                    if ("EXPIRING_SOON".equals(normStatus)) return STATUS_ACTIVE.equals(c.getStatus()) && isExpiringSoon(c, today);
                    if ("PENDING".equals(normStatus)) {
                        return STATUS_PENDING_SIGNATURE.equals(c.getStatus())
                                || STATUS_CHANGES_REQUESTED.equals(c.getStatus())
                                || STATUS_PROFESSIONAL_SIGNED.equals(c.getStatus());
                    }
                    return normStatus.equals(c.getStatus());
                })
                .filter(c -> normQ.isEmpty()
                        || safe(c.getContractCode()).toLowerCase().contains(normQ)
                        || safe(c.getTitle()).toLowerCase().contains(normQ)
                        || safe(c.getProfessionalName()).toLowerCase().contains(normQ)
                        || safe(c.getTemplateType()).toLowerCase().contains(normQ))
                .map(this::toDto)
                .toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", all.size());
        summary.put("drafts", drafts);
        summary.put("pendingSignature", pending);
        summary.put("active", active);
        summary.put("expiringSoon", expiringSoon);
        summary.put("expired", expired);

        return Map.of("summary", summary, "contracts", filtered);
    }

    public List<Map<String, Object>> listForProfessional(UserAccount user) {
        if (user == null) return List.of();
        Map<Long, BrandProfessionalContract> merged = new LinkedHashMap<>();
        if (user.getId() != null) {
            contractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(user.getId())
                    .forEach(c -> merged.put(c.getId(), c));
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            contractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(user.getEmail().trim())
                    .forEach(c -> merged.put(c.getId(), c));
        }
        return merged.values().stream()
                .filter(c -> !STATUS_DRAFT.equals(c.getStatus()))
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public Map<String, Object> createOrSave(Long brandId, Map<String, Object> body, boolean sendImmediately) {
        BrandProfile brand = brandRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand workspace not found."));
        String partyType = str(body.get("partyType"));
        if (partyType == null || partyType.isBlank()) partyType = "PROFESSIONAL";
        partyType = partyType.trim().toUpperCase(Locale.ROOT);

        BrandProfessionalContract c = new BrandProfessionalContract();
        c.setBrandId(brandId);
        c.setBrandName(brand.getBrandName() != null && !brand.getBrandName().isBlank() ? brand.getBrandName() : "Brand Partner");
        c.setPartyType(partyType);

        if ("PROFESSIONAL".equalsIgnoreCase(partyType) || "CREATOR".equalsIgnoreCase(partyType)) {
            Long talentId = parseLong(body.get("talentId"));
            if (talentId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a Professional.");
            }
            TalentProfile talent = talentRepo.findById(talentId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected Professional not found."));
            c.setContractType("PROFESSIONAL");
            c.setTalentId(talent.getId());
            c.setRecipientId(String.valueOf(talent.getId()));
            c.setRecipientName(talent.getFullName());
            c.setProfessionalName(talent.getFullName());
            c.setProfessionalEmail(talent.getAccountEmail());
            resolveUserByEmail(talent.getAccountEmail()).ifPresent(u -> c.setProfessionalUserId(u.getId()));
        } else {
            String recName = firstNonBlank(str(body.get("recipientName")), str(body.get("professionalName")));
            String recEmail = firstNonBlank(str(body.get("recipientEmail")), str(body.get("professionalEmail")));
            String recId = firstNonBlank(str(body.get("recipientId")), recEmail);
            if (recName.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select an Event Company or Event.");
            }
            c.setContractType("EVENT_SPONSORSHIP".equals(partyType) ? "EVENT_SPONSORSHIP" : "EVENT_PRODUCTION");
            c.setRecipientId(recId);
            c.setRecipientName(recName);
            c.setProfessionalName(recName);
            c.setProfessionalEmail(recEmail);
            c.setEventName(str(body.get("eventName")));
            String scopeOrTier = firstNonBlank(str(body.get("scopeOrTier")), str(body.get("sponsorshipTier")));
            c.setScopeOrTier(scopeOrTier);
            c.setSponsorshipTier(scopeOrTier);
            if (!recEmail.isBlank()) {
                resolveUserByEmail(recEmail).ifPresent(u -> c.setProfessionalUserId(u.getId()));
            }
        }

        applyContractFields(c, body);
        c.setStatus(sendImmediately ? STATUS_PENDING_SIGNATURE : STATUS_DRAFT);
        appendActivity(c, sendImmediately ? "SENT_TO_PROFESSIONAL" : "CREATED_DRAFT",
                c.getBrandName(), sendImmediately ? "Contract sent to " + c.getProfessionalName() + " for review & signature." : "Saved as draft.");

        BrandProfessionalContract saved = contractRepo.save(c);
        if (saved.getContractCode() == null || saved.getContractCode().isBlank()) {
            saved.setContractCode(String.format("EW-CON-%04d", saved.getId()));
            saved = contractRepo.save(saved);
        }
        if (sendImmediately) {
            notifyProfessional(saved, "New Contract for Review",
                    saved.getBrandName() + " sent you \"" + saved.getTitle() + "\" for review and e-signature.",
                    "CONTRACT_SENT");
        }
        if (saved.isRequiresPhysicalShipment() && shipmentService != null) {
            shipmentService.ensureForContract(saved);
        }
        syncContractAvailability(saved);
        return toDto(saved);
    }

    @Transactional
    public Long ensureContractForAcceptedInvitation(com.talentplatform.brand.model.HireRequest hire) {
        if (hire == null) return null;
        if (hire.getContractId() != null) return hire.getContractId();
        if (hire.getBrandId() == null || hire.getTalentId() == null) return null;

        String invMarker = "Invitation #" + hire.getId();
        String expectedTitle = hire.getProjectName() + " — Collaboration Agreement";
        List<BrandProfessionalContract> existingList = contractRepo.findByBrandIdOrderByUpdatedAtDesc(hire.getBrandId());
        for (BrandProfessionalContract existing : existingList) {
            if (STATUS_CANCELLED.equalsIgnoreCase(existing.getStatus())) continue;
            if (!Objects.equals(hire.getTalentId(), existing.getTalentId())) continue;
            if (expectedTitle.equalsIgnoreCase(safe(existing.getTitle()).trim())
                    || safe(existing.getScopeOfWork()).contains(invMarker)) {
                return existing.getId();
            }
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("partyType", "PROFESSIONAL");
        body.put("talentId", hire.getTalentId());
        body.put("title", expectedTitle);
        body.put("templateType", "BRAND_COLLABORATION");
        body.put("scopeOfWork", hire.getMessage() != null && !hire.getMessage().isBlank()
                ? (invMarker + " — " + hire.getMessage())
                : "Collaboration scope and deliverables as agreed in " + invMarker);
        body.put("deliverables", hire.getDeliverables() != null ? hire.getDeliverables() : "");
        body.put("paymentAmount", hire.getAgreedBudget());
        body.put("paymentMilestones", hire.getPaymentTerms() != null ? hire.getPaymentTerms() : "ONLINE_RAZORPAY_OR_CASH");
        body.put("requiresPhysicalShipment", hire.isRequiresPhysicalShipment());
        Map<String, Object> created = createOrSave(hire.getBrandId(), body, true);
        Object idObj = created.get("id");
        if (idObj instanceof Number n) return n.longValue();
        return idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;
    }

    @Transactional
    public Map<String, Object> ensureContractForAcceptedPromotion(com.example.demo.model.BrandPromotionRequest promo) {
        if (promo == null || promo.getBrandId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand promotion request is required.");
        }
        BrandProfile brand = brandRepo.findById(promo.getBrandId()).orElse(null);
        UserAccount proUser = (promo.getInfluencerId() != null && promo.getInfluencerId() > 0)
                ? userRepo.findById(promo.getInfluencerId()).orElse(null)
                : null;
        TalentProfile talent = promo.getTalentProfileId() != null
                ? talentRepo.findById(promo.getTalentProfileId()).orElse(null)
                : null;
        if (talent == null && proUser != null && proUser.getEmail() != null) {
            talent = talentRepo.findByAccountEmailIgnoreCase(proUser.getEmail()).orElse(null);
        }
        if (proUser == null && talent != null && talent.getAccountEmail() != null) {
            proUser = resolveUserByEmail(talent.getAccountEmail()).orElse(null);
        }

        String proEmail = firstNonBlank(proUser != null ? proUser.getEmail() : null, talent != null ? talent.getAccountEmail() : null);
        String proName = firstNonBlank(
                talent != null ? talent.getFullName() : null,
                proUser != null ? proUser.getFullName() : null,
                proEmail,
                "Professional"
        );
        Long proUserId = proUser != null ? proUser.getId() : (promo.getInfluencerId() != null && promo.getInfluencerId() > 0 ? promo.getInfluencerId() : null);
        Long talentId = talent != null ? talent.getId() : (proUserId != null ? proUserId : 0L);

        String titleBase = firstNonBlank(promo.getCampaignTitle(), "Brand Promotion");
        String expectedTitle = titleBase + " — Promotion Agreement";
        String promoMarker = promo.getRequestCode() != null && !promo.getRequestCode().isBlank()
                ? promo.getRequestCode().trim()
                : ("BPR-" + promo.getId());

        List<BrandProfessionalContract> existingList = contractRepo.findByBrandIdOrderByUpdatedAtDesc(promo.getBrandId());
        for (BrandProfessionalContract existing : existingList) {
            if (STATUS_CANCELLED.equalsIgnoreCase(existing.getStatus())) continue;
            boolean sameUser = (proUserId != null && Objects.equals(proUserId, existing.getProfessionalUserId()))
                    || (!proEmail.isBlank() && existing.getProfessionalEmail() != null
                        && proEmail.equalsIgnoreCase(existing.getProfessionalEmail().trim()));
            if (!sameUser) continue;
            if (expectedTitle.equalsIgnoreCase(safe(existing.getTitle()).trim())
                    || safe(existing.getScopeOfWork()).contains(promoMarker)) {
                return toDto(existing);
            }
        }

        BigDecimal agreed = promo.getOfferAmount() != null ? promo.getOfferAmount() : BigDecimal.ZERO;
        LocalDate start = LocalDate.now();
        LocalDate end = promo.getContractExpiryDate() != null && !promo.getContractExpiryDate().isBefore(start)
                ? promo.getContractExpiryDate()
                : start.plusDays(30);

        StringBuilder scope = new StringBuilder();
        scope.append(promoMarker).append(" — ").append(titleBase);
        if (promo.getCustomBrief() != null && !promo.getCustomBrief().isBlank()) {
            scope.append("\n").append(promo.getCustomBrief().trim());
        }
        if (promo.getMandatoryHashtags() != null && !promo.getMandatoryHashtags().isBlank()) {
            scope.append("\nMandatory Hashtags: ").append(promo.getMandatoryHashtags().trim());
        }

        BrandProfessionalContract c = new BrandProfessionalContract();
        c.setBrandId(promo.getBrandId());
        c.setBrandName(firstNonBlank(brand != null ? brand.getBrandName() : null, "Brand Partner"));
        c.setPartyType("PROFESSIONAL");
        c.setContractType("PROFESSIONAL");
        c.setTemplateType("BRAND_PROMOTION");
        c.setTalentId(talentId);
        c.setRecipientId(String.valueOf(talentId));
        c.setRecipientName(proName);
        c.setProfessionalName(proName);
        c.setProfessionalEmail(proEmail.isBlank() ? null : proEmail);
        c.setProfessionalUserId(proUserId);
        c.setTitle(expectedTitle.length() > 220 ? expectedTitle.substring(0, 220) : expectedTitle);
        c.setScopeOfWork(scope.toString());
        c.setDeliverables(firstNonBlank(promo.getDeliverables(), "Promotional deliverables as agreed"));
        c.setPaymentAmount(agreed);
        c.setPaymentMilestones("Online (Razorpay) or Mutual Cash Paid after agreement execution");
        c.setStartDate(start);
        c.setEndDate(end);
        c.setRenewalOption("OPTIONAL");
        c.setLegalTerms("1. Creator/Professional agrees to deliver the agreed promotional assets on schedule.\n"
                + "2. Brand retains agreed campaign promotional usage rights.\n"
                + "3. Compensation is settled via Online Payment (Razorpay) or mutually confirmed Cash Paid after agreement.");
        c.setTerminationTerms("Either party may request changes prior to signature or settle pro-rata for completed milestones.");
        c.setStatus(STATUS_PENDING_SIGNATURE);
        appendActivity(c, "SENT_TO_PROFESSIONAL", c.getBrandName(),
                "Mutually accepted promotion (" + promoMarker + ") — agreement generated and sent for e-signature.");

        BrandProfessionalContract saved = contractRepo.save(c);
        if (saved.getContractCode() == null || saved.getContractCode().isBlank()) {
            saved.setContractCode(String.format("EW-CON-%04d", saved.getId()));
            saved = contractRepo.save(saved);
        }
        notifyProfessional(saved, "New Agreement Ready for Signature",
                saved.getBrandName() + " and you mutually accepted \"" + titleBase + "\". Review and e-sign agreement "
                        + saved.getContractCode() + ".",
                "CONTRACT_SENT");
        notifyBrand(saved, "CONTRACT_CREATED",
                "Agreement " + saved.getContractCode() + " generated for \"" + titleBase + "\" with " + proName + ". Awaiting e-signature.");
        syncContractAvailability(saved);
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> ensureContractForAcceptedPitch(
            com.talentplatform.brand.model.BrandCampaignPitch pitch,
            com.talentplatform.brand.model.Campaign campaign,
            UserAccount brandUser
    ) {
        if (pitch == null || pitch.getBrandId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pitch and brand are required.");
        }
        BrandProfile brand = brandRepo.findById(pitch.getBrandId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand workspace not found."));
        UserAccount applicant = pitch.getApplicantUserId() != null
                ? userRepo.findById(pitch.getApplicantUserId()).orElse(null)
                : null;
        if (applicant == null && pitch.getApplicantEmail() != null && !pitch.getApplicantEmail().isBlank()) {
            applicant = resolveUserByEmail(pitch.getApplicantEmail()).orElse(null);
        }

        String applicantEmail = firstNonBlank(
                applicant != null ? applicant.getEmail() : null,
                pitch.getApplicantEmail()
        );
        String applicantName = firstNonBlank(
                pitch.getApplicantName(),
                applicant != null ? applicant.getFullName() : null,
                applicantEmail,
                "Professional"
        );
        Long applicantUserId = applicant != null ? applicant.getId() : pitch.getApplicantUserId();
        TalentProfile talent = !applicantEmail.isBlank()
                ? talentRepo.findByAccountEmailIgnoreCase(applicantEmail).orElse(null)
                : null;
        Long talentId = talent != null ? talent.getId() : (applicantUserId != null ? applicantUserId : 0L);

        String campaignTitle = firstNonBlank(
                campaign != null ? campaign.getTitle() : null,
                pitch.getCampaignTitle(),
                "Brand Campaign Collaboration"
        );
        String expectedTitle = campaignTitle + " — Collaboration Agreement";
        String campaignMarker = campaign != null && campaign.getId() != null
                ? "Campaign #" + campaign.getId()
                : (pitch.getCampaignId() != null ? "Campaign #" + pitch.getCampaignId() : "");

        List<BrandProfessionalContract> existingList = contractRepo.findByBrandIdOrderByUpdatedAtDesc(pitch.getBrandId());
        for (BrandProfessionalContract existing : existingList) {
            if (STATUS_CANCELLED.equalsIgnoreCase(existing.getStatus())) continue;
            boolean sameUser = (applicantUserId != null && Objects.equals(applicantUserId, existing.getProfessionalUserId()))
                    || (!applicantEmail.isBlank() && existing.getProfessionalEmail() != null
                        && applicantEmail.equalsIgnoreCase(existing.getProfessionalEmail().trim()));
            if (!sameUser) continue;
            boolean sameCampaign = expectedTitle.equalsIgnoreCase(safe(existing.getTitle()).trim())
                    || (!campaignMarker.isEmpty() && safe(existing.getScopeOfWork()).contains(campaignMarker));
            if (sameCampaign) {
                return toDto(existing);
            }
        }

        BigDecimal agreed = pitch.getQuoteInr() != null && pitch.getQuoteInr().compareTo(BigDecimal.ZERO) > 0
                ? pitch.getQuoteInr()
                : (campaign != null && campaign.getBudgetPerTalent() != null ? campaign.getBudgetPerTalent() : BigDecimal.ZERO);

        LocalDate start = safeParseLocalDate(campaign != null ? campaign.getStartDate() : null);
        if (start == null) start = LocalDate.now();
        LocalDate end = safeParseLocalDate(campaign != null ? campaign.getEndDate() : null);
        if (end == null || end.isBefore(start)) end = start.plusDays(30);

        StringBuilder scope = new StringBuilder();
        if (!campaignMarker.isEmpty()) scope.append(campaignMarker).append(" — ");
        scope.append(campaignTitle);
        if (campaign != null && campaign.getBrief() != null && !campaign.getBrief().isBlank()) {
            scope.append("\n").append(campaign.getBrief().trim());
        }
        if (pitch.getPitchMessage() != null && !pitch.getPitchMessage().isBlank()) {
            scope.append("\nApplicant Pitch: ").append(pitch.getPitchMessage().trim());
        }

        BrandProfessionalContract c = new BrandProfessionalContract();
        c.setBrandId(pitch.getBrandId());
        c.setBrandName(firstNonBlank(brand.getBrandName(), brandUser != null ? brandUser.getOrganizationName() : null, "Brand Partner"));
        c.setPartyType("PROFESSIONAL");
        c.setContractType("PROFESSIONAL");
        c.setTemplateType("BRAND_COLLABORATION");
        c.setTalentId(talentId);
        c.setRecipientId(String.valueOf(talentId));
        c.setRecipientName(applicantName);
        c.setProfessionalName(applicantName);
        c.setProfessionalEmail(applicantEmail.isBlank() ? null : applicantEmail);
        c.setProfessionalUserId(applicantUserId);
        c.setTitle(expectedTitle.length() > 220 ? expectedTitle.substring(0, 220) : expectedTitle);
        c.setScopeOfWork(scope.toString());
        c.setDeliverables(firstNonBlank(campaign != null ? campaign.getDeliverables() : null, "Campaign deliverables as agreed"));
        c.setPaymentAmount(agreed);
        c.setPaymentMilestones("Escrow / Razorpay settlement upon signed agreement and deliverable completion");
        c.setStartDate(start);
        c.setEndDate(end);
        c.setRenewalOption("OPTIONAL");
        c.setLegalTerms("1. Creator/Professional agrees to deliver the agreed promotional assets on schedule.\n"
                + "2. Brand retains agreed campaign promotional usage rights.\n"
                + "3. Compensation is settled per Entertainment World escrow/payment terms.");
        c.setTerminationTerms("Either party may request changes prior to signature or settle pro-rata for completed milestones.");
        c.setRequiresPhysicalShipment(campaign != null && campaign.isProductShippingRequired());
        c.setStatus(STATUS_PENDING_SIGNATURE);
        appendActivity(c, "SENT_TO_PROFESSIONAL", c.getBrandName(),
                "Accepted campaign application and sent agreement to " + applicantName + " for e-signature.");

        BrandProfessionalContract saved = contractRepo.save(c);
        if (saved.getContractCode() == null || saved.getContractCode().isBlank()) {
            saved.setContractCode(String.format("EW-CON-%04d", saved.getId()));
            saved = contractRepo.save(saved);
        }
        notifyProfessional(saved, "New Agreement Ready for Signature",
                saved.getBrandName() + " accepted your application for \"" + campaignTitle + "\" and sent agreement "
                        + saved.getContractCode() + " for your e-signature.",
                "CONTRACT_SENT");
        if (saved.isRequiresPhysicalShipment() && shipmentService != null) {
            shipmentService.ensureForContract(saved);
        }
        syncContractAvailability(saved);
        return toDto(saved);
    }

    private static LocalDate safeParseLocalDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            String trimmed = raw.trim();
            return LocalDate.parse(trimmed.length() > 10 ? trimmed.substring(0, 10) : trimmed);
        } catch (Exception e) {
            return null;
        }
    }

    @Transactional
    public Map<String, Object> updateContract(Long brandId, Long contractId, Map<String, Object> body, boolean sendImmediately) {
        BrandProfessionalContract c = requireBrandContract(brandId, contractId);
        if (c.isDisputeFrozen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contract is frozen while a dispute is under review.");
        }
        if (STATUS_ACTIVE.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Active contracts cannot be edited directly; use Renew/Extend.");
        }
        if (body.containsKey("talentId")) {
            Long talentId = parseLong(body.get("talentId"));
            if (talentId != null && !talentId.equals(c.getTalentId())) {
                TalentProfile talent = talentRepo.findById(talentId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected Professional not found."));
                c.setTalentId(talent.getId());
                c.setProfessionalName(talent.getFullName());
                c.setProfessionalEmail(talent.getAccountEmail());
                c.setProfessionalUserId(resolveUserByEmail(talent.getAccountEmail()).map(UserAccount::getId).orElse(null));
            }
        }
        applyContractFields(c, body);
        if (sendImmediately) {
            c.setStatus(STATUS_PENDING_SIGNATURE);
            appendActivity(c, "SENT_TO_PROFESSIONAL", c.getBrandName(), "Updated and sent to " + c.getProfessionalName() + ".");
        } else {
            appendActivity(c, "UPDATED_DRAFT", c.getBrandName(), "Contract terms updated.");
        }
        BrandProfessionalContract saved = contractRepo.save(c);
        if (saved.getContractCode() == null || saved.getContractCode().isBlank()) {
            saved.setContractCode(String.format("EW-CON-%04d", saved.getId()));
            saved = contractRepo.save(saved);
        }
        if (sendImmediately) {
            notifyProfessional(saved, "Updated Contract Ready",
                    saved.getBrandName() + " updated \"" + saved.getTitle() + "\" and sent it for your signature.",
                    "CONTRACT_SENT");
        }
        if (saved.isRequiresPhysicalShipment() && shipmentService != null) {
            shipmentService.ensureForContract(saved);
        }
        syncContractAvailability(saved);
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> sendToProfessional(Long brandId, Long contractId) {
        BrandProfessionalContract c = requireBrandContract(brandId, contractId);
        c.setStatus(STATUS_PENDING_SIGNATURE);
        appendActivity(c, "SENT_TO_PROFESSIONAL", c.getBrandName(), "Sent to " + c.getProfessionalName() + " for review & e-signature.");
        BrandProfessionalContract saved = contractRepo.save(c);
        notifyProfessional(saved, "New Contract for Review",
                saved.getBrandName() + " sent \"" + saved.getTitle() + "\" for your e-signature.",
                "CONTRACT_SENT");
        if (saved.isRequiresPhysicalShipment() && shipmentService != null) {
            shipmentService.ensureForContract(saved);
        }
        syncContractAvailability(saved);
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> countersign(Long brandId, Long contractId, String signerName, String sigType, String sigData) {
        BrandProfessionalContract c = requireBrandContract(brandId, contractId);
        if (!STATUS_PROFESSIONAL_SIGNED.equals(c.getStatus()) && !STATUS_PENDING_SIGNATURE.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contract must be signed by the Professional before countersigning.");
        }
        if (c.getProfessionalSignedAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Professional has not signed this contract yet.");
        }
        String cleanSigner = (signerName == null || signerName.isBlank()) ? c.getBrandName() : signerName.trim();
        c.setBrandSignatureName(cleanSigner);
        if (sigType != null && !sigType.isBlank()) {
            c.setBrandSignatureType("DRAWN".equalsIgnoreCase(sigType) ? "DRAWN" : "TYPED");
        } else if (c.getBrandSignatureType() == null) {
            c.setBrandSignatureType("TYPED");
        }
        if (sigData != null && !sigData.isBlank()) {
            c.setBrandSignatureData(sigData.trim());
        } else if (c.getBrandSignatureData() == null || c.getBrandSignatureData().isBlank()) {
            c.setBrandSignatureData(cleanSigner);
        }
        c.setBrandCountersignedAt(LocalDateTime.now());
        c.setStatus(STATUS_ACTIVE);
        c.setNotified7Days(false);
        c.setNotified1Day(false);
        c.setNotifiedExpired(false);
        appendActivity(c, "BRAND_COUNTERSIGNED", cleanSigner, "Countersigned by Brand (" + c.getBrandSignatureType() + "). Contract is now ACTIVE.");
        BrandProfessionalContract saved = contractRepo.save(c);

        notifyProfessional(saved, "Contract Active & Countersigned",
                saved.getBrandName() + " countersigned \"" + saved.getTitle() + "\". Agreement is now Active — proceed to Online Payment (Razorpay) or Mutual Cash Paid.",
                "CONTRACT_ACTIVE");
        syncContractAvailability(saved);
        return toDto(saved);
    }

    // ==================== POST-AGREEMENT PAYMENT WORKFLOW (ONLINE RAZORPAY & MUTUAL CASH PAID) ====================

    @Transactional
    public Map<String, Object> confirmCashPaidByBrand(
            Long brandId,
            Long contractId,
            UserAccount brandUser,
            BigDecimal amountOverride,
            String note
    ) {
        BrandProfessionalContract c = requireBrandContract(brandId, contractId);
        validateAgreementReadyForPayment(c);
        BigDecimal total = nonNullAmt(c.getPaymentAmount());
        BigDecimal paidSoFar = computeContractPaidAmount(c);
        BigDecimal remaining = total.subtract(paidSoFar).max(BigDecimal.ZERO);
        if (total.compareTo(BigDecimal.ZERO) > 0 && remaining.compareTo(BigDecimal.ZERO) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This agreement is already fully paid.");
        }
        BigDecimal cashAmt = (amountOverride != null && amountOverride.compareTo(BigDecimal.ZERO) > 0)
                ? amountOverride
                : (remaining.compareTo(BigDecimal.ZERO) > 0 ? remaining : total);
        if (total.compareTo(BigDecimal.ZERO) > 0 && cashAmt.compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cash amount (₹" + cashAmt + ") exceeds remaining balance (₹" + remaining + ").");
        }

        c.setPaymentMethodChosen("CASH");
        c.setCashPaidByBrand(true);
        c.setCashPaidByBrandAt(LocalDateTime.now());
        if (c.getCashPaidAmount() == null || c.getCashPaidAmount().compareTo(BigDecimal.ZERO) <= 0
                || !c.isCashPaidByProfessional()) {
            c.setCashPaidAmount(cashAmt);
        }
        if (note != null && !note.isBlank()) {
            c.setCashPaymentNote(note.trim().length() > 480 ? note.trim().substring(0, 480) : note.trim());
        }

        String actor = brandUser != null && brandUser.getFullName() != null && !brandUser.getFullName().isBlank()
                ? brandUser.getFullName() : c.getBrandName();

        if (c.isCashPaidByProfessional()) {
            return finalizeMutualCashPayment(c, resolveBrandOwnerUser(c, brandUser), actor);
        }

        c.setPaymentSettlementStatus("CASH_PENDING_MUTUAL");
        appendActivity(c, "BRAND_CONFIRMED_CASH_PAID", actor,
                "Brand marked ₹" + nonNullAmt(c.getCashPaidAmount()) + " as Cash Paid. Awaiting Professional confirmation to add to Payment Records.");
        BrandProfessionalContract saved = contractRepo.save(c);

        notifyProfessional(saved, "Confirm Cash Payment Received (" + saved.getContractCode() + ")",
                saved.getBrandName() + " marked ₹" + nonNullAmt(saved.getCashPaidAmount()) + " as Cash Paid for \""
                        + saved.getTitle() + "\". Open Contracts → Brand Partnerships and click Confirm Cash Paid to add it to Payment Records.",
                "CASH_PAID_CONFIRM_REQUEST");
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> confirmCashPaidByProfessional(
            UserAccount proUser,
            Long contractId,
            String note
    ) {
        BrandProfessionalContract c = requireProfessionalContract(proUser, contractId);
        validateAgreementReadyForPayment(c);
        BigDecimal total = nonNullAmt(c.getPaymentAmount());
        BigDecimal paidSoFar = computeContractPaidAmount(c);
        BigDecimal remaining = total.subtract(paidSoFar).max(BigDecimal.ZERO);
        if (total.compareTo(BigDecimal.ZERO) > 0 && remaining.compareTo(BigDecimal.ZERO) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This agreement is already fully paid.");
        }

        c.setPaymentMethodChosen("CASH");
        c.setCashPaidByProfessional(true);
        c.setCashPaidByProfessionalAt(LocalDateTime.now());
        if (c.getCashPaidAmount() == null || c.getCashPaidAmount().compareTo(BigDecimal.ZERO) <= 0) {
            c.setCashPaidAmount(remaining.compareTo(BigDecimal.ZERO) > 0 ? remaining : total);
        }
        if (note != null && !note.isBlank()) {
            String trimmed = note.trim();
            String merged = (c.getCashPaymentNote() != null && !c.getCashPaymentNote().isBlank())
                    ? c.getCashPaymentNote() + " | Pro: " + trimmed
                    : trimmed;
            c.setCashPaymentNote(merged.length() > 480 ? merged.substring(0, 480) : merged);
        }

        String actor = proUser.getFullName() != null && !proUser.getFullName().isBlank()
                ? proUser.getFullName() : c.getProfessionalName();

        if (c.isCashPaidByBrand()) {
            return finalizeMutualCashPayment(c, resolveBrandOwnerUser(c, null), actor);
        }

        c.setPaymentSettlementStatus("CASH_PENDING_MUTUAL");
        appendActivity(c, "PROFESSIONAL_CONFIRMED_CASH_PAID", actor,
                "Professional confirmed ₹" + nonNullAmt(c.getCashPaidAmount()) + " Cash Paid. Awaiting Brand confirmation to add to Payment Records.");
        BrandProfessionalContract saved = contractRepo.save(c);

        notifyBrand(saved, "CASH_PAID_CONFIRM_REQUEST",
                actor + " confirmed Cash Paid (₹" + nonNullAmt(saved.getCashPaidAmount()) + ") for \""
                        + saved.getTitle() + "\" (" + saved.getContractCode()
                        + "). Click Cash Paid in Contracts to mutually confirm and add to Payment Records.");
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> completeOnlineRazorpayPayment(
            Long brandId,
            Long contractId,
            UserAccount brandUser,
            Map<String, Object> body
    ) {
        BrandProfessionalContract c = requireBrandContract(brandId, contractId);
        validateAgreementReadyForPayment(c);

        String rzpPaymentId = str(body.get("razorpayPaymentId"));
        if (rzpPaymentId == null || rzpPaymentId.isBlank()) {
            rzpPaymentId = str(body.get("razorpay_payment_id"));
        }
        String rzpOrderId = str(body.get("razorpayOrderId"));
        if (rzpOrderId == null || rzpOrderId.isBlank()) {
            rzpOrderId = str(body.get("razorpay_order_id"));
        }
        rzpPaymentId = rzpPaymentId == null ? "" : rzpPaymentId.trim();
        rzpOrderId = rzpOrderId == null ? "" : rzpOrderId.trim();

        if (rzpPaymentId.isBlank() && rzpOrderId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Verified Razorpay payment reference is required. Failed or cancelled payments cannot be added to Payment Records.");
        }
        if (razorpayTransactionRepo == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay verification repository unavailable.");
        }

        com.example.demo.model.RazorpayPaymentTransaction tx = !rzpPaymentId.isBlank()
                ? razorpayTransactionRepo.findByRazorpayPaymentId(rzpPaymentId).orElse(null)
                : null;
        if (tx == null && !rzpOrderId.isBlank()) {
            tx = razorpayTransactionRepo.findByRazorpayOrderId(rzpOrderId).orElse(null);
        }
        if (tx == null || !"PAID".equalsIgnoreCase(tx.getStatus())) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Razorpay payment has not succeeded/verified. Contract state remains unchanged.");
        }

        String verifiedPayId = firstNonBlank(tx.getRazorpayPaymentId(), rzpPaymentId);
        UserAccount payer = resolveBrandOwnerUser(c, brandUser);
        UserAccount receiver = resolveProfessionalUser(c);
        if (payer == null || receiver == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unable to resolve Brand or Professional account for payment record.");
        }

        // Idempotency guard: if this exact Razorpay payment ID was already logged, return current state
        if (platformPaymentRecordRepo != null && !verifiedPayId.isBlank()) {
            boolean alreadyLogged = platformPaymentRecordRepo.findByParticipantId(receiver.getId()).stream()
                    .anyMatch(pr -> pr.getDescription() != null && pr.getDescription().contains(verifiedPayId));
            if (alreadyLogged) {
                return toDto(c);
            }
        }

        BigDecimal contractTotal = nonNullAmt(c.getPaymentAmount());
        BigDecimal paidBefore = computeContractPaidAmount(c);
        BigDecimal remainingBefore = contractTotal.subtract(paidBefore).max(BigDecimal.ZERO);
        BigDecimal requestedPaid = parseDecimal(body.get("paidAmount"));
        if (requestedPaid.compareTo(BigDecimal.ZERO) <= 0) {
            requestedPaid = remainingBefore.compareTo(BigDecimal.ZERO) > 0
                    ? remainingBefore
                    : (tx.getAmountInr() != null ? tx.getAmountInr() : contractTotal);
        }
        if (contractTotal.compareTo(BigDecimal.ZERO) > 0 && requestedPaid.compareTo(remainingBefore) > 0 && remainingBefore.compareTo(BigDecimal.ZERO) > 0) {
            requestedPaid = remainingBefore;
        }
        if (requestedPaid.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be greater than zero.");
        }

        String payType = firstNonBlank(str(body.get("paymentType")), "FULL").toUpperCase(Locale.ROOT);
        String code = c.getContractCode() != null ? c.getContractCode() : String.format("EW-CON-%04d", c.getId());
        String customTitle = firstNonBlank(str(body.get("title")), code + " — " + c.getTitle());
        String extraNotes = safe(str(body.get("notes"))).trim();
        String descBase = customTitle + (extraNotes.isEmpty() ? "" : " — " + extraNotes);
        if (!descBase.toUpperCase(Locale.ROOT).contains(code.toUpperCase(Locale.ROOT))) {
            descBase = "[" + code + "] " + descBase;
        }
        String fullDesc = descBase + " [Razorpay: " + verifiedPayId + "]";
        if (fullDesc.length() > 500) fullDesc = fullDesc.substring(0, 500);

        BigDecimal recordTotal = contractTotal.compareTo(BigDecimal.ZERO) > 0 ? contractTotal : requestedPaid;
        Long paymentRecordId = upsertContractPaymentRecord(
                c, payer, receiver, recordTotal, requestedPaid, payType, "RAZORPAY", fullDesc, verifiedPayId
        );

        BigDecimal totalPaidNow = computeContractPaidAmount(c);
        BigDecimal remNow = recordTotal.subtract(totalPaidNow).max(BigDecimal.ZERO);
        boolean fullyPaid = recordTotal.compareTo(BigDecimal.ZERO) > 0 && remNow.compareTo(BigDecimal.ZERO) == 0;

        c.setPaymentMethodChosen("ONLINE_RAZORPAY");
        c.setPaymentSettlementStatus(fullyPaid ? "PAID" : "PARTIALLY_PAID");
        if (paymentRecordId != null) c.setSettledPaymentRecordId(paymentRecordId);
        c.setSettledRazorpayPaymentId(verifiedPayId);
        if (fullyPaid) {
            c.setCashPaidByBrand(false);
            c.setCashPaidByProfessional(false);
        }

        String actor = brandUser != null && brandUser.getFullName() != null ? brandUser.getFullName() : c.getBrandName();
        appendActivity(c, "ONLINE_PAYMENT_VERIFIED", actor,
                "Verified Razorpay online payment of ₹" + requestedPaid + " (" + verifiedPayId + ") added to Payment Records.");
        BrandProfessionalContract saved = contractRepo.save(c);

        syncLinkedRecordsOnPaymentSettled(saved, requestedPaid, totalPaidNow, fullyPaid, "RAZORPAY", verifiedPayId);
        notifyProfessional(saved, "Online Payment Verified (" + code + ")",
                saved.getBrandName() + " completed Razorpay payment of ₹" + requestedPaid + " for \""
                        + saved.getTitle() + "\" (" + verifiedPayId + "). Added to My Payments.",
                "PAYMENT_PAID");
        return toDto(saved);
    }

    private Map<String, Object> finalizeMutualCashPayment(BrandProfessionalContract c, UserAccount brandPayer, String confirmingActor) {
        UserAccount receiver = resolveProfessionalUser(c);
        if (brandPayer == null || receiver == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unable to resolve Brand or Professional account for cash payment record.");
        }
        BigDecimal contractTotal = nonNullAmt(c.getPaymentAmount());
        BigDecimal paidBefore = computeContractPaidAmount(c);
        BigDecimal remaining = contractTotal.subtract(paidBefore).max(BigDecimal.ZERO);
        BigDecimal cashAmt = (c.getCashPaidAmount() != null && c.getCashPaidAmount().compareTo(BigDecimal.ZERO) > 0)
                ? c.getCashPaidAmount()
                : (remaining.compareTo(BigDecimal.ZERO) > 0 ? remaining : contractTotal);
        if (remaining.compareTo(BigDecimal.ZERO) > 0 && cashAmt.compareTo(remaining) > 0) {
            cashAmt = remaining;
        }
        BigDecimal recordTotal = contractTotal.compareTo(BigDecimal.ZERO) > 0 ? contractTotal : cashAmt;
        String code = c.getContractCode() != null ? c.getContractCode() : String.format("EW-CON-%04d", c.getId());
        String noteSuffix = (c.getCashPaymentNote() != null && !c.getCashPaymentNote().isBlank())
                ? " — " + c.getCashPaymentNote().trim() : "";
        String desc = "[" + code + "] " + c.getTitle() + " — Cash Paid (Mutually Confirmed)" + noteSuffix;
        if (desc.length() > 500) desc = desc.substring(0, 500);

        Long paymentRecordId = upsertContractPaymentRecord(
                c, brandPayer, receiver, recordTotal, cashAmt, "FULL", "CASH", desc, ""
        );

        BigDecimal totalPaidNow = computeContractPaidAmount(c);
        BigDecimal remNow = recordTotal.subtract(totalPaidNow).max(BigDecimal.ZERO);
        boolean fullyPaid = recordTotal.compareTo(BigDecimal.ZERO) == 0 || remNow.compareTo(BigDecimal.ZERO) == 0;

        c.setPaymentMethodChosen("CASH");
        c.setPaymentSettlementStatus(fullyPaid ? "PAID" : "PARTIALLY_PAID");
        if (paymentRecordId != null) c.setSettledPaymentRecordId(paymentRecordId);
        appendActivity(c, "CASH_PAYMENT_MUTUALLY_CONFIRMED", confirmingActor,
                "Both Brand and Professional confirmed Cash Paid of ₹" + cashAmt + ". Added to Payment Records.");
        BrandProfessionalContract saved = contractRepo.save(c);

        syncLinkedRecordsOnPaymentSettled(saved, cashAmt, totalPaidNow, fullyPaid, "CASH", "");
        notifyProfessional(saved, "Cash Payment Added to Payment Records (" + code + ")",
                "Cash payment of ₹" + cashAmt + " for \"" + saved.getTitle() + "\" has been mutually confirmed and added to your Payment Records.",
                "PAYMENT_PAID");
        notifyBrand(saved, "PAYMENT_PAID",
                "Cash payment of ₹" + cashAmt + " for \"" + saved.getTitle() + "\" (" + code + ") has been mutually confirmed and added to Payment Records.");
        return toDto(saved);
    }

    private Long upsertContractPaymentRecord(
            BrandProfessionalContract c,
            UserAccount payer,
            UserAccount receiver,
            BigDecimal recordTotal,
            BigDecimal addPaidAmount,
            String payType,
            String paymentMethod,
            String description,
            String rzpPaymentId
    ) {
        if (platformPaymentService == null || platformPaymentRecordRepo == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Payment record service unavailable.");
        }
        String code = c.getContractCode() != null ? c.getContractCode().toUpperCase(Locale.ROOT) : String.format("EW-CON-%04d", c.getId());
        com.example.demo.model.PlatformPaymentRecord existingUnsettled = platformPaymentRecordRepo.findByParticipantId(payer.getId()).stream()
                .filter(pr -> pr.getPayer() != null && Objects.equals(pr.getPayer().getId(), payer.getId()))
                .filter(pr -> pr.getReceiver() != null && Objects.equals(pr.getReceiver().getId(), receiver.getId()))
                .filter(pr -> pr.getRelatedModule() != null && pr.getRelatedModule().toUpperCase(Locale.ROOT).startsWith("BRAND"))
                .filter(pr -> !"PAID".equalsIgnoreCase(pr.getPaymentStatus()))
                .filter(pr -> (c.getSettledPaymentRecordId() != null && Objects.equals(pr.getId(), c.getSettledPaymentRecordId()))
                        || (pr.getDescription() != null && pr.getDescription().toUpperCase(Locale.ROOT).contains(code)))
                .findFirst()
                .orElse(null);

        if (existingUnsettled != null) {
            BigDecimal nextPaid = nonNullAmt(existingUnsettled.getPaidAmount()).add(addPaidAmount);
            BigDecimal effTotal = existingUnsettled.getTotalAmount() != null && existingUnsettled.getTotalAmount().compareTo(BigDecimal.ZERO) > 0
                    ? existingUnsettled.getTotalAmount() : recordTotal;
            BigDecimal nextPending = effTotal.subtract(nextPaid).max(BigDecimal.ZERO);
            String nextStatus = nextPending.compareTo(BigDecimal.ZERO) == 0 ? "PAID"
                    : ("ADVANCE".equalsIgnoreCase(payType) ? "ADVANCE_PAID" : "PARTIALLY_PAID");
            Map<String, Object> upd = new LinkedHashMap<>();
            upd.put("paidAmount", nextPaid);
            upd.put("paymentStatus", nextStatus);
            upd.put("paymentMethod", paymentMethod);
            upd.put("paymentDate", LocalDate.now().toString());
            upd.put("description", description);
            if (rzpPaymentId != null && !rzpPaymentId.isBlank()) {
                upd.put("razorpayPaymentId", rzpPaymentId);
            }
            if ("ADVANCE".equalsIgnoreCase(payType) && nonNullAmt(existingUnsettled.getAdvanceAmount()).compareTo(BigDecimal.ZERO) == 0) {
                existingUnsettled.setAdvanceAmount(addPaidAmount);
                platformPaymentRecordRepo.save(existingUnsettled);
            }
            platformPaymentService.updatePaymentStatus(payer, existingUnsettled.getId(), upd);
            return existingUnsettled.getId();
        }

        BigDecimal pending = recordTotal.subtract(addPaidAmount).max(BigDecimal.ZERO);
        String status = pending.compareTo(BigDecimal.ZERO) == 0 ? "PAID"
                : ("ADVANCE".equalsIgnoreCase(payType) ? "ADVANCE_PAID" : "PARTIALLY_PAID");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payerId", payer.getId());
        payload.put("receiverId", receiver.getId());
        payload.put("relatedModule", "BRAND_COLLABORATION");
        payload.put("relatedRecordId", c.getId());
        payload.put("totalAmount", recordTotal);
        payload.put("advanceAmount", "ADVANCE".equalsIgnoreCase(payType) ? addPaidAmount : BigDecimal.ZERO);
        payload.put("paidAmount", addPaidAmount);
        payload.put("paymentStatus", status);
        payload.put("paymentMethod", paymentMethod);
        payload.put("paymentDate", LocalDate.now().toString());
        payload.put("description", description);
        Map<String, Object> created = platformPaymentService.createRecord(payer, payload);
        Object idObj = created.get("id");
        return idObj instanceof Number n ? n.longValue() : (idObj != null ? Long.valueOf(String.valueOf(idObj)) : null);
    }

    private void syncLinkedRecordsOnPaymentSettled(
            BrandProfessionalContract c,
            BigDecimal paidNow,
            BigDecimal totalPaid,
            boolean fullyPaid,
            String method,
            String rzpPaymentId
    ) {
        if (hireRequestRepo != null && c.getBrandId() != null) {
            try {
                for (com.talentplatform.brand.model.HireRequest hr : hireRequestRepo.findByBrandId(c.getBrandId())) {
                    boolean matches = Objects.equals(hr.getContractId(), c.getId())
                            || (Objects.equals(hr.getTalentId(), c.getTalentId())
                                && hr.getCampaignTitle() != null
                                && c.getTitle() != null
                                && c.getTitle().toLowerCase(Locale.ROOT).contains(hr.getCampaignTitle().trim().toLowerCase(Locale.ROOT)));
                    if (!matches) continue;
                    Map<String, Object> wf = (hr.getWorkflowStateJson() != null && !hr.getWorkflowStateJson().isBlank())
                            ? objectMapper.readValue(hr.getWorkflowStateJson(), new TypeReference<Map<String, Object>>() {})
                            : new LinkedHashMap<>();
                    wf.put("paidAmount", totalPaid);
                    wf.put("paymentMethod", method);
                    wf.put("paymentStatus", fullyPaid ? "PAID" : "PARTIALLY_PAID");
                    if (rzpPaymentId != null && !rzpPaymentId.isBlank()) {
                        wf.put("lastRazorpayPaymentId", rzpPaymentId);
                        wf.put("razorpayPaymentId", rzpPaymentId);
                    }
                    if ("CASH".equalsIgnoreCase(method)) {
                        wf.put("cashMutuallyConfirmed", true);
                    }
                    if (fullyPaid) {
                        wf.put("payoutReleased", true);
                        wf.put("projectStatus", "COMPLETED");
                        hr.setStatus(com.talentplatform.brand.enums.HireRequestStatus.COMPLETED);
                    }
                    List<Map<String, Object>> hist = new ArrayList<>();
                    Object rawHist = wf.get("paymentHistory");
                    if (rawHist instanceof List<?> l) {
                        for (Object o : l) {
                            if (o instanceof Map<?, ?> m) {
                                Map<String, Object> copy = new LinkedHashMap<>();
                                m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                                hist.add(copy);
                            }
                        }
                    }
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("amount", paidNow);
                    entry.put("method", method);
                    entry.put("paymentId", rzpPaymentId != null && !rzpPaymentId.isBlank() ? rzpPaymentId : ("CASH-" + c.getContractCode()));
                    entry.put("paidAt", LocalDateTime.now().toString());
                    hist.add(entry);
                    wf.put("paymentHistory", hist);
                    hr.setWorkflowStateJson(objectMapper.writeValueAsString(wf));
                    hireRequestRepo.save(hr);
                }
            } catch (Exception ignored) {}
        }
        if (brandPromotionRequestRepo != null && c.getBrandId() != null && fullyPaid) {
            try {
                for (com.example.demo.model.BrandPromotionRequest bpr : brandPromotionRequestRepo.findByBrandIdOrderByIsBoostedDescIdDesc(c.getBrandId())) {
                    boolean matches = (bpr.getRequestCode() != null && safe(c.getScopeOfWork()).contains(bpr.getRequestCode()))
                            || (bpr.getCampaignTitle() != null && c.getTitle() != null
                                && c.getTitle().toLowerCase(Locale.ROOT).contains(bpr.getCampaignTitle().trim().toLowerCase(Locale.ROOT))
                                && Objects.equals(bpr.getInfluencerId(), c.getProfessionalUserId()));
                    if (!matches) continue;
                    bpr.setPaymentStatus("RELEASED");
                    if (rzpPaymentId != null && !rzpPaymentId.isBlank()) {
                        bpr.setRazorpayPaymentId(rzpPaymentId);
                    }
                    bpr.setStatus("COMPLETED");
                    bpr.setUpdatedAt(LocalDateTime.now());
                    brandPromotionRequestRepo.save(bpr);
                }
            } catch (Exception ignored) {}
        }
        if (campaignPromotionSyncService != null && fullyPaid) {
            try {
                campaignPromotionSyncService.markCompletedForContract(c);
            } catch (Exception ignored) {}
        }
    }

    private void validateAgreementReadyForPayment(BrandProfessionalContract c) {
        if (c.isDisputeFrozen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payments are frozen while a dispute is active.");
        }
        if (!STATUS_ACTIVE.equalsIgnoreCase(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Both Professional and Brand must complete & countersign the agreement before payment.");
        }
    }

    private BigDecimal computeContractPaidAmount(BrandProfessionalContract c) {
        if (platformPaymentRecordRepo == null || c == null) return BigDecimal.ZERO;
        String code = c.getContractCode() != null ? c.getContractCode().trim().toUpperCase(Locale.ROOT) : "";
        Long proUid = c.getProfessionalUserId();
        if (proUid == null && c.getProfessionalEmail() != null && !c.getProfessionalEmail().isBlank()) {
            proUid = resolveUserByEmail(c.getProfessionalEmail()).map(UserAccount::getId).orElse(null);
        }
        if (proUid == null) {
            if (c.getSettledPaymentRecordId() != null) {
                return platformPaymentRecordRepo.findById(c.getSettledPaymentRecordId())
                        .map(pr -> nonNullAmt(pr.getPaidAmount()))
                        .orElse(BigDecimal.ZERO);
            }
            return BigDecimal.ZERO;
        }
        final Long targetProId = proUid;
        BigDecimal sum = BigDecimal.ZERO;
        for (com.example.demo.model.PlatformPaymentRecord pr : platformPaymentRecordRepo.findByParticipantId(targetProId)) {
            if (pr.getReceiver() == null || !Objects.equals(pr.getReceiver().getId(), targetProId)) continue;
            if (pr.getRelatedModule() == null || !pr.getRelatedModule().toUpperCase(Locale.ROOT).startsWith("BRAND")) continue;
            boolean matchById = c.getSettledPaymentRecordId() != null && Objects.equals(pr.getId(), c.getSettledPaymentRecordId());
            boolean matchByCode = !code.isEmpty() && pr.getDescription() != null && pr.getDescription().toUpperCase(Locale.ROOT).contains(code);
            boolean matchByRecord = "BRAND_COLLABORATION".equalsIgnoreCase(pr.getRelatedModule()) && Objects.equals(pr.getRelatedRecordId(), c.getId());
            if (matchById || matchByCode || matchByRecord) {
                sum = sum.add(nonNullAmt(pr.getPaidAmount()));
            }
        }
        return sum;
    }

    private UserAccount resolveBrandOwnerUser(BrandProfessionalContract c, UserAccount fallback) {
        if (c != null && c.getBrandId() != null) {
            BrandProfile bp = brandRepo.findById(c.getBrandId()).orElse(null);
            if (bp != null && bp.getAccountEmail() != null && !bp.getAccountEmail().isBlank()) {
                UserAccount owner = userRepo.findFirstByEmailIgnoreCase(bp.getAccountEmail().trim()).orElse(null);
                if (owner != null) return owner;
            }
        }
        return fallback;
    }

    private UserAccount resolveProfessionalUser(BrandProfessionalContract c) {
        if (c == null) return null;
        if (c.getProfessionalUserId() != null) {
            UserAccount u = userRepo.findById(c.getProfessionalUserId()).orElse(null);
            if (u != null) return u;
        }
        if (c.getProfessionalEmail() != null && !c.getProfessionalEmail().isBlank()) {
            UserAccount u = resolveUserByEmail(c.getProfessionalEmail()).orElse(null);
            if (u != null) return u;
        }
        if (c.getTalentId() != null) {
            TalentProfile tp = talentRepo.findById(c.getTalentId()).orElse(null);
            if (tp != null && tp.getAccountEmail() != null && !tp.getAccountEmail().isBlank()) {
                return resolveUserByEmail(tp.getAccountEmail()).orElse(null);
            }
        }
        return null;
    }

    private static BigDecimal nonNullAmt(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    @Transactional
    public Map<String, Object> renewContract(Long brandId, Long contractId, LocalDate newEndDate, BigDecimal newPaymentAmount) {
        BrandProfessionalContract c = requireBrandContract(brandId, contractId);
        if (c.isDisputeFrozen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contract renewal is frozen until the active dispute is resolved.");
        }
        if (newEndDate == null || (c.getStartDate() != null && newEndDate.isBefore(c.getStartDate()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide a valid future end date.");
        }
        c.setEndDate(newEndDate);
        if (newPaymentAmount != null && newPaymentAmount.compareTo(BigDecimal.ZERO) > 0) {
            c.setPaymentAmount(newPaymentAmount);
        }
        c.setStatus(STATUS_ACTIVE);
        c.setNotified7Days(false);
        c.setNotified1Day(false);
        c.setNotifiedExpired(false);
        appendActivity(c, "CONTRACT_RENEWED", c.getBrandName(), "Renewed/extended until " + newEndDate + ".");
        BrandProfessionalContract saved = contractRepo.save(c);

        notifyBrand(saved, "CONTRACT_RENEWED", "Contract \"" + saved.getTitle() + "\" with " + saved.getProfessionalName() + " renewed until " + newEndDate + ".");
        notifyProfessional(saved, "Contract Renewed",
                saved.getBrandName() + " renewed \"" + saved.getTitle() + "\" until " + newEndDate + ".",
                "CONTRACT_RENEWED");
        syncContractAvailability(saved);
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> cancelContract(Long brandId, Long contractId, String actorName) {
        BrandProfessionalContract c = requireBrandContract(brandId, contractId);
        if (c.isDisputeFrozen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Contract cancellation is frozen until the active dispute is resolved.");
        }
        if (STATUS_CANCELLED.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contract is already cancelled.");
        }
        c.setStatus(STATUS_CANCELLED);
        appendActivity(c, "CONTRACT_CANCELLED", actorName != null && !actorName.isBlank() ? actorName : c.getBrandName(),
                "Contract cancelled by Brand.");
        BrandProfessionalContract saved = contractRepo.save(c);
        notifyProfessional(saved, "Contract Cancelled",
                saved.getBrandName() + " cancelled contract \"" + saved.getTitle() + "\".",
                "CONTRACT_CANCELLED");
        syncContractAvailability(saved);
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> acceptAndSignByProfessional(UserAccount user, Long contractId, String sigType, String sigData) {
        BrandProfessionalContract c = requireProfessionalContract(user, contractId);
        if (STATUS_DRAFT.equals(c.getStatus()) || STATUS_EXPIRED.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This contract cannot be signed in its current status.");
        }
        String cleanData = sigData == null ? "" : sigData.trim();
        if (cleanData.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Digital signature is required.");
        }
        String cleanType = "DRAWN".equalsIgnoreCase(sigType) ? "DRAWN" : "TYPED";
        c.setProfessionalSignatureType(cleanType);
        c.setProfessionalSignatureData(cleanData);
        c.setProfessionalSignedAt(LocalDateTime.now());
        c.setStatus(c.getBrandCountersignedAt() != null ? STATUS_ACTIVE : STATUS_PROFESSIONAL_SIGNED);

        String actor = user.getFullName() != null ? user.getFullName() : c.getProfessionalName();
        appendActivity(c, "PROFESSIONAL_SIGNED", actor, "Accepted & signed (" + cleanType + " e-signature).");
        BrandProfessionalContract saved = contractRepo.save(c);

        notifyBrand(saved, "CONTRACT_SIGNED",
                actor + " accepted and signed \"" + saved.getTitle() + "\". Ready for Brand countersignature.");
        if (saved.isRequiresPhysicalShipment() && shipmentService != null) {
            shipmentService.unlockForSignedContract(saved);
        }
        syncContractAvailability(saved);
        return toDto(saved);
    }

    private void syncContractAvailability(BrandProfessionalContract c) {
        if (availabilitySyncService == null || c == null) return;
        if (c.getProfessionalUserId() != null) {
            availabilitySyncService.syncForUserId(c.getProfessionalUserId());
        } else if (c.getProfessionalEmail() != null && !c.getProfessionalEmail().isBlank()) {
            availabilitySyncService.syncForEmail(c.getProfessionalEmail());
        } else if (c.getTalentId() != null) {
            availabilitySyncService.syncForTalentId(c.getTalentId());
        }
    }

    @Transactional
    public Map<String, Object> requestChangesByProfessional(UserAccount user, Long contractId, String comment) {
        BrandProfessionalContract c = requireProfessionalContract(user, contractId);
        String cleanComment = comment == null ? "" : comment.trim();
        if (cleanComment.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a revision comment.");
        }
        String actor = user.getFullName() != null ? user.getFullName() : c.getProfessionalName();
        appendComment(c, "PROFESSIONAL", actor, cleanComment);
        c.setStatus(STATUS_CHANGES_REQUESTED);
        appendActivity(c, "CHANGES_REQUESTED", actor, cleanComment);
        BrandProfessionalContract saved = contractRepo.save(c);

        notifyBrand(saved, "CONTRACT_CHANGES_REQUESTED",
                actor + " requested changes on \"" + saved.getTitle() + "\": " + cleanComment);
        return toDto(saved);
    }

    public byte[] generatePdfForBrand(Long brandId, Long contractId) {
        return buildContractPdf(requireBrandContract(brandId, contractId));
    }

    public byte[] generatePdfForProfessional(UserAccount user, Long contractId) {
        return buildContractPdf(requireProfessionalContract(user, contractId));
    }

    public String draftClause(Long brandId, String prompt, String templateType, String title) {
        String cleanPrompt = prompt == null ? "" : prompt.trim();
        if (cleanPrompt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a prompt for AI clause drafting.");
        }
        BrandProfile brand = brandRepo.findById(brandId).orElse(null);
        String brandName = brand != null && brand.getBrandName() != null ? brand.getBrandName() : "Brand";

        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                String systemPrompt = "Draft a concise, professional legal & scope-of-work contract clause for Entertainment World. "
                        + "Company: " + brandName + " | Template: " + safe(templateType) + " | Title: " + safe(title) + ". "
                        + "User instruction: " + cleanPrompt + ". Return plain text clauses only (no markdown fences).";
                String reply = callGemini(systemPrompt);
                if (reply != null && !reply.isBlank()) return reply.trim();
            } catch (Exception ignored) {
                // Fall back to deterministic clause generator
            }
        }
        return "Clause (" + safe(templateType).replace('_', ' ') + ") for " + brandName + ":\n"
                + "• Scope & Requirement: " + cleanPrompt + ".\n"
                + "• Usage & Intellectual Property: " + brandName + " receives non-exclusive commercial usage rights for the agreed campaign term, while the Professional retains portfolio showcase rights unless otherwise specified.\n"
                + "• Confidentiality & Compliance: Both parties agree to keep unreleased campaign briefs, pricing, and brand assets confidential throughout the contract duration and for 12 months thereafter.\n"
                + "• Payment & Milestones: Compensation shall be released upon verified milestone delivery and Brand sign-off.";
    }

    /**
     * Daily automated check on all ACTIVE contracts comparing endDate against today.
     * Fires simultaneous notifications to both Brand and Professional at 7 days, 1 day, and expiry.
     */
    @Transactional
    public int runDailyExpirationCheck() {
        List<BrandProfessionalContract> activeContracts = contractRepo.findByStatus(STATUS_ACTIVE);
        LocalDate today = LocalDate.now();
        int alertsSent = 0;

        for (BrandProfessionalContract c : activeContracts) {
            if (c.getEndDate() == null || c.isDisputeFrozen()) continue;
            if (shipmentService != null && shipmentService.isContractDeadlinePaused(c.getId())) continue;
            long daysLeft = ChronoUnit.DAYS.between(today, c.getEndDate());

            if (daysLeft < 0) {
                c.setStatus(STATUS_EXPIRED);
                appendActivity(c, "AUTO_EXPIRED", "System Scheduler", "Contract expired automatically after " + c.getEndDate() + ".");
                if (!c.isNotifiedExpired()) {
                    c.setNotifiedExpired(true);
                    String msg = "Contract \"" + c.getTitle() + "\" between " + c.getBrandName() + " and " + c.getProfessionalName() + " expired on " + c.getEndDate() + ".";
                    notifyBrand(c, "CONTRACT_EXPIRED", msg + " Use Renew Contract to extend.");
                    notifyProfessional(c, "Contract Expired", msg, "CONTRACT_EXPIRED");
                    alertsSent += 2;
                }
                contractRepo.save(c);
            } else if (daysLeft <= 1 && !c.isNotified1Day()) {
                c.setNotified1Day(true);
                String msg = "Urgent: Contract \"" + c.getTitle() + "\" (" + c.getBrandName() + " & " + c.getProfessionalName() + ") expires on " + c.getEndDate() + " (within 1 day).";
                notifyBrand(c, "CONTRACT_EXPIRING_1D", msg);
                notifyProfessional(c, "Contract Expiring Tomorrow", msg, "CONTRACT_EXPIRING_1D");
                contractRepo.save(c);
                alertsSent += 2;
            } else if (daysLeft <= 7 && !c.isNotified7Days()) {
                c.setNotified7Days(true);
                String msg = "Reminder: Contract \"" + c.getTitle() + "\" (" + c.getBrandName() + " & " + c.getProfessionalName() + ") expires in " + daysLeft + " days (" + c.getEndDate() + ").";
                notifyBrand(c, "CONTRACT_EXPIRING_7D", msg);
                notifyProfessional(c, "Contract Expiring Soon", msg, "CONTRACT_EXPIRING_7D");
                contractRepo.save(c);
                alertsSent += 2;
            }
        }
        return alertsSent;
    }

    public String summarizeContractsForBrand(Long brandId) {
        List<BrandProfessionalContract> list = contractRepo.findByBrandIdOrderByUpdatedAtDesc(brandId);
        if (list.isEmpty()) return "No Professional contracts created yet.";
        StringBuilder sb = new StringBuilder();
        list.stream().limit(8).forEach(c -> sb.append("- ")
                .append(c.getTitle()).append(" | Professional: ").append(c.getProfessionalName())
                .append(" | Status: ").append(c.getStatus())
                .append(" | Deliverables: ").append(safe(c.getDeliverables()))
                .append(" | Ends: ").append(c.getEndDate() != null ? c.getEndDate() : "N/A")
                .append(" | Amount: ₹").append(c.getPaymentAmount() != null ? c.getPaymentAmount() : BigDecimal.ZERO)
                .append("\n"));
        return sb.toString();
    }

    public String summarizeContractsForProfessional(UserAccount user) {
        List<Map<String, Object>> list = listForProfessional(user);
        if (list.isEmpty()) return "No Brand contracts assigned to you yet.";
        StringBuilder sb = new StringBuilder();
        list.stream().limit(8).forEach(c -> sb.append("- ")
                .append(c.get("title")).append(" | Brand: ").append(c.get("brandName"))
                .append(" | Status: ").append(c.get("status"))
                .append(" | Deliverables: ").append(safe(String.valueOf(c.get("deliverables"))))
                .append(" | Ends: ").append(c.get("endDate") != null ? c.get("endDate") : "N/A")
                .append("\n"));
        return sb.toString();
    }

    private BrandProfessionalContract requireBrandContract(Long brandId, Long contractId) {
        return contractRepo.findByIdAndBrandId(contractId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found in this brand workspace."));
    }

    private BrandProfessionalContract requireProfessionalContract(UserAccount user, Long contractId) {
        BrandProfessionalContract c = contractRepo.findById(contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        boolean matchesId = user.getId() != null && user.getId().equals(c.getProfessionalUserId());
        boolean matchesEmail = user.getEmail() != null && c.getProfessionalEmail() != null
                && user.getEmail().trim().equalsIgnoreCase(c.getProfessionalEmail().trim());
        if (!matchesId && !matchesEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this contract.");
        }
        return c;
    }

    private void applyContractFields(BrandProfessionalContract c, Map<String, Object> body) {
        String title = str(body.get("title"));
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contract Title is required.");
        }
        c.setTitle(title.trim());
        String templateType = str(body.get("templateType"));
        if (templateType != null && !templateType.isBlank()) c.setTemplateType(templateType.trim().toUpperCase());
        String contractCode = str(body.get("contractCode"));
        if (contractCode != null && !contractCode.isBlank()) c.setContractCode(contractCode.trim());
        c.setScopeOfWork(str(body.get("scopeOfWork")));
        c.setDeliverables(str(body.get("deliverables")));
        c.setLegalTerms(str(body.get("legalTerms")));
        c.setTerminationTerms(str(body.get("terminationTerms")));
        c.setPaymentMilestones(str(body.get("paymentMilestones")));
        c.setStartDate(parseDate(body.get("startDate")));
        c.setEndDate(parseDate(body.get("endDate")));
        String renewalOption = str(body.get("renewalOption"));
        if (renewalOption != null && !renewalOption.isBlank()) c.setRenewalOption(renewalOption.trim().toUpperCase());
        c.setRenewalUpToDate(parseDate(body.get("renewalUpToDate")));
        c.setPaymentAmount(parseDecimal(body.get("paymentAmount")));
        c.setRequiresPhysicalShipment(Boolean.TRUE.equals(body.get("requiresPhysicalShipment"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("requiresPhysicalShipment"))));
        String brandSigData = str(body.get("brandSignatureData"));
        if (brandSigData != null && !brandSigData.isBlank()) {
            String brandSigType = str(body.get("brandSignatureType"));
            c.setBrandSignatureType("DRAWN".equalsIgnoreCase(brandSigType) ? "DRAWN" : "TYPED");
            c.setBrandSignatureData(brandSigData.trim());
            c.setBrandSignatureName("DRAWN".equalsIgnoreCase(brandSigType) ? c.getBrandName() : brandSigData.trim());
        }
    }

    private boolean isExpiringSoon(BrandProfessionalContract c, LocalDate today) {
        if (c.getEndDate() == null) return false;
        long days = ChronoUnit.DAYS.between(today, c.getEndDate());
        return days >= 0 && days <= 7;
    }

    private void notifyBrand(BrandProfessionalContract c, String type, String message) {
        Notification n = new Notification();
        n.setBrandId(c.getBrandId());
        n.setType(type);
        n.setMessage(message);
        n.setRead(false);
        brandNotifRepo.save(n);
    }

    private void notifyProfessional(BrandProfessionalContract c, String title, String message, String type) {
        UserAccount recipient = null;
        if (c.getProfessionalUserId() != null) {
            recipient = userRepo.findById(c.getProfessionalUserId()).orElse(null);
        }
        if (recipient == null && c.getProfessionalEmail() != null && !c.getProfessionalEmail().isBlank()) {
            recipient = resolveUserByEmail(c.getProfessionalEmail()).orElse(null);
        }
        if (recipient != null) {
            userNotifRepo.save(new VendorNotification(recipient, title, message, type, c.getId()));
        }
    }

    private Optional<UserAccount> resolveUserByEmail(String email) {
        if (email == null || email.isBlank()) return Optional.empty();
        String trimmed = email.trim();
        return userRepo.findByEmailAndRole(trimmed, UserRole.ACTOR)
                .or(() -> userRepo.findByEmailAndRole(trimmed, UserRole.INFLUENCER))
                .or(() -> userRepo.findFirstByEmailIgnoreCase(trimmed));
    }

    private void appendComment(BrandProfessionalContract c, String authorRole, String authorName, String comment) {
        List<Map<String, Object>> list = readJsonList(c.getRevisionCommentsJson());
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("authorRole", authorRole);
        item.put("authorName", authorName);
        item.put("comment", comment);
        item.put("createdAt", LocalDateTime.now().toString());
        list.add(item);
        c.setRevisionCommentsJson(writeJsonList(list));
    }

    private void appendActivity(BrandProfessionalContract c, String action, String actor, String note) {
        List<Map<String, Object>> list = readJsonList(c.getActivityHistoryJson());
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("action", action);
        item.put("actor", actor);
        item.put("note", note);
        item.put("timestamp", LocalDateTime.now().toString());
        list.add(item);
        c.setActivityHistoryJson(writeJsonList(list));
    }

    private byte[] buildContractPdf(BrandProfessionalContract c) {
        List<String> lines = new ArrayList<>();
        lines.add("Contract ID       : " + (c.getContractCode() != null ? c.getContractCode() : ("#" + c.getId())));
        lines.add("Template          : " + safe(c.getTemplateType()));
        lines.add("Status            : " + safe(c.getStatus()));
        lines.add("Brand / Company   : " + safe(c.getBrandName()));
        lines.add("Professional      : " + safe(c.getProfessionalName()) + (c.getProfessionalEmail() != null ? " (" + c.getProfessionalEmail() + ")" : ""));
        lines.add("Term              : " + safe(String.valueOf(c.getStartDate())) + " to " + safe(String.valueOf(c.getEndDate())));
        lines.add("Renewal Option    : " + safe(c.getRenewalOption()) + (c.getRenewalUpToDate() != null ? (" (Up to " + c.getRenewalUpToDate() + ")") : ""));
        lines.add("Payment Amount    : INR " + (c.getPaymentAmount() != null ? c.getPaymentAmount() : BigDecimal.ZERO));
        lines.add("------------------------------------------------------------");
        lines.add("SCOPE OF WORK:");
        addWrapped(lines, c.getScopeOfWork());
        lines.add("DELIVERABLES:");
        addWrapped(lines, c.getDeliverables());
        lines.add("PAYMENT MILESTONES:");
        addWrapped(lines, c.getPaymentMilestones());
        lines.add("LEGAL & COMPLIANCE TERMS:");
        addWrapped(lines, c.getLegalTerms());
        lines.add("TERMINATION TERMS:");
        addWrapped(lines, c.getTerminationTerms());
        lines.add("------------------------------------------------------------");
        lines.add("Professional Sign : " + (c.getProfessionalSignedAt() != null
                ? ("Signed (" + safe(c.getProfessionalSignatureType()) + ") at " + c.getProfessionalSignedAt())
                : "Pending"));
        lines.add("Brand Signature   : " + (c.getBrandCountersignedAt() != null
                ? (safe(c.getBrandSignatureName()) + " (" + safe(c.getBrandSignatureType()) + ") at " + c.getBrandCountersignedAt())
                : (c.getBrandSignatureData() != null && !c.getBrandSignatureData().isBlank() ? "Prepared (" + safe(c.getBrandSignatureType()) + ")" : "Pending")));
        return SimplePdfGenerator.buildSimplePdf("ENTERTAINMENT WORLD - " + safe(c.getTitle()), lines);
    }

    private void addWrapped(List<String> out, String text) {
        String clean = safe(text);
        if (clean.isEmpty()) {
            out.add("  (Not specified)");
            return;
        }
        for (String para : clean.split("\\r?\\n")) {
            int i = 0;
            while (i < para.length()) {
                int end = Math.min(i + 78, para.length());
                out.add("  " + para.substring(i, end));
                i = end;
            }
        }
    }

    private Map<String, Object> toDto(BrandProfessionalContract c) {
        LocalDate today = LocalDate.now();
        Long daysRemaining = c.getEndDate() != null ? ChronoUnit.DAYS.between(today, c.getEndDate()) : null;
        boolean expiringSoon = STATUS_ACTIVE.equals(c.getStatus()) && isExpiringSoon(c, today);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("contractCode", c.getContractCode() != null ? c.getContractCode() : String.format("EW-CON-%04d", c.getId()));
        m.put("brandId", c.getBrandId());
        m.put("brandName", c.getBrandName());
        String brandLogoUrl = "";
        if (c.getBrandId() != null && brandRepo != null) {
            brandLogoUrl = brandRepo.findById(c.getBrandId())
                    .map(b -> b.getLogoUrl() != null ? b.getLogoUrl().trim() : "")
                    .orElse("");
        }
        m.put("brandLogoUrl", brandLogoUrl);
        m.put("companyLogoPath", brandLogoUrl);
        m.put("talentId", c.getTalentId());
        m.put("professionalUserId", c.getProfessionalUserId());
        m.put("professionalName", c.getProfessionalName());
        m.put("professionalEmail", c.getProfessionalEmail());
        m.put("templateType", c.getTemplateType());
        m.put("title", c.getTitle());
        m.put("scopeOfWork", c.getScopeOfWork());
        m.put("deliverables", c.getDeliverables());
        m.put("legalTerms", c.getLegalTerms());
        m.put("terminationTerms", c.getTerminationTerms());
        m.put("startDate", c.getStartDate());
        m.put("endDate", c.getEndDate());
        m.put("renewalOption", c.getRenewalOption());
        m.put("renewalUpToDate", c.getRenewalUpToDate());
        m.put("paymentAmount", c.getPaymentAmount());
        m.put("paymentMilestones", c.getPaymentMilestones());
        m.put("status", c.getStatus());
        m.put("disputeFrozen", c.isDisputeFrozen());
        m.put("requiresPhysicalShipment", c.isRequiresPhysicalShipment());
        m.put("contractType", c.getContractType() != null ? c.getContractType() : "PROFESSIONAL");
        m.put("partyType", c.getPartyType() != null ? c.getPartyType() : "PROFESSIONAL");
        m.put("recipientId", c.getRecipientId() != null ? c.getRecipientId() : (c.getTalentId() != null ? String.valueOf(c.getTalentId()) : ""));
        m.put("recipientName", c.getRecipientName() != null ? c.getRecipientName() : c.getProfessionalName());
        m.put("scopeOrTier", c.getScopeOrTier() != null ? c.getScopeOrTier() : (c.getSponsorshipTier() != null ? c.getSponsorshipTier() : ""));
        m.put("eventName", c.getEventName() != null ? c.getEventName() : "");
        m.put("eventVenue", c.getEventVenue() != null ? c.getEventVenue() : "");
        m.put("eventCity", c.getEventCity() != null ? c.getEventCity() : "");
        m.put("eventDates", c.getEventDates() != null ? c.getEventDates() : "");
        m.put("counterpartyGstin", c.getCounterpartyGstin() != null ? c.getCounterpartyGstin() : "");
        m.put("sponsorshipTier", c.getSponsorshipTier() != null ? c.getSponsorshipTier() : "");
        m.put("baseAmount", c.getBaseAmount());
        m.put("gstAdded", c.isGstAdded());
        m.put("gstAmount", c.getGstAmount());
        m.put("tdsDeducted", c.isTdsDeducted());
        m.put("tdsAmount", c.getTdsAmount());
        m.put("payoutSplit", c.getPayoutSplit() != null ? c.getPayoutSplit() : "50/50");
        m.put("payoutWindowDays", c.getPayoutWindowDays() != null ? c.getPayoutWindowDays() : 7);
        m.put("lateInterestPct", c.getLateInterestPct() != null ? c.getLateInterestPct() : "1.5%/month");
        m.put("breachCureHours", c.getBreachCureHours() != null ? c.getBreachCureHours() : 48);
        m.put("refundTiersJson", c.getRefundTiersJson() != null ? c.getRefundTiersJson() : "");
        m.put("signedPdfUrl", c.getSignedPdfUrl() != null ? c.getSignedPdfUrl() : "");
        m.put("executionProofUrl", c.getExecutionProofUrl() != null ? c.getExecutionProofUrl() : "");
        m.put("executionProofApproved", c.isExecutionProofApproved());
        if (shipmentService != null) {
            Map<String, Object> ship = shipmentService.getContractShipmentDto(c.getId());
            if (ship != null) {
                m.put("shipment", ship);
                m.put("deliverableDeadlinePaused", Boolean.TRUE.equals(ship.get("deliverableDeadlinePaused")));
            }
        }
        m.put("expiringSoon", expiringSoon);
        m.put("daysRemaining", daysRemaining);
        m.put("professionalSignatureType", c.getProfessionalSignatureType());
        m.put("professionalSignatureData", c.getProfessionalSignatureData());
        m.put("professionalSignedAt", c.getProfessionalSignedAt());
        m.put("brandSignatureName", c.getBrandSignatureName());
        m.put("brandSignatureType", c.getBrandSignatureType());
        m.put("brandSignatureData", c.getBrandSignatureData());
        m.put("brandCountersignedAt", c.getBrandCountersignedAt());
        m.put("revisionComments", readJsonList(c.getRevisionCommentsJson()));
        m.put("activityHistory", readJsonList(c.getActivityHistoryJson()));

        BigDecimal contractAmt = nonNullAmt(c.getPaymentAmount());
        BigDecimal paidAmt = computeContractPaidAmount(c);
        BigDecimal remainingAmt = contractAmt.subtract(paidAmt).max(BigDecimal.ZERO);
        boolean fullyPaid = (contractAmt.compareTo(BigDecimal.ZERO) > 0 && paidAmt.compareTo(contractAmt) >= 0)
                || ("PAID".equalsIgnoreCase(c.getPaymentSettlementStatus()) && c.getSettledPaymentRecordId() != null);
        String settlementStatus = fullyPaid
                ? "PAID"
                : (paidAmt.compareTo(BigDecimal.ZERO) > 0
                    ? "PARTIALLY_PAID"
                    : ((c.isCashPaidByBrand() || c.isCashPaidByProfessional())
                        ? "CASH_PENDING_MUTUAL"
                        : "UNPAID"));
        m.put("paymentMethodChosen", c.getPaymentMethodChosen() != null ? c.getPaymentMethodChosen() : "");
        m.put("paymentSettlementStatus", settlementStatus);
        m.put("cashPaidByBrand", c.isCashPaidByBrand());
        m.put("cashPaidByBrandAt", c.getCashPaidByBrandAt());
        m.put("cashPaidByProfessional", c.isCashPaidByProfessional());
        m.put("cashPaidByProfessionalAt", c.getCashPaidByProfessionalAt());
        m.put("cashPaidAmount", c.getCashPaidAmount() != null ? c.getCashPaidAmount() : remainingAmt);
        m.put("cashPaymentNote", c.getCashPaymentNote() != null ? c.getCashPaymentNote() : "");
        m.put("settledPaymentRecordId", c.getSettledPaymentRecordId());
        m.put("settledRazorpayPaymentId", c.getSettledRazorpayPaymentId() != null ? c.getSettledRazorpayPaymentId() : "");
        m.put("paidAmount", paidAmt);
        m.put("remainingAmount", remainingAmt);
        m.put("fullyPaid", fullyPaid);

        m.put("createdAt", c.getCreatedAt());
        m.put("updatedAt", c.getUpdatedAt());
        return m;
    }

    private List<Map<String, Object>> readJsonList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, LIST_MAP_TYPE);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String writeJsonList(List<Map<String, Object>> list) {
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String callGemini(String prompt) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent?key=" + geminiApiKey;
        Map<String, Object> payload = Map.of(
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt))))
        );
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() < 200 || res.statusCode() >= 300) return null;
        Map<?, ?> root = objectMapper.readValue(res.body(), Map.class);
        List<?> candidates = (List<?>) root.get("candidates");
        if (candidates == null || candidates.isEmpty()) return null;
        Map<?, ?> first = (Map<?, ?>) candidates.get(0);
        Map<?, ?> content = (Map<?, ?>) first.get("content");
        if (content == null) return null;
        List<?> parts = (List<?>) content.get("parts");
        if (parts == null || parts.isEmpty()) return null;
        Object text = ((Map<?, ?>) parts.get(0)).get("text");
        return text == null ? null : String.valueOf(text);
    }

    private static String safe(String s) { return s == null ? "" : s; }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static Long parseLong(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        return Long.valueOf(String.valueOf(o).trim());
    }
    private static LocalDate parseDate(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        return LocalDate.parse(String.valueOf(o).trim());
    }
    private static BigDecimal parseDecimal(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return BigDecimal.ZERO;
        return new BigDecimal(String.valueOf(o).trim());
    }
}
