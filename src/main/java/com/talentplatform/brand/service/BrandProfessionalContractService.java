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
        if (hire == null || !Boolean.TRUE.equals(hire.isContractRequired())) return null;
        if (hire.getContractId() != null) return hire.getContractId();
        if (hire.getBrandId() == null || hire.getTalentId() == null) return null;

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("partyType", "PROFESSIONAL");
        body.put("talentId", hire.getTalentId());
        body.put("title", hire.getProjectName() + " — Collaboration Agreement");
        body.put("templateType", "BRAND_COLLABORATION");
        body.put("scopeOfWork", hire.getMessage() != null && !hire.getMessage().isBlank()
                ? hire.getMessage()
                : "Collaboration scope and deliverables as agreed in Invitation #" + hire.getId());
        body.put("deliverables", hire.getDeliverables() != null ? hire.getDeliverables() : "");
        body.put("paymentAmount", hire.getAgreedBudget());
        body.put("paymentMilestones", hire.getPaymentTerms() != null ? hire.getPaymentTerms() : "ESCROW_MILESTONE");
        body.put("requiresPhysicalShipment", hire.isRequiresPhysicalShipment());
        Map<String, Object> created = createOrSave(hire.getBrandId(), body, true);
        Object idObj = created.get("id");
        if (idObj instanceof Number n) return n.longValue();
        return idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;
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
                saved.getBrandName() + " countersigned \"" + saved.getTitle() + "\". Status is now Active.",
                "CONTRACT_ACTIVE");
        syncContractAvailability(saved);
        return toDto(saved);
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
        return userRepo.findByEmailAndRole(email.trim(), UserRole.ACTOR);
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
