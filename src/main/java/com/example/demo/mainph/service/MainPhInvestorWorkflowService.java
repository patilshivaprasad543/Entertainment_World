package com.example.demo.mainph.service;

import com.example.demo.mainph.entity.*;
import com.example.demo.mainph.repository.*;
import com.example.demo.model.InvestorProfile;
import com.example.demo.model.ProductionHouse;
import com.example.demo.model.ProductionProject;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.InvestorProfileRepository;
import com.example.demo.repository.ProductionProjectRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.MainProductionHouseService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class MainPhInvestorWorkflowService {

    public static final String DEFAULT_TEMPLATE_BODY = """
            FILM CO-INVESTMENT AGREEMENT (DRAFT FOR LAWYER REVIEW — NO GUARANTEED RETURNS)
            1. Parties: Main Production House ("Producer") and Investor.
            2. Movie: Title, genre, language, and production scope.
            3. Budget: Approved total estimated movie budget.
            4. Investment Amount: Exact committed contribution amount.
            5. Payment Dates: Scheduled bank transfer milestones.
            6. Use of Funds: Strictly for approved movie production costs.
            7. Rights: Producer retains creative, production, and distribution control unless agreed otherwise.
            8. Income Sources: Theatrical, OTT, satellite, music, and ancillary receipts.
            9. Deductions: Approved distribution, marketing, and platform fees.
            10. Repayment Order: Deductions first, then recoupment and profit/loss settlement per formula.
            11. Profit Share: On net profit (> 0), payout = investment + profit x investor pool % x (investment / budget).
            12. Loss: On loss/break-even (<= 0), payout = max(0, receipts - deductions) x (investment / budget).
            13. Extra Cost: Producer bears extra cost overruns unless a signed amendment states otherwise.
            14. Delays: Force majeure and production delay notice rules.
            15. Accounts and Audit: Transparent ledger of income, deductions, and audit rights.
            16. Cancellation: Termination and refund rules if project is shelved prior to shooting.
            17. Tax: Applicable TDS/GST and tax responsibilities.
            18. Disputes: Governing law, arbitration, and jurisdiction.
            DISCLAIMER: Film investments carry substantial risk. Returns are NOT guaranteed.
            """;

    private final MainProductionHouseService mainPhService;
    private final ProductionProjectRepository projectRepo;
    private final InvestorProfileRepository investorProfileRepo;
    private final UserAccountRepository userRepo;
    private final MainPhInvestorDealRepository dealRepo;
    private final MainPhPrivateOfferRepository offerRepo;
    private final MainPhAgreementTemplateRepository templateRepo;
    private final MainPhAgreementVersionRepository versionRepo;
    private final MainPhSignatureRepository signatureRepo;
    private final MainPhBankPaymentRepository paymentRepo;
    private final MainPhLedgerEntryRepository ledgerRepo;
    private final MainPhPayoutRepository payoutRepo;
    private final MainPhDealMessageRepository msgRepo;
    private final MainPhDealNotificationRepository notifRepo;
    private final MainPhDealAuditLogRepository auditRepo;
    private final ESignatureProvider eSignatureProvider;
    private final PrivateInvestorFileStorage fileStorage;

    public MainPhInvestorWorkflowService(
            MainProductionHouseService mainPhService,
            ProductionProjectRepository projectRepo,
            InvestorProfileRepository investorProfileRepo,
            UserAccountRepository userRepo,
            MainPhInvestorDealRepository dealRepo,
            MainPhPrivateOfferRepository offerRepo,
            MainPhAgreementTemplateRepository templateRepo,
            MainPhAgreementVersionRepository versionRepo,
            MainPhSignatureRepository signatureRepo,
            MainPhBankPaymentRepository paymentRepo,
            MainPhLedgerEntryRepository ledgerRepo,
            MainPhPayoutRepository payoutRepo,
            MainPhDealMessageRepository msgRepo,
            MainPhDealNotificationRepository notifRepo,
            MainPhDealAuditLogRepository auditRepo,
            ESignatureProvider eSignatureProvider,
            PrivateInvestorFileStorage fileStorage
    ) {
        this.mainPhService = mainPhService;
        this.projectRepo = projectRepo;
        this.investorProfileRepo = investorProfileRepo;
        this.userRepo = userRepo;
        this.dealRepo = dealRepo;
        this.offerRepo = offerRepo;
        this.templateRepo = templateRepo;
        this.versionRepo = versionRepo;
        this.signatureRepo = signatureRepo;
        this.paymentRepo = paymentRepo;
        this.ledgerRepo = ledgerRepo;
        this.payoutRepo = payoutRepo;
        this.msgRepo = msgRepo;
        this.notifRepo = notifRepo;
        this.auditRepo = auditRepo;
        this.eSignatureProvider = eSignatureProvider;
        this.fileStorage = fileStorage;
    }

    // ==================== KYC & FUNDING CAP HELPERS ====================

    private void requireKycApproved(UserAccount investor) {
        InvestorProfile ip = investorProfileRepo.findByUserAccountId(investor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Investor profile not found. Complete KYC approval before investing."));
        boolean approved = "APPROVED".equalsIgnoreCase(ip.getKycStatus()) || ip.isVerified();
        if (!approved) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "KYC approval is required before starting an investment request.");
        }
    }

    public BigDecimal getRemainingNeeded(ProductionProject proj) {
        BigDecimal budget = proj.getFundingGoal() != null && proj.getFundingGoal().compareTo(BigDecimal.ZERO) > 0
                ? proj.getFundingGoal()
                : nonNull(proj.getTotalEstimatedBudget());
        BigDecimal reserved = dealRepo.findByProductionProjectIdAndStatusIn(proj.getId(), MainPhDealStatus.FUNDS_RESERVING)
                .stream()
                .map(d -> d.getAgreedInvestmentAmount() != null ? d.getAgreedInvestmentAmount() : nonNull(d.getRequestedAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = budget.subtract(reserved);
        return remaining.compareTo(BigDecimal.ZERO) > 0 ? remaining : BigDecimal.ZERO;
    }

    private void assertWithinRemainingCap(ProductionProject proj, BigDecimal amount, Long excludeDealId) {
        BigDecimal budget = proj.getFundingGoal() != null && proj.getFundingGoal().compareTo(BigDecimal.ZERO) > 0
                ? proj.getFundingGoal()
                : nonNull(proj.getTotalEstimatedBudget());
        BigDecimal reserved = dealRepo.findByProductionProjectIdAndStatusIn(proj.getId(), MainPhDealStatus.FUNDS_RESERVING)
                .stream()
                .filter(d -> excludeDealId == null || !excludeDealId.equals(d.getId()))
                .map(d -> d.getAgreedInvestmentAmount() != null ? d.getAgreedInvestmentAmount() : nonNull(d.getRequestedAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = budget.subtract(reserved);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) remaining = BigDecimal.ZERO;
        if (amount.compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Requested amount (" + amount + ") exceeds remaining amount needed (" + remaining + ") for this movie.");
        }
    }

    // ==================== OPEN MOVIES (MAIN PH ONLY) ====================

    public List<Map<String, Object>> listOpenMainPhMovies() {
        ProductionHouse mainPh = mainPhService.requireMainProductionHouse();
        return projectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(mainPh.getId()).stream()
                .filter(ProductionProject::isOpenForInvestment)
                .map(p -> toMovieMap(p, mainPh))
                .toList();
    }

    @Transactional
    public Map<String, Object> toggleMovieOpenForInvestment(UserAccount admin, Long projectId, boolean open, BigDecimal fundingGoal) {
        ProductionHouse mainPh = mainPhService.ensureMainProductionHouse(admin);
        ProductionProject p = projectRepo.findByIdAndProductionHouseId(projectId, mainPh.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Main PH movie not found."));
        p.setOpenForInvestment(open);
        if (fundingGoal != null && fundingGoal.compareTo(BigDecimal.ZERO) > 0) {
            p.setFundingGoal(fundingGoal);
        }
        p.setUpdatedAt(LocalDateTime.now());
        return toMovieMap(projectRepo.save(p), mainPh);
    }

    // ==================== WAY A: POSTED MOVIE REQUEST ====================

    @Transactional
    public Map<String, Object> createPostedMovieRequest(UserAccount investor, Long projectId, BigDecimal amount, String message) {
        requireKycApproved(investor);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Investment amount must be greater than zero.");
        }
        ProductionHouse mainPh = mainPhService.requireMainProductionHouse();
        ProductionProject proj = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie project not found."));
        if (!mainPh.getId().equals(proj.getProductionHouse().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Investors can only invest in Main Production House movies.");
        }
        if (!proj.isOpenForInvestment()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This movie is not open for investment.");
        }
        assertWithinRemainingCap(proj, amount, null);

        MainPhInvestorDeal d = new MainPhInvestorDeal();
        d.setDealCode("MPH-" + System.currentTimeMillis());
        d.setProductionHouseId(mainPh.getId());
        d.setProductionProjectId(proj.getId());
        d.setInvestorUserId(investor.getId());
        d.setFlowType("POSTED_MOVIE");
        d.setStatus(MainPhDealStatus.REQUESTED);
        d.setRequestedAmount(amount);
        d.setMovieBudgetSnapshot(proj.getTotalEstimatedBudget());
        d.setInvestorMessage(trimTo(message, 2000));
        d = dealRepo.save(d);

        logAudit(d, investor, "REQUEST_CREATED_POSTED_MOVIE", null, MainPhDealStatus.REQUESTED, "Requested " + amount);
        notifyUser(mainPh.getUserAccount().getId(), d.getId(), "New Posted-Movie Investment Request",
                investor.getFullName() + " requested " + amount + " for " + proj.getProjectTitle());
        return toDealSummary(d);
    }

    // ==================== WAY B: REQUIREMENT-FIRST REQUEST ====================

    @Transactional
    public Map<String, Object> createRequirementRequest(UserAccount investor, Map<String, Object> body) {
        requireKycApproved(investor);
        BigDecimal amount = dec(body.get("amount"));
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Investment amount must be greater than zero.");
        }
        ProductionHouse mainPh = mainPhService.requireMainProductionHouse();

        MainPhInvestorDeal d = new MainPhInvestorDeal();
        d.setDealCode("MPH-REQ-" + System.currentTimeMillis());
        d.setProductionHouseId(mainPh.getId());
        d.setInvestorUserId(investor.getId());
        d.setFlowType("REQUIREMENT_FIRST");
        d.setStatus(MainPhDealStatus.REQUESTED);
        d.setRequestedAmount(amount);
        d.setReqMovieType(trimTo(body.get("movieType"), 80));
        d.setReqLanguage(trimTo(body.get("language"), 80));
        d.setReqBudgetMin(decOrNull(body.get("budgetMin")));
        d.setReqBudgetMax(decOrNull(body.get("budgetMax")));
        d.setReqTimeline(trimTo(body.get("timeline"), 120));
        d.setReqProfitExpectation(trimTo(body.get("profitExpectation"), 500));
        d.setInvestorMessage(trimTo(body.get("message"), 2000));
        d = dealRepo.save(d);

        logAudit(d, investor, "REQUEST_CREATED_REQUIREMENT", null, MainPhDealStatus.REQUESTED, "Requirement-first request for " + amount);
        notifyUser(mainPh.getUserAccount().getId(), d.getId(), "New Requirement-First Investment Request",
                investor.getFullName() + " submitted investment criteria for " + amount);
        return toDealSummary(d);
    }

    @Transactional
    public Map<String, Object> sendPrivateOffer(UserAccount admin, Long dealId, Long projectId, BigDecimal amount, BigDecimal poolPercent, String notes) {
        MainPhInvestorDeal d = requireDealForAdmin(dealId);
        if (d.getStatus() != MainPhDealStatus.REQUESTED && d.getStatus() != MainPhDealStatus.CHANGES_REQUESTED && d.getStatus() != MainPhDealStatus.OFFER_SENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot send a private offer in status " + d.getStatus());
        }
        ProductionProject proj = projectRepo.findByIdAndProductionHouseId(projectId, d.getProductionHouseId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Main PH movie not found."));
        BigDecimal offered = amount != null && amount.compareTo(BigDecimal.ZERO) > 0 ? amount : d.getRequestedAmount();
        assertWithinRemainingCap(proj, offered, d.getId());

        MainPhPrivateOffer offer = new MainPhPrivateOffer();
        offer.setDealId(d.getId());
        offer.setProductionProjectId(proj.getId());
        offer.setOfferedAmount(offered);
        offer.setInvestorPoolPercent(poolPercent != null ? poolPercent : new BigDecimal("50.00"));
        offer.setOfferNotes(trimTo(notes, 2000));
        offer.setStatus("SENT");
        offerRepo.save(offer);

        MainPhDealStatus prev = d.getStatus();
        d.setStatus(MainPhDealStatus.OFFER_SENT);
        d.setProductionProjectId(proj.getId());
        d.setMovieBudgetSnapshot(proj.getTotalEstimatedBudget());
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);

        logAudit(d, admin, "PRIVATE_OFFER_SENT", prev, MainPhDealStatus.OFFER_SENT, "Offered movie " + proj.getProjectTitle() + " for " + offered);
        notifyUser(d.getInvestorUserId(), d.getId(), "Private Movie Offer Received",
                "Main PH sent a private offer for " + proj.getProjectTitle());
        return toDealDetail(d);
    }

    @Transactional
    public Map<String, Object> respondToPrivateOffer(UserAccount investor, Long dealId, Long offerId, String action, String note) {
        MainPhInvestorDeal d = requireDealForInvestor(dealId, investor);
        MainPhPrivateOffer offer = offerRepo.findById(offerId)
                .filter(o -> o.getDealId().equals(d.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found."));
        String act = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        MainPhDealStatus prev = d.getStatus();

        if ("ACCEPT".equals(act)) {
            ProductionProject proj = projectRepo.findById(offer.getProductionProjectId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found."));
            assertWithinRemainingCap(proj, offer.getOfferedAmount(), d.getId());
            offer.setStatus("ACCEPTED");
            d.setProductionProjectId(proj.getId());
            d.setAgreedInvestmentAmount(offer.getOfferedAmount());
            d.setMovieBudgetSnapshot(proj.getTotalEstimatedBudget());
            d.setInvestorPoolPercent(offer.getInvestorPoolPercent());
            d.setStatus(MainPhDealStatus.ADMIN_APPROVED);
        } else if ("CHANGES_REQUESTED".equals(act) || "REQUEST_CHANGES".equals(act)) {
            offer.setStatus("CHANGES_REQUESTED");
            d.setStatus(MainPhDealStatus.CHANGES_REQUESTED);
        } else if ("REJECT".equals(act)) {
            offer.setStatus("REJECTED");
            d.setStatus(MainPhDealStatus.REJECTED);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT, REJECT, or CHANGES_REQUESTED");
        }
        offer.setInvestorResponseNote(trimTo(note, 1000));
        offer.setRespondedAt(LocalDateTime.now());
        offerRepo.save(offer);
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);

        logAudit(d, investor, "OFFER_" + offer.getStatus(), prev, d.getStatus(), note);
        return toDealDetail(d);
    }

    // ==================== STRICT STATE TRANSITIONS ====================

    @Transactional
    public Map<String, Object> adminApprove(UserAccount admin, Long dealId, BigDecimal approvedAmount, BigDecimal poolPercent, String note) {
        MainPhInvestorDeal d = requireDealForAdmin(dealId);
        transition(d, MainPhDealStatus.ADMIN_APPROVED);
        BigDecimal amt = approvedAmount != null && approvedAmount.compareTo(BigDecimal.ZERO) > 0 ? approvedAmount : d.getRequestedAmount();
        if (d.getProductionProjectId() != null) {
            ProductionProject proj = projectRepo.findById(d.getProductionProjectId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found."));
            assertWithinRemainingCap(proj, amt, d.getId());
            d.setMovieBudgetSnapshot(proj.getTotalEstimatedBudget());
        }
        d.setAgreedInvestmentAmount(amt);
        if (poolPercent != null) d.setInvestorPoolPercent(poolPercent);
        d.setAdminNote(trimTo(note, 1500));
        d.setStatus(MainPhDealStatus.ADMIN_APPROVED);
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);
        logAudit(d, admin, "ADMIN_APPROVED", MainPhDealStatus.REQUESTED, MainPhDealStatus.ADMIN_APPROVED, "Approved " + amt);
        notifyUser(d.getInvestorUserId(), d.getId(), "Investment Request Approved", "Approved for " + amt + ". Next step: Negotiation.");
        return toDealDetail(d);
    }

    @Transactional
    public Map<String, Object> advanceStatus(UserAccount actor, Long dealId, MainPhDealStatus target, String note) {
        MainPhInvestorDeal d = actor.getRole() == com.example.demo.model.UserRole.ADMIN
                ? requireDealForAdmin(dealId)
                : requireDealForInvestor(dealId, actor);

        // Role enforcement per target step
        if (EnumSet.of(MainPhDealStatus.PAYMENT_VERIFIED, MainPhDealStatus.PRE_PRODUCTION,
                MainPhDealStatus.SHOOTING, MainPhDealStatus.POST_PRODUCTION, MainPhDealStatus.RELEASED,
                MainPhDealStatus.STATEMENTS_READY, MainPhDealStatus.PAYOUT_RECORDED, MainPhDealStatus.CLOSED,
                MainPhDealStatus.REJECTED).contains(target) && actor.getRole() != com.example.demo.model.UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Admin (Main PH) can perform transition to " + target);
        }
        if (target == MainPhDealStatus.AGREEMENT_SIGNED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Use the e-signature endpoint so both parties sign the same approved version.");
        }
        if (target == MainPhDealStatus.PAYMENT_SUBMITTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Use the bank payment upload endpoint.");
        }
        if (target == MainPhDealStatus.PAYOUT_RECORDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Use the payout recording endpoint.");
        }
        if (target == MainPhDealStatus.PAYOUT_CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Use the payout confirmation endpoint.");
        }

        MainPhDealStatus prev = d.getStatus();
        transition(d, target);
        d.setStatus(target);
        d.setUpdatedAt(LocalDateTime.now());
        if (target == MainPhDealStatus.CLOSED) d.setClosedAt(LocalDateTime.now());
        dealRepo.save(d);
        logAudit(d, actor, "STATUS_CHANGED", prev, target, note);
        return toDealDetail(d);
    }

    private void transition(MainPhInvestorDeal d, MainPhDealStatus target) {
        if (!d.getStatus().canTransitionTo(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Invalid step transition from " + d.getStatus() + " to " + target + ". Steps cannot be skipped.");
        }
    }

    // ==================== AGREEMENT TEMPLATE, VERSIONS & E-SIGNATURE ====================

    public MainPhAgreementTemplate getActiveTemplate() {
        return templateRepo.findFirstByActiveTrueOrderByUpdatedAtDescIdDesc().orElseGet(() -> {
            MainPhAgreementTemplate t = new MainPhAgreementTemplate();
            t.setTitle("Standard Film Co-Investment Agreement");
            t.setTemplateBody(DEFAULT_TEMPLATE_BODY);
            t.setActive(true);
            t.setUpdatedBy("SYSTEM");
            t.setUpdatedAt(LocalDateTime.now());
            return templateRepo.save(t);
        });
    }

    @Transactional
    public MainPhAgreementTemplate updateTemplate(UserAccount admin, String title, String body) {
        MainPhAgreementTemplate t = getActiveTemplate();
        if (title != null && !title.isBlank()) t.setTitle(title.trim());
        if (body != null && !body.isBlank()) t.setTemplateBody(body);
        t.setUpdatedBy(admin.getEmail());
        t.setUpdatedAt(LocalDateTime.now());
        return templateRepo.save(t);
    }

    @Transactional
    public MainPhAgreementVersion createAgreementVersion(UserAccount admin, Long dealId, Map<String, Object> body) {
        MainPhInvestorDeal d = requireDealForAdmin(dealId);
        // Signed copies cannot be edited!
        versionRepo.findTopByDealIdOrderByVersionNumberDesc(dealId).ifPresent(latest -> {
            if (latest.isSigned()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Signed agreement copies cannot be edited.");
            }
        });
        if (d.getStatus() == MainPhDealStatus.NEGOTIATION) {
            d.setStatus(MainPhDealStatus.AGREEMENT_DRAFT);
            d.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(d);
            logAudit(d, admin, "STATUS_CHANGED", MainPhDealStatus.NEGOTIATION, MainPhDealStatus.AGREEMENT_DRAFT, "Agreement draft created");
        } else if (d.getStatus() != MainPhDealStatus.AGREEMENT_DRAFT && d.getStatus() != MainPhDealStatus.CHANGES_REQUESTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Agreement draft can only be created during NEGOTIATION or AGREEMENT_DRAFT (current: " + d.getStatus() + ").");
        }
        int nextVer = versionRepo.findTopByDealIdOrderByVersionNumberDesc(dealId).map(v -> v.getVersionNumber() + 1).orElse(1);
        String content = body.get("contentBody") != null && !String.valueOf(body.get("contentBody")).isBlank()
                ? String.valueOf(body.get("contentBody"))
                : getActiveTemplate().getTemplateBody();

        MainPhAgreementVersion v = new MainPhAgreementVersion();
        v.setDealId(d.getId());
        v.setVersionNumber(nextVer);
        v.setTitle(body.get("title") != null ? String.valueOf(body.get("title")).trim() : "Agreement v" + nextVer);
        v.setContentBody(content);
        v.setMovieBudget(decOrDefault(body.get("movieBudget"), d.getMovieBudgetSnapshot()));
        v.setInvestmentAmount(decOrDefault(body.get("investmentAmount"), d.getAgreedInvestmentAmount()));
        v.setInvestorPoolPercent(decOrDefault(body.get("investorPoolPercent"), d.getInvestorPoolPercent()));
        v.setPaymentDates(trimTo(body.get("paymentDates"), 300));
        v.setSha256Hash(sha256(content));
        v.setCreatedBy(admin.getEmail());
        v = versionRepo.save(v);

        d.setStatus(MainPhDealStatus.AGREEMENT_DRAFT);
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);
        logAudit(d, admin, "AGREEMENT_VERSION_CREATED", null, d.getStatus(), "Created v" + nextVer);
        return v;
    }

    @Transactional
    public MainPhAgreementVersion approveAgreementVersion(UserAccount actor, Long dealId, int versionNumber) {
        boolean isAdmin = actor.getRole() == com.example.demo.model.UserRole.ADMIN;
        MainPhInvestorDeal d = isAdmin ? requireDealForAdmin(dealId) : requireDealForInvestor(dealId, actor);
        MainPhAgreementVersion v = versionRepo.findByDealIdAndVersionNumber(dealId, versionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement version not found."));
        if (v.isSigned()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Version is already signed.");
        }
        if (isAdmin) {
            v.setAdminApproved(true);
            v.setAdminApprovedAt(LocalDateTime.now());
        } else {
            v.setInvestorApproved(true);
            v.setInvestorApprovedAt(LocalDateTime.now());
        }
        v = versionRepo.save(v);
        logAudit(d, actor, "AGREEMENT_VERSION_APPROVED", null, d.getStatus(), actor.getRole() + " approved v" + versionNumber);
        return v;
    }

    @Transactional
    public Map<String, Object> signAgreementVersion(UserAccount actor, Long dealId, int versionNumber) {
        boolean isAdmin = actor.getRole() == com.example.demo.model.UserRole.ADMIN;
        MainPhInvestorDeal d = isAdmin ? requireDealForAdmin(dealId) : requireDealForInvestor(dealId, actor);
        MainPhAgreementVersion v = versionRepo.findByDealIdAndVersionNumber(dealId, versionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement version not found."));
        if (!v.isAdminApproved() || !v.isInvestorApproved()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Both Admin and Investor must approve version v" + versionNumber + " before signing.");
        }
        String role = isAdmin ? "ADMIN" : "INVESTOR";
        if (signatureRepo.existsByAgreementVersionIdAndSignerRole(v.getId(), role)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, role + " has already signed this version.");
        }
        ESignatureProvider.SignatureResult res = eSignatureProvider.sign(d.getId(), versionNumber, actor.getId(), role, v.getSha256Hash());
        MainPhSignature sig = new MainPhSignature();
        sig.setDealId(d.getId());
        sig.setAgreementVersionId(v.getId());
        sig.setSignerUserId(actor.getId());
        sig.setSignerRole(role);
        sig.setSignerName(actor.getFullName());
        sig.setProviderName(res.providerName());
        sig.setProviderReferenceId(res.referenceId());
        sig.setDocumentHash(res.documentHash());
        sig.setSignedAt(LocalDateTime.now());
        signatureRepo.save(sig);

        boolean adminSigned = signatureRepo.existsByAgreementVersionIdAndSignerRole(v.getId(), "ADMIN");
        boolean invSigned = signatureRepo.existsByAgreementVersionIdAndSignerRole(v.getId(), "INVESTOR");
        if (adminSigned && invSigned) {
            v.setSigned(true);
            v.setSignedAt(LocalDateTime.now());
            versionRepo.save(v);
            MainPhDealStatus prev = d.getStatus();
            d.setStatus(MainPhDealStatus.AGREEMENT_SIGNED);
            d.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(d);
            logAudit(d, actor, "AGREEMENT_FULLY_SIGNED", prev, MainPhDealStatus.AGREEMENT_SIGNED, "Both parties signed v" + versionNumber);
        } else {
            logAudit(d, actor, "AGREEMENT_SIGNED_BY_" + role, null, d.getStatus(), "Ref: " + res.referenceId());
        }
        return toDealDetail(d);
    }

    // ==================== BANK PAYMENTS (PRIVATE PROOF STORAGE) ====================

    @Transactional
    public Map<String, Object> submitBankPayment(UserAccount investor, Long dealId, BigDecimal amount, String utr, MultipartFile proofFile) {
        MainPhInvestorDeal d = requireDealForInvestor(dealId, investor);
        transition(d, MainPhDealStatus.PAYMENT_SUBMITTED);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be greater than zero.");
        }
        String key = (proofFile != null && !proofFile.isEmpty()) ? fileStorage.store(proofFile, d.getId()) : null;

        MainPhBankPayment pay = new MainPhBankPayment();
        pay.setDealId(d.getId());
        pay.setInvestorUserId(investor.getId());
        pay.setAmount(amount);
        pay.setBankReferenceUtr(trimTo(utr, 120));
        pay.setPaymentDate(LocalDate.now());
        pay.setProofStorageKey(key);
        pay.setProofFileName(proofFile != null ? proofFile.getOriginalFilename() : null);
        pay.setProofContentType(proofFile != null ? proofFile.getContentType() : null);
        pay.setStatus("SUBMITTED");
        paymentRepo.save(pay);

        MainPhDealStatus prev = d.getStatus();
        d.setStatus(MainPhDealStatus.PAYMENT_SUBMITTED);
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);
        logAudit(d, investor, "PAYMENT_SUBMITTED", prev, MainPhDealStatus.PAYMENT_SUBMITTED, "UTR: " + utr + ", Amount: " + amount);
        return toDealDetail(d);
    }

    @Transactional
    public Map<String, Object> verifyBankPayment(UserAccount admin, Long dealId, Long paymentId, boolean verified, String note) {
        MainPhInvestorDeal d = requireDealForAdmin(dealId);
        MainPhBankPayment pay = paymentRepo.findById(paymentId)
                .filter(p -> p.getDealId().equals(d.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
        MainPhDealStatus prev = d.getStatus();
        if (verified) {
            transition(d, MainPhDealStatus.PAYMENT_VERIFIED);
            pay.setStatus("VERIFIED");
            pay.setVerifiedAt(LocalDateTime.now());
            d.setStatus(MainPhDealStatus.PAYMENT_VERIFIED);
        } else {
            pay.setStatus("REJECTED");
            d.setStatus(MainPhDealStatus.AGREEMENT_SIGNED);
        }
        pay.setAdminNote(trimTo(note, 1000));
        paymentRepo.save(pay);
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);
        logAudit(d, admin, verified ? "PAYMENT_VERIFIED" : "PAYMENT_REJECTED", prev, d.getStatus(), note);
        return toDealDetail(d);
    }

    public Resource downloadPaymentProof(UserAccount actor, Long dealId, Long paymentId) {
        MainPhInvestorDeal d = actor.getRole() == com.example.demo.model.UserRole.ADMIN
                ? requireDealForAdmin(dealId)
                : requireDealForInvestor(dealId, actor);
        MainPhBankPayment pay = paymentRepo.findById(paymentId)
                .filter(p -> p.getDealId().equals(d.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
        return fileStorage.load(pay.getProofStorageKey());
    }

    // ==================== LEDGER, PROFIT/LOSS & PAYOUTS ====================

    @Transactional
    public MainPhLedgerEntry addLedgerEntry(UserAccount admin, Long dealId, String entryType, String category, BigDecimal amount, String description) {
        MainPhInvestorDeal d = requireDealForAdmin(dealId);
        String type = entryType == null ? "" : entryType.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("INCOME", "DEDUCTION", "EXTRA_COST").contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "entryType must be INCOME, DEDUCTION, or EXTRA_COST");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount cannot be negative.");
        }
        MainPhLedgerEntry e = new MainPhLedgerEntry();
        e.setDealId(d.getId());
        e.setProductionProjectId(d.getProductionProjectId());
        e.setEntryType(type);
        e.setCategory(trimTo(category, 120));
        e.setAmount(amount);
        e.setEntryDate(LocalDate.now());
        e.setDescription(trimTo(description, 1000));
        e.setRecordedBy(admin.getEmail());
        e = ledgerRepo.save(e);
        logAudit(d, admin, "LEDGER_" + type, null, d.getStatus(), category + ": " + amount);
        return e;
    }

    public ProfitLossCalculator.Statement computeStatement(MainPhInvestorDeal d) {
        List<MainPhLedgerEntry> entries = ledgerRepo.findByDealIdOrderByEntryDateAscIdAsc(d.getId());
        BigDecimal receipts = sumType(entries, "INCOME");
        BigDecimal deductions = sumType(entries, "DEDUCTION");
        BigDecimal extraCost = sumType(entries, "EXTRA_COST");
        BigDecimal budget = d.getMovieBudgetSnapshot() != null && d.getMovieBudgetSnapshot().compareTo(BigDecimal.ZERO) > 0
                ? d.getMovieBudgetSnapshot()
                : BigDecimal.ONE;
        BigDecimal inv = d.getAgreedInvestmentAmount() != null ? d.getAgreedInvestmentAmount() : d.getRequestedAmount();
        return ProfitLossCalculator.calculate(budget, inv, d.getInvestorPoolPercent(), receipts, deductions, extraCost, d.isExtraCostAmendmentSigned());
    }

    @Transactional
    public Map<String, Object> recordPayout(UserAccount admin, Long dealId, String utr, String notes) {
        MainPhInvestorDeal d = requireDealForAdmin(dealId);
        transition(d, MainPhDealStatus.PAYOUT_RECORDED);
        ProfitLossCalculator.Statement st = computeStatement(d);

        MainPhPayout p = new MainPhPayout();
        p.setDealId(d.getId());
        p.setInvestorUserId(d.getInvestorUserId());
        p.setBudgetSnapshot(st.budget());
        p.setInvestmentSnapshot(st.investment());
        p.setInvestorPoolPercentSnapshot(st.investorPoolPercent());
        p.setContributionRatio(st.contributionRatio());
        p.setTotalReceipts(st.receipts());
        p.setTotalDeductions(st.deductions());
        p.setNetProfitOrLoss(st.netProfitOrLoss());
        p.setPayoutAmount(st.payoutAmount());
        p.setOutcome(st.outcome());
        p.setBankReferenceUtr(trimTo(utr, 120));
        p.setPayoutDate(LocalDate.now());
        p.setStatus("RECORDED");
        p.setNotes(trimTo(notes, 1000));
        payoutRepo.save(p);

        MainPhDealStatus prev = d.getStatus();
        d.setStatus(MainPhDealStatus.PAYOUT_RECORDED);
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);
        logAudit(d, admin, "PAYOUT_RECORDED", prev, MainPhDealStatus.PAYOUT_RECORDED, "Payout " + st.payoutAmount() + " (" + st.outcome() + ")");
        return toDealDetail(d);
    }

    @Transactional
    public Map<String, Object> confirmPayout(UserAccount investor, Long dealId, Long payoutId) {
        MainPhInvestorDeal d = requireDealForInvestor(dealId, investor);
        transition(d, MainPhDealStatus.PAYOUT_CONFIRMED);
        MainPhPayout p = payoutRepo.findById(payoutId)
                .filter(x -> x.getDealId().equals(d.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payout record not found."));
        p.setStatus("CONFIRMED");
        p.setConfirmedAt(LocalDateTime.now());
        payoutRepo.save(p);

        MainPhDealStatus prev = d.getStatus();
        d.setStatus(MainPhDealStatus.PAYOUT_CONFIRMED);
        d.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(d);
        logAudit(d, investor, "PAYOUT_CONFIRMED", prev, MainPhDealStatus.PAYOUT_CONFIRMED, "Investor confirmed receipt of " + p.getPayoutAmount());
        return toDealDetail(d);
    }

    // ==================== PER-DEAL CHAT & QUERIES ====================

    public List<Map<String, Object>> listDealsForAdmin() {
        ProductionHouse mainPh = mainPhService.requireMainProductionHouse();
        return dealRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(mainPh.getId()).stream()
                .map(this::toDealSummary).toList();
    }

    public List<Map<String, Object>> listDealsForInvestor(UserAccount investor) {
        return dealRepo.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(investor.getId()).stream()
                .map(this::toDealSummary).toList();
    }

    public Map<String, Object> getDealDetail(UserAccount actor, Long dealId) {
        MainPhInvestorDeal d = actor.getRole() == com.example.demo.model.UserRole.ADMIN
                ? requireDealForAdmin(dealId)
                : requireDealForInvestor(dealId, actor);
        return toDealDetail(d);
    }

    @Transactional
    public MainPhDealMessage postMessage(UserAccount actor, Long dealId, String text) {
        return postMessageWithAttachment(actor, dealId, text, null);
    }

    @Transactional
    public MainPhDealMessage postMessageWithAttachment(UserAccount actor, Long dealId, String text, MultipartFile file) {
        boolean isAdmin = actor.getRole() == com.example.demo.model.UserRole.ADMIN;
        MainPhInvestorDeal d = isAdmin ? requireDealForAdmin(dealId) : requireDealForInvestor(dealId, actor);
        if (d.getStatus() == MainPhDealStatus.REQUESTED || d.getStatus() == MainPhDealStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Direct chat unlocks once the Main Production House accepts this request.");
        }
        boolean hasFile = file != null && !file.isEmpty();
        boolean hasText = text != null && !text.isBlank();
        if (!hasFile && !hasText) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a message or attach a file.");
        }
        MainPhDealMessage m = new MainPhDealMessage();
        m.setDealId(d.getId());
        m.setSenderUserId(actor.getId());
        m.setSenderRole(isAdmin ? "ADMIN" : "INVESTOR");
        m.setSenderName(isAdmin ? "Main Production House" : actor.getFullName());
        if (hasFile) {
            String key = fileStorage.storeChatAttachment(file, d.getId());
            String origName = file.getOriginalFilename() != null ? file.getOriginalFilename().replaceAll("[\\r\\n\"\\\\]", "_") : "attachment";
            m.setAttachmentName(trimTo(origName, 250));
            m.setAttachmentStorageKey(key);
            m.setAttachmentContentType(trimTo(file.getContentType(), 115));
            m.setAttachmentSize(file.getSize());
            m.setMessageText(hasText ? trimTo(text, 3000) : "Sent a file: " + trimTo(origName, 200));
        } else {
            m.setMessageText(trimTo(text, 3000));
        }
        MainPhDealMessage saved = msgRepo.save(m);
        notifyUser(isAdmin ? d.getInvestorUserId() : null, d.getId(),
                "New message on " + d.getDealCode(),
                hasFile ? ("Shared file: " + saved.getAttachmentName()) : saved.getMessageText());
        return saved;
    }

    public Resource downloadMessageAttachment(UserAccount actor, Long dealId, Long messageId) {
        boolean isAdmin = actor.getRole() == com.example.demo.model.UserRole.ADMIN;
        MainPhInvestorDeal d = isAdmin ? requireDealForAdmin(dealId) : requireDealForInvestor(dealId, actor);
        MainPhDealMessage msg = msgRepo.findById(messageId)
                .filter(m -> Objects.equals(m.getDealId(), d.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found."));
        if (msg.getAttachmentStorageKey() == null || msg.getAttachmentStorageKey().isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No attachment on this message.");
        }
        return fileStorage.load(msg.getAttachmentStorageKey());
    }

    public MainPhDealMessage getAuthorizedMessage(UserAccount actor, Long dealId, Long messageId) {
        boolean isAdmin = actor.getRole() == com.example.demo.model.UserRole.ADMIN;
        MainPhInvestorDeal d = isAdmin ? requireDealForAdmin(dealId) : requireDealForInvestor(dealId, actor);
        return msgRepo.findById(messageId)
                .filter(m -> Objects.equals(m.getDealId(), d.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found."));
    }

    @Transactional
    public Map<String, Object> adminDecline(UserAccount admin, Long dealId, String note) {
        MainPhInvestorDeal d = requireDealForAdmin(dealId);
        MainPhDealStatus prev = d.getStatus();
        d.setStatus(MainPhDealStatus.REJECTED);
        if (note != null && !note.isBlank()) {
            d.setAdminNote(trimTo(note, 2000));
        }
        d.setUpdatedAt(LocalDateTime.now());
        d = dealRepo.save(d);
        logAudit(d, admin, "ADMIN_DECLINED", prev, d.getStatus(), note != null ? note : "Request declined");
        notifyUser(d.getInvestorUserId(), d.getId(), "Request declined: " + d.getDealCode(),
                note != null && !note.isBlank() ? note : "The Main Production House declined this request.");
        return toDealDetail(d);
    }

    private MainPhInvestorDeal requireDealForAdmin(Long dealId) {
        ProductionHouse mainPh = mainPhService.requireMainProductionHouse();
        return dealRepo.findByIdAndProductionHouseId(dealId, mainPh.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found in Main Production House."));
    }

    private MainPhInvestorDeal requireDealForInvestor(Long dealId, UserAccount investor) {
        return dealRepo.findByIdAndInvestorUserId(dealId, investor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this deal."));
    }

    private void logAudit(MainPhInvestorDeal d, UserAccount actor, String action, MainPhDealStatus from, MainPhDealStatus to, String details) {
        MainPhDealAuditLog log = new MainPhDealAuditLog();
        log.setDealId(d.getId());
        log.setActorUserId(actor != null ? actor.getId() : null);
        log.setActorRole(actor != null ? actor.getRole().name() : "SYSTEM");
        log.setAction(action);
        log.setFromStatus(from != null ? from.name() : null);
        log.setToStatus(to != null ? to.name() : null);
        log.setDetails(trimTo(details, 2000));
        auditRepo.save(log);
    }

    private void notifyUser(Long recipientUserId, Long dealId, String title, String body) {
        if (recipientUserId == null) return;
        MainPhDealNotification n = new MainPhDealNotification();
        n.setRecipientUserId(recipientUserId);
        n.setDealId(dealId);
        n.setTitle(trimTo(title, 180));
        n.setBody(trimTo(body, 1000));
        notifRepo.save(n);
    }

    private Map<String, Object> toMovieMap(ProductionProject p, ProductionHouse mainPh) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("productionHouseId", mainPh.getId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("genre", p.getGenre());
        m.put("language", p.getProjectLanguage());
        m.put("stage", p.getProductionStage());
        m.put("totalEstimatedBudget", p.getTotalEstimatedBudget());
        m.put("fundingGoal", p.getFundingGoal());
        m.put("remainingNeeded", getRemainingNeeded(p));
        m.put("openForInvestment", p.isOpenForInvestment());
        m.put("disclaimer", "Returns are not guaranteed and depend strictly on actual movie performance.");
        return m;
    }

    private Map<String, Object> toDealSummary(MainPhInvestorDeal d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("dealCode", d.getDealCode());
        m.put("flowType", d.getFlowType());
        m.put("status", d.getStatus().name());
        m.put("investorUserId", d.getInvestorUserId());
        m.put("productionProjectId", d.getProductionProjectId());
        m.put("requestedAmount", d.getRequestedAmount());
        m.put("agreedInvestmentAmount", d.getAgreedInvestmentAmount());
        m.put("movieBudgetSnapshot", d.getMovieBudgetSnapshot());
        m.put("investorPoolPercent", d.getInvestorPoolPercent());
        m.put("reqMovieType", d.getReqMovieType());
        m.put("reqLanguage", d.getReqLanguage());
        m.put("reqBudgetMin", d.getReqBudgetMin());
        m.put("reqBudgetMax", d.getReqBudgetMax());
        m.put("reqTimeline", d.getReqTimeline());
        m.put("reqProfitExpectation", d.getReqProfitExpectation());
        m.put("investorMessage", d.getInvestorMessage());
        m.put("createdAt", d.getCreatedAt());
        m.put("updatedAt", d.getUpdatedAt());
        m.put("closedAt", d.getClosedAt());
        userRepo.findById(d.getInvestorUserId()).ifPresent(u -> {
            m.put("investorName", u.getFullName());
            m.put("investorEmail", u.getEmail());
            m.put("investorPhone", u.getPhone());
        });
        investorProfileRepo.findByUserAccountId(d.getInvestorUserId()).ifPresent(p -> {
            m.put("investorFirmName", p.getFirmName());
            m.put("investorCompanyName", p.getCompanyName());
            m.put("investorCompanyPan", p.getCompanyPan());
            m.put("investorCompanyGst", p.getCompanyGstNumber());
            m.put("investorCity", p.getCity());
            m.put("investorVerified", p.isVerified());
            m.put("investorKycStatus", p.getKycStatus());
            m.put("investorModel", p.getInvestmentModel());
            m.put("investorMinTicket", p.getMinTicketSize());
            m.put("investorMaxTicket", p.getMaxTicketSize());
        });
        long otherDealsCount = dealRepo.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(d.getInvestorUserId())
                .stream().filter(x -> !Objects.equals(x.getId(), d.getId())).count();
        m.put("investorPreviousDealsCount", otherDealsCount);
        if (d.getProductionProjectId() != null) {
            projectRepo.findById(d.getProductionProjectId()).ifPresent(p -> m.put("projectTitle", p.getProjectTitle()));
        }
        return m;
    }

    private Map<String, Object> toDealDetail(MainPhInvestorDeal d) {
        Map<String, Object> m = toDealSummary(d);
        m.put("reqMovieType", d.getReqMovieType());
        m.put("reqLanguage", d.getReqLanguage());
        m.put("reqBudgetMin", d.getReqBudgetMin());
        m.put("reqBudgetMax", d.getReqBudgetMax());
        m.put("reqTimeline", d.getReqTimeline());
        m.put("reqProfitExpectation", d.getReqProfitExpectation());
        m.put("investorMessage", d.getInvestorMessage());
        m.put("adminNote", d.getAdminNote());
        m.put("investorDossier", buildInvestorDossier(d.getInvestorUserId(), d.getId()));
        m.put("offers", offerRepo.findByDealIdOrderByCreatedAtDescIdDesc(d.getId()));
        m.put("agreementVersions", versionRepo.findByDealIdOrderByVersionNumberDesc(d.getId()));
        m.put("signatures", signatureRepo.findByDealIdOrderBySignedAtAsc(d.getId()));
        m.put("payments", paymentRepo.findByDealIdOrderBySubmittedAtDescIdDesc(d.getId()));
        m.put("ledgerEntries", ledgerRepo.findByDealIdOrderByEntryDateAscIdAsc(d.getId()));
        m.put("payouts", payoutRepo.findByDealIdOrderByRecordedAtDescIdDesc(d.getId()));
        m.put("messages", msgRepo.findByDealIdOrderByCreatedAtAscIdAsc(d.getId()));
        m.put("auditLogs", auditRepo.findByDealIdOrderByCreatedAtDescIdDesc(d.getId()));
        if (d.getMovieBudgetSnapshot() != null && d.getMovieBudgetSnapshot().compareTo(BigDecimal.ZERO) > 0) {
            m.put("statement", computeStatement(d));
        }
        return m;
    }

    private Map<String, Object> buildInvestorDossier(Long investorUserId, Long currentDealId) {
        Map<String, Object> dossier = new LinkedHashMap<>();
        userRepo.findById(investorUserId).ifPresent(u -> {
            dossier.put("fullName", u.getFullName());
            dossier.put("email", u.getEmail());
            dossier.put("phone", u.getPhone());
            dossier.put("verificationStatus", u.getVerificationStatus() != null ? u.getVerificationStatus().name() : null);
            dossier.put("memberSince", u.getCreatedAt());
        });
        investorProfileRepo.findByUserAccountId(investorUserId).ifPresent(p -> {
            dossier.put("investorName", p.getInvestorName());
            dossier.put("firmName", p.getFirmName());
            dossier.put("investorType", p.getInvestorType());
            dossier.put("city", p.getCity());
            dossier.put("websiteUrl", p.getWebsiteUrl());
            dossier.put("bio", p.getBio());
            dossier.put("verified", p.isVerified());
            dossier.put("kycStatus", p.getKycStatus());
            dossier.put("kycRemarks", p.getKycRemarks());
            dossier.put("kycReviewedBy", p.getKycReviewedBy());
            dossier.put("companyName", p.getCompanyName());
            dossier.put("companyRegNumber", p.getCompanyRegNumber());
            dossier.put("companyPan", p.getCompanyPan());
            dossier.put("companyGstNumber", p.getCompanyGstNumber());
            dossier.put("panOrCin", p.getPanOrCin());
            dossier.put("investmentModel", p.getInvestmentModel());
            dossier.put("minTicketSize", p.getMinTicketSize());
            dossier.put("maxTicketSize", p.getMaxTicketSize());
            dossier.put("preferredGenres", p.getPreferredGenres());
            dossier.put("registeredBankName", p.getRegisteredBankName());
            dossier.put("registeredBankAccountLast4", p.getRegisteredBankAccountLast4());
            dossier.put("registeredBankIfsc", p.getRegisteredBankIfsc());
        });

        List<MainPhInvestorDeal> allDeals = dealRepo.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(investorUserId);
        int activeCount = 0;
        int closedCount = 0;
        BigDecimal totalVerifiedFunded = BigDecimal.ZERO;
        List<Map<String, Object>> history = new ArrayList<>();

        for (MainPhInvestorDeal hd : allDeals) {
            if (hd.getStatus() == MainPhDealStatus.CLOSED) closedCount++;
            else if (hd.getStatus() != MainPhDealStatus.REJECTED) activeCount++;

            List<MainPhBankPayment> pays = paymentRepo.findByDealIdOrderBySubmittedAtDescIdDesc(hd.getId());
            for (MainPhBankPayment pay : pays) {
                if ("VERIFIED".equalsIgnoreCase(pay.getStatus())) {
                    totalVerifiedFunded = totalVerifiedFunded.add(nonNull(pay.getAmount()));
                }
            }
            if (!Objects.equals(hd.getId(), currentDealId)) {
                Map<String, Object> hm = new LinkedHashMap<>();
                hm.put("id", hd.getId());
                hm.put("dealCode", hd.getDealCode());
                hm.put("flowType", hd.getFlowType());
                hm.put("status", hd.getStatus().name());
                hm.put("requestedAmount", hd.getRequestedAmount());
                hm.put("agreedInvestmentAmount", hd.getAgreedInvestmentAmount());
                hm.put("investorPoolPercent", hd.getInvestorPoolPercent());
                hm.put("reqMovieType", hd.getReqMovieType());
                hm.put("reqLanguage", hd.getReqLanguage());
                hm.put("createdAt", hd.getCreatedAt());
                if (hd.getProductionProjectId() != null) {
                    projectRepo.findById(hd.getProductionProjectId()).ifPresent(p -> hm.put("projectTitle", p.getProjectTitle()));
                }
                history.add(hm);
            }
        }
        dossier.put("totalDeals", allDeals.size());
        dossier.put("activeDeals", activeCount);
        dossier.put("closedDeals", closedCount);
        dossier.put("totalVerifiedFunded", totalVerifiedFunded);
        dossier.put("previousDeals", history);
        return dossier;
    }

    private static BigDecimal sumType(List<MainPhLedgerEntry> entries, String type) {
        return entries.stream()
                .filter(e -> type.equalsIgnoreCase(e.getEntryType()))
                .map(e -> nonNull(e.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    private static String sha256(String content) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "HASH_ERR";
        }
    }
    private static BigDecimal nonNull(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
    private static BigDecimal dec(Object v) {
        if (v == null) return BigDecimal.ZERO;
        try { return new BigDecimal(String.valueOf(v).trim()); } catch (NumberFormatException e) { return BigDecimal.ZERO; }
    }
    private static BigDecimal decOrNull(Object v) {
        if (v == null || String.valueOf(v).trim().isEmpty()) return null;
        try { return new BigDecimal(String.valueOf(v).trim()); } catch (NumberFormatException e) { return null; }
    }
    private static BigDecimal decOrDefault(Object v, BigDecimal fallback) {
        BigDecimal d = decOrNull(v);
        return d != null ? d : fallback;
    }
    private static String trimTo(Object v, int max) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}
