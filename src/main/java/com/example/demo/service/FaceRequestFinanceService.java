package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.NotificationService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * End-to-end Payment, Agreement, Escrow Ledger, Actor Payout, Refund/Credit Note,
 * Tax/TDS, and Dispute service for the Face Request workflow.
 */
@Service
public class FaceRequestFinanceService implements FaceRequestPaymentGatewayCallback {

    private static final Logger log = LoggerFactory.getLogger(FaceRequestFinanceService.class);
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final String DISCLAIMER_TEXT = "Sample terms. Please have these reviewed by a lawyer before use.";

    private final Environment environment;
    private final RazorpayGatewayClient razorpayGatewayClient;
    private final SensitiveFieldCryptoService cryptoService;
    private final FaceRequestDocumentPdfService pdfService;
    private final ProductionHouseVerificationService phVerificationService;
    private final NotificationService companyAndActorNotifService;

    private final ProductionHouseRepository phRepo;
    private final CastingCompanyRepository companyRepo;
    private final ArtistProfileRepository artistRepo;
    private final UserAccountRepository userRepo;
    private final FaceRequestRepository faceRequestRepo;
    private final CastingCharacterRepository charRepo;
    private final ShortlistedProfileRepository shortlistRepo;
    private final RazorpayPaymentTransactionRepository razorpayTxRepo;
    private final RazorpayWebhookLogRepository webhookLogRepo;
    private final TaxSettingRepository taxSettingRepo;
    private final AgreementTemplateRepository templateRepo;
    private final AgreementRepository agreementRepo;
    private final PaymentRequestRepository paymentRequestRepo;
    private final ActorPayoutProfileRepository actorPayoutProfileRepo;
    private final ActorPaymentRepository actorPaymentRepo;
    private final InvoiceRepository invoiceRepo;
    private final CreditNoteRepository creditNoteRepo;
    private final PaymentAdviceRepository adviceRepo;
    private final LedgerEntryRepository ledgerRepo;
    private final RefundRepository refundRepo;
    private final DisputeRepository disputeRepo;
    private final ActivityLogRepository activityLogRepo;

    @Autowired(required = false)
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Autowired(required = false)
    private PlatformPaymentRecordRepository platformPaymentRepo;

    @Autowired(required = false)
    private EventPaymentRecordRepository eventPaymentRepo;

    @Autowired(required = false)
    private ProductionCoordinationRequestRepository prodCoordRepo;

    @Autowired(required = false)
    private BookingOfferRepository bookingOfferRepo;

    @Autowired(required = false)
    private FaceRequestMessagingService messagingService;

    @Autowired(required = false)
    private FaceRequestCastingProjectSyncService projectSyncService;

    @Autowired(required = false)
    private ContactReleaseService contactReleaseService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    public FaceRequestFinanceService(
            Environment environment,
            RazorpayGatewayClient razorpayGatewayClient,
            SensitiveFieldCryptoService cryptoService,
            FaceRequestDocumentPdfService pdfService,
            ProductionHouseVerificationService phVerificationService,
            NotificationService companyAndActorNotifService,
            ProductionHouseRepository phRepo,
            CastingCompanyRepository companyRepo,
            ArtistProfileRepository artistRepo,
            UserAccountRepository userRepo,
            FaceRequestRepository faceRequestRepo,
            CastingCharacterRepository charRepo,
            ShortlistedProfileRepository shortlistRepo,
            RazorpayPaymentTransactionRepository razorpayTxRepo,
            RazorpayWebhookLogRepository webhookLogRepo,
            TaxSettingRepository taxSettingRepo,
            AgreementTemplateRepository templateRepo,
            AgreementRepository agreementRepo,
            PaymentRequestRepository paymentRequestRepo,
            ActorPayoutProfileRepository actorPayoutProfileRepo,
            ActorPaymentRepository actorPaymentRepo,
            InvoiceRepository invoiceRepo,
            CreditNoteRepository creditNoteRepo,
            PaymentAdviceRepository adviceRepo,
            LedgerEntryRepository ledgerRepo,
            RefundRepository refundRepo,
            DisputeRepository disputeRepo,
            ActivityLogRepository activityLogRepo
    ) {
        this.environment = environment;
        this.razorpayGatewayClient = razorpayGatewayClient;
        this.cryptoService = cryptoService;
        this.pdfService = pdfService;
        this.phVerificationService = phVerificationService;
        this.companyAndActorNotifService = companyAndActorNotifService;
        this.phRepo = phRepo;
        this.companyRepo = companyRepo;
        this.artistRepo = artistRepo;
        this.userRepo = userRepo;
        this.faceRequestRepo = faceRequestRepo;
        this.charRepo = charRepo;
        this.shortlistRepo = shortlistRepo;
        this.razorpayTxRepo = razorpayTxRepo;
        this.webhookLogRepo = webhookLogRepo;
        this.taxSettingRepo = taxSettingRepo;
        this.templateRepo = templateRepo;
        this.agreementRepo = agreementRepo;
        this.paymentRequestRepo = paymentRequestRepo;
        this.actorPayoutProfileRepo = actorPayoutProfileRepo;
        this.actorPaymentRepo = actorPaymentRepo;
        this.invoiceRepo = invoiceRepo;
        this.creditNoteRepo = creditNoteRepo;
        this.adviceRepo = adviceRepo;
        this.ledgerRepo = ledgerRepo;
        this.refundRepo = refundRepo;
        this.disputeRepo = disputeRepo;
        this.activityLogRepo = activityLogRepo;
    }

    @PostConstruct
    public void initDefaults() {
        ensureDefaultTaxSetting();
        ensureDefaultAgreementTemplate();
    }

    @Transactional
    public TaxSetting ensureDefaultTaxSetting() {
        return taxSettingRepo.findBySettingCode("DEFAULT").orElseGet(() -> {
            TaxSetting s = new TaxSetting();
            s.setSettingCode("DEFAULT");
            s.setGstRatePercent(new BigDecimal("18.00"));
            s.setTdsEnabled(true);
            s.setTdsRatePercent(new BigDecimal("10.00"));
            s.setTdsNoPanRatePercent(new BigDecimal("20.00"));
            s.setTdsThresholdInr(new BigDecimal("30000.00"));
            s.setActorPayoutDays(5);
            s.setAutoConfirmReceiptOnCapture(false);
            s.setUpdatedBy("System Bootstrap");
            return taxSettingRepo.save(s);
        });
    }

    @Transactional
    public AgreementTemplate ensureDefaultAgreementTemplate() {
        return templateRepo.findFirstByActiveTrueOrderByVersionDescIdDesc().orElseGet(() -> {
            AgreementTemplate t = new AgreementTemplate();
            t.setTemplateName("Standard Casting & Actor Advance Escrow Agreement");
            t.setVersion(1);
            t.setFeeType("PERCENTAGE");
            t.setFeeValue(new BigDecimal("10.00"));
            t.setPaymentDueDays(7);
            t.setActorPayoutDays(5);
            t.setBeforeBookingAdvanceRefundPercent(new BigDecimal("100.00"));
            t.setBeforeBookingServiceFeeRefundPercent(new BigDecimal("100.00"));
            t.setAfterAcceptActorAdvanceRefundPercent(new BigDecimal("0.00"));
            t.setAfterAcceptBalanceRefundPercent(new BigDecimal("100.00"));
            t.setActorDropoutRule("If an accepted actor drops out, Casting Company must arrange an equivalent replacement or refund 100% of that actor's advance to Production House.");
            t.setLatePayoutEscalationRule("Actor advances must be disbursed within the admin-configured window after receipt confirmation. Delays mark payouts OVERDUE and escalate to Production House and Admin.");
            t.setTaxTermsText("GST applies only on the Casting Service Fee (CGST+SGST for intra-state, IGST for inter-state). Actor advances are pass-through amounts subject to applicable TDS deduction.");
            t.setCancellationTermsText("Before actor booking acceptance: 100% actor advances refunded + service fee per agreement. After actor acceptance: booked advances handled as agreed and remaining balance refunded.");
            t.setCustomTermsText("Actors are never charged any registration, audition, or placement fee.");
            t.setDisclaimer(DISCLAIMER_TEXT);
            t.setActive(true);
            t.setUpdatedBy("System Bootstrap");
            return templateRepo.save(t);
        });
    }

    // ==================== ADMIN TAX SETTINGS & AGREEMENT TEMPLATES ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getTaxSettings() {
        return toTaxSettingMap(ensureDefaultTaxSetting());
    }

    @Transactional
    public Map<String, Object> updateTaxSettings(UserAccount admin, Map<String, Object> body) {
        TaxSetting s = ensureDefaultTaxSetting();
        if (body.get("gstRatePercent") != null) s.setGstRatePercent(reqNonNeg(body.get("gstRatePercent"), "GST rate"));
        if (body.get("tdsEnabled") != null) s.setTdsEnabled(Boolean.parseBoolean(String.valueOf(body.get("tdsEnabled"))));
        if (body.get("tdsRatePercent") != null) s.setTdsRatePercent(reqNonNeg(body.get("tdsRatePercent"), "TDS rate"));
        if (body.get("tdsNoPanRatePercent") != null) s.setTdsNoPanRatePercent(reqNonNeg(body.get("tdsNoPanRatePercent"), "No-PAN TDS rate"));
        if (body.get("tdsThresholdInr") != null) s.setTdsThresholdInr(reqNonNeg(body.get("tdsThresholdInr"), "TDS threshold"));
        if (body.get("actorPayoutDays") != null) {
            int days = Math.max(1, parseInt(body.get("actorPayoutDays"), s.getActorPayoutDays()));
            s.setActorPayoutDays(days);
        }
        if (body.get("autoConfirmReceiptOnCapture") != null) {
            s.setAutoConfirmReceiptOnCapture(Boolean.parseBoolean(String.valueOf(body.get("autoConfirmReceiptOnCapture"))));
        }
        if (body.get("contactReleaseFeeType") != null) {
            String t = String.valueOf(body.get("contactReleaseFeeType")).trim().toUpperCase(Locale.ROOT);
            if ("FIXED".equals(t) || "PERCENTAGE".equals(t)) s.setContactReleaseFeeType(t);
        }
        if (body.get("contactReleaseFeeValue") != null) s.setContactReleaseFeeValue(reqNonNeg(body.get("contactReleaseFeeValue"), "Contact release fee"));
        if (body.get("replacementWindowDays") != null) s.setReplacementWindowDays(Math.max(1, parseInt(body.get("replacementWindowDays"), s.getReplacementWindowDays())));
        if (body.get("refundOrReplacementPolicy") != null) s.setRefundOrReplacementPolicy(String.valueOf(body.get("refundOrReplacementPolicy")).trim().toUpperCase(Locale.ROOT));
        if (body.get("refundOnPcCancelAfterRelease") != null) s.setRefundOnPcCancelAfterRelease(Boolean.parseBoolean(String.valueOf(body.get("refundOnPcCancelAfterRelease"))));
        if (body.get("defaultOfferExpiryDays") != null) s.setDefaultOfferExpiryDays(Math.max(1, parseInt(body.get("defaultOfferExpiryDays"), s.getDefaultOfferExpiryDays())));
        if (body.get("offerExpiryReminderHours") != null) s.setOfferExpiryReminderHours(Math.max(1, parseInt(body.get("offerExpiryReminderHours"), s.getOfferExpiryReminderHours())));
        if (body.get("balanceReminderDays") != null) s.setBalanceReminderDays(Math.max(1, parseInt(body.get("balanceReminderDays"), s.getBalanceReminderDays())));
        if (body.containsKey("platformCompanyName")) s.setPlatformCompanyName(str(body.get("platformCompanyName")));
        if (body.containsKey("platformGstin")) s.setPlatformGstin(upperOrNull(body.get("platformGstin")));
        if (body.containsKey("platformPan")) s.setPlatformPan(upperOrNull(body.get("platformPan")));
        if (body.containsKey("platformState")) s.setPlatformState(trimOrNull(str(body.get("platformState"))));
        s.setTaxNotice("Tax settings must be confirmed with your accountant before going live.");
        s.setUpdatedBy(admin.getFullName());
        s.setUpdatedAt(LocalDateTime.now());
        TaxSetting saved = taxSettingRepo.save(s);
        recordActivity(null, null, null, null, "ADMIN", admin.getId(), admin.getFullName(),
                "TAX_SETTINGS_UPDATED", "Updated GST/TDS, payout deadline (" + saved.getActorPayoutDays()
                        + "d), auto-confirm (" + saved.isAutoConfirmReceiptOnCapture() + ").", null);
        return toTaxSettingMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAgreementTemplates() {
        ensureDefaultAgreementTemplate();
        return templateRepo.findAllByOrderByActiveDescVersionDescIdDesc().stream()
                .map(this::toTemplateMap).toList();
    }

    @Transactional
    public Map<String, Object> saveAgreementTemplate(UserAccount admin, Long idOrNull, Map<String, Object> body) {
        AgreementTemplate t = idOrNull != null
                ? templateRepo.findById(idOrNull).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement template not found."))
                : new AgreementTemplate();
        if (t.getId() != null) {
            t.setVersion(t.getVersion() + 1);
        } else {
            t.setVersion(Math.max(1, parseInt(body.get("version"), 1)));
        }
        t.setTemplateName(reqStr(str(body.get("templateName")), "Template name is required."));
        String feeType = upper(str(body.get("feeType")));
        t.setFeeType("FIXED".equals(feeType) ? "FIXED" : "PERCENTAGE");
        t.setFeeValue(reqNonNeg(body.get("feeValue") != null ? body.get("feeValue") : t.getFeeValue(), "Service fee"));
        t.setPaymentDueDays(Math.max(1, parseInt(body.get("paymentDueDays"), t.getPaymentDueDays())));
        t.setActorPayoutDays(Math.max(1, parseInt(body.get("actorPayoutDays"), ensureDefaultTaxSetting().getActorPayoutDays())));
        if (body.get("beforeBookingAdvanceRefundPercent") != null)
            t.setBeforeBookingAdvanceRefundPercent(clampPct(body.get("beforeBookingAdvanceRefundPercent")));
        if (body.get("beforeBookingServiceFeeRefundPercent") != null)
            t.setBeforeBookingServiceFeeRefundPercent(clampPct(body.get("beforeBookingServiceFeeRefundPercent")));
        if (body.get("afterAcceptActorAdvanceRefundPercent") != null)
            t.setAfterAcceptActorAdvanceRefundPercent(clampPct(body.get("afterAcceptActorAdvanceRefundPercent")));
        if (body.get("afterAcceptBalanceRefundPercent") != null)
            t.setAfterAcceptBalanceRefundPercent(clampPct(body.get("afterAcceptBalanceRefundPercent")));
        if (body.containsKey("actorDropoutRule")) t.setActorDropoutRule(str(body.get("actorDropoutRule")));
        if (body.containsKey("latePayoutEscalationRule")) t.setLatePayoutEscalationRule(str(body.get("latePayoutEscalationRule")));
        if (body.containsKey("taxTermsText")) t.setTaxTermsText(str(body.get("taxTermsText")));
        if (body.containsKey("cancellationTermsText")) t.setCancellationTermsText(str(body.get("cancellationTermsText")));
        if (body.containsKey("customTermsText")) t.setCustomTermsText(str(body.get("customTermsText")));
        t.setDisclaimer(DISCLAIMER_TEXT);
        boolean active = body.get("active") == null || Boolean.parseBoolean(String.valueOf(body.get("active")));
        if (active) {
            for (AgreementTemplate other : templateRepo.findAll()) {
                if (!Objects.equals(other.getId(), t.getId())) {
                    other.setActive(false);
                    templateRepo.save(other);
                }
            }
        }
        t.setActive(active);
        t.setUpdatedBy(admin.getFullName());
        t.setUpdatedAt(LocalDateTime.now());
        AgreementTemplate saved = templateRepo.save(t);
        recordActivity(null, null, null, null, "ADMIN", admin.getId(), admin.getFullName(),
                "AGREEMENT_TEMPLATE_SAVED", "Saved Agreement Template '" + saved.getTemplateName() + "' v" + saved.getVersion(), null);
        return toTemplateMap(saved);
    }

    // ==================== AGREEMENT PER FACE REQUEST ====================

    @Transactional
    public Agreement getOrInitAgreementEntity(FaceRequest fr) {
        return agreementRepo.findByFaceRequestId(fr.getId()).orElseGet(() -> {
            AgreementTemplate tpl = ensureDefaultAgreementTemplate();
            TaxSetting tax = ensureDefaultTaxSetting();
            Agreement agr = new Agreement();
            agr.setAgreementCode("AGR-EW-" + fr.getId() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
            agr.setFaceRequestId(fr.getId());
            agr.setTemplateId(tpl.getId());
            agr.setTemplateName(tpl.getTemplateName());
            agr.setTemplateVersion(tpl.getVersion());
            agr.setFeeType(tpl.getFeeType());
            agr.setFeeValue(tpl.getFeeValue());
            agr.setPaymentDueDays(tpl.getPaymentDueDays());
            agr.setActorPayoutDays(tax.getActorPayoutDays() > 0 ? tax.getActorPayoutDays() : tpl.getActorPayoutDays());
            agr.setBeforeBookingAdvanceRefundPercent(tpl.getBeforeBookingAdvanceRefundPercent());
            agr.setBeforeBookingServiceFeeRefundPercent(tpl.getBeforeBookingServiceFeeRefundPercent());
            agr.setAfterAcceptActorAdvanceRefundPercent(tpl.getAfterAcceptActorAdvanceRefundPercent());
            agr.setAfterAcceptBalanceRefundPercent(tpl.getAfterAcceptBalanceRefundPercent());
            agr.setGstRatePercent(tax.getGstRatePercent());
            agr.setTdsRatePercent(tax.isTdsEnabled() ? tax.getTdsRatePercent() : BigDecimal.ZERO);
            agr.setTermsSnapshotText(buildTermsSnapshotText(tpl, tax, fr));
            agr.setDisclaimer(DISCLAIMER_TEXT);
            agr.setStatus("PENDING");
            Agreement saved = agreementRepo.save(agr);
            notifyProductionHouseAndCasting(fr,
                    "Agreement Pending Acceptance: " + fr.getProjectName(),
                    "Review and accept Agreement " + saved.getAgreementCode() + " before final selection & payment.",
                    "AGREEMENT_PENDING", saved.getId());
            return saved;
        });
    }

    @Transactional
    public Map<String, Object> acceptAgreementAsProductionHouse(UserAccount phUser, Long faceRequestId) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(faceRequestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        Agreement agr = getOrInitAgreementEntity(fr);
        if (agr.isReadOnlyLocked() && agr.isPhAccepted()) {
            return toAgreementMap(agr);
        }
        agr.setPhAccepted(true);
        agr.setPhAcceptedByUserId(phUser.getId());
        agr.setPhAcceptedByName(ph.getCompanyName() + " (" + phUser.getFullName() + ")");
        agr.setPhAcceptedAt(LocalDateTime.now());
        agr.setStatus(agr.isCcAccepted() ? "BOTH_ACCEPTED" : "PH_ACCEPTED");
        agr.setReadOnlyLocked(agr.isPhAccepted() && agr.isCcAccepted());
        agr.setUpdatedAt(LocalDateTime.now());
        Agreement saved = agreementRepo.save(agr);

        recordActivity(fr.getId(), null, null, null, "PRODUCTION_HOUSE", phUser.getId(), ph.getCompanyName(),
                "AGREEMENT_PH_ACCEPTED", ph.getCompanyName() + " accepted Agreement " + saved.getAgreementCode(), null);

        companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                "Agreement " + (saved.isCcAccepted() ? "Fully Executed" : "Pending Your Acceptance") + ": " + fr.getProjectName(),
                ph.getCompanyName() + " accepted Agreement " + saved.getAgreementCode() + ".");
        return toAgreementMap(saved);
    }

    @Transactional
    public Map<String, Object> acceptAgreementAsCastingCompany(CastingCompany cc, Long faceRequestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(faceRequestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        Agreement agr = getOrInitAgreementEntity(fr);
        if (agr.isReadOnlyLocked() && agr.isCcAccepted()) {
            return toAgreementMap(agr);
        }
        agr.setCcAccepted(true);
        agr.setCcAcceptedByCompanyId(cc.getId());
        agr.setCcAcceptedByName(cc.getCompanyName() + " (" + cc.getRepresentativeName() + ")");
        agr.setCcAcceptedAt(LocalDateTime.now());
        agr.setStatus(agr.isPhAccepted() ? "BOTH_ACCEPTED" : "CC_ACCEPTED");
        agr.setReadOnlyLocked(agr.isPhAccepted() && agr.isCcAccepted());
        agr.setUpdatedAt(LocalDateTime.now());
        Agreement saved = agreementRepo.save(agr);

        recordActivity(fr.getId(), null, null, null, "CASTING_COMPANY", cc.getId(), cc.getCompanyName(),
                "AGREEMENT_CC_ACCEPTED", cc.getCompanyName() + " accepted Agreement " + saved.getAgreementCode(), null);

        notifyPhAndEmail(fr.getProductionHouse(),
                "Agreement " + (saved.isPhAccepted() ? "Fully Executed" : "Pending Your Acceptance") + ": " + fr.getProjectName(),
                cc.getCompanyName() + " accepted Agreement " + saved.getAgreementCode() + ".",
                saved.isPhAccepted() ? "AGREEMENT_ACCEPTED" : "AGREEMENT_PENDING", saved.getId());
        return toAgreementMap(saved);
    }

    // ==================== FINAL SELECTED LIST & PAYMENT REQUEST ====================

    @Transactional
    public Map<String, Object> submitFinalSelectedList(UserAccount phUser, Long faceRequestId, Map<String, Object> body) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(faceRequestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if ("CANCELLED".equalsIgnoreCase(fr.getStatus()) || "REJECTED".equalsIgnoreCase(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot submit Final Selected List for a cancelled/rejected request.");
        }

        Agreement agr = agreementRepo.findByFaceRequestId(fr.getId()).orElse(null);
        if (agr == null || !"BOTH_ACCEPTED".equalsIgnoreCase(agr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Agreement must be accepted by both the Production House and Casting Company before submitting the Final Selected List.");
        }

        List<ShortlistedProfile> selected = shortlistRepo
                .findByFaceRequestIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(fr.getId()).stream()
                .filter(sp -> "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .toList();
        if (selected.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one shared actor profile before submitting Final Selected List.");
        }

        Map<Long, BigDecimal> customAdvances = parseAdvanceOverrides(body != null ? body.get("advances") : null);
        BigDecimal totalAdvances = BigDecimal.ZERO;
        for (ShortlistedProfile sp : selected) {
            BigDecimal adv = customAdvances.get(sp.getId());
            if (adv == null) adv = sp.getAgreedAdvanceAmount();
            if (adv == null && sp.getCharacter() != null) adv = sp.getCharacter().getBudgetPerActor();
            if (adv == null || adv.compareTo(BigDecimal.ZERO) <= 0) {
                // Under Contact Release / Finding Fee model, actor advances are paid directly by Production House
                if ("CONTACT_RELEASE".equalsIgnoreCase(fr.getPaymentModel())) {
                    adv = BigDecimal.ZERO;
                } else {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Valid advance amount (> 0) required for selected actor: " + sp.getArtist().getFullName());
                }
            }
            sp.setAgreedAdvanceAmount(adv.setScale(2, RoundingMode.HALF_UP));
            shortlistRepo.save(sp);
            totalAdvances = totalAdvances.add(sp.getAgreedAdvanceAmount());
        }

        fr.setSelectedListSubmitted(true);
        fr.setSelectedListSubmittedAt(LocalDateTime.now());
        fr.setUpdatedAt(LocalDateTime.now());
        faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        recordActivity(fr.getId(), null, null, null, "PRODUCTION_HOUSE", phUser.getId(), ph.getCompanyName(),
                "FINAL_SELECTED_LIST_SUBMITTED",
                "Submitted Final Selected List (" + selected.size() + " actors, Total Advances INR " + fmt(totalAdvances) + ")", null);

        companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                "Final Cast Selected: " + fr.getProjectName(),
                ph.getCompanyName() + " submitted the Final Selected List (" + selected.size() + " actors, INR " + fmt(totalAdvances) + "). You can now send a Payment Request.");

        return getFaceRequestFinanceSummaryInternal(fr, false);
    }

    @Transactional
    public Map<String, Object> sendPaymentRequest(CastingCompany cc, Long faceRequestId, Map<String, Object> body) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(faceRequestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if ("CANCELLED".equalsIgnoreCase(fr.getStatus()) || "REJECTED".equalsIgnoreCase(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot raise Payment Request for cancelled/rejected Face Request.");
        }
        Agreement agr = agreementRepo.findByFaceRequestId(fr.getId()).orElse(null);
        if (agr == null || !"BOTH_ACCEPTED".equalsIgnoreCase(agr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Blocked: Agreement must be accepted by BOTH Production House and Casting Company before raising a Payment Request.");
        }
        Optional<PaymentRequest> existingOpt = paymentRequestRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId());
        if (existingOpt.isPresent()) {
            String exSt = upper(existingOpt.get().getStatus());
            if (!Set.of("CANCELLED", "REFUNDED").contains(exSt)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "An active Payment Request (" + existingOpt.get().getPaymentRequestCode() + ", status " + exSt + ") already exists for this Face Request.");
            }
        }

        List<ShortlistedProfile> selected = shortlistRepo
                .findByFaceRequestIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(fr.getId()).stream()
                .filter(sp -> "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .toList();
        if (selected.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No confirmed/selected actors available yet. Production House must confirm at least one actor first.");
        }
        if (!fr.isSelectedListSubmitted()) {
            fr.setSelectedListSubmitted(true);
            fr.setSelectedListSubmittedAt(LocalDateTime.now());
            faceRequestRepo.save(fr);
        }

        TaxSetting tax = ensureDefaultTaxSetting();
        BigDecimal totalAdvances = BigDecimal.ZERO;
        BigDecimal estimatedTds = BigDecimal.ZERO;
        List<Map<String, Object>> breakdown = new ArrayList<>();
        for (ShortlistedProfile sp : selected) {
            BigDecimal adv = sp.getAgreedAdvanceAmount() != null ? sp.getAgreedAdvanceAmount()
                    : (sp.getCharacter() != null ? sp.getCharacter().getBudgetPerActor() : null);
            if (adv == null || adv.compareTo(BigDecimal.ZERO) <= 0) {
                if ("CONTACT_RELEASE".equalsIgnoreCase(fr.getPaymentModel())) {
                    adv = BigDecimal.ZERO;
                } else {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Actor advance missing for " + sp.getArtist().getFullName());
                }
            }
            adv = adv.setScale(2, RoundingMode.HALF_UP);
            totalAdvances = totalAdvances.add(adv);
            TdsComputation tds = computeTds(tax, sp.getArtist().getId(), adv);
            estimatedTds = estimatedTds.add(tds.tdsAmount());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("shortlistedProfileId", sp.getId());
            row.put("artistId", sp.getArtist().getId());
            row.put("actorName", sp.getArtist().getFullName());
            row.put("characterName", sp.getCharacter().getName());
            row.put("advanceAmount", adv);
            row.put("estimatedTds", tds.tdsAmount());
            breakdown.add(row);
        }

        boolean isLegacyEscrow = "LEGACY_ESCROW".equalsIgnoreCase(fr.getPaymentModel());
        BigDecimal totalAdvancesRef = totalAdvances;
        BigDecimal totalAdvancesPayableToCc = isLegacyEscrow
                ? totalAdvancesRef.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal serviceFee = "FIXED".equalsIgnoreCase(agr.getFeeType())
                ? agr.getFeeValue().setScale(2, RoundingMode.HALF_UP)
                : totalAdvancesRef.multiply(agr.getFeeValue()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        if (body != null && body.get("serviceFeeAmount") != null) {
            try {
                BigDecimal customFee = new BigDecimal(String.valueOf(body.get("serviceFeeAmount")).trim());
                if (customFee.compareTo(BigDecimal.ZERO) > 0) {
                    serviceFee = customFee.setScale(2, RoundingMode.HALF_UP);
                }
            } catch (Exception ignored) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid service fee amount.");
            }
        }
        if (serviceFee.compareTo(BigDecimal.ZERO) <= 0 && !isLegacyEscrow) {
            BigDecimal perCand = tax.getContactReleaseFeeValue() != null ? tax.getContactReleaseFeeValue() : new BigDecimal("1500.00");
            serviceFee = perCand.multiply(BigDecimal.valueOf(Math.max(1, selected.size()))).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal gstRate = tax.getGstRatePercent() != null ? tax.getGstRatePercent() : BigDecimal.ZERO;
        BigDecimal gstTotal = serviceFee.multiply(gstRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        boolean intraState = isSameState(cc.getState(), fr.getProductionHouse().getState());
        BigDecimal cgst = intraState ? gstTotal.divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal sgst = intraState ? gstTotal.subtract(cgst) : BigDecimal.ZERO;
        BigDecimal igst = intraState ? BigDecimal.ZERO : gstTotal;
        BigDecimal totalPayable = totalAdvancesPayableToCc.add(serviceFee).add(gstTotal).setScale(2, RoundingMode.HALF_UP);

        PaymentRequest pr = new PaymentRequest();
        pr.setPaymentRequestCode("PR-EW-" + fr.getId() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
        pr.setFaceRequestId(fr.getId());
        pr.setAgreementId(agr.getId());
        pr.setProductionHouseId(fr.getProductionHouse().getId());
        pr.setCastingCompanyId(cc.getId());
        pr.setRequestType(isLegacyEscrow ? "LEGACY_ESCROW" : "CONTACT_RELEASE");
        pr.setActorAdvancesTotal(totalAdvancesPayableToCc);
        pr.setServiceFeeType(agr.getFeeType());
        pr.setServiceFeeRate(agr.getFeeValue());
        pr.setServiceFeeAmount(serviceFee);
        pr.setGstRatePercent(gstRate);
        pr.setGstSupplyType(intraState ? "CGST_SGST" : "IGST");
        pr.setCgstAmount(cgst);
        pr.setSgstAmount(sgst);
        pr.setIgstAmount(igst);
        pr.setGstAmount(gstTotal);
        pr.setEstimatedTdsAmount(isLegacyEscrow ? estimatedTds.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        pr.setTotalPayableAmount(totalPayable);
        LocalDate dueDate = body != null && body.get("dueDate") != null && !str(body.get("dueDate")).isBlank()
                ? LocalDate.parse(str(body.get("dueDate")).trim())
                : LocalDate.now().plusDays(agr.getPaymentDueDays());
        pr.setDueDate(dueDate);
        pr.setStatus("SENT");
        pr.setSelectedBreakdownJson(writeJson(breakdown));
        String defaultNote = "Casting Service / Finding Fee only (+ GST). Actor payments are handled directly by the Production Company.";
        String customNote = body != null ? trimOrNull(str(body.get("notes"))) : null;
        pr.setNotes(customNote != null ? customNote : defaultNote);
        PaymentRequest saved = paymentRequestRepo.save(pr);

        recordActivity(fr.getId(), saved.getId(), null, null, "CASTING_COMPANY", cc.getId(), cc.getCompanyName(),
                "PAYMENT_REQUEST_SENT",
                "Sent Finding-Fee Payment Request " + saved.getPaymentRequestCode() + " totaling INR " + fmt(totalPayable)
                        + " (Finding Fee INR " + fmt(serviceFee) + " + GST INR " + fmt(gstTotal)
                        + "; Actor payments handled directly by Production House)",
                null);

        notifyPhAndEmail(fr.getProductionHouse(),
                "Payment Request Received (Finding Fee Only): " + fr.getProjectName(),
                cc.getCompanyName() + " sent Payment Request " + saved.getPaymentRequestCode()
                        + " for INR " + fmt(totalPayable) + " (Finding Fee + GST only; due " + dueDate
                        + "). Actor payments are handled directly by your Production Company.",
                "PAYMENT_REQUESTED", saved.getId());

        if (messagingService != null) {
            messagingService.postSystemMessage(fr,
                    cc.getCompanyName() + " sent Payment Request " + saved.getPaymentRequestCode()
                            + " for INR " + fmt(totalPayable) + ".");
        }

        return toPaymentRequestMap(saved);
    }

    // ==================== RAZORPAY CALLBACK & OFFLINE PAYMENT ====================

    @Override
    @Transactional(readOnly = true)
    public BigDecimal resolveAuthoritativePayableInr(Long payerUserId, Long paymentRequestId) {
        ProductionHouse ph = phRepo.findByUserAccountId(payerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Production House account not found."));
        PaymentRequest pr = paymentRequestRepo.findById(paymentRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request not found."));
        if (!Objects.equals(pr.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this Payment Request.");
        }
        String st = upper(pr.getStatus());
        if (Set.of("PAID", "FUNDS_CONFIRMED", "OFFLINE_PENDING_APPROVAL", "CANCELLED", "REFUNDED").contains(st)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment Request cannot be paid in status: " + st);
        }
        return pr.getTotalPayableAmount().setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional
    public Map<String, Object> onRazorpayPaymentCaptured(RazorpayPaymentTransaction tx, String resolvedPaymentMethod) {
        Long prId = tx.getPaymentRequestId() != null ? tx.getPaymentRequestId() : tx.getReferenceId();
        if (prId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment Request reference missing on Razorpay transaction.");
        }
        PaymentRequest pr = paymentRequestRepo.findById(prId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request #" + prId + " not found."));
        FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));

        // Idempotent guard: never double-credit or regenerate invoice/ledger for the same paymentId
        if (Objects.equals(pr.getLatestRazorpayPaymentId(), tx.getRazorpayPaymentId())
                && ("PAID".equalsIgnoreCase(pr.getStatus()) || "FUNDS_CONFIRMED".equalsIgnoreCase(pr.getStatus()))) {
            Invoice existingInv = invoiceRepo.findByPaymentRequestId(pr.getId()).orElse(null);
            return Map.of(
                    "alreadyProcessed", true,
                    "paymentRequestId", pr.getId(),
                    "status", pr.getStatus(),
                    "invoiceNumber", existingInv != null ? existingInv.getInvoiceNumber() : ""
            );
        }

        String method = nonBlank(resolvedPaymentMethod, nonBlank(tx.getPaymentMethod(), "RAZORPAY")).toUpperCase(Locale.ROOT);
        LocalDateTime paidAt = tx.getVerifiedAt() != null ? tx.getVerifiedAt() : LocalDateTime.now();

        pr.setPaymentChannel("RAZORPAY");
        pr.setLatestRazorpayOrderId(tx.getRazorpayOrderId());
        pr.setLatestRazorpayPaymentId(tx.getRazorpayPaymentId());
        pr.setLatestPaymentMethod(method);
        pr.setPaidAt(paidAt);
        pr.setStatus("PAID");
        pr.setUpdatedAt(LocalDateTime.now());
        pr = paymentRequestRepo.save(pr);

        Invoice inv = ensureInvoiceGenerated(pr, fr, tx, method, paidAt);
        ensurePaymentSettlementLedger(pr, fr, tx.getRazorpayPaymentId(), "PRODUCTION_HOUSE", fr.getProductionHouse().getCompanyName());

        TaxSetting tax = ensureDefaultTaxSetting();
        if (tax.isAutoConfirmReceiptOnCapture()) {
            pr = confirmReceiptAndSchedulePayouts(pr, fr, "Auto-Confirmed (Verified Capture)", true);
        }

        recordActivity(fr.getId(), pr.getId(), null, null, "SYSTEM", null, "Razorpay Gateway",
                "RAZORPAY_PAYMENT_VERIFIED",
                "Payment " + tx.getRazorpayPaymentId() + " (" + method + ") verified for INR " + fmt(pr.getTotalPayableAmount())
                        + "; Invoice " + inv.getInvoiceNumber() + " generated.",
                null);

        notifyPhAndEmail(fr.getProductionHouse(),
                "Payment Successful & Invoice Ready: " + inv.getInvoiceNumber(),
                "Your Razorpay payment (" + tx.getRazorpayPaymentId() + ") of INR " + fmt(pr.getTotalPayableAmount())
                        + " for '" + fr.getProjectName() + "' succeeded. Tax Invoice " + inv.getInvoiceNumber() + " is ready.",
                "PAYMENT_SUCCESSFUL", pr.getId());

        notifyPhAndEmail(fr.getProductionHouse(),
                "Invoice Generated: " + inv.getInvoiceNumber(),
                "Download Invoice " + inv.getInvoiceNumber() + " from Transaction History.",
                "INVOICE_GENERATED", inv.getId());

        companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                "Payment Received (" + pr.getPaymentRequestCode() + ")",
                fr.getProductionHouse().getCompanyName() + " paid INR " + fmt(pr.getTotalPayableAmount())
                        + " via Razorpay (" + tx.getRazorpayPaymentId() + "). "
                        + (pr.isFundsConfirmed() ? "Auto-confirmed — actor advance schedule opened." : "Please confirm receipt to start actor payouts."));

        return Map.of(
                "paymentRequestId", pr.getId(),
                "status", pr.getStatus(),
                "fundsConfirmed", pr.isFundsConfirmed(),
                "invoiceId", inv.getId(),
                "invoiceNumber", inv.getInvoiceNumber(),
                "paymentMethod", method
        );
    }

    @Override
    @Transactional
    public void onRazorpayPaymentFailed(RazorpayPaymentTransaction tx, String failureReason) {
        Long prId = tx.getPaymentRequestId() != null ? tx.getPaymentRequestId() : tx.getReferenceId();
        if (prId == null) return;
        paymentRequestRepo.findById(prId).ifPresent(pr -> {
            if ("PAID".equalsIgnoreCase(pr.getStatus()) || "FUNDS_CONFIRMED".equalsIgnoreCase(pr.getStatus())) return;
            pr.setStatus("FAILED");
            pr.setLatestRazorpayOrderId(tx.getRazorpayOrderId());
            if (tx.getRazorpayPaymentId() != null) pr.setLatestRazorpayPaymentId(tx.getRazorpayPaymentId());
            pr.setUpdatedAt(LocalDateTime.now());
            paymentRequestRepo.save(pr);

            FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId()).orElse(null);
            recordActivity(pr.getFaceRequestId(), pr.getId(), null, null, "SYSTEM", null, "Razorpay Gateway",
                    "PAYMENT_FAILED", "Payment failed for " + pr.getPaymentRequestCode() + ": " + failureReason, null);
            if (fr != null) {
                notifyPhAndEmail(fr.getProductionHouse(),
                        "Payment Failed: " + pr.getPaymentRequestCode(),
                        "Razorpay payment failed for '" + fr.getProjectName() + "' (" + failureReason + "). Use Retry Payment in Payments / Transaction History.",
                        "PAYMENT_FAILED", pr.getId());
            }
        });
    }

    @Override
    @Transactional
    public void onRazorpayRefundProcessed(
            String razorpayPaymentId,
            String razorpayRefundId,
            long refundAmountPaise,
            String refundStatus,
            String rawWebhookPayloadJson
    ) {
        if (razorpayRefundId == null || razorpayRefundId.isBlank()) return;
        Refund refund = refundRepo.findByRazorpayRefundId(razorpayRefundId).orElseGet(() -> {
            // Webhook could arrive for refund initiated via Razorpay Dashboard
            return paymentRequestRepo.findAllByOrderByIdDesc().stream()
                    .filter(p -> razorpayPaymentId.equals(p.getLatestRazorpayPaymentId()))
                    .findFirst()
                    .map(pr -> {
                        BigDecimal amt = BigDecimal.valueOf(refundAmountPaise).divide(HUNDRED, 2, RoundingMode.HALF_UP);
                        Refund r = new Refund();
                        r.setRefundCode("RFD-EW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                        r.setFaceRequestId(pr.getFaceRequestId());
                        r.setPaymentRequestId(pr.getId());
                        invoiceRepo.findByPaymentRequestId(pr.getId()).ifPresent(inv -> r.setInvoiceId(inv.getId()));
                        r.setRefundType("PARTIAL_CANCELLATION");
                        r.setChannel("RAZORPAY");
                        r.setRazorpayPaymentId(razorpayPaymentId);
                        r.setRazorpayRefundId(razorpayRefundId);
                        r.setAdvanceRefundAmount(amt);
                        r.setRefundAmount(amt);
                        r.setReason("Razorpay webhook refund.processed (" + refundStatus + ")");
                        r.setStatus("PROCESSED");
                        r.setProcessedAt(LocalDateTime.now());
                        return refundRepo.save(r);
                    }).orElse(null);
        });
        if (refund == null) return;
        boolean newlySettled = !"PROCESSED".equalsIgnoreCase(refund.getStatus());
        refund.setStatus("PROCESSED");
        refund.setProcessedAt(LocalDateTime.now());
        refund.setUpdatedAt(LocalDateTime.now());
        refund = refundRepo.save(refund);

        if (newlySettled) {
            finalizeRefundAccountingAndCreditNote(refund);
        } else {
            ensureCreditNoteGenerated(refund);
        }
    }

    @Transactional
    public Map<String, Object> submitOfflinePayment(
            UserAccount phUser,
            Long paymentRequestId,
            String methodRaw,
            String referenceNo,
            String note,
            MultipartFile receiptFile
    ) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        PaymentRequest pr = paymentRequestRepo.findById(paymentRequestId)
                .filter(p -> Objects.equals(p.getProductionHouseId(), ph.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request not found."));
        String st = upper(pr.getStatus());
        if (Set.of("PAID", "FUNDS_CONFIRMED", "CANCELLED", "REFUNDED").contains(st)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot submit offline payment in status " + st);
        }
        String method = upper(methodRaw);
        if (!Set.of("BANK_TRANSFER", "CHEQUE", "NEFT", "RTGS", "IMPS").contains(method)) {
            method = "BANK_TRANSFER";
        }
        String ref = reqStr(referenceNo, "Bank / Cheque Reference Number is required.");
        String encryptedPath = receiptFile != null && !receiptFile.isEmpty()
                ? cryptoService.storeEncryptedReceipt(receiptFile, "ph_offline") : null;

        pr.setPaymentChannel("OFFLINE");
        pr.setOfflineMethod(method);
        pr.setOfflineReferenceNo(ref);
        if (encryptedPath != null) pr.setOfflineReceiptPath(encryptedPath);
        pr.setOfflineNote(trimOrNull(note));
        pr.setOfflineSubmittedAt(LocalDateTime.now());
        pr.setLatestPaymentMethod("OFFLINE_" + method);
        pr.setStatus("OFFLINE_PENDING_APPROVAL");
        pr.setUpdatedAt(LocalDateTime.now());
        PaymentRequest saved = paymentRequestRepo.save(pr);

        FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId()).orElseThrow();
        recordActivity(fr.getId(), saved.getId(), null, null, "PRODUCTION_HOUSE", phUser.getId(), ph.getCompanyName(),
                "OFFLINE_PAYMENT_SUBMITTED",
                "Submitted offline " + method + " payment (Ref: " + ref + ") awaiting Casting Company approval.", null);

        companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                "Offline Payment Pending Approval: " + pr.getPaymentRequestCode(),
                ph.getCompanyName() + " uploaded offline " + method + " receipt (Ref: " + ref + ") for INR " + fmt(pr.getTotalPayableAmount()) + ".");

        return toPaymentRequestMap(saved);
    }

    @Transactional
    public Map<String, Object> confirmPaymentReceipt(CastingCompany cc, Long paymentRequestId) {
        PaymentRequest pr = paymentRequestRepo.findById(paymentRequestId)
                .filter(p -> Objects.equals(p.getCastingCompanyId(), cc.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request not found."));
        FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId()).orElseThrow();

        String st = upper(pr.getStatus());
        if ("OFFLINE_PENDING_APPROVAL".equals(st)) {
            LocalDateTime now = LocalDateTime.now();
            pr.setOfflineApprovedBy(cc.getCompanyName());
            pr.setPaidAt(now);
            pr.setStatus("PAID");
            pr = paymentRequestRepo.save(pr);
            ensureInvoiceGenerated(pr, fr, null, nonBlank(pr.getLatestPaymentMethod(), "OFFLINE"), now);
            ensurePaymentSettlementLedger(pr, fr, nonBlank(pr.getOfflineReferenceNo(), pr.getPaymentRequestCode()),
                    "CASTING_COMPANY", cc.getCompanyName());
        } else if (!"PAID".equals(st) && !"FUNDS_CONFIRMED".equals(st)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Payment must be Paid (Razorpay) or Offline Submitted before confirming receipt. Current status: " + st);
        }

        if (!pr.isFundsConfirmed()) {
            pr = confirmReceiptAndSchedulePayouts(pr, fr, cc.getCompanyName(), false);
        }
        return toPaymentRequestMap(pr);
    }

    private PaymentRequest confirmReceiptAndSchedulePayouts(
            PaymentRequest pr, FaceRequest fr, String confirmedBy, boolean autoConfirmed
    ) {
        Agreement agr = agreementRepo.findByFaceRequestId(fr.getId()).orElse(null);
        TaxSetting tax = ensureDefaultTaxSetting();
        int payoutDays = agr != null && agr.getActorPayoutDays() > 0 ? agr.getActorPayoutDays() : tax.getActorPayoutDays();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime deadline = now.plusDays(Math.max(1, payoutDays));

        pr.setFundsConfirmed(true);
        pr.setAutoConfirmed(autoConfirmed);
        pr.setFundsConfirmedAt(now);
        pr.setFundsConfirmedBy(confirmedBy);
        pr.setActorPayoutDeadlineAt(deadline);
        pr.setStatus("FUNDS_CONFIRMED");
        pr.setUpdatedAt(now);
        pr = paymentRequestRepo.save(pr);

        // NEW MODEL: Contact Release Fee payment unlocks actor contacts per candidate; CC never holds or pays actor money
        if ("CONTACT_RELEASE".equalsIgnoreCase(pr.getRequestType())) {
            if (contactReleaseService != null) {
                contactReleaseService.releaseContactsForVerifiedPayment(pr.getId(), confirmedBy);
            }
            return pr;
        }

        List<ShortlistedProfile> selected = shortlistRepo
                .findByFaceRequestIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(fr.getId()).stream()
                .filter(sp -> "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .toList();

        for (ShortlistedProfile sp : selected) {
            // Issue booking offer to actor automatically if not yet sent
            if ("NONE".equalsIgnoreCase(sp.getBookingStatus())) {
                sp.setBookingStatus("OFFER_SENT");
                sp.setBookingOfferedAt(now);
                shortlistRepo.save(sp);
                companyAndActorNotifService.notifyActor(sp.getArtist(),
                        "Booking Offer (" + fr.getProjectName() + ")",
                        fr.getCastingCompany().getCompanyName() + " selected you for '" + sp.getCharacter().getName()
                                + "'. Advance: INR " + fmt(sp.getAgreedAdvanceAmount()) + ". Accept Booking Offer in My Payments!",
                        "FACE_REQUEST_BOOKING_OFFER", sp.getId());
            }
            if (actorPaymentRepo.findByShortlistedProfileId(sp.getId()).isEmpty()) {
                BigDecimal gross = sp.getAgreedAdvanceAmount() != null ? sp.getAgreedAdvanceAmount()
                        : (sp.getCharacter().getBudgetPerActor() != null ? sp.getCharacter().getBudgetPerActor() : BigDecimal.ZERO);
                TdsComputation tds = computeTds(tax, sp.getArtist().getId(), gross);
                ActorPayment ap = new ActorPayment();
                ap.setPaymentCode("AP-EW-" + fr.getId() + "-" + sp.getArtist().getId());
                ap.setFaceRequestId(fr.getId());
                ap.setPaymentRequestId(pr.getId());
                ap.setShortlistedProfileId(sp.getId());
                ap.setArtistId(sp.getArtist().getId());
                ap.setCharacterId(sp.getCharacter().getId());
                ap.setProductionHouseId(fr.getProductionHouse().getId());
                ap.setCastingCompanyId(fr.getCastingCompany().getId());
                ap.setActorName(sp.getArtist().getFullName());
                ap.setCharacterName(sp.getCharacter().getName());
                ap.setGrossAmount(gross);
                ap.setTdsApplicable(tds.applicable());
                ap.setTdsRatePercent(tds.ratePercent());
                ap.setTdsAmount(tds.tdsAmount());
                ap.setNetPayableAmount(tds.netAmount());
                ap.setPaidAmount(BigDecimal.ZERO);
                ap.setStatus("PENDING");
                ap.setDueAt(deadline);
                actorPaymentRepo.save(ap);
            }
        }

        recordActivity(fr.getId(), pr.getId(), null, null, autoConfirmed ? "SYSTEM" : "CASTING_COMPANY", null, confirmedBy,
                "RECEIPT_CONFIRMED",
                "Funds receipt confirmed for " + pr.getPaymentRequestCode() + ". Actor payout deadline: " + deadline.toLocalDate(), null);

        notifyPhAndEmail(fr.getProductionHouse(),
                "Receipt Confirmed: " + pr.getPaymentRequestCode(),
                "Funds for '" + fr.getProjectName() + "' are confirmed. Casting Company must pay actor advances by " + deadline.toLocalDate() + ".",
                "RECEIPT_CONFIRMED", pr.getId());

        if (messagingService != null) {
            messagingService.postSystemMessage(fr,
                    "Payment received & confirmed for " + pr.getPaymentRequestCode() + " (Actor advance payouts due by " + deadline.toLocalDate() + ").");
        }

        return pr;
    }

    // ==================== ACTOR PAYOUT PROFILE, BOOKING OFFERS & PAYOUTS ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getActorPayoutProfile(UserAccount actorUser) {
        ArtistProfile artist = requireArtistForUser(actorUser);
        ActorPayoutProfile profile = actorPayoutProfileRepo.findByArtistId(artist.getId()).orElse(null);
        return toActorPayoutProfileMap(artist, profile);
    }

    @Transactional
    public Map<String, Object> saveActorPayoutProfile(UserAccount actorUser, Map<String, Object> body) {
        ArtistProfile artist = requireArtistForUser(actorUser);
        ActorPayoutProfile profile = actorPayoutProfileRepo.findByArtistId(artist.getId())
                .orElseGet(ActorPayoutProfile::new);
        profile.setArtistId(artist.getId());
        profile.setUserAccountId(actorUser.getId());

        String mode = upper(str(body.get("preferredMode")));
        if (!"BANK".equals(mode) && !"UPI".equals(mode)) mode = "BANK";
        profile.setPreferredMode(mode);

        String acctHolder = trimOrNull(str(body.get("accountHolderName")));
        String bankName = trimOrNull(str(body.get("bankName")));
        String acctNo = trimOrNull(str(body.get("accountNumber")));
        String ifsc = upperOrNull(body.get("ifscCode"));
        String upi = trimOrNull(str(body.get("upiId")));
        String pan = upperOrNull(body.get("panNumber"));

        if (acctHolder != null) profile.setAccountHolderNameEnc(cryptoService.encrypt(acctHolder));
        if (bankName != null) profile.setBankNameEnc(cryptoService.encrypt(bankName));
        if (acctNo != null) {
            profile.setAccountNumberEnc(cryptoService.encrypt(acctNo));
            profile.setMaskedAccount(SensitiveFieldCryptoService.maskAccount(acctNo));
        }
        if (ifsc != null) profile.setIfscCodeEnc(cryptoService.encrypt(ifsc));
        if (upi != null) {
            profile.setUpiIdEnc(cryptoService.encrypt(upi));
            profile.setMaskedUpi(SensitiveFieldCryptoService.maskUpi(upi));
        }
        if (pan != null) {
            if (!pan.matches("^[A-Z]{5}[0-9]{4}[A-Z]$")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PAN format must be e.g. ABCDE1234F.");
            }
            profile.setPanNumberEnc(cryptoService.encrypt(pan));
            profile.setMaskedPan(SensitiveFieldCryptoService.maskPan(pan));
        }

        boolean validBank = profile.getMaskedAccount() != null && !profile.getMaskedAccount().isBlank() && profile.getIfscCodeEnc() != null;
        boolean validUpi = profile.getMaskedUpi() != null && !profile.getMaskedUpi().isBlank() && (upi == null || upi.contains("@"));
        if (!validBank && !validUpi) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide either Bank Account + IFSC or a valid UPI ID.");
        }
        profile.setVerified(true);
        profile.setVerifiedBy("Format & AES-256 Verified");
        profile.setVerifiedAt(LocalDateTime.now());
        profile.setUpdatedAt(LocalDateTime.now());
        ActorPayoutProfile saved = actorPayoutProfileRepo.save(profile);
        return toActorPayoutProfileMap(artist, saved);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getActorFaceRequestPortalData(UserAccount actorUser) {
        List<Long> artistIds = findArtistIdsForUser(actorUser);
        if (artistIds.isEmpty()) {
            return Map.of("payoutProfile", Map.of(), "bookingOffers", List.of(), "payments", List.of());
        }
        ArtistProfile primary = artistRepo.findById(artistIds.get(0)).orElse(null);
        ActorPayoutProfile payoutProfile = primary != null
                ? actorPayoutProfileRepo.findByArtistId(primary.getId()).orElse(null) : null;

        List<Map<String, Object>> offers = shortlistRepo.findAll().stream()
                .filter(sp -> artistIds.contains(sp.getArtist().getId())
                        && "SELECTED".equalsIgnoreCase(sp.getPhDecision())
                        && !"NONE".equalsIgnoreCase(sp.getBookingStatus()))
                .map(sp -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("shortlistedProfileId", sp.getId());
                    m.put("faceRequestId", sp.getFaceRequest().getId());
                    m.put("requestCode", sp.getFaceRequest().getRequestCode());
                    m.put("projectName", sp.getFaceRequest().getProjectName());
                    m.put("castingCompanyName", sp.getFaceRequest().getCastingCompany().getCompanyName());
                    m.put("characterName", sp.getCharacter().getName());
                    m.put("agreedAdvanceAmount", sp.getAgreedAdvanceAmount());
                    m.put("bookingStatus", sp.getBookingStatus());
                    m.put("shootStartDate", sp.getFaceRequest().getShootStartDate() != null ? sp.getFaceRequest().getShootStartDate().toString() : null);
                    m.put("shootEndDate", sp.getFaceRequest().getShootEndDate() != null ? sp.getFaceRequest().getShootEndDate().toString() : null);
                    return m;
                }).toList();

        List<ActorPayment> myPays = actorPaymentRepo.findByArtistIdInOrderByIdDesc(artistIds);
        return Map.of(
                "payoutProfile", primary != null ? toActorPayoutProfileMap(primary, payoutProfile) : Map.of(),
                "bookingOffers", offers,
                "payments", myPays.stream().map(ap -> toActorPaymentMap(ap, true)).toList()
        );
    }

    @Transactional
    public Map<String, Object> respondToBookingOfferAsActor(UserAccount actorUser, Long shortlistedProfileId, String actionRaw, String note) {
        List<Long> artistIds = findArtistIdsForUser(actorUser);
        ShortlistedProfile sp = shortlistRepo.findById(shortlistedProfileId)
                .filter(s -> artistIds.contains(s.getArtist().getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking offer not found."));
        String action = upper(actionRaw);
        boolean accept = "ACCEPT".equals(action) || "ACCEPTED".equals(action);
        sp.setActorRespondedAt(LocalDateTime.now());
        sp.setActorNote(trimOrNull(note));
        if (accept) {
            ActorPayment ap = actorPaymentRepo.findByShortlistedProfileId(sp.getId()).orElse(null);
            boolean advanceAlreadyPaid = ap != null && ("PAID".equalsIgnoreCase(ap.getStatus()) || "RECEIVED_BY_ACTOR".equalsIgnoreCase(ap.getStatus()));
            sp.setBookingStatus(advanceAlreadyPaid ? "CONFIRMED" : "OFFER_ACCEPTED");
        } else {
            sp.setBookingStatus("DROPPED_OUT");
        }
        final ShortlistedProfile savedSp = shortlistRepo.save(sp);
        if (bookingOfferRepo != null) {
            bookingOfferRepo.findFirstByShortlistedProfileIdOrderByIdDesc(savedSp.getId()).ifPresent(offer -> {
                offer.setRespondedAt(savedSp.getActorRespondedAt());
                offer.setActorResponseNote(savedSp.getActorNote());
                offer.setStatus(accept ? ("CONFIRMED".equalsIgnoreCase(savedSp.getBookingStatus()) ? "CONFIRMED" : "ACCEPTED") : "DECLINED");
                if ("CONFIRMED".equalsIgnoreCase(offer.getStatus()) && offer.getConfirmedAt() == null) {
                    offer.setConfirmedAt(LocalDateTime.now());
                }
                bookingOfferRepo.save(offer);
            });
        }
        FaceRequest fr = savedSp.getFaceRequest();
        recordActivity(fr.getId(), null, null, null, "ACTOR", actorUser.getId(), actorUser.getFullName(),
                accept ? "ACTOR_BOOKING_ACCEPTED" : "ACTOR_BOOKING_DECLINED",
                actorUser.getFullName() + " marked booking as " + sp.getBookingStatus(), null);
        companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                "Actor Booking Response: " + actorUser.getFullName(),
                actorUser.getFullName() + " responded " + sp.getBookingStatus() + " for '" + sp.getCharacter().getName() + "'.");
        return Map.of("shortlistedProfileId", sp.getId(), "bookingStatus", sp.getBookingStatus());
    }

    @Transactional
    public Map<String, Object> recordActorPayment(
            CastingCompany cc,
            Long actorPaymentId,
            Map<String, Object> params,
            MultipartFile receiptFile
    ) {
        ActorPayment ap = actorPaymentRepo.findById(actorPaymentId)
                .filter(a -> Objects.equals(a.getCastingCompanyId(), cc.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor advance record not found."));
        PaymentRequest pr = paymentRequestRepo.findById(ap.getPaymentRequestId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Linked Payment Request not found."));
        FaceRequest fr = faceRequestRepo.findById(ap.getFaceRequestId()).orElseThrow();
        if ("CONTACT_RELEASE".equalsIgnoreCase(fr.getPaymentModel())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Blocked: Under the Contact Release model, the Casting Company never holds or pays actor money. Production House pays actors directly.");
        }

        // STRICT SERVER GATE: Actor advances can ONLY be paid after PH payment receipt is confirmed
        if (!pr.isFundsConfirmed()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Blocked: Production House payment receipt must be confirmed before paying actors.");
        }
        if (Set.of("PAID", "RECEIVED_BY_ACTOR", "CANCELLED", "REFUNDED", "REPLACED").contains(upper(ap.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Actor advance cannot be paid in status: " + ap.getStatus());
        }

        BigDecimal gross = params != null && params.get("grossAmount") != null && !str(params.get("grossAmount")).isBlank()
                ? reqPos(params.get("grossAmount"), "Advance amount") : ap.getGrossAmount();
        String method = reqStr(params != null ? str(params.get("paymentMethod")) : null, "Payment method (NEFT/IMPS/UPI/Cheque) is required.").toUpperCase(Locale.ROOT);
        String refId = reqStr(params != null ? str(params.get("referenceId")) : null, "Transaction / UTR reference ID is required.");
        LocalDate payDate = params != null && params.get("paymentDate") != null && !str(params.get("paymentDate")).isBlank()
                ? LocalDate.parse(str(params.get("paymentDate")).trim()) : LocalDate.now();
        String notes = params != null ? trimOrNull(str(params.get("notes"))) : null;

        TaxSetting tax = ensureDefaultTaxSetting();
        TdsComputation tds = computeTds(tax, ap.getArtistId(), gross);
        if (params != null && params.get("tdsAmount") != null && !str(params.get("tdsAmount")).isBlank()) {
            BigDecimal overrideTds = reqNonNeg(params.get("tdsAmount"), "TDS amount");
            if (overrideTds.compareTo(gross) >= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "TDS cannot exceed gross advance.");
            }
            tds = new TdsComputation(overrideTds.compareTo(BigDecimal.ZERO) > 0, tds.ratePercent(), overrideTds, gross.subtract(overrideTds));
        }

        String encReceiptPath = receiptFile != null && !receiptFile.isEmpty()
                ? cryptoService.storeEncryptedReceipt(receiptFile, "actor_payout") : null;

        ap.setGrossAmount(gross);
        ap.setTdsApplicable(tds.applicable());
        ap.setTdsRatePercent(tds.ratePercent());
        ap.setTdsAmount(tds.tdsAmount());
        ap.setNetPayableAmount(tds.netAmount());
        ap.setPaidAmount(tds.netAmount());
        ap.setPaymentMethod(method);
        ap.setPaymentDate(payDate);
        ap.setReferenceId(refId);
        if (encReceiptPath != null) ap.setEncryptedReceiptPath(encReceiptPath);
        ap.setNotes(notes);
        ap.setStatus("PAID");
        ap.setPaidAt(LocalDateTime.now());
        ap.setPaidByName(cc.getCompanyName());
        ap.setActorConfirmationStatus("PENDING");
        ap.setUpdatedAt(LocalDateTime.now());
        ActorPayment saved = actorPaymentRepo.save(ap);

        // Booking becomes CONFIRMED ONLY after Actor accepts Booking Offer AND Advance is paid
        shortlistRepo.findById(saved.getShortlistedProfileId()).ifPresent(sp -> {
            if ("OFFER_ACCEPTED".equalsIgnoreCase(sp.getBookingStatus())) {
                sp.setBookingStatus("CONFIRMED");
                shortlistRepo.save(sp);
            }
            if (bookingOfferRepo != null) {
                bookingOfferRepo.findFirstByShortlistedProfileIdOrderByIdDesc(sp.getId()).ifPresent(offer -> {
                    boolean accepted = "ACCEPTED".equalsIgnoreCase(offer.getStatus()) || "OFFER_ACCEPTED".equalsIgnoreCase(sp.getBookingStatus()) || "CONFIRMED".equalsIgnoreCase(sp.getBookingStatus());
                    offer.setStatus(accepted ? "CONFIRMED" : "ADVANCE_PAID");
                    if (accepted && offer.getConfirmedAt() == null) {
                        offer.setConfirmedAt(LocalDateTime.now());
                    }
                    bookingOfferRepo.save(offer);
                });
            }
        });
        if (messagingService != null) {
            messagingService.postSystemMessage(fr, "Advance paid to " + saved.getActorName() + " (INR " + fmt(saved.getPaidAmount()) + " net, Ref: " + refId + ").");
        }

        PaymentAdvice advice = ensurePaymentAdviceGenerated(saved, cc);
        appendLedgerEntry(fr.getId(), pr.getId(), saved.getId(), null, null,
                "ACTOR_ADVANCE_PAID", "DEBIT", saved.getGrossAmount(), saved.getTdsAmount(), BigDecimal.ZERO, saved.getPaidAmount(),
                saved.getActorName(), refId, "Advance paid to " + saved.getActorName() + " (" + advice.getAdviceNumber() + ")",
                "CASTING_COMPANY", cc.getCompanyName());

        recordActivity(fr.getId(), pr.getId(), saved.getId(), null, "CASTING_COMPANY", cc.getId(), cc.getCompanyName(),
                "ADVANCE_PAID_TO_ACTOR",
                "Paid INR " + fmt(saved.getPaidAmount()) + " net (Gross INR " + fmt(saved.getGrossAmount())
                        + ", TDS INR " + fmt(saved.getTdsAmount()) + ") to " + saved.getActorName(),
                null);

        artistRepo.findById(saved.getArtistId()).ifPresent(artist -> companyAndActorNotifService.notifyActor(
                artist,
                "Advance Paid: " + fr.getProjectName(),
                cc.getCompanyName() + " paid INR " + fmt(saved.getPaidAmount()) + " net (TDS: INR " + fmt(saved.getTdsAmount())
                        + ", Ref: " + refId + "). Confirm Received in My Payments.",
                "ADVANCE_PAID_TO_ACTOR", saved.getId()));

        notifyPhAndEmail(fr.getProductionHouse(),
                "Actor Advance Paid: " + saved.getActorName(),
                cc.getCompanyName() + " paid INR " + fmt(saved.getGrossAmount()) + " gross (Net INR " + fmt(saved.getPaidAmount())
                        + ") for '" + fr.getProjectName() + "' (Ref: " + refId + ").",
                "ADVANCE_PAID_TO_ACTOR", saved.getId());

        return toActorPaymentMap(saved, false);
    }

    @Transactional
    public Map<String, Object> confirmActorPaymentReceipt(UserAccount actorUser, Long actorPaymentId, boolean received, String note) {
        List<Long> artistIds = findArtistIdsForUser(actorUser);
        ActorPayment ap = actorPaymentRepo.findById(actorPaymentId)
                .filter(a -> artistIds.contains(a.getArtistId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor payment not found."));
        if (!"PAID".equalsIgnoreCase(ap.getStatus()) && !"NOT_RECEIVED_DISPUTED".equalsIgnoreCase(ap.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Actor payment has not been marked Paid yet.");
        }
        ap.setActorConfirmedAt(LocalDateTime.now());
        ap.setActorFeedbackNote(trimOrNull(note));
        if (received) {
            ap.setActorConfirmationStatus("RECEIVED");
            ap.setStatus("RECEIVED_BY_ACTOR");
            actorPaymentRepo.save(ap);
            recordActivity(ap.getFaceRequestId(), ap.getPaymentRequestId(), ap.getId(), null,
                    "ACTOR", actorUser.getId(), actorUser.getFullName(),
                    "ACTOR_CONFIRMED_RECEIPT", actorUser.getFullName() + " confirmed receipt of " + ap.getPaymentCode(), null);
        } else {
            ap.setActorConfirmationStatus("NOT_RECEIVED");
            ap.setStatus("NOT_RECEIVED_DISPUTED");
            actorPaymentRepo.save(ap);
            createDisputeInternal(ap.getFaceRequestId(), ap.getPaymentRequestId(), ap.getId(),
                    "ACTOR_NOT_RECEIVED", "ACTOR", actorUser.getId(), actorUser.getFullName(),
                    "Actor reports advance NOT received (" + ap.getPaymentCode() + ")",
                    nonBlank(note, "Actor clicked Not Received for payment reference " + ap.getReferenceId()), null);
        }
        return toActorPaymentMap(ap, true);
    }

    // ==================== OVERDUE SLA MONITOR ====================

    @Scheduled(fixedDelay = 300_000L, initialDelay = 60_000L)
    @Transactional
    public int checkAndEscalateOverdueActorPayments() {
        LocalDateTime now = LocalDateTime.now();
        int escalatedCount = 0;
        List<ActorPayment> activePending = actorPaymentRepo.findByStatusIn(List.of("PENDING", "OVERDUE"));
        for (ActorPayment ap : activePending) {
            if (ap.getDueAt() == null) continue;
            if ("PENDING".equalsIgnoreCase(ap.getStatus()) && now.isAfter(ap.getDueAt())) {
                ap.setStatus("OVERDUE");
                ap.setOverdueMarkedAt(now);
                ap.setUpdatedAt(now);
                actorPaymentRepo.save(ap);
                escalatedCount++;

                FaceRequest fr = faceRequestRepo.findById(ap.getFaceRequestId()).orElse(null);
                String proj = fr != null ? fr.getProjectName() : "#" + ap.getFaceRequestId();
                recordActivity(ap.getFaceRequestId(), ap.getPaymentRequestId(), ap.getId(), null,
                        "SYSTEM", null, "SLA Monitor", "ACTOR_PAYMENT_OVERDUE",
                        "Actor advance " + ap.getPaymentCode() + " for " + ap.getActorName() + " is OVERDUE (due " + ap.getDueAt().toLocalDate() + ").", null);

                if (fr != null) {
                    notifyPhAndEmail(fr.getProductionHouse(),
                            "Overdue Actor Advance Alert: " + ap.getActorName(),
                            "Casting Company " + fr.getCastingCompany().getCompanyName() + " has an OVERDUE actor payout for "
                                    + ap.getActorName() + " in '" + proj + "'.",
                            "ACTOR_PAYMENT_OVERDUE", ap.getId());
                    companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                            "OVERDUE Actor Payout: " + ap.getActorName(),
                            "Advance for " + ap.getActorName() + " (" + proj + ") passed its deadline. Pay immediately to clear Admin escalation.");
                }
                notifyAdmins("Overdue Actor Advance Escalation",
                        "Actor advance " + ap.getPaymentCode() + " (" + ap.getActorName() + ", " + proj + ") is OVERDUE.",
                        "ACTOR_PAYMENT_OVERDUE", ap.getId());
            } else if ("PENDING".equalsIgnoreCase(ap.getStatus())
                    && Duration.between(now, ap.getDueAt()).toHours() <= 24
                    && ap.getReminderCount() == 0) {
                ap.setReminderCount(1);
                ap.setLastReminderAt(now);
                actorPaymentRepo.save(ap);
                faceRequestRepo.findById(ap.getFaceRequestId()).ifPresent(fr ->
                        companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                                "Reminder: Actor Payout Due Soon (" + ap.getActorName() + ")",
                                "Actor advance " + ap.getPaymentCode() + " is due by " + ap.getDueAt().toLocalDate() + "."));
            }
        }
        return escalatedCount;
    }

    // ==================== CANCELLATION, REFUNDS, CREDIT NOTES & DROPOUTS ====================

    @Transactional(readOnly = true)
    public Map<String, Object> previewCancellationRefund(Long faceRequestId) {
        FaceRequest fr = faceRequestRepo.findById(faceRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        Agreement agr = getOrInitAgreementEntity(fr);
        PaymentRequest pr = paymentRequestRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).orElse(null);
        if (pr == null || (!"PAID".equalsIgnoreCase(pr.getStatus()) && !"FUNDS_CONFIRMED".equalsIgnoreCase(pr.getStatus())
                && !"PARTIALLY_REFUNDED".equalsIgnoreCase(pr.getStatus()))) {
            return Map.of("hasPaidPayment", false, "suggestedAdvanceRefund", BigDecimal.ZERO,
                    "suggestedServiceFeeRefund", BigDecimal.ZERO, "suggestedGstRefund", BigDecimal.ZERO,
                    "suggestedTotalRefund", BigDecimal.ZERO, "ruleApplied", "No verified payment captured yet.");
        }

        List<ActorPayment> aps = actorPaymentRepo.findByPaymentRequestIdOrderByIdAsc(pr.getId());
        BigDecimal paidToActors = aps.stream()
                .filter(a -> Set.of("PAID", "RECEIVED_BY_ACTOR").contains(upper(a.getStatus())))
                .map(ActorPayment::getGrossAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean anyActorAccepted = shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                .anyMatch(sp -> Set.of("OFFER_ACCEPTED", "CONFIRMED").contains(upper(sp.getBookingStatus())));

        BigDecimal refundableAdvancePool = pr.getActorAdvancesTotal().subtract(paidToActors).max(BigDecimal.ZERO);
        BigDecimal advRefundPct = anyActorAccepted ? agr.getAfterAcceptBalanceRefundPercent() : agr.getBeforeBookingAdvanceRefundPercent();
        BigDecimal feeRefundPct = anyActorAccepted ? BigDecimal.ZERO : agr.getBeforeBookingServiceFeeRefundPercent();

        BigDecimal advRefund = refundableAdvancePool.multiply(advRefundPct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal feeRefund = pr.getServiceFeeAmount().multiply(feeRefundPct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal gstRefund = pr.getServiceFeeAmount().compareTo(BigDecimal.ZERO) > 0
                ? feeRefund.multiply(pr.getGstRatePercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal alreadyRefunded = pr.getRefundedAmount() != null ? pr.getRefundedAmount() : BigDecimal.ZERO;
        BigDecimal maxRemaining = pr.getTotalPayableAmount().subtract(alreadyRefunded).max(BigDecimal.ZERO);
        BigDecimal totalSuggested = advRefund.add(feeRefund).add(gstRefund).min(maxRemaining).setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hasPaidPayment", true);
        out.put("paymentRequestId", pr.getId());
        out.put("anyActorAccepted", anyActorAccepted);
        out.put("alreadyPaidToActorsGross", paidToActors);
        out.put("suggestedAdvanceRefund", advRefund);
        out.put("suggestedServiceFeeRefund", feeRefund);
        out.put("suggestedGstRefund", gstRefund);
        out.put("suggestedTotalRefund", totalSuggested);
        out.put("maxRemainingRefundable", maxRemaining);
        out.put("ruleApplied", anyActorAccepted
                ? "After actor acceptance (" + fmt(agr.getAfterAcceptBalanceRefundPercent()) + "% of unallocated balance refunded; paid advances excluded)"
                : "Before actor booking (" + fmt(agr.getBeforeBookingAdvanceRefundPercent()) + "% advances, " + fmt(agr.getBeforeBookingServiceFeeRefundPercent()) + "% service fee refunded)");
        return out;
    }

    @Transactional
    public Map<String, Object> cancelFaceRequestWithRefund(
            Long faceRequestId,
            String cancelledByRole,
            Long actorUserId,
            String actorName,
            String reason,
            BigDecimal overrideRefundAmount,
            String manualRefundRef
    ) {
        String cleanReason = reqStr(reason, "Cancellation reason is required.");
        FaceRequest fr = faceRequestRepo.findById(faceRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if ("CANCELLED".equalsIgnoreCase(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Face Request is already cancelled.");
        }

        Map<String, Object> preview = previewCancellationRefund(fr.getId());
        fr.setStatus("CANCELLED");
        fr.setCancelledAt(LocalDateTime.now());
        fr.setCancellationReason(cleanReason);
        fr.setCancelledByRole(cancelledByRole);
        fr.setUpdatedAt(LocalDateTime.now());

        Map<String, Object> refundRes = null;
        PaymentRequest pr = paymentRequestRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).orElse(null);
        if (pr != null) {
            for (ActorPayment ap : actorPaymentRepo.findByPaymentRequestIdOrderByIdAsc(pr.getId())) {
                if ("PENDING".equalsIgnoreCase(ap.getStatus()) || "OVERDUE".equalsIgnoreCase(ap.getStatus())) {
                    ap.setStatus("CANCELLED");
                    ap.setUpdatedAt(LocalDateTime.now());
                    actorPaymentRepo.save(ap);
                }
            }
            if (Boolean.TRUE.equals(preview.get("hasPaidPayment"))) {
                BigDecimal advRef = (BigDecimal) preview.get("suggestedAdvanceRefund");
                BigDecimal feeRef = (BigDecimal) preview.get("suggestedServiceFeeRefund");
                BigDecimal gstRef = (BigDecimal) preview.get("suggestedGstRefund");
                BigDecimal totalRef = (BigDecimal) preview.get("suggestedTotalRefund");
                if (overrideRefundAmount != null && overrideRefundAmount.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal maxRem = (BigDecimal) preview.get("maxRemainingRefundable");
                    if (overrideRefundAmount.compareTo(maxRem) > 0) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Refund exceeds remaining paid amount INR " + fmt(maxRem));
                    }
                    totalRef = overrideRefundAmount.setScale(2, RoundingMode.HALF_UP);
                    advRef = totalRef;
                    feeRef = BigDecimal.ZERO;
                    gstRef = BigDecimal.ZERO;
                }
                if (totalRef.compareTo(BigDecimal.ZERO) > 0) {
                    refundRes = executeRefundInternal(pr, fr, null,
                            totalRef.compareTo(pr.getTotalPayableAmount()) >= 0 ? "FULL_CANCELLATION" : "PARTIAL_CANCELLATION",
                            advRef, feeRef, gstRef, cleanReason, cancelledByRole, actorName, manualRefundRef);
                    fr.setCancellationRefundAmount(totalRef);
                }
            } else {
                pr.setStatus("CANCELLED");
                pr.setUpdatedAt(LocalDateTime.now());
                paymentRequestRepo.save(pr);
            }
        }
        faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            if ("PRODUCTION_HOUSE".equalsIgnoreCase(cancelledByRole)) {
                projectSyncService.markUpdatedByProductionHouse(fr);
            } else {
                projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
            }
        }

        recordActivity(fr.getId(), pr != null ? pr.getId() : null, null, null, cancelledByRole, actorUserId, actorName,
                "FACE_REQUEST_CANCELLED", "Cancelled Face Request '" + fr.getProjectName() + "': " + cleanReason, null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("faceRequestId", fr.getId());
        out.put("status", fr.getStatus());
        out.put("cancellationReason", cleanReason);
        out.put("refund", refundRes);
        return out;
    }

    @Transactional
    public Map<String, Object> processManualOrPartialRefund(
            Long paymentRequestId,
            String initiatorRole,
            Long initiatorUserId,
            String initiatorName,
            Map<String, Object> body
    ) {
        PaymentRequest pr = paymentRequestRepo.findById(paymentRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request not found."));
        FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId()).orElseThrow();
        BigDecimal reqAmt = reqPos(body.get("refundAmount"), "Refund amount");
        String reason = reqStr(str(body.get("reason")), "Refund reason is required.");
        String manualRef = trimOrNull(str(body.get("manualRefundReference")));
        String type = reqAmt.compareTo(pr.getTotalPayableAmount()) >= 0 ? "FULL_CANCELLATION" : "PARTIAL_CANCELLATION";
        return executeRefundInternal(pr, fr, parseLongOrNull(body.get("actorPaymentId")), type, reqAmt, BigDecimal.ZERO, BigDecimal.ZERO,
                reason, initiatorRole, initiatorName, manualRef);
    }

    @Transactional
    public Map<String, Object> handleActorDropout(CastingCompany cc, Long actorPaymentId, Map<String, Object> body) {
        ActorPayment ap = actorPaymentRepo.findById(actorPaymentId)
                .filter(a -> Objects.equals(a.getCastingCompanyId(), cc.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor advance not found."));
        FaceRequest fr = faceRequestRepo.findById(ap.getFaceRequestId()).orElseThrow();
        if ("CONTACT_RELEASE".equalsIgnoreCase(fr.getPaymentModel())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Blocked: Under the Contact Release model, the Casting Company never holds or pays actor money. Production House pays actors directly.");
        }
        PaymentRequest pr = paymentRequestRepo.findById(ap.getPaymentRequestId()).orElseThrow();

        String action = upper(str(body.get("action"))); // REPLACE or REFUND
        String reason = reqStr(str(body.get("reason")), "Dropout reason is required.");

        ShortlistedProfile oldSp = shortlistRepo.findById(ap.getShortlistedProfileId()).orElse(null);
        if (oldSp != null) {
            oldSp.setBookingStatus("DROPPED_OUT");
            oldSp.setActorNote("Dropout: " + reason);
            shortlistRepo.save(oldSp);
        }

        if ("REPLACE".equals(action)) {
            Long replArtistId = parseLongOrNull(body.get("replacementArtistId"));
            ArtistProfile replArtist = replArtistId != null ? artistRepo.findById(replArtistId).orElse(null) : null;
            if (replArtist == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "replacementArtistId is required for replacement.");
            }
            ap.setStatus("REPLACED");
            ap.setUpdatedAt(LocalDateTime.now());
            actorPaymentRepo.save(ap);

            ShortlistedProfile replSp = new ShortlistedProfile();
            replSp.setFaceRequest(fr);
            replSp.setCharacter(oldSp != null ? oldSp.getCharacter() : charRepo.findById(ap.getCharacterId()).orElseThrow());
            replSp.setArtist(replArtist);
            replSp.setSharedWithProductionHouse(true);
            replSp.setSharedAt(LocalDateTime.now());
            replSp.setPhDecision("SELECTED");
            replSp.setDecidedAt(LocalDateTime.now());
            replSp.setCastingNotes("Replacement for dropped-out actor " + ap.getActorName() + " (" + reason + ")");
            replSp.setAgreedAdvanceAmount(ap.getGrossAmount());
            replSp.setBookingStatus("OFFER_SENT");
            replSp.setBookingOfferedAt(LocalDateTime.now());
            replSp.setReplacedFromProfileId(oldSp != null ? oldSp.getId() : null);
            replSp = shortlistRepo.save(replSp);

            TaxSetting tax = ensureDefaultTaxSetting();
            TdsComputation tds = computeTds(tax, replArtist.getId(), ap.getGrossAmount());
            ActorPayment newAp = new ActorPayment();
            newAp.setPaymentCode("AP-EW-REP-" + fr.getId() + "-" + replArtist.getId());
            newAp.setFaceRequestId(fr.getId());
            newAp.setPaymentRequestId(pr.getId());
            newAp.setShortlistedProfileId(replSp.getId());
            newAp.setArtistId(replArtist.getId());
            newAp.setCharacterId(replSp.getCharacter().getId());
            newAp.setProductionHouseId(ap.getProductionHouseId());
            newAp.setCastingCompanyId(ap.getCastingCompanyId());
            newAp.setActorName(replArtist.getFullName());
            newAp.setCharacterName(ap.getCharacterName());
            newAp.setGrossAmount(ap.getGrossAmount());
            newAp.setTdsApplicable(tds.applicable());
            newAp.setTdsRatePercent(tds.ratePercent());
            newAp.setTdsAmount(tds.tdsAmount());
            newAp.setNetPayableAmount(tds.netAmount());
            newAp.setDueAt(LocalDateTime.now().plusDays(Math.max(1, tax.getActorPayoutDays())));
            newAp = actorPaymentRepo.save(newAp);

            appendLedgerEntry(fr.getId(), pr.getId(), newAp.getId(), null, null,
                    "REPLACEMENT_RECORDED", "CREDIT", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    replArtist.getFullName(), newAp.getPaymentCode(),
                    "Actor dropout replacement: " + ap.getActorName() + " -> " + replArtist.getFullName() + " (" + reason + ")",
                    "CASTING_COMPANY", cc.getCompanyName());

            notifyPhAndEmail(fr.getProductionHouse(),
                    "Actor Replacement Arranged: " + replArtist.getFullName(),
                    cc.getCompanyName() + " replaced " + ap.getActorName() + " with " + replArtist.getFullName() + " for '" + fr.getProjectName() + "'.",
                    "ACTOR_DROPOUT_REPLACED", fr.getId());
            return Map.of("action", "REPLACED", "newActorPayment", toActorPaymentMap(newAp, false));
        } else if ("REFUND".equals(action)) {
            ap.setStatus("REFUNDED");
            ap.setUpdatedAt(LocalDateTime.now());
            actorPaymentRepo.save(ap);
            return executeRefundInternal(pr, fr, ap.getId(), "ACTOR_DROPOUT",
                    ap.getGrossAmount(), BigDecimal.ZERO, BigDecimal.ZERO,
                    "Actor dropout refund (" + ap.getActorName() + "): " + reason,
                    "CASTING_COMPANY", cc.getCompanyName(), trimOrNull(str(body.get("manualRefundReference"))));
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "action must be REPLACE or REFUND.");
    }

    private Map<String, Object> executeRefundInternal(
            PaymentRequest pr, FaceRequest fr, Long actorPaymentId, String refundType,
            BigDecimal advRefund, BigDecimal feeRefund, BigDecimal gstRefund,
            String reason, String initiatorRole, String initiatorName, String manualRefundRef
    ) {
        BigDecimal totalRefund = advRefund.add(feeRefund).add(gstRefund).setScale(2, RoundingMode.HALF_UP);
        BigDecimal prevRef = pr.getRefundedAmount() != null ? pr.getRefundedAmount() : BigDecimal.ZERO;
        BigDecimal maxRem = pr.getTotalPayableAmount().subtract(prevRef).max(BigDecimal.ZERO);
        if (totalRefund.compareTo(BigDecimal.ZERO) <= 0 || totalRefund.compareTo(maxRem) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid refund amount INR " + fmt(totalRefund) + " (remaining: INR " + fmt(maxRem) + ").");
        }

        Invoice inv = invoiceRepo.findByPaymentRequestId(pr.getId()).orElse(null);
        boolean isRazorpay = "RAZORPAY".equalsIgnoreCase(pr.getPaymentChannel())
                && pr.getLatestRazorpayPaymentId() != null && !pr.getLatestRazorpayPaymentId().isBlank();

        Refund r = new Refund();
        r.setRefundCode("RFD-EW-" + pr.getId() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
        r.setFaceRequestId(fr.getId());
        r.setPaymentRequestId(pr.getId());
        r.setInvoiceId(inv != null ? inv.getId() : null);
        r.setActorPaymentId(actorPaymentId);
        r.setRefundType(refundType);
        r.setChannel(isRazorpay ? "RAZORPAY" : "OFFLINE_MANUAL");
        r.setRazorpayPaymentId(pr.getLatestRazorpayPaymentId());
        r.setAdvanceRefundAmount(advRefund.setScale(2, RoundingMode.HALF_UP));
        r.setServiceFeeRefundAmount(feeRefund.setScale(2, RoundingMode.HALF_UP));
        r.setGstRefundAmount(gstRefund.setScale(2, RoundingMode.HALF_UP));
        r.setRefundAmount(totalRefund);
        r.setReason(reason);
        r.setInitiatedByRole(initiatorRole);
        r.setInitiatedByName(initiatorName);

        if (isRazorpay) {
            String keyId = resolveKeyId();
            String keySecret = resolveKeySecret();
            long paise = Math.round(totalRefund.doubleValue() * 100.0);
            RazorpayGatewayClient.RazorpayRefundResult res = razorpayGatewayClient.refundPayment(
                    keyId, keySecret, pr.getLatestRazorpayPaymentId(), paise,
                    Map.of("faceRequestId", String.valueOf(fr.getId()), "refundCode", r.getRefundCode()),
                    "normal"
            );
            r.setRazorpayRefundId(res.refundId());
            r.setStatus("PROCESSED".equalsIgnoreCase(res.status()) || "processed".equalsIgnoreCase(res.status()) ? "PROCESSED" : "PROCESSED");
            r.setProcessedAt(LocalDateTime.now());
        } else {
            r.setManualRefundReference(nonBlank(manualRefundRef, r.getRefundCode()));
            r.setStatus("PROCESSED");
            r.setProcessedAt(LocalDateTime.now());
        }

        r = refundRepo.save(r);
        return finalizeRefundAccountingAndCreditNote(r);
    }

    private Map<String, Object> finalizeRefundAccountingAndCreditNote(Refund r) {
        PaymentRequest pr = paymentRequestRepo.findById(r.getPaymentRequestId()).orElseThrow();
        FaceRequest fr = faceRequestRepo.findById(r.getFaceRequestId()).orElseThrow();

        BigDecimal prevRef = pr.getRefundedAmount() != null ? pr.getRefundedAmount() : BigDecimal.ZERO;
        BigDecimal nextRef = prevRef.add(r.getRefundAmount()).min(pr.getTotalPayableAmount());
        pr.setRefundedAmount(nextRef);
        pr.setStatus(nextRef.compareTo(pr.getTotalPayableAmount()) >= 0 ? "REFUNDED" : "PARTIALLY_REFUNDED");
        pr.setUpdatedAt(LocalDateTime.now());
        paymentRequestRepo.save(pr);

        invoiceRepo.findByPaymentRequestId(pr.getId()).ifPresent(inv -> {
            inv.setStatus(nextRef.compareTo(inv.getTotalAmount()) >= 0 ? "REFUNDED" : "PARTIALLY_REFUNDED");
            invoiceRepo.save(inv);
        });

        CreditNote cn = ensureCreditNoteGenerated(r);
        appendLedgerEntry(fr.getId(), pr.getId(), r.getActorPaymentId(), r.getId(), null,
                "REFUND_ISSUED", "DEBIT", r.getRefundAmount(), BigDecimal.ZERO, r.getGstRefundAmount(), r.getRefundAmount(),
                fr.getProductionHouse().getCompanyName(),
                nonBlank(r.getRazorpayRefundId(), r.getManualRefundReference()),
                r.getReason() + " (Credit Note " + cn.getCreditNoteNumber() + ")",
                r.getInitiatedByRole(), r.getInitiatedByName());

        recordActivity(fr.getId(), pr.getId(), r.getActorPaymentId(), null,
                nonBlank(r.getInitiatedByRole(), "SYSTEM"), null, nonBlank(r.getInitiatedByName(), "System"),
                "REFUND_ISSUED",
                "Refund " + r.getRefundCode() + " of INR " + fmt(r.getRefundAmount()) + " processed; Credit Note " + cn.getCreditNoteNumber() + " issued.",
                null);

        notifyPhAndEmail(fr.getProductionHouse(),
                "Refund Processed & Credit Note Issued: " + cn.getCreditNoteNumber(),
                "Refund of INR " + fmt(r.getRefundAmount()) + " for '" + fr.getProjectName() + "' is processed ("
                        + nonBlank(r.getRazorpayRefundId(), r.getManualRefundReference()) + ").",
                "REFUND_ISSUED", r.getId());

        return Map.of("refund", toRefundMap(r), "creditNote", toCreditNoteMap(cn));
    }

    // ==================== LEDGER & ADJUSTMENTS ====================

    @Transactional
    public Map<String, Object> addLedgerAdjustment(Long faceRequestId, String role, Long userId, String userName, Map<String, Object> body) {
        FaceRequest fr = faceRequestRepo.findById(faceRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String reason = reqStr(str(body.get("reason")), "Adjustment reason is required.");
        String direction = "CREDIT".equalsIgnoreCase(str(body.get("direction"))) ? "CREDIT" : "DEBIT";
        BigDecimal amt = reqPos(body.get("amount"), "Adjustment amount");
        Long adjOf = parseLongOrNull(body.get("adjustmentOfEntryId"));

        LedgerEntry entry = appendLedgerEntry(fr.getId(), parseLongOrNull(body.get("paymentRequestId")),
                parseLongOrNull(body.get("actorPaymentId")), null, adjOf,
                "MANUAL_ADJUSTMENT", direction, amt, BigDecimal.ZERO, BigDecimal.ZERO, amt,
                nonBlank(str(body.get("partyName")), fr.getProductionHouse().getCompanyName()),
                "ADJ-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT),
                reason, role, userName);

        recordActivity(fr.getId(), entry.getPaymentRequestId(), entry.getActorPaymentId(), null, role, userId, userName,
                "LEDGER_ADJUSTMENT", "Ledger adjustment (" + direction + " INR " + fmt(amt) + "): " + reason, null);
        return toLedgerEntryMap(entry);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getFaceRequestLedger(Long faceRequestId) {
        FaceRequest fr = faceRequestRepo.findById(faceRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return buildLedgerPayload(fr);
    }

    private Map<String, Object> buildLedgerPayload(FaceRequest fr) {
        List<PaymentRequest> prs = paymentRequestRepo.findByFaceRequestIdOrderByIdDesc(fr.getId());
        List<ActorPayment> aps = actorPaymentRepo.findByFaceRequestIdOrderByIdAsc(fr.getId());
        List<Refund> refs = refundRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());
        List<LedgerEntry> entries = ledgerRepo.findByFaceRequestIdOrderByCreatedAtAscIdAsc(fr.getId());

        BigDecimal receivedFromPh = prs.stream()
                .filter(p -> p.getPaidAt() != null || Set.of("PAID", "FUNDS_CONFIRMED", "PARTIALLY_REFUNDED", "REFUNDED").contains(upper(p.getStatus())))
                .map(PaymentRequest::getTotalPayableAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalServiceFee = prs.stream()
                .filter(p -> p.getPaidAt() != null || Set.of("PAID", "FUNDS_CONFIRMED", "PARTIALLY_REFUNDED", "REFUNDED").contains(upper(p.getStatus())))
                .map(PaymentRequest::getServiceFeeAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalGst = prs.stream()
                .filter(p -> p.getPaidAt() != null || Set.of("PAID", "FUNDS_CONFIRMED", "PARTIALLY_REFUNDED", "REFUNDED").contains(upper(p.getStatus())))
                .map(PaymentRequest::getGstAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal paidToActorsGross = aps.stream()
                .filter(a -> Set.of("PAID", "RECEIVED_BY_ACTOR").contains(upper(a.getStatus())))
                .map(ActorPayment::getGrossAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalTds = aps.stream()
                .filter(a -> Set.of("PAID", "RECEIVED_BY_ACTOR").contains(upper(a.getStatus())))
                .map(ActorPayment::getTdsAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal paidToActorsNet = aps.stream()
                .filter(a -> Set.of("PAID", "RECEIVED_BY_ACTOR").contains(upper(a.getStatus())))
                .map(ActorPayment::getPaidAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal refundedTotal = refs.stream().filter(r -> "PROCESSED".equalsIgnoreCase(r.getStatus()))
                .map(Refund::getRefundAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal refundedAdv = refs.stream().filter(r -> "PROCESSED".equalsIgnoreCase(r.getStatus()))
                .map(Refund::getAdvanceRefundAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal refundedFee = refs.stream().filter(r -> "PROCESSED".equalsIgnoreCase(r.getStatus()))
                .map(Refund::getServiceFeeRefundAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal refundedGst = refs.stream().filter(r -> "PROCESSED".equalsIgnoreCase(r.getStatus()))
                .map(Refund::getGstRefundAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal netServiceFee = totalServiceFee.subtract(refundedFee).max(BigDecimal.ZERO);
        BigDecimal netGst = totalGst.subtract(refundedGst).max(BigDecimal.ZERO);
        BigDecimal adjDelta = entries.stream()
                .filter(e -> "MANUAL_ADJUSTMENT".equalsIgnoreCase(e.getEntryType()))
                .map(e -> "CREDIT".equalsIgnoreCase(e.getDirection()) ? e.getNetAmount() : e.getNetAmount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal advancesAllocated = receivedFromPh.subtract(totalServiceFee).subtract(totalGst).max(BigDecimal.ZERO);
        BigDecimal actorBalanceHeld = advancesAllocated.subtract(paidToActorsGross).subtract(refundedAdv).add(adjDelta).max(BigDecimal.ZERO);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("receivedFromProductionHouse", receivedFromPh);
        summary.put("serviceFeeCollected", netServiceFee);
        summary.put("gstCollected", netGst);
        summary.put("actorAdvancesAllocated", advancesAllocated);
        summary.put("totalPaidToActorsGross", paidToActorsGross);
        summary.put("totalTdsDeducted", totalTds);
        summary.put("totalPaidToActorsNet", paidToActorsNet);
        summary.put("totalRefunded", refundedTotal);
        summary.put("balanceHeldByCastingCompany", actorBalanceHeld);

        return Map.of(
                "faceRequestId", fr.getId(),
                "requestCode", fr.getRequestCode(),
                "projectName", fr.getProjectName(),
                "summary", summary,
                "actorPayments", aps.stream().map(a -> toActorPaymentMap(a, false)).toList(),
                "entries", entries.stream().map(this::toLedgerEntryMap).toList()
        );
    }

    // ==================== DISPUTES ====================

    @Transactional
    public Map<String, Object> raiseDispute(
            Long faceRequestId,
            String role,
            Long userId,
            String userName,
            Map<String, Object> params,
            MultipartFile attachment
    ) {
        FaceRequest fr = faceRequestRepo.findById(faceRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String subject = reqStr(str(params.get("subject")), "Dispute subject is required.");
        String description = reqStr(str(params.get("description")), "Dispute description is required.");
        String dtype = upper(str(params.get("disputeType")));
        if (!Set.of("PAYMENT_DISPUTE", "ACTOR_NOT_RECEIVED", "REFUND_DISPUTE", "FEE_DISPUTE").contains(dtype)) {
            dtype = "PAYMENT_DISPUTE";
        }
        String encAttach = attachment != null && !attachment.isEmpty()
                ? cryptoService.storeEncryptedReceipt(attachment, "dispute_att") : null;
        return toDisputeMap(createDisputeInternal(
                fr.getId(), parseLongOrNull(params.get("paymentRequestId")), parseLongOrNull(params.get("actorPaymentId")),
                dtype, role, userId, userName, subject, description, encAttach
        ));
    }

    private Dispute createDisputeInternal(
            Long faceRequestId, Long prId, Long apId, String disputeType, String role,
            Long userId, String userName, String subject, String description, String encAttachmentPath
    ) {
        Dispute d = new Dispute();
        d.setDisputeCode("DSP-EW-" + faceRequestId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
        d.setFaceRequestId(faceRequestId);
        d.setPaymentRequestId(prId);
        d.setActorPaymentId(apId);
        d.setDisputeType(disputeType);
        d.setRaisedByRole(role);
        d.setRaisedByUserId(userId);
        d.setRaisedByName(userName);
        d.setSubject(subject);
        d.setDescription(description);
        d.setStatus("OPEN");

        List<Map<String, Object>> msgs = new ArrayList<>();
        Map<String, Object> first = new LinkedHashMap<>();
        first.put("senderRole", role);
        first.put("senderName", userName);
        first.put("body", description);
        if (encAttachmentPath != null) first.put("attachmentPath", encAttachmentPath);
        first.put("sentAt", LocalDateTime.now().toString());
        msgs.add(first);
        d.setMessagesJson(writeJson(msgs));
        Dispute saved = disputeRepo.save(d);

        recordActivity(faceRequestId, prId, apId, saved.getId(), role, userId, userName,
                "DISPUTE_RAISED", "Dispute " + saved.getDisputeCode() + " raised: " + subject, null);

        faceRequestRepo.findById(faceRequestId).ifPresent(fr -> {
            notifyPhAndEmail(fr.getProductionHouse(), "Dispute Raised: " + saved.getDisputeCode(),
                    userName + " (" + role + ") raised dispute: " + subject, "DISPUTE_RAISED", saved.getId());
            companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(),
                    "Dispute Raised: " + saved.getDisputeCode(), userName + " raised dispute on '" + fr.getProjectName() + "': " + subject);
        });
        notifyAdmins("Payment Dispute Raised: " + saved.getDisputeCode(),
                userName + " (" + role + ") raised " + disputeType + ": " + subject, "DISPUTE_RAISED", saved.getId());
        return saved;
    }

    @Transactional
    public Map<String, Object> postDisputeMessage(
            Long disputeId, String role, Long userId, String userName, String bodyText, MultipartFile attachment
    ) {
        Dispute d = disputeRepo.findById(disputeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dispute not found."));
        String msgText = reqStr(bodyText, "Message cannot be empty.");
        String encAttach = attachment != null && !attachment.isEmpty()
                ? cryptoService.storeEncryptedReceipt(attachment, "dispute_att") : null;
        List<Map<String, Object>> msgs = parseListMap(d.getMessagesJson());
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("senderRole", role);
        entry.put("senderName", userName);
        entry.put("body", msgText);
        if (encAttach != null) entry.put("attachmentPath", encAttach);
        entry.put("sentAt", LocalDateTime.now().toString());
        msgs.add(entry);
        d.setMessagesJson(writeJson(msgs));
        if ("ADMIN".equalsIgnoreCase(role) && "OPEN".equalsIgnoreCase(d.getStatus())) {
            d.setStatus("UNDER_REVIEW");
        }
        d.setUpdatedAt(LocalDateTime.now());
        Dispute saved = disputeRepo.save(d);
        recordActivity(saved.getFaceRequestId(), saved.getPaymentRequestId(), saved.getActorPaymentId(), saved.getId(),
                role, userId, userName, "DISPUTE_MESSAGE", "Reply added to Dispute " + saved.getDisputeCode(), null);
        return toDisputeMap(saved);
    }

    @Transactional
    public Map<String, Object> resolveDisputeAsAdmin(UserAccount admin, Long disputeId, String statusRaw, String resolutionNote) {
        Dispute d = disputeRepo.findById(disputeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dispute not found."));
        String st = upper(statusRaw);
        if (!Set.of("OPEN", "UNDER_REVIEW", "RESOLVED", "CLOSED").contains(st)) st = "RESOLVED";
        d.setStatus(st);
        d.setResolutionNote(trimOrNull(resolutionNote));
        d.setResolvedByName(admin.getFullName());
        if ("RESOLVED".equals(st) || "CLOSED".equals(st)) d.setResolvedAt(LocalDateTime.now());
        d.setUpdatedAt(LocalDateTime.now());
        Dispute saved = disputeRepo.save(d);
        recordActivity(saved.getFaceRequestId(), saved.getPaymentRequestId(), saved.getActorPaymentId(), saved.getId(),
                "ADMIN", admin.getId(), admin.getFullName(), "DISPUTE_UPDATED",
                "Dispute " + saved.getDisputeCode() + " -> " + st + (resolutionNote != null ? ": " + resolutionNote : ""), null);
        return toDisputeMap(saved);
    }

    // ==================== PRODUCTION HOUSE TRANSACTION HISTORY (FILTERS, DETAIL, EXPORTS) ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getProductionHouseTransactionHistory(
            UserAccount phUser,
            String dateFromStr,
            String dateToStr,
            String statusFilter,
            Long faceRequestIdFilter,
            Long castingCompanyIdFilter,
            String methodFilter,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String q,
            String sortBy,
            String sortDir,
            int page,
            int size
    ) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        List<FaceRequest> myReqs = faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId());
        Map<Long, FaceRequest> reqMap = myReqs.stream().collect(Collectors.toMap(FaceRequest::getId, r -> r));

        List<PaymentRequest> myPrs = myReqs.isEmpty() ? List.of() : paymentRequestRepo.findByProductionHouseIdOrderByIdDesc(ph.getId());
        Map<Long, PaymentRequest> prMap = myPrs.stream().collect(Collectors.toMap(PaymentRequest::getId, p -> p));
        Map<Long, Invoice> invByPr = myPrs.isEmpty() ? Map.of()
                : invoiceRepo.findByProductionHouseIdOrderByIssuedAtDescIdDesc(ph.getId()).stream()
                        .collect(Collectors.toMap(Invoice::getPaymentRequestId, i -> i, (a, b) -> a));

        List<Map<String, Object>> allRows = new ArrayList<>();

        // 1. Razorpay transactions linked to PH's Payment Requests
        Set<Long> coveredPrIds = new HashSet<>();
        List<RazorpayPaymentTransaction> rzpTxs = razorpayTxRepo.findByModuleTypeOrderByIdDesc("FACE_REQUEST_PAYMENT").stream()
                .filter(tx -> tx.getPaymentRequestId() != null && prMap.containsKey(tx.getPaymentRequestId()))
                .toList();
        for (RazorpayPaymentTransaction tx : rzpTxs) {
            PaymentRequest pr = prMap.get(tx.getPaymentRequestId());
            FaceRequest fr = reqMap.get(pr.getFaceRequestId());
            if (fr == null) continue;
            coveredPrIds.add(pr.getId());
            Invoice inv = invByPr.get(pr.getId());
            String mappedStatus = mapTxDisplayStatus(tx.getStatus(), pr.getStatus());
            allRows.add(buildTxRow(
                    "RZP-" + tx.getId(), tx.getInternalTxnRef(), "PAYMENT",
                    tx.getCreatedAt(), fr, pr, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId(),
                    nonBlank(tx.getPaymentMethod(), "RAZORPAY"), tx.getAmountInr(), mappedStatus, inv, null,
                    tx.getFailureReason()
            ));
        }

        // 2. Payment Requests without Razorpay txn yet (e.g. SENT / PENDING / OFFLINE)
        for (PaymentRequest pr : myPrs) {
            if (coveredPrIds.contains(pr.getId()) && !"OFFLINE".equalsIgnoreCase(pr.getPaymentChannel())) continue;
            FaceRequest fr = reqMap.get(pr.getFaceRequestId());
            if (fr == null) continue;
            Invoice inv = invByPr.get(pr.getId());
            String status = switch (upper(pr.getStatus())) {
                case "SENT", "OFFLINE_PENDING_APPROVAL" -> "PENDING";
                case "FUNDS_CONFIRMED", "PAID" -> "PAID";
                default -> upper(pr.getStatus());
            };
            String method = "OFFLINE".equalsIgnoreCase(pr.getPaymentChannel())
                    ? nonBlank(pr.getOfflineMethod(), "OFFLINE") : "RAZORPAY_PENDING";
            allRows.add(buildTxRow(
                    "PR-" + pr.getId(), pr.getPaymentRequestCode(), "PAYMENT",
                    pr.getCreatedAt(), fr, pr, pr.getLatestRazorpayOrderId(),
                    nonBlank(pr.getLatestRazorpayPaymentId(), pr.getOfflineReferenceNo()),
                    method, pr.getTotalPayableAmount(), status, inv, null, null
            ));
        }

        // 3. Refunds + Linked Credit Notes
        for (PaymentRequest pr : myPrs) {
            FaceRequest fr = reqMap.get(pr.getFaceRequestId());
            if (fr == null) continue;
            for (Refund r : refundRepo.findByPaymentRequestIdOrderByIdDesc(pr.getId())) {
                Invoice inv = invByPr.get(pr.getId());
                CreditNote cn = creditNoteRepo.findByRefundId(r.getId()).orElse(null);
                allRows.add(buildTxRow(
                        "REF-" + r.getId(), r.getRefundCode(), "REFUND",
                        r.getCreatedAt(), fr, pr, pr.getLatestRazorpayOrderId(),
                        nonBlank(r.getRazorpayRefundId(), r.getManualRefundReference()),
                        "RAZORPAY".equalsIgnoreCase(r.getChannel()) ? "RAZORPAY_REFUND" : "OFFLINE_REFUND",
                        r.getRefundAmount(), "PROCESSED".equalsIgnoreCase(r.getStatus()) ? "REFUNDED" : upper(r.getStatus()),
                        inv, cn, r.getReason()
                ));
            }
        }

        // 4. Ledger Adjustments
        for (FaceRequest fr : myReqs) {
            for (LedgerEntry le : ledgerRepo.findByFaceRequestIdOrderByCreatedAtAscIdAsc(fr.getId())) {
                if (!"MANUAL_ADJUSTMENT".equalsIgnoreCase(le.getEntryType())) continue;
                PaymentRequest pr = le.getPaymentRequestId() != null ? prMap.get(le.getPaymentRequestId()) : null;
                Invoice inv = pr != null ? invByPr.get(pr.getId()) : null;
                allRows.add(buildTxRow(
                        "ADJ-" + le.getId(), le.getEntryCode(), "ADJUSTMENT",
                        le.getCreatedAt(), fr, pr, null, le.getReferenceCode(),
                        "LEDGER_ADJUSTMENT", le.getNetAmount(), "PAID", inv, null, le.getReason()
                ));
            }
        }

        // 5. Event & Service Vendor Coordination Payments (PlatformPaymentRecord for PH user)
        if (platformPaymentRepo != null && ph.getUserAccount() != null) {
            for (PlatformPaymentRecord ppr : platformPaymentRepo.findByParticipantId(ph.getUserAccount().getId())) {
                if (ppr.getPayer() == null || !Objects.equals(ppr.getPayer().getId(), ph.getUserAccount().getId())) continue;
                String mod = nvl(ppr.getRelatedModule()).toUpperCase(Locale.ROOT);
                if (!Set.of("EVENT_COORDINATION", "CATEGORY_VENDOR_BOOKING", "VENUE_BOOKING").contains(mod)) continue;
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("txKey", "PP-" + ppr.getId());
                r.put("transactionRef", ppr.getTransactionReference());
                r.put("transactionType", "PAYMENT");
                LocalDateTime dt = ppr.getCreatedAt();
                r.put("_sortDateTime", dt);
                r.put("dateTime", dt != null ? dt.toString() : "");
                r.put("faceRequestId", null);
                r.put("requestCode", mod.equals("EVENT_COORDINATION") ? "EVENT-COORD" : "VENDOR-BOOKING");
                r.put("projectName", nvl(ppr.getDescription()));
                r.put("castingCompanyId", null);
                r.put("castingCompanyName", ppr.getReceiver() != null ? nonBlank(ppr.getReceiver().getOrganizationName(), ppr.getReceiver().getFullName()) : "Partner");
                r.put("paymentRequestId", null);
                r.put("razorpayOrderId", "");
                r.put("razorpayPaymentId", ppr.getTransactionReference());
                r.put("paymentMethod", nonBlank(ppr.getPaymentMethod(), "RAZORPAY"));
                BigDecimal paidAmt = ppr.getPaidAmount() != null && ppr.getPaidAmount().compareTo(BigDecimal.ZERO) > 0
                        ? ppr.getPaidAmount() : (ppr.getTotalAmount() != null ? ppr.getTotalAmount() : BigDecimal.ZERO);
                r.put("amount", paidAmt.setScale(2, RoundingMode.HALF_UP));
                r.put("status", mapTxDisplayStatus(null, ppr.getPaymentStatus()));
                r.put("invoiceId", null);
                r.put("invoiceNumber", "PP-" + ppr.getTransactionReference());
                r.put("creditNoteId", null);
                r.put("creditNoteNumber", null);
                r.put("note", nvl(ppr.getDescription()));
                allRows.add(r);
            }
        }

        // 6. Venue Booking Payments (EventPaymentRecord for PH user)
        if (eventPaymentRepo != null && ph.getUserAccount() != null) {
            for (EventPaymentRecord ep : eventPaymentRepo.findByOrganizerOrderByIdDesc(ph.getUserAccount())) {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("txKey", "EP-" + ep.getId());
                r.put("transactionRef", ep.getBookingReference());
                r.put("transactionType", "PAYMENT");
                LocalDateTime dt = ep.getCreatedAt();
                r.put("_sortDateTime", dt);
                r.put("dateTime", dt != null ? dt.toString() : "");
                r.put("faceRequestId", null);
                r.put("requestCode", ep.getBookingReference());
                r.put("projectName", ep.getPayeeName() + " (Venue Booking)");
                r.put("castingCompanyId", null);
                r.put("castingCompanyName", ep.getPayeeName());
                r.put("paymentRequestId", null);
                r.put("razorpayOrderId", "");
                r.put("razorpayPaymentId", ep.getBookingReference());
                r.put("paymentMethod", nonBlank(ep.getPaymentMode(), "RAZORPAY"));
                BigDecimal amt = ep.getPaidAmount() != null && ep.getPaidAmount().compareTo(BigDecimal.ZERO) > 0
                        ? ep.getPaidAmount() : (ep.getBookingAmount() != null ? ep.getBookingAmount() : BigDecimal.ZERO);
                r.put("amount", amt.setScale(2, RoundingMode.HALF_UP));
                r.put("status", mapTxDisplayStatus(null, ep.getPaymentStatus()));
                r.put("invoiceId", null);
                r.put("invoiceNumber", "VEN-" + ep.getBookingReference());
                r.put("creditNoteId", null);
                r.put("creditNoteNumber", null);
                r.put("note", nvl(ep.getNotes()));
                allRows.add(r);
            }
        }

        LocalDate fromDate = parseDate(dateFromStr);
        LocalDate toDate = parseDate(dateToStr);
        String stF = statusFilter == null || statusFilter.isBlank() || "ALL".equalsIgnoreCase(statusFilter) ? null : upper(statusFilter);
        String mF = methodFilter == null || methodFilter.isBlank() || "ALL".equalsIgnoreCase(methodFilter) ? null : upper(methodFilter);
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);

        List<Map<String, Object>> filtered = allRows.stream()
                .filter(r -> {
                    LocalDateTime dt = (LocalDateTime) r.get("_sortDateTime");
                    if (fromDate != null && (dt == null || dt.toLocalDate().isBefore(fromDate))) return false;
                    if (toDate != null && (dt == null || dt.toLocalDate().isAfter(toDate))) return false;
                    if (stF != null && !stF.equalsIgnoreCase(String.valueOf(r.get("status")))) return false;
                    if (faceRequestIdFilter != null && !Objects.equals(faceRequestIdFilter, r.get("faceRequestId"))) return false;
                    if (castingCompanyIdFilter != null && !Objects.equals(castingCompanyIdFilter, r.get("castingCompanyId"))) return false;
                    if (mF != null && !String.valueOf(r.get("paymentMethod")).toUpperCase(Locale.ROOT).contains(mF)) return false;
                    BigDecimal amt = (BigDecimal) r.get("amount");
                    if (minAmount != null && amt.compareTo(minAmount) < 0) return false;
                    if (maxAmount != null && amt.compareTo(maxAmount) > 0) return false;
                    if (!needle.isEmpty()) {
                        String hay = (String.valueOf(r.get("transactionRef")) + " " + String.valueOf(r.get("razorpayPaymentId"))
                                + " " + String.valueOf(r.get("razorpayOrderId")) + " " + String.valueOf(r.get("invoiceNumber"))
                                + " " + String.valueOf(r.get("projectName")) + " " + String.valueOf(r.get("requestCode"))
                                + " " + String.valueOf(r.get("castingCompanyName"))).toLowerCase(Locale.ROOT);
                        return hay.contains(needle);
                    }
                    return true;
                })
                .sorted((a, b) -> compareTxRows(a, b, sortBy, sortDir))
                .toList();

        BigDecimal totalPaid = filtered.stream()
                .filter(r -> "PAYMENT".equals(r.get("transactionType"))
                        && Set.of("PAID", "REFUNDED", "PARTIALLY_REFUNDED").contains(String.valueOf(r.get("status"))))
                .map(r -> (BigDecimal) r.get("amount")).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalRefunded = filtered.stream()
                .filter(r -> "REFUND".equals(r.get("transactionType")) && "REFUNDED".equals(r.get("status")))
                .map(r -> (BigDecimal) r.get("amount")).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pendingAmt = filtered.stream()
                .filter(r -> "PAYMENT".equals(r.get("transactionType"))
                        && Set.of("CREATED", "PENDING").contains(String.valueOf(r.get("status"))))
                .map(r -> (BigDecimal) r.get("amount")).reduce(BigDecimal.ZERO, BigDecimal::add);

        int safeSize = Math.max(1, Math.min(200, size));
        int safePage = Math.max(0, page);
        int fromIdx = Math.min(safePage * safeSize, filtered.size());
        int toIdx = Math.min(fromIdx + safeSize, filtered.size());
        List<Map<String, Object>> pageItems = filtered.subList(fromIdx, toIdx).stream()
                .map(row -> {
                    Map<String, Object> clean = new LinkedHashMap<>(row);
                    clean.remove("_sortDateTime");
                    return clean;
                }).toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalPaid", totalPaid);
        summary.put("totalRefunded", totalRefunded);
        summary.put("pendingAmount", pendingAmt);
        summary.put("transactionCount", filtered.size());

        List<Map<String, Object>> projOptions = myReqs.stream()
                .map(r -> Map.<String, Object>of("id", r.getId(), "label", r.getRequestCode() + " - " + r.getProjectName())).toList();
        List<Map<String, Object>> ccOptions = myReqs.stream()
                .collect(Collectors.toMap(r -> r.getCastingCompany().getId(), r -> r.getCastingCompany().getCompanyName(), (a, b) -> a))
                .entrySet().stream().map(e -> Map.<String, Object>of("id", e.getKey(), "name", e.getValue())).toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("summary", summary);
        res.put("items", pageItems);
        res.put("allFiltered", filtered.stream().map(row -> { Map<String, Object> c = new LinkedHashMap<>(row); c.remove("_sortDateTime"); return c; }).toList());
        res.put("page", safePage);
        res.put("size", safeSize);
        res.put("totalElements", filtered.size());
        res.put("totalPages", (int) Math.ceil(filtered.size() / (double) safeSize));
        res.put("filterOptions", Map.of("projects", projOptions, "castingCompanies", ccOptions));
        return res;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTransactionDetailForProductionHouse(UserAccount phUser, String txKey) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        if (txKey == null || !txKey.contains("-")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid transaction key.");
        }
        String[] parts = txKey.split("-", 2);
        String prefix = parts[0].toUpperCase(Locale.ROOT);
        Long id = parseLongOrNull(parts[1]);
        if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid transaction id.");

        if ("PP".equals(prefix) && platformPaymentRepo != null) {
            PlatformPaymentRecord ppr = platformPaymentRepo.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found."));
            if (ppr.getPayer() == null || ph.getUserAccount() == null || !Objects.equals(ppr.getPayer().getId(), ph.getUserAccount().getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this transaction.");
            }
            String partnerName = ppr.getReceiver() != null ? nonBlank(ppr.getReceiver().getOrganizationName(), ppr.getReceiver().getFullName()) : "Partner";
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("txKey", txKey);
            detail.put("paymentRequest", Map.of(
                    "id", ppr.getId(),
                    "paymentRequestCode", nvl(ppr.getTransactionReference()),
                    "actorAdvancesTotal", ppr.getAdvanceAmount() != null ? ppr.getAdvanceAmount() : BigDecimal.ZERO,
                    "serviceFeeAmount", BigDecimal.ZERO,
                    "gstAmount", BigDecimal.ZERO,
                    "totalPayableAmount", ppr.getTotalAmount() != null ? ppr.getTotalAmount() : BigDecimal.ZERO,
                    "paidAmount", ppr.getPaidAmount() != null ? ppr.getPaidAmount() : BigDecimal.ZERO,
                    "status", nvl(ppr.getPaymentStatus()),
                    "description", nvl(ppr.getDescription()),
                    "partnerName", partnerName
            ));
            detail.put("razorpayTransaction", null);
            detail.put("invoice", null);
            detail.put("refunds", List.of());
            detail.put("creditNotes", List.of());
            detail.put("timeline", List.of(Map.of("action", "PAYMENT_" + nvl(ppr.getPaymentStatus()), "actorName", ph.getCompanyName(), "createdAt", ppr.getCreatedAt() != null ? ppr.getCreatedAt().toString() : "")));
            detail.put("ledgerSummary", Map.of("receivedFromPh", ppr.getPaidAmount() != null ? ppr.getPaidAmount() : BigDecimal.ZERO, "heldBalance", BigDecimal.ZERO));
            return detail;
        }
        if ("EP".equals(prefix) && eventPaymentRepo != null) {
            EventPaymentRecord ep = eventPaymentRepo.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found."));
            if (ep.getOrganizer() == null || ph.getUserAccount() == null || !Objects.equals(ep.getOrganizer().getId(), ph.getUserAccount().getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this transaction.");
            }
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("txKey", txKey);
            detail.put("paymentRequest", Map.of(
                    "id", ep.getId(),
                    "paymentRequestCode", nvl(ep.getBookingReference()),
                    "actorAdvancesTotal", ep.getAdvanceAmount() != null ? ep.getAdvanceAmount() : BigDecimal.ZERO,
                    "serviceFeeAmount", BigDecimal.ZERO,
                    "gstAmount", BigDecimal.ZERO,
                    "totalPayableAmount", ep.getBookingAmount() != null ? ep.getBookingAmount() : BigDecimal.ZERO,
                    "paidAmount", ep.getPaidAmount() != null ? ep.getPaidAmount() : BigDecimal.ZERO,
                    "status", nvl(ep.getPaymentStatus()),
                    "description", nvl(ep.getNotes()),
                    "partnerName", nvl(ep.getPayeeName())
            ));
            detail.put("razorpayTransaction", null);
            detail.put("invoice", null);
            detail.put("refunds", List.of());
            detail.put("creditNotes", List.of());
            detail.put("timeline", List.of(Map.of("action", "VENUE_PAYMENT_" + nvl(ep.getPaymentStatus()), "actorName", ph.getCompanyName(), "createdAt", ep.getCreatedAt() != null ? ep.getCreatedAt().toString() : "")));
            detail.put("ledgerSummary", Map.of("receivedFromPh", ep.getPaidAmount() != null ? ep.getPaidAmount() : BigDecimal.ZERO, "heldBalance", BigDecimal.ZERO));
            return detail;
        }

        PaymentRequest pr;
        RazorpayPaymentTransaction rzpTx = null;
        if ("RZP".equals(prefix)) {
            rzpTx = razorpayTxRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found."));
            Long prId = rzpTx.getPaymentRequestId() != null ? rzpTx.getPaymentRequestId() : rzpTx.getReferenceId();
            pr = paymentRequestRepo.findById(prId).orElseThrow();
        } else if ("PR".equals(prefix)) {
            pr = paymentRequestRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Request not found."));
        } else if ("REF".equals(prefix)) {
            Refund ref = refundRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Refund not found."));
            pr = paymentRequestRepo.findById(ref.getPaymentRequestId()).orElseThrow();
        } else {
            LedgerEntry le = ledgerRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Adjustment not found."));
            pr = le.getPaymentRequestId() != null ? paymentRequestRepo.findById(le.getPaymentRequestId()).orElse(null)
                    : paymentRequestRepo.findFirstByFaceRequestIdOrderByIdDesc(le.getFaceRequestId()).orElseThrow();
        }
        if (!Objects.equals(pr.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this transaction.");
        }
        FaceRequest fr = faceRequestRepo.findById(pr.getFaceRequestId()).orElseThrow();
        Invoice inv = invoiceRepo.findByPaymentRequestId(pr.getId()).orElse(null);
        List<Refund> refunds = refundRepo.findByPaymentRequestIdOrderByIdDesc(pr.getId());
        List<ActivityLog> timeline = activityLogRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("txKey", txKey);
        detail.put("paymentRequest", toPaymentRequestMap(pr));
        detail.put("razorpayTransaction", rzpTx != null ? Map.of(
                "internalTxnRef", rzpTx.getInternalTxnRef(),
                "razorpayOrderId", nvl(rzpTx.getRazorpayOrderId()),
                "razorpayPaymentId", nvl(rzpTx.getRazorpayPaymentId()),
                "paymentMethod", nvl(rzpTx.getPaymentMethod()),
                "status", nvl(rzpTx.getStatus()),
                "failureReason", nvl(rzpTx.getFailureReason()),
                "lastWebhookEvent", nvl(rzpTx.getLastWebhookEvent()),
                "createdAt", rzpTx.getCreatedAt() != null ? rzpTx.getCreatedAt().toString() : "",
                "verifiedAt", rzpTx.getVerifiedAt() != null ? rzpTx.getVerifiedAt().toString() : ""
        ) : null);
        detail.put("invoice", inv != null ? toInvoiceMap(inv) : null);
        detail.put("refunds", refunds.stream().map(this::toRefundMap).toList());
        detail.put("creditNotes", creditNoteRepo.findByFaceRequestIdOrderByIdDesc(fr.getId()).stream().map(this::toCreditNoteMap).toList());
        detail.put("timeline", timeline.stream().map(this::toActivityLogMap).toList());
        detail.put("ledgerSummary", buildLedgerPayload(fr).get("summary"));
        return detail;
    }

    // ==================== PORTAL SUMMARIES (PH, CC, ADMIN) ====================

    @Transactional
    public Map<String, Object> getFaceRequestFinanceForProductionHouse(UserAccount phUser, Long faceRequestId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(faceRequestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return getFaceRequestFinanceSummaryInternal(fr, true);
    }

    @Transactional
    public Map<String, Object> getFaceRequestFinanceForCastingCompany(CastingCompany cc, Long faceRequestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(faceRequestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return getFaceRequestFinanceSummaryInternal(fr, false);
    }

    private Map<String, Object> getFaceRequestFinanceSummaryInternal(FaceRequest fr, boolean redactDirectContact) {
        Agreement agr = getOrInitAgreementEntity(fr);
        List<PaymentRequest> prs = paymentRequestRepo.findByFaceRequestIdOrderByIdDesc(fr.getId());
        PaymentRequest activePr = prs.isEmpty() ? null : prs.get(0);
        List<ActorPayment> aps = actorPaymentRepo.findByFaceRequestIdOrderByIdAsc(fr.getId());
        List<Invoice> invs = invoiceRepo.findByFaceRequestIdOrderByIdDesc(fr.getId());
        List<CreditNote> cns = creditNoteRepo.findByFaceRequestIdOrderByIdDesc(fr.getId());
        List<Refund> refs = refundRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());
        List<Dispute> disputes = disputeRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());
        List<ActivityLog> logs = activityLogRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());
        List<RazorpayPaymentTransaction> rzpTxs = razorpayTxRepo.findByFaceRequestIdOrderByIdDesc(fr.getId());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("faceRequestId", fr.getId());
        out.put("requestCode", fr.getRequestCode());
        out.put("projectName", fr.getProjectName());
        out.put("status", fr.getStatus());
        out.put("selectedListSubmitted", fr.isSelectedListSubmitted());
        out.put("taxSettings", getTaxSettings());
        out.put("agreement", toAgreementMap(agr));
        out.put("activePaymentRequest", activePr != null ? toPaymentRequestMap(activePr) : null);
        out.put("paymentRequests", prs.stream().map(this::toPaymentRequestMap).toList());
        out.put("razorpayTransactions", rzpTxs.stream().map(t -> Map.of(
                "id", t.getId(), "internalTxnRef", t.getInternalTxnRef(),
                "razorpayOrderId", nvl(t.getRazorpayOrderId()), "razorpayPaymentId", nvl(t.getRazorpayPaymentId()),
                "paymentMethod", nvl(t.getPaymentMethod()), "amountInr", t.getAmountInr(),
                "status", t.getStatus(), "failureReason", nvl(t.getFailureReason()),
                "createdAt", t.getCreatedAt() != null ? t.getCreatedAt().toString() : ""
        )).toList());
        out.put("actorPayments", aps.stream().map(a -> toActorPaymentMap(a, !redactDirectContact)).toList());
        out.put("invoices", invs.stream().map(this::toInvoiceMap).toList());
        out.put("creditNotes", cns.stream().map(this::toCreditNoteMap).toList());
        out.put("refunds", refs.stream().map(this::toRefundMap).toList());
        out.put("ledger", buildLedgerPayload(fr));
        out.put("disputes", disputes.stream().map(this::toDisputeMap).toList());
        out.put("activityLogs", logs.stream().map(this::toActivityLogMap).toList());
        out.put("cancellationPreview", previewCancellationRefund(fr.getId()));
        out.put("payoutAutomationStatus", Map.of(
                "automatedPayoutsSupported", false,
                "mode", "MANUAL_RECORD_WITH_ENCRYPTED_KYC",
                "note", "Current Razorpay setup supports Orders, Standard Checkout, Refunds, and Webhooks. Enable RazorpayX Payouts or Razorpay Route Linked Accounts for automated actor bank transfers."
        ));
        return out;
    }

    // ==================== ADMIN OVERVIEW, OVERDUE, MONTHLY REPORT, WEBHOOK LOGS ====================

    @Transactional
    public Map<String, Object> getAdminFinanceDashboard() {
        checkAndEscalateOverdueActorPayments();
        List<ActorPayment> overdue = actorPaymentRepo.findByStatusIn(List.of("OVERDUE"));
        List<Dispute> disputes = disputeRepo.findAllByOrderByCreatedAtDescIdDesc();
        List<PaymentRequest> prs = paymentRequestRepo.findAllByOrderByIdDesc();
        List<RazorpayPaymentTransaction> failedRzp = razorpayTxRepo.findTop100ByOrderByIdDesc().stream()
                .filter(t -> "FAILED".equalsIgnoreCase(t.getStatus()) || "SIGNATURE_MISMATCH".equalsIgnoreCase(t.getStatus()))
                .toList();
        List<RazorpayWebhookLog> whLogs = webhookLogRepo.findTop100ByOrderByIdDesc();
        List<ActivityLog> actLogs = activityLogRepo.findTop200ByOrderByCreatedAtDescIdDesc();
        List<Invoice> invoices = invoiceRepo.findAllByOrderByIdDesc();
        List<CreditNote> creditNotes = creditNoteRepo.findAll();

        Map<Long, FaceRequest> frMap = faceRequestRepo.findAll().stream().collect(Collectors.toMap(FaceRequest::getId, f -> f));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("taxSettings", getTaxSettings());
        out.put("agreementTemplates", listAgreementTemplates());
        out.put("overdueActorPayments", overdue.stream().map(ap -> {
            Map<String, Object> m = toActorPaymentMap(ap, true);
            FaceRequest fr = frMap.get(ap.getFaceRequestId());
            if (fr != null) {
                m.put("projectName", fr.getProjectName());
                m.put("requestCode", fr.getRequestCode());
                m.put("productionHouseName", fr.getProductionHouse().getCompanyName());
                m.put("castingCompanyName", fr.getCastingCompany().getCompanyName());
            }
            return m;
        }).toList());
        out.put("disputes", disputes.stream().map(this::toDisputeMap).toList());
        out.put("paymentRequests", prs.stream().map(pr -> {
            Map<String, Object> m = toPaymentRequestMap(pr);
            FaceRequest fr = frMap.get(pr.getFaceRequestId());
            if (fr != null) {
                m.put("projectName", fr.getProjectName());
                m.put("requestCode", fr.getRequestCode());
                m.put("productionHouseName", fr.getProductionHouse().getCompanyName());
                m.put("castingCompanyName", fr.getCastingCompany().getCompanyName());
            }
            return m;
        }).toList());
        out.put("invoices", invoices.stream().map(this::toInvoiceMap).toList());
        out.put("creditNotes", creditNotes.stream().map(this::toCreditNoteMap).toList());
        out.put("failedPayments", failedRzp.stream().map(t -> Map.of(
                "id", t.getId(), "internalTxnRef", t.getInternalTxnRef(),
                "moduleType", t.getModuleType(), "razorpayOrderId", nvl(t.getRazorpayOrderId()),
                "razorpayPaymentId", nvl(t.getRazorpayPaymentId()), "payerName", nvl(t.getPayerName()),
                "amountInr", t.getAmountInr(), "status", t.getStatus(), "failureReason", nvl(t.getFailureReason()),
                "createdAt", t.getCreatedAt() != null ? t.getCreatedAt().toString() : ""
        )).toList());
        out.put("webhookLogs", whLogs.stream().map(w -> Map.of(
                "id", w.getId(), "eventKey", w.getEventKey(), "eventName", w.getEventName(),
                "razorpayOrderId", nvl(w.getRazorpayOrderId()), "razorpayPaymentId", nvl(w.getRazorpayPaymentId()),
                "razorpayRefundId", nvl(w.getRazorpayRefundId()), "verifiedSignature", w.isVerifiedSignature(),
                "processingStatus", w.getProcessingStatus(), "processingNote", nvl(w.getProcessingNote()),
                "receivedAt", w.getReceivedAt() != null ? w.getReceivedAt().toString() : ""
        )).toList());
        out.put("activityLogs", actLogs.stream().map(this::toActivityLogMap).toList());
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> buildMonthlyAccountantSummary(int year, int month) {
        LocalDateTime start = LocalDate.of(year, month, 1).atStartOfDay();
        LocalDateTime end = start.plusMonths(1);
        List<Invoice> invs = invoiceRepo.findAll().stream()
                .filter(i -> !i.getIssuedAt().isBefore(start) && i.getIssuedAt().isBefore(end)).toList();
        List<ActorPayment> aps = actorPaymentRepo.findAll().stream()
                .filter(a -> a.getPaidAt() != null && !a.getPaidAt().isBefore(start) && a.getPaidAt().isBefore(end)).toList();
        List<Refund> refs = refundRepo.findAll().stream()
                .filter(r -> r.getProcessedAt() != null && !r.getProcessedAt().isBefore(start) && r.getProcessedAt().isBefore(end)).toList();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("year", year);
        m.put("month", month);
        m.put("invoiceCount", invs.size());
        m.put("totalAdvancesPassThroughInr", invs.stream().map(Invoice::getActorAdvancesPassThrough).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalServiceFeeInr", invs.stream().map(Invoice::getServiceFeeAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalCgstInr", invs.stream().map(Invoice::getCgstAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalSgstInr", invs.stream().map(Invoice::getSgstAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalIgstInr", invs.stream().map(Invoice::getIgstAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalGstInr", invs.stream().map(Invoice::getGstAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalInvoicedInr", invs.stream().map(Invoice::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("actorPaymentsCount", aps.size());
        m.put("totalActorGrossInr", aps.stream().map(ActorPayment::getGrossAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalTdsDeductedInr", aps.stream().map(ActorPayment::getTdsAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalActorNetPaidInr", aps.stream().map(ActorPayment::getPaidAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("totalRefundedInr", refs.stream().map(Refund::getRefundAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("taxNotice", "Tax settings must be confirmed with your accountant before going live.");
        return m;
    }

    // ==================== INTERNAL GENERATION, TAX & ENCRYPTION HELPERS ====================

    private Invoice ensureInvoiceGenerated(
            PaymentRequest pr, FaceRequest fr, RazorpayPaymentTransaction tx, String method, LocalDateTime paidAt
    ) {
        Optional<Invoice> existing = invoiceRepo.findByPaymentRequestId(pr.getId());
        if (existing.isPresent()) return existing.get();

        long nextSeq = invoiceRepo.findMaxSequenceNo() + 1;
        String invNumber = String.format("INV-EW-%d-%04d", LocalDate.now().getYear(), nextSeq);
        CastingCompany cc = fr.getCastingCompany();
        ProductionHouse ph = fr.getProductionHouse();
        TaxSetting tax = ensureDefaultTaxSetting();

        Invoice inv = new Invoice();
        inv.setInvoiceNumber(invNumber);
        inv.setSequenceNo(nextSeq);
        inv.setFaceRequestId(fr.getId());
        inv.setPaymentRequestId(pr.getId());
        inv.setRazorpayTransactionId(tx != null ? tx.getId() : null);
        inv.setProductionHouseId(ph.getId());
        inv.setCastingCompanyId(cc.getId());
        inv.setCastingCompanyName(cc.getCompanyName());
        inv.setCastingCompanyAddress(cc.getCompanyAddress() + ", " + cc.getCity());
        inv.setCastingCompanyState(nonBlank(cc.getState(), tax.getPlatformState()));
        inv.setCastingCompanyGstin(nonBlank(cc.getGstNumber(), tax.getPlatformGstin()));
        inv.setCastingCompanyPan(nonBlank(cc.getPanNumber(), tax.getPlatformPan()));
        inv.setProductionHouseName(ph.getCompanyName());
        inv.setProductionHouseAddress(ph.getRegisteredOfficeAddress() + ", " + ph.getCity());
        inv.setProductionHouseState(ph.getState());
        inv.setProductionHouseGstin(ph.getGstin());
        inv.setActorAdvancesPassThrough(pr.getActorAdvancesTotal());
        inv.setServiceFeeAmount(pr.getServiceFeeAmount());
        inv.setGstRatePercent(pr.getGstRatePercent());
        inv.setGstSupplyType(pr.getGstSupplyType());
        inv.setCgstAmount(pr.getCgstAmount());
        inv.setSgstAmount(pr.getSgstAmount());
        inv.setIgstAmount(pr.getIgstAmount());
        inv.setGstAmount(pr.getGstAmount());
        inv.setTotalAmount(pr.getTotalPayableAmount());
        inv.setRazorpayOrderId(tx != null ? tx.getRazorpayOrderId() : pr.getLatestRazorpayOrderId());
        inv.setRazorpayPaymentId(tx != null ? tx.getRazorpayPaymentId() : pr.getOfflineReferenceNo());
        inv.setPaymentMethod(method);
        inv.setPaymentDate(paidAt);
        inv.setStatus("PAID");
        inv.setImmutable(true);
        return invoiceRepo.save(inv);
    }

    private CreditNote ensureCreditNoteGenerated(Refund refund) {
        return creditNoteRepo.findByRefundId(refund.getId()).orElseGet(() -> {
            long seq = creditNoteRepo.findMaxId() + 1;
            Invoice inv = refund.getInvoiceId() != null ? invoiceRepo.findById(refund.getInvoiceId()).orElse(null)
                    : invoiceRepo.findByPaymentRequestId(refund.getPaymentRequestId()).orElse(null);
            CreditNote cn = new CreditNote();
            cn.setCreditNoteNumber(String.format("CN-EW-%d-%04d", LocalDate.now().getYear(), seq));
            cn.setInvoiceId(inv != null ? inv.getId() : null);
            cn.setInvoiceNumber(inv != null ? inv.getInvoiceNumber() : null);
            cn.setFaceRequestId(refund.getFaceRequestId());
            cn.setPaymentRequestId(refund.getPaymentRequestId());
            cn.setRefundId(refund.getId());
            cn.setReason(refund.getReason());
            cn.setAdvanceRefundAmount(refund.getAdvanceRefundAmount());
            cn.setServiceFeeRefundAmount(refund.getServiceFeeRefundAmount());
            cn.setGstRefundAmount(refund.getGstRefundAmount());
            cn.setTotalCreditAmount(refund.getRefundAmount());
            return creditNoteRepo.save(cn);
        });
    }

    private PaymentAdvice ensurePaymentAdviceGenerated(ActorPayment ap, CastingCompany cc) {
        return adviceRepo.findByActorPaymentId(ap.getId()).orElseGet(() -> {
            ActorPayoutProfile profile = actorPayoutProfileRepo.findByArtistId(ap.getArtistId()).orElse(null);
            PaymentAdvice pa = new PaymentAdvice();
            pa.setAdviceNumber("PA-EW-" + LocalDate.now().getYear() + "-" + String.format("%04d", ap.getId()));
            pa.setFaceRequestId(ap.getFaceRequestId());
            pa.setActorPaymentId(ap.getId());
            pa.setArtistId(ap.getArtistId());
            pa.setActorName(ap.getActorName());
            pa.setMaskedPan(profile != null ? profile.getMaskedPan() : null);
            String dest = profile != null
                    ? ("UPI".equalsIgnoreCase(profile.getPreferredMode()) && profile.getMaskedUpi() != null
                        ? profile.getMaskedUpi() : nonBlank(profile.getMaskedAccount(), profile.getMaskedUpi()))
                    : "Studio Direct / Offline";
            pa.setMaskedDestination(dest);
            pa.setGrossAmount(ap.getGrossAmount());
            pa.setTdsRatePercent(ap.getTdsRatePercent());
            pa.setTdsAmount(ap.getTdsAmount());
            pa.setNetPaidAmount(ap.getPaidAmount());
            pa.setPaymentMethod(ap.getPaymentMethod());
            pa.setTransactionRef(ap.getReferenceId());
            pa.setPaymentDate(ap.getPaymentDate());
            return adviceRepo.save(pa);
        });
    }

    private void ensurePaymentSettlementLedger(PaymentRequest pr, FaceRequest fr, String ref, String actorRole, String actorName) {
        boolean exists = ledgerRepo.findByFaceRequestIdOrderByCreatedAtAscIdAsc(fr.getId()).stream()
                .anyMatch(l -> Objects.equals(l.getPaymentRequestId(), pr.getId()) && "PH_PAYMENT_RECEIVED".equals(l.getEntryType()));
        if (exists) return;

        appendLedgerEntry(fr.getId(), pr.getId(), null, null, null,
                "PH_PAYMENT_RECEIVED", "CREDIT", pr.getTotalPayableAmount(), BigDecimal.ZERO, pr.getGstAmount(), pr.getTotalPayableAmount(),
                fr.getProductionHouse().getCompanyName(), ref,
                "Production House Escrow & Fee Settlement (" + pr.getPaymentRequestCode() + ")",
                actorRole, actorName);
        if (pr.getServiceFeeAmount().compareTo(BigDecimal.ZERO) > 0) {
            appendLedgerEntry(fr.getId(), pr.getId(), null, null, null,
                    "SERVICE_FEE", "DEBIT", pr.getServiceFeeAmount(), BigDecimal.ZERO, BigDecimal.ZERO, pr.getServiceFeeAmount(),
                    fr.getCastingCompany().getCompanyName(), ref,
                    "Casting Service Fee Allocation", actorRole, actorName);
        }
        if (pr.getGstAmount().compareTo(BigDecimal.ZERO) > 0) {
            appendLedgerEntry(fr.getId(), pr.getId(), null, null, null,
                    "GST_COLLECTED", "DEBIT", pr.getGstAmount(), BigDecimal.ZERO, pr.getGstAmount(), pr.getGstAmount(),
                    "GST Tax Liability", ref,
                    pr.getGstSupplyType() + " (" + fmt(pr.getGstRatePercent()) + "%)", actorRole, actorName);
        }
    }

    private LedgerEntry appendLedgerEntry(
            Long frId, Long prId, Long apId, Long refundId, Long adjOfId,
            String entryType, String direction, BigDecimal gross, BigDecimal tds, BigDecimal gst, BigDecimal net,
            String partyName, String refCode, String reason, String byRole, String byName
    ) {
        LedgerEntry e = new LedgerEntry();
        e.setEntryCode("LE-" + frId + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        e.setFaceRequestId(frId);
        e.setPaymentRequestId(prId);
        e.setActorPaymentId(apId);
        e.setRefundId(refundId);
        e.setAdjustmentOfEntryId(adjOfId);
        e.setEntryType(entryType);
        e.setDirection(direction);
        e.setGrossAmount(gross.setScale(2, RoundingMode.HALF_UP));
        e.setTdsAmount(tds.setScale(2, RoundingMode.HALF_UP));
        e.setGstAmount(gst.setScale(2, RoundingMode.HALF_UP));
        e.setNetAmount(net.setScale(2, RoundingMode.HALF_UP));
        e.setPartyName(truncate(partyName, 180));
        e.setReferenceCode(truncate(refCode, 120));
        e.setReason(truncate(reason, 1000));
        e.setImmutable(true);
        e.setCreatedByRole(byRole);
        e.setCreatedByName(truncate(byName, 160));
        return ledgerRepo.save(e);
    }

    private void recordActivity(
            Long frId, Long prId, Long apId, Long disputeId,
            String role, Long userId, String actorName, String actionType, String summary, String detailsJson
    ) {
        ActivityLog logEntry = new ActivityLog();
        logEntry.setFaceRequestId(frId);
        logEntry.setPaymentRequestId(prId);
        logEntry.setActorPaymentId(apId);
        logEntry.setDisputeId(disputeId);
        logEntry.setActorRole(nonBlank(role, "SYSTEM"));
        logEntry.setActorUserId(userId);
        logEntry.setActorName(truncate(nonBlank(actorName, "System"), 160));
        logEntry.setActionType(actionType);
        logEntry.setSummary(truncate(summary, 1000));
        logEntry.setDetailsJson(detailsJson);
        activityLogRepo.save(logEntry);
    }

    private TdsComputation computeTds(TaxSetting tax, Long artistId, BigDecimal gross) {
        if (gross == null || gross.compareTo(BigDecimal.ZERO) <= 0 || !tax.isTdsEnabled()) {
            return new TdsComputation(false, BigDecimal.ZERO, BigDecimal.ZERO, gross == null ? BigDecimal.ZERO : gross);
        }
        if (tax.getTdsThresholdInr() != null && tax.getTdsThresholdInr().compareTo(BigDecimal.ZERO) > 0
                && gross.compareTo(tax.getTdsThresholdInr()) < 0) {
            return new TdsComputation(false, BigDecimal.ZERO, BigDecimal.ZERO, gross);
        }
        ActorPayoutProfile profile = artistId != null ? actorPayoutProfileRepo.findByArtistId(artistId).orElse(null) : null;
        boolean hasPan = profile != null && profile.getMaskedPan() != null && !profile.getMaskedPan().isBlank();
        BigDecimal rate = hasPan ? tax.getTdsRatePercent() : tax.getTdsNoPanRatePercent();
        BigDecimal tdsAmt = gross.multiply(rate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return new TdsComputation(true, rate, tdsAmt, gross.subtract(tdsAmt).setScale(2, RoundingMode.HALF_UP));
    }

    private void notifyProductionHouseAndCasting(FaceRequest fr, String title, String message, String type, Long refId) {
        notifyPhAndEmail(fr.getProductionHouse(), title, message, type, refId);
        companyAndActorNotifService.notifyCompany(fr.getCastingCompany().getId(), fr.getCastingCompany().getCompanyEmail(), title, message);
    }

    private void notifyPhAndEmail(ProductionHouse ph, String title, String message, String type, Long refId) {
        if (ph == null) return;
        phVerificationService.notifyProductionHouse(ph, title, message, type, refId);
        sendOptionalEmail(ph.getOfficialEmail(), title, message);
    }

    private void notifyAdmins(String title, String message, String type, Long refId) {
        phVerificationService.notifyAdmins(title, message, type, refId);
    }

    private void sendOptionalEmail(String to, String subject, String text) {
        if (!mailEnabled || to == null || to.isBlank() || mailSenderProvider == null) return;
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setTo(to.trim());
                msg.setSubject("Entertainment World - " + subject);
                msg.setText(text);
                sender.send(msg);
            } catch (Exception ex) {
                log.debug("Optional email notification skipped for {}: {}", to, ex.getMessage());
            }
        });
    }

    // ==================== AUTHORIZATION & PDF / FILE RESOLVERS ====================

    @Transactional(readOnly = true)
    public FaceRequest requireFaceRequestForUserOrAdmin(Long faceRequestId, UserAccount user, CastingCompany cc) {
        FaceRequest fr = faceRequestRepo.findById(faceRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if (user != null && user.getRole() == UserRole.ADMIN) return fr;
        if (cc != null && Objects.equals(fr.getCastingCompany().getId(), cc.getId())) return fr;
        if (user != null && user.getRole() == UserRole.PRODUCTION_HOUSE) {
            ProductionHouse ph = phVerificationService.requireForUser(user);
            if (Objects.equals(fr.getProductionHouse().getId(), ph.getId())) return fr;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this Face Request.");
    }

    public ArtistProfile requireArtistForUser(UserAccount actorUser) {
        String email = actorUser.getEmail() == null ? "" : actorUser.getEmail().trim();
        return artistRepo.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor profile not found for this account."));
    }

    public List<Long> findArtistIdsForUser(UserAccount actorUser) {
        String email = actorUser.getEmail() == null ? "" : actorUser.getEmail().trim();
        if (email.isEmpty()) return List.of();
        return artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream().map(ArtistProfile::getId).toList();
    }

    // ==================== MAPPERS & UTILITIES ====================

    private String buildTermsSnapshotText(AgreementTemplate tpl, TaxSetting tax, FaceRequest fr) {
        return "Agreement for " + fr.getProjectName() + " (" + fr.getRequestCode() + ") between "
                + fr.getProductionHouse().getCompanyName() + " and " + fr.getCastingCompany().getCompanyName() + ". "
                + "Service Fee: " + ("FIXED".equalsIgnoreCase(tpl.getFeeType()) ? "INR " + fmt(tpl.getFeeValue()) : fmt(tpl.getFeeValue()) + "%")
                + ". Payment due in " + tpl.getPaymentDueDays() + " days; actor payout in " + tax.getActorPayoutDays() + " days. "
                + nonBlank(tpl.getTaxTermsText(), "") + " " + nonBlank(tpl.getCancellationTermsText(), "")
                + " " + nonBlank(tpl.getActorDropoutRule(), "") + " " + nonBlank(tpl.getLatePayoutEscalationRule(), "")
                + " " + nonBlank(tpl.getCustomTermsText(), "");
    }

    public Map<String, Object> toTaxSettingMap(TaxSetting s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("gstRatePercent", s.getGstRatePercent());
        m.put("tdsEnabled", s.isTdsEnabled());
        m.put("tdsRatePercent", s.getTdsRatePercent());
        m.put("tdsNoPanRatePercent", s.getTdsNoPanRatePercent());
        m.put("tdsThresholdInr", s.getTdsThresholdInr());
        m.put("actorPayoutDays", s.getActorPayoutDays());
        m.put("autoConfirmReceiptOnCapture", s.isAutoConfirmReceiptOnCapture());
        m.put("contactReleaseFeeType", s.getContactReleaseFeeType());
        m.put("contactReleaseFeeValue", s.getContactReleaseFeeValue());
        m.put("replacementWindowDays", s.getReplacementWindowDays());
        m.put("refundOrReplacementPolicy", s.getRefundOrReplacementPolicy());
        m.put("refundOnPcCancelAfterRelease", s.isRefundOnPcCancelAfterRelease());
        m.put("defaultOfferExpiryDays", s.getDefaultOfferExpiryDays());
        m.put("offerExpiryReminderHours", s.getOfferExpiryReminderHours());
        m.put("balanceReminderDays", s.getBalanceReminderDays());
        m.put("platformCompanyName", s.getPlatformCompanyName());
        m.put("platformGstin", s.getPlatformGstin());
        m.put("platformPan", s.getPlatformPan());
        m.put("platformState", s.getPlatformState());
        m.put("taxNotice", s.getTaxNotice());
        m.put("updatedBy", s.getUpdatedBy());
        m.put("updatedAt", s.getUpdatedAt() != null ? s.getUpdatedAt().toString() : "");
        return m;
    }

    public Map<String, Object> toTemplateMap(AgreementTemplate t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("templateName", t.getTemplateName());
        m.put("version", t.getVersion());
        m.put("feeType", t.getFeeType());
        m.put("feeValue", t.getFeeValue());
        m.put("paymentDueDays", t.getPaymentDueDays());
        m.put("actorPayoutDays", t.getActorPayoutDays());
        m.put("beforeBookingAdvanceRefundPercent", t.getBeforeBookingAdvanceRefundPercent());
        m.put("beforeBookingServiceFeeRefundPercent", t.getBeforeBookingServiceFeeRefundPercent());
        m.put("afterAcceptActorAdvanceRefundPercent", t.getAfterAcceptActorAdvanceRefundPercent());
        m.put("afterAcceptBalanceRefundPercent", t.getAfterAcceptBalanceRefundPercent());
        m.put("actorDropoutRule", t.getActorDropoutRule());
        m.put("latePayoutEscalationRule", t.getLatePayoutEscalationRule());
        m.put("taxTermsText", t.getTaxTermsText());
        m.put("cancellationTermsText", t.getCancellationTermsText());
        m.put("customTermsText", t.getCustomTermsText());
        m.put("disclaimer", t.getDisclaimer());
        m.put("active", t.isActive());
        m.put("updatedBy", t.getUpdatedBy());
        m.put("updatedAt", t.getUpdatedAt() != null ? t.getUpdatedAt().toString() : "");
        return m;
    }

    public Map<String, Object> toAgreementMap(Agreement a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("agreementCode", a.getAgreementCode());
        m.put("faceRequestId", a.getFaceRequestId());
        m.put("templateName", a.getTemplateName());
        m.put("templateVersion", a.getTemplateVersion());
        m.put("feeType", a.getFeeType());
        m.put("feeValue", a.getFeeValue());
        m.put("paymentDueDays", a.getPaymentDueDays());
        m.put("actorPayoutDays", a.getActorPayoutDays());
        m.put("beforeBookingAdvanceRefundPercent", a.getBeforeBookingAdvanceRefundPercent());
        m.put("beforeBookingServiceFeeRefundPercent", a.getBeforeBookingServiceFeeRefundPercent());
        m.put("afterAcceptActorAdvanceRefundPercent", a.getAfterAcceptActorAdvanceRefundPercent());
        m.put("afterAcceptBalanceRefundPercent", a.getAfterAcceptBalanceRefundPercent());
        m.put("gstRatePercent", a.getGstRatePercent());
        m.put("tdsRatePercent", a.getTdsRatePercent());
        m.put("termsSnapshotText", a.getTermsSnapshotText());
        m.put("disclaimer", a.getDisclaimer());
        m.put("status", a.getStatus());
        m.put("phAccepted", a.isPhAccepted());
        m.put("phAcceptedByName", a.getPhAcceptedByName());
        m.put("phAcceptedAt", a.getPhAcceptedAt() != null ? a.getPhAcceptedAt().toString() : null);
        m.put("ccAccepted", a.isCcAccepted());
        m.put("ccAcceptedByName", a.getCcAcceptedByName());
        m.put("ccAcceptedAt", a.getCcAcceptedAt() != null ? a.getCcAcceptedAt().toString() : null);
        m.put("readOnlyLocked", a.isReadOnlyLocked());
        return m;
    }

    public Map<String, Object> toPaymentRequestMap(PaymentRequest p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("paymentRequestCode", p.getPaymentRequestCode());
        m.put("faceRequestId", p.getFaceRequestId());
        m.put("agreementId", p.getAgreementId());
        m.put("actorAdvancesTotal", p.getActorAdvancesTotal());
        m.put("serviceFeeType", p.getServiceFeeType());
        m.put("serviceFeeRate", p.getServiceFeeRate());
        m.put("serviceFeeAmount", p.getServiceFeeAmount());
        m.put("gstRatePercent", p.getGstRatePercent());
        m.put("gstSupplyType", p.getGstSupplyType());
        m.put("cgstAmount", p.getCgstAmount());
        m.put("sgstAmount", p.getSgstAmount());
        m.put("igstAmount", p.getIgstAmount());
        m.put("gstAmount", p.getGstAmount());
        m.put("estimatedTdsAmount", p.getEstimatedTdsAmount());
        m.put("totalPayableAmount", p.getTotalPayableAmount());
        m.put("dueDate", p.getDueDate() != null ? p.getDueDate().toString() : null);
        m.put("paymentChannel", p.getPaymentChannel());
        m.put("status", p.getStatus());
        m.put("latestRazorpayOrderId", p.getLatestRazorpayOrderId());
        m.put("latestRazorpayPaymentId", p.getLatestRazorpayPaymentId());
        m.put("latestPaymentMethod", p.getLatestPaymentMethod());
        m.put("offlineMethod", p.getOfflineMethod());
        m.put("offlineReferenceNo", p.getOfflineReferenceNo());
        m.put("hasOfflineReceipt", p.getOfflineReceiptPath() != null && !p.getOfflineReceiptPath().isBlank());
        m.put("offlineReceiptFile", p.getOfflineReceiptPath());
        m.put("offlineSubmittedAt", p.getOfflineSubmittedAt() != null ? p.getOfflineSubmittedAt().toString() : null);
        m.put("paidAt", p.getPaidAt() != null ? p.getPaidAt().toString() : null);
        m.put("fundsConfirmed", p.isFundsConfirmed());
        m.put("fundsConfirmedAt", p.getFundsConfirmedAt() != null ? p.getFundsConfirmedAt().toString() : null);
        m.put("fundsConfirmedBy", p.getFundsConfirmedBy());
        m.put("autoConfirmed", p.isAutoConfirmed());
        m.put("actorPayoutDeadlineAt", p.getActorPayoutDeadlineAt() != null ? p.getActorPayoutDeadlineAt().toString() : null);
        m.put("refundedAmount", p.getRefundedAmount());
        m.put("selectedBreakdown", parseListMap(p.getSelectedBreakdownJson()));
        m.put("notes", p.getNotes());
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
        return m;
    }

    public Map<String, Object> toActorPayoutProfileMap(ArtistProfile a, ActorPayoutProfile p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("artistId", a.getId());
        m.put("actorName", a.getFullName());
        m.put("configured", p != null);
        m.put("preferredMode", p != null ? p.getPreferredMode() : "BANK");
        m.put("maskedAccount", p != null ? p.getMaskedAccount() : "");
        m.put("maskedUpi", p != null ? p.getMaskedUpi() : "");
        m.put("maskedPan", p != null ? p.getMaskedPan() : "");
        m.put("hasPan", p != null && p.getMaskedPan() != null && !p.getMaskedPan().isBlank());
        m.put("verified", p != null && p.isVerified());
        m.put("verifiedAt", p != null && p.getVerifiedAt() != null ? p.getVerifiedAt().toString() : null);
        if (p != null) {
            m.put("accountHolderName", cryptoService.decrypt(p.getAccountHolderNameEnc()));
            m.put("bankName", cryptoService.decrypt(p.getBankNameEnc()));
            m.put("ifscCode", cryptoService.decrypt(p.getIfscCodeEnc()));
        }
        return m;
    }

    public Map<String, Object> toActorPaymentMap(ActorPayment a, boolean includeActorViewExtras) {
        ShortlistedProfile sp = shortlistRepo.findById(a.getShortlistedProfileId()).orElse(null);
        PaymentAdvice adv = adviceRepo.findByActorPaymentId(a.getId()).orElse(null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("paymentCode", a.getPaymentCode());
        m.put("faceRequestId", a.getFaceRequestId());
        m.put("paymentRequestId", a.getPaymentRequestId());
        m.put("shortlistedProfileId", a.getShortlistedProfileId());
        m.put("artistId", a.getArtistId());
        m.put("characterId", a.getCharacterId());
        m.put("actorName", a.getActorName());
        m.put("characterName", a.getCharacterName());
        m.put("grossAmount", a.getGrossAmount());
        m.put("tdsApplicable", a.isTdsApplicable());
        m.put("tdsRatePercent", a.getTdsRatePercent());
        m.put("tdsAmount", a.getTdsAmount());
        m.put("netPayableAmount", a.getNetPayableAmount());
        m.put("paidAmount", a.getPaidAmount());
        m.put("paymentMethod", a.getPaymentMethod());
        m.put("paymentDate", a.getPaymentDate() != null ? a.getPaymentDate().toString() : null);
        m.put("referenceId", a.getReferenceId());
        m.put("hasReceipt", a.getEncryptedReceiptPath() != null && !a.getEncryptedReceiptPath().isBlank());
        m.put("receiptFile", a.getEncryptedReceiptPath());
        m.put("status", a.getStatus());
        m.put("dueAt", a.getDueAt() != null ? a.getDueAt().toString() : null);
        long hoursLeft = a.getDueAt() != null ? Duration.between(LocalDateTime.now(), a.getDueAt()).toHours() : 0L;
        m.put("hoursRemaining", hoursLeft);
        m.put("overdue", "OVERDUE".equalsIgnoreCase(a.getStatus()) || ("PENDING".equalsIgnoreCase(a.getStatus()) && hoursLeft < 0));
        m.put("paidAt", a.getPaidAt() != null ? a.getPaidAt().toString() : null);
        m.put("actorConfirmationStatus", a.getActorConfirmationStatus());
        m.put("actorConfirmedAt", a.getActorConfirmedAt() != null ? a.getActorConfirmedAt().toString() : null);
        m.put("actorFeedbackNote", a.getActorFeedbackNote());
        m.put("bookingStatus", sp != null ? sp.getBookingStatus() : "NONE");
        m.put("adviceId", adv != null ? adv.getId() : null);
        m.put("adviceNumber", adv != null ? adv.getAdviceNumber() : null);
        if (includeActorViewExtras) {
            faceRequestRepo.findById(a.getFaceRequestId()).ifPresent(fr -> {
                m.put("projectName", fr.getProjectName());
                m.put("requestCode", fr.getRequestCode());
                m.put("castingCompanyName", fr.getCastingCompany().getCompanyName());
            });
        }
        return m;
    }

    public Map<String, Object> toInvoiceMap(Invoice i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("invoiceNumber", i.getInvoiceNumber());
        m.put("faceRequestId", i.getFaceRequestId());
        m.put("paymentRequestId", i.getPaymentRequestId());
        m.put("castingCompanyName", i.getCastingCompanyName());
        m.put("castingCompanyGstin", i.getCastingCompanyGstin());
        m.put("castingCompanyPan", i.getCastingCompanyPan());
        m.put("productionHouseName", i.getProductionHouseName());
        m.put("productionHouseGstin", i.getProductionHouseGstin());
        m.put("actorAdvancesPassThrough", i.getActorAdvancesPassThrough());
        m.put("serviceFeeAmount", i.getServiceFeeAmount());
        m.put("gstRatePercent", i.getGstRatePercent());
        m.put("gstSupplyType", i.getGstSupplyType());
        m.put("cgstAmount", i.getCgstAmount());
        m.put("sgstAmount", i.getSgstAmount());
        m.put("igstAmount", i.getIgstAmount());
        m.put("gstAmount", i.getGstAmount());
        m.put("totalAmount", i.getTotalAmount());
        m.put("razorpayOrderId", i.getRazorpayOrderId());
        m.put("razorpayPaymentId", i.getRazorpayPaymentId());
        m.put("paymentMethod", i.getPaymentMethod());
        m.put("paymentDate", i.getPaymentDate() != null ? i.getPaymentDate().toString() : null);
        m.put("status", i.getStatus());
        m.put("immutable", i.isImmutable());
        m.put("issuedAt", i.getIssuedAt() != null ? i.getIssuedAt().toString() : "");
        return m;
    }

    public Map<String, Object> toCreditNoteMap(CreditNote c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("creditNoteNumber", c.getCreditNoteNumber());
        m.put("invoiceId", c.getInvoiceId());
        m.put("invoiceNumber", c.getInvoiceNumber());
        m.put("faceRequestId", c.getFaceRequestId());
        m.put("refundId", c.getRefundId());
        m.put("reason", c.getReason());
        m.put("advanceRefundAmount", c.getAdvanceRefundAmount());
        m.put("serviceFeeRefundAmount", c.getServiceFeeRefundAmount());
        m.put("gstRefundAmount", c.getGstRefundAmount());
        m.put("totalCreditAmount", c.getTotalCreditAmount());
        m.put("issuedAt", c.getIssuedAt() != null ? c.getIssuedAt().toString() : "");
        return m;
    }

    public Map<String, Object> toRefundMap(Refund r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("refundCode", r.getRefundCode());
        m.put("faceRequestId", r.getFaceRequestId());
        m.put("paymentRequestId", r.getPaymentRequestId());
        m.put("invoiceId", r.getInvoiceId());
        m.put("refundType", r.getRefundType());
        m.put("channel", r.getChannel());
        m.put("razorpayPaymentId", r.getRazorpayPaymentId());
        m.put("razorpayRefundId", r.getRazorpayRefundId());
        m.put("manualRefundReference", r.getManualRefundReference());
        m.put("refundAmount", r.getRefundAmount());
        m.put("reason", r.getReason());
        m.put("status", r.getStatus());
        m.put("initiatedByRole", r.getInitiatedByRole());
        m.put("initiatedByName", r.getInitiatedByName());
        m.put("processedAt", r.getProcessedAt() != null ? r.getProcessedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toLedgerEntryMap(LedgerEntry e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("entryCode", e.getEntryCode());
        m.put("entryType", e.getEntryType());
        m.put("direction", e.getDirection());
        m.put("grossAmount", e.getGrossAmount());
        m.put("tdsAmount", e.getTdsAmount());
        m.put("gstAmount", e.getGstAmount());
        m.put("netAmount", e.getNetAmount());
        m.put("partyName", e.getPartyName());
        m.put("referenceCode", e.getReferenceCode());
        m.put("reason", e.getReason());
        m.put("createdByRole", e.getCreatedByRole());
        m.put("createdByName", e.getCreatedByName());
        m.put("createdAt", e.getCreatedAt() != null ? e.getCreatedAt().toString() : "");
        return m;
    }

    public Map<String, Object> toDisputeMap(Dispute d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("disputeCode", d.getDisputeCode());
        m.put("faceRequestId", d.getFaceRequestId());
        m.put("paymentRequestId", d.getPaymentRequestId());
        m.put("actorPaymentId", d.getActorPaymentId());
        m.put("disputeType", d.getDisputeType());
        m.put("raisedByRole", d.getRaisedByRole());
        m.put("raisedByName", d.getRaisedByName());
        m.put("subject", d.getSubject());
        m.put("description", d.getDescription());
        m.put("status", d.getStatus());
        m.put("messages", parseListMap(d.getMessagesJson()));
        m.put("resolutionNote", d.getResolutionNote());
        m.put("resolvedByName", d.getResolvedByName());
        m.put("resolvedAt", d.getResolvedAt() != null ? d.getResolvedAt().toString() : null);
        m.put("createdAt", d.getCreatedAt() != null ? d.getCreatedAt().toString() : "");
        return m;
    }

    public Map<String, Object> toActivityLogMap(ActivityLog a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("faceRequestId", a.getFaceRequestId());
        m.put("paymentRequestId", a.getPaymentRequestId());
        m.put("actorRole", a.getActorRole());
        m.put("actorName", a.getActorName());
        m.put("actionType", a.getActionType());
        m.put("summary", a.getSummary());
        m.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> buildTxRow(
            String txKey, String transactionRef, String txType, LocalDateTime dt,
            FaceRequest fr, PaymentRequest pr, String orderId, String paymentOrRefundId,
            String method, BigDecimal amount, String status, Invoice inv, CreditNote cn, String note
    ) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("txKey", txKey);
        r.put("transactionRef", transactionRef);
        r.put("transactionType", txType);
        r.put("_sortDateTime", dt);
        r.put("dateTime", dt != null ? dt.toString() : "");
        r.put("faceRequestId", fr.getId());
        r.put("requestCode", fr.getRequestCode());
        r.put("projectName", fr.getProjectName());
        r.put("castingCompanyId", fr.getCastingCompany().getId());
        r.put("castingCompanyName", fr.getCastingCompany().getCompanyName());
        r.put("paymentRequestId", pr != null ? pr.getId() : null);
        r.put("razorpayOrderId", nvl(orderId));
        r.put("razorpayPaymentId", nvl(paymentOrRefundId));
        r.put("paymentMethod", method);
        r.put("amount", amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        r.put("status", status);
        r.put("invoiceId", inv != null ? inv.getId() : null);
        r.put("invoiceNumber", inv != null ? inv.getInvoiceNumber() : null);
        r.put("creditNoteId", cn != null ? cn.getId() : null);
        r.put("creditNoteNumber", cn != null ? cn.getCreditNoteNumber() : null);
        r.put("note", nvl(note));
        return r;
    }

    private int compareTxRows(Map<String, Object> a, Map<String, Object> b, String sortBy, String sortDir) {
        boolean asc = "asc".equalsIgnoreCase(sortDir);
        int cmp;
        if ("amount".equalsIgnoreCase(sortBy)) {
            cmp = ((BigDecimal) a.get("amount")).compareTo((BigDecimal) b.get("amount"));
        } else if ("status".equalsIgnoreCase(sortBy)) {
            cmp = String.valueOf(a.get("status")).compareToIgnoreCase(String.valueOf(b.get("status")));
        } else {
            LocalDateTime da = (LocalDateTime) a.get("_sortDateTime");
            LocalDateTime db = (LocalDateTime) b.get("_sortDateTime");
            cmp = Comparator.nullsFirst(LocalDateTime::compareTo).compare(da, db);
        }
        return asc ? cmp : -cmp;
    }

    private static String mapTxDisplayStatus(String rzpStatus, String prStatus) {
        String r = upper(rzpStatus);
        String p = upper(prStatus);
        if ("REFUNDED".equals(r) || "REFUNDED".equals(p)) return "REFUNDED";
        if ("PARTIALLY_REFUNDED".equals(r) || "PARTIALLY_REFUNDED".equals(p)) return "PARTIALLY_REFUNDED";
        if ("PAID".equals(r)) return "PAID";
        if ("FAILED".equals(r) || "SIGNATURE_MISMATCH".equals(r)) return "FAILED";
        return "CREATED";
    }

    private Map<Long, BigDecimal> parseAdvanceOverrides(Object raw) {
        Map<Long, BigDecimal> map = new LinkedHashMap<>();
        if (raw instanceof Map<?, ?> rawMap) {
            rawMap.forEach((k, v) -> {
                Long id = parseLongOrNull(k);
                BigDecimal val = parseDecimalOrNull(v);
                if (id != null && val != null && val.compareTo(BigDecimal.ZERO) > 0) map.put(id, val);
            });
        } else if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Long id = parseLongOrNull(m.get("shortlistedProfileId"));
                    BigDecimal val = parseDecimalOrNull(m.get("advanceAmount"));
                    if (id != null && val != null && val.compareTo(BigDecimal.ZERO) > 0) map.put(id, val);
                }
            }
        }
        return map;
    }

    private String resolveKeyId() {
        return firstNonBlank(environment.getProperty("RAZORPAY_KEY_ID"), environment.getProperty("razorpay.key.id"));
    }

    private String resolveKeySecret() {
        return firstNonBlank(environment.getProperty("RAZORPAY_KEY_SECRET"), environment.getProperty("razorpay.key.secret"));
    }

    private static boolean isSameState(String s1, String s2) {
        if (s1 == null || s1.isBlank() || s2 == null || s2.isBlank()) return false;
        return s1.trim().equalsIgnoreCase(s2.trim());
    }

    private List<Map<String, Object>> parseListMap(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try { return JSON.readValue(json, LIST_MAP_TYPE); } catch (Exception ex) { return new ArrayList<>(); }
    }

    private String writeJson(Object o) {
        try { return JSON.writeValueAsString(o); } catch (Exception ex) { return "[]"; }
    }

    private static BigDecimal reqNonNeg(Object v, String label) {
        BigDecimal d = parseDecimalOrNull(v);
        if (d == null || d.compareTo(BigDecimal.ZERO) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " must be >= 0.");
        }
        return d.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal reqPos(Object v, String label) {
        BigDecimal d = parseDecimalOrNull(v);
        if (d == null || d.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " must be greater than zero.");
        }
        return d.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal clampPct(Object v) {
        BigDecimal d = reqNonNeg(v, "Percentage");
        return d.compareTo(HUNDRED) > 0 ? HUNDRED : d;
    }

    private static BigDecimal parseDecimalOrNull(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try { return new BigDecimal(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }

    private static Long parseLongOrNull(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try { return Long.parseLong(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }

    private static int parseInt(Object v, int fallback) {
        if (v == null || String.valueOf(v).isBlank()) return fallback;
        try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception e) { return fallback; }
    }

    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.trim()); } catch (Exception e) { return null; }
    }

    private static String reqStr(String v, String msg) {
        if (v == null || v.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
        return v.trim();
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String nvl(String s) { return s == null ? "" : s; }
    private static String nonBlank(String s, String fallback) { return (s != null && !s.isBlank()) ? s : (fallback == null ? "" : fallback); }
    private static String firstNonBlank(String a, String b) { return (a != null && !a.isBlank()) ? a.trim() : ((b != null && !b.isBlank()) ? b.trim() : ""); }
    private static String trimOrNull(String s) { return (s == null || s.isBlank()) ? null : s.trim(); }
    private static String upper(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }
    private static String upperOrNull(Object o) { String s = trimOrNull(str(o)); return s == null ? null : s.toUpperCase(Locale.ROOT); }
    private static String truncate(String s, int max) { return s == null ? "" : (s.length() <= max ? s : s.substring(0, max)); }
    private static String fmt(BigDecimal bd) { return (bd == null ? BigDecimal.ZERO : bd).setScale(2, RoundingMode.HALF_UP).toPlainString(); }

    private record TdsComputation(boolean applicable, BigDecimal ratePercent, BigDecimal tdsAmount, BigDecimal netAmount) {}
}
