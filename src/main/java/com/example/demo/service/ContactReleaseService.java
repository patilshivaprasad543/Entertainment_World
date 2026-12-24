package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProductionScheduleItem;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProductionScheduleItemRepository;
import in.sp.main.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Contact Release Fee & Direct PC -> Actor Lifecycle service.
 * Enforces the new payment model strictly on the server:
 *   CC sends hidden-contact profiles -> PC selects -> Actor consents ->
 *   PC pays per-candidate Contact Release Fee (+GST) via existing Razorpay ->
 *   Per-candidate contact released -> Offer Letter (versioned + expiry) ->
 *   Agreement (read-only) -> Direct PC->Actor Advance & Balance (manual + TDS) ->
 *   Shoot Schedule & Attendance (reusing ProductionScheduleItem).
 */
@Service
public class ContactReleaseService {

    private static final Logger log = LoggerFactory.getLogger(ContactReleaseService.class);
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    public static final String LEGAL_DISCLAIMER = "Sample terms. Please have these reviewed by a lawyer before use.";
    public static final String TAX_NOTICE = "Tax settings must be confirmed with your accountant before going live.";

    private final FaceRequestRepository faceRequestRepo;
    private final ShortlistedProfileRepository shortlistRepo;
    private final ActorConsentRepository consentRepo;
    private final OfferLetterRepository offerLetterRepo;
    private final ShootAttendanceRepository shootAttendanceRepo;
    private final PaymentRequestRepository paymentRequestRepo;
    private final AgreementRepository agreementRepo;
    private final ActorPaymentRepository actorPaymentRepo;
    private final TaxSettingRepository taxSettingRepo;
    private final ActivityLogRepository activityLogRepo;
    private final ArtistProfileRepository artistRepo;
    private final CastingProjectRepository projectRepo;
    private final ProductionScheduleItemRepository scheduleRepo;
    private final ProductionHouseVerificationService phVerificationService;
    private final FaceRequestDocumentPdfService pdfService;
    private final NotificationService companyAndActorNotifService;

    @Autowired(required = false)
    private FaceRequestMessagingService messagingService;

    @Autowired(required = false)
    private MessageThreadRepository threadRepo;

    @Autowired(required = false)
    private MessageRepository messageRepo;

    @Autowired(required = false)
    private ProductionConfirmationRepository confirmationRepo;

    public ContactReleaseService(
            FaceRequestRepository faceRequestRepo,
            ShortlistedProfileRepository shortlistRepo,
            ActorConsentRepository consentRepo,
            OfferLetterRepository offerLetterRepo,
            ShootAttendanceRepository shootAttendanceRepo,
            PaymentRequestRepository paymentRequestRepo,
            AgreementRepository agreementRepo,
            ActorPaymentRepository actorPaymentRepo,
            TaxSettingRepository taxSettingRepo,
            ActivityLogRepository activityLogRepo,
            ArtistProfileRepository artistRepo,
            CastingProjectRepository projectRepo,
            ProductionScheduleItemRepository scheduleRepo,
            ProductionHouseVerificationService phVerificationService,
            FaceRequestDocumentPdfService pdfService,
            NotificationService companyAndActorNotifService
    ) {
        this.faceRequestRepo = faceRequestRepo;
        this.shortlistRepo = shortlistRepo;
        this.consentRepo = consentRepo;
        this.offerLetterRepo = offerLetterRepo;
        this.shootAttendanceRepo = shootAttendanceRepo;
        this.paymentRequestRepo = paymentRequestRepo;
        this.agreementRepo = agreementRepo;
        this.actorPaymentRepo = actorPaymentRepo;
        this.taxSettingRepo = taxSettingRepo;
        this.activityLogRepo = activityLogRepo;
        this.artistRepo = artistRepo;
        this.projectRepo = projectRepo;
        this.scheduleRepo = scheduleRepo;
        this.phVerificationService = phVerificationService;
        this.pdfService = pdfService;
        this.companyAndActorNotifService = companyAndActorNotifService;
    }

    public TaxSetting getTaxSettings() {
        return taxSettingRepo.findBySettingCode("DEFAULT").orElseGet(TaxSetting::new);
    }

    // ==================== 1. ACTOR CONSENT ====================

    @Transactional
    public Map<String, Object> requestConsentsForSelected(UserAccount phUser, Long faceRequestId, boolean acceptAntiBypass) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(faceRequestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        enforceContactReleaseModel(fr);

        if (acceptAntiBypass) {
            fr.setAntiBypassAccepted(true);
            fr.setAntiBypassAcceptedAt(LocalDateTime.now());
            fr.setUpdatedAt(LocalDateTime.now());
            faceRequestRepo.save(fr);
        } else if (!fr.isAntiBypassAccepted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Please accept the anti-bypass platform terms before requesting actor contact release.");
        }

        List<ShortlistedProfile> selected = shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                .filter(sp -> "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .toList();
        if (selected.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No candidates are marked SELECTED yet.");
        }

        int createdCount = 0;
        for (ShortlistedProfile sp : selected) {
            if (sp.isContactReleased()) continue;
            ActorConsent existing = consentRepo.findByShortlistedProfileId(sp.getId()).orElse(null);
            if (existing != null) continue;

            ActorConsent c = new ActorConsent();
            c.setFaceRequestId(fr.getId());
            c.setProjectId(sp.getProjectId());
            c.setShortlistedProfileId(sp.getId());
            c.setProductionHouseId(ph.getId());
            c.setCastingCompanyId(fr.getCastingCompany().getId());
            c.setArtistId(sp.getArtist().getId());
            c.setCharacterId(sp.getCharacter().getId());
            c.setActorName(sp.getArtist().getFullName());
            c.setCharacterName(sp.getCharacter().getName());
            c.setProjectName(fr.getProjectName());
            c.setProductionHouseName(ph.getCompanyName());
            c.setStatus("REQUESTED");
            c.setRequestedAt(LocalDateTime.now());
            c.setUpdatedAt(LocalDateTime.now());
            consentRepo.save(c);

            sp.setConsentStatus("REQUESTED");
            shortlistRepo.save(sp);
            createdCount++;

            companyAndActorNotifService.notifyActor(
                    sp.getArtist(),
                    "Consent Requested — " + fr.getProjectName(),
                    ph.getCompanyName() + " selected you for '" + sp.getCharacter().getName()
                            + "'. Allow sharing your contact details with this production company?",
                    "CONSENT_REQUESTED",
                    fr.getId()
            );
            logActivity(fr.getId(), "CONSENT_REQUESTED", "PRODUCTION_HOUSE", ph.getCompanyName(),
                    "Requested contact consent from " + sp.getArtist().getFullName() + " for role " + sp.getCharacter().getName());
        }

        if (createdCount > 0) {
            companyAndActorNotifService.notifyCompany(
                    fr.getCastingCompany().getId(),
                    fr.getCastingCompany().getCompanyEmail(),
                    "Contact Release Requested (" + fr.getProjectName() + ")",
                    ph.getCompanyName() + " requested contact release for " + createdCount + " selected candidate(s). Awaiting actor consent."
            );
            postSystemMsg(fr, "Contact release requested for " + createdCount + " selected candidate(s). Awaiting actor consent.");
        }

        return Map.of(
                "faceRequestId", fr.getId(),
                "requestedCount", createdCount,
                "totalSelected", selected.size(),
                "consents", consentRepo.findByFaceRequestIdOrderByRequestedAtDesc(fr.getId()).stream().map(this::toConsentMap).toList()
        );
    }

        // CC-triggered Actor Consent: asks the confirmed candidate for permission to share contact details with PC
        @Transactional
        public Map<String, Object> requestConsentFromCastingCompany(CastingCompany cc, Long shortlistedProfileId) {
            ShortlistedProfile sp = shortlistRepo.findById(shortlistedProfileId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found."));
            FaceRequest fr = sp.getFaceRequest();
            if (!Objects.equals(fr.getCastingCompany().getId(), cc.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this candidate.");
            }
            if (sp.isContactReleased()) {
                return Map.of("shortlistedProfileId", sp.getId(), "consentStatus", sp.getConsentStatus(), "contactReleased", true, "message", "Contact already released to Production Company.");
            }
            ActorConsent existing = consentRepo.findByShortlistedProfileId(sp.getId()).orElse(null);
            if (existing != null) {
                return toConsentMap(existing);
            }
            ProductionHouse ph = fr.getProductionHouse();
            ActorConsent c = new ActorConsent();
            c.setFaceRequestId(fr.getId());
            c.setProjectId(sp.getProjectId());
            c.setShortlistedProfileId(sp.getId());
            c.setProductionHouseId(ph.getId());
            c.setCastingCompanyId(cc.getId());
            c.setArtistId(sp.getArtist().getId());
            c.setCharacterId(sp.getCharacter().getId());
            c.setActorName(sp.getArtist().getFullName());
            c.setCharacterName(sp.getCharacter().getName());
            c.setProjectName(fr.getProjectName());
            c.setProductionHouseName(ph.getCompanyName());
            c.setStatus("REQUESTED");
            c.setRequestedAt(LocalDateTime.now());
            c.setUpdatedAt(LocalDateTime.now());
            c = consentRepo.save(c);

            sp.setConsentStatus("REQUESTED");
            shortlistRepo.save(sp);

            companyAndActorNotifService.notifyActor(
                    sp.getArtist(),
                    "Permission to Share Contact — " + fr.getProjectName(),
                    ph.getCompanyName() + " confirmed you for '" + sp.getCharacter().getName()
                            + "'. Allow " + cc.getCompanyName() + " to share your contact details with this production company?",
                    "CONSENT_REQUESTED",
                    fr.getId()
            );
            phVerificationService.notifyProductionHouse(
                    ph,
                    "Actor Permission Requested — " + sp.getArtist().getFullName(),
                    cc.getCompanyName() + " asked " + sp.getArtist().getFullName() + " for permission to release contact details.",
                    "CONSENT_REQUESTED",
                    fr.getId()
            );
            postSystemMsg(fr, cc.getCompanyName() + " asked " + sp.getArtist().getFullName() + " for permission to share contact details with " + ph.getCompanyName() + ".");
            logActivity(fr.getId(), "CONSENT_REQUESTED", "CASTING_COMPANY", cc.getCompanyName(),
                    "Asked " + sp.getArtist().getFullName() + " for permission to share contact details with " + ph.getCompanyName());
            return toConsentMap(c);
        }

        @Transactional(readOnly = true)
        public List<Map<String, Object>> listConsentsForActor(UserAccount actorUser) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) return List.of();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Long aid : artistIds) {
            for (ActorConsent c : consentRepo.findByArtistIdOrderByRequestedAtDesc(aid)) {
                out.add(toConsentMap(c));
            }
        }
        return out;
    }

    @Transactional
    public Map<String, Object> respondConsent(UserAccount actorUser, Long consentId, String decisionRaw, String actorNote) {
        List<Long> artistIds = findArtistIds(actorUser);
        ActorConsent c = consentRepo.findById(consentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Consent request not found."));
        if (!artistIds.contains(c.getArtistId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to respond to this consent request.");
        }
        if (!"REQUESTED".equalsIgnoreCase(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Consent already responded: " + c.getStatus());
        }

        String decision = normalize(decisionRaw);
        if (!Set.of("ALLOWED", "ALLOW", "DECLINED", "DECLINE").contains(decision)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision must be ALLOW or DECLINE.");
        }
        String finalStatus = decision.startsWith("ALLOW") ? "ALLOWED" : "DECLINED";
        c.setStatus(finalStatus);
        c.setActorNote(trim(actorNote, 1000));
        c.setRespondedAt(LocalDateTime.now());
        c.setUpdatedAt(LocalDateTime.now());
        consentRepo.save(c);

        ShortlistedProfile sp = shortlistRepo.findById(c.getShortlistedProfileId()).orElse(null);
        FaceRequest fr = faceRequestRepo.findById(c.getFaceRequestId()).orElse(null);
        if (sp != null) {
            sp.setConsentStatus(finalStatus);
            if ("DECLINED".equals(finalStatus)) {
                sp.setPhDecision("REJECTED");
                sp.setActorNote("Actor declined contact sharing consent.");
            } else if ("ALLOWED".equals(finalStatus) && !sp.isContactReleased() && fr != null) {
                // If the Production House has already paid the fee (PAID / FUNDS_CONFIRMED), auto-release contact immediately!
                PaymentRequest paidPr = paymentRequestRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).orElse(null);
                if (paidPr != null && (paidPr.isFundsConfirmed() || "PAID".equalsIgnoreCase(paidPr.getStatus()) || "FUNDS_CONFIRMED".equalsIgnoreCase(paidPr.getStatus()))) {
                    sp.setContactReleased(true);
                    sp.setContactReleasedAt(LocalDateTime.now());
                    sp.setContactReleasePaymentId(paidPr.getId());
                }
            }
            shortlistRepo.save(sp);
        }

        TaxSetting settings = getTaxSettings();
        String msg = "ALLOWED".equals(finalStatus)
                ? c.getActorName() + " ALLOWED sharing contact details for " + c.getProjectName() + ". Ready for Contact Release Fee payment."
                : c.getActorName() + " DECLINED sharing contact details for " + c.getProjectName()
                  + ". Policy: " + settings.getRefundOrReplacementPolicy() + " (" + settings.getReplacementWindowDays() + " days window).";

        if (fr != null) {
            phVerificationService.notifyProductionHouse(fr.getProductionHouse(),
                    "Consent " + finalStatus + " — " + c.getActorName(), msg, "CONSENT_" + finalStatus, fr.getId());
            companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(),
                    fr.getCastingCompany().getCompanyEmail(),
                    "Consent " + finalStatus + " — " + c.getActorName(), msg);
            postSystemMsg(fr, msg);
            logActivity(fr.getId(), "CONSENT_" + finalStatus, "ACTOR", c.getActorName(), msg);
        }
        return toConsentMap(c);
    }

    // ==================== 2. CONTACT RELEASE PAYMENT REQUEST & RELEASE ====================

    @Transactional
    public Map<String, Object> sendContactReleasePaymentRequest(CastingCompany cc, Long faceRequestId, List<Long> requestedProfileIds, Integer dueDaysOverride) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(faceRequestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        enforceContactReleaseModel(fr);

        List<ShortlistedProfile> consenting = shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                .filter(sp -> "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .filter(sp -> "ALLOWED".equalsIgnoreCase(sp.getConsentStatus()))
                .filter(sp -> !sp.isContactReleased())
                .filter(sp -> requestedProfileIds == null || requestedProfileIds.isEmpty() || requestedProfileIds.contains(sp.getId()))
                .toList();

        if (consenting.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No consented, unreleased candidates found. Actors must ALLOW consent before sending a Contact Release Payment Request.");
        }

        TaxSetting settings = getTaxSettings();
        BigDecimal feePerCandidate = settings.getContactReleaseFeeValue().setScale(2, RoundingMode.HALF_UP);
        int count = consenting.size();
        BigDecimal serviceFee = feePerCandidate.multiply(BigDecimal.valueOf(count)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gstRate = settings.getGstRatePercent().setScale(2, RoundingMode.HALF_UP);
        BigDecimal gstAmount = serviceFee.multiply(gstRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        boolean interState = isInterState(fr.getProductionHouse().getState(), settings.getPlatformState());
        BigDecimal cgst = interState ? BigDecimal.ZERO : gstAmount.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
        BigDecimal sgst = interState ? BigDecimal.ZERO : gstAmount.subtract(cgst);
        BigDecimal igst = interState ? gstAmount : BigDecimal.ZERO;
        BigDecimal total = serviceFee.add(gstAmount).setScale(2, RoundingMode.HALF_UP);

        // Reuse existing Agreement if present, or create a lightweight reference ID (0 if none yet)
        Long agreementId = agreementRepo.findByFaceRequestId(fr.getId())
                .map(Agreement::getId).orElse(0L);

        int dueDays = dueDaysOverride != null && dueDaysOverride > 0 ? dueDaysOverride : 5;
        PaymentRequest pr = new PaymentRequest();
        pr.setPaymentRequestCode("CR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        pr.setFaceRequestId(fr.getId());
        pr.setAgreementId(agreementId);
        pr.setProductionHouseId(fr.getProductionHouse().getId());
        pr.setCastingCompanyId(cc.getId());
        pr.setRequestType("CONTACT_RELEASE");
        pr.setCandidateCount(count);
        pr.setFeePerCandidate(feePerCandidate);
        pr.setActorAdvancesTotal(BigDecimal.ZERO);
        pr.setServiceFeeType(settings.getContactReleaseFeeType());
        pr.setServiceFeeRate(feePerCandidate);
        pr.setServiceFeeAmount(serviceFee);
        pr.setGstRatePercent(gstRate);
        pr.setGstSupplyType(interState ? "IGST" : "CGST_SGST");
        pr.setCgstAmount(cgst);
        pr.setSgstAmount(sgst);
        pr.setIgstAmount(igst);
        pr.setGstAmount(gstAmount);
        pr.setEstimatedTdsAmount(BigDecimal.ZERO);
        pr.setTotalPayableAmount(total);
        pr.setDueDate(LocalDate.now().plusDays(dueDays));
        pr.setStatus("SENT");
        try {
            pr.setReleasedProfileIdsJson(JSON.writeValueAsString(consenting.stream().map(ShortlistedProfile::getId).toList()));
        } catch (Exception ignored) {
            pr.setReleasedProfileIdsJson("[]");
        }
        pr.setNotes("Contact Release Fee for " + count + " consenting candidate(s) @ INR " + feePerCandidate + " + " + gstRate + "% GST. Actor fees are paid directly by Production House.");
        pr = paymentRequestRepo.save(pr);

        phVerificationService.notifyProductionHouse(
                fr.getProductionHouse(),
                "Contact Release Payment Requested — " + fr.getProjectName(),
                "Pay INR " + total + " (" + count + " candidate(s) × INR " + feePerCandidate + " + GST) to unlock actor contact details.",
                "PAYMENT_REQUESTED",
                fr.getId()
        );
        postSystemMsg(fr, "Contact Release Payment Request " + pr.getPaymentRequestCode() + " sent: INR " + total + " for " + count + " candidate(s).");
        logActivity(fr.getId(), "CONTACT_RELEASE_PAYMENT_REQUESTED", "CASTING_COMPANY", cc.getCompanyName(),
                "Code=" + pr.getPaymentRequestCode() + ", Count=" + count + ", Total=INR " + total);

        return Map.of(
                "paymentRequestId", pr.getId(),
                "paymentRequestCode", pr.getPaymentRequestCode(),
                "candidateCount", count,
                "feePerCandidate", feePerCandidate,
                "serviceFeeAmount", serviceFee,
                "gstRatePercent", gstRate,
                "gstAmount", gstAmount,
                "totalPayableAmount", total,
                "dueDate", pr.getDueDate().toString(),
                "status", pr.getStatus()
        );
    }

    /**
     * Releases contact details ONLY for candidates linked to a verified, confirmed Contact Release Payment
     * who have ALLOWED consent and belong to a Verified Production House.
     */
    @Transactional
    public int releaseContactsForVerifiedPayment(Long paymentRequestId, String actorLabel) {
        PaymentRequest pr = paymentRequestRepo.findById(paymentRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request not found."));
        if (!"CONTACT_RELEASE".equalsIgnoreCase(pr.getRequestType())) return 0;
        if (!pr.isFundsConfirmed()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Payment receipt must be confirmed before releasing actor contact details.");
        }
        FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if (!"APPROVED".equalsIgnoreCase(String.valueOf(fr.getProductionHouse().getVerificationStatus()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Production House must be admin-verified before contact details can be released.");
        }

        List<Long> targetIds = parseLongList(pr.getReleasedProfileIdsJson());
        int released = 0;
        LocalDateTime now = LocalDateTime.now();
        for (ShortlistedProfile sp : shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId())) {
            if (!targetIds.isEmpty() && !targetIds.contains(sp.getId())) continue;
            if (!"SELECTED".equalsIgnoreCase(sp.getPhDecision())) continue;
            if (!"ALLOWED".equalsIgnoreCase(sp.getConsentStatus())) continue;
            if (sp.isContactReleased()) continue;

            sp.setContactReleased(true);
            sp.setContactReleasedAt(now);
            sp.setContactReleasePaymentId(pr.getId());
            shortlistRepo.save(sp);
            released++;

            companyAndActorNotifService.notifyActor(
                    sp.getArtist(),
                    "Contact Released — " + fr.getProjectName(),
                    "Your contact details were released to " + fr.getProductionHouse().getCompanyName() + " for role '" + sp.getCharacter().getName() + "'.",
                    "CONTACT_RELEASED",
                    fr.getId()
            );
            logActivity(fr.getId(), "CONTACT_RELEASED", "SYSTEM", actorLabel,
                    "Released contact for " + sp.getArtist().getFullName() + " (profile #" + sp.getId() + ") via payment " + pr.getPaymentRequestCode());
        }
        if (released > 0) {
            phVerificationService.notifyProductionHouse(fr.getProductionHouse(),
                    "Contacts Released — " + fr.getProjectName(),
                    released + " actor contact(s) are now unlocked in Released Contacts.",
                    "CONTACT_RELEASED", fr.getId());
            postSystemMsg(fr, released + " actor contact(s) released after verified payment " + pr.getPaymentRequestCode() + ".");
        }
        return released;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listReleasedContactsForProductionHouse(UserAccount phUser, Long faceRequestId) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        List<FaceRequest> requests = faceRequestId != null
                ? List.of(faceRequestRepo.findByIdAndProductionHouseId(faceRequestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found.")))
                : faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId());

        List<Map<String, Object>> out = new ArrayList<>();
        for (FaceRequest fr : requests) {
            for (ShortlistedProfile sp : shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId())) {
                if (!sp.isContactReleased() || !"ALLOWED".equalsIgnoreCase(sp.getConsentStatus())) continue;
                ArtistProfile a = sp.getArtist();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("shortlistedProfileId", sp.getId());
                m.put("faceRequestId", fr.getId());
                m.put("projectName", fr.getProjectName());
                m.put("characterName", sp.getCharacter().getName());
                m.put("artistId", a.getId());
                m.put("actorName", a.getFullName());
                m.put("avatarUrl", a.getAvatarUrl());
                m.put("phone", a.getPhone());
                m.put("email", a.getEmail());
                m.put("city", a.getCity());
                m.put("category", a.getCategory());
                m.put("age", a.getAge());
                m.put("gender", a.getGender());
                m.put("languages", a.getLanguages());
                m.put("skills", a.getSkills());
                m.put("bio", a.getBio());
                m.put("expertise", a.getExpertise());
                m.put("agencyName", a.getAgencyName());
                m.put("showreelUrl", a.getPortfolioUrl() != null && !a.getPortfolioUrl().isBlank() ? a.getPortfolioUrl() : a.getVideoUrl());
                m.put("auditionVideoUrl", sp.getAuditionVideoUrl() != null && !sp.getAuditionVideoUrl().isBlank() ? sp.getAuditionVideoUrl() : a.getVideoUrl());
                m.put("contactReleasedAt", sp.getContactReleasedAt() != null ? sp.getContactReleasedAt().toString() : null);
                m.put("contactReleasePaymentId", sp.getContactReleasePaymentId());
                out.add(m);
            }
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listSelectedByProductionForCastingCompany(CastingCompany cc, Long faceRequestId) {
        List<FaceRequest> requests = faceRequestId != null
                ? List.of(faceRequestRepo.findByIdAndCastingCompanyId(faceRequestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found.")))
                : faceRequestRepo.findByCastingCompanyIdOrderByCreatedAtDescIdDesc(cc.getId());

        List<Map<String, Object>> out = new ArrayList<>();
        for (FaceRequest fr : requests) {
            for (ShortlistedProfile sp : shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId())) {
                if (!"SELECTED".equalsIgnoreCase(sp.getPhDecision())) continue;
                String releaseStage;
                if (sp.isContactReleased()) releaseStage = "RELEASED";
                else if ("DECLINED".equalsIgnoreCase(sp.getConsentStatus())) releaseStage = "CONSENT_DECLINED";
                else if ("ALLOWED".equalsIgnoreCase(sp.getConsentStatus())) releaseStage = "PAYMENT_PENDING";
                else releaseStage = "AWAITING_CONSENT";

                Map<String, Object> m = new LinkedHashMap<>();
                m.put("shortlistedProfileId", sp.getId());
                m.put("faceRequestId", fr.getId());
                m.put("projectName", fr.getProjectName());
                m.put("productionHouseName", fr.getProductionHouse().getCompanyName());
                m.put("characterName", sp.getCharacter().getName());
                m.put("artistId", sp.getArtist().getId());
                m.put("actorName", sp.getArtist().getFullName());
                m.put("consentStatus", sp.getConsentStatus());
                m.put("contactReleased", sp.isContactReleased());
                m.put("releaseStage", releaseStage);
                m.put("contactReleasedAt", sp.getContactReleasedAt() != null ? sp.getContactReleasedAt().toString() : null);
                out.add(m);
            }
        }
        return out;
    }

    // ==================== 3. OFFER LETTERS (VERSIONED + AUTO-EXPIRY) ====================

    @Transactional
    public Map<String, Object> saveOfferLetter(UserAccount phUser, Map<String, Object> payload, boolean sendNow) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        Long spId = asLong(payload.get("shortlistedProfileId"));
        if (spId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "shortlistedProfileId is required.");

        ShortlistedProfile sp = shortlistRepo.findById(spId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found."));
        FaceRequest fr = sp.getFaceRequest();
        if (!fr.getProductionHouse().getId().equals(ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this candidate.");
        }
        if (!sp.isContactReleased() || !"ALLOWED".equalsIgnoreCase(sp.getConsentStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Offer Letters are blocked until the actor has consented and Contact Release Fee payment is confirmed.");
        }

        List<OfferLetter> previous = offerLetterRepo.findByShortlistedProfileIdOrderByVersionDescIdDesc(sp.getId());
        for (OfferLetter prev : previous) {
            if ("ACCEPTED".equalsIgnoreCase(prev.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An offer for this candidate is already ACCEPTED and locked.");
            }
        }

        int version = previous.isEmpty() ? 1 : previous.get(0).getVersion() + 1;
        Long parentId = previous.isEmpty() ? null : previous.get(0).getId();
        if (!previous.isEmpty() && "CHANGE_REQUESTED".equalsIgnoreCase(previous.get(0).getStatus())) {
            OfferLetter prev = previous.get(0);
            prev.setStatus("SUPERSEDED");
            prev.setUpdatedAt(LocalDateTime.now());
            offerLetterRepo.save(prev);
        }

        TaxSetting settings = getTaxSettings();
        BigDecimal feeAmount = asBigDecimal(payload.get("feeAmount"), BigDecimal.ZERO);
        int unitCount = Math.max(1, asInt(payload.get("unitCount"), 1));
        String offerType = normalize(asStr(payload.get("offerType"), "PER_PROJECT"));
        BigDecimal totalFee = "PER_PROJECT".equals(offerType)
                ? feeAmount.setScale(2, RoundingMode.HALF_UP)
                : feeAmount.multiply(BigDecimal.valueOf(unitCount)).setScale(2, RoundingMode.HALF_UP);

        BigDecimal advanceAmount = asBigDecimal(payload.get("advanceAmount"), BigDecimal.ZERO);
        BigDecimal advancePercent = asBigDecimal(payload.get("advancePercent"), BigDecimal.ZERO);
        if (advanceAmount.compareTo(BigDecimal.ZERO) == 0 && advancePercent.compareTo(BigDecimal.ZERO) > 0) {
            advanceAmount = totalFee.multiply(advancePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        } else if (advancePercent.compareTo(BigDecimal.ZERO) == 0 && totalFee.compareTo(BigDecimal.ZERO) > 0) {
            advancePercent = advanceAmount.multiply(HUNDRED).divide(totalFee, 2, RoundingMode.HALF_UP);
        }

        OfferLetter o = new OfferLetter();
        o.setOfferNumber("OFR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        o.setVersion(version);
        o.setParentOfferId(parentId);
        o.setFaceRequestId(fr.getId());
        o.setProjectId(sp.getProjectId());
        o.setShortlistedProfileId(sp.getId());
        o.setProductionHouseId(ph.getId());
        o.setCastingCompanyId(fr.getCastingCompany().getId());
        o.setArtistId(sp.getArtist().getId());
        o.setCharacterId(sp.getCharacter().getId());
        o.setProjectName(fr.getProjectName());
        o.setRoleName(sp.getCharacter().getName());
        o.setActorName(sp.getArtist().getFullName());
        o.setOfferType(offerType);
        o.setFeeAmount(feeAmount);
        o.setUnitCount(unitCount);
        o.setTotalFeeAmount(totalFee);
        o.setCurrency(asStr(payload.get("currency"), "INR"));
        o.setAdvanceAmount(advanceAmount);
        o.setAdvancePercent(advancePercent);
        o.setBalanceDueDate(asDate(payload.get("balanceDueDate")));
        boolean tdsApp = payload.get("tdsApplicable") == null ? settings.isTdsEnabled() : Boolean.parseBoolean(String.valueOf(payload.get("tdsApplicable")));
        o.setTdsApplicable(tdsApp);
        o.setTdsRatePercent(tdsApp ? settings.getTdsRatePercent() : BigDecimal.ZERO);
        o.setShootStartDate(asDate(payload.get("shootStartDate")));
        o.setShootEndDate(asDate(payload.get("shootEndDate")));
        o.setShootLocation(trim(asStr(payload.get("shootLocation"), fr.getShootLocation()), 220));
        o.setCallTime(trim(asStr(payload.get("callTime"), "07:00 AM"), 60));
        o.setWorkingHours(trim(asStr(payload.get("workingHours"), "12 hours shift"), 80));
        o.setOvertimeTravelStayFoodTerms(trim(asStr(payload.get("overtimeTravelStayFoodTerms"), ""), 1000));
        o.setCancellationKillFeeTerms(trim(asStr(payload.get("cancellationKillFeeTerms"), ""), 1500));
        o.setUsageRightsTerms(trim(asStr(payload.get("usageRightsTerms"), ""), 1500));
        o.setCreditTerms(trim(asStr(payload.get("creditTerms"), ""), 1000));
        o.setConfidentialityTerms(trim(asStr(payload.get("confidentialityTerms"), ""), 1500));
        o.setNotes(trim(asStr(payload.get("notes"), ""), 2000));
        o.setValidUntil(asDate(payload.get("validUntil")) != null
                ? asDate(payload.get("validUntil"))
                : LocalDate.now().plusDays(Math.max(1, settings.getDefaultOfferExpiryDays())));
        o.setStatus(sendNow ? "SENT" : "DRAFT");
        if (sendNow) {
            o.setSentAt(LocalDateTime.now());
            sp.setBookingStatus("OFFER_SENT");
            sp.setBookingOfferedAt(LocalDateTime.now());
            shortlistRepo.save(sp);
        }
        o = offerLetterRepo.save(o);

        if (sendNow) {
            companyAndActorNotifService.notifyActor(
                    sp.getArtist(),
                    "Offer Letter Sent — " + fr.getProjectName(),
                    ph.getCompanyName() + " sent Offer " + o.getOfferNumber() + " (v" + o.getVersion() + ") valid until " + o.getValidUntil() + ".",
                    "OFFER_SENT",
                    fr.getId()
            );
            logActivity(fr.getId(), "OFFER_SENT", "PRODUCTION_HOUSE", ph.getCompanyName(),
                    "Offer " + o.getOfferNumber() + " v" + o.getVersion() + " sent to " + sp.getArtist().getFullName());
        }
        return toOfferMap(o, true);
    }

    @Transactional
    public Map<String, Object> respondToOffer(UserAccount actorUser, Long offerId, String decisionRaw, String comment) {
        List<Long> artistIds = findArtistIds(actorUser);
        OfferLetter o = offerLetterRepo.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer Letter not found."));
        if (!artistIds.contains(o.getArtistId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to respond to this offer.");
        }
        if (!"SENT".equalsIgnoreCase(o.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer cannot be responded in status: " + o.getStatus());
        }
        if (o.getValidUntil() != null && o.getValidUntil().isBefore(LocalDate.now())) {
            o.setStatus("EXPIRED");
            o.setExpiredAt(LocalDateTime.now());
            offerLetterRepo.save(o);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This offer has expired.");
        }

        String d = normalize(decisionRaw);
        String nextStatus;
        if (d.startsWith("ACCEPT")) nextStatus = "ACCEPTED";
        else if (d.startsWith("DECLIN")) nextStatus = "DECLINED";
        else if (d.contains("CHANGE")) nextStatus = "CHANGE_REQUESTED";
        else throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision must be ACCEPT, DECLINE, or REQUEST_CHANGES.");

        o.setStatus(nextStatus);
        o.setActorComment(trim(comment, 1500));
        o.setRespondedAt(LocalDateTime.now());
        o.setUpdatedAt(LocalDateTime.now());

        ShortlistedProfile sp = shortlistRepo.findById(o.getShortlistedProfileId()).orElse(null);
        FaceRequest fr = faceRequestRepo.findById(o.getFaceRequestId()).orElse(null);
        if ("ACCEPTED".equals(nextStatus)) {
            o.setLockedAt(LocalDateTime.now());
            if (sp != null) {
                sp.setBookingStatus("OFFER_ACCEPTED");
                sp.setActorRespondedAt(LocalDateTime.now());
                shortlistRepo.save(sp);
            }
            // Auto-generate read-only Agreement linked to FaceRequest
            Agreement agr = createAgreementFromAcceptedOffer(o, fr);
            o.setGeneratedAgreementId(agr.getId());
        } else if ("DECLINED".equals(nextStatus) && sp != null) {
            sp.setBookingStatus("OFFER_DECLINED");
            sp.setActorRespondedAt(LocalDateTime.now());
            shortlistRepo.save(sp);
        }
        o = offerLetterRepo.save(o);

        if (fr != null) {
            phVerificationService.notifyProductionHouse(fr.getProductionHouse(),
                    "Offer " + nextStatus + " — " + o.getActorName(),
                    o.getOfferNumber() + " (v" + o.getVersion() + ") marked " + nextStatus + ".",
                    "OFFER_" + nextStatus, fr.getId());
            logActivity(fr.getId(), "OFFER_" + nextStatus, "ACTOR", o.getActorName(),
                    "Offer " + o.getOfferNumber() + " v" + o.getVersion() + " -> " + nextStatus);
        }
        return toOfferMap(o, true);
    }

    @Transactional(readOnly = true)
    public byte[] buildOfferPdf(Long offerId) {
        OfferLetter o = offerLetterRepo.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer Letter not found."));
        FaceRequest fr = faceRequestRepo.findById(o.getFaceRequestId()).orElse(null);
        return pdfService.buildOfferLetterPdf(o, fr);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOffersForProductionHouse(UserAccount phUser, Long faceRequestId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        List<OfferLetter> list = faceRequestId != null
                ? offerLetterRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(faceRequestId).stream()
                .filter(o -> o.getProductionHouseId().equals(ph.getId())).toList()
                : offerLetterRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId());
        return list.stream().map(o -> toOfferMap(o, true)).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOffersForActor(UserAccount actorUser) {
        List<Long> artistIds = findArtistIds(actorUser);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Long aid : artistIds) {
            for (OfferLetter o : offerLetterRepo.findByArtistIdOrderByCreatedAtDescIdDesc(aid)) {
                if ("DRAFT".equalsIgnoreCase(o.getStatus())) continue;
                out.add(toOfferMap(o, true));
            }
        }
        return out;
    }

    // ==================== 4. DIRECT PC -> ACTOR ADVANCE & BALANCE ====================

    @Transactional
    public Map<String, Object> recordDirectActorPayment(UserAccount phUser, Map<String, Object> payload) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        Long offerId = asLong(payload.get("offerLetterId"));
        if (offerId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "offerLetterId is required.");

        OfferLetter o = offerLetterRepo.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer Letter not found."));
        if (!o.getProductionHouseId().equals(ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this offer.");
        }
        if (!"ACCEPTED".equalsIgnoreCase(o.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Advance/balance payment is blocked until the Offer Letter is ACCEPTED by the actor.");
        }

        // Enforce agreement signed before advance (auto-accept if PC explicitly triggers Pay Advance on BOTH_ACCEPTED offer)
        if (o.getGeneratedAgreementId() != null) {
            Agreement agr = agreementRepo.findById(o.getGeneratedAgreementId()).orElse(null);
            if (agr != null && !(agr.isPhAccepted() && agr.isCcAccepted())) {
                if (Boolean.parseBoolean(String.valueOf(payload.getOrDefault("autoAcceptAgreement", "false")))) {
                    agr.setPhAccepted(true);
                    agr.setPhAcceptedByName(ph.getCompanyName());
                    agr.setPhAcceptedAt(LocalDateTime.now());
                    agr.setCcAccepted(true);
                    agr.setCcAcceptedByName(o.getActorName());
                    agr.setCcAcceptedAt(LocalDateTime.now());
                    agr.setStatus("BOTH_ACCEPTED");
                    agreementRepo.save(agr);
                } else {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Payment is blocked until the Agreement is accepted by both Production House and Actor.");
                }
            }
        }

        String stage = normalize(asStr(payload.get("paymentStage"), "ADVANCE"));
        if (!Set.of("ADVANCE", "BALANCE", "EXTRA").contains(stage)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "paymentStage must be ADVANCE, BALANCE, or EXTRA.");
        }

        boolean isExtra = "EXTRA".equals(stage);
        BigDecimal defaultGross = isExtra
                ? BigDecimal.ZERO
                : ("ADVANCE".equals(stage)
                        ? o.getAdvanceAmount()
                        : o.getTotalFeeAmount().subtract(o.getAdvanceAmount()).max(BigDecimal.ZERO));
        BigDecimal gross = asBigDecimal(payload.get("grossAmount"), defaultGross).setScale(2, RoundingMode.HALF_UP);
        if (gross.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be greater than zero.");
        }
        TaxSetting settings = getTaxSettings();
        boolean tdsApp = !isExtra && o.isTdsApplicable() && settings.isTdsEnabled();
        BigDecimal tdsRate = tdsApp ? settings.getTdsRatePercent() : BigDecimal.ZERO;
        BigDecimal tdsAmt = tdsApp ? gross.multiply(tdsRate).divide(HUNDRED, 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal netPaid = gross.subtract(tdsAmt).max(BigDecimal.ZERO);

        ActorPayment ap = new ActorPayment();
        ap.setPaymentCode("DPA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        ap.setFaceRequestId(o.getFaceRequestId());
        ap.setPaymentRequestId(null);
        ap.setShortlistedProfileId(o.getShortlistedProfileId());
        ap.setArtistId(o.getArtistId());
        ap.setCharacterId(o.getCharacterId() != null ? o.getCharacterId() : 0L);
        ap.setProductionHouseId(ph.getId());
        ap.setCastingCompanyId(o.getCastingCompanyId());
        ap.setActorName(o.getActorName());
        ap.setCharacterName(o.getRoleName());
        ap.setPayerRole("PRODUCTION_HOUSE");
        ap.setOfferLetterId(o.getId());
        ap.setPaymentStage(stage);
        ap.setBalanceDueDate("BALANCE".equals(stage) ? o.getBalanceDueDate() : null);
        ap.setGrossAmount(gross);
        ap.setTdsApplicable(tdsApp);
        ap.setTdsRatePercent(tdsRate);
        ap.setTdsAmount(tdsAmt);
        ap.setNetPayableAmount(netPaid);
        ap.setPaidAmount(netPaid);
        ap.setPaymentMethod(asStr(payload.get("paymentMethod"), "NEFT"));
        ap.setPaymentDate(asDate(payload.get("paymentDate")) != null ? asDate(payload.get("paymentDate")) : LocalDate.now());
        ap.setReferenceId(trim(asStr(payload.get("referenceId"), ""), 120));
        ap.setNotes(trim(asStr(payload.get("notes"), ""), 1000));
        ap.setStatus("PAID");
        ap.setPaidAt(LocalDateTime.now());
        ap.setPaidByName(ph.getCompanyName());
        ap.setActorConfirmationStatus("PENDING");
        ap = actorPaymentRepo.save(ap);

        ShortlistedProfile sp = shortlistRepo.findById(o.getShortlistedProfileId()).orElse(null);
        if (sp != null && !isExtra) {
            sp.setBookingStatus("ADVANCE".equals(stage) ? "ADVANCE_PAID" : "CONFIRMED");
            shortlistRepo.save(sp);
        }

        ArtistProfile artist = artistRepo.findById(o.getArtistId()).orElse(null);
        if (artist != null) {
            companyAndActorNotifService.notifyActor(
                    artist,
                    stage + " Paid — " + o.getProjectName(),
                    ph.getCompanyName() + " recorded " + stage + " payment " + ap.getPaymentCode() + " (Net INR " + netPaid + ", TDS INR " + tdsAmt + "). Please confirm receipt.",
                    stage + "_PAID",
                    o.getFaceRequestId()
            );
        }
        logActivity(o.getFaceRequestId(), "DIRECT_ACTOR_" + stage + "_PAID", "PRODUCTION_HOUSE", ph.getCompanyName(),
                ap.getPaymentCode() + " Gross=INR " + gross + " TDS=INR " + tdsAmt + " Net=INR " + netPaid);

        return toActorPaymentMap(ap);
    }

    // ==================== DIRECT PC <-> ACTOR CHAT & PAYMENTS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listDirectActorPaymentsForPh(UserAccount phUser, Long faceRequestId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        return actorPaymentRepo.findAllByOrderByIdDesc().stream()
                .filter(p -> Objects.equals(p.getProductionHouseId(), ph.getId()))
                .filter(p -> "PRODUCTION_HOUSE".equalsIgnoreCase(p.getPayerRole()))
                .filter(p -> faceRequestId == null || Objects.equals(p.getFaceRequestId(), faceRequestId))
                .map(this::toActorPaymentMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listDirectActorPaymentsForActor(UserAccount actorUser) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) return List.of();
        return actorPaymentRepo.findByArtistIdInOrderByIdDesc(artistIds).stream()
                .filter(p -> "PRODUCTION_HOUSE".equalsIgnoreCase(p.getPayerRole()))
                .map(this::toActorPaymentMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> confirmDirectActorPayment(UserAccount actorUser, Long paymentId, boolean received, String note) {
        List<Long> artistIds = findArtistIds(actorUser);
        ActorPayment ap = actorPaymentRepo.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        if (!artistIds.contains(ap.getArtistId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        ap.setActorConfirmationStatus(received ? "RECEIVED" : "NOT_RECEIVED");
        ap.setStatus(received ? "RECEIVED_BY_ACTOR" : "NOT_RECEIVED_DISPUTED");
        ap.setActorConfirmedAt(LocalDateTime.now());
        ap.setActorFeedbackNote(trim(note, 1000));
        ap.setUpdatedAt(LocalDateTime.now());
        ap = actorPaymentRepo.save(ap);
        FaceRequest fr = faceRequestRepo.findById(ap.getFaceRequestId()).orElse(null);
        if (fr != null) {
            phVerificationService.notifyProductionHouse(fr.getProductionHouse(),
                    (received ? "Payment Received" : "Payment Disputed") + " — " + ap.getActorName(),
                    ap.getPaymentCode() + " (" + ap.getPaymentStage() + "): " + (received ? "Confirmed received by actor." : "Actor reported NOT RECEIVED: " + trim(note, 300)),
                    received ? "PAYMENT_RECEIVED_BY_ACTOR" : "PAYMENT_NOT_RECEIVED", fr.getId());
        }
        return toActorPaymentMap(ap);
    }

    @Transactional
    public List<Map<String, Object>> listPcActorMessagesForPh(UserAccount phUser, Long shortlistedProfileId) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        ShortlistedProfile sp = requireReleasedProfileForPh(ph, shortlistedProfileId);
        MessageThread thread = ensurePcActorThread(sp);
        List<Message> msgs = messageRepo.findByThreadIdOrderBySentAtAscIdAsc(thread.getId());
        return msgs.stream().map(this::toDirectMsgMap).toList();
    }

    @Transactional
    public Map<String, Object> sendPcActorMessageFromPh(UserAccount phUser, Long shortlistedProfileId, String bodyText) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        ShortlistedProfile sp = requireReleasedProfileForPh(ph, shortlistedProfileId);
        if (bodyText == null || bodyText.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is required.");
        MessageThread thread = ensurePcActorThread(sp);
        LocalDateTime now = LocalDateTime.now();
        Message m = new Message();
        m.setFaceRequest(sp.getFaceRequest());
        m.setThreadId(thread.getId());
        m.setArtistId(sp.getArtist().getId());
        m.setSenderRole("PRODUCTION_HOUSE");
        m.setRecipientRole("ACTOR");
        m.setSenderName(ph.getCompanyName());
        m.setBody(trim(bodyText, 2000));
        m.setSentAt(now);
        m = messageRepo.save(m);
        thread.setLastMessageAt(now);
        thread.setLastMessagePreview(trim(bodyText, 160));
        thread.setActorUnreadCount(thread.getActorUnreadCount() + 1);
        threadRepo.save(thread);
        companyAndActorNotifService.notifyActor(sp.getArtist(),
                "Message from " + ph.getCompanyName(),
                trim(bodyText, 140), "PC_ACTOR_MESSAGE", sp.getFaceRequest().getId());
        return toDirectMsgMap(m);
    }

    @Transactional
    public List<Map<String, Object>> listPcActorMessagesForActor(UserAccount actorUser, Long shortlistedProfileId) {
        ShortlistedProfile sp = requireReleasedProfileForActor(actorUser, shortlistedProfileId);
        MessageThread thread = ensurePcActorThread(sp);
        return messageRepo.findByThreadIdOrderBySentAtAscIdAsc(thread.getId()).stream().map(this::toDirectMsgMap).toList();
    }

    @Transactional
    public Map<String, Object> sendPcActorMessageFromActor(UserAccount actorUser, Long shortlistedProfileId, String bodyText) {
        ShortlistedProfile sp = requireReleasedProfileForActor(actorUser, shortlistedProfileId);
        if (bodyText == null || bodyText.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is required.");
        MessageThread thread = ensurePcActorThread(sp);
        LocalDateTime now = LocalDateTime.now();
        Message m = new Message();
        m.setFaceRequest(sp.getFaceRequest());
        m.setThreadId(thread.getId());
        m.setArtistId(sp.getArtist().getId());
        m.setSenderRole("ACTOR");
        m.setRecipientRole("PRODUCTION_HOUSE");
        m.setSenderName(sp.getArtist().getFullName());
        m.setBody(trim(bodyText, 2000));
        m.setSentAt(now);
        m = messageRepo.save(m);
        thread.setLastMessageAt(now);
        thread.setLastMessagePreview(trim(bodyText, 160));
        thread.setPcUnreadCount(thread.getPcUnreadCount() + 1);
        threadRepo.save(thread);
        phVerificationService.notifyProductionHouse(sp.getFaceRequest().getProductionHouse(),
                "Message from " + sp.getArtist().getFullName(),
                trim(bodyText, 140), "PC_ACTOR_MESSAGE", sp.getFaceRequest().getId());
        return toDirectMsgMap(m);
    }

    private ShortlistedProfile requireReleasedProfileForPh(ProductionHouse ph, Long spId) {
        ShortlistedProfile sp = shortlistRepo.findById(spId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found."));
        if (!Objects.equals(sp.getFaceRequest().getProductionHouse().getId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        if (!sp.isContactReleased()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Direct chat unlocks only after actor consent and contact release.");
        }
        return sp;
    }

    private ShortlistedProfile requireReleasedProfileForActor(UserAccount actorUser, Long spId) {
        List<Long> artistIds = findArtistIds(actorUser);
        ShortlistedProfile sp = shortlistRepo.findById(spId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found."));
        if (!artistIds.contains(sp.getArtist().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        if (!sp.isContactReleased()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Direct chat with Production House unlocks only after you allow contact release.");
        }
        return sp;
    }

    private MessageThread ensurePcActorThread(ShortlistedProfile sp) {
        return threadRepo.findFirstByFaceRequestIdAndThreadTypeAndArtistId(sp.getFaceRequest().getId(), "PC_ACTOR", sp.getArtist().getId())
                .orElseGet(() -> {
                    MessageThread t = new MessageThread();
                    t.setFaceRequest(sp.getFaceRequest());
                    t.setProjectId(sp.getProjectId());
                    t.setThreadType("PC_ACTOR");
                    t.setArtistId(sp.getArtist().getId());
                    t.setSubject(sp.getFaceRequest().getProjectName() + " — " + sp.getArtist().getFullName() + " (Direct)");
                    t.setReadOnly(false);
                    t.setLastMessageAt(LocalDateTime.now());
                    return threadRepo.save(t);
                });
    }

    private Map<String, Object> toDirectMsgMap(Message m) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", m.getId());
        out.put("senderRole", m.getSenderRole());
        out.put("senderName", m.getSenderName());
        out.put("body", m.getBody());
        out.put("sentAt", m.getSentAt() != null ? m.getSentAt().toString() : null);
        return out;
    }

    // ==================== REVERT CONFIRMED -> SHORTLISTED ====================

    @Transactional
    public Map<String, Object> revertConfirmationToShortlist(UserAccount phUser, Long shortlistedProfileId) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        ShortlistedProfile sp = shortlistRepo.findById(shortlistedProfileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found."));
        FaceRequest fr = sp.getFaceRequest();
        if (!Objects.equals(fr.getProductionHouse().getId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this candidate.");
        }
        // Server-side guard: cannot move back to shortlist after fee payment, consent approval, contact release, offer, or actor payment.
        if (sp.isContactReleased()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot move back to Shortlist: contact details have already been released to your Production House.");
        }
        if ("ALLOWED".equalsIgnoreCase(sp.getConsentStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot move back to Shortlist: the actor has already allowed sharing their contact details.");
        }
        if (sp.getContactReleasePaymentId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot move back to Shortlist: the Casting Company fee has already been paid for this candidate.");
        }
        PaymentRequest latestPr = paymentRequestRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).orElse(null);
        if (latestPr != null) {
            String prStatus = latestPr.getStatus() == null ? "" : latestPr.getStatus().toUpperCase(Locale.ROOT);
            if (latestPr.isFundsConfirmed() || Set.of("PAID", "FUNDS_CONFIRMED", "OFFLINE_PENDING_APPROVAL", "PARTIALLY_REFUNDED", "REFUNDED").contains(prStatus)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot move back to Shortlist: payment for this Face Request is already completed (" + prStatus + ").");
            }
        }
        if (!offerLetterRepo.findByShortlistedProfileIdOrderByVersionDescIdDesc(sp.getId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot move back to Shortlist: an Offer Letter has already been created for this actor.");
        }
        boolean hasActorPayment = actorPaymentRepo.findByFaceRequestIdOrderByIdAsc(fr.getId()).stream()
                .anyMatch(ap -> Objects.equals(ap.getShortlistedProfileId(), sp.getId()));
        if (hasActorPayment) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot move back to Shortlist: payments have already been recorded for this actor.");
        }
        sp.setPhDecision("PENDING");
        sp.setConfirmationSent(false);
        sp.setBookingStatus("NONE");
        sp.setConsentStatus("NOT_REQUESTED");
        sp.setContactReleased(false);
        sp.setContactReleasedAt(null);
        sp.setDecidedAt(null);
        shortlistRepo.save(sp);

        if (confirmationRepo != null) {
            confirmationRepo.findFirstByFaceRequestIdAndShortlistedProfileId(fr.getId(), sp.getId())
                    .ifPresent(confirmationRepo::delete);
        }
        consentRepo.findByShortlistedProfileId(sp.getId()).ifPresent(consentRepo::delete);

        companyAndActorNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "Candidate Moved Back to Shortlist — " + fr.getProjectName(),
                ph.getCompanyName() + " moved " + sp.getArtist().getFullName() + " (" + sp.getCharacter().getName() + ") back to Shortlisted Profiles."
        );
        postSystemMsg(fr, ph.getCompanyName() + " moved " + sp.getArtist().getFullName() + " back from Confirmed to Shortlisted.");
        logActivity(fr.getId(), "CONFIRMATION_REVERTED", "PRODUCTION_HOUSE", ph.getCompanyName(),
                "Moved " + sp.getArtist().getFullName() + " back to Shortlisted Profiles.");
        return Map.of("shortlistedProfileId", sp.getId(), "phDecision", "PENDING", "message", "Moved back to Shortlisted Profiles.");
    }

    // ==================== 5. SHOOT SCHEDULE & ATTENDANCE ====================

    @Transactional
    public Map<String, Object> scheduleActorShoot(UserAccount phUser, Map<String, Object> payload) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        Long offerId = asLong(payload.get("offerLetterId"));
        if (offerId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "offerLetterId is required.");

        OfferLetter o = offerLetterRepo.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer Letter not found."));
        if (!o.getProductionHouseId().equals(ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }

        boolean advancePaid = actorPaymentRepo.findByFaceRequestIdOrderByIdAsc(o.getFaceRequestId()).stream()
                .anyMatch(p -> Objects.equals(p.getOfferLetterId(), o.getId()) && "ADVANCE".equalsIgnoreCase(p.getPaymentStage()));
        if (!advancePaid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Shoot scheduling is blocked until the Advance payment is recorded for this actor.");
        }

        LocalDate shootDate = asDate(payload.get("shootDate"));
        if (shootDate == null) shootDate = o.getShootStartDate() != null ? o.getShootStartDate() : LocalDate.now().plusDays(3);
        String location = trim(asStr(payload.get("location"), o.getShootLocation()), 220);
        String callTime = trim(asStr(payload.get("callTime"), o.getCallTime()), 60);

        Long schedItemId = null;
        if (o.getProjectId() != null) {
            CastingProject cp = projectRepo.findById(o.getProjectId()).orElse(null);
            if (cp != null) {
                ProductionScheduleItem item = new ProductionScheduleItem();
                item.setProject(cp);
                item.setCompanyId(o.getCastingCompanyId());
                item.setProductionHouseId(ph.getId());
                item.setScheduleDate(shootDate);
                item.setCallTime(callTime);
                item.setLocationName(location != null ? location : "TBD");
                item.setSceneTitle(o.getRoleName() + " — " + o.getActorName());
                item.setCrewNotes(trim(asStr(payload.get("notes"), "Call sheet created from Offer " + o.getOfferNumber()), 500));
                ArtistProfile artist = artistRepo.findById(o.getArtistId()).orElse(null);
                if (artist != null) item.setAssignedArtists(List.of(artist));
                item = scheduleRepo.save(item);
                schedItemId = item.getId();
            }
        }

        ShootAttendance sa = new ShootAttendance();
        sa.setFaceRequestId(o.getFaceRequestId());
        sa.setProjectId(o.getProjectId());
        sa.setShortlistedProfileId(o.getShortlistedProfileId());
        sa.setOfferLetterId(o.getId());
        sa.setScheduleItemId(schedItemId);
        sa.setProductionHouseId(ph.getId());
        sa.setCastingCompanyId(o.getCastingCompanyId());
        sa.setArtistId(o.getArtistId());
        sa.setActorName(o.getActorName());
        sa.setRoleName(o.getRoleName());
        sa.setProjectName(o.getProjectName());
        sa.setShootDate(shootDate);
        sa.setLocation(location);
        sa.setCallTime(callTime);
        sa.setAttendanceStatus("SCHEDULED");
        sa.setBookingStage("SCHEDULED");
        sa.setNotes(trim(asStr(payload.get("notes"), ""), 1000));
        sa = shootAttendanceRepo.save(sa);

        ArtistProfile artist = artistRepo.findById(o.getArtistId()).orElse(null);
        if (artist != null) {
            companyAndActorNotifService.notifyActor(
                    artist,
                    "Schedule Added — " + o.getProjectName(),
                    "Call sheet for " + shootDate + " at " + location + " (Call time: " + callTime + "). Please confirm.",
                    "SCHEDULE_ADDED",
                    o.getFaceRequestId()
            );
        }
        logActivity(o.getFaceRequestId(), "SHOOT_SCHEDULED", "PRODUCTION_HOUSE", ph.getCompanyName(),
                "Scheduled " + o.getActorName() + " on " + shootDate + " at " + location);
        return toShootAttendanceMap(sa);
    }

    @Transactional
    public Map<String, Object> confirmShootSchedule(UserAccount actorUser, Long attendanceId) {
        List<Long> artistIds = findArtistIds(actorUser);
        ShootAttendance sa = shootAttendanceRepo.findById(attendanceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schedule entry not found."));
        if (!artistIds.contains(sa.getArtistId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        sa.setActorConfirmedSchedule(true);
        sa.setActorConfirmedAt(LocalDateTime.now());
        sa.setUpdatedAt(LocalDateTime.now());
        return toShootAttendanceMap(shootAttendanceRepo.save(sa));
    }

    @Transactional
    public Map<String, Object> markShootAttendance(UserAccount phUser, Long attendanceId, String statusRaw, String bookingStageRaw, String notes) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        ShootAttendance sa = shootAttendanceRepo.findById(attendanceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schedule entry not found."));
        if (!sa.getProductionHouseId().equals(ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        String att = normalize(statusRaw);
        if (!Set.of("SCHEDULED", "JOINED", "ABSENT").contains(att)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attendance status must be SCHEDULED, JOINED, or ABSENT.");
        }
        String stage = normalize(bookingStageRaw != null ? bookingStageRaw : ("JOINED".equals(att) ? "SHOOTING" : sa.getBookingStage()));
        if (!Set.of("SCHEDULED", "SHOOTING", "COMPLETED").contains(stage)) {
            stage = "SCHEDULED";
        }
        sa.setAttendanceStatus(att);
        sa.setBookingStage(stage);
        if (notes != null) sa.setNotes(trim(notes, 1000));
        sa.setMarkedAt(LocalDateTime.now());
        sa.setMarkedBy(ph.getCompanyName());
        sa.setUpdatedAt(LocalDateTime.now());
        return toShootAttendanceMap(shootAttendanceRepo.save(sa));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listShootSchedulesForActor(UserAccount actorUser) {
        List<Long> artistIds = findArtistIds(actorUser);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Long aid : artistIds) {
            for (ShootAttendance sa : shootAttendanceRepo.findByArtistIdOrderByShootDateAscIdAsc(aid)) {
                out.add(toShootAttendanceMap(sa));
            }
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listShootSchedulesForProductionHouse(UserAccount phUser, Long faceRequestId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        List<ShootAttendance> rows = faceRequestId != null
                ? shootAttendanceRepo.findByFaceRequestIdOrderByShootDateAscIdAsc(faceRequestId).stream()
                .filter(s -> s.getProductionHouseId().equals(ph.getId())).toList()
                : shootAttendanceRepo.findByProductionHouseIdOrderByShootDateAscIdAsc(ph.getId());
        return rows.stream().map(this::toShootAttendanceMap).toList();
    }

    // ==================== 6. CC VIEW-ONLY FOLLOW-UP (NO PC->ACTOR SALARY/AMOUNTS) ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCcFollowUpStatuses(CastingCompany cc, Long faceRequestId) {
        List<OfferLetter> offers = faceRequestId != null
                ? offerLetterRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(faceRequestId).stream()
                .filter(o -> o.getCastingCompanyId().equals(cc.getId())).toList()
                : offerLetterRepo.findByCastingCompanyIdOrderByCreatedAtDescIdDesc(cc.getId());
        return offers.stream().map(o -> toOfferMap(o, false)).toList();
    }

    // ==================== 7. ADMIN ANOMALY FLAGS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listFlaggedPcAnomalies() {
        List<Map<String, Object>> flags = new ArrayList<>();
        Map<Long, List<ShortlistedProfile>> byPh = new HashMap<>();
        for (ShortlistedProfile sp : shortlistRepo.findAll()) {
            if (!"SELECTED".equalsIgnoreCase(sp.getPhDecision())) continue;
            byPh.computeIfAbsent(sp.getFaceRequest().getProductionHouse().getId(), k -> new ArrayList<>()).add(sp);
        }
        for (var entry : byPh.entrySet()) {
            List<ShortlistedProfile> list = entry.getValue();
            long unpaid = list.stream().filter(s -> !s.isContactReleased()).count();
            long releasedNoOffer = list.stream()
                    .filter(ShortlistedProfile::isContactReleased)
                    .filter(s -> offerLetterRepo.findByShortlistedProfileIdOrderByVersionDescIdDesc(s.getId()).isEmpty())
                    .count();
            if (unpaid >= 3 || releasedNoOffer >= 2) {
                ProductionHouse ph = list.get(0).getFaceRequest().getProductionHouse();
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("productionHouseId", ph.getId());
                f.put("productionHouseName", ph.getCompanyName());
                f.put("selectedCount", list.size());
                f.put("unpaidSelectedCount", unpaid);
                f.put("releasedWithoutOfferCount", releasedNoOffer);
                f.put("reason", unpaid >= 3 ? "Selected 3+ candidates without completing payment" : "Released contacts with no offer letters sent");
                flags.add(f);
            }
        }
        return flags;
    }

    // ==================== 8. SCHEDULED EXPIRY & OVERDUE JOBS ====================

    @Scheduled(fixedDelay = 1_800_000L)
    @Transactional
    public void processOfferExpiriesAndBalanceOverdue() {
        LocalDate today = LocalDate.now();
        for (OfferLetter o : offerLetterRepo.findByStatus("SENT")) {
            if (o.getValidUntil() == null) continue;
            if (o.getValidUntil().isBefore(today)) {
                o.setStatus("EXPIRED");
                o.setExpiredAt(LocalDateTime.now());
                o.setUpdatedAt(LocalDateTime.now());
                offerLetterRepo.save(o);
                FaceRequest fr = faceRequestRepo.findById(o.getFaceRequestId()).orElse(null);
                if (fr != null) {
                    phVerificationService.notifyProductionHouse(fr.getProductionHouse(),
                            "Offer Expired — " + o.getActorName(),
                            "Offer " + o.getOfferNumber() + " expired on " + o.getValidUntil() + ".",
                            "OFFER_EXPIRED", fr.getId());
                }
            } else if (o.getValidUntil().equals(today.plusDays(1)) && o.getExpiryReminderSentAt() == null) {
                o.setExpiryReminderSentAt(LocalDateTime.now());
                offerLetterRepo.save(o);
                ArtistProfile a = artistRepo.findById(o.getArtistId()).orElse(null);
                if (a != null) {
                    companyAndActorNotifService.notifyActor(a,
                            "Offer Expiring Tomorrow — " + o.getProjectName(),
                            "Offer " + o.getOfferNumber() + " expires on " + o.getValidUntil() + ".",
                            "OFFER_EXPIRING", o.getFaceRequestId());
                }
            }
        }
        // Mark overdue balance payments
        for (ActorPayment ap : actorPaymentRepo.findByStatusIn(List.of("PENDING"))) {
            if ("BALANCE".equalsIgnoreCase(ap.getPaymentStage()) && ap.getBalanceDueDate() != null && ap.getBalanceDueDate().isBefore(today)) {
                ap.setStatus("OVERDUE");
                ap.setOverdueMarkedAt(LocalDateTime.now());
                ap.setUpdatedAt(LocalDateTime.now());
                actorPaymentRepo.save(ap);
            }
        }
    }

    // ==================== HELPERS ====================

    private Agreement createAgreementFromAcceptedOffer(OfferLetter o, FaceRequest fr) {
        return agreementRepo.findByFaceRequestId(o.getFaceRequestId()).orElseGet(() -> {
            Agreement a = new Agreement();
            a.setAgreementCode("OAG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
            a.setFaceRequestId(o.getFaceRequestId());
            a.setTemplateName("Direct Actor Engagement Agreement (Offer " + o.getOfferNumber() + " v" + o.getVersion() + ")");
            a.setTemplateVersion(o.getVersion());
            a.setFeeType("FIXED");
            a.setFeeValue(o.getTotalFeeAmount());
            a.setPaymentDueDays(5);
            a.setActorPayoutDays(5);
            a.setGstRatePercent(BigDecimal.ZERO);
            a.setTdsRatePercent(o.getTdsRatePercent() != null ? o.getTdsRatePercent() : BigDecimal.ZERO);
            a.setTermsSnapshotText("Generated directly from accepted Offer Letter " + o.getOfferNumber() + " (v" + o.getVersion() + "). "
                    + "No fee is charged to the actor. " + LEGAL_DISCLAIMER);
            a.setDisclaimer(LEGAL_DISCLAIMER);
            a.setStatus("PENDING_ACCEPTANCE");
            a.setReadOnlyLocked(true);
            return agreementRepo.save(a);
        });
    }

    private void enforceContactReleaseModel(FaceRequest fr) {
        if ("LEGACY_ESCROW".equalsIgnoreCase(fr.getPaymentModel())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This request (#" + fr.getId() + ") is completed under the legacy escrow model and is read-only.");
        }
    }

    private void postSystemMsg(FaceRequest fr, String text) {
        if (messagingService != null) {
            try { messagingService.postSystemMessage(fr, text); } catch (Exception ignored) {}
        }
    }

    private void logActivity(Long faceRequestId, String actionType, String role, String name, String details) {
        ActivityLog logEntry = new ActivityLog();
        logEntry.setFaceRequestId(faceRequestId);
        logEntry.setActionType(actionType);
        logEntry.setActorRole(role);
        logEntry.setActorName(name);
        logEntry.setSummary(trim(details, 500));
        logEntry.setDetailsJson("{}");
        logEntry.setCreatedAt(LocalDateTime.now());
        activityLogRepo.save(logEntry);
    }

    private Map<String, Object> toConsentMap(ActorConsent c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("faceRequestId", c.getFaceRequestId());
        m.put("projectId", c.getProjectId());
        m.put("shortlistedProfileId", c.getShortlistedProfileId());
        m.put("projectName", c.getProjectName());
        m.put("productionHouseId", c.getProductionHouseId());
        m.put("productionHouseName", c.getProductionHouseName());
        m.put("characterName", c.getCharacterName());
        m.put("actorName", c.getActorName());
        m.put("status", c.getStatus());
        m.put("actorNote", c.getActorNote());
        m.put("requestedAt", c.getRequestedAt() != null ? c.getRequestedAt().toString() : null);
        m.put("respondedAt", c.getRespondedAt() != null ? c.getRespondedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toOfferMap(OfferLetter o, boolean includeMoney) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("offerNumber", o.getOfferNumber());
        m.put("version", o.getVersion());
        m.put("faceRequestId", o.getFaceRequestId());
        m.put("projectId", o.getProjectId());
        m.put("shortlistedProfileId", o.getShortlistedProfileId());
        m.put("productionHouseId", o.getProductionHouseId());
        m.put("projectName", o.getProjectName());
        m.put("roleName", o.getRoleName());
        m.put("actorName", o.getActorName());
        m.put("offerType", o.getOfferType());
        m.put("validUntil", o.getValidUntil() != null ? o.getValidUntil().toString() : null);
        m.put("status", o.getStatus());
        m.put("actorComment", o.getActorComment());
        m.put("shootStartDate", o.getShootStartDate() != null ? o.getShootStartDate().toString() : null);
        m.put("shootEndDate", o.getShootEndDate() != null ? o.getShootEndDate().toString() : null);
        m.put("shootLocation", o.getShootLocation());
        m.put("callTime", o.getCallTime());
        m.put("workingHours", o.getWorkingHours());
        m.put("generatedAgreementId", o.getGeneratedAgreementId());
        m.put("sentAt", o.getSentAt() != null ? o.getSentAt().toString() : null);
        m.put("respondedAt", o.getRespondedAt() != null ? o.getRespondedAt().toString() : null);
        if (includeMoney) {
            m.put("currency", o.getCurrency());
            m.put("feeAmount", o.getFeeAmount());
            m.put("unitCount", o.getUnitCount());
            m.put("totalFeeAmount", o.getTotalFeeAmount());
            m.put("advanceAmount", o.getAdvanceAmount());
            m.put("advancePercent", o.getAdvancePercent());
            m.put("balanceDueDate", o.getBalanceDueDate() != null ? o.getBalanceDueDate().toString() : null);
            m.put("tdsApplicable", o.isTdsApplicable());
            m.put("tdsRatePercent", o.getTdsRatePercent());
            m.put("overtimeTravelStayFoodTerms", o.getOvertimeTravelStayFoodTerms());
            m.put("cancellationKillFeeTerms", o.getCancellationKillFeeTerms());
            m.put("usageRightsTerms", o.getUsageRightsTerms());
            m.put("creditTerms", o.getCreditTerms());
            m.put("confidentialityTerms", o.getConfidentialityTerms());
            m.put("notes", o.getNotes());
        }
        return m;
    }

    private Map<String, Object> toActorPaymentMap(ActorPayment ap) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ap.getId());
        m.put("paymentCode", ap.getPaymentCode());
        m.put("faceRequestId", ap.getFaceRequestId());
        m.put("offerLetterId", ap.getOfferLetterId());
        m.put("productionHouseId", ap.getProductionHouseId());
        m.put("payerRole", ap.getPayerRole());
        m.put("paymentStage", ap.getPaymentStage());
        m.put("actorName", ap.getActorName());
        m.put("characterName", ap.getCharacterName());
        m.put("grossAmount", ap.getGrossAmount());
        m.put("tdsApplicable", ap.isTdsApplicable());
        m.put("tdsRatePercent", ap.getTdsRatePercent());
        m.put("tdsAmount", ap.getTdsAmount());
        m.put("netPayableAmount", ap.getNetPayableAmount());
        m.put("paidAmount", ap.getPaidAmount());
        m.put("paymentMethod", ap.getPaymentMethod());
        m.put("paymentDate", ap.getPaymentDate() != null ? ap.getPaymentDate().toString() : null);
        m.put("balanceDueDate", ap.getBalanceDueDate() != null ? ap.getBalanceDueDate().toString() : null);
        m.put("referenceId", ap.getReferenceId());
        m.put("status", ap.getStatus());
        m.put("actorConfirmationStatus", ap.getActorConfirmationStatus());
        return m;
    }

    private Map<String, Object> toShootAttendanceMap(ShootAttendance sa) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", sa.getId());
        m.put("faceRequestId", sa.getFaceRequestId());
        m.put("projectId", sa.getProjectId());
        m.put("shortlistedProfileId", sa.getShortlistedProfileId());
        m.put("offerLetterId", sa.getOfferLetterId());
        m.put("scheduleItemId", sa.getScheduleItemId());
        m.put("productionHouseId", sa.getProductionHouseId());
        m.put("projectName", sa.getProjectName());
        m.put("actorName", sa.getActorName());
        m.put("roleName", sa.getRoleName());
        m.put("shootDate", sa.getShootDate() != null ? sa.getShootDate().toString() : null);
        m.put("location", sa.getLocation());
        m.put("callTime", sa.getCallTime());
        m.put("actorConfirmedSchedule", sa.isActorConfirmedSchedule());
        m.put("attendanceStatus", sa.getAttendanceStatus());
        m.put("bookingStage", sa.getBookingStage());
        m.put("notes", sa.getNotes());
        return m;
    }

    private List<Long> findArtistIds(UserAccount u) {
        if (u == null || u.getEmail() == null) return List.of();
        return artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(u.getEmail().trim()).stream()
                .map(ArtistProfile::getId).toList();
    }

    private boolean isInterState(String phState, String platformState) {
        if (phState == null || phState.isBlank() || platformState == null || platformState.isBlank()) return false;
        return !phState.trim().equalsIgnoreCase(platformState.trim());
    }

    private List<Long> parseLongList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new tools.jackson.core.type.TypeReference<List<Long>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String normalize(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }
    private static String trim(String s, int max) {
        if (s == null) return null;
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max);
    }
    private static String asStr(Object o, String fallback) { return o == null ? fallback : String.valueOf(o).trim(); }
    private static Long asLong(Object o) {
        if (o == null) return null;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
    private static int asInt(Object o, int fallback) {
        if (o == null) return fallback;
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return fallback; }
    }
    private static BigDecimal asBigDecimal(Object o, BigDecimal fallback) {
        if (o == null) return fallback;
        try { return new BigDecimal(String.valueOf(o).trim()); } catch (Exception e) { return fallback; }
    }
    private static LocalDate asDate(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return null;
        try { return LocalDate.parse(s.substring(0, Math.min(10, s.length()))); } catch (Exception e) { return null; }
    }
}
